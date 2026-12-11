package pe.gaudi.admin.datos

/**
 * El resultado de una escritura: salió, o no salió y hay algo que decirle a
 * quien lo intentó.
 *
 * No es `kotlin.Result` porque aquí el fallo no es una excepción que haya que
 * envolver: es un mensaje en castellano que se va a enseñar en la pantalla
 * ("No se puede dejar el stock en -2: hay 1 unidad"). Obligar a cada sitio a
 * sacar ese texto de un Throwable hace que alguien acabe enseñando
 * "java.lang.IllegalStateException" a quien está reponiendo mercadería.
 */
sealed interface Resultado<out T> {
    data class Bien<T>(val valor: T) : Resultado<T>
    data class Mal(val mensaje: String) : Resultado<Nothing>
}

inline fun <T> Resultado<T>.alFallar(accion: (String) -> Unit): Resultado<T> {
    if (this is Resultado.Mal) accion(mensaje)
    return this
}
