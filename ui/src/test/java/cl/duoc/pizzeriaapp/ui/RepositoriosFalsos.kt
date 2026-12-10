package cl.duoc.pizzeriaapp.ui

import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import cl.duoc.pizzeriaapp.datos.ResumenPizzeria
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.modelo.RepartidorRegistrado
import cl.duoc.pizzeriaapp.repositorio.ClienteRepository
import cl.duoc.pizzeriaapp.repositorio.EstadoInventario
import cl.duoc.pizzeriaapp.repositorio.PedidoRepository
import cl.duoc.pizzeriaapp.repositorio.ProductoRepository
import cl.duoc.pizzeriaapp.repositorio.RepartidorRepository
import cl.duoc.pizzeriaapp.repositorio.ResultadoCambioEstado
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.repositorio.ResumenRepository
import kotlinx.coroutines.flow.MutableStateFlow

// Repositorios falsos para probar cada ViewModel aislado de la capa de datos. Son posibles
// porque los ViewModels dependen de interfaces: aquí se controla qué responde cada repositorio
// y se registra con qué datos lo llamaron.

class ClienteRepositoryFalso(iniciales: List<Cliente> = emptyList()) : ClienteRepository {
    override val clientes = MutableStateFlow(iniciales)
    var respuesta: (Cliente) -> ResultadoCliente = { ResultadoCliente.Registrado(it) }
    var antesDeResponder: suspend () -> Unit = {} // permite "congelar" la operación
    val llamadas = mutableListOf<List<String>>()

    override suspend fun registrar(nombre: String, telefono: String, correo: String, direccion: String): ResultadoCliente {
        llamadas.add(listOf(nombre, telefono, correo, direccion))
        antesDeResponder()
        val resultado = respuesta(Cliente(nombre, telefono, correo, direccion))
        if (resultado is ResultadoCliente.Registrado) clientes.value = clientes.value + resultado.cliente
        return resultado
    }
}

class PedidoRepositoryFalso : PedidoRepository {
    override val pedidos = MutableStateFlow(emptyList<PedidoRegistrado>())
    var respuesta: ResultadoPedido = ResultadoPedido.Rechazado("sin configurar")
    val llamadas = mutableListOf<Triple<Cliente, Producto, Int>>()
    val notasRecibidas = mutableListOf<String?>()
    var respuestaCambio: ResultadoCambioEstado = ResultadoCambioEstado.Rechazado("sin configurar")
    val cambiosPedidos = mutableListOf<Pair<String, Int>>() // ("avanzar" o "cancelar", N° de pedido)

    override suspend fun registrar(cliente: Cliente, producto: Producto, cantidad: Int, notas: String?): ResultadoPedido {
        llamadas.add(Triple(cliente, producto, cantidad))
        notasRecibidas.add(notas)
        return respuesta
    }

    override suspend fun avanzarEstado(id: Int): ResultadoCambioEstado {
        cambiosPedidos.add("avanzar" to id)
        return respuestaCambio
    }

    override suspend fun cancelar(id: Int): ResultadoCambioEstado {
        cambiosPedidos.add("cancelar" to id)
        return respuestaCambio
    }
}

class ProductoRepositoryFalso(
    productos: List<Producto> = emptyList(),
    inventario: EstadoInventario = EstadoInventario(emptyMap(), emptyList())
) : ProductoRepository {
    override val productos = MutableStateFlow(productos)
    override val inventario = MutableStateFlow(inventario)
}

class ResumenRepositoryFalso(inicial: ResumenPizzeria) : ResumenRepository {
    override val resumen = MutableStateFlow(inicial)
    var antesDeResponder: suspend () -> Unit = {}

    override suspend fun actualizar(): ResumenPizzeria {
        antesDeResponder()
        return resumen.value
    }
}

class RepartidorRepositoryFalso(iniciales: List<RepartidorRegistrado> = emptyList()) : RepartidorRepository {
    override val repartidores = MutableStateFlow(iniciales)
}
