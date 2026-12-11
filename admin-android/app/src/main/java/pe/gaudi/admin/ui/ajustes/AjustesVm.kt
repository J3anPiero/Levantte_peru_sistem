package pe.gaudi.admin.ui.ajustes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.gaudi.admin.Contenedor
import pe.gaudi.admin.datos.Resultado
import pe.gaudi.admin.ui.comun.Avisos

data class EstadoDeLosAjustes(
    val direccion: String = "",
    val datosDeLaTienda: Boolean = false,
    val trabajando: Boolean = false,
    /** Lo último que contestó la tienda, para enseñarlo bajo el botón. */
    val ultimaPrueba: String? = null,
    val ultimaPruebaFallo: Boolean = false,
)

class AjustesVm(private val contenedor: Contenedor) : ViewModel() {

    val avisos = Avisos()

    private val local = MutableStateFlow(EstadoDeLosAjustes())

    /**
     * El estado es la mezcla de lo guardado y lo que está pasando ahora.
     *
     * La dirección se lee de preferencias, no del campo de texto: así, si otra
     * pantalla la cambiara, esta se enteraría. Lo que se está escribiendo vive
     * en la pantalla, que es donde tiene que vivir para que el teclado no vaya
     * a tirones.
     */
    val estado: StateFlow<EstadoDeLosAjustes> = combine(
        contenedor.preferencias.direccionDeLaTienda,
        contenedor.preferencias.datosDeLaTienda,
        local,
    ) { direccion, deLaTienda, l ->
        l.copy(direccion = direccion, datosDeLaTienda = deLaTienda)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoDeLosAjustes())

    fun guardarDireccion(valor: String) {
        viewModelScope.launch {
            contenedor.preferencias.fijarDireccion(valor)
            avisos.decir("Dirección guardada")
        }
    }

    fun probar(direccion: String) {
        viewModelScope.launch {
            contenedor.preferencias.fijarDireccion(direccion)
            // Se espera a que la preferencia haya llegado al cliente HTTP:
            // probar con la dirección anterior diría que funciona la que no es.
            contenedor.preferencias.direccionDeLaTienda.first { it == direccion.trim() }

            local.update { it.copy(trabajando = true, ultimaPrueba = null) }
            when (val r = contenedor.api.probar()) {
                is Resultado.Bien -> local.update {
                    it.copy(trabajando = false, ultimaPrueba = "Responde: ${r.valor}", ultimaPruebaFallo = false)
                }
                is Resultado.Mal -> local.update {
                    it.copy(trabajando = false, ultimaPrueba = r.mensaje, ultimaPruebaFallo = true)
                }
            }
        }
    }

    fun traerDeLaTienda() {
        viewModelScope.launch {
            local.update { it.copy(trabajando = true) }
            when (val r = contenedor.sincronizador.traer()) {
                is Resultado.Bien -> {
                    contenedor.preferencias.marcarOrigen(true)
                    local.update { it.copy(trabajando = false, ultimaPrueba = null) }
                    val t = r.valor
                    avisos.decir(
                        buildString {
                            append("${t.productos} productos y ${t.pedidos} pedidos")
                            if (t.descartados > 0) append(" · ${t.descartados} pedidos sin fecha válida, omitidos")
                        },
                    )
                }
                is Resultado.Mal -> {
                    local.update { it.copy(trabajando = false) }
                    avisos.decir(r.mensaje)
                }
            }
        }
    }

    fun volverALaMaqueta() {
        viewModelScope.launch {
            local.update { it.copy(trabajando = true) }
            when (val r = contenedor.repositorio.resembrar()) {
                is Resultado.Bien -> {
                    contenedor.preferencias.marcarOrigen(false)
                    local.update { it.copy(trabajando = false) }
                    avisos.decir("Datos de muestra regenerados")
                }
                is Resultado.Mal -> {
                    local.update { it.copy(trabajando = false) }
                    avisos.decir(r.mensaje)
                }
            }
        }
    }
}
