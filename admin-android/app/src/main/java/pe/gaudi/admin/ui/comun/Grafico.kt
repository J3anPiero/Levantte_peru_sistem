package pe.gaudi.admin.ui.comun

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import pe.gaudi.admin.modelo.VentaDelDia
import pe.gaudi.admin.ui.tema.Apagado
import pe.gaudi.admin.ui.tema.Linea
import pe.gaudi.admin.ui.tema.Rojo
import pe.gaudi.admin.ui.tema.Tinta

/**
 * Las ventas de los últimos catorce días, en barras.
 *
 * Tres decisiones que no se ven:
 *
 * - **Se puede tocar una barra.** En la web basta pasar el cursor; en un móvil
 *   no hay cursor, así que sin esto el gráfico sería una forma bonita de la que
 *   no se puede sacar ni una cifra. Al tocar, el pie cambia y dice el día, el
 *   importe y los pedidos.
 * - **El día con más ventas va en rojo.** Es la pregunta que de verdad se hace
 *   quien mira esto ("¿cuál fue el mejor día?") y resolverla con un color
 *   ahorra comparar catorce alturas parecidas.
 * - **Todo el bloque lleva una descripción para lectores de pantalla.** Catorce
 *   rectángulos sin texto no son un gráfico para quien no los ve. En la web
 *   esto se resolvió con una lista oculta; aquí, con una descripción que
 *   resume el periodo, el total y el mejor día.
 */
@Composable
fun GraficoDeVentas(
    serie: List<VentaDelDia>,
    modifier: Modifier = Modifier,
) {
    if (serie.isEmpty()) return

    val maximo = serie.maxOf { it.total.centimos }.coerceAtLeast(1)
    val mejor = serie.maxByOrNull { it.total.centimos }
    val total = serie.fold(0L) { a, v -> a + v.total.centimos }
    var elegido by remember(serie) { mutableStateOf<VentaDelDia?>(null) }

    val descripcion = remember(serie) {
        val m = mejor
        "Ventas de los últimos ${serie.size} días: " +
            "${pe.gaudi.admin.modelo.Soles(total)} en total" +
            if (m != null && m.pedidos > 0) {
                ". El mejor día fue ${m.etiquetaCorta} con ${m.total}."
            } else {
                "."
            }
    }

    Column(modifier.semantics { contentDescription = descripcion }) {
        Row(
            Modifier.fillMaxWidth().height(116.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            serie.forEach { dia ->
                val esMejor = dia.pedidos > 0 && dia === mejor
                val estaElegido = dia === elegido
                // Una fracción mínima para que un día sin ventas siga teniendo
                // una marca tocable: una barra de altura cero no se puede
                // pulsar y parece que falta el día.
                val fraccion = (dia.total.centimos.toFloat() / maximo).coerceAtLeast(0.02f)

                Column(
                    Modifier.weight(1f).fillMaxHeight().clickable {
                        elegido = if (estaElegido) null else dia
                    },
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fraccion)
                            .background(
                                when {
                                    estaElegido -> Rojo
                                    esMejor -> Rojo.copy(alpha = 0.72f)
                                    dia.pedidos == 0 -> Linea
                                    else -> Tinta
                                },
                                RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                            ),
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(serie.first().etiquetaCorta, style = MaterialTheme.typography.labelSmall, color = Apagado)
            Text(serie.last().etiquetaCorta, style = MaterialTheme.typography.labelSmall, color = Apagado)
        }

        Spacer(Modifier.height(8.dp))
        val pie = elegido
        Box(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            Text(
                text = when {
                    pie == null -> "Toca una barra para ver el día"
                    pie.pedidos == 0 -> "${pie.etiquetaCorta} · sin ventas"
                    else -> "${pie.etiquetaCorta} · ${pie.total} · ${pie.pedidos} ${if (pie.pedidos == 1) "pedido" else "pedidos"}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (pie == null) Apagado else Tinta,
            )
        }
    }
}
