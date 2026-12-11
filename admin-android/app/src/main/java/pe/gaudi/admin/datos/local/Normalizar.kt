package pe.gaudi.admin.datos.local

import java.text.Normalizer
import java.util.Locale

private val MARCAS_DE_ACENTO = Regex("""\p{Mn}+""")

/**
 * Pasa un texto a minúsculas y le quita las tildes, para que "Bujía", "bujia"
 * y "BUJIA" sean la misma cosa al buscar.
 *
 * Se aplica dos veces: al guardar, para llenar `ProductoFila.busqueda`, y a lo
 * que escribe la persona antes de comparar. Si solo se hiciera en un lado, no
 * coincidirían nunca.
 */
fun normalizarParaBuscar(texto: String): String =
    MARCAS_DE_ACENTO
        .replace(Normalizer.normalize(texto, Normalizer.Form.NFD), "")
        .lowercase(Locale.ROOT)
        .trim()
