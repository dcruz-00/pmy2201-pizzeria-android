package cl.duoc.pizzeriaapp.bd

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

// DAOs (Data Access Objects): cada función es una consulta SQL que Room valida al compilar
// (una columna mal escrita es un error de compilación, no un cierre de la app).
// - Las que devuelven Flow se vuelven a emitir solas cuando cambian las tablas que leen:
//   así la interfaz se actualiza en tiempo real sin pedir los datos de nuevo.
// - Las suspend se ejecutan fuera del hilo principal.

@Dao
internal interface ClienteDao {
    @Query("SELECT * FROM clientes ORDER BY id")
    fun observarTodos(): Flow<List<ClienteEntity>>

    @Query("SELECT * FROM clientes WHERE id = :id")
    suspend fun buscar(id: Long): ClienteEntity?

    @Query("SELECT * FROM clientes WHERE correo = :correo") // NOCASE: ignora mayúsculas
    suspend fun buscarPorCorreo(correo: String): ClienteEntity?

    @Query("SELECT COUNT(*) FROM clientes")
    suspend fun cantidad(): Int

    @Query("SELECT * FROM clientes ORDER BY id DESC LIMIT 1")
    suspend fun ultimo(): ClienteEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(cliente: ClienteEntity): Long

    @Insert
    suspend fun insertarTodos(clientes: List<ClienteEntity>): List<Long>

    @Update
    suspend fun actualizar(cliente: ClienteEntity)

    // EFT: sus pedidos y su cuenta se borran solos (ForeignKey CASCADE).
    @Query("DELETE FROM clientes WHERE id = :id")
    suspend fun eliminar(id: Long)

    @Query("SELECT COUNT(*) FROM pedidos WHERE clienteId = :id AND estado NOT IN ('ENTREGADO', 'CANCELADO')")
    suspend fun contarPedidosActivos(id: Long): Int

    @Query("SELECT COUNT(*) FROM pedidos WHERE clienteId = :id")
    suspend fun contarPedidos(id: Long): Int
}

@Dao
internal interface PedidoDao {
    @Transaction
    @Query("SELECT * FROM pedidos ORDER BY id")
    fun observarTodos(): Flow<List<PedidoCompleto>>

    @Transaction
    @Query("SELECT * FROM pedidos WHERE id = :id")
    suspend fun buscar(id: Int): PedidoCompleto?

    @Query("SELECT COUNT(*) FROM pedidos")
    suspend fun cantidad(): Int

    @Query("SELECT COUNT(*) FROM pedidos WHERE fecha = :fecha")
    suspend fun contarDelDia(fecha: LocalDate): Int

    @Insert
    suspend fun insertar(pedido: PedidoEntity): Long

    @Insert
    suspend fun insertarLineas(lineas: List<LineaPedidoEntity>)

    // EFT: las líneas se borran solas (ForeignKey CASCADE).
    @Query("DELETE FROM pedidos WHERE id = :id")
    suspend fun eliminar(id: Int)

    @Query("UPDATE pedidos SET estado = :estado, repartidorId = :repartidorId, actualizadoEn = :momento WHERE id = :id")
    suspend fun actualizarEstado(id: Int, estado: EstadoPedido, repartidorId: Long?, momento: Long)
}

@Dao
internal interface RepartidorDao {
    // Subconsulta: el pedido EN_CAMINO de cada repartidor, si lleva uno.
    @Query(
        """
        SELECT r.*, (SELECT p.id FROM pedidos p
                     WHERE p.repartidorId = r.id AND p.estado = 'EN_CAMINO' LIMIT 1) AS pedidoEnCurso
        FROM repartidores r
        ORDER BY r.distanciaKm
        """
    )
    fun observarConPedido(): Flow<List<RepartidorConPedido>>

    @Query("SELECT * FROM repartidores")
    suspend fun todos(): List<RepartidorEntity>

    @Query("SELECT COUNT(*) FROM repartidores")
    suspend fun cantidad(): Int

    @Insert
    suspend fun insertarTodos(repartidores: List<RepartidorEntity>): List<Long>

    @Update
    suspend fun actualizar(repartidores: List<RepartidorEntity>)
}

@Dao
internal interface InventarioDao {
    @Query("SELECT * FROM inventario ORDER BY rowid")
    suspend fun stock(): List<StockEntity>

    @Query("SELECT * FROM movimientos_inventario ORDER BY id")
    suspend fun movimientos(): List<MovimientoEntity>

    @Insert
    suspend fun insertarStock(stock: List<StockEntity>)

    // Update y no REPLACE: REPLACE borra y vuelve a insertar la fila, lo que cambia su rowid
    // y con eso el orden en que se muestran los ingredientes.
    @Update
    suspend fun actualizarStock(stock: List<StockEntity>)

    @Insert
    suspend fun insertarMovimiento(movimiento: MovimientoEntity)
}

// EFT: registro de actividad. Las listas van de lo más reciente a lo más antiguo.
@Dao
internal interface EventoDao {
    // Límite: la pantalla de actividad muestra los últimos 500 (suficiente para una jornada
    // y evita leer toda la tabla a medida que crece).
    @Query("SELECT * FROM eventos ORDER BY momento DESC, id DESC LIMIT 500")
    fun observarRecientes(): Flow<List<EventoEntity>>

    @Query("SELECT * FROM eventos WHERE pedidoId = :pedidoId ORDER BY momento DESC, id DESC")
    fun observarDePedido(pedidoId: Int): Flow<List<EventoEntity>>

    // Eventos de los pedidos de un cliente (para su portal), más recientes primero.
    @Query("SELECT * FROM eventos WHERE clienteId = :clienteId AND pedidoId IS NOT NULL ORDER BY momento DESC, id DESC")
    fun observarPedidosDeCliente(clienteId: Long): Flow<List<EventoEntity>>

    @Insert
    suspend fun insertar(evento: EventoEntity)
}
