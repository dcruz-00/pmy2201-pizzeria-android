package cl.duoc.pizzeriaapp.ui.acceso

import cl.duoc.pizzeriaapp.modelo.Rol
import cl.duoc.pizzeriaapp.modelo.UsuarioSesion
import cl.duoc.pizzeriaapp.repositorio.ResultadoLogin
import cl.duoc.pizzeriaapp.repositorio.ResultadoRestablecer
import cl.duoc.pizzeriaapp.ui.AutenticacionRepositoryFalso
import cl.duoc.pizzeriaapp.ui.ReglaDespachadorMain
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Pantalla de acceso (EFT): validación, mensajes de cada resultado y navegación por rol.
@OptIn(ExperimentalCoroutinesApi::class)
class AccesoViewModelTest {

    @get:Rule
    val reglaMain = ReglaDespachadorMain()

    private val admin = UsuarioSesion(1, "Administración", "admin@pizzeria.cl", Rol.PERSONAL, null)
    private val auth = AutenticacionRepositoryFalso()
    private val viewModel by lazy { AccesoViewModel(auth) }

    private fun TestScope.observar() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.estado.collect {} }
    }

    private val estado get() = viewModel.estado.value!!

    @Test
    fun con_sesion_vigente_entra_directo_sin_mostrar_el_formulario() = runTest {
        val conSesion = AccesoViewModel(AutenticacionRepositoryFalso(sesionInicial = admin))
        assertEquals(admin, conSesion.ingreso.first())
        assertNull(conSesion.estado.value)
    }

    @Test
    fun los_errores_aparecen_recien_al_intentar_y_no_se_llama_al_repositorio() = runTest {
        observar()
        assertNull(estado.errores.correo) // formulario recién abierto: sin rojo

        viewModel.iniciarSesion()
        assertEquals("Ingresa tu correo.", estado.errores.correo)
        assertEquals("Ingresa tu contraseña.", estado.errores.contrasena)
        assertTrue(auth.llamadas.isEmpty())

        viewModel.cambiarCorreo("admin@pizzeria.cl")
        assertNull(estado.errores.correo) // se corrige mientras escribe
    }

    @Test
    fun login_exitoso_navega_y_el_fallido_borra_la_contrasena() = runTest {
        observar()
        viewModel.cambiarCorreo("admin@pizzeria.cl")
        viewModel.cambiarContrasena("Incorrecta1")
        viewModel.iniciarSesion()
        assertEquals("Correo o contraseña incorrectos.", estado.operacion.aviso?.texto)
        assertEquals("", estado.formulario.contrasena)

        auth.respuestaLogin = ResultadoLogin.Exitoso(admin)
        viewModel.cambiarContrasena("Pizza2026")
        viewModel.iniciarSesion()
        assertEquals(admin, viewModel.ingreso.first())
    }

    @Test
    fun cuenta_bloqueada_informa_los_minutos() = runTest {
        observar()
        auth.respuestaLogin = ResultadoLogin.Bloqueada(1)
        viewModel.cambiarCorreo("admin@pizzeria.cl")
        viewModel.cambiarContrasena("x")
        viewModel.iniciarSesion()
        assertTrue(estado.operacion.aviso!!.texto.contains("Intenta en 1 minuto"))
    }

    @Test
    fun recuperacion_completa_vuelve_al_inicio_con_el_correo() = runTest {
        observar()
        viewModel.cambiarCorreo("admin@pizzeria.cl")
        viewModel.irARecuperar()
        assertEquals(PasoAcceso.SOLICITAR_CODIGO, estado.paso)

        viewModel.solicitarCodigo()
        assertEquals(PasoAcceso.RESTABLECER, estado.paso)
        assertTrue(estado.indicacion!!.contains("admin@pizzeria.cl"))

        viewModel.cambiarCodigo("12a34-56") // solo se aceptan dígitos, hasta 6
        assertEquals("123456", estado.formulario.codigo)
        viewModel.cambiarNueva("corta")
        assertEquals("Entre 8 y 64 caracteres.", estado.errores.nueva) // guía mientras escribe
        viewModel.cambiarNueva("NuevaClave9")
        viewModel.cambiarConfirmacion("NuevaClave9")
        viewModel.restablecer()

        assertEquals(PasoAcceso.INICIAR_SESION, estado.paso)
        assertEquals("admin@pizzeria.cl", estado.formulario.correo)
        assertEquals("", estado.formulario.nueva)
        assertEquals(listOf("codigo:admin@pizzeria.cl", "restablecer:admin@pizzeria.cl:123456"), auth.llamadas)
    }

    @Test
    fun reenviar_codigo_no_lo_bloquean_los_campos_vacios_del_paso_restablecer() = runTest {
        observar()
        viewModel.cambiarCorreo("admin@pizzeria.cl")
        viewModel.irARecuperar()
        viewModel.solicitarCodigo()
        viewModel.solicitarCodigo() // "Enviar otro código" con código y contraseña vacíos
        assertEquals(2, auth.llamadas.count { it.startsWith("codigo:") })
    }

    @Test
    fun codigo_incorrecto_informa_los_intentos_restantes() = runTest {
        observar()
        auth.respuestaRestablecer = ResultadoRestablecer.CodigoIncorrecto(1)
        viewModel.cambiarCorreo("admin@pizzeria.cl")
        viewModel.irARecuperar()
        viewModel.solicitarCodigo()
        viewModel.cambiarCodigo("000000")
        viewModel.cambiarNueva("NuevaClave9")
        viewModel.cambiarConfirmacion("NuevaClave9")
        viewModel.restablecer()
        assertEquals("Código incorrecto. Te queda 1 intento.", estado.operacion.aviso?.texto)
        assertEquals("", estado.formulario.codigo)
        assertEquals(PasoAcceso.RESTABLECER, estado.paso)
    }
}
