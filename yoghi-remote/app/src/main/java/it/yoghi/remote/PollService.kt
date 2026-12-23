package it.yoghi.remote

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import org.json.JSONObject
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Servizio in foreground: interroga il relay ogni ~3 secondi, esegue i comandi
 * tramite il servizio di accessibilita' e restituisce esito + screenshot.
 */
class PollService : Service() {

    private val running = AtomicBoolean(false)
    private val worker = Executors.newSingleThreadExecutor()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundWithNotification()
        if (running.compareAndSet(false, true)) {
            worker.execute { loop() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running.set(false)
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun startForegroundWithNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        val channelId = "yoghi_remote"
        nm.createNotificationChannel(
            NotificationChannel(channelId, "Yoghi Remote", NotificationManager.IMPORTANCE_LOW)
        )
        val notif: Notification = Notification.Builder(this, channelId)
            .setContentTitle("Yoghi Remote attivo")
            .setContentText("In ascolto dei comandi di Yoghi. Disattiva dall'app quando vuoi.")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1, notif)
        }
    }

    private fun loop() {
        while (running.get()) {
            try {
                val url = Prefs.relayUrl(this)
                val secret = Prefs.secret(this)
                if (secret.isEmpty()) {
                    Prefs.setStatus(this, "In attesa: inserisci il codice di collegamento nell'app")
                    sleep(3000)
                    continue
                }
                val client = RelayClient(url, secret)
                val cmd = client.poll()
                if (cmd == null) {
                    Prefs.setStatus(this, "Collegato al relay — in ascolto (${timeNow()})")
                    sleep(3000)
                } else {
                    Prefs.setStatus(this, "Eseguo comando: ${cmd.type}")
                    val result = execute(cmd)
                    client.postResult(cmd.id, result.ok, result.message, result.screenshot, result.tree)
                    Prefs.setStatus(this, "Ultimo comando ${cmd.type}: ${result.message}")
                    sleep(400)
                }
            } catch (t: Throwable) {
                Prefs.setStatus(this, "Errore di rete: ${t.message} — riprovo")
                sleep(5000)
            }
        }
    }

    private data class ExecResult(
        val ok: Boolean,
        val message: String,
        val screenshot: String?,
        val tree: JSONObject?
    )

    private fun execute(cmd: RelayClient.Command): ExecResult {
        val svc = RemoteAccessibilityService.instance
            ?: return ExecResult(false, "Servizio di accessibilita' NON attivo: abilitalo in Impostazioni", null, null)
        val p = cmd.params
        return try {
            when (cmd.type) {
                "screenshot" -> {
                    val shot = svc.screenshotBase64()
                    if (shot != null) ExecResult(true, "screenshot acquisito", shot, null)
                    else ExecResult(false, "screenshot fallito", null, null)
                }
                "tap" -> {
                    val ok = svc.tap(p.getDouble("x").toFloat(), p.getDouble("y").toFloat())
                    sleep(700)
                    ExecResult(ok, if (ok) "tap eseguito" else "tap non riuscito", svc.screenshotBase64(), null)
                }
                "swipe" -> {
                    val ok = svc.swipe(
                        p.getDouble("x1").toFloat(), p.getDouble("y1").toFloat(),
                        p.getDouble("x2").toFloat(), p.getDouble("y2").toFloat(),
                        p.optLong("duration_ms", 300)
                    )
                    sleep(700)
                    ExecResult(ok, if (ok) "swipe eseguito" else "swipe non riuscito", svc.screenshotBase64(), null)
                }
                "input_text" -> {
                    val ok = svc.setFocusedText(p.getString("text"))
                    sleep(500)
                    ExecResult(ok, if (ok) "testo inserito" else "nessun campo focalizzato trovato", svc.screenshotBase64(), null)
                }
                "key" -> {
                    val name = p.getString("name")
                    val ok = if (name.equals("enter", true)) svc.imeEnter() else svc.globalKey(name)
                    sleep(600)
                    ExecResult(ok, if (ok) "tasto $name eseguito" else "tasto $name non riuscito", svc.screenshotBase64(), null)
                }
                "open_app" -> {
                    val pkg = p.getString("package")
                    val intent = packageManager.getLaunchIntentForPackage(pkg)
                    if (intent == null) {
                        ExecResult(false, "app non trovata: $pkg", svc.screenshotBase64(), null)
                    } else {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(intent)
                        sleep(1500)
                        ExecResult(true, "aperta $pkg", svc.screenshotBase64(), null)
                    }
                }
                "ui_tree" -> {
                    val tree = svc.uiTree()
                    ExecResult(true, "albero UI letto", svc.screenshotBase64(), tree)
                }
                else -> ExecResult(false, "comando sconosciuto: ${cmd.type}", null, null)
            }
        } catch (t: Throwable) {
            ExecResult(false, "errore: ${t.message}", null, null)
        }
    }

    private fun sleep(ms: Long) {
        try { TimeUnit.MILLISECONDS.sleep(ms) } catch (e: InterruptedException) { /* stop */ }
    }

    private fun timeNow(): String =
        java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.ITALY).format(java.util.Date())
}
