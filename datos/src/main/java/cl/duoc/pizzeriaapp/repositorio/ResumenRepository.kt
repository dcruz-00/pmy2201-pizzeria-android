package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.datos.ResumenPizzeria
import kotlinx.coroutines.flow.Flow

// Contrato del resumen de la pantalla de inicio. Es una interfaz aparte (y no parte de
// ClienteRepository o PedidoRepository) porque MainViewModel solo necesita esto:
// principio de segregación de interfaces.
interface ResumenRepository {
    // Se actualiza solo cuando cambian los clientes o los pedidos.
    val resumen: Flow<ResumenPizzeria>

    // Vuelve a consultar la fuente de datos (botón "Generar resumen" de la pantalla principal).
    suspend fun actualizar(): ResumenPizzeria
}
