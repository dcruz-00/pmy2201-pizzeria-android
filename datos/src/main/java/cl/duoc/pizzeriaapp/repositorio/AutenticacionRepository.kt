package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.modelo.UsuarioSesion
import kotlinx.coroutines.flow.Flow

// ===================== Autenticación (EFT) =====================

sealed interface ResultadoLogin {
    data class Exitoso(val usuario: UsuarioSesion) : ResultadoLogin
    // Mismo resultado si el correo no existe o si la contraseña no coincide: así la app no
    // revela qué correos tienen cuenta.
    data object CredencialesInvalidas : ResultadoLogin
    data class Bloqueada(val minutosRestantes: Long) : ResultadoLogin
    data class Invalido(val errores: List<String>) : ResultadoLogin
}

sealed interface ResultadoSolicitudCodigo {
    // Se responde lo mismo exista o no la cuenta (ver solicitarCodigo).
    data object Enviado : ResultadoSolicitudCodigo
    data class Invalido(val error: String) : ResultadoSolicitudCodigo
}

sealed interface ResultadoRestablecer {
    data object Restablecida : ResultadoRestablecer
    data class CodigoIncorrecto(val intentosRestantes: Int) : ResultadoRestablecer
    // Vencido, agotado o nunca pedido: hay que pedir uno nuevo.
    data object CodigoNoVigente : ResultadoRestablecer
    data class Invalido(val errores: List<String>) : ResultadoRestablecer
}

// Entrega el código de recuperación al usuario. La app no tiene servidor de correo: la
// implementación de :app lo muestra en una notificación que simula el correo. Es una interfaz
// para que :datos no dependa de Android (y las pruebas capturen el código).
fun interface EnviadorCodigos {
    fun enviar(correo: String, nombre: String, codigo: String, minutosVigencia: Long)
}

interface AutenticacionRepository {
    // Sesión iniciada en este teléfono (null = nadie). Emite al iniciar o cerrar sesión.
    val sesion: Flow<UsuarioSesion?>

    // Sesión vigente en este momento. Si venció, la cierra y devuelve null.
    suspend fun sesionActual(): UsuarioSesion?

    suspend fun iniciarSesion(correo: String, contrasena: String): ResultadoLogin

    suspend fun cerrarSesion()

    // Envía un código de 6 dígitos al correo, si tiene cuenta. Si el correo es de un cliente
    // registrado que todavía no tiene cuenta, se la crea: así el cliente activa su acceso con
    // el mismo flujo.
    suspend fun solicitarCodigo(correo: String): ResultadoSolicitudCodigo

    // Verifica el código y cambia la contraseña. También desbloquea la cuenta.
    suspend fun restablecer(correo: String, codigo: String, nueva: String, confirmacion: String): ResultadoRestablecer
}
