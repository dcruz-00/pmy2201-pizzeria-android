package cl.duoc.pizzeriaapp.repositorio.local

import cl.duoc.pizzeriaapp.datos.ResultadoRegistro
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.modelo.instantanea
import cl.duoc.pizzeriaapp.repositorio.PedidoRepository
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.utilidades.Resultado
import cl.duoc.pizzeriaapp.utilidades.intentar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class PedidoRepositoryLocal(private val fuente: FuenteDatosLocal) : PedidoRepository {

    override val pedidos: Flow<List<PedidoRegistrado>> =
        fuente.instantanea.map { it.pedidos }.distinctUntilChanged()

    override suspend fun registrar(cliente: Cliente, producto: Producto, cantidad: Int): ResultadoPedido =
        fuente.operar {
            // intentar convierte en Resultado.Fallo los rechazos del modelo (require / check).
            val resultado = intentar {
                require(cliente in fuente.clientes) { "${cliente.nombre} no está registrado como cliente." }
                fuente.pedidos.registrar(cliente, listOf(LineaPedido(producto, cantidad)), fuente.fechaDeHoy(), notas = null)
            }
            when (resultado) {
                is Resultado.Fallo -> ResultadoPedido.Rechazado(resultado.mensaje)
                is Resultado.Exito -> when (val registro = resultado.valor) {
                    is ResultadoRegistro.Registrado -> ResultadoPedido.Registrado(registro.pedido.instantanea())
                    is ResultadoRegistro.SinIngredientes -> ResultadoPedido.SinIngredientes(registro.faltantes)
                }
            }
        }
}
