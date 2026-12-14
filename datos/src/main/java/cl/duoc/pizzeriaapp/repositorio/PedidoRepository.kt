package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado
import cl.duoc.pizzeriaapp.modelo.PreferenciaEntrega
import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.utilidades.Resultado
import cl.duoc.pizzeriaapp.utilidades.intentar
import kotlinx.coroutines.flow.Flow

// Resultado de registrar un pedido. El repositorio convierte en Rechazado las reglas de negocio
// que el modelo expresa con excepciones (cantidad fuera de rango, máximo de pedidos del día),
// así el ViewModel no necesita capturar excepciones.
sealed interface ResultadoPedido {
    data class Registrado(val pedido: PedidoRegistrado) : ResultadoPedido
    data class SinIngredientes(val faltantes: Map<String, Int>) : ResultadoPedido
    data class Rechazado(val motivo: String) : ResultadoPedido
}

// Resultado de avanzar o cancelar un pedido. Actualizado trae el pedido con su estado nuevo
// y el mensaje para el cliente; Rechazado, el motivo por el que el estado no cambió.
sealed interface ResultadoCambioEstado {
    data class Actualizado(val pedido: PedidoRegistrado, val mensaje: String) : ResultadoCambioEstado
    data class Rechazado(val motivo: String) : ResultadoCambioEstado
}

// Contrato de acceso a los pedidos del día.
interface PedidoRepository {
    // Pedidos en orden de registro, como copias inmutables.
    val pedidos: Flow<List<PedidoRegistrado>>

    // EFT: registra un pedido con varias líneas (cada una con su tamaño) y la preferencia de
    // entrega, con la fecha de hoy. Las notas son opcionales.
    suspend fun registrar(
        cliente: Cliente,
        lineas: List<LineaPedido>,
        entrega: PreferenciaEntrega,
        notas: String? = null
    ): ResultadoPedido

    // Atajo de las semanas anteriores: un solo producto, mediano y con despacho al cliente.
    // Implementación por defecto en la interfaz: cada repositorio la hereda sin repetirla.
    suspend fun registrar(cliente: Cliente, producto: Producto, cantidad: Int, notas: String? = null): ResultadoPedido =
        when (val linea = intentar { LineaPedido(producto, cantidad) }) {
            is Resultado.Fallo -> ResultadoPedido.Rechazado(linea.mensaje)
            is Resultado.Exito -> registrar(cliente, listOf(linea.valor), PreferenciaEntrega(), notas)
        }

    // Pasa el pedido al estado siguiente (Listo, En camino con un repartidor, Entregado).
    suspend fun avanzarEstado(id: Int): ResultadoCambioEstado

    // Cancela el pedido si todavía no sale a reparto.
    suspend fun cancelar(id: Int): ResultadoCambioEstado

    // EFT: elimina un pedido entregado o cancelado (limpieza del historial). Un pedido activo
    // primero se cancela: así no se pierde un pedido en curso por error.
    suspend fun eliminar(id: Int): ResultadoEliminacion
}

// Resultado de eliminar un registro (EFT; también lo usan los clientes).
sealed interface ResultadoEliminacion {
    data class Eliminado(val mensaje: String) : ResultadoEliminacion
    data class Rechazado(val motivo: String) : ResultadoEliminacion
}
