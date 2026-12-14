package cl.duoc.pizzeriaapp.repositorio

import android.content.Context
import androidx.sqlite.SQLiteDriver
import cl.duoc.pizzeriaapp.bd.BaseDatosPizzeria
import cl.duoc.pizzeriaapp.datos.crearCatalogoInicial
import cl.duoc.pizzeriaapp.repositorio.room.AlertaRepositoryRoom
import cl.duoc.pizzeriaapp.repositorio.room.AutenticacionRepositoryRoom
import cl.duoc.pizzeriaapp.repositorio.room.ClienteRepositoryRoom
import cl.duoc.pizzeriaapp.repositorio.room.EventoRepositoryRoom
import cl.duoc.pizzeriaapp.repositorio.room.FuenteDatosRoom
import cl.duoc.pizzeriaapp.repositorio.room.PedidoRepositoryRoom
import cl.duoc.pizzeriaapp.repositorio.room.ProductoRepositoryRoom
import cl.duoc.pizzeriaapp.repositorio.room.RepartidorRepositoryRoom
import cl.duoc.pizzeriaapp.repositorio.room.ResumenRepositoryRoom
import java.time.LocalDate

// Contenedor de dependencias (inyección manual). Crea UNA base de datos y los repositorios
// que la comparten, y los entrega como interfaces. La app crea un solo contenedor (en
// PizzeriaApplication), así todas las pantallas, el servicio y el proveedor ven los mismos datos.
// Las implementaciones son internal: fuera de este módulo solo se pueden usar las interfaces.
// EFT: los datos pasaron de la memoria a Room; las interfaces no cambiaron, así que los
// ViewModels tampoco (principio abierto/cerrado).
class ContenedorDatos(
    context: Context,
    enMemoria: Boolean = false,                       // las pruebas usan una base en memoria
    hoy: () -> LocalDate = { LocalDate.now() },       // las pruebas fijan la fecha
    reloj: () -> Long = { System.currentTimeMillis() },
    driver: SQLiteDriver? = null,                     // las pruebas de la JVM pasan su driver
    enviadorCodigos: EnviadorCodigos = EnviadorCodigos { _, _, _, _ -> } // la app pasa la notificación
) {
    private val bd = BaseDatosPizzeria.crear(context.applicationContext ?: context, enMemoria, driver)
    private val fuente = FuenteDatosRoom(bd, crearCatalogoInicial(), hoy, reloj)

    val clientes: ClienteRepository = ClienteRepositoryRoom(fuente)
    val productos: ProductoRepository = ProductoRepositoryRoom(fuente)
    val pedidos: PedidoRepository = PedidoRepositoryRoom(fuente)
    val resumen: ResumenRepository = ResumenRepositoryRoom(fuente)
    val repartidores: RepartidorRepository = RepartidorRepositoryRoom(fuente)
    val autenticacion: AutenticacionRepository = AutenticacionRepositoryRoom(fuente, enviadorCodigos)
    val eventos: EventoRepository = EventoRepositoryRoom(fuente)
    val alertas: AlertaRepository = AlertaRepositoryRoom(fuente, pedidos)

    // Cierra la base de datos (las pruebas lo llaman al terminar).
    fun cerrar() = bd.close()
}
