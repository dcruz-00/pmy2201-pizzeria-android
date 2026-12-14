package cl.duoc.pizzeriaapp.repositorio.room

import cl.duoc.pizzeriaapp.bd.MovimientoEntity
import cl.duoc.pizzeriaapp.bd.PedidoEntity
import cl.duoc.pizzeriaapp.bd.StockEntity
import cl.duoc.pizzeriaapp.bd.aEntidad
import cl.duoc.pizzeriaapp.bd.aModelo
import cl.duoc.pizzeriaapp.bd.lineasEntidad
import cl.duoc.pizzeriaapp.datos.Despacho
import cl.duoc.pizzeriaapp.datos.MAX_PEDIDOS_DIA
import cl.duoc.pizzeriaapp.inventario.Inventario
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.Pedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.PreferenciaEntrega
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import cl.duoc.pizzeriaapp.modelo.TipoEvento
import cl.duoc.pizzeriaapp.modelo.errorHoraProgramada
import cl.duoc.pizzeriaapp.modelo.instantanea
import cl.duoc.pizzeriaapp.modelo.resumenLineas
import cl.duoc.pizzeriaapp.repositorio.PedidoRepository
import cl.duoc.pizzeriaapp.repositorio.ResultadoCambioEstado
import cl.duoc.pizzeriaapp.repositorio.ResultadoEliminacion
import cl.duoc.pizzeriaapp.repositorio.ResultadoPedido
import cl.duoc.pizzeriaapp.utilidades.RANGO_LARGO_DIRECCION
import cl.duoc.pizzeriaapp.utilidades.Resultado
import cl.duoc.pizzeriaapp.utilidades.formatearCLP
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
            .map { filas -> filas.map { it.aModelo(fuente.catalogo).instantanea().copy(ultimoCambio = it.pedido.actualizadoEn) } }
            .flowOn(Dispatchers.Default)

    // Mismas reglas que RegistroPedidos (máximo del día, costo válido, ingredientes suficientes),
    // ahora dentro de una transacción: el pedido y el descuento de stock se guardan juntos.
    // EFT: varias líneas con tamaño y preferencia de entrega.
    override suspend fun registrar(
        cliente: Cliente,
        lineas: List<LineaPedido>,
        entrega: PreferenciaEntrega,
        notas: String?
    ): ResultadoPedido =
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
                Pedido(0, cliente, lineas, hoy, notas, entrega = normalizar(entrega)).also { it.calcularTotal() }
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
                PedidoEntity(
                    clienteId = cliente.id, fecha = hoy, notas = pedido.notas,
                    tipoEntrega = pedido.entrega.tipo, direccionEntrega = pedido.entrega.direccion,
                    horaProgramada = pedido.entrega.horaProgramada,
                    creadoEn = momento, actualizadoEn = momento
                )
            ).toInt()
            bd.pedidos().insertarLineas(pedido.lineasEntidad(id))

            // Ya se verificó que alcanza: prepararLote descuenta y deja el movimiento en el historial.
            inventario.prepararLote(pedido.lineas, "Pedido N° $id")
            bd.inventario().actualizarStock(inventario.stockActual().map { (ingrediente, cantidad) -> StockEntity(ingrediente, cantidad) })
            val movimiento = inventario.historial.last()
            bd.inventario().insertarMovimiento(MovimientoEntity(descripcion = movimiento.descripcion, cambios = movimiento.cambios, momento = momento))

            val registrado = Pedido(id, pedido.cliente, pedido.lineas, hoy, pedido.notas, entrega = pedido.entrega)
            fuente.registrarEvento(
                TipoEvento.PEDIDO_CREADO,
                "Pedido N° $id de ${cliente.nombre}: ${registrado.resumenLineas()} · ${formatearCLP(registrado.calcularTotal().total)}.",
                pedidoId = id, clienteId = cliente.id
            )
            ResultadoPedido.Registrado(registrado.instantanea())
        }

    // Valida la preferencia de entrega (lanza IllegalArgumentException, que intentar convierte en
    // Rechazado) y la deja lista para guardar: sin espacios sobrantes, y sin dirección si se retira.
    private fun normalizar(entrega: PreferenciaEntrega): PreferenciaEntrega {
        entrega.horaProgramada?.let { hora ->
            errorHoraProgramada(hora, fuente.horaActual())?.let { throw IllegalArgumentException(it) }
        }
        if (entrega.tipo == TipoEntrega.RETIRO) return entrega.copy(direccion = null)
        val direccion = entrega.direccion?.trim()?.ifEmpty { null }
        require(direccion == null || direccion.length in RANGO_LARGO_DIRECCION) {
            "Dirección de entrega: entre ${RANGO_LARGO_DIRECCION.first} y ${RANGO_LARGO_DIRECCION.last} caracteres."
        }
        return entrega.copy(direccion = direccion)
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
            val conQuien = pedido.repartidor?.let { " con ${it.nombre}" } ?: ""
            fuente.registrarEvento(
                TipoEvento.PEDIDO_ESTADO,
                "Pedido N° $id: ${anterior.etiqueta} → ${pedido.estado.etiqueta}$conQuien.",
                pedidoId = id, clienteId = pedido.cliente.id
            )
            ResultadoCambioEstado.Actualizado(pedido.instantanea(), mensaje)
        }

    override suspend fun eliminar(id: Int): ResultadoEliminacion =
        fuente.transaccion {
            val fila = bd.pedidos().buscar(id)
                ?: return@transaccion ResultadoEliminacion.Rechazado("No existe el pedido N° $id.")
            if (!fila.pedido.estado.esFinal) {
                return@transaccion ResultadoEliminacion.Rechazado(
                    "El pedido N° $id está ${fila.pedido.estado.etiqueta.lowercase()}: solo se eliminan pedidos " +
                            "entregados o cancelados. Si ya no va, cancélalo primero."
                )
            }
            bd.pedidos().eliminar(id)
            // El evento conserva el N°: la bitácora no tiene clave foránea y no se borra con el pedido.
            fuente.registrarEvento(
                TipoEvento.PEDIDO_ELIMINADO,
                "Pedido N° $id de ${fila.cliente.nombre} eliminado (estaba ${fila.pedido.estado.etiqueta.lowercase()}).",
                pedidoId = id, clienteId = fila.cliente.id
            )
            ResultadoEliminacion.Eliminado("El pedido N° $id fue eliminado.")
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
            fuente.registrarEvento(TipoEvento.PEDIDO_CANCELADO, "Pedido N° $id cancelado.", pedidoId = id, clienteId = pedido.cliente.id)
            ResultadoCambioEstado.Actualizado(pedido.instantanea(), "El pedido N° $id fue cancelado.")
        }
}
