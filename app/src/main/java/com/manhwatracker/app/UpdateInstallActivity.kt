package com.manhwatracker.app

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import com.manhwatracker.app.data.UpdateCheck
import com.manhwatracker.app.ext.UpdateService
import java.io.File

/** Ventana invisible: se abre al tocar el aviso "Actualización lista" y lanza el instalador de Android con el APK ya descargado. */
class UpdateInstallActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val apk = File(cacheDir, "updates/ManhwaTracker.apk")
        if (apk.exists()) {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(UpdateService.ID_DONE)
            UpdateCheck.install(this, apk)
        } else {
            Toast.makeText(this, tr("La actualización ya no está descargada. Vuelve a descargarla desde Ajustes → Actualizaciones."), Toast.LENGTH_LONG).show()
        }
        finish()
    }
}
