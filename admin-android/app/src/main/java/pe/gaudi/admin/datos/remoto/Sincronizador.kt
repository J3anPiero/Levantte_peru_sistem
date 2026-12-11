package pe.gaudi.admin.datos.remoto

import androidx.room.withTransaction
import pe.gaudi.admin.datos.Resultado
import pe.gaudi.admin.datos.local.BaseDatos
import pe.gaudi.admin.datos.local.LineaFila
import pe.gaudi.admin.datos.local.PedidoFila
import pe.gaudi.admin.datos.local.ProductoFila
import pe.gaudi.admin.datos.local.normalizarParaBuscar
import pe.gaudi.admin.modelo.EstadoPedido
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException

/**
 * Trae lo que hay en la tienda y lo deja en Room.
 *
 * La app sigue leyendo siempre de Room, también cuando los datos vinieron del
 * servidor. No es un atajo: un panel de almacén se usa donde la wifi llega mal,
 * y una pantalla que depende de que la petición conteste es una pantalla que se
 * queda en blanco justo cuando hace falta. Con los datos en la base, lo que
 * falla cuando no hay red es el botón de traer, no la app.
 *
 * Lo que trae reemplaza lo que había: el volcado es el catálogo completo, no un
 * incremento, y mezclar lo nuevo con lo viejo dejaría productos borrados en la
 * tienda vivos en el móvil para siempre.
 */
class Sincronizador(
    private val bd: BaseDatos,
    private val api: ApiGaudi,
) {

    /** Lo que se trajo, para poder decírselo a quien pulsó el botón. */
    data class Traido(val productos: Int, val pedidos: Int, val descartados: Int)

    suspend fun traer(): Resultado<Traido> {
        val volcado = when (val r = api.volcado()) {
            is Resultado.Mal -> return r
            is Resultado.Bien -> r.valor
        }

        if (volcado.products.isEmpty()) {
            return Resultado.Mal("La tienda contestó, pero sin productos. ¿Es la dirección correcta?")
        }

        val marcas = volcado.brands.associate { it.id to it.name }
        val categorias = volcado.categories.associate { it.id to it.name }

        val productos = volcado.products.map { p ->
            val marca = marcas[p.brandId] ?: p.brandId
            val categoria = categorias[p.categoryId] ?: p.categoryId
            ProductoFila(
                id = p.id,
                sku = p.sku,
                nombre = p.name,
                nombreCorto = p.shortName ?: p.name,
                marca = marca,
                categoria = categoria,
                origen = p.type,
                precioCentimos = aCentimos(p.price),
                precioEstimado = p.priceEstimated,
                costoCentimos = p.cost?.let(::aCentimos),
                stock = p.stock,
                stockMinimo = p.stockMin,
                garantiaMeses = p.warrantyMonths,
                vendidos = p.soldCount,
                busqueda = normalizarParaBuscar("${p.name} $marca $categoria ${p.sku}"),
            )
        }

        // Un pedido con una fecha o un estado que no sabemos leer se cuenta y
        // se deja fuera, en vez de entrar con valores inventados. Un pedido
        // con fecha de hoy porque no se pudo parsear la suya ensucia el
        // gráfico de ventas y nadie sabría por qué.
        var descartados = 0
        val pedidos = mutableListOf<PedidoFila>()
        val lineas = mutableListOf<LineaFila>()

        for (o in volcado.orders) {
            val fecha = aEpoch(o.date)
            val estado = EstadoPedido.deSlug(o.status)
            if (fecha == null || estado == null) {
                descartados++
                continue
            }
            pedidos += PedidoFila(
                numero = o.number,
                fecha = fecha,
                cliente = o.customer,
                // El volcado no trae el documento del cliente: la tienda
                // todavía no lo pide al comprar. Se deja vacío y la pantalla
                // de detalle lo omite en vez de enseñar un guion.
                documentoCliente = "",
                comprobante = o.invoiceType,
                metodoPago = o.paymentMethod,
                estado = estado.slug,
                subtotalCentimos = aCentimos(o.subtotal),
                descuentoCentimos = aCentimos(o.discount),
                envioCentimos = aCentimos(o.shipping),
                totalCentimos = aCentimos(o.total),
            )
            o.items.forEach { i ->
                lineas += LineaFila(
                    pedidoNumero = o.number,
                    productoId = i.productoId,
                    sku = i.sku,
                    nombre = i.name,
                    cantidad = i.qty,
                    precioUnitarioCentimos = aCentimos(i.unitPrice),
                )
            }
        }

        bd.withTransaction {
            bd.movimientos().borrarTodo()
            bd.pedidos().borrarTodo()
            bd.productos().borrarTodo()
            bd.productos().guardar(productos)
            bd.pedidos().guardar(pedidos)
            bd.pedidos().guardarLineas(lineas)
        }

        return Resultado.Bien(Traido(productos.size, pedidos.size, descartados))
    }

    private companion object {
        /** La misma zona que usa el resto de la app. Ver RepositorioLocal. */
        val LIMA: ZoneId = ZoneId.of("America/Lima")

        /**
         * De soles con decimales a céntimos enteros.
         *
         * `Math.round` y no `toLong()`: truncar convertiría 19.99 en 1998
         * céntimos cuando el double sea 19.989999999999998, y ese céntimo
         * perdido por línea descuadra el total de un pedido.
         */
        fun aCentimos(soles: Double): Long =
            if (soles.isFinite()) Math.round(soles * 100) else 0L

        /**
         * La fecha de un pedido, en dos formatos.
         *
         * Los pedidos que la tienda guarda en Postgres salen de
         * `Date.toISOString()` y traen zona: "2026-11-11T10:42:00.000Z". Los
         * de muestra están escritos a mano en src/data/orders.ts y no la
         * traen: "2026-11-11T10:42:00". `Instant.parse` solo entiende los
         * primeros, así que con una sola rama se descartarían todos los
         * segundos —que hoy son justamente los que devuelve el volcado—.
         *
         * Una fecha sin zona se interpreta en la hora de Lima, que es la que
         * tenía en la cabeza quien la escribió.
         */
        fun aEpoch(texto: String): Long? {
            val limpio = texto.trim()
            if (limpio.isEmpty()) return null
            return try {
                Instant.parse(limpio).toEpochMilli()
            } catch (e: DateTimeParseException) {
                try {
                    LocalDateTime.parse(limpio).atZone(LIMA).toInstant().toEpochMilli()
                } catch (e2: DateTimeParseException) {
                    null
                }
            }
        }
    }
}
