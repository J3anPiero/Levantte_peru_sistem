package pe.gaudi.admin.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import pe.gaudi.admin.Contenedor
import pe.gaudi.admin.ui.ajustes.AjustesVm
import pe.gaudi.admin.ui.pedidos.PedidoVm
import pe.gaudi.admin.ui.pedidos.PedidosVm
import pe.gaudi.admin.ui.productos.ProductosVm
import pe.gaudi.admin.ui.resumen.ResumenVm

/**
 * Una sola fábrica para los cinco modelos de vista.
 *
 * Es el precio de no usar una librería de inyección, y es un precio pequeño:
 * cinco líneas en un sitio en vez de una anotación en cada constructor.
 */
fun fabricaDeVms(contenedor: Contenedor): ViewModelProvider.Factory = viewModelFactory {
    initializer { ResumenVm(contenedor.repositorio, contenedor.preferencias) }
    initializer { PedidosVm(contenedor.repositorio) }
    initializer { PedidoVm(contenedor.repositorio) }
    initializer { ProductosVm(contenedor.repositorio) }
    initializer { AjustesVm(contenedor) }
}
