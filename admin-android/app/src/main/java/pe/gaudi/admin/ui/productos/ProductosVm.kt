package pe.gaudi.admin.ui.productos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.gaudi.admin.datos.FiltroDeProductos
import pe.gaudi.admin.datos.Repositorio
import pe.gaudi.admin.datos.Resultado
import pe.gaudi.admin.modelo.MovimientoDeStock
import pe.gaudi.admin.modelo.Producto
import pe.gaudi.admin.modelo.Soles
import pe.gaudi.admin.ui.comun.Avisos

data class EstadoDeLosProductos(
    val lista: List<Producto> = emptyList(),
    val filtro: FiltroDeProductos = FiltroDeProductos(),
    val movimientos: List<MovimientoDeStock> = emptyList(),
    val listo: Boolean = false,
)

class ProductosVm(private val repo: Repositorio) : ViewModel() {

    val avisos = Avisos()

    /**
     * Lo que se está escribiendo, aparte del filtro que se consulta.
     *
     * Son dos cosas distintas: la caja de texto tiene que responder a cada
     * letra, pero lanzar una consulta por letra con el teclado abierto hace que
     * la lista salte mientras se escribe. El `debounce` de abajo es el que
     * separa las dos velocidades.
     */
    private val texto = MutableStateFlow("")
    val escrito: StateFlow<String> = texto.asStateFlow()

    private val banderas = MutableStateFlow(FiltroDeProductos())

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    val estado: StateFlow<EstadoDeLosProductos> = combine(
        texto.debounce(220).distinctUntilChanged(),
        banderas,
    ) { t, b -> b.copy(texto = t) }
        .flatMapLatest { filtro ->
            combine(repo.productos(filtro), repo.movimientos(limite = 25)) { lista, movimientos ->
                EstadoDeLosProductos(lista, filtro, movimientos, listo = true)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoDeLosProductos())

    fun escribir(valor: String) = texto.update { valor }

    fun alternarBajoMinimo() = banderas.update { it.copy(soloBajoMinimo = !it.soloBajoMinimo) }

    fun alternarSinPrecio() = banderas.update { it.copy(soloSinPrecio = !it.soloSinPrecio) }

    fun limpiar() {
        texto.update { "" }
        banderas.update { FiltroDeProductos() }
    }

    fun ajustar(producto: Producto, delta: Int) {
        val motivo = if (delta > 0) "Ingreso por reposición" else "Salida por venta en mostrador"
        viewModelScope.launch {
            when (val r = repo.ajustarStock(producto.id, delta, motivo)) {
                is Resultado.Bien -> avisos.decir("${producto.nombreCorto}: ${r.valor} en stock")
                is Resultado.Mal -> avisos.decir(r.mensaje)
            }
        }
    }

    fun fijarPrecio(producto: Producto, escrito: String) {
        val precio = Soles.deTexto(escrito)
        if (precio == null) {
            avisos.decir("Eso no es un precio. Escribe algo como 189.90")
            return
        }
        viewModelScope.launch {
            when (val r = repo.fijarPrecio(producto.id, precio)) {
                is Resultado.Bien -> avisos.decir("${producto.nombreCorto} a $precio")
                is Resultado.Mal -> avisos.decir(r.mensaje)
            }
        }
    }
}
