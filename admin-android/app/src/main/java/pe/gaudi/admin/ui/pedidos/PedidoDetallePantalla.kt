package pe.gaudi.admin.ui.pedidos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pe.gaudi.admin.datos.PedidoConDetalle
import pe.gaudi.admin.modelo.EstadoPedido
import pe.gaudi.admin.modelo.Igv
import pe.gaudi.admin.modelo.Soles
import pe.gaudi.admin.ui.comun.Cargando
import pe.gaudi.admin.ui.comun.FilaDeDato
import pe.gaudi.admin.ui.comun.PildoraDeEstado
import pe.gaudi.admin.ui.comun.Rotulo
import pe.gaudi.admin.ui.comun.Tarjeta
import pe.gaudi.admin.ui.comun.Vacio
import pe.gaudi.admin.ui.comun.coloresDe
import pe.gaudi.admin.ui.comun.cuando
import pe.gaudi.admin.ui.tema.Apagado
import pe.gaudi.admin.ui.tema.Granate
import pe.gaudi.admin.ui.tema.Linea
import pe.gaudi.admin.ui.tema.Verde

@Composable
fun PedidoDetallePantalla(
    detalle: PedidoConDetalle?,
    cargando: Boolean,
    alCambiar: (EstadoPedido, String?) -> Unit,
) {
    if (detalle == null) {
        if (cargando) Cargando() else {
            Vacio(
                titulo = "Ese pedido no está",
                explicacion = "Puede que se haya borrado o que los datos se hayan vuelto a traer de la tienda.",
                icono = Icons.Filled.SearchOff,
            )
        }
        return
    }

    val p = detalle.pedido
    var confirmarCancelacion by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.numero, style = MaterialTheme.typography.headlineSmall)
                        Text(cuando(p.fecha), style = MaterialTheme.typography.bodySmall, color = Apagado)
                    }
                    PildoraDeEstado(p.estado)
                }

                Spacer(Modifier.height(12.dp))
                Divider(color = Linea)
                Spacer(Modifier.height(8.dp))

                FilaDeDato("Cliente", p.cliente)
                if (p.documentoCliente.isNotBlank()) {
                    FilaDeDato("Documento", p.documentoCliente)
                }
                FilaDeDato("Comprobante", p.comprobante.etiqueta)
                FilaDeDato("Pago", p.metodoPago.ifBlank { "Sin registrar" })
            }
        }

        item {
            Tarjeta {
                Rotulo("Detalle · ${p.lineas.size} ${if (p.lineas.size == 1) "línea" else "líneas"}")
                Spacer(Modifier.height(8.dp))
                p.lineas.forEach { linea ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                linea.nombre,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${linea.sku} · ${linea.cantidad} × ${linea.precioUnitario}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Apagado,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            linea.importe.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Divider(color = Linea)
                Spacer(Modifier.height(6.dp))

                FilaDeDato("Subtotal", p.subtotal.toString())
                if (p.descuento.centimos > 0) {
                    FilaDeDato("Descuento", "− ${p.descuento}", colorDelValor = Verde)
                }
                FilaDeDato("Envío", if (p.envio.centimos == 0L) "Gratis" else p.envio.toString())

                Spacer(Modifier.height(4.dp))
                Divider(color = Linea)
                Spacer(Modifier.height(4.dp))

                FilaDeDato("Total", p.total.toString(), fuerte = true)
                /*
                 * El desglose del IGV va aquí porque es lo que hay que
                 * copiar al comprobante, y porque cuadrarlo a mano desde el
                 * total es justo donde se cometen los errores. Se calcula
                 * hacia atrás: los precios de la tienda ya lo incluyen.
                 */
                FilaDeDato("Base imponible", Igv.base(p.total).toString())
                FilaDeDato("IGV 18 %", Igv.impuesto(p.total).toString())
            }
        }

        if (detalle.historial.isNotEmpty()) {
            item {
                Tarjeta {
                    Rotulo("Historial")
                    Spacer(Modifier.height(10.dp))
                    detalle.historial.forEach { cambio ->
                        Row(verticalAlignment = Alignment.Top) {
                            Box(
                                Modifier
                                    .padding(top = 5.dp)
                                    .size(7.dp)
                                    .background(coloresDe(cambio.hasta).first, CircleShape),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f).padding(bottom = 10.dp)) {
                                Text(
                                    if (cambio.desde == null) {
                                        cambio.hasta.etiqueta
                                    } else {
                                        "${cambio.desde.etiqueta} → ${cambio.hasta.etiqueta}"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    "${cuando(cambio.fecha)} · ${cambio.actor}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Apagado,
                                )
                                if (!cambio.nota.isNullOrBlank()) {
                                    Text(
                                        cambio.nota,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Apagado,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            val siguiente = p.estado.siguiente
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (siguiente != null) {
                    Button(
                        onClick = { alCambiar(siguiente, null) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(p.estado.accion ?: "Avanzar") }
                }

                if (p.estado.abierto) {
                    OutlinedButton(
                        onClick = { confirmarCancelacion = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Granate),
                    ) { Text("Cancelar el pedido") }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "Este pedido está ${p.estado.etiqueta.lowercase()}. Para reabrirlo hay que usar el panel web.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Apagado,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }
    }

    /*
     * Cancelar es el único cambio que pide confirmación. El resto avanza la
     * cola y se puede deshacer siguiendo adelante; cancelar saca el pedido de
     * la vista del cliente y no se reabre desde el móvil. Pedir confirmación en
     * cada paso de una cola de veinte pedidos es lo que lleva a la gente a
     * dejar de actualizar los estados.
     */
    if (confirmarCancelacion) {
        AlertDialog(
            onDismissRequest = { confirmarCancelacion = false },
            title = { Text("¿Cancelar ${p.numero}?") },
            text = {
                Text(
                    "El cliente deja de verlo como activo y no se puede reabrir desde la app. " +
                        "Si ya se cobró, la devolución se gestiona aparte.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarCancelacion = false
                    alCambiar(EstadoPedido.CANCELADO, "Cancelado desde la app")
                }) { Text("Sí, cancelar", color = Granate) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarCancelacion = false }) { Text("No") }
            },
        )
    }
}
