package it.yoghi.control.notif

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import it.yoghi.control.MainActivity
import it.yoghi.control.core.CaricamentoController
import it.yoghi.control.core.CoreLogic
import it.yoghi.control.core.NotifLogic
import it.yoghi.control.core.NotifStore
import it.yoghi.control.core.SessioneStore
import it.yoghi.control.core.StatoNotif
import java.util.concurrent.TimeUnit

// L-NOTIF passo (b) · Giro notifiche in background (SPECIFICHE §11,
// verdetto chat 7 §8.1): UN SOLO meccanismo — WorkManager periodico
// ~15 min (minimo di piattaforma), vincolo rete, lavoro unico con
// politica KEEP. Nessun servizio in primo piano, nessun secondo
// meccanismo, niente FCM in v1.
// Il giro: legge le fonti tramite CaricamentoController (repository
// condiviso passo (a), scheduler separato §8.3), decide con la logica
// pura NotifLogic e scrive lo stato dedup SOLO dopo aver mostrato le
// notifiche (§8.3: lo stato dedup lo scrive solo questo giro).
// Onestà: sessione assente o letture fallite → nessuna notifica e
// nessuna scrittura di stato (il giro successivo riprova); la baseline
// al primo avvio è silenziosa per disegno (§11).

class NotifWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val store = NotifStore(context)
        val controller = CaricamentoController(SessioneStore(context))
        val now = System.currentTimeMillis()
        val dati = controller.carica(now)
        // Senza fonti leggibili non si notifica e non si tocca lo stato.
        if (dati.serveAccesso || dati.manifesto == null || dati.presidi == null) {
            return Result.success()
        }

        val manifesto = dati.manifesto ?: return Result.success()
        val offerte = manifesto.apps
            .filter { CoreLogic.offertaValida(it.latest) }
            .associate { it.packageName to it.latest!!.versionCode }
        val allarme = dati.guardiaInAllarme ?: false

        var stato = store.leggi()
        if (!stato.baselineFatta) {
            // Baseline silenziosa (§11): lo stato corrente diventa «già
            // noto» e non parte nessuna notifica retroattiva.
            stato = NotifLogic.baseline(offerte, allarme)
            store.salva(stato)
            return Result.success()
        }

        // Tipo 1 — Aggiornamenti disponibili.
        val installati = offerte.keys.associateWith { versioneInstallata(it) }
        val daNotificare = NotifLogic.aggiornamentiDaNotificare(offerte, installati, stato)
        if (daNotificare.isNotEmpty()) {
            val nomi = manifesto.apps
                .filter { it.packageName in daNotificare }
                .joinToString(", ") { it.displayName }
            mostra(
                context,
                CANALE_AGGIORNAMENTI,
                ID_AGGIORNAMENTI,
                "Aggiornamenti disponibili",
                "$nomi: nuova versione disponibile",
                MainActivity.EXTRA_SEZIONE_AGGIORNAMENTI,
            )
            stato = stato.copy(
                ultimoNotificatoVc = stato.ultimoNotificatoVc +
                    daNotificare.associateWith { offerte.getValue(it) },
            )
        }

        // Tipo 2 — Allarme Remote collassato / rientro simmetrico (§11).
        when (
            NotifLogic.decisioneAllarme(
                allarmeInCorso = allarme,
                cambioStatoAtMs = dati.guardiaCambiatoAtMs,
                stato = stato,
                nowMs = now,
            )
        ) {
            NotifLogic.DecisioneAllarme.NOTIFICA_ALLARME -> {
                mostra(
                    context,
                    CANALE_ALLARMI,
                    ID_ALLARME,
                    "Guardia Remote in allarme",
                    "Remote non raggiungibile: apri Presidi per il dettaglio",
                    MainActivity.EXTRA_SEZIONE_PRESIDI,
                )
                stato = stato.copy(
                    allarmeNotificato = true,
                    ultimoCambioAllarmeNotificatoMs = dati.guardiaCambiatoAtMs,
                )
            }
            NotifLogic.DecisioneAllarme.NOTIFICA_RIENTRO -> {
                mostra(
                    context,
                    CANALE_ALLARMI,
                    ID_ALLARME,
                    "Guardia Remote rientrata",
                    "Remote di nuovo raggiungibile",
                    MainActivity.EXTRA_SEZIONE_PRESIDI,
                )
                stato = stato.copy(
                    allarmeNotificato = false,
                    ultimoCambioAllarmeNotificatoMs = dati.guardiaCambiatoAtMs
                        ?: stato.ultimoCambioAllarmeNotificatoMs,
                )
            }
            NotifLogic.DecisioneAllarme.NIENTE -> Unit
        }

        store.salva(stato)
        return Result.success()
    }

    /** versionCode installato del pacchetto; 0 se non installato/leggibile. */
    private fun versioneInstallata(packageName: String): Long =
        try {
            @Suppress("DEPRECATION")
            applicationContext.packageManager
                .getPackageInfo(packageName, 0).longVersionCode
        } catch (e: PackageManager.NameNotFoundException) {
            0L
        }

    private fun mostra(
        context: Context,
        canale: String,
        id: Int,
        titolo: String,
        testo: String,
        sezioneExtra: String,
    ) {
        val manager = context.getSystemService(NotificationManager::class.java)
        creaCanali(manager)
        // Deep link alla sezione giusta (§11): l'extra viene consumato
        // da MainActivity/YoghiApp (passo (d) del lotto, giro 13:36).
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_SEZIONE, sezioneExtra)
        }
        val pending = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notifica = NotificationCompat.Builder(context, canale)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(titolo)
            .setContentText(testo)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        manager.notify(id, notifica)
    }

    companion object {
        const val CANALE_AGGIORNAMENTI = "yoghi_aggiornamenti"
        const val CANALE_ALLARMI = "yoghi_allarmi"
        private const val ID_AGGIORNAMENTI = 4101
        private const val ID_ALLARME = 4102
        private const val NOME_LAVORO = "yoghi_giro_notifiche"

        /** Canali Android separati per tipo (§11); creazione idempotente. */
        fun creaCanali(manager: NotificationManager) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CANALE_AGGIORNAMENTI,
                    "Aggiornamenti disponibili",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CANALE_ALLARMI,
                    "Allarme Remote",
                    NotificationManager.IMPORTANCE_HIGH,
                ),
            )
        }

        /**
         * Arma il giro periodico ~15 min con vincolo rete. KEEP: chiamate
         * ripetute (avvio app) non spostano né duplicano il giro.
         */
        fun arma(context: Context) {
            val vincoli = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val richiesta = PeriodicWorkRequestBuilder<NotifWorker>(15, TimeUnit.MINUTES)
                .setConstraints(vincoli)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    NOME_LAVORO,
                    ExistingPeriodicWorkPolicy.KEEP,
                    richiesta,
                )
        }
    }
}
