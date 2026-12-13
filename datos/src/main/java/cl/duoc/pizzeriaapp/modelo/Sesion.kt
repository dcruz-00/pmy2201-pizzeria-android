package cl.duoc.pizzeriaapp.modelo

// ===================== Usuarios de la app y sesión (EFT) =====================
// Cliente y Repartidor (Usuario.kt) son personas del negocio. Estas clases son las cuentas
// con las que se inicia sesión en la app y el rol que define qué puede hacer cada una.

enum class Rol(val etiqueta: String) {
    PERSONAL("Personal"), // gestiona pedidos, clientes, repartidores y productos
    CLIENTE("Cliente")    // consulta sus pedidos, su historial y las promociones
}

// Usuario con la sesión iniciada. clienteId: el cliente al que corresponde la cuenta (solo
// rol CLIENTE), para mostrarle solo sus pedidos.
data class UsuarioSesion(
    val id: Long,
    val nombre: String,
    val correo: String,
    val rol: Rol,
    val clienteId: Long?
)
