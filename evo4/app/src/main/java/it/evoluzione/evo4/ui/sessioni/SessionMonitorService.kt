package it.evoluzione.evo4.ui.sessioni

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
import it.evoluzione.evo4.MainActivity
import it.evoluzione.evo4.data.ble.AndroidBleHeartRateClient
import it.evoluzione.evo4.data.health.HealthConnectPlan
import it.evoluzione.evo4.data.health.HealthConnectReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Servizio foreground che ospita il monitoraggio sessioni (passo 360,
 * fronte 7): equivalente EVO del MonitorService PROVATO dalla sonda
 * «Analisi Fitbit» (foreground, tipo «health», startForeground con
 * tipo esplicito da API 34). Ospita il SessionMonitorController
 * (contapassi + client BLE HR dedicato, passi 357/359): i tick sono
 * persistiti nello stesso store dell'app («evo4_monitor»/«ticks» +
 * flag «running»), cosi' la vista Rilevamenti li rilegge al load.
 *
 * Onesta': le decisioni (comandi, ripartenza, testi) sono nella
 * logica pura SessionServiceLogic, provata su host. Il comportamento
 * reale del servizio sul dispositivo (sopravvivenza alle kill di
 * sistema/Samsung, notifica visibile, consumo) NON e' provato in
 * questo lotto: dichiarato in work-state, prova sul campo concordata.
 * Avvio SOLO esplicito da Allenamento; alla kill di sistema riparte
 * (START_STICKY) solo se il flag persistito dice che era attivo.
 */
class SessionMonitorService : Service() {

