package cl.duoc.pizzeriaapp.repositorio

import cl.duoc.pizzeriaapp.repositorio.local.ClienteRepositoryLocal
import cl.duoc.pizzeriaapp.repositorio.local.FuenteDatosLocal
import cl.duoc.pizzeriaapp.repositorio.local.LATENCIA_SIMULADA_MS
import cl.duoc.pizzeriaapp.repositorio.local.PedidoRepositoryLocal
import cl.duoc.pizzeriaapp.repositorio.local.ProductoRepositoryLocal
import cl.duoc.pizzeriaapp.repositorio.local.RepartidorRepositoryLocal
import cl.duoc.pizzeriaapp.repositorio.local.ResumenRepositoryLocal
import java.time.LocalDate

// Contenedor de dependencias (inyección manual). Crea UNA fuente de datos y los repositorios
// que la comparten, y los entrega como interfaces. La app crea un solo contenedor (en
// PizzeriaApplication), así los tres ViewModels ven los mismos datos.
// Las implementaciones son internal: fuera de este módulo solo se pueden usar las interfaces.
class ContenedorDatos(
    latenciaMs: Long = LATENCIA_SIMULADA_MS, // las pruebas usan 0
    hoy: () -> LocalDate = { LocalDate.now() } // las pruebas fijan la fecha
) {
    private val fuente = FuenteDatosLocal(latenciaMs, hoy)

    val clientes: ClienteRepository = ClienteRepositoryLocal(fuente)
    val productos: ProductoRepository = ProductoRepositoryLocal(fuente)
    val pedidos: PedidoRepository = PedidoRepositoryLocal(fuente)
    val resumen: ResumenRepository = ResumenRepositoryLocal(fuente)
    val repartidores: RepartidorRepository = RepartidorRepositoryLocal(fuente)
}
