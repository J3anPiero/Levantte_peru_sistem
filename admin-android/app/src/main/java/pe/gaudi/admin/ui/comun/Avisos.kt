package pe.gaudi.admin.ui.comun

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Los mensajes de una pantalla hacia su barra de avisos.
 *
 * En un SharedFlow sin réplica y no en el estado de la pantalla: un aviso es un
 * suceso, no una propiedad. Si viviera en el estado, al girar el teléfono
 * volvería a salir "Stock actualizado" de un ajuste hecho hace diez minutos.
 *
 * `DROP_OLDEST` porque si alguien pulsa el + ocho veces seguidas y algo falla,
 * lo que importa es el último fallo, no encolar ocho avisos iguales.
 */
class Avisos {
    private val flujo = MutableSharedFlow<String>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    val mensajes: Flow<String> = flujo.asSharedFlow()

    fun decir(texto: String) {
        flujo.tryEmit(texto)
    }
}
