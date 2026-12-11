package pe.gaudi.admin.datos

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.ExperimentalCoroutinesApi
import pe.gaudi.admin.datos.local.BaseDatos
import pe.gaudi.admin.datos.local.CambioFila
import pe.gaudi.admin.datos.local.MovimientoFila
import pe.gaudi.admin.datos.local.Semilla
import pe.gaudi.admin.datos.local.normalizarParaBuscar
import pe.gaudi.admin.modelo.EstadoPedido
import pe.gaudi.admin.modelo.MovimientoDeStock
import pe.gaudi.admin.modelo.Pedido
import pe.gaudi.admin.modelo.Producto
import pe.gaudi.admin.modelo.Resumen
import pe.gaudi.admin.modelo.Soles
import pe.gaudi.admin.modelo.VentaDelDia
import java.time.LocalDate
import java.time.ZoneId

/**
 * El repositorio de la maqueta: todo sale de Room, nada de la red.
 *
 * Es la implementación completa, no un esqueleto. Lee, escribe, valida y deja
 * historial. La diferencia con la que vendrá de la tienda no es la cantidad de
 * trabajo que hace, es de dónde saca las filas.
 */
class RepositorioLocal(
    private val bd: BaseDatos,
    private val reloj: () -> Long = System::currentTimeMillis,
) : Repositorio {

    /* ------------------------------------------------------------ lecturas -- */

    /**
     * El resumen del día.
     *
     * Las cuatro consultas se combinan en vez de hacerse una detrás de otra:
     * así un ajuste de stock repinta el contador de stock crítico sin tocar
     * las ventas, y cambiar un pedido de estado repinta las colas sin releer
     * el catálogo.
     *
     * `flow { emitAll(...) }` envuelve el combine para que el rango de catorce
     * días se calcule cada vez que una pantalla empieza a mirar, y no una sola
     * vez al construir el repositorio. Aun así, una app que se queda abierta
     * desde antes de medianoche sigue enseñando el rango de ayer hasta que se
     * vuelve a la pantalla; para un panel de almacén que se abre y se cierra
     * eso no se nota, y ponerle un temporizador que despierte a las 00:00 sería
     * gastar batería para arreglar un caso que no ocurre.
     */
    override fun resumen(): Flow<Resumen> = flow {
        val dias = ultimosCatorceDias()
        val desde = dias.first().atStartOfDay(LIMA).toInstant().toEpochMilli()

        val fuente = combine(
            bd.pedidos().ventasPorDia(desde),
            bd.pedidos().conteoPorEstado(),
            bd.productos().cuantosBajoMinimo(),
            bd.productos().cuantosSinPrecio(),
        ) { ventas, conteos, bajoMinimo, sinPrecio ->
            // SQLite solo devuelve los días en que hubo pedidos. El gráfico
            // necesita los catorce, porque un hueco y un cero no significan lo
            // mismo: el hueco desplazaría las barras y mentiría sobre qué día
            // fue cada una.
            val porDia = ventas.associateBy { it.dia }
            val serie = dias.map { d ->
                val clave = d.toString()
                porDia[clave]?.aVenta() ?: VentaDelDia(clave, Soles.CERO, 0)
            }

            val cuantos = { e: EstadoPedido -> conteos.firstOrNull { it.estado == e.slug }?.cuantos ?: 0 }
            val totalPedidos = conteos.sumOf { it.cuantos }
            val cerrados = cuantos(EstadoPedido.ENTREGADO) + cuantos(EstadoPedido.CANCELADO)
            val total14 = serie.fold(Soles.CERO) { acc, v -> acc + v.total }
            val pedidos14 = serie.sumOf { it.pedidos }

            Resumen(
                ventasDeHoy = serie.last().total,
                ventasDeAyer = if (serie.size >= 2) serie[serie.size - 2].total else Soles.CERO,
                pedidosAbiertos = totalPedidos - cerrados,
                porValidar = cuantos(EstadoPedido.POR_VALIDAR),
                porPreparar = cuantos(EstadoPedido.PAGADO) + cuantos(EstadoPedido.PREPARANDO),
                enCamino = cuantos(EstadoPedido.EN_CAMINO),
                ticketPromedio = if (pedidos14 == 0) Soles.CERO else Soles(total14.centimos / pedidos14),
                pedidosEnCatorceDias = pedidos14,
                totalEnCatorceDias = total14,
                productosBajoMinimo = bajoMinimo,
                preciosPendientes = sinPrecio,
                serie = serie,
            )
        }

        emitAll(fuente)
    }

    override fun pedidos(filtro: FiltroDePedidos): Flow<List<Pedido>> =
        bd.pedidos()
            .listar(
                estado = filtro.estado?.slug ?: "",
                soloAbiertos = if (filtro.soloAbiertos) 1 else 0,
                limite = filtro.limite,
            )
            // La lista no trae las líneas: enseña número, cliente, total y
            // estado. Cargar las líneas de doscientos pedidos para no usarlas
            // es el tipo de consulta que hace que una lista tarde en abrir.
            .map { filas -> filas.map { it.aPedido() } }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun pedido(numero: String): Flow<PedidoConDetalle?> =
        bd.pedidos().porNumero(numero).flatMapLatest { fila ->
            if (fila == null) {
                flowOf<PedidoConDetalle?>(null)
            } else {
                combine(
                    bd.pedidos().lineasDe(numero),
                    bd.pedidos().historialDe(numero),
                ) { lineas, cambios ->
                    PedidoConDetalle(
                        pedido = fila.aPedido(lineas),
                        historial = cambios.map { it.aCambio() },
                    )
                }
            }
        }

    override fun productos(filtro: FiltroDeProductos): Flow<List<Producto>> =
        bd.productos()
            .buscar(
                // Se normaliza aquí lo que escribió la persona porque la
                // columna `busqueda` está normalizada. Si solo se hiciera en
                // un lado, "bujia" no encontraría "Bujía".
                texto = normalizarParaBuscar(filtro.texto),
                soloBajoMinimo = if (filtro.soloBajoMinimo) 1 else 0,
                soloSinPrecio = if (filtro.soloSinPrecio) 1 else 0,
                ordenarPorStock = if (filtro.ordenarPorStock) 1 else 0,
            )
            .map { filas -> filas.map { it.aProducto() } }

    override fun producto(id: String): Flow<Producto?> =
        bd.productos().porId(id).map { it?.aProducto() }

    override fun stockCritico(limite: Int): Flow<List<Producto>> =
        bd.productos().bajoMinimo(limite).map { filas -> filas.map { it.aProducto() } }

    override fun movimientos(limite: Int): Flow<List<MovimientoDeStock>> =
        bd.movimientos().ultimos(limite).map { filas -> filas.map { it.aMovimiento() } }

    override fun categorias(): Flow<List<String>> = bd.productos().categorias()

    /* ---------------------------------------------------------- escrituras -- */

    override suspend fun cambiarEstado(
        numero: String,
        nuevo: EstadoPedido,
        nota: String?,
    ): Resultado<Unit> = enTransaccion("No se pudo cambiar el estado del pedido.") {
        val fila = bd.pedidos().leer(numero)
            ?: return@enTransaccion Resultado.Mal("El pedido $numero ya no está.")

        val anterior = EstadoPedido.deSlug(fila.estado)
        if (anterior == nuevo) return@enTransaccion Resultado.Bien(Unit)

        // Un pedido entregado o cancelado no se reabre desde el móvil. No es
        // una limitación técnica: deshacer una entrega toca inventario,
        // comprobante y, si hubo cobro, devolución. Eso se hace en el panel
        // con todo delante, no con el pulgar en el almacén.
        if (anterior != null && !anterior.abierto) {
            return@enTransaccion Resultado.Mal(
                "El pedido está ${anterior.etiqueta.lowercase()}. Para reabrirlo hay que usar el panel web.",
            )
        }

        bd.pedidos().fijarEstado(numero, nuevo.slug)
        bd.pedidos().anotarCambio(
            CambioFila(
                pedidoNumero = numero,
                desde = anterior?.slug,
                hasta = nuevo.slug,
                nota = nota,
                actor = "app",
                fecha = reloj(),
            ),
        )
        Resultado.Bien(Unit)
    }

    override suspend fun ajustarStock(
        productoId: String,
        delta: Int,
        motivo: String,
    ): Resultado<Int> {
        if (delta == 0) return Resultado.Mal("Un ajuste de cero unidades no cambia nada.")
        if (motivo.isBlank()) {
            return Resultado.Mal("Hace falta un motivo: un stock que cambia sin explicación no se puede auditar.")
        }

        return enTransaccion("No se pudo ajustar el stock.") {
            val antes = bd.productos().leer(productoId)
                ?: return@enTransaccion Resultado.Mal("Ese producto ya no está en el catálogo.")

            // La resta la impide la propia sentencia (ver ProductoDao.sumarStock),
            // que no afecta a ninguna fila cuando el resultado sería negativo.
            // Comprobarlo aquí leyendo antes dejaría una rendija entre la
            // lectura y la escritura.
            if (bd.productos().sumarStock(productoId, delta) == 0) {
                val unidades = if (antes.stock == 1) "1 unidad" else "${antes.stock} unidades"
                return@enTransaccion Resultado.Mal(
                    "No se puede restar ${-delta}: quedan $unidades.",
                )
            }

            bd.movimientos().anotar(
                MovimientoFila(
                    productoId = productoId,
                    delta = delta,
                    motivo = motivo.trim(),
                    fecha = reloj(),
                ),
            )
            Resultado.Bien(antes.stock + delta)
        }
    }

    override suspend fun fijarPrecio(productoId: String, precio: Soles): Resultado<Unit> {
        if (precio.centimos <= 0) return Resultado.Mal("El precio tiene que ser mayor que cero.")
        if (precio.centimos > 9_999_999L) return Resultado.Mal("Ese precio parece un error: pasa de S/ 99,999.")

        return enTransaccion("No se pudo guardar el precio.") {
            if (bd.productos().fijarPrecio(productoId, precio.centimos) == 0) {
                return@enTransaccion Resultado.Mal("Ese producto ya no está en el catálogo.")
            }
            Resultado.Bien(Unit)
        }
    }

    /* ------------------------------------------------------------ maqueta -- */

    /**
     * Siembra solo si la base está vacía.
     *
     * Se llama en cada arranque. La comprobación es por contador y no por una
     * marca en preferencias: si alguien borra los datos de la app desde
     * ajustes de Android, la marca desaparecería junto con las tablas, pero al
     * revés —marca puesta y tablas vacías— dejaría la app en blanco para
     * siempre.
     */
    suspend fun sembrarSiHaceFalta() {
        if (bd.productos().cuantos() > 0) return
        sembrar()
    }

    override suspend fun resembrar(): Resultado<Unit> =
        enTransaccion("No se pudo regenerar la maqueta.") {
            // El orden importa: las líneas y los cambios cuelgan de pedidos,
            // y los movimientos miran a productos.
            bd.movimientos().borrarTodo()
            bd.pedidos().borrarTodo()
            bd.productos().borrarTodo()
            sembrarDentroDeTransaccion()
            Resultado.Bien(Unit)
        }

    private suspend fun sembrar() = bd.withTransaction { sembrarDentroDeTransaccion() }

    private suspend fun sembrarDentroDeTransaccion() {
        val catalogo = Semilla.productos()
        bd.productos().guardar(catalogo)

        val datos = Semilla.pedidos(catalogo)
        bd.pedidos().guardar(datos.pedidos)
        bd.pedidos().guardarLineas(datos.lineas)
        datos.cambios.forEach { bd.pedidos().anotarCambio(it) }

        Semilla.movimientos(catalogo).forEach { bd.movimientos().anotar(it) }
    }

    /* ------------------------------------------------------------ interna -- */

    /**
     * Envuelve una escritura en una transacción y convierte el fallo de SQLite
     * en un mensaje legible.
     *
     * Sin esto, cada escritura repetiría el mismo try/catch y alguna se
     * olvidaría; y una excepción de SQLite que sube hasta Compose se lleva la
     * app por delante en medio de un inventario.
     */
    private suspend fun <T> enTransaccion(
        siFalla: String,
        bloque: suspend () -> Resultado<T>,
    ): Resultado<T> = try {
        bd.withTransaction { bloque() }
    } catch (e: SQLiteException) {
        Resultado.Mal("$siFalla (${e.message ?: "error de base de datos"})")
    }

    private fun ultimosCatorceDias(): List<LocalDate> {
        val hoy = LocalDate.now(LIMA)
        return (13 downTo 0).map { hoy.minusDays(it.toLong()) }
    }

    private companion object {
        /**
         * La zona del negocio, no la del teléfono.
         *
         * Tiene que ser la misma que el `'-5 hours'` de
         * `PedidoDao.ventasPorDia`: si una mitad cuenta los días en Lima y la
         * otra en la zona del aparato, el último punto del gráfico y el dato
         * de "ventas de hoy" salen de días distintos y nadie entiende por qué
         * no coinciden.
         */
        val LIMA: ZoneId = ZoneId.of("America/Lima")
    }
}
