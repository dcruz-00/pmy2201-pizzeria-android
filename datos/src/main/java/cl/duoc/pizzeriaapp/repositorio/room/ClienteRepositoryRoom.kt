package cl.duoc.pizzeriaapp.repositorio.room

import cl.duoc.pizzeriaapp.bd.ClienteEntity
import cl.duoc.pizzeriaapp.bd.aModelo
import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.modelo.TipoEvento
import cl.duoc.pizzeriaapp.repositorio.ClienteRepository
import cl.duoc.pizzeriaapp.repositorio.ResultadoEliminacion
import cl.duoc.pizzeriaapp.utilidades.erroresCliente
import cl.duoc.pizzeriaapp.utilidades.errorPreferencias
import cl.duoc.pizzeriaapp.utilidades.formatearTelefono
import cl.duoc.pizzeriaapp.utilidades.normalizarNombre
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class ClienteRepositoryRoom(private val fuente: FuenteDatosRoom) : ClienteRepository {

    private val bd = fuente.bd
    private val dao = bd.clientes()

    override val clientes: Flow<List<Cliente>> =
        fuente.observar { dao.observarTodos() }.map { filas -> filas.map { it.aModelo() } }

    // Mismas validaciones y normalización que RegistroClientes. En la base de datos un cliente
    // se identifica por su correo (sin importar mayúsculas): si ya existe uno con ese correo,
    // no se duplica y se conservan sus datos.
    override suspend fun registrar(
        nombre: String,
        telefono: String,
        correo: String,
        direccion: String,
        preferencias: String
    ): ResultadoCliente {
        val errores = errores(nombre, telefono, correo, direccion, preferencias)
        if (errores.isNotEmpty()) return ResultadoCliente.Invalido(errores)

        return fuente.transaccion {
            val existente = dao.buscarPorCorreo(correo.trim())
            if (existente != null) return@transaccion ResultadoCliente.YaRegistrado(existente.aModelo())

            val fila = ClienteEntity(
                nombre = normalizarNombre(nombre),
                telefono = requireNotNull(formatearTelefono(telefono)), // ya validado por erroresCliente
                correo = correo.trim(),
                direccion = direccion.trim(),
                preferencias = preferencias.trim(),
                registradoEn = fuente.ahora()
            )
            val id = dao.insertar(fila)
            fuente.registrarEvento(TipoEvento.CLIENTE_CREADO, "Cliente ${fila.nombre} (${fila.correo}) registrado.", clienteId = id)
            ResultadoCliente.Registrado(fila.copy(id = id).aModelo())
        }
    }

    // EFT. Si el cliente tiene cuenta, su nombre y correo de acceso cambian en la misma
    // transacción: la cuenta y el cliente nunca quedan con correos distintos.
    override suspend fun actualizar(
        id: Long,
        nombre: String,
        telefono: String,
        correo: String,
        direccion: String,
        preferencias: String
    ): ResultadoCliente {
        val errores = errores(nombre, telefono, correo, direccion, preferencias)
        if (errores.isNotEmpty()) return ResultadoCliente.Invalido(errores)

        return fuente.transaccion {
            val actual = dao.buscar(id)
                ?: return@transaccion ResultadoCliente.Invalido(listOf("El cliente ya no existe."))
            val otro = dao.buscarPorCorreo(correo.trim())
            if (otro != null && otro.id != id) return@transaccion ResultadoCliente.YaRegistrado(otro.aModelo())

            val cuenta = bd.usuarios().buscarPorCliente(id)
            val cuentaConCorreo = bd.usuarios().buscarPorCorreo(correo.trim())
            if (cuentaConCorreo != null && cuentaConCorreo.id != cuenta?.id) {
                return@transaccion ResultadoCliente.Invalido(listOf("Correo: ya lo usa una cuenta del personal."))
            }

            val fila = actual.copy(
                nombre = normalizarNombre(nombre),
                telefono = requireNotNull(formatearTelefono(telefono)),
                correo = correo.trim(),
                direccion = direccion.trim(),
                preferencias = preferencias.trim()
            )
            dao.actualizar(fila)
            if (cuenta != null) bd.usuarios().actualizar(cuenta.copy(nombre = fila.nombre, correo = fila.correo))
            val cambios = camposCambiados(actual, fila)
            if (cambios.isNotEmpty()) {
                fuente.registrarEvento(TipoEvento.CLIENTE_EDITADO, "Cliente ${fila.nombre}: cambió ${cambios.joinToString()}.", clienteId = id)
            }
            ResultadoCliente.Actualizado(fila.aModelo())
        }
    }

    // Un cliente con pedidos en curso no se elimina: el pedido quedaría sin a quién entregarse.
    // Sus pedidos terminados y su cuenta se eliminan con él (ForeignKey CASCADE).
    override suspend fun eliminar(id: Long): ResultadoEliminacion = fuente.transaccion {
        val cliente = dao.buscar(id) ?: return@transaccion ResultadoEliminacion.Rechazado("El cliente ya no existe.")
        val activos = dao.contarPedidosActivos(id)
        if (activos > 0) {
            return@transaccion ResultadoEliminacion.Rechazado(
                "${cliente.nombre} tiene ${pedidos(activos)} en curso. Termínalos o cancélalos antes de eliminarlo."
            )
        }
        val terminados = dao.contarPedidos(id)
        dao.eliminar(id)
        fuente.registrarEvento(TipoEvento.CLIENTE_ELIMINADO, "Cliente ${cliente.nombre} (${cliente.correo}) eliminado.", clienteId = id)
        val detalle = if (terminados == 0) "" else " junto con ${pedidos(terminados)} de su historial"
        ResultadoEliminacion.Eliminado("Cliente ${cliente.nombre} eliminado$detalle.")
    }

    private fun errores(nombre: String, telefono: String, correo: String, direccion: String, preferencias: String) =
        erroresCliente(nombre, telefono, correo, direccion) + listOfNotNull(errorPreferencias(preferencias))

    // Nombres de los campos que cambiaron, para el registro de actividad.
    private fun camposCambiados(antes: ClienteEntity, despues: ClienteEntity): List<String> = buildList {
        if (antes.nombre != despues.nombre) add("nombre")
        if (antes.telefono != despues.telefono) add("teléfono")
        if (antes.correo != despues.correo) add("correo")
        if (antes.direccion != despues.direccion) add("dirección")
        if (antes.preferencias != despues.preferencias) add("preferencias")
    }

    private fun pedidos(n: Int) = if (n == 1) "1 pedido" else "$n pedidos"
}
