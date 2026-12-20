package cl.duoc.pizzeriaapp.servicios

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.TaskStackBuilder
import androidx.core.content.ContextCompat
import cl.duoc.pizzeriaapp.R
import cl.duoc.pizzeriaapp.actividades.AccesoActivity
import cl.duoc.pizzeriaapp.actividades.PedidosActivity
import cl.duoc.pizzeriaapp.actividades.PortalClienteActivity
import cl.duoc.pizzeriaapp.alertas.Alerta
import cl.duoc.pizzeriaapp.modelo.Rol

// Notificaciones de la app (semana 8). Hay un canal por tipo para que el usuario controle cada
// uno por separado en los ajustes del teléfono:
// - Estado de los pedidos: avisos al cliente (en camino, entregado). Suenan.
// - Seguimiento de repartos: notificación fija del servicio en primer plano. Silenciosa.
// - Sincronización: aviso del Broadcast Receiver al conectarse a Wi-Fi. Silenciosa.
// - Correo simulado (EFT): código de recuperación de contraseña. La app no tiene servidor de
//   correo, así que el "correo" llega como notificación al mismo teléfono.
object Notificaciones {

    private const val CANAL_PEDIDOS = "estado_pedidos"
    private const val CANAL_SEGUIMIENTO = "seguimiento_repartos"
    private const val CANAL_SINCRONIZACION = "sincronizacion"
    private const val CANAL_CORREO = "correo_simulado"
    private const val CANAL_ALERTAS = "alertas_local"
    private const val CANAL_AVISOS_CLIENTE = "avisos_cliente"

    // ID de la notificación del servicio. Las de pedidos usan el N° del pedido (1001...),
    // así "en camino" y "entregado" del mismo pedido ocupan la misma notificación.
    const val ID_SERVICIO = 1
    const val ID_SINCRONIZACION = 2 // pública para las pruebas instrumentadas del receptor
    private const val ID_CODIGO = 3

