package cl.duoc.pizzeriaapp.actividades

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import cl.duoc.pizzeriaapp.ui.AppPedidos
import cl.duoc.pizzeriaapp.ui.pedidos.PedidosViewModel

// Gestión de pedidos: registrar un pedido, avanzarlo, cancelarlo y compartirlo.
// Se abre desde MainActivity con un intent explícito; la flecha de la barra la cierra (finish)
// y se vuelve a la pantalla principal, que sigue en la pila.
class PedidosActivity : ActividadBase() {

    private val viewModel: PedidosViewModel by viewModels { PedidosViewModel.fabrica(datos) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mostrar { AppPedidos(viewModel, onVolver = ::finish, onCompartir = ::compartir) }
    }

    // Intent implícito: no nombra una app, solo la acción (ACTION_SEND) y el tipo de dato.
    // Android ofrece las apps que la aceptan (correo, mensajería, notas...) y el usuario elige.
    // createChooser muestra siempre el selector, aunque haya una app predeterminada.
    private fun compartir(texto: String) {
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, texto.lineSequence().first()) // "Pedido N° 1001 — Pizzería"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        try {
            startActivity(Intent.createChooser(envio, "Compartir pedido"))
        } catch (e: ActivityNotFoundException) {
            // Sin ninguna app que acepte texto (raro, pero posible en un emulador mínimo).
            Toast.makeText(this, "No hay apps para compartir el pedido.", Toast.LENGTH_SHORT).show()
        }
    }
}
