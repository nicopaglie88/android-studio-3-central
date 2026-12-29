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
 * Custodia del PIN di sblocco (Remote 3.0, sonda PIN — SPEC-SONDA-PIN.md).
 *
 * Principi vincolanti:
 * - il PIN vive SOLO sul telefono: viene digitato da Nicola dentro l'app e
 *   usato localmente da unlock_attempt; il comando remoto non lo contiene;
 * - conservazione cifrata con chiave AES-GCM generata e custodita
 *   nell'Android Keystore (equivalente di EncryptedSharedPreferences, senza
 *   dipendenze aggiuntive): nelle SharedPreferences finisce solo il
 *   cifrato Base64(IV + ciphertext);
 * - il PIN non viene MAI scritto in log, status, esiti dei comandi o rete;
 * - getPin restituisce un CharArray che il chiamante azzera dopo l'uso.
 */
object PinStore {
    private const val FILE = "yoghi_remote_secure"
    private const val KEY_PIN_CIPHER = "pin_cipher"
    private const val KEYSTORE_ALIAS = "yoghi_remote_pin"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun hasPin(ctx: Context): Boolean =
        !prefs(ctx).getString(KEY_PIN_CIPHER, null).isNullOrEmpty()

    fun setPin(ctx: Context, pin: CharArray) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val plain = String(pin).toByteArray(Charsets.UTF_8)
        try {
            val encrypted = cipher.doFinal(plain)
            val blob = ByteArray(cipher.iv.size + encrypted.size)
            System.arraycopy(cipher.iv, 0, blob, 0, cipher.iv.size)
            System.arraycopy(encrypted, 0, blob, cipher.iv.size, encrypted.size)
            prefs(ctx).edit()
                .putString(KEY_PIN_CIPHER, Base64.encodeToString(blob, Base64.NO_WRAP))
                .apply()
        } finally {
            plain.fill(0)
        }
    }

    /** PIN decifrato, o null se non configurato/decifrazione impossibile. */
    fun getPin(ctx: Context): CharArray? {
        val stored = prefs(ctx).getString(KEY_PIN_CIPHER, null) ?: return null
        return try {
            val blob = Base64.decode(stored, Base64.NO_WRAP)
            val iv = blob.copyOfRange(0, 12)
            val encrypted = blob.copyOfRange(12, blob.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val plain = cipher.doFinal(encrypted)
            val chars = String(plain, Charsets.UTF_8).toCharArray()
            plain.fill(0)
            chars
        } catch (t: Throwable) {
            // chiave persa (es. ripristino): il PIN va reinserito da Nicola
            null
        }
    }

    /** Rimozione definitiva del PIN dal telefono. */
    fun clear(ctx: Context) {
        prefs(ctx).edit().remove(KEY_PIN_CIPHER).apply()
        try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (ks.containsAlias(KEYSTORE_ALIAS)) ks.deleteEntry(KEYSTORE_ALIAS)
        } catch (t: Throwable) {
            // rimozione best-effort: il cifrato e' gia' stato cancellato
        }
    }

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
