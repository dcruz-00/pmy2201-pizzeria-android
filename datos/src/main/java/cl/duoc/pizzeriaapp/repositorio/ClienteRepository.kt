package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.datos.ResultadoCliente
import cl.duoc.pizzeriaapp.modelo.Cliente
import kotlinx.coroutines.flow.Flow

// Contrato de acceso a los clientes. Los ViewModels dependen de esta interfaz y no de la
// implementación (principio de inversión de dependencias): se puede cambiar la lista en
// memoria por una base de datos, o por un repositorio falso en las pruebas, sin tocarlos.
interface ClienteRepository {
    // Clientes en orden de registro. Emite una lista nueva cada vez que cambian.
    val clientes: Flow<List<Cliente>>

    suspend fun registrar(nombre: String, telefono: String, correo: String, direccion: String): ResultadoCliente
}
