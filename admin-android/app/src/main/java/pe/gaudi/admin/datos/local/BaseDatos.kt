package pe.gaudi.admin.datos.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProductoFila::class,
        PedidoFila::class,
        LineaFila::class,
        MovimientoFila::class,
        CambioFila::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class BaseDatos : RoomDatabase() {

    abstract fun productos(): ProductoDao
    abstract fun pedidos(): PedidoDao
    abstract fun movimientos(): MovimientoDao

    companion object {
        private const val NOMBRE = "gaudi-admin.db"

        fun abrir(contexto: Context): BaseDatos =
            Room.databaseBuilder(contexto, BaseDatos::class.java, NOMBRE)
                // Escritura con registro previo: una lectura no se queda
                // esperando a una escritura. Importa porque la pantalla de
                // productos tiene un Flow abierto mientras se ajusta el stock
                // fila por fila.
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                /*
                 * Mientras la app sea una maqueta no hay migraciones escritas,
                 * y un cambio de esquema tiene que poder probarse sin
                 * desinstalar. Lo que se pierde al recrear son datos
                 * sintéticos.
                 *
                 * PENDIENTE ANTES DE PUBLICAR: quitar esta línea y escribir
                 * las migraciones. En producción borra el trabajo que la
                 * persona tenga sin sincronizar.
                 */
                .fallbackToDestructiveMigration()
                .build()
    }
}
