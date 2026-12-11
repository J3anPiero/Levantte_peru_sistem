package pe.gaudi.admin.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SpaceDashboard
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.Flow
import pe.gaudi.admin.Contenedor
import pe.gaudi.admin.ui.ajustes.AjustesPantalla
import pe.gaudi.admin.ui.ajustes.AjustesVm
import pe.gaudi.admin.ui.pedidos.PedidoDetallePantalla
import pe.gaudi.admin.ui.pedidos.PedidoVm
import pe.gaudi.admin.ui.pedidos.PedidosPantalla
import pe.gaudi.admin.ui.pedidos.PedidosVm
import pe.gaudi.admin.ui.productos.ProductosPantalla
import pe.gaudi.admin.ui.productos.ProductosVm
import pe.gaudi.admin.ui.resumen.ResumenPantalla
import pe.gaudi.admin.ui.resumen.ResumenVm

private const val RESUMEN = "resumen"
private const val PEDIDOS = "pedidos"
private const val PRODUCTOS = "productos"
private const val AJUSTES = "ajustes"
private const val DETALLE = "pedido/{numero}"

private data class Pestania(
    val ruta: String,
    val etiqueta: String,
    val icono: ImageVector,
)

private val PESTANIAS = listOf(
    Pestania(RESUMEN, "Resumen", Icons.Filled.SpaceDashboard),
    Pestania(PEDIDOS, "Pedidos", Icons.Filled.ReceiptLong),
    Pestania(PRODUCTOS, "Catálogo", Icons.Filled.Inventory2),
    Pestania(AJUSTES, "Ajustes", Icons.Filled.Settings),
)

/*
 * La barra superior centrada de Material 3 sigue marcada como experimental.
 * Se acepta aquí y no se silencia en todo el módulo: cuando deje de serlo, el
 * aviso de que esta anotación ya no hace falta aparece en este punto exacto.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Aplicacion(contenedor: Contenedor) {
    val navegador = rememberNavController()
    val fabrica = remember(contenedor) { fabricaDeVms(contenedor) }
    val avisos = remember { SnackbarHostState() }

    val entrada by navegador.currentBackStackEntryAsState()
    val rutaActual = entrada?.destination?.route
    val enDetalle = rutaActual == DETALLE

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(tituloDe(rutaActual)) },
                navigationIcon = {
                    if (enDetalle) {
                        IconButton(onClick = { navegador.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(),
            )
        },
        bottomBar = {
            // La barra inferior se esconde en el detalle: ahí la acción es
            // volver, y dejar las pestañas invita a salirse a media tarea.
            if (!enDetalle) {
                NavigationBar {
                    PESTANIAS.forEach { p ->
                        NavigationBarItem(
                            selected = rutaActual == p.ruta,
                            onClick = {
                                navegador.navigate(p.ruta) {
                                    // Sin esto, cambiar de pestaña apila una
                                    // pantalla más cada vez y el botón de
                                    // atrás recorre el historial de pestañas
                                    // en vez de salir de la app.
                                    popUpTo(navegador.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(p.icono, contentDescription = null) },
                            label = { Text(p.etiqueta) },
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(avisos) },
    ) { relleno ->
        NavHost(
            navController = navegador,
            startDestination = RESUMEN,
            modifier = Modifier.padding(relleno),
        ) {
            composable(RESUMEN) {
                val vm: ResumenVm = viewModel(factory = fabrica)
                val estado by vm.estado.collectAsStateWithLifecycle()
                Escuchar(vm.avisos.mensajes, avisos)
                ResumenPantalla(
                    estado = estado,
                    alAvanzar = vm::avanzar,
                    alReponer = vm::reponer,
                    alVerPedido = { navegador.navigate("pedido/$it") },
                    alVerTodosLosPedidos = { navegador.navigate(PEDIDOS) },
                    alVerProductos = { navegador.navigate(PRODUCTOS) },
                )
            }

            composable(PEDIDOS) {
                val vm: PedidosVm = viewModel(factory = fabrica)
                val estado by vm.estado.collectAsStateWithLifecycle()
                Escuchar(vm.avisos.mensajes, avisos)
                PedidosPantalla(
                    estado = estado,
                    alFiltrar = vm::filtrar,
                    alAvanzar = vm::avanzar,
                    alAbrir = { navegador.navigate("pedido/$it") },
                )
            }

            composable(DETALLE) { entradaDeRuta ->
                val numero = entradaDeRuta.arguments?.getString("numero").orEmpty()
                val vm: PedidoVm = viewModel(factory = fabrica)
                LaunchedEffect(numero) { vm.mirar(numero) }
                val estado by vm.estado.collectAsStateWithLifecycle()
                Escuchar(vm.avisos.mensajes, avisos)
                PedidoDetallePantalla(
                    detalle = estado.detalle,
                    cargando = estado.cargando,
                    alCambiar = { nuevo, nota -> vm.cambiar(nuevo, nota) },
                )
            }

            composable(PRODUCTOS) {
                val vm: ProductosVm = viewModel(factory = fabrica)
                val estado by vm.estado.collectAsStateWithLifecycle()
                val escrito by vm.escrito.collectAsStateWithLifecycle()
                Escuchar(vm.avisos.mensajes, avisos)
                ProductosPantalla(
                    estado = estado,
                    escrito = escrito,
                    alEscribir = vm::escribir,
                    alAlternarBajoMinimo = vm::alternarBajoMinimo,
                    alAlternarSinPrecio = vm::alternarSinPrecio,
                    alAjustar = vm::ajustar,
                    alFijarPrecio = vm::fijarPrecio,
                )
            }

            composable(AJUSTES) {
                val vm: AjustesVm = viewModel(factory = fabrica)
                val estado by vm.estado.collectAsStateWithLifecycle()
                Escuchar(vm.avisos.mensajes, avisos)
                AjustesPantalla(
                    estado = estado,
                    alProbar = vm::probar,
                    alTraer = vm::traerDeLaTienda,
                    alVolverALaMaqueta = vm::volverALaMaqueta,
                )
            }
        }
    }
}

private fun tituloDe(ruta: String?): String = when (ruta) {
    PEDIDOS -> "Pedidos"
    PRODUCTOS -> "Catálogo"
    AJUSTES -> "Ajustes"
    DETALLE -> "Pedido"
    else -> "GAUDI"
}

/**
 * Lleva los avisos de un modelo de vista a la barra de abajo.
 *
 * `LaunchedEffect` atado al flujo y no a la pantalla: se suscribe una vez y
 * sigue vivo mientras la pantalla esté puesta, sin volver a suscribirse en
 * cada recomposición.
 */
@Composable
private fun Escuchar(mensajes: Flow<String>, barra: SnackbarHostState) {
    LaunchedEffect(mensajes) {
        mensajes.collect { texto ->
            // Se descarta el anterior: en una tanda de ajustes, el aviso que
            // importa es el último, y encolarlos obliga a esperar a que
            // desfilen cinco para ver el sexto.
            barra.currentSnackbarData?.dismiss()
            barra.showSnackbar(texto)
        }
    }
}
