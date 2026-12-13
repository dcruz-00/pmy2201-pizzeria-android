package cl.duoc.pizzeriaapp.ui.comun

import kotlinx.coroutines.CancellationException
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
    // Retroalimentación S7: una excepción inesperada ya no cierra la app. Los rechazos esperados
    // (datos inválidos, sin ingredientes) siguen llegando como resultados del repositorio; esto
    // es la red de seguridad para los errores que nadie previó.
    fun ejecutar(mensajeCarga: String, operacion: suspend () -> Aviso) {
        if (_estado.value.enCurso) return
        _estado.update { it.copy(mensajeCarga = mensajeCarga) }
        alcance.launch {
            try {
                val aviso = operacion()
                _estado.value = EstadoOperacion(aviso = aviso)
            } catch (e: CancellationException) {
                throw e // la cancelación (por ejemplo, al cerrar la pantalla) no es un error
            } catch (e: Exception) {
                _estado.value = EstadoOperacion(aviso = avisoDeError(e))
            } finally {
                // También si la corrutina se cancela: el indicador nunca queda pegado.
                _estado.update { it.copy(mensajeCarga = null) }
            }
        }
    }

    private fun avisoDeError(e: Exception): Aviso {
        val detalle = e.message?.let { " ($it)" } ?: ""
        return Aviso("Ocurrió un error inesperado$detalle. Intenta de nuevo.", esError = true)
    }

    // La pantalla avisa que ya mostró el aviso, para no repetirlo (por ejemplo, al girar).
    fun avisoMostrado() {
        _estado.update { it.copy(aviso = null) }
    }
}
