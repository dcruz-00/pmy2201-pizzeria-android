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

    // preferencias (EFT): preferencias de compra, texto libre opcional ("sin cebolla").
    suspend fun registrar(
        nombre: String,
        telefono: String,
        correo: String,
        direccion: String,
        preferencias: String = ""
    ): ResultadoCliente

    // EFT: cambia los datos de un cliente. Mismas validaciones que registrar; si el correo nuevo
    // ya lo usa otro cliente devuelve YaRegistrado con ese cliente.
    suspend fun actualizar(
        id: Long,
        nombre: String,
        telefono: String,
        correo: String,
        direccion: String,
        preferencias: String
    ): ResultadoCliente

    // EFT: elimina un cliente sin pedidos activos, junto con sus pedidos terminados y su cuenta.
    suspend fun eliminar(id: Long): ResultadoEliminacion
}
