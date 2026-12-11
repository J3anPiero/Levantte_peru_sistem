package pe.gaudi.admin.datos

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pe.gaudi.admin.datos.remoto.ApiGaudi

private val Context.almacen by preferencesDataStore(name = "ajustes")

/**
 * Lo poco que la app recuerda entre arranques: a qué tienda apunta y si ya se
 * trajeron datos de ella.
 *
 * En DataStore y no en SharedPreferences porque lee en Flow, que es lo que
 * consume la pantalla de ajustes, y porque escribe sin bloquear el hilo
 * principal. Aquí no hay nada sensible: la dirección de un servidor de
 * desarrollo. Cuando haya un token de sesión, no va aquí.
 */
class Preferencias(private val contexto: Context) {

    val direccionDeLaTienda: Flow<String> =
        contexto.almacen.data.map { it[DIRECCION] ?: ApiGaudi.BASE_POR_DEFECTO }

    /**
     * `true` cuando lo que hay en la base vino de la tienda y no de la
     * semilla. La pantalla lo dice en voz alta: enseñar cifras sintéticas
     * creyendo que son del negocio es peor que no enseñar nada.
     */
    val datosDeLaTienda: Flow<Boolean> =
        contexto.almacen.data.map { it[DE_LA_TIENDA] ?: false }

    suspend fun fijarDireccion(valor: String) {
        contexto.almacen.edit { it[DIRECCION] = valor.trim() }
    }

    suspend fun marcarOrigen(deLaTienda: Boolean) {
        contexto.almacen.edit { it[DE_LA_TIENDA] = deLaTienda }
    }

    private companion object {
        val DIRECCION = stringPreferencesKey("direccion_de_la_tienda")
        val DE_LA_TIENDA = booleanPreferencesKey("datos_de_la_tienda")
    }
}
