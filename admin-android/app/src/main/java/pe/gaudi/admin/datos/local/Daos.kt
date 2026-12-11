package pe.gaudi.admin.datos.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/*
 * Las consultas.
 *
 * Casi todas devuelven Flow: Room vuelve a ejecutarlas cuando cambia una tabla
 * de las que leen, y Compose repinta. Por eso ajustar el stock de un producto
 * actualiza la lista, el contador de stock crítico y el resumen sin que nadie
 * tenga que acordarse de refrescarlos.
 *
 * Las agregaciones se hacen en SQL y no en Kotlin. Con 40 productos de maqueta
 * da igual, con los 197 de la tienda también, pero traer todos los pedidos al
 * móvil para contarlos es el error que luego no se nota hasta que hay 20 000.
 */

/** Cuántos pedidos hay en un estado. */
data class ConteoDeEstado(val estado: String, val cuantos: Int)

/** Un día del gráfico, tal como lo agrupa SQLite. */
data class VentaDiaFila(val dia: String, val totalCentimos: Long, val pedidos: Int)

@Dao
interface ProductoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(filas: List<ProductoFila>)

    @Query("SELECT COUNT(*) FROM productos")
    suspend fun cuantos(): Int

    @Query("SELECT * FROM productos WHERE id = :id")
    fun porId(id: String): Flow<ProductoFila?>

    @Query("SELECT * FROM productos WHERE id = :id")
    suspend fun leer(id: String): ProductoFila?

    /**
     * El buscador de la pantalla de productos.
     *
     * Los tres filtros van en una sola consulta con el patrón
     * `:bandera = 0 OR condición`, en vez de montar el SQL a mano según lo que
     * esté activo. Una consulta fija es una consulta que Room valida al
     * compilar y que SQLite puede planificar una vez.
     */
    @Query(
        """
        SELECT * FROM productos
        WHERE (:texto = '' OR busqueda LIKE '%' || :texto || '%')
          AND (:soloBajoMinimo = 0 OR stock <= stockMinimo)
          AND (:soloSinPrecio = 0 OR precioEstimado = 1)
        ORDER BY
          CASE WHEN :ordenarPorStock = 1
               THEN CAST(stock AS REAL) / CASE WHEN stockMinimo = 0 THEN 1 ELSE stockMinimo END
               ELSE 0 END ASC,
          nombre ASC
        """,
    )
    fun buscar(
        texto: String,
        soloBajoMinimo: Int,
        soloSinPrecio: Int,
        ordenarPorStock: Int,
    ): Flow<List<ProductoFila>>

    /**
     * Los productos por debajo del mínimo, el más urgente primero.
     *
     * Urgente no es "menos unidades": es menos unidades *en proporción a su
     * mínimo*. Una pieza con 2 de un mínimo de 20 se agota antes que otra con
     * 3 de un mínimo de 4, aunque tenga más unidades.
     */
    @Query(
        """
        SELECT * FROM productos
        WHERE stock <= stockMinimo
        ORDER BY CAST(stock AS REAL) / CASE WHEN stockMinimo = 0 THEN 1 ELSE stockMinimo END ASC
        LIMIT :limite
        """,
    )
    fun bajoMinimo(limite: Int): Flow<List<ProductoFila>>

    @Query("SELECT COUNT(*) FROM productos WHERE stock <= stockMinimo")
    fun cuantosBajoMinimo(): Flow<Int>

    @Query("SELECT COUNT(*) FROM productos WHERE precioEstimado = 1")
    fun cuantosSinPrecio(): Flow<Int>

    @Query("SELECT DISTINCT categoria FROM productos ORDER BY categoria ASC")
    fun categorias(): Flow<List<String>>

    /**
     * Suma o resta unidades en una sola sentencia.
     *
     * `stock = stock + :delta` en vez de leer y escribir: si dos personas
     * reponen la misma pieza a la vez, leer primero haría que una de las dos
     * sumas se perdiera. El `AND stock + :delta >= 0` es el que impide dejar
     * el stock en negativo, y devuelve 0 filas afectadas cuando lo impide,
     * que es cómo el repositorio se entera.
     */
    @Query("UPDATE productos SET stock = stock + :delta WHERE id = :id AND stock + :delta >= 0")
    suspend fun sumarStock(id: String, delta: Int): Int

    @Query("UPDATE productos SET precioCentimos = :centimos, precioEstimado = 0 WHERE id = :id")
    suspend fun fijarPrecio(id: String, centimos: Long): Int

    @Query("DELETE FROM productos")
    suspend fun borrarTodo()
}

