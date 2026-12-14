package cl.duoc.pizzeriaapp.proveedor

import cl.duoc.pizzeriaapp.modelo.PedidoRegistrado

// Columnas que entrega el Content Provider de pedidos, y cómo se llena cada una.
// Es Kotlin puro (sin Android) para poder probarlo con JUnit; ContratoPedidos y PedidosProvider
// lo usan para armar el Cursor.
object FilasPedidos {
    const val ID = "_id" // nombre estándar de Android para la clave de cada fila
    const val CLIENTE = "cliente"
    const val CORREO = "correo"
    const val PRODUCTOS = "productos"
    const val TOTAL = "total"
    const val ESTADO = "estado"
    const val REPARTIDOR = "repartidor"
    const val FECHA = "fecha"

    val COLUMNAS: List<String> = listOf(ID, CLIENTE, CORREO, PRODUCTOS, TOTAL, ESTADO, REPARTIDOR, FECHA)

    // Valores en el orden de COLUMNAS. El total va como número (pesos, sin formato) y el estado
    // con su nombre de enum (EN_CAMINO): son datos para otro sistema, no textos para mostrar.
    fun valores(pedido: PedidoRegistrado): List<Any?> = listOf(
        pedido.id,
        pedido.cliente.nombre,
        pedido.cliente.correo,
        pedido.lineas.joinToString(", ") { "${it.cantidad} x ${it.producto.nombre}" },
        pedido.totales.total,
        pedido.estado.name,
        pedido.repartidor,
        pedido.fecha.toString() // ISO: 2026-12-15
    )

    // Fila CSV con separador ";" (el que usa Excel en configuración regional chilena).
    // Los campos con ; comillas o saltos de línea van entre comillas, duplicando las comillas.
    fun lineaCsv(campos: List<Any?>): String = campos.joinToString(";") { campo ->
        val texto = campo?.toString() ?: ""
        if (texto.any { it == ';' || it == '"' || it == '\n' }) "\"" + texto.replace("\"", "\"\"") + "\"" else texto
    }
}
