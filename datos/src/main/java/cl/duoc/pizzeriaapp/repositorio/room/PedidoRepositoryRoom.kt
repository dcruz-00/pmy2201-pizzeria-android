package cl.duoc.pizzeriaapp.repositorio.room

import cl.duoc.pizzeriaapp.bd.LineaPedidoEntity
import cl.duoc.pizzeriaapp.bd.MovimientoEntity
import cl.duoc.pizzeriaapp.bd.PedidoEntity
import cl.duoc.pizzeriaapp.bd.StockEntity
import cl.duoc.pizzeriaapp.bd.aEntidad
import cl.duoc.pizzeriaapp.bd.aModelo
import cl.duoc.pizzeriaapp.datos.Despacho
import cl.duoc.pizzeriaapp.datos.MAX_PEDIDOS_DIA
import cl.duoc.pizzeriaapp.inventario.Inventario
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.Pedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.modelo.instantanea
import cl.duoc.pizzeriaapp.repositorio.PedidoRepository
import cl.duoc.pizzeriaapp.repositorio.ResultadoCambioEstado
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.utilidades.Resultado
import cl.duoc.pizzeriaapp.utilidades.intentar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

internal class PedidoRepositoryRoom(private val fuente: FuenteDatosRoom) : PedidoRepository {

    private val bd = fuente.bd

    // Armar los pedidos (buscar productos, calcular totales con reflection) se hace en un hilo
    // de fondo (flowOn), no en el principal.
    override val pedidos: Flow<List<PedidoRegistrado>> =
        fuente.observar { bd.pedidos().observarTodos() }
            .map { filas -> filas.map { it.aModelo(fuente.catalogo).instantanea() } }
            .flowOn(Dispatchers.Default)

    // Mismas reglas que RegistroPedidos (máximo del día, costo válido, ingredientes suficientes),
    // ahora dentro de una transacción: el pedido y el descuento de stock se guardan juntos.
    override suspend fun registrar(cliente: Cliente, producto: Producto, cantidad: Int, notas: String?): ResultadoPedido =
        fuente.transaccion {
            val hoy = fuente.fechaDeHoy()
            // intentar convierte en Resultado.Fallo los rechazos del modelo (require / check).
            val validado = intentar {
                require(cliente.id != 0L && bd.clientes().buscar(cliente.id) != null) {
                    "${cliente.nombre} no está registrado como cliente."
                }
                check(bd.pedidos().contarDelDia(hoy) < MAX_PEDIDOS_DIA) {
                    "Se alcanzó el máximo de $MAX_PEDIDOS_DIA pedidos del día."
                }
                // N° provisional: el real lo asigna la base de datos al insertar.
                Pedido(0, cliente, listOf(LineaPedido(producto, cantidad)), hoy, notas).also { it.calcularTotal() }
            }
            val pedido = when (validado) {
                is Resultado.Fallo -> return@transaccion ResultadoPedido.Rechazado(validado.mensaje)
                is Resultado.Exito -> validado.valor
            }

            val inventario = Inventario(bd.inventario().stock().associate { it.ingrediente to it.cantidad })
            val faltantes = inventario.calcularFaltantes(inventario.calcularNecesarios(pedido.lineas))
            if (faltantes.isNotEmpty()) return@transaccion ResultadoPedido.SinIngredientes(faltantes)

            val momento = fuente.ahora()
            val id = bd.pedidos().insertar(
                PedidoEntity(clienteId = cliente.id, fecha = hoy, notas = pedido.notas, creadoEn = momento, actualizadoEn = momento)
            ).toInt()
            bd.pedidos().insertarLineas(pedido.lineas.map { LineaPedidoEntity(pedidoId = id, producto = it.producto.nombre, cantidad = it.cantidad) })

            // Ya se verificó que alcanza: prepararLote descuenta y deja el movimiento en el historial.
            inventario.prepararLote(pedido.lineas, "Pedido N° $id")
            bd.inventario().actualizarStock(inventario.stockActual().map { (ingrediente, cantidad) -> StockEntity(ingrediente, cantidad) })
            val movimiento = inventario.historial.last()
            bd.inventario().insertarMovimiento(MovimientoEntity(descripcion = movimiento.descripcion, cambios = movimiento.cambios, momento = momento))

            ResultadoPedido.Registrado(Pedido(id, pedido.cliente, pedido.lineas, hoy, pedido.notas).instantanea())
        }

    // Despacho decide el estado siguiente y asigna o libera al repartidor. Devuelve solo un
    // mensaje, así que se compara el estado antes y después para saber si el cambio se hizo.
    override suspend fun avanzarEstado(id: Int): ResultadoCambioEstado =
        fuente.transaccion {
            val fila = bd.pedidos().buscar(id)
                ?: return@transaccion ResultadoCambioEstado.Rechazado("No existe el pedido N° $id.")
            val repartidores = bd.repartidores().todos().map { it.aModelo() }
            val pedido = fila.aModelo(fuente.catalogo, repartidores.associateBy { it.id })
            val anterior = pedido.estado
            val disponiblesAntes = repartidores.associateWith { it.disponible }

            val mensaje = Despacho(repartidores).avanzarEstado(pedido)
            if (pedido.estado == anterior) return@transaccion ResultadoCambioEstado.Rechazado(mensaje)

            bd.pedidos().actualizarEstado(id, pedido.estado, pedido.repartidor?.id, fuente.ahora())
            // Solo se guardan los repartidores que se ocuparon o se liberaron.
            bd.repartidores().actualizar(
                repartidores.filter { it.disponible != disponiblesAntes.getValue(it) }.map { it.aEntidad() }
            )
            ResultadoCambioEstado.Actualizado(pedido.instantanea(), mensaje)
        }

    // Los ingredientes no vuelven al inventario (se asume que ya se usaron), igual que antes.
    override suspend fun cancelar(id: Int): ResultadoCambioEstado =
        fuente.transaccion {
            val fila = bd.pedidos().buscar(id)
                ?: return@transaccion ResultadoCambioEstado.Rechazado("No existe el pedido N° $id.")
            val pedido = fila.aModelo(fuente.catalogo)
            if (!pedido.cambiarEstado(EstadoPedido.CANCELADO)) {
                return@transaccion ResultadoCambioEstado.Rechazado(
                    "El pedido N° $id no se puede cancelar: está ${pedido.estado.etiqueta.lowercase()}."
                )
            }
            bd.pedidos().actualizarEstado(id, pedido.estado, pedido.repartidor?.id, fuente.ahora())
            ResultadoCambioEstado.Actualizado(pedido.instantanea(), "El pedido N° $id fue cancelado.")
        }
}
