package pe.gaudi.admin.modelo

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/*
 * El dinero se guarda en céntimos, en entero.
 *
 * No es purismo: la app es la cara móvil de un sistema que emite boletas y
 * facturas, y en un comprobante la suma de las líneas tiene que dar
 * exactamente el total. Con decimales en coma flotante, 19.90 × 3 da
 * 59.699999999999996, y el redondeo que lo tapa se va acumulando hasta que un
 * pedido de veinte líneas descuadra en un céntimo. Un céntimo de diferencia en
 * una factura es un problema con SUNAT, no un detalle estético.
 *
 * Entra y sale en céntimos; solo se convierte a texto para enseñarlo.
 */
@JvmInline
value class Soles(val centimos: Long) : Comparable<Soles> {

    operator fun plus(otro: Soles) = Soles(centimos + otro.centimos)
    operator fun minus(otro: Soles) = Soles(centimos - otro.centimos)
    operator fun times(cantidad: Int) = Soles(centimos * cantidad)

    override fun compareTo(other: Soles) = centimos.compareTo(other.centimos)

    /** "S/ 1,249.90" */
    override fun toString(): String = "S/ " + FORMATO.format(centimos / 100.0)

    /** "1,249.90", sin el símbolo, para tablas donde la columna ya lo dice. */
    fun soloCifra(): String = FORMATO.format(centimos / 100.0)

    /** "S/ 1.2 k" para los rótulos de un gráfico, donde no cabe el detalle. */
    fun abreviado(): String = when {
        centimos >= 1_000_00L -> "S/ " + ABREVIADO.format(centimos / 100_000.0) + " k"
        else -> "S/ " + (centimos / 100)
    }

    companion object {
        val CERO = Soles(0)

        private val SIMBOLOS = DecimalFormatSymbols(Locale.US)
        private val FORMATO = DecimalFormat("#,##0.00", SIMBOLOS)
        private val ABREVIADO = DecimalFormat("#,##0.#", SIMBOLOS)

        /** Desde soles con decimales, como los manda la API. */
        fun de(soles: Double) = Soles(Math.round(soles * 100))

        /** Desde lo que escribió una persona: "1249.90", "1,249.9", "1249". */
        fun deTexto(texto: String): Soles? {
            val limpio = texto.trim().replace(",", "").replace("S/", "").trim()
            if (limpio.isEmpty()) return null
            val valor = limpio.toDoubleOrNull() ?: return null
            if (!valor.isFinite() || valor < 0) return null
            return de(valor)
        }
    }
}

/** El IGV peruano, para desglosar un total que ya lo incluye. */
object Igv {
    const val TASA = 0.18

    /** De un total con IGV incluido saca la base imponible. */
    fun base(total: Soles) = Soles(Math.round(total.centimos / (1 + TASA)))

    /** Y el impuesto, como el resto, para que base + igv == total siempre. */
    fun impuesto(total: Soles) = total - base(total)
}
