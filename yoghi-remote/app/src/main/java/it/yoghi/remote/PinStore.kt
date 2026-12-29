package it.yoghi.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Custodia dei segreti di sblocco (Remote 3.0 PIN, Remote 3.1 SEGNO).
 *
 * Principi vincolanti:
 * - PIN e segno vivono SOLO sul telefono: Nicola li inserisce dentro l'app
 *   (PIN digitato, segno disegnato due volte sulla griglia 3x3) e vengono
 *   usati localmente da unlock_attempt; il comando remoto non li contiene;
 * - conservazione cifrata con chiave AES-GCM generata e custodita
 *   nell'Android Keystore (equivalente di EncryptedSharedPreferences, senza
 *   dipendenze aggiuntive): nelle SharedPreferences finisce solo il
 *   cifrato Base64(IV + ciphertext);
 * - i segreti non vengono MAI scritti in log, status, esiti dei comandi
 *   o rete (negli esiti viaggia solo il booleano "configurato");
 * - getPin restituisce un CharArray e getPattern un IntArray che il
 *   chiamante azzera dopo l'uso;
 * - la chiave Keystore e' condivisa tra PIN e segno: cancellarne uno NON
 *   deve distruggere la chiave se l'altro e' ancora configurato.
 */
object PinStore {
    private const val FILE = "yoghi_remote_secure"
    private const val KEY_PIN_CIPHER = "pin_cipher"
    private const val KEY_PATTERN_CIPHER = "pattern_cipher"
    private const val KEYSTORE_ALIAS = "yoghi_remote_pin"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // --- cifratura generica (stesso negozio per PIN e segno) ---

    private fun encryptToPrefs(ctx: Context, prefKey: String, plainText: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val plain = plainText.toByteArray(Charsets.UTF_8)
        try {
            val encrypted = cipher.doFinal(plain)
            val blob = ByteArray(cipher.iv.size + encrypted.size)
            System.arraycopy(cipher.iv, 0, blob, 0, cipher.iv.size)
            System.arraycopy(encrypted, 0, blob, cipher.iv.size, encrypted.size)
            prefs(ctx).edit()
                .putString(prefKey, Base64.encodeToString(blob, Base64.NO_WRAP))
                .apply()
        } finally {
            plain.fill(0)
        }
    }

    private fun decryptFromPrefs(ctx: Context, prefKey: String): String? {
        val stored = prefs(ctx).getString(prefKey, null) ?: return null
        return try {
            val blob = Base64.decode(stored, Base64.NO_WRAP)
            val iv = blob.copyOfRange(0, 12)
            val encrypted = blob.copyOfRange(12, blob.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = cipher.doFinal(encrypted)
            val text = String(plain, Charsets.UTF_8)
            plain.fill(0)
            text
        } catch (t: Throwable) {
            // chiave persa (es. ripristino): il segreto va reinserito da Nicola
            null
        }
    }

    private fun clearCipher(ctx: Context, prefKey: String, otherPrefKey: String) {
        prefs(ctx).edit().remove(prefKey).apply()
        // La chiave serve ancora all'altro segreto, se configurato.
        if (prefs(ctx).getString(otherPrefKey, null).isNullOrEmpty()) {
            try {
                val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                if (ks.containsAlias(KEYSTORE_ALIAS)) ks.deleteEntry(KEYSTORE_ALIAS)
            } catch (t: Throwable) {
                // rimozione best-effort: il cifrato e' gia' stato cancellato
            }
        }
    }

    // --- PIN numerico (Remote 3.0) ---

    fun hasPin(ctx: Context): Boolean =
        !prefs(ctx).getString(KEY_PIN_CIPHER, null).isNullOrEmpty()

    fun setPin(ctx: Context, pin: CharArray) {
        encryptToPrefs(ctx, KEY_PIN_CIPHER, String(pin))
    }

    /** PIN decifrato, o null se non configurato/decifrazione impossibile. */
    fun getPin(ctx: Context): CharArray? =
        decryptFromPrefs(ctx, KEY_PIN_CIPHER)?.toCharArray()

    /** Rimozione definitiva del PIN dal telefono. */
    fun clear(ctx: Context) = clearCipher(ctx, KEY_PIN_CIPHER, KEY_PATTERN_CIPHER)

    // --- Segno 3x3 (Remote 3.1): sequenza di indici punto 0..8, riga per riga ---

    fun hasPattern(ctx: Context): Boolean =
        !prefs(ctx).getString(KEY_PATTERN_CIPHER, null).isNullOrEmpty()

    fun setPattern(ctx: Context, sequence: IntArray) {
        encryptToPrefs(ctx, KEY_PATTERN_CIPHER, sequence.joinToString(","))
    }

    /** Sequenza del segno decifrata, o null se non configurata/illeggibile. */
    fun getPattern(ctx: Context): IntArray? {
        val text = decryptFromPrefs(ctx, KEY_PATTERN_CIPHER) ?: return null
        return try {
            val parts = text.split(",").filter { it.isNotEmpty() }
            if (parts.isEmpty()) null
            else {
                val seq = IntArray(parts.size) { parts[it].toInt() }
                if (seq.all { it in 0..8 } && seq.distinct().size == seq.size) seq else null
            }
        } catch (t: Throwable) {
            null
        }
    }

    /** Rimozione definitiva del segno dal telefono. */
    fun clearPattern(ctx: Context) = clearCipher(ctx, KEY_PATTERN_CIPHER, KEY_PIN_CIPHER)

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }
}
