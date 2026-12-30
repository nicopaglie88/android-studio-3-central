package it.yoghi.control.core

import android.content.Context
import org.json.JSONObject

// L-NOTIF passo (b) · Custodia locale dello stato dedup notifiche.
// Lo stato è classe DERIVABILE (§11): questa copia è solo la cache della
// derivazione dai fatti lato canale; se si perde, il giro notifiche
// ricostruisce con la baseline silenziosa (NotifLogic.baseline) e non
// notifica nulla di retroattivo. SharedPreferences PRIVATE dell'app,
// come SessioneStore. Lo scrive SOLO il giro notifiche (Worker), mai il
// sondaggio UI (§8.3).

object NotifStoreLogic {

    /** Serializzazione difensiva dello stato dedup. */
    fun serializza(stato: StatoNotif): String {
        val vc = JSONObject()
        stato.ultimoNotificatoVc.forEach { (pkg, v) -> vc.put(pkg, v) }
        return JSONObject()
            .put("baseline", stato.baselineFatta)
            .put("vc", vc)
            .put("allarme_notificato", stato.allarmeNotificato)
            .put(
                "ultimo_cambio",
                stato.ultimoCambioAllarmeNotificatoMs ?: JSONObject.NULL,
            )
            .toString()
    }

    /** Lettura difensiva: qualsiasi incoerenza → stato vuoto (baseline da rifare). */
    fun deserializza(raw: String?): StatoNotif {
        if (raw.isNullOrBlank()) return StatoNotif()
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return StatoNotif()
        val vc = mutableMapOf<String, Long>()
        o.optJSONObject("vc")?.let { m ->
            val chiavi = m.keys()
            while (chiavi.hasNext()) {
                val k = chiavi.next()
                if (m.has(k) && !m.isNull(k)) vc[k] = m.optLong(k)
            }
        }
        val ultimoCambio =
            if (o.has("ultimo_cambio") && !o.isNull("ultimo_cambio")) o.optLong("ultimo_cambio")
            else null
        return StatoNotif(
            baselineFatta = o.optBoolean("baseline", false),
            ultimoNotificatoVc = vc,
            allarmeNotificato = o.optBoolean("allarme_notificato", false),
            ultimoCambioAllarmeNotificatoMs = ultimoCambio,
        )
    }
}

/** Storage Android: SharedPreferences private dell'app, una sola voce. */
class NotifStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(NOME_FILE, Context.MODE_PRIVATE)

    fun leggi(): StatoNotif = NotifStoreLogic.deserializza(prefs.getString(CHIAVE, null))

    fun salva(stato: StatoNotif) {
        prefs.edit().putString(CHIAVE, NotifStoreLogic.serializza(stato)).apply()
    }

    private companion object {
        const val NOME_FILE = "yoghi_notifiche"
        const val CHIAVE = "stato_notif_v1"
    }
}
