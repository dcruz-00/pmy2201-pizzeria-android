package cl.duoc.pizzeriaapp.bd

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
internal interface UsuarioDao {
    @Query("SELECT * FROM usuarios WHERE correo = :correo") // NOCASE: ignora mayúsculas
    suspend fun buscarPorCorreo(correo: String): UsuarioEntity?

    @Query("SELECT * FROM usuarios WHERE clienteId = :clienteId")
    suspend fun buscarPorCliente(clienteId: Long): UsuarioEntity?

    @Insert
    suspend fun insertar(usuario: UsuarioEntity): Long

    @Update
    suspend fun actualizar(usuario: UsuarioEntity)

    // Código de recuperación
    @Query("SELECT * FROM codigos_recuperacion WHERE usuarioId = :usuarioId")
    suspend fun codigo(usuarioId: Long): CodigoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE) // un código nuevo reemplaza al anterior
    suspend fun guardarCodigo(codigo: CodigoEntity)

    @Update
    suspend fun actualizarCodigo(codigo: CodigoEntity)

    @Query("DELETE FROM codigos_recuperacion WHERE usuarioId = :usuarioId")
    suspend fun borrarCodigo(usuarioId: Long)

    // Sesión
    @Transaction
    @Query("SELECT * FROM sesion WHERE id = 1")
    fun observarSesion(): Flow<SesionConUsuario?>

    @Transaction
    @Query("SELECT * FROM sesion WHERE id = 1")
    suspend fun sesion(): SesionConUsuario?

    @Insert(onConflict = OnConflictStrategy.REPLACE) // iniciar sesión reemplaza la anterior
    suspend fun guardarSesion(sesion: SesionEntity)

    @Query("DELETE FROM sesion")
    suspend fun cerrarSesion()
}

// EFT: alertas ya avisadas.
@Dao
internal interface AlertaDao {
    @Query("SELECT clave FROM alertas_enviadas WHERE clave IN (:claves)")
    suspend fun yaEnviadas(claves: List<String>): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun marcar(alerta: AlertaEnviadaEntity)
}
