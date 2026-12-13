package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import cl.duoc.pizzeriaapp.modelo.Cliente
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Test
import java.time.LocalDate

// Pruebas de integración de la capa de datos: repositorios reales sobre la misma fuente,
// a través del contenedor (como los usará la app), sin latencia y con fecha fija.
// EFT: repositorios Room sobre una base de datos en memoria (ver ContenedorDePrueba.kt).
class RepositoriosRoomTest {

    private val datos = nuevoContenedor()

    @After
    fun cerrar() = datos.cerrar()

    @Test
    fun la_primera_lectura_carga_los_datos_de_demostracion() = runBlocking {
        val resumen = datos.resumen.resumen.first()
        assertEquals(2, resumen.totalClientes)
        assertEquals(2, resumen.totalPedidos)
        assertEquals("Luis Soto", resumen.ultimoCliente?.nombre)

        val pedidos = datos.pedidos.pedidos.first()
        assertEquals(listOf(1001, 1003), pedidos.map { it.id })
        assertEquals(listOf(1001, 1002), pedidos.first().pedidosOrigen) // el combinado
        assertEquals(10, datos.productos.productos.first().size)
    }

    @Test
    fun registrar_cliente_actualiza_clientes_y_resumen() = runBlocking {
        val resultado = datos.clientes.registrar("Marta Díaz", "934567890", "marta@mail.cl", "Irarrázaval 789")

        assertTrue(resultado is ResultadoCliente.Registrado)
        assertEquals("Marta Díaz", datos.clientes.clientes.first().last().nombre)
        val resumen = datos.resumen.resumen.first()
        assertEquals(3, resumen.totalClientes)
        assertEquals("Marta Díaz", resumen.ultimoCliente?.nombre)
    }

    @Test
    fun cliente_invalido_no_cambia_los_datos() = runBlocking {
        val resultado = datos.clientes.registrar("", "1", "sin-correo", "")

        assertTrue(resultado is ResultadoCliente.Invalido)
        assertEquals(2, datos.clientes.clientes.first().size)
    }

    @Test
    fun registrar_pedido_descuenta_stock_que_ve_el_repositorio_de_productos() = runBlocking {
        val luis = datos.clientes.clientes.first().last()
        val napolitana = datos.productos.productos.first().first { it.nombre == "Napolitana" }
        val aceitunasAntes = datos.productos.inventario.first().stock.getValue("aceitunas")

        val resultado = datos.pedidos.registrar(luis, napolitana, 2)

        assertTrue(resultado is ResultadoPedido.Registrado)
        assertEquals(1004, (resultado as ResultadoPedido.Registrado).pedido.id)
        assertEquals(aceitunasAntes - 2, datos.productos.inventario.first().stock.getValue("aceitunas"))
        assertEquals("Pedido N° 1004", datos.productos.inventario.first().movimientos.last().descripcion)
        assertEquals(3, datos.resumen.resumen.first().totalPedidos)
    }

    @Test
    fun pedido_sin_ingredientes_no_se_guarda_ni_descuenta_stock() = runBlocking {
        val luis = datos.clientes.clientes.first().last()
        val pepperoni = datos.productos.productos.first().first { it.nombre == "Pepperoni" }
        val stockAntes = datos.productos.inventario.first().stock

        val resultado = datos.pedidos.registrar(luis, pepperoni, 10)

        assertTrue(resultado is ResultadoPedido.SinIngredientes)
        assertEquals(stockAntes, datos.productos.inventario.first().stock)
        assertEquals(2, datos.pedidos.pedidos.first().size)
    }

    @Test
    fun pedido_de_cliente_no_registrado_o_cantidad_invalida_se_rechaza_sin_excepcion() = runBlocking {
        val producto = datos.productos.productos.first().first()
        val desconocido = Cliente("Pía Rojas", "+56 (911) 111-111", "pia@mail.cl", "Calle 1")
        val luis = datos.clientes.clientes.first().last()

        assertTrue(datos.pedidos.registrar(desconocido, producto, 1) is ResultadoPedido.Rechazado)
        assertTrue(datos.pedidos.registrar(luis, producto, 0) is ResultadoPedido.Rechazado)
        assertEquals(2, datos.pedidos.pedidos.first().size)
    }

    @Test
    fun contenedores_distintos_no_comparten_datos() = runBlocking {
        datos.clientes.registrar("Marta Díaz", "934567890", "marta@mail.cl", "Irarrázaval 789")
        val otro = nuevoContenedor()
        assertEquals(2, otro.clientes.clientes.first().size)
        otro.cerrar()
    }
}
