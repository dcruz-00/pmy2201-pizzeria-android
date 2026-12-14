package cl.duoc.pizzeriaapp.modelo

// ===================== Registro de actividad (EFT) =====================
// Cada acción importante deja un evento: qué pasó, cuándo, sobre qué pedido o cliente y quién
// lo hizo. Sirve como historial de cada pedido (seguimiento) y como auditoría del sistema.

enum class CategoriaEvento(val etiqueta: String) {
    PEDIDOS("Pedidos"),
    CLIENTES("Clientes"),
    ACCESO("Acceso"),
    ALERTAS("Alertas") // notificaciones automáticas (etapa 6)
}

enum class TipoEvento(val etiqueta: String, val categoria: CategoriaEvento) {
    PEDIDO_CREADO("Pedido creado", CategoriaEvento.PEDIDOS),
    PEDIDO_ESTADO("Cambio de estado", CategoriaEvento.PEDIDOS),
    PEDIDO_CANCELADO("Pedido cancelado", CategoriaEvento.PEDIDOS),
    PEDIDO_ELIMINADO("Pedido eliminado", CategoriaEvento.PEDIDOS),
    CLIENTE_CREADO("Cliente registrado", CategoriaEvento.CLIENTES),
    CLIENTE_EDITADO("Cliente editado", CategoriaEvento.CLIENTES),
    CLIENTE_ELIMINADO("Cliente eliminado", CategoriaEvento.CLIENTES),
    SESION_INICIADA("Inicio de sesión", CategoriaEvento.ACCESO),
    SESION_FALLIDA("Intento fallido", CategoriaEvento.ACCESO),
    CUENTA_BLOQUEADA("Cuenta bloqueada", CategoriaEvento.ACCESO),
    CODIGO_SOLICITADO("Código de recuperación", CategoriaEvento.ACCESO),
    CONTRASENA_CAMBIADA("Contraseña cambiada", CategoriaEvento.ACCESO),
    SESION_CERRADA("Cierre de sesión", CategoriaEvento.ACCESO),
    ALERTA("Alerta automática", CategoriaEvento.ALERTAS)
}

// momento: milisegundos desde 1970. autor: nombre del usuario con sesión, o "Sistema".
data class Evento(
    val id: Long,
    val momento: Long,
    val tipo: TipoEvento,
    val descripcion: String,
    val pedidoId: Int?,
    val clienteId: Long?,
    val autor: String
)

const val AUTOR_SISTEMA = "Sistema"
