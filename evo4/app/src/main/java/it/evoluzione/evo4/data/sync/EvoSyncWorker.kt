package it.evoluzione.evo4.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import it.evoluzione.evo4.BuildConfig
import it.evoluzione.evo4.data.local.room.EvoDatabaseFactory
import it.evoluzione.evo4.data.remote.AppRemoteConfig
import it.evoluzione.evo4.data.remote.RemoteSourceFactory
import it.evoluzione.evo4.data.remote.UrlConnectionHttpGet
import it.evoluzione.evo4.data.repository.EvoRepository
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Sync periodica in background (WorkManager), politica in [SyncSchedule]
 * (pura, verificata su host). Stesso cablaggio di MainActivity: database
 * Room canonico e sorgente remota da chiave build-time.
 *
 * Esiti onesti (SyncSchedule.outcomeFor):
 * - sorgente NON collegata (nessuna chiave): Result.success() da giro
 *   SALTATO — nessun download, nessun retry inutile, watermark fermo;
 *   la UI continua a dichiarare «Sync non eseguita» finche' il riepilogo
 *   manuale/remoto non dice altro.
 * - giro completato (anche replay tutto skipped): Result.success().
 * - eccezione dal trasporto: Result.retry() con backoff WorkManager.
 */
class EvoSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val db = EvoDatabaseFactory.create(applicationContext)
        // Lotto 558: anche il worker legge con la sessione Neon
        // (ensurer condiviso sullo store «evo4_auth»): prima la
        // config era dalla sola chiave build-time, senza sessione —
        // su Neon nessuna lettura riusciva mai in background.
        val authPrefs = it.evoluzione.evo4.data.security.SecurePrefs.encrypted(applicationContext, "evo4_auth")
        val authClient = it.evoluzione.evo4.data.remote.NeonAuthHttpClient()
        val sessionEnsurer = it.evoluzione.evo4.data.remote.SessionEnsurer(
            readRaw = { authPrefs.getString("session", null) },
            writeRaw = { raw -> authPrefs.edit().putString("session", raw).apply() },
            clearRaw = { authPrefs.edit().remove("session").apply() },
            refreshFn = { session, now -> authClient.refreshSession(session, now) },
            apiKey = BuildConfig.SUPABASE_API_KEY,
        )
        val repository = EvoRepository(
            dailyDao = db.dailyValueDao(),
            foodDao = db.foodDao(),
            syncStateDao = db.syncStateDao(),
            remote = it.evoluzione.evo4.data.remote.SessionRemoteDataSource(
                configProvider = { sessionEnsurer.ensuredConfig(System.currentTimeMillis()) },
                peekProvider = { sessionEnsurer.peekConfig(System.currentTimeMillis()) },
                httpFactory = { UrlConnectionHttpGet() },
            ),
            workoutDao = db.workoutDao(),
        )
        if (!repository.isRemoteConnected()) {
            return when (SyncSchedule.outcomeFor(remoteConnected = false, failed = false)) {
                PeriodicOutcome.SKIPPED_NOT_CONNECTED -> Result.success()
                else -> Result.success()
            }
        }
        return try {
            repository.syncRecent(LocalDate.now().toString(), SyncSchedule.WINDOW_DAYS)
            when (SyncSchedule.outcomeFor(remoteConnected = true, failed = false)) {
                PeriodicOutcome.SUCCESS -> Result.success()
                else -> Result.success()
            }
        } catch (e: Exception) {
            when (SyncSchedule.outcomeFor(remoteConnected = true, failed = true)) {
                PeriodicOutcome.RETRY -> Result.retry()
                else -> Result.failure()
            }
        }
    }
}

/** Programmazione del lavoro periodico: unica, KEEP (riavvii dell'app non lo duplicano ne' lo spostano). */
object EvoSyncScheduler {
    fun schedule(context: Context) {
        check(SyncSchedule.isValid()) { "Politica sync periodica non valida" }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (SyncSchedule.REQUIRES_NETWORK) NetworkType.CONNECTED else NetworkType.NOT_REQUIRED)
            .build()
        val request = PeriodicWorkRequestBuilder<EvoSyncWorker>(
            SyncSchedule.INTERVAL_HOURS, TimeUnit.HOURS,
            SyncSchedule.FLEX_HOURS, TimeUnit.HOURS,
        )
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, SyncSchedule.BACKOFF_MINUTES, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(SyncSchedule.WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
