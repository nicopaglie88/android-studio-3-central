package it.yoghi.remote

import android.content.Context

/** Configurazione locale dell'app: URL del relay e segreto condiviso. */
object Prefs {
    private const val FILE = "yoghi_remote_prefs"
    private const val KEY_URL = "relay_url"
    private const val KEY_SECRET = "relay_secret"
    private const val KEY_STATUS = "status"

    const val DEFAULT_URL = "https://yoghi-remote-relay.nicopaglie.workers.dev"

    fun relayUrl(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_URL, DEFAULT_URL) ?: DEFAULT_URL

    fun secret(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_SECRET, "") ?: ""

    fun save(ctx: Context, url: String, secret: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY_URL, url.trim().trimEnd('/'))
            .putString(KEY_SECRET, secret.trim())
            .apply()
    }

    fun setStatus(ctx: Context, status: String) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_STATUS, status).apply()
    }

    fun status(ctx: Context): String =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_STATUS, "Mai avviato") ?: "Mai avviato"
}
