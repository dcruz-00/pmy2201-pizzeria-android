package cl.duoc.pizzeriaapp.ui.acceso

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.modelo.UsuarioSesion
import cl.duoc.pizzeriaapp.repositorio.AutenticacionRepository
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.repositorio.ResultadoLogin
import cl.duoc.pizzeriaapp.repositorio.ResultadoRestablecer
import cl.duoc.pizzeriaapp.repositorio.ResultadoSolicitudCodigo
import cl.duoc.pizzeriaapp.ui.comun.Aviso
import cl.duoc.pizzeriaapp.ui.comun.ControlOperaciones
import cl.duoc.pizzeriaapp.ui.comun.EstadoOperacion
import cl.duoc.pizzeriaapp.utilidades.errorCodigo
import cl.duoc.pizzeriaapp.utilidades.errorConfirmacion
import cl.duoc.pizzeriaapp.utilidades.errorContrasenaIngresada
import cl.duoc.pizzeriaapp.utilidades.errorContrasenaNueva
import cl.duoc.pizzeriaapp.utilidades.errorCorreo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Los tres pasos de la pantalla de acceso (EFT).
enum class PasoAcceso { INICIAR_SESION, SOLICITAR_CODIGO, RESTABLECER }

data class FormularioAcceso(
    val correo: String = "",
    val contrasena: String = "",
    val codigo: String = "",
    val nueva: String = "",
    val confirmacion: String = "",
    val mostrarContrasenas: Boolean = false
)

// Error de cada campo (null = sin error o todavía no se muestra).
data class ErroresAcceso(
    val correo: String? = null,
    val contrasena: String? = null,
    val codigo: String? = null,
    val nueva: String? = null,
    val confirmacion: String? = null
) {
    val hayErrores: Boolean get() = listOfNotNull(correo, contrasena, codigo, nueva, confirmacion).isNotEmpty()
}

data class EstadoAcceso(
    val paso: PasoAcceso,
    val formulario: FormularioAcceso,
    val errores: ErroresAcceso,
    val indicacion: String?, // texto de apoyo del paso ("Te enviamos un código a...")
    val operacion: EstadoOperacion
) {
    val puedeEnviar: Boolean get() = !operacion.enCurso
}

// Estado que maneja el ViewModel. intentado: el usuario ya tocó el botón del paso; desde ahí
// los errores se muestran mientras escribe (antes no, para no marcar en rojo un campo vacío
// que todavía no se llena).
private data class EstadoLocal(
    val paso: PasoAcceso = PasoAcceso.INICIAR_SESION,
    val formulario: FormularioAcceso = FormularioAcceso(),
    val intentado: Boolean = false,
    val indicacion: String? = null
)

// ViewModel de AccesoActivity: inicio de sesión, recuperación de contraseña y activación de
// la cuenta de un cliente (mismo flujo que la recuperación).
class AccesoViewModel(private val autenticacion: AutenticacionRepository) : ViewModel() {

    private val operaciones = ControlOperaciones(viewModelScope)
    private val local = MutableStateFlow(EstadoLocal())
    private val sesionRevisada = MutableStateFlow(false)

    // Evento de una sola vez: la Activity abre la pantalla que corresponde al rol. Channel y no
    // StateFlow: al girar la pantalla no se debe volver a navegar.
    private val _ingreso = Channel<UsuarioSesion>(Channel.BUFFERED)
    val ingreso: Flow<UsuarioSesion> = _ingreso.receiveAsFlow()

