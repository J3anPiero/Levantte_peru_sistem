package pe.gaudi.admin.ui.comun

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Fechas en castellano peruano.
 *
 * Se formatea con la zona de Lima y no con la del teléfono por lo mismo que en
 * el repositorio: la app habla del día de trabajo del negocio. Un pedido de las
 * once de la noche de ayer tiene que decir "ayer" aunque el teléfono venga
 * configurado en otra zona.
 */

private val LIMA: ZoneId = ZoneId.of("America/Lima")
private val PERU = Locale.forLanguageTag("es-PE")

private val DIA_Y_MES = DateTimeFormatter.ofPattern("d 'de' MMMM", PERU)
private val DIA_MES_CORTO = DateTimeFormatter.ofPattern("d MMM", PERU)
private val SOLO_HORA = DateTimeFormatter.ofPattern("h:mm a", PERU)
private val COMPLETA = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", PERU)

fun fechaCorta(epoch: Long): String =
    DIA_MES_CORTO.format(Instant.ofEpochMilli(epoch).atZone(LIMA))

fun fechaLarga(epoch: Long): String =
    DIA_Y_MES.format(Instant.ofEpochMilli(epoch).atZone(LIMA))

fun hora(epoch: Long): String =
    SOLO_HORA.format(Instant.ofEpochMilli(epoch).atZone(LIMA)).lowercase(PERU)

fun hoyEnPalabras(): String =
    COMPLETA.format(LocalDate.now(LIMA)).replaceFirstChar { it.uppercase(PERU) }

/**
 * "hoy a las 3:40 p.m.", "ayer a las 9:15 a.m.", "8 dic a las 11:05 a.m."
 *
 * Decir "hace 19 horas" obliga a quien lo lee a hacer la cuenta para saber si
 * fue hoy o ayer, que es lo único que importa en una cola de pedidos.
 */
fun cuando(epoch: Long): String {
    val dia = Instant.ofEpochMilli(epoch).atZone(LIMA).toLocalDate()
    val hoy = LocalDate.now(LIMA)
    val prefijo = when (dia) {
        hoy -> "hoy"
        hoy.minusDays(1) -> "ayer"
        else -> fechaCorta(epoch)
    }
    return "$prefijo a las ${hora(epoch)}"
}

/** "hoy", "ayer", "8 dic" — para cabeceras de grupo en una lista. */
fun diaRelativo(epoch: Long): String {
    val dia = Instant.ofEpochMilli(epoch).atZone(LIMA).toLocalDate()
    val hoy = LocalDate.now(LIMA)
    return when (dia) {
        hoy -> "Hoy"
        hoy.minusDays(1) -> "Ayer"
        else -> fechaCorta(epoch).replaceFirstChar { it.uppercase(PERU) }
    }
}
