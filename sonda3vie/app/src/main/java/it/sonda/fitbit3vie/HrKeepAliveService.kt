package it.sonda.fitbit3vie

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/** Servizio in primo piano: tiene vivo il processo della Sonda durante la
 *  registrazione continua del battito (schermo spento / app in background). */
class HrKeepAliveService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val mgr = getSystemService(NotificationManager::class.java)
        mgr.createNotificationChannel(
            NotificationChannel("rec", "Registrazione battito", NotificationManager.IMPORTANCE_LOW)
        )
        val notif: Notification = Notification.Builder(this, "rec")
            .setContentTitle("Sonda Fitbit: registrazione battito attiva")
            .setContentText("Registrazione continua anche a schermo spento. Fermala dalla Sonda (pulsante 4F).")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(7, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            @Suppress("DEPRECATION")
            startForeground(7, notif)
        }
        return START_STICKY
    }
}
