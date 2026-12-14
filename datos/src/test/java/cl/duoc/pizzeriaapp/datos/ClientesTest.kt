package cl.duoc.pizzeriaapp.datos

import cl.duoc.pizzeriaapp.modelo.LineaPedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ClientesTest {

    private val fecha = LocalDate.of(2026, 12, 15)

    @Test
    fun cliente_valido_se_registra_con_datos_normalizados() {
        val clientes = RegistroClientes()
        val resultado = clientes.registrar("  Ana   Pérez ", "912345678", " ana@mail.cl ", " Av. Providencia 123 ")

        assertTrue(resultado is ResultadoCliente.Registrado)
        val cliente = (resultado as ResultadoCliente.Registrado).cliente
        assertEquals("Ana Pérez", cliente.nombre)
        assertEquals("+56 (912) 345-678", cliente.telefono)
        assertEquals("ana@mail.cl", cliente.correo)
        assertEquals("Av. Providencia 123", cliente.direccion)
        assertEquals(1, clientes.cantidad)
    }

    @Test
    fun cliente_repetido_no_se_duplica_y_conserva_los_datos_originales() {
        val clientes = RegistroClientes()
        clientes.registrar("Ana Pérez", "912345678", "ana@mail.cl", "Av. Providencia 123")
        val repetido = clientes.registrar("ANA PÉREZ", "987654321", "Ana@Mail.cl", "Otra dirección")

        assertTrue(repetido is ResultadoCliente.YaRegistrado)
        assertEquals("Av. Providencia 123", (repetido as ResultadoCliente.YaRegistrado).cliente.direccion)
        assertEquals(1, clientes.cantidad)
        assertEquals(1, clientes.duplicadosEvitados)
    }

    @Test
    fun datos_invalidos_no_registran_al_cliente() {
        val clientes = RegistroClientes()
        val resultado = clientes.registrar("A1", "123", "ana@", "")

        assertTrue(resultado is ResultadoCliente.Invalido)
        assertEquals(4, (resultado as ResultadoCliente.Invalido).errores.size)
        assertEquals(0, clientes.cantidad)
    }

    @Test
    fun resumen_se_actualiza_con_cada_cliente_y_pedido() {
        val clientes = RegistroClientes()
        val pedidos = RegistroPedidos(crearInventarioInicial())
        assertEquals(ResumenPizzeria(0, 0, null), ResumenPizzeria.desde(clientes, pedidos))

        val ana = (clientes.registrar("Ana Pérez", "912345678", "ana@mail.cl", "Av. Providencia 123")
                as ResultadoCliente.Registrado).cliente
        clientes.registrar("Luis Soto", "223456789", "luis@mail.cl", "Los Leones 456")
        val pepperoni = requireNotNull(crearCatalogoInicial().buscar("Pepperoni"))
        pedidos.registrar(ana, listOf(LineaPedido(pepperoni, 1)), fecha, null)

        val resumen = ResumenPizzeria.desde(clientes, pedidos)
        assertEquals(2, resumen.totalClientes)
        assertEquals(1, resumen.totalPedidos)
        assertEquals("Luis Soto", resumen.ultimoCliente?.nombre) // el último registrado, no el del último pedido
    }

    @Test
    fun cliente_repetido_no_cambia_el_ultimo_registrado() {
        val clientes = RegistroClientes()
        clientes.registrar("Ana Pérez", "912345678", "ana@mail.cl", "Av. Providencia 123")
        clientes.registrar("Luis Soto", "223456789", "luis@mail.cl", "Los Leones 456")
        clientes.registrar("ana pérez", "912345678", "ana@mail.cl", "Av. Providencia 123")

        assertEquals("Luis Soto", clientes.ultimo?.nombre)
    }

    @Test
    fun resumen_de_la_demostracion() {
        val clientes = RegistroClientes()
        val pedidos = RegistroPedidos(crearInventarioInicial())
        cargarDemostracion(crearCatalogoInicial(), clientes, pedidos, fecha)

        // Ana se registra una vez (la repetida se reconoce como la misma clienta) y sus
        // dos pedidos se combinan en uno: 2 clientes, 2 pedidos, último Luis.
        val resumen = ResumenPizzeria.desde(clientes, pedidos)
        assertEquals(2, resumen.totalClientes)
        assertEquals(2, resumen.totalPedidos)
        assertEquals("Luis Soto", resumen.ultimoCliente?.nombre)
        assertEquals(1, clientes.duplicadosEvitados)
        assertNull(RegistroClientes().ultimo)
    }
}
