package cl.duoc.pizzeriaapp.ui.clientes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.repositorio.ClienteRepository
import cl.duoc.pizzeriaapp.repositorio.ContenedorDatos
import cl.duoc.pizzeriaapp.ui.comun.Aviso
import cl.duoc.pizzeriaapp.ui.comun.ControlOperaciones
import cl.duoc.pizzeriaapp.ui.comun.EstadoOperacion
import cl.duoc.pizzeriaapp.utilidades.erroresCliente
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

// Campos del formulario de cliente. Viven en el ViewModel (no en la pantalla) para que
// sobrevivan al giro y para que limpiarlos dependa del resultado del registro.
data class FormularioCliente(
    val nombre: String = "",
    val telefono: String = "",
    val correo: String = "",
    val direccion: String = "",
    val errores: List<String> = emptyList()
)

// Todo lo que muestra la pantalla de clientes.
data class EstadoClientes(
    val clientes: List<Cliente>, // los más recientes primero
    val formulario: FormularioCliente,
    val operacion: EstadoOperacion
) {
    val puedeRegistrar: Boolean get() = !operacion.enCurso
}

// ViewModel de ClientesActivity: formulario de registro y lista de clientes.
// Semana 8: era la mitad de RegistroViewModel; se separó al pasar a una Activity por pantalla,
// para que cada ViewModel tenga una sola responsabilidad (la otra mitad es PedidosViewModel).
class ClientesViewModel(private val clientes: ClienteRepository) : ViewModel() {

    private val operaciones = ControlOperaciones(viewModelScope)
    private val formulario = MutableStateFlow(FormularioCliente())

    // null mientras se cargan los datos iniciales.
    val estado: StateFlow<EstadoClientes?> =
        combine(clientes.clientes, formulario, operaciones.estado) { lista, datos, operacion ->
            EstadoClientes(lista.asReversed(), datos, operacion)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue = null)

    fun cambiarNombre(valor: String) = editar { it.copy(nombre = valor) }
    fun cambiarTelefono(valor: String) = editar { it.copy(telefono = valor) }
    fun cambiarCorreo(valor: String) = editar { it.copy(correo = valor) }
    fun cambiarDireccion(valor: String) = editar { it.copy(direccion = valor) }

    fun registrar() {
        val datos = formulario.value
        // Validación inmediata con la regla compartida de :utilidades, sin esperar al
        // repositorio. El repositorio vuelve a validar: la regla no depende de la pantalla.
        val errores = erroresCliente(datos.nombre, datos.telefono, datos.correo, datos.direccion)
        editar { it.copy(errores = errores) }
        if (errores.isNotEmpty()) return

        operaciones.ejecutar("Registrando cliente...") {
            when (val resultado = clientes.registrar(datos.nombre, datos.telefono, datos.correo, datos.direccion)) {
                is ResultadoCliente.Registrado -> {
                    editar { FormularioCliente() } // solo se limpia si se registró
                    Aviso("Cliente ${resultado.cliente.nombre} registrado.", esError = false)
                }
                is ResultadoCliente.YaRegistrado ->
                    Aviso("${resultado.cliente.nombre} ya estaba registrado; no se duplicó.", esError = true)
                is ResultadoCliente.Invalido -> {
                    editar { it.copy(errores = resultado.errores) }
                    Aviso("Revisa los datos del cliente.", esError = true)
                }
            }
        }
    }

    fun avisoMostrado() = operaciones.avisoMostrado()

    private fun editar(cambio: (FormularioCliente) -> FormularioCliente) = formulario.update(cambio)

    companion object {
        fun fabrica(datos: ContenedorDatos) = viewModelFactory {
            initializer { ClientesViewModel(datos.clientes) }
        }
    }
}
