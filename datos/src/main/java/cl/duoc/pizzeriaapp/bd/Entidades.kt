package cl.duoc.pizzeriaapp.bd

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import cl.duoc.pizzeriaapp.modelo.EstadoPedido
import cl.duoc.pizzeriaapp.modelo.Tamano
import cl.duoc.pizzeriaapp.modelo.TipoEntrega
import cl.duoc.pizzeriaapp.modelo.TipoEvento
import java.time.LocalDate
import java.time.LocalTime

// ===================== Tablas de la base de datos (EFT) =====================
// Las entidades son solo datos (una fila de cada tabla). Las reglas de negocio siguen en las
// clases del modelo (Pedido, Despacho, Inventario...): la capa de datos lee las filas, arma el
// modelo, le aplica la regla y guarda el resultado (ver Mapeo.kt y los repositorios Room).

// correo con COLLATE NOCASE: el índice único no deja registrar "ana@mail.cl" y "ANA@mail.cl"
// como dos clientes. El correo es único porque es el usuario con el que el cliente inicia sesión.
@Entity(tableName = "clientes", indices = [Index(value = ["correo"], unique = true)])
internal data class ClienteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val telefono: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val correo: String,
    val direccion: String,
    val preferencias: String = "",
    val registradoEn: Long // milisegundos desde 1970 (System.currentTimeMillis)
)

@Entity(tableName = "repartidores")
internal data class RepartidorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    val telefono: String,
    val vehiculo: String,
    val distanciaKm: Double,
    val disponible: Boolean = true
)

// - id con AUTOINCREMENT (autoGenerate): un N° de pedido nunca se reutiliza, aunque se elimine
//   el último. Los de demostración se insertan con N° 1001 en adelante.
// - Al eliminar un cliente se eliminan sus pedidos (CASCADE); el repositorio solo lo permite si
//   el cliente no tiene pedidos activos.
// - Al eliminar un repartidor, sus pedidos quedan sin repartidor (SET_NULL).
// - Índices en las columnas por las que se filtra y se une (clienteId, repartidorId, estado).
@Entity(
    tableName = "pedidos",
    foreignKeys = [
        ForeignKey(
            entity = ClienteEntity::class, parentColumns = ["id"], childColumns = ["clienteId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = RepartidorEntity::class, parentColumns = ["id"], childColumns = ["repartidorId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("clienteId"), Index("repartidorId"), Index("estado")]
)
internal data class PedidoEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val clienteId: Long,
    val fecha: LocalDate,
    val estado: EstadoPedido = EstadoPedido.EN_PREPARACION,
    val repartidorId: Long? = null,
    val notas: String? = null,
    val pedidosOrigen: List<Int> = emptyList(), // N° de los pedidos combinados (vacío si es original)
    // EFT: preferencia de entrega. direccionEntrega null = la del cliente; horaProgramada null =
    // lo antes posible.
    val tipoEntrega: TipoEntrega = TipoEntrega.DESPACHO,
    val direccionEntrega: String? = null,
    val horaProgramada: LocalTime? = null,
    val creadoEn: Long,
    val actualizadoEn: Long
)

// Una línea del pedido: el producto se guarda por nombre y se busca en el catálogo al leerlo.
@Entity(
    tableName = "lineas_pedido",
    foreignKeys = [
        ForeignKey(
            entity = PedidoEntity::class, parentColumns = ["id"], childColumns = ["pedidoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("pedidoId")]
)
internal data class LineaPedidoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pedidoId: Int,
    val producto: String,
    val cantidad: Int,
    val tamano: Tamano = Tamano.MEDIANA // EFT
)

// Stock de cada ingrediente.
@Entity(tableName = "inventario")
internal data class StockEntity(
    @PrimaryKey val ingrediente: String,
    val cantidad: Int
)

// Trazabilidad del inventario: cambios = ingrediente -> unidades (negativo = consumo).
@Entity(tableName = "movimientos_inventario")
internal data class MovimientoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val descripcion: String,
    val cambios: Map<String, Int>,
    val momento: Long
)

// ===================== Consultas con relaciones =====================
// Un pedido con su cliente, sus líneas y su repartidor. Room hace las consultas de las
// relaciones por su cuenta; el DAO las marca con @Transaction para leer todo consistente.
internal data class PedidoCompleto(
    @Embedded val pedido: PedidoEntity,
    @Relation(parentColumn = "clienteId", entityColumn = "id") val cliente: ClienteEntity,
    @Relation(parentColumn = "id", entityColumn = "pedidoId") val lineas: List<LineaPedidoEntity>,
    @Relation(parentColumn = "repartidorId", entityColumn = "id") val repartidor: RepartidorEntity?
)

// Un repartidor con el N° del pedido que lleva en camino (null si está libre).
internal data class RepartidorConPedido(
    @Embedded val repartidor: RepartidorEntity,
    val pedidoEnCurso: Int?
)

// ===================== Registro de actividad (EFT) =====================
// Sin claves foráneas a propósito: si se elimina un pedido o un cliente, su historial se
// conserva (es una bitácora de auditoría). Índices por las columnas con que se filtra.
@Entity(
    tableName = "eventos",
    indices = [Index("momento"), Index("pedidoId"), Index("clienteId")]
)
internal data class EventoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val momento: Long,
    val tipo: TipoEvento,
    val descripcion: String,
    val pedidoId: Int? = null,
    val clienteId: Long? = null,
    val autor: String
)
