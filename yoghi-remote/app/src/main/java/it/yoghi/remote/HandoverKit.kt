package it.yoghi.remote

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Passaggio di consegne per la ROTAZIONE DELLA CHIAVE DI FIRMA
 * (Remote 3.26, 2026-12-30): la nuova firma non puo' aggiornare la
 * vecchia, quindi l'app nuova chiave nasce vuota. Questo kit sposta
 * codice di collegamento e impostazioni dalla vecchia installazione
 * alla nuova SENZA passare da chat, relay o VM:
 *
 * - esporta: legge Prefs, genera un codice una tantum a 6 cifre,
 *   cifra il pacchetto con AES-GCM (chiave da PBKDF2, 600.000 giri)
 *   e lo scrive in Download come «yoghi-remote-passaggio.json»;
 *   il codice resta SOLO a video sul telefono di Nicola.
 * - importa: Nicola sceglie il file e digita le 6 cifre nella nuova
 *   app; il pacchetto viene decifrato, applicato e poi cancellato.
 *
 * Il segno e il PIN NON sono nel pacchetto: sono cifrati col
 * Keystore dell'installazione e muoiono con la disinstallazione —
 * Nicola li reimposta nella sessione guidata (piano di rotazione).
 */
object HandoverKit {

    const val FILE_NAME = "yoghi-remote-passaggio.json"
    private const val PBKDF2_ITERATIONS = 600_000

    /** Dati da trasferire: configurazione relay + interruttori. */
    private fun payload(ctx: Context): JSONObject = JSONObject()
        .put("relay_url", Prefs.relayUrl(ctx))
        .put("relay_secret", Prefs.secret(ctx))
        .put("remote_enabled", Prefs.isEnabled(ctx))
        .put("night_mode", Prefs.isNightMode(ctx))
        .put("battery_saver", Prefs.isBatterySaver(ctx))
        .put("tap_block_enabled", Prefs.isTapBlockEnabled(ctx))
        .put("dark_screen_enabled", Prefs.isDarkScreenEnabled(ctx))
        .put("battery_timeout_min", Prefs.batteryTimeoutMin(ctx))

    private fun applyPayload(ctx: Context, p: JSONObject) {
        Prefs.save(ctx, p.optString("relay_url", Prefs.DEFAULT_URL), p.optString("relay_secret", ""))
        Prefs.setEnabled(ctx, p.optBoolean("remote_enabled", true))
        Prefs.setNightMode(ctx, p.optBoolean("night_mode", false))
        Prefs.setBatterySaver(ctx, p.optBoolean("battery_saver", true))
        Prefs.setTapBlockEnabled(ctx, p.optBoolean("tap_block_enabled", true))
        Prefs.setDarkScreenEnabled(ctx, p.optBoolean("dark_screen_enabled", true))
        Prefs.setBatteryTimeoutMin(ctx, p.optInt("battery_timeout_min", Prefs.DEFAULT_BATTERY_TIMEOUT_MIN))
    }

    private fun deriveKey(code: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(code.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    /**
     * Esporta il pacchetto cifrato in Download.
     * Ritorna il codice a 6 cifre da mostrare a Nicola (solo a video).
     */
    fun exportPackage(ctx: Context): String {
        val rnd = SecureRandom()
        val code = String.format("%06d", rnd.nextInt(1_000_000))
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(code, salt), GCMParameterSpec(128, iv))
        val sealed = cipher.doFinal(payload(ctx).toString().toByteArray(Charsets.UTF_8))
        val fileJson = JSONObject()
            .put("v", 1)
            .put("salt", Base64.getEncoder().encodeToString(salt))
            .put("iv", Base64.getEncoder().encodeToString(iv))
            .put("data", Base64.getEncoder().encodeToString(sealed))
            .toString()
        writeToDownloads(ctx, fileJson)
        Prefs.logEvent(ctx, "passaggio chiave: pacchetto esportato in Download")
        return code
    }

    private fun writeToDownloads(ctx: Context, content: String) {
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = ctx.contentResolver
            // Rimuove un pacchetto precedente con lo stesso nome.
            try {
                resolver.delete(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
                    arrayOf(FILE_NAME)
                )
            } catch (t: Throwable) { /* best-effort */ }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, FILE_NAME)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Download non scrivibile")
            resolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                ?: throw IllegalStateException("Download non scrivibile")
        } else {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            File(dir, FILE_NAME).writeText(content, Charsets.UTF_8)
        }
    }

    /**
     * Importa il pacchetto scelto da Nicola con le 6 cifre.
     * True se decifrato e applicato; il file viene cancellato a riuscita.
     */
    fun importPackage(ctx: Context, uri: Uri, code: String): Boolean {
        val raw = ctx.contentResolver.openInputStream(uri)?.use {
            it.readBytes().toString(Charsets.UTF_8)
        } ?: return false
        return try {
            val fileJson = JSONObject(raw)
            val salt = Base64.getDecoder().decode(fileJson.getString("salt"))
            val iv = Base64.getDecoder().decode(fileJson.getString("iv"))
            val sealed = Base64.getDecoder().decode(fileJson.getString("data"))
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(code.trim(), salt), GCMParameterSpec(128, iv))
            val plain = cipher.doFinal(sealed).toString(Charsets.UTF_8)
            applyPayload(ctx, JSONObject(plain))
            Prefs.logEvent(ctx, "passaggio chiave: pacchetto importato e applicato")
            try { ctx.contentResolver.delete(uri, null, null) } catch (t: Throwable) { /* best-effort */ }
            true
        } catch (t: Throwable) {
            false
        }
    }
}
