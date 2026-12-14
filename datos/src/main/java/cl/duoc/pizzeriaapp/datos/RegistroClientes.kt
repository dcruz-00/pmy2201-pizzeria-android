package cl.duoc.pizzeriaapp.datos

import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.utilidades.erroresCliente
import cl.duoc.pizzeriaapp.utilidades.formatearTelefono
import cl.duoc.pizzeriaapp.utilidades.normalizarNombre

// Resultado de registrar un cliente desde el formulario.
sealed interface ResultadoCliente {
    data class Registrado(val cliente: Cliente) : ResultadoCliente
    data class YaRegistrado(val cliente: Cliente) : ResultadoCliente // mismo correo (EFT: en Room)
    data class Invalido(val errores: List<String>) : ResultadoCliente
    data class Actualizado(val cliente: Cliente) : ResultadoCliente  // EFT: edición
}

// Responsabilidad única: guardar los clientes sin duplicados (usa equals y hashCode de Cliente).
class RegistroClientes {
    private val clientes = linkedSetOf<Cliente>()

    // Cuántas veces se evitó registrar un cliente repetido.
    var duplicadosEvitados = 0
        private set

    // Devuelve el cliente que queda registrado: el nuevo o el que ya existía
    // con el mismo nombre y correo (en ese caso se conservan sus datos originales).
    fun registrar(nuevo: Cliente): Cliente {
        if (clientes.add(nuevo)) return nuevo
        duplicadosEvitados++
        return clientes.first { it == nuevo }
    }

    // Registro desde el formulario: valida los datos y guarda al cliente con su teléfono en
    // formato +56 (XXX) XXX-XXX. Si ya existe uno con el mismo nombre y correo, no se duplica.
    fun registrar(nombre: String, telefono: String, correo: String, direccion: String): ResultadoCliente {
        val errores = erroresCliente(nombre, telefono, correo, direccion)
        if (errores.isNotEmpty()) return ResultadoCliente.Invalido(errores)

        val cliente = Cliente(
            normalizarNombre(nombre),
            requireNotNull(formatearTelefono(telefono)), // ya validado por erroresCliente
            correo.trim(),
            direccion.trim()
        )
        val yaExistia = cliente in clientes
        val registrado = registrar(cliente) // si ya existía, devuelve el original
        return if (yaExistia) ResultadoCliente.YaRegistrado(registrado) else ResultadoCliente.Registrado(registrado)
    }

    // Busca por nombre y correo, con la misma regla de igualdad que Cliente.
    fun buscar(nombre: String, correo: String): Cliente? {
        val clave = Cliente(nombre, "", correo, "") // solo sirve para comparar
        return clientes.find { it == clave }
    }

    // Permite escribir "cliente in registroClientes".
    operator fun contains(cliente: Cliente): Boolean = cliente in clientes

    val cantidad: Int get() = clientes.size

    // Último cliente registrado. linkedSetOf mantiene el orden de inserción, y un
    // duplicado no se agrega, así que no cambia el último.
    val ultimo: Cliente? get() = clientes.lastOrNull()

    fun todos(): List<Cliente> = clientes.toList()
}
