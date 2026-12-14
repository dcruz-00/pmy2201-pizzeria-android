package cl.duoc.pizzeriaapp.repositorio.room

import cl.duoc.pizzeriaapp.bd.CodigoEntity
import cl.duoc.pizzeriaapp.bd.SesionEntity
import cl.duoc.pizzeriaapp.bd.UsuarioEntity
import cl.duoc.pizzeriaapp.modelo.AUTOR_SISTEMA
import cl.duoc.pizzeriaapp.modelo.Rol
import cl.duoc.pizzeriaapp.modelo.TipoEvento
import cl.duoc.pizzeriaapp.modelo.UsuarioSesion
import cl.duoc.pizzeriaapp.repositorio.AutenticacionRepository
import cl.duoc.pizzeriaapp.repositorio.EnviadorCodigos
import cl.duoc.pizzeriaapp.repositorio.ResultadoLogin
import cl.duoc.pizzeriaapp.repositorio.ResultadoRestablecer
import cl.duoc.pizzeriaapp.repositorio.ResultadoSolicitudCodigo
import cl.duoc.pizzeriaapp.seguridad.Contrasenas
import cl.duoc.pizzeriaapp.seguridad.HashContrasena
import cl.duoc.pizzeriaapp.utilidades.errorCodigo
import cl.duoc.pizzeriaapp.utilidades.errorConfirmacion
import cl.duoc.pizzeriaapp.utilidades.errorContrasenaIngresada
import cl.duoc.pizzeriaapp.utilidades.errorContrasenaNueva
import cl.duoc.pizzeriaapp.utilidades.errorCorreo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

// Reglas de seguridad del acceso.
const val MAX_INTENTOS_LOGIN = 5
const val MINUTOS_BLOQUEO = 5L
const val MINUTOS_VIGENCIA_CODIGO = 10L
const val MAX_INTENTOS_CODIGO = 5
const val HORAS_SESION = 12L

private const val MS_POR_MINUTO = 60_000L

// El código de 6 dígitos ya está limitado a 5 intentos y 10 minutos: su hash necesita menos
// iteraciones que una contraseña, que puede ser atacada sin límite si se roba la base de datos.
private const val ITERACIONES_CODIGO = 10_000

