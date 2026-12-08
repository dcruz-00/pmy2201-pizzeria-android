package cl.duoc.pizzeriaapp.repositorio.local

import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import cl.duoc.pizzeriaapp.modelo.Cliente
import cl.duoc.pizzeriaapp.repositorio.ClienteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class ClienteRepositoryLocal(private val fuente: FuenteDatosLocal) : ClienteRepository {

    // distinctUntilChanged: solo emite si los clientes cambiaron (no con cada pedido).
    override val clientes: Flow<List<Cliente>> =
        fuente.instantanea.map { it.clientes }.distinctUntilChanged()

    override suspend fun registrar(nombre: String, telefono: String, correo: String, direccion: String): ResultadoCliente =
        fuente.operar { fuente.clientes.registrar(nombre, telefono, correo, direccion) }
}
