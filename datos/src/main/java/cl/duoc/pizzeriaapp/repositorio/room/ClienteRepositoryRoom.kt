package cl.duoc.pizzeriaapp.repositorio.room

import cl.duoc.pizzeriaapp.bd.ClienteEntity
import cl.duoc.pizzeriaapp.bd.aModelo
import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.repositorio.ClienteRepository
import cl.duoc.pizzeriaapp.utilidades.erroresCliente
import cl.duoc.pizzeriaapp.utilidades.formatearTelefono
import cl.duoc.pizzeriaapp.utilidades.normalizarNombre
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class ClienteRepositoryRoom(private val fuente: FuenteDatosRoom) : ClienteRepository {

    private val dao = fuente.bd.clientes()

    override val clientes: Flow<List<Cliente>> =
        fuente.observar { dao.observarTodos() }.map { filas -> filas.map { it.aModelo() } }

    // Mismas validaciones y normalización que RegistroClientes. En la base de datos un cliente
    // se identifica por su correo (sin importar mayúsculas): si ya existe uno con ese correo,
    // no se duplica y se conservan sus datos.
    override suspend fun registrar(nombre: String, telefono: String, correo: String, direccion: String): ResultadoCliente {
        val errores = erroresCliente(nombre, telefono, correo, direccion)
        if (errores.isNotEmpty()) return ResultadoCliente.Invalido(errores)

        return fuente.transaccion {
            val existente = dao.buscarPorCorreo(correo.trim())
            if (existente != null) return@transaccion ResultadoCliente.YaRegistrado(existente.aModelo())

            val fila = ClienteEntity(
                nombre = normalizarNombre(nombre),
                telefono = requireNotNull(formatearTelefono(telefono)), // ya validado por erroresCliente
                correo = correo.trim(),
                direccion = direccion.trim(),
                registradoEn = fuente.ahora()
            )
            val id = dao.insertar(fila)
            ResultadoCliente.Registrado(fila.copy(id = id).aModelo())
        }
    }
}