    // null mientras se revisa si ya hay una sesión iniciada.
    val estado: StateFlow<EstadoAcceso?> =
        combine(local, operaciones.estado, sesionRevisada) { datos, operacion, revisada ->
            if (!revisada) null
            else EstadoAcceso(datos.paso, datos.formulario, erroresDe(datos), datos.indicacion, operacion)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    init {
        // Si quedó una sesión vigente (la app se cerró sin cerrar sesión), se entra directo.
        viewModelScope.launch {
            val sesion = try {
                autenticacion.sesionActual()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null // si la base de datos falla, se pide iniciar sesión de nuevo
            }
            if (sesion != null) _ingreso.send(sesion) else sesionRevisada.value = true
        }
    }

    fun cambiarCorreo(valor: String) = editar { it.copy(correo = valor) }
    fun cambiarContrasena(valor: String) = editar { it.copy(contrasena = valor) }
    fun cambiarCodigo(valor: String) = editar { it.copy(codigo = valor.filter(Char::isDigit).take(6)) }
    fun cambiarNueva(valor: String) = editar { it.copy(nueva = valor) }
    fun cambiarConfirmacion(valor: String) = editar { it.copy(confirmacion = valor) }
    fun alternarContrasenas() = editar { it.copy(mostrarContrasenas = !it.mostrarContrasenas) }

    fun irARecuperar() = irA(PasoAcceso.SOLICITAR_CODIGO, indicacion = null)

    // Conserva el correo escrito; borra lo demás (contraseñas y código no deben quedar en memoria).
    fun volverAlInicio() = irA(PasoAcceso.INICIAR_SESION, indicacion = null)

    fun iniciarSesion() {
        if (!validarPaso()) return
        val datos = local.value.formulario
        operaciones.ejecutar("Verificando...") {
            when (val resultado = autenticacion.iniciarSesion(datos.correo, datos.contrasena)) {
                is ResultadoLogin.Exitoso -> {
                    editar { it.copy(contrasena = "") }
                    _ingreso.send(resultado.usuario)
                    Aviso("Hola, ${resultado.usuario.nombre}.", esError = false)
                }
                ResultadoLogin.CredencialesInvalidas -> {
                    editar { it.copy(contrasena = "") }
                    Aviso("Correo o contraseña incorrectos.", esError = true)
                }
                is ResultadoLogin.Bloqueada -> {
                    editar { it.copy(contrasena = "") }
                    Aviso(
                        "Demasiados intentos fallidos. Intenta en ${minutos(resultado.minutosRestantes)} " +
                                "o recupera tu contraseña.",
                        esError = true
                    )
                }
                is ResultadoLogin.Invalido -> Aviso(resultado.errores.first(), esError = true)
            }
        }
    }

    // También sirve para "Enviar otro código" desde el paso de restablecer: ahí el correo ya se
    // validó en el paso anterior y no deben bloquearlo los campos de la contraseña nueva.
    fun solicitarCodigo() {
        if (local.value.paso == PasoAcceso.SOLICITAR_CODIGO && !validarPaso()) return
        val correo = local.value.formulario.correo.trim()
        operaciones.ejecutar("Enviando código...") {
            when (val resultado = autenticacion.solicitarCodigo(correo)) {
                ResultadoSolicitudCodigo.Enviado -> {
                    irA(
                        PasoAcceso.RESTABLECER,
                        indicacion = "Si $correo es de una cuenta o de un cliente registrado, le enviamos un " +
                                "código de 6 dígitos. Revisa tus notificaciones (correo simulado). Si no llega, " +
                                "confirma con la pizzería el correo con que te registraron."
                    )
                    Aviso("Código enviado.", esError = false)
                }
                is ResultadoSolicitudCodigo.Invalido -> Aviso(resultado.error, esError = true)
            }
        }
    }

    fun restablecer() {
        if (!validarPaso()) return
        val datos = local.value.formulario
        operaciones.ejecutar("Cambiando contraseña...") {
            when (val resultado = autenticacion.restablecer(datos.correo, datos.codigo, datos.nueva, datos.confirmacion)) {
                ResultadoRestablecer.Restablecida -> {
                    irA(PasoAcceso.INICIAR_SESION, indicacion = "Contraseña actualizada. Ya puedes iniciar sesión.")
                    Aviso("Contraseña actualizada.", esError = false)
                }
                is ResultadoRestablecer.CodigoIncorrecto -> {
                    editar { it.copy(codigo = "") }
                    val intentos = resultado.intentosRestantes
                    Aviso("Código incorrecto. Te ${if (intentos == 1) "queda 1 intento" else "quedan $intentos intentos"}.", esError = true)
                }
                ResultadoRestablecer.CodigoNoVigente -> {
                    editar { it.copy(codigo = "") }
                    Aviso("El código venció o ya no es válido. Pide uno nuevo.", esError = true)
                }
                is ResultadoRestablecer.Invalido -> Aviso(resultado.errores.first(), esError = true)
            }
        }
    }

    fun avisoMostrado() = operaciones.avisoMostrado()

    // Marca el paso como intentado y dice si se puede enviar. Valida en el ViewModel para no
    // llamar al repositorio con datos que se sabe que no sirven; el repositorio valida de nuevo.
    private fun validarPaso(): Boolean {
        local.update { it.copy(intentado = true) }
        return !erroresDe(local.value.copy(intentado = true)).hayErrores
    }

    private fun irA(paso: PasoAcceso, indicacion: String?) = local.update {
        EstadoLocal(
            paso = paso,
            formulario = FormularioAcceso(correo = it.formulario.correo),
            indicacion = indicacion
        )
    }

    private fun editar(cambio: (FormularioAcceso) -> FormularioAcceso) =
        local.update { it.copy(formulario = cambio(it.formulario)) }

    private fun minutos(n: Long) = if (n == 1L) "1 minuto" else "$n minutos"

    companion object {
        fun fabrica(datos: ContenedorDatos) = viewModelFactory {
            initializer { AccesoViewModel(datos.autenticacion) }
        }
    }
}

// Errores visibles de cada campo según el paso. Las reglas de la contraseña nueva se muestran
// apenas se empieza a escribir, para guiar al usuario; las demás, después del primer intento.
private fun erroresDe(estado: EstadoLocal): ErroresAcceso {
    val f = estado.formulario
    fun mostrar(campo: String, error: String?) = if (estado.intentado || campo.isNotEmpty()) error else null
    return when (estado.paso) {
        PasoAcceso.INICIAR_SESION -> ErroresAcceso(
            correo = if (estado.intentado) errorCorreo(f.correo) else null,
            contrasena = if (estado.intentado) errorContrasenaIngresada(f.contrasena) else null
        )
        PasoAcceso.SOLICITAR_CODIGO -> ErroresAcceso(correo = if (estado.intentado) errorCorreo(f.correo) else null)
        PasoAcceso.RESTABLECER -> ErroresAcceso(
            codigo = if (estado.intentado) errorCodigo(f.codigo) else null,
            nueva = mostrar(f.nueva, errorContrasenaNueva(f.nueva)),
            confirmacion = if (estado.intentado) errorConfirmacion(f.nueva, f.confirmacion) else null
        )
    }
}
