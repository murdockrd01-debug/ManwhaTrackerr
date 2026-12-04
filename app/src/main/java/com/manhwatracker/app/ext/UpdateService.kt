package com.manhwatracker.app.ext

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.manhwatracker.app.R
import com.manhwatracker.app.UpdateInstallActivity
import com.manhwatracker.app.data.UpdateCheck
import com.manhwatracker.app.data.UpdateState
import com.manhwatracker.app.data.UpdateStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Baja la actualización de la app en segundo plano, con notificación de avance. Puedes salir de la pantalla,
 * de la app o abrir otras apps: la descarga sigue. Al terminar avisa; al tocar el aviso se abre el instalador
 * (Android siempre pide una confirmación tuya para instalar: no se puede saltar).
 */
class UpdateService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    @Volatile private var cancelled = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            cancelled = true
            job?.cancel()
            UpdateState.status.value = UpdateStatus.Idle
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        createChannels()
        val first = progressNotification(-1f)
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID_PROGRESS, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(ID_PROGRESS, first)
        if (job?.isActive == true) return START_NOT_STICKY
        cancelled = false
        UpdateState.status.value = UpdateStatus.Downloading(-1f)
        job = scope.launch {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            var lastPct = -2
            val file = UpdateCheck.download(applicationContext) { p ->
                UpdateState.status.value = UpdateStatus.Downloading(p)
                val pct = UpdateState.percent(p)
                if (p >= 0f && pct != lastPct) { lastPct = pct; nm.notify(ID_PROGRESS, progressNotification(p)) }
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            if (cancelled) { stopSelf(); return@launch }
            if (file == null) {
                UpdateState.status.value = UpdateStatus.Failed
                nm.notify(ID_DONE, simpleNotification("No se pudo descargar la actualización", "Revisa tu internet y vuelve a intentarlo desde Ajustes → Actualizaciones.", null))
            } else {
                UpdateState.status.value = UpdateStatus.Ready(file)
                val open = PendingIntent.getActivity(
                    this@UpdateService, 2, Intent(this@UpdateService, UpdateInstallActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                nm.notify(ID_DONE, simpleNotification("Actualización lista", "Toca para instalar la nueva versión de Lectoon.", open))
            }
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun progressNotification(p: Float): Notification =
        NotificationCompat.Builder(this, CH_PROGRESS)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Descargando la actualización de Lectoon")
            .setContentText(UpdateState.label(p))
            .addAction(
                R.drawable.ic_notif, "Cancelar",
                PendingIntent.getService(
                    this, 3, Intent(this, UpdateService::class.java).setAction(ACTION_CANCEL),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, UpdateState.percent(p), p < 0f)
            .build()

    private fun simpleNotification(title: String, text: String, tap: PendingIntent?): Notification =
        NotificationCompat.Builder(this, CH_DONE)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .apply { if (tap != null) setContentIntent(tap) }
            .build()

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val m = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (m.getNotificationChannel(CH_PROGRESS) == null)
            m.createNotificationChannel(NotificationChannel(CH_PROGRESS, "Descarga de actualizaciones", NotificationManager.IMPORTANCE_LOW))
        if (m.getNotificationChannel(CH_DONE) == null)
            m.createNotificationChannel(NotificationChannel(CH_DONE, "Actualización lista", NotificationManager.IMPORTANCE_DEFAULT))
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    companion object {
        private const val CH_PROGRESS = "update_progress"
        private const val CH_DONE = "update_done"
        private const val ID_PROGRESS = 4120
        const val ID_DONE = 4121
        private const val ACTION_CANCEL = "com.manhwatracker.app.CANCEL_UPDATE"

        fun start(ctx: Context) {
            runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, UpdateService::class.java)) }
        }

        fun cancel(ctx: Context) {
            runCatching { ctx.startService(Intent(ctx, UpdateService::class.java).setAction(ACTION_CANCEL)) }
        }
    }
}
