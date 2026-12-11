package pe.gaudi.admin.modelo

/*
 * El vocabulario de la app.
 *
 * Son los mismos nombres que usa la tienda (src/lib/types.ts) para que al
 * conectar las dos mitades no haya que traducir conceptos, solo formatos. Lo
 * que cambia es el dinero —aquí en céntimos, ver Dinero.kt— y que el panel
 * móvil no necesita descripciones largas, fichas técnicas ni compatibilidades:
 * eso se consulta en la web, no de pie en el almacén.
 */

enum class EstadoPedido(val slug: String, val etiqueta: String) {
    POR_VALIDAR("por_validar", "Por validar"),
    PAGADO("pagado", "Pagado"),
    PREPARANDO("preparando", "Preparando"),
    EN_CAMINO("en_camino", "En camino"),
    ENTREGADO("entregado", "Entregado"),
    CANCELADO("cancelado", "Cancelado");

    /** El paso natural siguiente, o null si el pedido ya terminó. */
    val siguiente: EstadoPedido?
        get() = when (this) {
            POR_VALIDAR -> PAGADO
            PAGADO -> PREPARANDO
            PREPARANDO -> EN_CAMINO
            EN_CAMINO -> ENTREGADO
            ENTREGADO, CANCELADO -> null
        }

    /** Lo que se hace para llegar al siguiente paso, en imperativo. */
    val accion: String?
        get() = when (this) {
            POR_VALIDAR -> "Validar pago"
            PAGADO -> "Preparar"
            PREPARANDO -> "Despachar"
            EN_CAMINO -> "Marcar entregado"
            ENTREGADO, CANCELADO -> null
        }

    val abierto: Boolean get() = this != ENTREGADO && this != CANCELADO

    companion object {
        /**
         * El slug que manda la tienda. Un estado que no conocemos no se
         * convierte en POR_VALIDAR por silencio: eso haría que un pedido
         * entregado reapareciera en la cola de pendientes.
         */
        fun deSlug(slug: String): EstadoPedido? = entries.firstOrNull { it.slug == slug }
    }
}

enum class TipoComprobante(val slug: String, val etiqueta: String) {
    BOLETA("boleta", "Boleta"),
    FACTURA("factura", "Factura");

    companion object {
        fun deSlug(slug: String) = entries.firstOrNull { it.slug == slug } ?: BOLETA
    }
}

enum class OrigenPieza(val slug: String, val etiqueta: String) {
    ORIGINAL("original", "Original"),
    ALTERNATIVO("alternativo", "Alternativo");

    companion object {
        fun deSlug(slug: String) = entries.firstOrNull { it.slug == slug } ?: ALTERNATIVO
    }
}

data class Producto(
    val id: String,
    val sku: String,
    val nombre: String,
    val nombreCorto: String,
    val marca: String,
    val categoria: String,
    val origen: OrigenPieza,
    val precio: Soles,
    /**
     * `true` mientras el precio sea un marcador y no una decisión del negocio.
     * En la tienda real hoy lo son los 197. El panel lo enseña porque es la
     * lista de pendientes antes de poder publicar.
     */
    val precioEstimado: Boolean,
    val costo: Soles?,
    val stock: Int,
    val stockMinimo: Int,
    val garantiaMeses: Int,
    val vendidos: Int,
) {
    val bajoMinimo: Boolean get() = stock <= stockMinimo
    val critico: Boolean get() = stockMinimo > 0 && stock * 3 <= stockMinimo
    val agotado: Boolean get() = stock == 0

    /** Margen sobre el precio de venta, o null si no hay costo cargado. */
    val margen: Double?
        get() {
            val c = costo ?: return null
            if (precio.centimos == 0L) return null
            return (precio.centimos - c.centimos).toDouble() / precio.centimos
        }
}

data class LineaDePedido(
    val productoId: String,
    val sku: String,
    val nombre: String,
    val cantidad: Int,
    val precioUnitario: Soles,
) {
    val importe: Soles get() = precioUnitario * cantidad
}

data class Pedido(
    val numero: String,
    val fecha: Long,
    val cliente: String,
    val documentoCliente: String,
    val comprobante: TipoComprobante,
    val metodoPago: String,
    val estado: EstadoPedido,
    val subtotal: Soles,
    val descuento: Soles,
    val envio: Soles,
    val total: Soles,
    val lineas: List<LineaDePedido> = emptyList(),
) {
    val unidades: Int get() = lineas.sumOf { it.cantidad }
}

data class CambioDeEstado(
    val desde: EstadoPedido?,
    val hasta: EstadoPedido,
    val nota: String?,
    val actor: String,
    val fecha: Long,
)

data class MovimientoDeStock(
    val productoId: String,
    val productoNombre: String,
    val delta: Int,
    val motivo: String,
    val fecha: Long,
)

/**
 * Un día del gráfico de ventas.
 *
 * `dia` es la fecha en ISO ("2026-12-09") porque así la agrupa SQLite y así
 * ordena bien como texto. La etiqueta corta se deriva al pintar.
 */
data class VentaDelDia(
    val dia: String,
    val total: Soles,
    val pedidos: Int,
) {
    /** "Mi 09", para el pie de una barra de 20 dp de ancho. */
    val etiquetaCorta: String
        get() = try {
            val f = java.time.LocalDate.parse(dia)
            DIAS[f.dayOfWeek.value - 1] + " " + "%02d".format(f.dayOfMonth)
        } catch (e: java.time.format.DateTimeParseException) {
            dia
        }

    private companion object {
        val DIAS = listOf("Lu", "Ma", "Mi", "Ju", "Vi", "Sa", "Do")
    }
}

/** Todo lo que enseña la pantalla de resumen, en una sola lectura. */
data class Resumen(
    val ventasDeHoy: Soles,
    val ventasDeAyer: Soles,
    val pedidosAbiertos: Int,
    val porValidar: Int,
    val porPreparar: Int,
    val enCamino: Int,
    val ticketPromedio: Soles,
    val pedidosEnCatorceDias: Int,
    val totalEnCatorceDias: Soles,
    val productosBajoMinimo: Int,
    val preciosPendientes: Int,
    val serie: List<VentaDelDia>,
) {
    /** Variación de hoy contra ayer, o null si ayer no hubo con qué comparar. */
    val variacion: Int?
        get() {
            if (ventasDeAyer.centimos == 0L) return null
            val d = (ventasDeHoy.centimos - ventasDeAyer.centimos).toDouble() / ventasDeAyer.centimos
            return Math.round(d * 100).toInt()
        }

    companion object {
        val VACIO = Resumen(
            ventasDeHoy = Soles.CERO,
            ventasDeAyer = Soles.CERO,
            pedidosAbiertos = 0,
            porValidar = 0,
            porPreparar = 0,
            enCamino = 0,
            ticketPromedio = Soles.CERO,
            pedidosEnCatorceDias = 0,
            totalEnCatorceDias = Soles.CERO,
            productosBajoMinimo = 0,
            preciosPendientes = 0,
            serie = emptyList(),
        )
    }
}