    private var controller: SessionMonitorController? = null
    private var serviceState = SessionServiceState()
    private val breathScope = CoroutineScope(Dispatchers.IO)
    private var breathJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nowSec = System.currentTimeMillis() / 1000
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (intent == null) {
            // Riavvio di sistema dopo kill: riparte solo se era attivo.
            val wasRunning = prefs.getBoolean(KEY_RUNNING, false)
            if (!SessionServiceLogic.shouldRestartAfterKill(wasRunning)) {
                stopSelf()
                return START_NOT_STICKY
            }
            startMonitoring(nowSec)
            return START_STICKY
        }
        serviceState = SessionServiceLogic.onCommand(serviceState, intent.action, nowSec)
        prefs.edit().putString(KEY_SERVICE_STATE, SessionServiceLogic.serialize(serviceState)).apply()
        return if (serviceState.running) {
            startMonitoring(nowSec)
            START_STICKY
        } else {
            stopMonitoring()
            START_NOT_STICKY
        }
    }

    private fun startMonitoring(nowSec: Long) {
        if (controller != null) return
        ensureChannel()
        // Lotto 701 (E42): GUARDIA PREREQUISITO anche nel percorso
        // interno (riavvio di sistema / START_STICKY) — prima si
        // tentava startForeground alla cieca e il rifiuto atteso
        // finiva registrato come «crash» in Diagnostica. Senza un
        // permesso prerequisito concesso: rinvio dichiarato
        // («last_deferral»), restart_pending e stop pulito.
        val grantedNow = SessionServiceLogic.healthFgsPrerequisitePermissions()
            .filter { androidx.core.content.ContextCompat.checkSelfPermission(this, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }
            .toSet()
        if (!SessionServiceLogic.canStartHealthFgs(grantedNow)) {
            try {
                getSharedPreferences("evo4_diagnostica", MODE_PRIVATE).edit()
                    .putString("last_deferral", SessionServiceLogic.fgsDeferralNote(System.currentTimeMillis()))
                    .commit()
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putBoolean(SessionServiceLogic.KEY_RESTART_PENDING, true).apply()
            } catch (_: Exception) { /* la diagnostica non deve mai far fallire il servizio */ }
            stopSelf()
            return
        }
        // Lotto 544: startForeground PROTETTO dentro il servizio —
        // se il sistema rifiuta il FGS tipo health (SecurityException
        // provata sul campo sulla 841), il processo NON deve morire:
        // registro diagnostico, segnale restart_pending e stop pulito.
        try {
            startForegroundWith(buildNotification("Monitoraggio attivo: in attesa dei primi campioni"))
        } catch (e: Exception) {
            try {
                val diag = getSharedPreferences("evo4_diagnostica", MODE_PRIVATE)
                // Lotto 701 (E42): un rifiuto con prerequisito assente
                // e' un rinvio, non un crash.
                // Lotto 731 (E42): ANCHE il rifiuto di sistema con
                // prerequisito localmente «concesso» e' un rinvio —
                // il ricontrollo locale diverge dal controllo di
                // sistema (ripresentato sulla 964); decide il
                // messaggio del rifiuto, non il ricontrollo.
                if (e is SecurityException && (
                        SessionServiceLogic.isFgsSystemRejection(e.message) ||
                        !SessionServiceLogic.canStartHealthFgs(
                            SessionServiceLogic.healthFgsPrerequisitePermissions()
                                .filter { androidx.core.content.ContextCompat.checkSelfPermission(this, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }
                                .toSet()))) {
                    diag.edit().putString(
                        "last_deferral",
                        if (SessionServiceLogic.isFgsSystemRejection(e.message))
                            SessionServiceLogic.fgsSystemRejectionNote(System.currentTimeMillis(), e.message)
                        else SessionServiceLogic.fgsDeferralNote(System.currentTimeMillis())).commit()
                } else {
                    val record = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard.crashRecord(
                        e, "service-startforeground", System.currentTimeMillis())
                    diag.edit().putString(
                        "last_crash",
                        it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard.serializeCrashRecord(record),
                    ).commit()
                }
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putBoolean(SessionServiceLogic.KEY_RESTART_PENDING, true).apply()
            } catch (_: Exception) { /* la diagnostica non deve mai far fallire il servizio */ }
            stopSelf()
            return
        }
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val c = SessionMonitorController(this, AndroidBleHeartRateClient(this)) { s ->
            prefs.edit()
                .putString(KEY_TICKS, SessionMonitorLogic.serializeTicks(s.ticks))
                .putBoolean(KEY_RUNNING, s.running)
                .apply()
            if (s.running) {
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(SessionServiceLogic.NOTIFICATION_ID, buildNotification(SessionServiceLogic.notificationText(s)))
            }
        }
        controller = c
        c.start(nowSec)
        startBreathPoll(c)
        startWatchdog()
    }

    /**
     * Poll respiro Health Connect (passo 410): ogni
     * [HealthConnectPlan.BREATH_POLL_INTERVAL_SEC] secondi legge
     * l'ultimo respiro reale e lo passa alla cucitura del controller
     * (passo 409). Lettura fallita o nessun campione valido = respiro
     * dichiarato ignoto (null), mai l'ultimo valore tenuto per buono
     * oltre la sua freschezza.
     */
    private fun startBreathPoll(c: SessionMonitorController) {
        breathJob?.cancel()
        val reader = HealthConnectReader(this)
        breathJob = breathScope.launch {
            while (isActive) {
                val breath = runCatching { reader.readLatestBreathRate() }.getOrNull()
                c.updateBreathRate(breath)
                delay(HealthConnectPlan.BREATH_POLL_INTERVAL_SEC * 1000)
            }
        }
    }

    private fun stopMonitoring() {
        watchdogJob?.cancel(); watchdogJob = null
        breathJob?.cancel(); breathJob = null
        controller?.stop()
        controller = null
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_RUNNING, false).apply()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // Lotto 615 (fronte E5): se Nicola chiude l'app dai Recenti
    // mentre il monitoraggio e' attivo per sua scelta, il servizio
    // si riavvia da solo; se l'avvio viene rifiutato resta il
    // segnale restart_pending (ritentativo alla prossima apertura).
    override fun onTaskRemoved(rootIntent: Intent?) {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val wasRunning = prefs.getBoolean(KEY_RUNNING, false)
        if (SessionServiceLogic.shouldRestartAfterTaskRemoved(wasRunning)) {
            val started = start(this)
            prefs.edit().putBoolean(SessionServiceLogic.KEY_RESTART_PENDING, !started).apply()
        }
        super.onTaskRemoved(rootIntent)
    }

    // Lotto 616 (fronte E5): watchdog — ogni 60 s confronta l'ultimo
    // tick persistito (o l'avvio) con l'orologio: se il monitoraggio
    // risulta attivo ma fermo oltre soglia, ricrea il controller.
    private var watchdogJob: Job? = null

    private fun startWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = breathScope.launch {
            while (isActive) {
                delay(60_000)
                val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
                val running = prefs.getBoolean(KEY_RUNNING, false)
                val ticksRaw = prefs.getString(KEY_TICKS, null)
                val lastTickSec = ticksRaw?.let {
                    SessionMonitorLogic.parseTicks(it).first.lastOrNull()?.atSec
                }
                val lastActivitySec = lastTickSec ?: serviceState.startedAtSec
                val nowSec = System.currentTimeMillis() / 1000
                if (SessionServiceLogic.shouldWatchdogRestart(running, lastActivitySec, nowSec)) {
                    controller?.stop()
                    controller = null
                    startMonitoring(nowSec)
                }
            }
        }
    }

    override fun onDestroy() {
        watchdogJob?.cancel(); watchdogJob = null
        breathJob?.cancel(); breathJob = null
        controller?.stop()
        controller = null
        super.onDestroy()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(SessionServiceLogic.CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(SessionServiceLogic.CHANNEL_ID, SessionServiceLogic.CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, SessionServiceLogic.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(SessionServiceLogic.notificationTitle())
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    private fun startForegroundWith(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(SessionServiceLogic.NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
        } else {
            startForeground(SessionServiceLogic.NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val PREFS = "evo4_monitor"
        private const val KEY_TICKS = "ticks"
        private const val KEY_RUNNING = "running"
        private const val KEY_SERVICE_STATE = "service_state"

        /**
         * Avvio del servizio foreground. Lotto 532: NON lancia MAI —
         * ritorna true se la richiesta di avvio e' stata accettata,
         * false se il sistema l'ha rifiutata (es. avvio da background
         * dopo un aggiornamento: crash provato sul campo il
         * 2026-12-25 sulla 837, quando l'eccezione non catturata
         * chiudeva il processo). Il fallimento va a [onFailure] per
         * la registrazione diagnostica e resta ritentabile.
         */
        fun start(context: Context, onFailure: ((Exception) -> Unit)? = null): Boolean {
            // Lotto 544: GUARDIA PREREQUISITO prima di qualsiasi avvio —
            // senza un permesso prerequisito concesso (BODY_SENSORS o
            // Health Connect READ_*), il FGS tipo health verrebbe
            // rifiutato con SecurityException (crash 841): l'avvio si
            // RINVIA (il chiamante lascia restart_pending) invece di
            // tentarlo. In foreground l'app puo' chiedere i permessi.
            val granted = SessionServiceLogic.healthFgsPrerequisitePermissions()
                .filter { ContextCompat.checkSelfPermission(context, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }
                .toSet()
            if (!SessionServiceLogic.canStartHealthFgs(granted)) {
                val e = SecurityException(SessionServiceLogic.fgsPrerequisiteMissingNote())
                try { onFailure?.invoke(e) } catch (_: Exception) { /* la diagnostica non deve mai far fallire il chiamante */ }
                return false
            }
            return try {
                ContextCompat.startForegroundService(
                    context, Intent(context, SessionMonitorService::class.java).setAction(SessionServiceLogic.ACTION_START)
                )
                true
            } catch (e: Exception) {
                try { onFailure?.invoke(e) } catch (_: Exception) { /* la diagnostica non deve mai far fallire il chiamante */ }
                false
            }
        }

        fun stop(context: Context) {
            context.startService(Intent(context, SessionMonitorService::class.java).setAction(SessionServiceLogic.ACTION_STOP))
        }
    }
}