internal class AutenticacionRepositoryRoom(
    private val fuente: FuenteDatosRoom,
    private val enviador: EnviadorCodigos
) : AutenticacionRepository {

    private val bd = fuente.bd
    private val dao = bd.usuarios()

    override val sesion: Flow<UsuarioSesion?> =
        fuente.observar { dao.observarSesion() }
            .map { fila -> fila?.takeIf { it.sesion.venceEn > fuente.ahora() }?.usuario?.aSesion() }

    override suspend fun sesionActual(): UsuarioSesion? = fuente.transaccion {
        val fila = dao.sesion() ?: return@transaccion null
        if (fila.sesion.venceEn <= fuente.ahora()) {
            dao.cerrarSesion()
            null
        } else {
            fila.usuario.aSesion()
        }
    }

    override suspend fun iniciarSesion(correo: String, contrasena: String): ResultadoLogin {
        val errores = listOfNotNull(errorCorreo(correo), errorContrasenaIngresada(contrasena))
        if (errores.isNotEmpty()) return ResultadoLogin.Invalido(errores)

        val usuario = fuente.consultar { dao.buscarPorCorreo(correo.trim()) }
        if (usuario == null || !usuario.activada) {
            // Se calcula un hash igual: sin esto, un correo inexistente respondería más rápido
            // y el tiempo de respuesta revelaría qué correos tienen cuenta.
            withContext(Dispatchers.Default) { Contrasenas.calcular(contrasena) }
            fuente.transaccion {
                fuente.registrarEvento(
                    TipoEvento.SESION_FALLIDA, "Intento con ${correo.trim().take(60)}: correo sin cuenta activa.",
                    autor = AUTOR_SISTEMA
                )
            }
            return ResultadoLogin.CredencialesInvalidas
        }
        val ahora = fuente.ahora()
        usuario.bloqueadaHasta?.let { hasta ->
            if (hasta > ahora) return ResultadoLogin.Bloqueada(minutosHasta(hasta, ahora))
        }

        // El hash es lento a propósito (~100 ms): se calcula en un hilo de cálculo, fuera de la
        // transacción, para no retener la base de datos.
        val correcta = withContext(Dispatchers.Default) {
            Contrasenas.verificar(contrasena, HashContrasena(usuario.hash, usuario.sal, usuario.iteraciones))
        }

        return fuente.transaccion {
            val actual = dao.buscarPorCorreo(usuario.correo) ?: return@transaccion ResultadoLogin.CredencialesInvalidas
            if (correcta) {
                dao.actualizar(actual.copy(intentosFallidos = 0, bloqueadaHasta = null))
                dao.guardarSesion(
                    SesionEntity(usuarioId = actual.id, iniciadaEn = ahora, venceEn = ahora + HORAS_SESION * 60 * MS_POR_MINUTO)
                )
                fuente.registrarEvento(
                    TipoEvento.SESION_INICIADA, "${actual.nombre} inició sesión (${actual.rol.etiqueta.lowercase()}).",
                    clienteId = actual.clienteId, autor = actual.nombre
                )
                ResultadoLogin.Exitoso(actual.aSesion())
            } else {
                val intentos = actual.intentosFallidos + 1
                if (intentos >= MAX_INTENTOS_LOGIN) {
                    // Al bloquear se reinicia el contador: después del bloqueo hay otros 5 intentos.
                    val hasta = ahora + MINUTOS_BLOQUEO * MS_POR_MINUTO
                    dao.actualizar(actual.copy(intentosFallidos = 0, bloqueadaHasta = hasta))
                    fuente.registrarEvento(
                        TipoEvento.CUENTA_BLOQUEADA,
                        "Cuenta de ${actual.correo} bloqueada $MINUTOS_BLOQUEO minutos tras $MAX_INTENTOS_LOGIN intentos fallidos.",
                        clienteId = actual.clienteId, autor = AUTOR_SISTEMA
                    )
                    ResultadoLogin.Bloqueada(MINUTOS_BLOQUEO)
                } else {
                    dao.actualizar(actual.copy(intentosFallidos = intentos))
                    fuente.registrarEvento(
                        TipoEvento.SESION_FALLIDA, "Contraseña incorrecta para ${actual.correo} (intento $intentos de $MAX_INTENTOS_LOGIN).",
                        clienteId = actual.clienteId, autor = AUTOR_SISTEMA
                    )
                    ResultadoLogin.CredencialesInvalidas
                }
            }
        }
    }

    // El evento se registra antes de borrar la sesión, así su autor es quien la cierra.
    override suspend fun cerrarSesion() = fuente.transaccion {
        val actual = dao.sesion()
        if (actual != null) {
            fuente.registrarEvento(TipoEvento.SESION_CERRADA, "${actual.usuario.nombre} cerró sesión.", clienteId = actual.usuario.clienteId)
        }
        dao.cerrarSesion()
    }

    override suspend fun solicitarCodigo(correo: String): ResultadoSolicitudCodigo {
        errorCorreo(correo)?.let { return ResultadoSolicitudCodigo.Invalido(it) }

        val envio = fuente.transaccion {
            val usuario = dao.buscarPorCorreo(correo.trim()) ?: crearCuentaDeCliente(correo.trim())
                ?: return@transaccion null // ni usuario ni cliente con ese correo
            val codigo = Contrasenas.nuevoCodigo()
            val hash = Contrasenas.calcular(codigo, ITERACIONES_CODIGO)
            dao.guardarCodigo(
                CodigoEntity(
                    usuarioId = usuario.id, hash = hash.hash, sal = hash.sal, iteraciones = hash.iteraciones,
                    venceEn = fuente.ahora() + MINUTOS_VIGENCIA_CODIGO * MS_POR_MINUTO
                )
            )
            fuente.registrarEvento(
                TipoEvento.CODIGO_SOLICITADO, "Código de recuperación enviado a ${usuario.correo}.",
                clienteId = usuario.clienteId, autor = AUTOR_SISTEMA
            )
            usuario to codigo
        }
        // Se envía después de confirmar la transacción: si fallara al guardar, no se envía un
        // código que no sirve.
        envio?.let { (usuario, codigo) -> enviador.enviar(usuario.correo, usuario.nombre, codigo, MINUTOS_VIGENCIA_CODIGO) }
        // Misma respuesta exista o no la cuenta (no se revela qué correos están registrados).
        return ResultadoSolicitudCodigo.Enviado
    }

    override suspend fun restablecer(correo: String, codigo: String, nueva: String, confirmacion: String): ResultadoRestablecer {
        val errores = listOfNotNull(
            errorCorreo(correo),
            errorCodigo(codigo),
            errorContrasenaNueva(nueva),
            errorConfirmacion(nueva, confirmacion)
        )
        if (errores.isNotEmpty()) return ResultadoRestablecer.Invalido(errores)

        val nuevoHash = withContext(Dispatchers.Default) { Contrasenas.calcular(nueva) }

        return fuente.transaccion {
            val usuario = dao.buscarPorCorreo(correo.trim()) ?: return@transaccion ResultadoRestablecer.CodigoNoVigente
            val guardado = dao.codigo(usuario.id) ?: return@transaccion ResultadoRestablecer.CodigoNoVigente
            if (guardado.venceEn <= fuente.ahora()) {
                dao.borrarCodigo(usuario.id)
                return@transaccion ResultadoRestablecer.CodigoNoVigente
            }
            val correcto = Contrasenas.verificar(codigo.trim(), HashContrasena(guardado.hash, guardado.sal, guardado.iteraciones))
            if (!correcto) {
                val intentos = guardado.intentos + 1
                return@transaccion if (intentos >= MAX_INTENTOS_CODIGO) {
                    dao.borrarCodigo(usuario.id) // agotado: hay que pedir otro
                    ResultadoRestablecer.CodigoNoVigente
                } else {
                    dao.actualizarCodigo(guardado.copy(intentos = intentos))
                    ResultadoRestablecer.CodigoIncorrecto(MAX_INTENTOS_CODIGO - intentos)
                }
            }
            dao.actualizar(
                usuario.copy(
                    hash = nuevoHash.hash, sal = nuevoHash.sal, iteraciones = nuevoHash.iteraciones,
                    intentosFallidos = 0, bloqueadaHasta = null
                )
            )
            dao.borrarCodigo(usuario.id) // un código se usa una sola vez
            val accion = if (usuario.activada) "cambió su contraseña" else "activó su cuenta"
            fuente.registrarEvento(
                TipoEvento.CONTRASENA_CAMBIADA, "${usuario.nombre} $accion con un código de recuperación.",
                clienteId = usuario.clienteId, autor = usuario.nombre
            )
            ResultadoRestablecer.Restablecida
        }
    }

    // Cuenta sin activar para un cliente registrado por el personal que todavía no tiene cuenta.
    private suspend fun crearCuentaDeCliente(correo: String): UsuarioEntity? {
        val cliente = bd.clientes().buscarPorCorreo(correo) ?: return null
        val cuenta = UsuarioEntity(nombre = cliente.nombre, correo = cliente.correo, rol = Rol.CLIENTE, clienteId = cliente.id)
        return cuenta.copy(id = dao.insertar(cuenta))
    }

    // Redondea hacia arriba: con 30 segundos restantes se informa "1 minuto", no "0".
    private fun minutosHasta(hasta: Long, ahora: Long): Long = (hasta - ahora + MS_POR_MINUTO - 1) / MS_POR_MINUTO
}

internal fun UsuarioEntity.aSesion(): UsuarioSesion = UsuarioSesion(id, nombre, correo, rol, clienteId)