@Dao
interface PedidoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardar(filas: List<PedidoFila>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun guardarLineas(filas: List<LineaFila>)

    @Query("SELECT COUNT(*) FROM pedidos")
    suspend fun cuantos(): Int

    @Query(
        """
        SELECT * FROM pedidos
        WHERE (:estado = '' OR estado = :estado)
          AND (:soloAbiertos = 0 OR estado NOT IN ('entregado', 'cancelado'))
        ORDER BY fecha DESC
        LIMIT :limite
        """,
    )
    fun listar(estado: String, soloAbiertos: Int, limite: Int): Flow<List<PedidoFila>>

    @Query("SELECT * FROM pedidos WHERE numero = :numero")
    fun porNumero(numero: String): Flow<PedidoFila?>

    @Query("SELECT * FROM pedidos WHERE numero = :numero")
    suspend fun leer(numero: String): PedidoFila?

    @Query("SELECT * FROM lineas_de_pedido WHERE pedidoNumero = :numero ORDER BY id ASC")
    fun lineasDe(numero: String): Flow<List<LineaFila>>

    @Query("SELECT * FROM lineas_de_pedido WHERE pedidoNumero IN (:numeros)")
    suspend fun lineasDeVarios(numeros: List<String>): List<LineaFila>

    @Query("SELECT estado, COUNT(*) AS cuantos FROM pedidos GROUP BY estado")
    fun conteoPorEstado(): Flow<List<ConteoDeEstado>>

    /**
     * Ventas agrupadas por día peruano.
     *
     * El desplazamiento va escrito, `'-5 hours'`, y no `'localtime'`. Dos
     * razones. Sin desplazamiento, SQLite agrupa en UTC y todo lo vendido
     * después de las siete de la tarde cuenta para el día siguiente: un cierre
     * de caja que no cuadra con la jornada no sirve de nada. Y con
     * `'localtime'` el corte lo pondría la zona configurada en el teléfono, que
     * puede no ser la del negocio —un equipo recién reseteado se queda en UTC—,
     * de modo que el gráfico y el "hoy" que calcula la app dejarían de hablar
     * del mismo día. Perú no tiene horario de verano, así que UTC-5 es exacto
     * todo el año y no depende de cómo esté puesto el reloj del aparato.
     */
    @Query(
        """
        SELECT strftime('%Y-%m-%d', fecha / 1000, 'unixepoch', '-5 hours') AS dia,
               SUM(totalCentimos) AS totalCentimos,
               COUNT(*) AS pedidos
        FROM pedidos
        WHERE estado != 'cancelado' AND fecha >= :desde
        GROUP BY dia
        ORDER BY dia ASC
        """,
    )
    fun ventasPorDia(desde: Long): Flow<List<VentaDiaFila>>

    @Query("UPDATE pedidos SET estado = :estado WHERE numero = :numero")
    suspend fun fijarEstado(numero: String, estado: String): Int

    @Insert
    suspend fun anotarCambio(fila: CambioFila)

    @Query("SELECT * FROM cambios_de_pedido WHERE pedidoNumero = :numero ORDER BY fecha ASC, id ASC")
    fun historialDe(numero: String): Flow<List<CambioFila>>

    @Query("DELETE FROM pedidos")
    suspend fun borrarTodo()
}

@Dao
interface MovimientoDao {

    @Insert
    suspend fun anotar(fila: MovimientoFila)

    @Query(
        """
        SELECT m.productoId AS productoId,
               COALESCE(p.nombreCorto, 'Producto ' || m.productoId) AS productoNombre,
               m.delta AS delta,
               m.motivo AS motivo,
               m.fecha AS fecha
        FROM movimientos_de_stock m
        LEFT JOIN productos p ON p.id = m.productoId
        ORDER BY m.fecha DESC, m.id DESC
        LIMIT :limite
        """,
    )
    fun ultimos(limite: Int): Flow<List<MovimientoConNombre>>

    @Query("DELETE FROM movimientos_de_stock")
    suspend fun borrarTodo()
}

/** Un movimiento ya cruzado con el nombre del producto, para la lista. */
data class MovimientoConNombre(
    val productoId: String,
    val productoNombre: String,
    val delta: Int,
    val motivo: String,
    val fecha: Long,
)
