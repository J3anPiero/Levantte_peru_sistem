package pe.gaudi.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import pe.gaudi.admin.ui.Aplicacion
import pe.gaudi.admin.ui.tema.TemaGaudi

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val contenedor = (application as GaudiApp).contenedor
        setContent {
            TemaGaudi {
                Aplicacion(contenedor)
            }
        }
    }
}
