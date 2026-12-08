package cl.duoc.pizzeriaapp.inventario

// Regla de negocio de las alertas de stock. Antes la calculaba la pantalla de productos;
// ahora vive en el modelo y la interfaz solo decide cómo mostrar cada nivel.
enum class NivelStock { NORMAL, BAJO, AGOTADO }

fun nivelStock(cantidad: Int): NivelStock = when {
    cantidad <= 0 -> NivelStock.AGOTADO
    cantidad <= Inventario.UMBRAL_STOCK_BAJO -> NivelStock.BAJO
    else -> NivelStock.NORMAL
}
