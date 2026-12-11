package pe.gaudi.admin

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import pe.gaudi.admin.datos.Preferencias
import pe.gaudi.admin.datos.Repositorio
import pe.gaudi.admin.datos.RepositorioLocal
import pe.gaudi.admin.datos.local.BaseDatos
import pe.gaudi.admin.datos.remoto.ApiGaudi
import pe.gaudi.admin.datos.remoto.Sincronizador

/**
 * Dónde se construye todo, una sola vez.
 *
 * Sin librería de inyección a propósito. Hilt resuelve un problema que esta app
 * no tiene: aquí hay una base de datos, un cliente HTTP y un repositorio, y se
 * crean en siete líneas. Añadir un procesador de anotaciones más al build para
 * ahorrarse estas siete líneas alarga cada compilación y mete una capa que hay
 * que entender antes de poder leer el resto.
 */
class Contenedor(contexto: Context, private val alcance: CoroutineScope) {

    val baseDatos: BaseDatos = BaseDatos.abrir(contexto)
    val preferencias = Preferencias(contexto)

    /**
     * La dirección de la tienda, leída de preferencias y cacheada.
     *
     * El cliente HTTP la pide de forma sincrónica cada vez que hace una
     * petición, pero las preferencias se leen en Flow. Esta variable es el
     * puente: se actualiza cuando cambian, y así cambiar la dirección en
     * Ajustes tiene efecto en la siguiente petición sin reconstruir nada.
     *
     * `@Volatile` porque la escribe la corrutina de abajo y la lee el hilo de
     * red.
     */
    @Volatile
    private var direccion: String = ApiGaudi.BASE_POR_DEFECTO

    val api = ApiGaudi(base = { direccion })

    private val local = RepositorioLocal(baseDatos)
    val repositorio: Repositorio = local
    val sincronizador = Sincronizador(baseDatos, api)

    init {
        alcance.launch {
            preferencias.direccionDeLaTienda.collect { direccion = it }
        }
        alcance.launch {
            // La primera vez que se abre la app no hay nada en la base. Se
            // siembra aquí y no en una pantalla porque cualquiera de las
            // cuatro puede ser la primera en abrirse.
            local.sembrarSiHaceFalta()
        }
    }
}
