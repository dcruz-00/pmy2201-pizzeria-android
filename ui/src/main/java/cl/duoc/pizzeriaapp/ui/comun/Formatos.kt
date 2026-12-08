package cl.duoc.pizzeriaapp.ui.comun

import cl.duoc.pizzeriaapp.modelo.Producto
import cl.duoc.pizzeriaapp.promociones.esPromocionable

// Nombre del producto como se muestra en pantalla: con ★ si está en promoción.
// La regla (¿es promocionable?) es del modelo; aquí solo se decide cómo se ve.
fun Producto.nombreVisible(): String = if (esPromocionable()) "$nombre ★" else nombre
