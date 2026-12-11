package pe.gaudi.admin.ui.pedidos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.gaudi.admin.datos.FiltroDePedidos
import pe.gaudi.admin.datos.PedidoConDetalle
import pe.gaudi.admin.datos.Repositorio
import pe.gaudi.admin.datos.Resultado
import pe.gaudi.admin.modelo.EstadoPedido
import pe.gaudi.admin.modelo.Pedido
import pe.gaudi.admin.ui.comun.Avisos

/** Lo que sabe la pantalla de detalle en cada momento. */
data class EstadoDelPedido(
    val detalle: PedidoConDetalle? = null,
    val cargando: Boolean = true,
)

data class EstadoDeLosPedidos(
    val lista: List<Pedido> = emptyList(),
    val filtro: EstadoPedido? = null,
    val conteos: Map<EstadoPedido, Int> = emptyMap(),
    val listo: Boolean = false,
)

class PedidosVm(private val repo: Repositorio) : ViewModel() {

    val avisos = Avisos()

    private val filtro = MutableStateFlow<EstadoPedido?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val estado: StateFlow<EstadoDeLosPedidos> = combine(
        filtro.flatMapLatest { f -> repo.pedidos(FiltroDePedidos(estado = f)) },
        // Los conteos se leen de la lista completa y no de la filtrada: las
        // pestañas tienen que seguir diciendo cuántos hay en cada estado
        // mientras se mira uno solo.
        repo.pedidos(FiltroDePedidos()),
        filtro,
    ) { lista, todos, f ->
        EstadoDeLosPedidos(
            lista = lista,
            filtro = f,
            conteos = todos.groupingBy { it.estado }.eachCount(),
            listo = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoDeLosPedidos())

    fun filtrar(estado: EstadoPedido?) = filtro.update { estado }

    fun avanzar(pedido: Pedido) {
        val siguiente = pedido.estado.siguiente ?: return
        cambiar(pedido, siguiente)
    }

    fun cambiar(pedido: Pedido, nuevo: EstadoPedido, nota: String? = null) {
        viewModelScope.launch {
            when (val r = repo.cambiarEstado(pedido.numero, nuevo, nota)) {
                is Resultado.Bien ->
                    avisos.decir("${pedido.numero} · ${nuevo.etiqueta.lowercase()}")
                is Resultado.Mal -> avisos.decir(r.mensaje)
            }
        }
    }
}

/**
 * El detalle de un pedido.
 *
 * El número llega por `mirar()` y no por el constructor para que la fábrica de
 * modelos de vista siga siendo una sola y sin parámetros. El Flow se vuelve a
 * enganchar cuando cambia el número, así que navegar de un pedido a otro no
 * crea un modelo nuevo ni deja el anterior escuchando.
 */
class PedidoVm(private val repo: Repositorio) : ViewModel() {

    val avisos = Avisos()

    private val numero = MutableStateFlow<String?>(null)

    /**
     * El estado tiene que distinguir tres cosas, no dos: todavía no ha
     * llegado, ha llegado y está, ha llegado y no está. Con un simple
     * `PedidoConDetalle?` las dos últimas se confunden, y la pantalla enseña
     * "ese pedido no está" durante el instante que tarda Room en contestar
     * —un error que se corrige solo medio segundo después, que es la clase de
     * parpadeo que hace desconfiar de una app.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val estado: StateFlow<EstadoDelPedido> = numero
        .flatMapLatest { n ->
            if (n == null) {
                flowOf(EstadoDelPedido(cargando = true))
            } else {
                repo.pedido(n)
                    .map { EstadoDelPedido(detalle = it, cargando = false) }
                    // Al cambiar de pedido se vuelve a "cargando" antes de la
                    // primera emisión del nuevo, para no enseñar el anterior
                    // bajo la cabecera del nuevo.
                    .onStart { emit(EstadoDelPedido(cargando = true)) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoDelPedido(cargando = true))

    fun mirar(n: String) = numero.update { n }

    fun cambiar(nuevo: EstadoPedido, nota: String? = null) {
        val n = numero.value ?: return
        viewModelScope.launch {
            when (val r = repo.cambiarEstado(n, nuevo, nota)) {
                is Resultado.Bien -> avisos.decir("$n · ${nuevo.etiqueta.lowercase()}")
                is Resultado.Mal -> avisos.decir(r.mensaje)
            }
        }
    }
}
