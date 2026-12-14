package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.datos.CUENTA_CLIENTE
import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// EFT: editar y eliminar clientes en Room (con su cuenta y sus pedidos).
class ClientesCrudRoomTest {

    private val datos = nuevoContenedor()

    @After
    fun cerrar() = datos.cerrar()

    private suspend fun cliente(correo: String) = datos.clientes.clientes.first().first { it.correo == correo }

    @Test
    fun editar_cambia_los_datos_y_tambien_el_correo_de_su_cuenta() = runBlocking {
        val ana = cliente("ana@mail.cl")
        val resultado = datos.clientes.actualizar(ana.id, "  Ana   Pérez ", "912345678", "ana.perez@mail.cl", "Av. Italia 900", " paga con tarjeta ")
        val actualizada = (resultado as ResultadoCliente.Actualizado).cliente
        assertEquals("Ana Pérez", actualizada.nombre) // sin espacios sobrantes, igual que al registrar
        assertEquals("+56 (912) 345-678", actualizada.telefono) // formato de formatearTelefono
        assertEquals("paga con tarjeta", actualizada.preferencias)

        // La cuenta de Ana ahora entra con el correo nuevo.
        assertTrue(datos.autenticacion.iniciarSesion("ana.perez@mail.cl", CUENTA_CLIENTE.contrasena) is ResultadoLogin.Exitoso)
    }

    @Test
    fun no_se_puede_usar_el_correo_de_otro_cliente_ni_del_personal() = runBlocking {
        val luis = cliente("luis@mail.cl")
        val repetido = datos.clientes.actualizar(luis.id, "Luis Soto", "912345678", "ANA@mail.cl", "Los Leones 456", "")
        assertEquals("Ana Pérez", (repetido as ResultadoCliente.YaRegistrado).cliente.nombre)

        val personal = datos.clientes.actualizar(luis.id, "Luis Soto", "912345678", "admin@pizzeria.cl", "Los Leones 456", "")
        assertEquals(listOf("Correo: ya lo usa una cuenta del personal."), (personal as ResultadoCliente.Invalido).errores)
    }

    @Test
    fun no_se_elimina_un_cliente_con_pedidos_en_curso() = runBlocking {
        val luis = cliente("luis@mail.cl") // su pedido N° 1003 sigue en preparación
        val resultado = datos.clientes.eliminar(luis.id)
        assertEquals("Luis Soto tiene 1 pedido en curso. Termínalos o cancélalos antes de eliminarlo.", (resultado as ResultadoEliminacion.Rechazado).motivo)
    }

    @Test
    fun eliminar_borra_sus_pedidos_terminados_y_su_cuenta() = runBlocking {
        val ana = cliente("ana@mail.cl")
        val pedidoDeAna = datos.pedidos.pedidos.first().first { it.cliente.id == ana.id }.id
        datos.pedidos.cancelar(pedidoDeAna)

        val resultado = datos.clientes.eliminar(ana.id)
        assertEquals("Cliente Ana Pérez eliminado junto con 1 pedido de su historial.", (resultado as ResultadoEliminacion.Eliminado).mensaje)
        assertTrue(datos.pedidos.pedidos.first().none { it.id == pedidoDeAna })
        assertEquals(ResultadoLogin.CredencialesInvalidas, datos.autenticacion.iniciarSesion(CUENTA_CLIENTE.correo, CUENTA_CLIENTE.contrasena))
    }
}
