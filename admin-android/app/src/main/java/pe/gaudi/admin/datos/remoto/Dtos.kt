package pe.gaudi.admin.datos.remoto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Lo que manda la tienda, tal cual.
 *
 * Los nombres están en inglés porque son los del JSON de
 * src/app/api/volcado-datos/route.ts, y renombrarlos aquí a castellano
 * obligaría a poner un @SerialName en cada campo para no ganar nada: estos
 * objetos no salen de este paquete. La traducción al vocabulario de la app
 * ocurre una sola vez, en Sincronizador.
 *
 * Todo lo que puede faltar lleva valor por defecto, y el parseador va con
 * `ignoreUnknownKeys`. La alternativa es que añadir un campo en la tienda
 * rompa la app en el almacén.
 */

@Serializable
data class VolcadoDto(
    val brands: List<MarcaDto> = emptyList(),
    val categories: List<CategoriaDto> = emptyList(),
    val products: List<ProductoDto> = emptyList(),
    val orders: List<PedidoDto> = emptyList(),
)

@Serializable
data class MarcaDto(
    val id: String,
    val name: String,
    val type: String = "alternativo",
)

@Serializable
data class CategoriaDto(
    val id: String,
    val name: String,
)

@Serializable
data class ProductoDto(
    val id: String,
    val sku: String,
    val name: String,
    val shortName: String? = null,
    val brandId: String,
    val categoryId: String,
    val type: String = "alternativo",
    val price: Double = 0.0,
    val cost: Double? = null,
    val priceEstimated: Boolean = false,
    val stock: Int = 0,
    val stockMin: Int = 0,
    val warrantyMonths: Int = 0,
    val soldCount: Int = 0,
)

@Serializable
data class PedidoDto(
    val number: String,
    /** ISO-8601, como lo serializa `Date.prototype.toISOString`. */
    val date: String,
    val customer: String,
    val invoiceType: String = "boleta",
    val paymentMethod: String = "",
    val status: String = "por_validar",
    val items: List<LineaDto> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val shipping: Double = 0.0,
    val total: Double = 0.0,
)

@Serializable
data class LineaDto(
    @SerialName("productId") val productoId: String = "",
    val sku: String = "",
    val name: String = "",
    val qty: Int = 1,
    val unitPrice: Double = 0.0,
)
