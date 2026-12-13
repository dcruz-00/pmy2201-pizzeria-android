package cl.duoc.pizzeriaapp.bd

import cl.duoc.pizzeriaapp.modelo.Catalogo
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.LineaPedido
import cl.duoc.pizzeriaapp.modelo.Pedido
import cl.duoc.pizzeriaapp.modelo.Repartidor
import cl.duoc.pizzeriaapp.modelo.RepartidorRegistrado

// Conversión entre filas de la base de datos (entidades) y clases del modelo.
// Las reglas de negocio están en el modelo, así que cada operación arma el modelo con estas
// funciones, le aplica la regla y guarda el resultado.

internal fun ClienteEntity.aModelo(): Cliente =
    Cliente(nombre, telefono, correo, direccion, preferencias, id)

internal fun RepartidorEntity.aModelo(): Repartidor =
    Repartidor(nombre, telefono, vehiculo, distanciaKm, disponible, id)

internal fun Repartidor.aEntidad(): RepartidorEntity =
    RepartidorEntity(id, nombre, telefono, vehiculo, distanciaKm, disponible)

internal fun RepartidorConPedido.aRegistrado(): RepartidorRegistrado = with(repartidor) {
    RepartidorRegistrado(nombre, telefono, vehiculo, distanciaKm, disponible, pedidoEnCurso)
}

// Arma el Pedido del modelo. Los productos se buscan por nombre en el catálogo.
// repartidores: los del modelo, por id, cuando la operación los va a modificar (Despacho
// compara instancias con ===, así que el pedido debe apuntar a la MISMA instancia de la lista).
// Si no se pasan, se crea uno a partir de la fila (solo para leer).
// Lanza IllegalStateException si un producto guardado ya no está en el catálogo.
internal fun PedidoCompleto.aModelo(
    catalogo: Catalogo,
    repartidores: Map<Long, Repartidor>? = null
): Pedido {
    val lineasModelo = lineas.map { linea ->
        val producto = checkNotNull(catalogo.buscar(linea.producto)) {
            "El producto '${linea.producto}' del pedido N° ${pedido.id} ya no está en el catálogo."
        }
        LineaPedido(producto, linea.cantidad)
    }
    val modelo = Pedido(pedido.id, cliente.aModelo(), lineasModelo, pedido.fecha, pedido.notas, pedido.pedidosOrigen)
    val repartidor = repartidor?.let { fila -> repartidores?.get(fila.id) ?: fila.aModelo() }
    modelo.restaurar(pedido.estado, repartidor)
    return modelo
}
