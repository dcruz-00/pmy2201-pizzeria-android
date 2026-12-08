package cl.duoc.pizzeriaapp.datos

import cl.duoc.pizzeriaapp.modelo.Cliente

// Datos que muestra el mensaje de resumen de la pantalla inicial.
// Solo datos: el texto lo arma la interfaz (módulo :ui).
data class ResumenPizzeria(
    val totalClientes: Int,
    val totalPedidos: Int,
    val ultimoCliente: Cliente? // null si todavía no hay clientes
) {
    companion object {
        // Regla del resumen: "último cliente" es el último en registrarse, no el del último
        // pedido, y dos pedidos combinados cuentan como uno.
        fun desde(clientes: RegistroClientes, pedidos: RegistroPedidos) =
            ResumenPizzeria(clientes.cantidad, pedidos.cantidad, clientes.ultimo)
    }
}
