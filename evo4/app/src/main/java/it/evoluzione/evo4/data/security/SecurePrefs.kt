package it.evoluzione.evo4.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Archiviazione cifrata per i dati sensibili dell'app (A2, lotto 688,
 * verifica totale E37): sessione di accesso («evo4_auth») e chiave
 * Gemini («evo4_gemini») non stanno piu' in chiaro su disco.
 *
 * Uso: SecurePrefs.encrypted(context, "evo4_auth") sostituisce
 * getSharedPreferences("evo4_auth", MODE_PRIVATE) con le STESSE chiavi
 * logiche (session, api_key): il file cifrato si chiama
 * «<nome>_secure»; al primo accesso i valori del vecchio file in chiaro
 * vengono migrati nel file cifrato e il vecchio file viene svuotato.
 * Se la cifratura non e' disponibile sul dispositivo (chiave Android
 * Keystore non creabile), ripiego dichiarato al file in chiaro storico:
 * l'app resta usabile e nessun dato va perso.
 */
object SecurePrefs {

    fun encrypted(context: Context, plainName: String): SharedPreferences {
        val secureName = plainName + "_secure"
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            val secure = EncryptedSharedPreferences.create(
                context,
                secureName,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            migratePlainInto(context, plainName, secure)
            secure
        } catch (e: Exception) {
            context.getSharedPreferences(plainName, Context.MODE_PRIVATE)
        }
    }

    /** Migrazione una tantum: copia i valori in chiaro nel file cifrato
     *  (solo se il cifrato e' ancora vuoto) e svuota il file in chiaro. */
    private fun migratePlainInto(context: Context, plainName: String, secure: SharedPreferences) {
        try {
            val plain = context.getSharedPreferences(plainName, Context.MODE_PRIVATE)
            val plainAll = plain.all
            if (plainAll.isEmpty()) return
            if (secure.all.isNotEmpty()) {
                plain.edit().clear().apply()
                return
            }
            val ed = secure.edit()
            for ((key, value) in plainAll) {
                when (value) {
                    is String -> ed.putString(key, value)
                    is Boolean -> ed.putBoolean(key, value)
                    is Int -> ed.putInt(key, value)
                    is Long -> ed.putLong(key, value)
                    is Float -> ed.putFloat(key, value)
                    is Set<*> -> @Suppress("UNCHECKED_CAST") ed.putStringSet(key, value as Set<String>)
                }
            }
            if (ed.commit()) {
                plain.edit().clear().apply()
            }
        } catch (e: Exception) {
            // Migrazione fallita: il file in chiaro resta intatto (nessuna
            // perdita); SecurePrefs ripiega sul percorso in chiaro solo a
            // monte, qui si lascia lo stato com'e'.
        }
    }
}