    // Los canales existen desde Android 8 (API 26). Crearlos de nuevo no cambia nada, por eso
    // se llama sin problema cada vez que parte la app (PizzeriaApplication.onCreate).
    fun crearCanales(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val gestor = context.getSystemService(NotificationManager::class.java)
        gestor.createNotificationChannels(
            listOf(
                NotificationChannel(CANAL_PEDIDOS, "Estado de los pedidos", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Avisos cuando un pedido va en camino o llega." },
                NotificationChannel(CANAL_SEGUIMIENTO, "Seguimiento de repartos", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Notificación fija mientras hay pedidos en camino." },
                NotificationChannel(CANAL_SINCRONIZACION, "Sincronización", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Aviso al sincronizar los pedidos cuando hay Wi-Fi." },
                // EFT: HIGH para que el código aparezca encima de la pantalla (heads-up).
                NotificationChannel(CANAL_CORREO, "Correo simulado", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Códigos de recuperación de contraseña (la app no envía correos reales)." },
                // EFT: notificaciones automáticas, separadas por destinatario para que cada uno
                // pueda silenciar las suyas en los ajustes del teléfono.
                NotificationChannel(CANAL_ALERTAS, "Alertas del local", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Pedidos atrasados, entregas programadas y stock bajo (personal)." },
                NotificationChannel(CANAL_AVISOS_CLIENTE, "Promociones y avisos", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Promociones vigentes y pedidos listos para retirar (clientes)." }
            )
        )
    }

    // Desde Android 13 (API 33) mostrar notificaciones requiere el permiso POST_NOTIFICATIONS,
    // que el usuario concede en tiempo de ejecución (lo pide PedidosActivity).
    fun permitidas(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

    // Notificación fija del servicio en primer plano. Android la exige mientras el servicio
    // corre; así el usuario sabe que la app está trabajando aunque no la vea.
    fun deServicio(context: Context, enCamino: Int): Notification =
        NotificationCompat.Builder(context, CANAL_SEGUIMIENTO)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle("Seguimiento de repartos")
            .setContentText(if (enCamino == 1) "1 pedido en camino" else "$enCamino pedidos en camino")
            .setOngoing(true)
            .setContentIntent(abrirPedidos(context))
            .build()

    // Aviso al cliente. Si no hay permiso, no se muestra (el servicio sigue funcionando igual).
    fun avisarCliente(context: Context, aviso: AvisoReparto) {
        if (!permitidas(context)) return
        val notificacion = NotificationCompat.Builder(context, CANAL_PEDIDOS)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(aviso.titulo)
            .setContentText(aviso.texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(aviso.texto))
            .setAutoCancel(true) // se cierra al tocarla
            .setContentIntent(abrirPedidos(context))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(aviso.pedidoId, notificacion)
        } catch (e: SecurityException) {
            // El usuario quitó el permiso justo entre la revisión y el aviso: no se muestra.
        }
    }

    // Aviso del Broadcast Receiver de Wi-Fi. Siempre usa el mismo ID: la nueva reemplaza a la anterior.
    fun avisarSincronizacion(context: Context, pedidosActivos: Int) {
        if (!permitidas(context)) return
        val texto = when (pedidosActivos) {
            0 -> "Datos actualizados. No hay pedidos activos."
            1 -> "Datos actualizados: 1 pedido activo."
            else -> "Datos actualizados: $pedidosActivos pedidos activos."
        }
        val notificacion = NotificationCompat.Builder(context, CANAL_SINCRONIZACION)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle("Wi-Fi conectado: pedidos sincronizados")
            .setContentText(texto)
            .setAutoCancel(true)
            .setContentIntent(abrirPedidos(context))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_SINCRONIZACION, notificacion)
        } catch (e: SecurityException) {
            // Permiso retirado entre la revisión y el aviso: no se muestra.
        }
    }

    // Código de recuperación (EFT). VISIBILITY_PRIVATE: en la pantalla bloqueada se ve el título
    // pero no el código. Al tocarla vuelve a la pantalla de acceso (singleTop: la misma, con lo
    // que el usuario ya escribió).
    fun avisarCodigo(context: Context, correo: String, nombre: String, codigo: String, minutos: Long) {
        if (!permitidas(context)) return
        val texto = "Hola, $nombre. Tu código para $correo es $codigo. Vence en $minutos minutos. " +
                "Si no lo pediste, ignora este mensaje."
        val abrirAcceso = PendingIntent.getActivity(
            context, 0, Intent(context, AccesoActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notificacion = NotificationCompat.Builder(context, CANAL_CORREO)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle("Correo: tu código es $codigo")
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CANAL_CORREO)
                    .setSmallIcon(R.drawable.ic_notificacion)
                    .setContentTitle("Correo: código de recuperación")
                    .build()
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH) // Android 7 (sin canales)
            .setAutoCancel(true)
            .setContentIntent(abrirAcceso)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_CODIGO, notificacion)
        } catch (e: SecurityException) {
            // Permiso retirado entre la revisión y el aviso: no se muestra.
        }
    }

    // Alerta automática (EFT). Al tocarla: el personal va a Pedidos; el cliente, a su portal.
    // El ID sale de la clave de la alerta: alertas distintas no se reemplazan entre sí.
    fun avisarAlerta(context: Context, alerta: Alerta) {
        if (!permitidas(context)) return
        val paraPersonal = alerta.destinatario == Rol.PERSONAL
        val destino = if (paraPersonal) abrirPedidos(context) else abrirPortal(context)
        val notificacion = NotificationCompat.Builder(context, if (paraPersonal) CANAL_ALERTAS else CANAL_AVISOS_CLIENTE)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(alerta.titulo)
            .setContentText(alerta.texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alerta.texto))
            .setPriority(if (paraPersonal) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(destino)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(alerta.clave.hashCode(), notificacion)
        } catch (e: SecurityException) {
            // Permiso retirado entre la revisión y el aviso: no se muestra.
        }
    }

    private fun abrirPortal(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, 1, Intent(context, PortalClienteActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    // Al tocar una notificación se abre la pantalla de pedidos con la principal debajo
    // (TaskStackBuilder usa parentActivityName del manifest), así "atrás" vuelve al inicio.
    // FLAG_IMMUTABLE: otra app no puede modificar el intent (obligatorio desde Android 12).
    private fun abrirPedidos(context: Context): PendingIntent? =
        TaskStackBuilder.create(context)
            .addNextIntentWithParentStack(Intent(context, PedidosActivity::class.java))
            .getPendingIntent(0, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
