package cl.duoc.pizzeriaapp.bd

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import cl.duoc.pizzeriaapp.modelo.Rol

// ===================== Tablas de acceso (EFT) =====================

// Cuenta para iniciar sesión.
// - hash, sal, iteraciones: la contraseña con PBKDF2 (ver Contrasenas). hash vacío = cuenta de
//   cliente creada pero sin activar: todavía no definió su contraseña.
// - intentosFallidos y bloqueadaHasta: bloqueo temporal después de varios intentos fallidos.
// - clienteId: cliente al que corresponde (solo rol CLIENTE). Si se elimina el cliente, se
//   elimina su cuenta (CASCADE).
@Entity(
    tableName = "usuarios",
    foreignKeys = [
        ForeignKey(
            entity = ClienteEntity::class, parentColumns = ["id"], childColumns = ["clienteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["correo"], unique = true), Index(value = ["clienteId"], unique = true)]
)
internal data class UsuarioEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val correo: String,
    val rol: Rol,
    val hash: String = "",
    val sal: String = "",
    val iteraciones: Int = 0,
    val intentosFallidos: Int = 0,
    val bloqueadaHasta: Long? = null,
    val clienteId: Long? = null
) {
    val activada: Boolean get() = hash.isNotEmpty()
}

// Código de recuperación vigente de un usuario (uno por usuario: pedir otro reemplaza al
// anterior). Se guarda su hash, no el código, igual que una contraseña.
@Entity(
    tableName = "codigos_recuperacion",
    foreignKeys = [
        ForeignKey(
            entity = UsuarioEntity::class, parentColumns = ["id"], childColumns = ["usuarioId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
internal data class CodigoEntity(
    @PrimaryKey val usuarioId: Long,
    val hash: String,
    val sal: String,
    val iteraciones: Int,
    val venceEn: Long,
    val intentos: Int = 0
)

// Sesión iniciada en este teléfono: una sola fila (id = 1). Se guarda en la base de datos para
// que la sesión siga abierta al cerrar y volver a abrir la app, hasta que vence.
@Entity(
    tableName = "sesion",
    foreignKeys = [
        ForeignKey(
            entity = UsuarioEntity::class, parentColumns = ["id"], childColumns = ["usuarioId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("usuarioId")]
)
internal data class SesionEntity(
    @PrimaryKey val id: Int = SESION_UNICA,
    val usuarioId: Long,
    val iniciadaEn: Long,
    val venceEn: Long
) {
    companion object {
        const val SESION_UNICA = 1
    }
}

internal data class SesionConUsuario(
    @Embedded val sesion: SesionEntity,
    @Relation(parentColumn = "usuarioId", entityColumn = "id") val usuario: UsuarioEntity
)

// EFT: alertas automáticas ya avisadas (por su clave), para no repetirlas.
@Entity(tableName = "alertas_enviadas")
internal data class AlertaEnviadaEntity(
    @PrimaryKey val clave: String,
    val momento: Long
)
