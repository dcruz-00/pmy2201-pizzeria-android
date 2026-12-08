package cl.duoc.pizzeriaapp.ui.comun

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Mensaje breve para el usuario después de una operación (se muestra como Snackbar).
data class Aviso(val texto: String, val esError: Boolean)

// Estado de la operación en curso de un ViewModel.
data class EstadoOperacion(
    val mensajeCarga: String? = null, // "Registrando pedido..."; null = no hay nada en curso
    val aviso: Aviso? = null          // null = no hay aviso pendiente
) {
    val enCurso: Boolean get() = mensajeCarga != null
}

// Patrón común de las operaciones de los ViewModels (DRY): publicar el mensaje de progreso,
// esperar al repositorio y publicar el aviso con el resultado. Se usa por composición
// (cada ViewModel tiene uno) en vez de una clase base, así cada ViewModel sigue siendo simple.
class ControlOperaciones(private val alcance: CoroutineScope) {

    private val _estado = MutableStateFlow(EstadoOperacion())
    val estado: StateFlow<EstadoOperacion> = _estado.asStateFlow()

    // El progreso dura exactamente lo que tarda la operación: se muestra antes de llamar
    // al repositorio y se oculta cuando responde. Si ya hay una operación en curso, se ignora
    // la nueva (por ejemplo, un doble toque en el botón).
    fun ejecutar(mensajeCarga: String, operacion: suspend () -> Aviso) {
        if (_estado.value.enCurso) return
        _estado.update { it.copy(mensajeCarga = mensajeCarga) }
        alcance.launch {
            try {
                val aviso = operacion()
                _estado.value = EstadoOperacion(aviso = aviso)
            } finally {
                // También si la corrutina se cancela: el indicador nunca queda pegado.
                _estado.update { it.copy(mensajeCarga = null) }
            }
        }
    }

    // La pantalla avisa que ya mostró el aviso, para no repetirlo (por ejemplo, al girar).
    fun avisoMostrado() {
        _estado.update { it.copy(aviso = null) }
    }
}
