package pe.gaudi.admin.datos

import pe.gaudi.admin.datos.local.CambioFila
import pe.gaudi.admin.datos.local.LineaFila
import pe.gaudi.admin.datos.local.MovimientoConNombre
import pe.gaudi.admin.datos.local.PedidoFila
import pe.gaudi.admin.datos.local.ProductoFila
import pe.gaudi.admin.datos.local.VentaDiaFila
import pe.gaudi.admin.modelo.CambioDeEstado
import pe.gaudi.admin.modelo.EstadoPedido
import pe.gaudi.admin.modelo.LineaDePedido
import pe.gaudi.admin.modelo.MovimientoDeStock
import pe.gaudi.admin.modelo.OrigenPieza
import pe.gaudi.admin.modelo.Pedido
import pe.gaudi.admin.modelo.Producto
import pe.gaudi.admin.modelo.Soles
import pe.gaudi.admin.modelo.TipoComprobante
import pe.gaudi.admin.modelo.VentaDelDia

/*
 * De filas de tabla a objetos de dominio.
 *
 * Están en un archivo aparte y no dentro de las entidades porque la conversión
 * tiene que valer también para lo que llegue de la API: el dominio es uno y las
 * fuentes son dos.
 */

fun ProductoFila.aProducto() = Producto(
    id = id,
    sku = sku,
    nombre = nombre,
    nombreCorto = nombreCorto,
    marca = marca,
    categoria = categoria,
    origen = OrigenPieza.deSlug(origen),
    precio = Soles(precioCentimos),
    precioEstimado = precioEstimado,
    costo = costoCentimos?.let(::Soles),
    stock = stock,
    stockMinimo = stockMinimo,
    garantiaMeses = garantiaMeses,
    vendidos = vendidos,
)

fun LineaFila.aLinea() = LineaDePedido(
    productoId = productoId,
    sku = sku,
    nombre = nombre,
    cantidad = cantidad,
    precioUnitario = Soles(precioUnitarioCentimos),
)

fun PedidoFila.aPedido(lineas: List<LineaFila> = emptyList()) = Pedido(
    numero = numero,
    fecha = fecha,
    cliente = cliente,
    documentoCliente = documentoCliente,
    comprobante = TipoComprobante.deSlug(comprobante),
    metodoPago = metodoPago,
    /*
     * Un estado que no reconocemos no se convierte en otro por descarte: eso
     * movería el pedido de cola sin que nadie lo decidiera. Se deja como "por
     * validar", que es el único estado donde una persona lo va a mirar de
     * todas formas antes de tocarlo.
     */
    estado = EstadoPedido.deSlug(estado) ?: EstadoPedido.POR_VALIDAR,
    subtotal = Soles(subtotalCentimos),
    descuento = Soles(descuentoCentimos),
    envio = Soles(envioCentimos),
    total = Soles(totalCentimos),
    lineas = lineas.map { it.aLinea() },
)

fun CambioFila.aCambio() = CambioDeEstado(
    desde = desde?.let { EstadoPedido.deSlug(it) },
    hasta = EstadoPedido.deSlug(hasta) ?: EstadoPedido.POR_VALIDAR,
    nota = nota,
    actor = actor,
    fecha = fecha,
)

fun MovimientoConNombre.aMovimiento() = MovimientoDeStock(
    productoId = productoId,
    productoNombre = productoNombre,
    delta = delta,
    motivo = motivo,
    fecha = fecha,
)

fun VentaDiaFila.aVenta() = VentaDelDia(
    dia = dia,
    total = Soles(totalCentimos),
    pedidos = pedidos,
)
