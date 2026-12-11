package pe.gaudi.admin

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers

class GaudiApp : Application() {

    /**
     * El alcance que vive tanto como el proceso.
     *
     * `SupervisorJob` para que si la siembra falla no se lleve por delante la
     * corrutina que escucha la dirección del servidor, y al revés.
     */
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var contenedor: Contenedor
        private set

    override fun onCreate() {
        super.onCreate()
        contenedor = Contenedor(this, alcance)
    }
}
