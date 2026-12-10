package cl.duoc.pizzeriaapp.actividades

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import cl.duoc.pizzeriaapp.servicios.Notificaciones
import cl.duoc.pizzeriaapp.servicios.SeguimientoPedidoService
import cl.duoc.pizzeriaapp.ui.AppPedidos
import cl.duoc.pizzeriaapp.ui.pedidos.PedidosViewModel
import kotlinx.coroutines.launch

// Gestión de pedidos: registrar un pedido, avanzarlo, cancelarlo y compartirlo.
// Se abre desde MainActivity con un intent explícito; la flecha de la barra la cierra (finish)
// y se vuelve a la pantalla principal, que sigue en la pila.
class PedidosActivity : ActividadBase() {

    private val viewModel: PedidosViewModel by viewModels { PedidosViewModel.fabrica(datos) }

    // Respuesta del usuario al pedido de permiso de notificaciones (Android 13+).
    private val pedirPermisoNotificaciones =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            if (!concedido) {
                Toast.makeText(this, "Sin permiso, los avisos de reparto no se mostrarán.", Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Se pide al entrar a Pedidos, que es donde nacen los avisos (y no al abrir la app).
        if (savedInstanceState == null && !Notificaciones.permitidas(this) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            pedirPermisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        // Cada pedido que sale a reparto inicia (o suma) un seguimiento en el servicio.
        // repeatOnLifecycle(STARTED): solo se escucha con la pantalla visible, que es cuando
        // Android permite iniciar un servicio en primer plano.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.salidasAReparto.collect { id -> SeguimientoPedidoService.iniciar(this@PedidosActivity, id) }
            }
        }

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
