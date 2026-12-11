package pe.gaudi.admin.ui.tema

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * El tema.
 *
 * Solo hay esquema claro, y es una decisión, no un olvido. La app se usa en un
 * almacén y en mostrador, con luz, y un panel con cifras de dinero en modo
 * oscuro necesita que se revisen los seis colores de estado uno por uno para
 * que "stock crítico" siga leyéndose como una alarma y no como decoración.
 * Enseñar un oscuro a medias es peor que no tenerlo: se añade cuando haya
 * tiempo de mirarlo en pantalla, no por rellenar la casilla. Mientras tanto la
 * app fuerza el claro, también si el sistema está en oscuro, porque un tema a
 * medio aplicar da texto gris sobre fondo gris.
 */

private val esquemaClaro = lightColorScheme(
    primary = Rojo,
    onPrimary = Blanco,
    primaryContainer = RojoSuave,
    onPrimaryContainer = RojoProfundo,
    secondary = Tinta,
    onSecondary = Blanco,
    secondaryContainer = Linea,
    onSecondaryContainer = Tinta,
    tertiary = Acero2,
    onTertiary = Blanco,
    background = Papel,
    onBackground = Tinta,
    surface = Blanco,
    onSurface = Tinta,
    surfaceVariant = Papel,
    onSurfaceVariant = Apagado,
    outline = Linea2,
    outlineVariant = Linea,
    error = Granate,
    onError = Blanco,
    errorContainer = GranateSuave,
    onErrorContainer = Granate,
)

/**
 * Tipografía del sistema, con los tamaños ajustados.
 *
 * No se empaqueta ninguna fuente: la web usa una de display que habría que
 * incluir como recurso y pesa más que todo el resto del APK junto. La fuente
 * del sistema en Android ya es una grotesca neutra y a los tamaños que usa un
 * panel de cifras la diferencia no se ve.
 *
 * Lo que sí se ajusta: las cifras van en pesos altos y tamaños grandes, porque
 * lo que se lee de reojo en esta app son números.
 */
private val tipografia = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            letterSpacing = (-0.5).sp,
        ),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 21.sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        bodyMedium = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = base.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
        labelSmall = base.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.6.sp,
        ),
    )
}

/** Estilo para cifras en tabla: dígitos de ancho fijo para que las columnas cuadren. */
val cifraTabular = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
)

@Composable
fun TemaGaudi(contenido: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = esquemaClaro,
        typography = tipografia,
        content = contenido,
    )
}
