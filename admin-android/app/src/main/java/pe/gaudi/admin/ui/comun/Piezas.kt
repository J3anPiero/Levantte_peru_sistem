package pe.gaudi.admin.ui.comun

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.gaudi.admin.modelo.EstadoPedido
import pe.gaudi.admin.ui.tema.Ambar
import pe.gaudi.admin.ui.tema.AmbarSuave
import pe.gaudi.admin.ui.tema.Apagado
import pe.gaudi.admin.ui.tema.Granate
import pe.gaudi.admin.ui.tema.GranateSuave
import pe.gaudi.admin.ui.tema.Linea
import pe.gaudi.admin.ui.tema.Papel
import pe.gaudi.admin.ui.tema.Rojo
import pe.gaudi.admin.ui.tema.RojoSuave
import pe.gaudi.admin.ui.tema.Tinta
import pe.gaudi.admin.ui.tema.Verde
import pe.gaudi.admin.ui.tema.VerdeSuave

/* Las piezas que se repiten en más de una pantalla. */

/** La tarjeta blanca con borde fino que usa toda la app. */
@Composable
fun Tarjeta(
    modifier: Modifier = Modifier,
    acento: Color? = null,
    relleno: Dp = 16.dp,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, acento ?: Linea),
    ) {
        Column(Modifier.padding(relleno), content = contenido)
    }
}

/** El rótulo en versalitas que encabeza cada cifra. */
@Composable
fun Rotulo(texto: String, color: Color = Apagado) {
    Text(
        text = texto.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color,
    )
}

/**
 * Una cifra con su rótulo y su pie.
 *
 * El pie no es decorativo: una cifra sin referencia no se puede juzgar. "12
 * pedidos pendientes" no dice nada; "12 pendientes · 7 por preparar, 3 en
 * camino" dice qué hacer a continuación.
 */
@Composable
fun TarjetaDeCifra(
    rotulo: String,
    cifra: String,
    pie: String,
    modifier: Modifier = Modifier,
    colorDeCifra: Color = Tinta,
    acento: Color? = null,
    fondo: Color? = null,
    icono: ImageVector? = null,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = fondo ?: MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, acento ?: Linea),
    ) {
        Column(Modifier.padding(14.dp)) {
            Rotulo(rotulo)
            Spacer(Modifier.height(6.dp))
            Text(
                text = cifra,
                /*
                 * El tamaño baja según lo larga que sea la cifra.
                 *
                 * Estas tarjetas van de dos en dos, y el teléfono de la tienda
                 * —un ZTE de 720 px a densidad 272— deja unos 190 dp por
                 * tarjeta. A 30 sp caben seis caracteres; "S/ 1,249.90" son
                 * once. Sin esto, el importe del día bueno sale cortado con
                 * puntos suspensivos, que en un panel de ventas es justo el
                 * dato que se venía a ver.
                 *
                 * Se escala en vez de recortar porque la alternativa —abreviar
                 * a "S/ 1.2 k"— esconde los céntimos, y aquí se mira para
                 * cuadrar caja.
                 */
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = when (cifra.length) {
                        in 0..6 -> 30.sp
                        in 7..9 -> 26.sp
                        in 10..12 -> 22.sp
                        else -> 19.sp
                    },
                ),
                color = colorDeCifra,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icono != null) {
                    Icon(icono, contentDescription = null, tint = colorDeCifra, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = pie,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (icono != null) colorDeCifra else Apagado,
                )
            }
        }
    }
}

/** Los colores con los que se lee un estado de un vistazo. */
fun coloresDe(estado: EstadoPedido): Pair<Color, Color> = when (estado) {
    EstadoPedido.POR_VALIDAR -> Ambar to AmbarSuave
    EstadoPedido.PAGADO -> Verde to VerdeSuave
    EstadoPedido.PREPARANDO -> Tinta to Papel
    EstadoPedido.EN_CAMINO -> Rojo to RojoSuave
    EstadoPedido.ENTREGADO -> Verde to VerdeSuave
    EstadoPedido.CANCELADO -> Granate to GranateSuave
}

@Composable
fun PildoraDeEstado(estado: EstadoPedido, modifier: Modifier = Modifier) {
    val (texto, fondo) = coloresDe(estado)
    Box(
        modifier
            .background(fondo, RoundedCornerShape(99.dp))
            .border(1.dp, texto.copy(alpha = 0.22f), RoundedCornerShape(99.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = estado.etiqueta,
            style = MaterialTheme.typography.labelMedium,
            color = texto,
            maxLines = 1,
        )
    }
}

/** Marca de aviso discreta: "precio por cargar", "bajo mínimo". */
@Composable
fun Marca(texto: String, color: Color, fondo: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(fondo, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(texto, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

/**
 * Lo que se enseña cuando una lista no tiene nada.
 *
 * Nunca en blanco: una pantalla vacía sin explicación se lee como una app
 * rota. Dice qué debería haber ahí y, si se puede, qué hacer para que haya.
 */
@Composable
fun Vacio(
    titulo: String,
    explicacion: String,
    icono: ImageVector,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icono, contentDescription = null, tint = Apagado, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(12.dp))
        Text(titulo, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            explicacion,
            style = MaterialTheme.typography.bodySmall,
            color = Apagado,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun Cargando(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
    }
}

/** Dos datos en una fila: etiqueta a la izquierda, valor a la derecha. */
@Composable
fun FilaDeDato(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier,
    fuerte: Boolean = false,
    colorDelValor: Color = Tinta,
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            etiqueta,
            style = MaterialTheme.typography.bodySmall,
            color = Apagado,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            valor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (fuerte) FontWeight.Bold else FontWeight.Medium,
            color = colorDelValor,
        )
    }
}

/** "precio por cargar": el producto tiene un marcador, no un precio decidido. */
@Composable
fun MarcaSinPrecio(modifier: Modifier = Modifier) =
    Marca("precio por cargar", Ambar, AmbarSuave, modifier)

/** "bajo mínimo" / "agotado", según cuánto quede. */
@Composable
fun MarcaDeStock(stock: Int, minimo: Int, modifier: Modifier = Modifier) {
    when {
        stock == 0 -> Marca("agotado", Granate, GranateSuave, modifier)
        stock <= minimo -> Marca("bajo mínimo", Ambar, AmbarSuave, modifier)
    }
}
