package it.yoghi.control.core

import android.content.Context
import org.json.JSONObject

// L1 · Custodia locale della sessione YOGHI (passo giro 10:47).
// YOGHI ha la PROPRIA sessione (sandbox per-app: non legge quella di EVO).
// Cosa si salva: JWT + cookie di sessione firmato + email dell'account,
// nelle SharedPreferences PRIVATE dell'app (MODE_PRIVATE, inaccessibili ad
// altre app su un dispositivo non compromesso).
// Limite dichiarato: non è cifratura a riposo dedicata (nessuna dipendenza
// EncryptedSharedPreferences nel progetto); la protezione è la sandbox
// Android. Il JWT NON va mai in log, testi di UI o export sviluppatore.
// Logica di stato pura separata dallo storage, come il resto del core.

/** Sessione salvata localmente. I valori sensibili non finiscono mai in UI/log. */
data class SessioneSalvata(
    val jwt: String,
    val cookieSessione: String?,
    val email: String,
    val salvataEpochMs: Long,
)

enum class StatoSessione {
    /** Nessuna sessione salvata: serve la schermata di accesso. */
    ASSENTE,

    /** JWT leggibile e non scaduto a orologio: si può chiamare il Worker. */
    VALIDA,

    /** JWT presente ma scaduto: serve un rinnovo (token dal cookie o nuovo accesso). */
    SCADUTA,

    /** Dati salvati non leggibili/coerenti: mai presunti validi, serve nuovo accesso. */
    ILLEGGIBILE,
}

object SessioneLogic {

    /** Stato onesto della sessione a [nowEpochMs], senza chiamate di rete. */
    fun stato(sessione: SessioneSalvata?, nowEpochMs: Long): StatoSessione {
        if (sessione == null) return StatoSessione.ASSENTE
        if (sessione.jwt.isBlank() || sessione.email.isBlank()) return StatoSessione.ILLEGGIBILE
        val exp = WorkerClient.jwtScadenzaEpochMs(sessione.jwt) ?: return StatoSessione.ILLEGGIBILE
        return if (nowEpochMs < exp) StatoSessione.VALIDA else StatoSessione.SCADUTA
    }

    /** Il cookie salvato può tentare un rinnovo JWT senza nuovo accesso. */
    fun rinnovoPossibile(sessione: SessioneSalvata?): Boolean =
        !sessione?.cookieSessione.isNullOrBlank()

    /** Serializzazione difensiva per lo storage (mai verso UI o export). */
    fun serializza(sessione: SessioneSalvata): String =
        JSONObject()
            .put("jwt", sessione.jwt)
            .put("cookie", sessione.cookieSessione ?: JSONObject.NULL)
            .put("email", sessione.email)
            .put("salvata", sessione.salvataEpochMs)
            .toString()

    /** Lettura difensiva: qualsiasi incoerenza → null (sessione assente). */
    fun deserializza(raw: String?): SessioneSalvata? {
        if (raw.isNullOrBlank()) return null
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val jwt = o.optString("jwt").trim()
        val email = o.optString("email").trim()
        if (jwt.isEmpty() || email.isEmpty()) return null
        val cookie = if (o.isNull("cookie")) null else o.optString("cookie").trim().takeIf { it.isNotEmpty() }
        return SessioneSalvata(jwt, cookie, email, o.optLong("salvata", 0L))
    }
}

/** Storage Android: SharedPreferences private dell'app, una sola voce. */
class SessioneStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(NOME_FILE, Context.MODE_PRIVATE)

    fun leggi(): SessioneSalvata? = SessioneLogic.deserializza(prefs.getString(CHIAVE, null))

    fun salva(sessione: SessioneSalvata) {
        prefs.edit().putString(CHIAVE, SessioneLogic.serializza(sessione)).apply()
    }

    fun cancella() {
        prefs.edit().remove(CHIAVE).apply()
    }

    private companion object {
        const val NOME_FILE = "yoghi_sessione"
        const val CHIAVE = "sessione_v1"
    }
}
