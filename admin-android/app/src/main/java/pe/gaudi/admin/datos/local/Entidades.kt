package pe.gaudi.admin.datos.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Las tablas, con los mismos nombres en castellano que en Postgres.
 *
 * Dos decisiones que se repiten en todas:
 *
 * - El dinero va en columnas `...Centimos` de tipo entero. El porqué está en
 *   modelo/Dinero.kt. Room guarda Long sin convertidores y SQLite suma enteros
 *   sin sorpresas.
 * - Los enumerados viajan como su slug en texto, el mismo que usa la tienda.
 *   Guardar el ordinal haría que insertar un estado nuevo en medio del enum
 *   reinterpretara silenciosamente los pedidos ya guardados.
 */

@Entity(
    tableName = "productos",
    indices = [
        Index(value = ["sku"], unique = true),
        Index(value = ["categoria"]),
        Index(value = ["marca"]),
        Index(value = ["busqueda"]),
    ],
)
data class ProductoFila(
    @PrimaryKey val id: String,
    val sku: String,
    val nombre: String,
    val nombreCorto: String,
    val marca: String,
    val categoria: String,
    val origen: String,
    val precioCentimos: Long,
    val precioEstimado: Boolean,
    val costoCentimos: Long?,
    val stock: Int,
    val stockMinimo: Int,
    val garantiaMeses: Int,
    val vendidos: Int,
    /**
     * Nombre, SKU, marca y categoría en minúsculas y sin tildes.
     *
     * El LIKE de SQLite solo ignora mayúsculas en ASCII: con la columna cruda,
     * buscar "bujia" no encuentra "Bujía" y buscar "BUJÍA" tampoco. Esta
     * columna existe para que la búsqueda del almacén funcione escribiendo
     * rápido y sin tildes, que es como se escribe en un móvil.
     */
    val busqueda: String,
)

@Entity(
    tableName = "pedidos",
    indices = [Index(value = ["estado"]), Index(value = ["fecha"])],
)
data class PedidoFila(
    @PrimaryKey val numero: String,
    val fecha: Long,
    val cliente: String,
    val documentoCliente: String,
    val comprobante: String,
    val metodoPago: String,
    val estado: String,
    val subtotalCentimos: Long,
    val descuentoCentimos: Long,
    val envioCentimos: Long,
    val totalCentimos: Long,
)

@Entity(
    tableName = "lineas_de_pedido",
    foreignKeys = [
        ForeignKey(
            entity = PedidoFila::class,
            parentColumns = ["numero"],
            childColumns = ["pedidoNumero"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["pedidoNumero"])],
)
data class LineaFila(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pedidoNumero: String,
    /**
     * Sin clave externa a productos a propósito: la línea guarda el SKU, el
     * nombre y el precio del momento de la compra. Si mañana el producto se
     * borra del catálogo o cambia de precio, el pedido tiene que seguir
     * diciendo qué se vendió y a cuánto.
     */
    val productoId: String,
    val sku: String,
    val nombre: String,
    val cantidad: Int,
    val precioUnitarioCentimos: Long,
)

@Entity(
    tableName = "movimientos_de_stock",
    indices = [Index(value = ["productoId"]), Index(value = ["fecha"])],
)
data class MovimientoFila(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productoId: String,
    val delta: Int,
    val motivo: String,
    val fecha: Long,
)

@Entity(
    tableName = "cambios_de_pedido",
    indices = [Index(value = ["pedidoNumero"])],
)
data class CambioFila(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pedidoNumero: String,
    val desde: String?,
    val hasta: String,
    val nota: String?,
    val actor: String,
    val fecha: Long,
)
