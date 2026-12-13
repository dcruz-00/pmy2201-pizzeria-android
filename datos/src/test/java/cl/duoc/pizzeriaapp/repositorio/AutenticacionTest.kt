package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.datos.CUENTA_CLIENTE
import cl.duoc.pizzeriaapp.datos.CUENTA_PERSONAL
import cl.duoc.pizzeriaapp.modelo.Rol
import cl.duoc.pizzeriaapp.repositorio.room.HORAS_SESION
import cl.duoc.pizzeriaapp.repositorio.room.MAX_INTENTOS_CODIGO
import cl.duoc.pizzeriaapp.repositorio.room.MAX_INTENTOS_LOGIN
import cl.duoc.pizzeriaapp.repositorio.room.MINUTOS_BLOQUEO
import cl.duoc.pizzeriaapp.repositorio.room.MINUTOS_VIGENCIA_CODIGO
import cl.duoc.pizzeriaapp.seguridad.Contrasenas
import cl.duoc.pizzeriaapp.seguridad.HashContrasena
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Autenticación (EFT): inicio de sesión, bloqueo, sesión y recuperación de contraseña.
// El reloj es una variable: avanzar el tiempo no requiere esperar.
class AutenticacionTest {

    private var ahora = 1_800_000_000_000L
    private val codigos = mutableMapOf<String, String>() // correo -> último código "enviado"
    private val datos = nuevoContenedor(reloj = { ahora }, enviador = { correo, _, codigo, _ -> codigos[correo] = codigo })
    private val auth = datos.autenticacion

    @After
    fun cerrar() = datos.cerrar()

    private fun avanzarMinutos(minutos: Long) {
        ahora += minutos * 60_000
    }

    @Test
    fun el_hash_no_es_la_contrasena_y_usa_sal_distinta_cada_vez() {
        val a = Contrasenas.calcular("Pizza2026")
        val b = Contrasenas.calcular("Pizza2026")
        assertFalse(a.hash.contains("Pizza2026"))
        assertNotEquals(a.hash, b.hash) // misma contraseña, distinta sal
        assertTrue(Contrasenas.verificar("Pizza2026", a))
        assertFalse(Contrasenas.verificar("pizza2026", a))
        assertFalse(Contrasenas.verificar("Pizza2026", HashContrasena(a.hash, b.sal, a.iteraciones)))
    }

    @Test
    fun login_correcto_inicia_sesion_con_el_rol_de_la_cuenta() = runBlocking {
        val personal = auth.iniciarSesion(" ADMIN@pizzeria.cl ", CUENTA_PERSONAL.contrasena) // ignora mayúsculas y espacios
        assertEquals(Rol.PERSONAL, (personal as ResultadoLogin.Exitoso).usuario.rol)
        assertEquals(Rol.PERSONAL, auth.sesionActual()?.rol)

        val cliente = auth.iniciarSesion(CUENTA_CLIENTE.correo, CUENTA_CLIENTE.contrasena) as ResultadoLogin.Exitoso
        assertEquals(Rol.CLIENTE, cliente.usuario.rol)
        val ana = datos.clientes.clientes.first().first { it.correo == CUENTA_CLIENTE.correo }
        assertEquals(ana.id, cliente.usuario.clienteId) // la sesión nueva reemplaza a la anterior
        assertEquals(cliente.usuario, auth.sesion.first())
    }

    @Test
    fun correo_inexistente_y_contrasena_incorrecta_responden_igual() = runBlocking {
        assertEquals(ResultadoLogin.CredencialesInvalidas, auth.iniciarSesion("nadie@mail.cl", "Pizza2026"))
        assertEquals(ResultadoLogin.CredencialesInvalidas, auth.iniciarSesion(CUENTA_PERSONAL.correo, "Pizza2025"))
        assertTrue(auth.iniciarSesion("", "") is ResultadoLogin.Invalido)
        assertNull(auth.sesionActual())
    }

    @Test
    fun cinco_intentos_fallidos_bloquean_la_cuenta_por_cinco_minutos() = runBlocking {
        repeat(MAX_INTENTOS_LOGIN - 1) { auth.iniciarSesion(CUENTA_PERSONAL.correo, "Incorrecta1") }
        assertEquals(ResultadoLogin.Bloqueada(MINUTOS_BLOQUEO), auth.iniciarSesion(CUENTA_PERSONAL.correo, "Incorrecta1"))

        // Bloqueada: ni siquiera la contraseña correcta entra.
        avanzarMinutos(2)
        assertEquals(ResultadoLogin.Bloqueada(3), auth.iniciarSesion(CUENTA_PERSONAL.correo, CUENTA_PERSONAL.contrasena))

        avanzarMinutos(3)
        assertTrue(auth.iniciarSesion(CUENTA_PERSONAL.correo, CUENTA_PERSONAL.contrasena) is ResultadoLogin.Exitoso)
    }

    @Test
    fun la_sesion_vence_y_cerrar_sesion_la_termina() = runBlocking {
        auth.iniciarSesion(CUENTA_PERSONAL.correo, CUENTA_PERSONAL.contrasena)
        auth.cerrarSesion()
        assertNull(auth.sesionActual())

        auth.iniciarSesion(CUENTA_PERSONAL.correo, CUENTA_PERSONAL.contrasena)
        avanzarMinutos(HORAS_SESION * 60)
        assertNull(auth.sesionActual())
    }

