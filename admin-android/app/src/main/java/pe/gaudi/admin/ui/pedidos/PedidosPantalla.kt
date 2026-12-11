package pe.gaudi.admin.ui.pedidos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pe.gaudi.admin.modelo.EstadoPedido
import pe.gaudi.admin.modelo.Pedido
import pe.gaudi.admin.ui.comun.PildoraDeEstado
import pe.gaudi.admin.ui.comun.Tarjeta
import pe.gaudi.admin.ui.comun.Vacio
import pe.gaudi.admin.ui.comun.cuando
import pe.gaudi.admin.ui.comun.diaRelativo
import pe.gaudi.admin.ui.tema.Apagado
import pe.gaudi.admin.ui.tema.RojoSuave

@Composable
fun PedidosPantalla(
    estado: EstadoDeLosPedidos,
    alFiltrar: (EstadoPedido?) -> Unit,
    alAvanzar: (Pedido) -> Unit,
    alAbrir: (String) -> Unit,
) {
    Column {
        // Los filtros, con el recuento dentro de cada uno. Un filtro que no
        // dice cuántos hay obliga a tocarlo para descubrir que está vacío.
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            item {
                FilterChip(
                    selected = estado.filtro == null,
                    onClick = { alFiltrar(null) },
                    label = { Text("Todos · ${estado.conteos.values.sum()}") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = RojoSuave),
                )
            }
            items(EstadoPedido.entries.toList()) { e ->
                val cuantos = estado.conteos[e] ?: 0
                FilterChip(
                    selected = estado.filtro == e,
                    onClick = { alFiltrar(if (estado.filtro == e) null else e) },
                    label = { Text("${e.etiqueta} · $cuantos") },
                    enabled = cuantos > 0 || estado.filtro == e,
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = RojoSuave),
                )
            }
        }

        if (estado.listo && estado.lista.isEmpty()) {
            Vacio(
                titulo = if (estado.filtro == null) "No hay pedidos" else "Nada en ${estado.filtro.etiqueta.lowercase()}",
                explicacion = if (estado.filtro == null) {
                    "Cuando entre un pedido en la tienda aparecerá aquí."
                } else {
                    "Prueba con otro filtro o quítalo para ver todos."
                },
                icono = Icons.Filled.ReceiptLong,
            )
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // Cabecera por día: en una cola de doscientos pedidos, saber dónde
            // empieza "hoy" es lo primero que se busca.
            var ultimoDia: String? = null
            estado.lista.forEach { pedido ->
                val dia = diaRelativo(pedido.fecha)
                if (dia != ultimoDia) {
                    ultimoDia = dia
                    item(key = "dia-$dia-${pedido.numero}") {
                        Text(
                            dia,
                            style = MaterialTheme.typography.labelSmall,
                            color = Apagado,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                        )
                    }
                }
                item(key = pedido.numero) {
                    FilaDePedido(pedido, alAvanzar = alAvanzar, alAbrir = { alAbrir(pedido.numero) })
                }
            }
        }
    }
}

@Composable
private fun FilaDePedido(
    pedido: Pedido,
    alAvanzar: (Pedido) -> Unit,
    alAbrir: () -> Unit,
) {
    Tarjeta(relleno = 12.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(pedido.numero, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.width(8.dp))
                    PildoraDeEstado(pedido.estado)
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    pedido.cliente,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${pedido.comprobante.etiqueta} · ${pedido.metodoPago}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Apagado,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    cuando(pedido.fecha),
                    style = MaterialTheme.typography.bodySmall,
                    color = Apagado,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(pedido.total.toString(), style = MaterialTheme.typography.titleMedium)
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val accion = pedido.estado.accion
            if (accion != null) {
                Button(onClick = { alAvanzar(pedido) }, modifier = Modifier.weight(1f)) {
                    Text(accion)
                }
            }
            OutlinedButton(
                onClick = alAbrir,
                modifier = if (accion == null) Modifier.fillMaxWidth() else Modifier,
            ) { Text("Detalle") }
        }
    }
}
