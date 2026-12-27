package io.github.jimenezgarciaca.charla.datos

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import de.connect2x.trixnity.client.MatrixClient
import de.connect2x.trixnity.client.flatten
import de.connect2x.trixnity.client.notification
import de.connect2x.trixnity.client.notification.Notification
import de.connect2x.trixnity.client.room
import de.connect2x.trixnity.client.store.originTimestamp
import de.connect2x.trixnity.client.store.roomId
import de.connect2x.trixnity.client.store.sender
import de.connect2x.trixnity.client.user
import de.connect2x.trixnity.core.model.RoomId
import io.github.jimenezgarciaca.charla.CharlaApp
import io.github.jimenezgarciaca.charla.MainActivity
import io.github.jimenezgarciaca.charla.R
import io.github.jimenezgarciaca.charla.logica.Diagnostico
import io.github.jimenezgarciaca.charla.logica.decidirAvisos
import io.github.jimenezgarciaca.charla.logica.parteLocal
import io.github.jimenezgarciaca.charla.ui.textoResumen
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Notificaciones del sistema a partir de las notificaciones pendientes que calcula
 * Trixnity con las reglas de aviso de la cuenta. Una notificación por sala.
 */
object Avisos {
    private const val CANAL = "mensajes"
    private const val TRABAJO = "sincronizacion"
    private const val ID = 1
    const val ID_SERVICIO = 2
    private const val CANAL_SERVICIO = "servicio"
    private const val PREFS = "charla_avisos"
    private const val VISTOS = "vistos"
    const val EXTRA_SALA = "sala"
    private const val MENSAJES_POR_SALA = 5

    fun crearCanal(context: Context) {
        val canal = NotificationChannel(CANAL, "Mensajes", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Mensajes nuevos en tus salas"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        val servicio = NotificationChannel(CANAL_SERVICIO, "Conexión permanente", NotificationManager.IMPORTANCE_MIN).apply {
            description = "Aviso fijo mientras Charla recibe mensajes al momento. Se puede ocultar."
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(servicio)
    }

    /** Notificación fija que Android exige al servicio en primer plano. */
    fun avisoServicio(context: Context): android.app.Notification = NotificationCompat.Builder(context, CANAL_SERVICIO)
        .setSmallIcon(R.drawable.ic_notificacion)
        .setContentTitle("Recibiendo mensajes al momento")
        .setContentIntent(
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            ),
        )
        .setOngoing(true)
        .setSilent(true)
        .setShowWhen(false)
        .setPriority(NotificationCompat.PRIORITY_MIN)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .build()

    /** Con el servicio activo, los avisos siguen a las notificaciones que calcula Trixnity. */
    @OptIn(FlowPreview::class)
    suspend fun escuchar(context: Context, cliente: MatrixClient) {
        cliente.notification.getAll().flatten().debounce(300).collect {
            try {
                actualizar(context, cliente)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Charla", "No se pudieron actualizar los avisos: ${e.javaClass.simpleName}")
            }
        }
    }

    /** Cada 15 minutos (mínimo de Android) con red. Android lo retrasa con el móvil en reposo. */
    fun programar(context: Context) {
        val trabajo = PeriodicWorkRequestBuilder<SincronizacionPeriodica>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(TRABAJO, ExistingPeriodicWorkPolicy.KEEP, trabajo)
    }

    fun retirarTodo(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(TRABAJO)
        NotificationManagerCompat.from(context).cancelAll()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit()
    }

    /** Al abrir una sala se retira su notificación. */
    fun quitar(context: Context, sala: RoomId) {
        NotificationManagerCompat.from(context).cancel(sala.full, ID)
    }

    // El servicio y el trabajo periódico pueden coincidir.
    private val cerrojo = Mutex()

    suspend fun actualizar(context: Context, cliente: MatrixClient) = cerrojo.withLock {
        val sesion = (context.applicationContext as CharlaApp).sesion
        // Con la app bloqueada, la sala abierta no está a la vista: también se avisa.
        val abierta = if (sesion.visible && !Bloqueo.bloqueada.value) sesion.salaAbierta?.full else null
        val gestor = NotificationManagerCompat.from(context)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val pendientes = cliente.notification.getAll().flatten().first()
            .filterIsInstance<Notification.Message>()
            .filter { !it.dismissed }
        val porSala = pendientes.groupBy { it.timelineEvent.roomId.full }
        val activas = context.getSystemService(NotificationManager::class.java).activeNotifications
            .filter { it.id == ID && it.tag != null }.map { it.tag }.toSet()
        val vistos = prefs.getStringSet(VISTOS, emptySet()).orEmpty()

        val decision = decidirAvisos(porSala.mapValues { (_, l) -> l.map { it.id }.toSet() }, vistos, activas, abierta)
        decision.quitar.forEach { gestor.cancel(it, ID) }

        val permitido = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (permitido) {
            for ((sala, sonar) in decision.mostrar) {
                val mensajes = porSala[sala].orEmpty().sortedBy { it.timelineEvent.originTimestamp }.takeLast(MENSAJES_POR_SALA)
                if (sonar) {
                    val retraso = System.currentTimeMillis() - mensajes.last().timelineEvent.originTimestamp
                    Diagnostico.anotar("Aviso con $retraso ms de retraso")
                }
                val aviso = construir(context, cliente, RoomId(sala), mensajes, sonar) ?: continue
                runCatching { gestor.notify(sala, ID, aviso) }
            }
        }
        // Solo se recuerdan los pendientes de ahora: los leídos se olvidan.
        prefs.edit().putStringSet(VISTOS, pendientes.map { it.id }.toSet()).apply()
    }

    private suspend fun construir(
        context: Context,
        cliente: MatrixClient,
        sala: RoomId,
        mensajes: List<Notification.Message>,
        sonar: Boolean,
    ): android.app.Notification? {
        if (mensajes.isEmpty()) return null
        val nombreSala = nombreSala(cliente, sala)
        val yo = Person.Builder().setName("Tú").build()
        val estilo = NotificationCompat.MessagingStyle(yo)
        val directa = cliente.room.getById(sala).first()?.isDirect == true
        if (!directa) estilo.setConversationTitle(nombreSala).setGroupConversation(true)
        for (m in mensajes) {
            val e = m.timelineEvent
            val autor = cliente.user.getById(sala, e.sender).first()?.name ?: parteLocal(e.sender.full)
            estilo.addMessage(textoResumen(e), e.originTimestamp, Person.Builder().setName(autor).build())
        }
        val abrir = PendingIntent.getActivity(
            context,
            sala.full.hashCode(),
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_SALA, sala.full)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val publica = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle("Charla")
            .setContentText(if (mensajes.size == 1) "Mensaje nuevo" else "${mensajes.size} mensajes nuevos")
            .build()
        return NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setStyle(estilo)
            .setContentTitle(nombreSala)
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .setOnlyAlertOnce(!sonar)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publica)
            .setWhen(mensajes.last().timelineEvent.originTimestamp)
            .build()
    }

    private suspend fun nombreSala(cliente: MatrixClient, sala: RoomId): String {
        val r = cliente.room.getById(sala).first() ?: return "Charla"
        r.name?.explicitName?.let { return it }
        val heroes = r.name?.heroes.orEmpty().take(3)
        if (heroes.isEmpty()) return "Charla"
        val nombres = mutableListOf<String>()
        for (h in heroes) nombres += cliente.user.getById(sala, h).first()?.name ?: parteLocal(h.full)
        return nombres.joinToString(", ")
    }
}
