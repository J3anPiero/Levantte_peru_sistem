package pe.gaudi.admin.datos

import kotlinx.coroutines.flow.Flow
import pe.gaudi.admin.modelo.CambioDeEstado
import pe.gaudi.admin.modelo.EstadoPedido
import pe.gaudi.admin.modelo.MovimientoDeStock
import pe.gaudi.admin.modelo.Pedido
import pe.gaudi.admin.modelo.Producto
import pe.gaudi.admin.modelo.Resumen
import pe.gaudi.admin.modelo.Soles

/*
 * La única puerta por la que la interfaz pide datos.
 *
 * Existe para que cambiar de dónde vienen no obligue a tocar ninguna pantalla.
 * Hoy hay una implementación sola —Room con datos sintéticos— y eso es a
 * propósito: la app tiene que poder enseñarse y usarse sin servidor. Cuando la
 * tienda exponga sus endpoints de administración, la implementación que habla
 * con ella (RepositorioRemoto) entra por aquí y las pantallas no se enteran.
 *
 * Qué pide esta interfaz, y por qué así:
 *
 * - Las lecturas son Flow, no funciones suspend. Una pantalla de almacén tiene
 *   que reflejar lo que acaba de escribir la de al lado sin que nadie tire de
 *   refrescar.
 * - Las escrituras son suspend y devuelven Resultado. Fallan de verdad —stock
 *   que quedaría negativo, pedido que ya no existe— y el fallo se enseña.
 * - No hay un `sincronizar()`. Cuando lo haya tendrá que decidir qué gana si
 *   el móvil y el servidor cambiaron lo mismo, y eso es una decisión del
 *   negocio, no un detalle de implementación: no se inventa por adelantado.
 */
interface Repositorio {

    /* ------------------------------------------------------------ lecturas -- */

    fun resumen(): Flow<Resumen>

    fun pedidos(filtro: FiltroDePedidos): Flow<List<Pedido>>

    /** El pedido con sus líneas y su historial, o null si no existe. */
    fun pedido(numero: String): Flow<PedidoConDetalle?>

    fun productos(filtro: FiltroDeProductos): Flow<List<Producto>>

    fun producto(id: String): Flow<Producto?>

    fun stockCritico(limite: Int = 12): Flow<List<Producto>>

    fun movimientos(limite: Int = 40): Flow<List<MovimientoDeStock>>

    fun categorias(): Flow<List<String>>

    /* ---------------------------------------------------------- escrituras -- */

    suspend fun cambiarEstado(numero: String, nuevo: EstadoPedido, nota: String? = null): Resultado<Unit>

    /** Devuelve el stock que quedó. */
    suspend fun ajustarStock(productoId: String, delta: Int, motivo: String): Resultado<Int>

    suspend fun fijarPrecio(productoId: String, precio: Soles): Resultado<Unit>

    /* ------------------------------------------------------------ maqueta -- */

    /**
     * Vuelve a dejar los datos sintéticos como recién instalados.
     *
     * Es una función de la maqueta, no del producto: sirve para enseñar la app
     * dos veces seguidas sin que la segunda tenga los estados ya cambiados.
     * Cuando entre el repositorio remoto, aquí no habrá nada que sembrar.
     */
    suspend fun resembrar(): Resultado<Unit>
}

data class FiltroDePedidos(
    val estado: EstadoPedido? = null,
    val soloAbiertos: Boolean = false,
    val limite: Int = 200,
)

data class FiltroDeProductos(
    val texto: String = "",
    val soloBajoMinimo: Boolean = false,
    val soloSinPrecio: Boolean = false,
) {
    /** Lo urgente primero cuando se está mirando lo que falta reponer. */
    val ordenarPorStock: Boolean get() = soloBajoMinimo
}

data class PedidoConDetalle(
    val pedido: Pedido,
    val historial: List<CambioDeEstado>,
)
