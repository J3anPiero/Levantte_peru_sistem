package pe.gaudi.admin.ui.resumen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pe.gaudi.admin.modelo.Pedido
import pe.gaudi.admin.modelo.Producto
import pe.gaudi.admin.ui.comun.FilaDeDato
import pe.gaudi.admin.ui.comun.GraficoDeVentas
import pe.gaudi.admin.ui.comun.PildoraDeEstado
import pe.gaudi.admin.ui.comun.Rotulo
import pe.gaudi.admin.ui.comun.Tarjeta
import pe.gaudi.admin.ui.comun.TarjetaDeCifra
import pe.gaudi.admin.ui.comun.Vacio
import pe.gaudi.admin.ui.comun.cuando
import pe.gaudi.admin.ui.comun.hoyEnPalabras
import pe.gaudi.admin.ui.tema.Ambar
import pe.gaudi.admin.ui.tema.AmbarSuave
import pe.gaudi.admin.ui.tema.Apagado
import pe.gaudi.admin.ui.tema.Granate
import pe.gaudi.admin.ui.tema.Linea
import pe.gaudi.admin.ui.tema.Rojo
import pe.gaudi.admin.ui.tema.Verde

@Composable
fun ResumenPantalla(
    estado: EstadoDelResumen,
    alAvanzar: (Pedido) -> Unit,
    alReponer: (Producto, Int) -> Unit,
    alVerPedido: (String) -> Unit,
    alVerTodosLosPedidos: () -> Unit,
    alVerProductos: () -> Unit,
) {
    val r = estado.resumen

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(hoyEnPalabras(), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    // Decirlo en voz alta: una cifra sintética que se toma por
                    // real es peor que no tener cifra.
                    if (estado.datosDeLaTienda) {
                        "Datos traídos de la tienda"
                    } else {
                        "Datos de muestra · no son ventas reales"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (estado.datosDeLaTienda) Verde else Ambar,
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val variacion = r.variacion
                TarjetaDeCifra(
                    rotulo = "Ventas de hoy",
                    cifra = r.ventasDeHoy.toString(),
                    pie = when {
                        variacion == null -> "Ayer no hubo ventas"
                        variacion >= 0 -> "+$variacion % vs. ayer"
                        else -> "$variacion % vs. ayer"
                    },
                    icono = when {
                        variacion == null -> null
                        variacion >= 0 -> Icons.Filled.TrendingUp
                        else -> Icons.Filled.TrendingDown
                    },
                    colorDeCifra = pe.gaudi.admin.ui.tema.Tinta,
                    modifier = Modifier.weight(1f),
                )
                TarjetaDeCifra(
                    rotulo = "Pendientes",
                    cifra = r.pedidosAbiertos.toString(),
                    pie = "${r.porPreparar} por preparar · ${r.enCamino} en camino",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TarjetaDeCifra(
                    rotulo = "Ticket promedio",
                    cifra = r.ticketPromedio.toString(),
                    pie = "${r.pedidosEnCatorceDias} pedidos en 14 días",
                    modifier = Modifier.weight(1f),
                )
                TarjetaDeCifra(
                    rotulo = "Stock crítico",
                    cifra = r.productosBajoMinimo.toString(),
                    pie = "Por debajo del mínimo",
                    colorDeCifra = if (r.productosBajoMinimo > 0) Ambar else Verde,
                    acento = if (r.productosBajoMinimo > 0) Ambar.copy(alpha = 0.35f) else null,
                    fondo = if (r.productosBajoMinimo > 0) AmbarSuave else null,
                    icono = if (r.productosBajoMinimo > 0) Icons.Filled.WarningAmber else null,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (r.preciosPendientes > 0) {
            item {
                Tarjeta(acento = Ambar.copy(alpha = 0.35f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.WarningAmber, null, tint = Ambar, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${r.preciosPendientes} productos sin precio cargado",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "Tienen un precio de marcador. No se puede publicar el catálogo así.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Apagado,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = alVerProductos, modifier = Modifier.fillMaxWidth()) {
                        Text("Ver y cargar precios")
                    }
                }
            }
        }

        item {
            Tarjeta {
                Rotulo("Ventas · últimos 14 días")
                Spacer(Modifier.height(4.dp))
                Text(
                    "${r.totalEnCatorceDias} en total",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(12.dp))
                GraficoDeVentas(r.serie)
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Cola de trabajo", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = alVerTodosLosPedidos) { Text("Ver todos") }
            }
        }

        if (estado.listo && estado.cola.isEmpty()) {
            item {
                Tarjeta {
                    Vacio(
                        titulo = "Nada pendiente",
                        explicacion = "Todos los pedidos están entregados o cancelados.",
                        icono = Icons.Filled.ReceiptLong,
                    )
                }
            }
        }

        items(estado.cola, key = { it.numero }) { pedido ->
            FilaDeCola(pedido, alAvanzar = alAvanzar, alAbrir = { alVerPedido(pedido.numero) })
        }

        if (estado.critico.isNotEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Hay que reponer", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = alVerProductos) { Text("Inventario") }
                }
            }

            items(estado.critico, key = { it.id }) { producto ->
                FilaDeReposicion(producto, alReponer = alReponer)
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun FilaDeCola(
    pedido: Pedido,
    alAvanzar: (Pedido) -> Unit,
    alAbrir: () -> Unit,
) {
    Tarjeta(relleno = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(pedido.numero, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.width(8.dp))
                    PildoraDeEstado(pedido.estado)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    pedido.cliente,
                    style = MaterialTheme.typography.bodySmall,
                    color = Apagado,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${pedido.total} · ${pedido.unidades} ${if (pedido.unidades == 1) "unidad" else "unidades"} · ${cuando(pedido.fecha)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Apagado,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val accion = pedido.estado.accion
            if (accion != null) {
                androidx.compose.material3.Button(
                    onClick = { alAvanzar(pedido) },
                    modifier = Modifier.weight(1f),
                ) { Text(accion) }
            }
            OutlinedButton(
                onClick = alAbrir,
                modifier = if (accion == null) Modifier.fillMaxWidth() else Modifier,
            ) { Text("Detalle") }
        }
    }
}

@Composable
private fun FilaDeReposicion(
    producto: Producto,
    alReponer: (Producto, Int) -> Unit,
) {
    Tarjeta(
        relleno = 12.dp,
        acento = if (producto.agotado) Granate.copy(alpha = 0.3f) else Linea,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    producto.nombreCorto,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${producto.sku} · ${producto.marca}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Apagado,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    producto.stock.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (producto.agotado) Granate else if (producto.critico) Rojo else Ambar,
                )
                Text(
                    "mín. ${producto.stockMinimo}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Apagado,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Los saltos que de verdad se usan al recibir mercadería: una caja
            // suele traer cinco o diez. Que pulsar "+1" doce veces sea posible
            // no lo hace razonable.
            listOf(1, 5, 10).forEach { cuantos ->
                OutlinedButton(
                    onClick = { alReponer(producto, cuantos) },
                    modifier = Modifier.weight(1f),
                ) { Text("+$cuantos") }
            }
        }
    }
}
