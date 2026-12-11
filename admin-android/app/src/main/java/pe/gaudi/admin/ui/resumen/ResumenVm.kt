package pe.gaudi.admin.ui.resumen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pe.gaudi.admin.datos.FiltroDePedidos
import pe.gaudi.admin.datos.Preferencias
import pe.gaudi.admin.datos.Repositorio
import pe.gaudi.admin.datos.Resultado
import pe.gaudi.admin.modelo.EstadoPedido
import pe.gaudi.admin.modelo.Pedido
import pe.gaudi.admin.modelo.Producto
import pe.gaudi.admin.modelo.Resumen
import pe.gaudi.admin.ui.comun.Avisos

data class EstadoDelResumen(
    val resumen: Resumen = Resumen.VACIO,
    val critico: List<Producto> = emptyList(),
    val cola: List<Pedido> = emptyList(),
    val datosDeLaTienda: Boolean = false,
    val listo: Boolean = false,
)

class ResumenVm(
    private val repo: Repositorio,
    preferencias: Preferencias,
) : ViewModel() {

    val avisos = Avisos()

    val estado: StateFlow<EstadoDelResumen> = combine(
        repo.resumen(),
        repo.stockCritico(limite = 6),
        // La cola corta: lo que hay que tocar hoy. Seis caben en pantalla sin
        // desplazar, y para más está la pestaña de pedidos.
        repo.pedidos(FiltroDePedidos(soloAbiertos = true, limite = 6)),
        preferencias.datosDeLaTienda,
    ) { resumen, critico, cola, deLaTienda ->
        EstadoDelResumen(resumen, critico, cola, deLaTienda, listo = true)
    }.stateIn(
        scope = viewModelScope,
        // Se sigue escuchando cinco segundos después de que la pantalla se
        // vaya: cambiar de pestaña y volver no tiene que recalcular las cuatro
        // consultas ni enseñar un parpadeo de pantalla vacía.
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EstadoDelResumen(),
    )

    /** Mueve un pedido a su paso siguiente desde la cola del resumen. */
    fun avanzar(pedido: Pedido) {
        val siguiente = pedido.estado.siguiente ?: return
        viewModelScope.launch {
            when (val r = repo.cambiarEstado(pedido.numero, siguiente)) {
                is Resultado.Bien ->
                    avisos.decir("${pedido.numero} pasó a ${siguiente.etiqueta.lowercase()}")
                is Resultado.Mal -> avisos.decir(r.mensaje)
            }
        }
    }

    fun reponer(producto: Producto, unidades: Int) {
        viewModelScope.launch {
            when (val r = repo.ajustarStock(producto.id, unidades, "Reposición desde el resumen")) {
                is Resultado.Bien -> avisos.decir("${producto.nombreCorto}: quedan ${r.valor}")
                is Resultado.Mal -> avisos.decir(r.mensaje)
            }
        }
    }

    /** Para saber si merece la pena enseñar el botón de acción en la cola. */
    fun accionDe(estado: EstadoPedido): String? = estado.accion
}
