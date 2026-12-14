package cl.duoc.pizzeriaapp.bd

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.SQLiteDriver

// Base de datos SQLite de la app (EFT), definida con Room.
// - version: se sube cada vez que cambian las tablas.
// - exportSchema = false: no se guarda el historial de esquemas porque no hay migraciones
//   que mantener (ver fallbackToDestructiveMigration abajo).
@Database(
    entities = [
        ClienteEntity::class,
        RepartidorEntity::class,
        PedidoEntity::class,
        LineaPedidoEntity::class,
        StockEntity::class,
        MovimientoEntity::class,
        UsuarioEntity::class,
        CodigoEntity::class,
        SesionEntity::class,
        EventoEntity::class,
        AlertaEnviadaEntity::class
    ],
    version = 5, // 2: usuarios, códigos y sesión. 3: tamaño y entrega. 4: eventos. 5: alertas
    exportSchema = false
)
@TypeConverters(Convertidores::class)
internal abstract class BaseDatosPizzeria : RoomDatabase() {
    abstract fun clientes(): ClienteDao
    abstract fun pedidos(): PedidoDao
    abstract fun repartidores(): RepartidorDao
    abstract fun inventario(): InventarioDao
    abstract fun usuarios(): UsuarioDao
    abstract fun eventos(): EventoDao
    abstract fun alertas(): AlertaDao

    companion object {
        private const val NOMBRE = "pizzeria.db"

        // enMemoria = true para las pruebas: la base se crea vacía y desaparece al cerrarla.
        // fallbackToDestructiveMigration: si la versión cambia, se borra y se vuelve a crear con
        // los datos de demostración. Supuesto aceptable porque la app no tiene usuarios reales
        // cuyos datos haya que conservar; en producción se escribirían migraciones.
        // driver: null = el SQLite de Android. Las pruebas de la JVM pasan BundledSQLiteDriver
        // (SQLite compilado para la JVM), porque fuera de Android no hay SQLite del sistema.
        fun crear(context: Context, enMemoria: Boolean, driver: SQLiteDriver? = null): BaseDatosPizzeria {
            val constructor = if (enMemoria) {
                Room.inMemoryDatabaseBuilder(context, BaseDatosPizzeria::class.java)
            } else {
                Room.databaseBuilder(context, BaseDatosPizzeria::class.java, NOMBRE)
            }
            driver?.let { constructor.setDriver(it) }
            return constructor.fallbackToDestructiveMigration(dropAllTables = true).build()
        }
    }
}
