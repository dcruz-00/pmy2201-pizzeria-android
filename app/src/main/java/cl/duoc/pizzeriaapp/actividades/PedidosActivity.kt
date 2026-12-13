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
import cl.duoc.pizzeriaapp.proveedor.ContratoPedidos
import cl.duoc.pizzeriaapp.proveedor.aCsv
import cl.duoc.pizzeriaapp.servicios.Notificaciones
import cl.duoc.pizzeriaapp.servicios.SeguimientoPedidoService
import cl.duoc.pizzeriaapp.ui.AppPedidos
import cl.duoc.pizzeriaapp.ui.pedidos.PedidosViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Enlace de confirmación que abre esta pantalla: pizzeriaapp://pedido/1001
// (intent filter en el manifest).
private const val ESQUEMA_ENLACE = "pizzeriaapp"
private const val HOST_ENLACE = "pedido"

// Gestión de pedidos: registrar un pedido, avanzarlo, cancelarlo, compartirlo y exportarlos.
// Se abre desde MainActivity con un intent explícito, desde una notificación o desde un enlace
// de confirmación. La flecha de la barra vuelve a la pantalla principal (ActividadBase.volver).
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
        // savedInstanceState == null: solo la primera vez, no al girar la pantalla.
        if (savedInstanceState == null) {
            atenderEnlace(intent)
            // Se pide al entrar a Pedidos, que es donde nacen los avisos (y no al abrir la app).
            if (!Notificaciones.permitidas(this) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pedirPermisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Cada pedido que sale a reparto inicia (o suma) un seguimiento en el servicio.
        // repeatOnLifecycle(STARTED): solo se escucha con la pantalla visible, que es cuando
        // Android permite iniciar un servicio en primer plano.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.salidasAReparto.collect { id -> SeguimientoPedidoService.iniciar(this@PedidosActivity, id) }
            }
        }

        mostrar { AppPedidos(viewModel, onVolver = ::volver, onCompartir = ::compartir, onExportar = ::exportar) }
    }

    // El intent puede venir de otra app: se valida el esquema, el host y que el N° sea un número
    // antes de usarlo. Un intent sin datos (abierto desde la app) no hace nada.
    private fun atenderEnlace(intent: Intent?) {
        val enlace = intent?.data ?: return
        val id = enlace.lastPathSegment?.toIntOrNull()
        if (enlace.scheme == ESQUEMA_ENLACE && enlace.host == HOST_ENLACE && id != null) {
            viewModel.confirmarDesdeEnlace(id)
        } else {
            Toast.makeText(this, "Enlace de pedido no válido.", Toast.LENGTH_LONG).show()
        }
    }

    // Exportación para gestión externa: la app lee sus propios pedidos a través del Content
    // Provider (igual que lo haría otra app con el permiso) y los comparte como CSV.
    // La consulta va en Dispatchers.IO porque query() bloquea el hilo hasta tener los datos.
    private fun exportar() {
        lifecycleScope.launch {
            val csv = try {
                withContext(Dispatchers.IO) {
                    contentResolver.query(ContratoPedidos.URI_PEDIDOS, null, null, null, null)?.use { it.aCsv() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null // se avisa abajo, sin cerrar la app
            }
            if (csv == null) {
                Toast.makeText(this@PedidosActivity, "No se pudieron leer los pedidos.", Toast.LENGTH_SHORT).show()
            } else {
                compartir(csv, asunto = "Pedidos del día — Pizzería (CSV)")
            }
        }
    }

    // Intent implícito: no nombra una app, solo la acción (ACTION_SEND) y el tipo de dato.
    // Android ofrece las apps que la aceptan (correo, mensajería, notas...) y el usuario elige.
    // createChooser muestra siempre el selector, aunque haya una app predeterminada.
    private fun compartir(texto: String, asunto: String = texto.lineSequence().first()) {
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, asunto) // por defecto, "Pedido N° 1001 — Pizzería"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        try {
            startActivity(Intent.createChooser(envio, "Compartir"))
        } catch (e: ActivityNotFoundException) {
            // Sin ninguna app que acepte texto (raro, pero posible en un emulador mínimo).
            Toast.makeText(this, "No hay apps para compartir.", Toast.LENGTH_SHORT).show()
        }
    }
}
