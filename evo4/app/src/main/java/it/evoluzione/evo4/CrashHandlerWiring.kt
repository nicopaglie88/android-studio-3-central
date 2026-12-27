package it.evoluzione.evo4

import android.content.Context

/**
 * Lotto 752 (E30-a): cablaggio del registro dell'ultimo crash,
 * estratto da MainActivity a comportamento invariato.
 *
 * Passo 406: un gestore di default che CONSERVA (commit sincrono)
 * tipo/messaggio/thread/istante dell'eccezione non catturata nelle
 * prefs Diagnostica e poi delega al gestore precedente: un nuovo
 * crash lascia il dato del guasto leggibile in Diagnostica al
 * riavvio, invece di sparire senza traccia (guasto provato sul
 * campo il 2026-12-23: chiusura istantanea senza errori).
 */
object CrashHandlerWiring {

    fun install(context: Context) {
        val crashPrefs = context.getSharedPreferences("evo4_diagnostica", Context.MODE_PRIVATE)
        val previousCrashHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val record = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard.crashRecord(
                    throwable, thread.name, System.currentTimeMillis())
                crashPrefs.edit().putString(
                    "last_crash",
                    it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard.serializeCrashRecord(record),
                ).commit()
            } catch (_: Exception) {
                // Il registro non deve mai impedire la chiusura gestita.
            }
            if (previousCrashHandler != null) {
                previousCrashHandler.uncaughtException(thread, throwable)
            } else {
                throw throwable
            }
        }
    }
}