    @Test
    fun recuperar_contrasena_con_el_codigo_enviado() = runBlocking {
        assertEquals(ResultadoSolicitudCodigo.Enviado, auth.solicitarCodigo(CUENTA_PERSONAL.correo))
        val codigo = codigos.getValue(CUENTA_PERSONAL.correo)
        assertEquals(6, codigo.length)

        val resultado = auth.restablecer(CUENTA_PERSONAL.correo, codigo, "NuevaClave9", "NuevaClave9")
        assertEquals(ResultadoRestablecer.Restablecida, resultado)
        assertEquals(ResultadoLogin.CredencialesInvalidas, auth.iniciarSesion(CUENTA_PERSONAL.correo, CUENTA_PERSONAL.contrasena))
        assertTrue(auth.iniciarSesion(CUENTA_PERSONAL.correo, "NuevaClave9") is ResultadoLogin.Exitoso)

        // El código se usa una sola vez.
        assertEquals(ResultadoRestablecer.CodigoNoVigente, auth.restablecer(CUENTA_PERSONAL.correo, codigo, "OtraClave9", "OtraClave9"))
    }

    @Test
    fun el_codigo_vence_y_se_agota_con_intentos_fallidos() = runBlocking {
        auth.solicitarCodigo(CUENTA_PERSONAL.correo)
        val codigo = codigos.getValue(CUENTA_PERSONAL.correo)
        val incorrecto = if (codigo == "000000") "111111" else "000000"

        assertEquals(ResultadoRestablecer.CodigoIncorrecto(MAX_INTENTOS_CODIGO - 1), auth.restablecer(CUENTA_PERSONAL.correo, incorrecto, "NuevaClave9", "NuevaClave9"))
        repeat(MAX_INTENTOS_CODIGO - 2) { auth.restablecer(CUENTA_PERSONAL.correo, incorrecto, "NuevaClave9", "NuevaClave9") }
        assertEquals(ResultadoRestablecer.CodigoNoVigente, auth.restablecer(CUENTA_PERSONAL.correo, incorrecto, "NuevaClave9", "NuevaClave9"))
        assertEquals(ResultadoRestablecer.CodigoNoVigente, auth.restablecer(CUENTA_PERSONAL.correo, codigo, "NuevaClave9", "NuevaClave9"))

        auth.solicitarCodigo(CUENTA_PERSONAL.correo)
        avanzarMinutos(MINUTOS_VIGENCIA_CODIGO)
        assertEquals(ResultadoRestablecer.CodigoNoVigente, auth.restablecer(CUENTA_PERSONAL.correo, codigos.getValue(CUENTA_PERSONAL.correo), "NuevaClave9", "NuevaClave9"))
    }

    @Test
    fun restablecer_tambien_desbloquea_la_cuenta() = runBlocking {
        repeat(MAX_INTENTOS_LOGIN) { auth.iniciarSesion(CUENTA_PERSONAL.correo, "Incorrecta1") }
        auth.solicitarCodigo(CUENTA_PERSONAL.correo)
        auth.restablecer(CUENTA_PERSONAL.correo, codigos.getValue(CUENTA_PERSONAL.correo), "NuevaClave9", "NuevaClave9")
        assertTrue(auth.iniciarSesion(CUENTA_PERSONAL.correo, "NuevaClave9") is ResultadoLogin.Exitoso)
    }

    @Test
    fun un_cliente_sin_cuenta_la_activa_con_el_mismo_flujo() = runBlocking {
        // Luis es cliente de la demostración, pero no tiene cuenta.
        assertEquals(ResultadoLogin.CredencialesInvalidas, auth.iniciarSesion("luis@mail.cl", "Cualquiera1"))

        auth.solicitarCodigo("luis@mail.cl")
        auth.restablecer("luis@mail.cl", codigos.getValue("luis@mail.cl"), "LuisClave1", "LuisClave1")

        val luis = auth.iniciarSesion("luis@mail.cl", "LuisClave1") as ResultadoLogin.Exitoso
        assertEquals(Rol.CLIENTE, luis.usuario.rol)
        assertEquals("Luis Soto", luis.usuario.nombre)
    }

    @Test
    fun correo_desconocido_recibe_la_misma_respuesta_y_ningun_codigo() = runBlocking {
        assertEquals(ResultadoSolicitudCodigo.Enviado, auth.solicitarCodigo("nadie@mail.cl"))
        assertTrue(codigos.isEmpty())
        assertTrue(auth.solicitarCodigo("no-es-correo") is ResultadoSolicitudCodigo.Invalido)
    }

    @Test
    fun contrasena_nueva_debil_o_sin_confirmar_se_rechaza() = runBlocking {
        auth.solicitarCodigo(CUENTA_PERSONAL.correo)
        val codigo = codigos.getValue(CUENTA_PERSONAL.correo)
        val resultado = auth.restablecer(CUENTA_PERSONAL.correo, codigo, "corta", "otra")
        assertEquals(2, (resultado as ResultadoRestablecer.Invalido).errores.size)
        // El código sigue vigente: un error de formato no gasta intentos.
        assertEquals(ResultadoRestablecer.Restablecida, auth.restablecer(CUENTA_PERSONAL.correo, codigo, "NuevaClave9", "NuevaClave9"))
    }
}
