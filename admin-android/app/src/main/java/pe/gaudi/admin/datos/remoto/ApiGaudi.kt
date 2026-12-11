package pe.gaudi.admin.datos.remoto

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import pe.gaudi.admin.datos.Resultado
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * El cliente que habla con la tienda.
 *
 * Qué puede hacer hoy, y qué no:
 *
 * - **Leer el catálogo y los pedidos** funciona de verdad, contra
 *   `/api/volcado-datos`, que es el endpoint que ya existe en el proyecto web.
 *   Ese endpoint devuelve 404 fuera de desarrollo —es el catálogo completo con
 *   costos de reposición— así que esta lectura sirve para trabajar con datos
 *   reales en la red local, no para producción.
 *
 * - **Escribir no está.** Cambiar el estado de un pedido o ajustar el stock
 *   contra el servidor necesita endpoints de administración que la tienda
 *   todavía no expone, y además autenticación: hoy al panel web se entra por
 *   la URL, sin usuario. Montar esa escritura antes de que exista a quién
 *   preguntarle si quien llama tiene permiso sería construir un agujero.
 *   Lo que falta está anotado en admin-android/LEEME.md.
 *
 * Sin librerías de alto nivel a propósito: son cuatro peticiones y OkHttp con
 * kotlinx.serialization las cubre sin añadir un generador de código más al
 * build.
 */
class ApiGaudi(
    private val base: () -> String,
    private val cliente: OkHttpClient = porDefecto(),
) {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /** Trae catálogo y pedidos de la tienda. */
    suspend fun volcado(): Resultado<VolcadoDto> = pedir("api/volcado-datos") { cuerpo ->
        json.decodeFromString<VolcadoDto>(cuerpo)
    }

    /**
     * Comprueba que hay una tienda al otro lado y que responde el volcado.
     *
     * Devuelve el recuento de lo que vendría, porque un "conectado" a secas no
     * dice si el endpoint existe o si contestó una página de error con
     * código 200, que es lo que hace un servidor equivocado.
     */
    suspend fun probar(): Resultado<String> = when (val r = volcado()) {
        is Resultado.Mal -> r
        is Resultado.Bien -> Resultado.Bien(
            "${r.valor.products.size} productos y ${r.valor.orders.size} pedidos",
        )
    }

    private suspend fun <T> pedir(
        ruta: String,
        leer: (String) -> T,
    ): Resultado<T> = withContext(Dispatchers.IO) {
        val url = (base().trimEnd('/') + "/" + ruta.trimStart('/'))
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return@withContext Resultado.Mal("La dirección tiene que empezar por http:// o https://")
        }

        try {
            cliente.newCall(Request.Builder().url(url).get().build()).execute().use { respuesta ->
                if (!respuesta.isSuccessful) {
                    return@withContext Resultado.Mal(explicar(respuesta.code, url))
                }
                val cuerpo = respuesta.body?.string()
                if (cuerpo.isNullOrBlank()) {
                    return@withContext Resultado.Mal("La tienda contestó sin contenido.")
                }
                Resultado.Bien(leer(cuerpo))
            }
        } catch (e: UnknownHostException) {
            Resultado.Mal("No se encuentra el servidor. ¿Está bien escrita la dirección?")
        } catch (e: SocketTimeoutException) {
            Resultado.Mal("El servidor no contestó a tiempo. ¿Está encendido y en la misma red?")
        } catch (e: IOException) {
            Resultado.Mal("No se pudo conectar: ${e.message ?: "fallo de red"}")
        } catch (e: kotlinx.serialization.SerializationException) {
            // Va antes del IllegalArgumentException de abajo y no después:
            // SerializationException hereda de él, así que al revés este
            // bloque no se ejecutaría nunca y un JSON con la forma
            // equivocada se explicaría como una URL mal escrita.
            Resultado.Mal("La respuesta no es el JSON del volcado: ${e.message ?: "no se pudo leer"}")
        } catch (e: IllegalArgumentException) {
            // La lanza Request.Builder cuando la dirección no es una URL.
            Resultado.Mal("La dirección no es válida: ${e.message ?: "formato inválido"}")
        }
    }

    private fun explicar(codigo: Int, url: String): String = when (codigo) {
        404 ->
            "No existe $url. El volcado solo responde con la tienda en modo desarrollo " +
                "(npm run dev); en producción devuelve 404 a propósito."
        401, 403 -> "La tienda rechazó la petición ($codigo). Falta autenticación."
        in 500..599 -> "La tienda falló al responder (error $codigo)."
        else -> "La tienda contestó con código $codigo."
    }

    companion object {
        /**
         * La dirección por defecto apunta al `next dev` de la máquina de
         * desarrollo visto desde el emulador. Desde un teléfono físico hay que
         * cambiarla por la IP del PC en la wifi, y eso se hace en Ajustes: es
         * lo primero que se prueba y tiene que poder cambiarse sin recompilar.
         */
        const val BASE_POR_DEFECTO = "http://10.0.2.2:3000"

        private fun porDefecto() = OkHttpClient.Builder()
            // Plazos cortos: si el servidor no está, la persona tiene que
            // enterarse en segundos, no quedarse mirando un giro.
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
