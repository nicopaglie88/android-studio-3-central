package it.yoghi.control.core

// L-NOTIF (passi c–e, logica pura) · Decisioni di notifica YOGHI
// (SPECIFICHE-v1.md §11, verdetto chat 7 §8 integrato il 2026-12-30 12:47).
// Solo logiche pure e testabili: niente Android, niente WorkManager, niente
// NotificationManager — quelli vivono nel Worker/app (passi a–b–d del lotto).
//
// Stato dedup = classe DERIVABILE (§0-bis): la copia locale è solo cache
// della derivazione dai fatti lato canale. Baseline silenziosa al primo
// avvio: stato assente -> si registra lo stato corrente come già noto e
// NON si notifica nulla; le notifiche partono dal primo cambio successivo.

/** Cache locale dello stato dedup notifiche (derivabile, §11). */
data class StatoNotif(
    /** true dopo la baseline silenziosa del primo avvio. */
    val baselineFatta: Boolean = false,
    /** packageName -> versionCode più alto già notificato. */
    val ultimoNotificatoVc: Map<String, Long> = emptyMap(),
    /** true se l'allarme guardia attualmente in corso è già stato notificato. */
    val allarmeNotificato: Boolean = false,
    /** Timestamp (epoch ms) dell'ultimo cambio stato guardia già notificato. */
    val ultimoCambioAllarmeNotificatoMs: Long? = null,
)

object NotifLogic {

    /** Soglia di recenza dell'allarme: un cambio più vecchio non si notifica (§11). */
    const val RECENZA_ALLARME_MS: Long = 24L * 60L * 60L * 1000L

    /**
     * Baseline silenziosa: dal primo stato osservato costruisce lo StatoNotif
     * "già noto" senza notificare nulla. [vcOfferti] = versionCode official
     * più alti del manifesto per pacchetto; [allarmeInCorso] = guardia in
     * allarme alla prima osservazione.
     */
    fun baseline(vcOfferti: Map<String, Long>, allarmeInCorso: Boolean): StatoNotif =
        StatoNotif(
            baselineFatta = true,
            ultimoNotificatoVc = vcOfferti,
            allarmeNotificato = allarmeInCorso,
            ultimoCambioAllarmeNotificatoMs = null,
        )

    /**
     * Tipo 1 — Aggiornamenti: pacchetti da notificare.
     * Notifica solo se manifesto.versionCode > installato E > ultimo notificato
     * (§11). Senza baseline (primo avvio) non si notifica mai: il chiamante
     * deve prima registrare [baseline].
     */
    fun aggiornamentiDaNotificare(
        offerte: Map<String, Long>,
        installati: Map<String, Long>,
        stato: StatoNotif,
    ): List<String> {
        if (!stato.baselineFatta) return emptyList()
        return offerte.entries.mapNotNull { (pkg, vc) ->
            val installato = installati[pkg] ?: 0L
            val giaNotificato = stato.ultimoNotificatoVc[pkg] ?: 0L
            if (vc > installato && vc > giaNotificato) pkg else null
        }.sorted()
    }

    /** Esito possibile del giro allarme guardia. */
    enum class DecisioneAllarme { NIENTE, NOTIFICA_ALLARME, NOTIFICA_RIENTRO }

    /**
     * Tipo 2 — Allarme Remote collassato (§11).
     * DIPENDENZA DATI: verificata mancante al giro 13:11 (2026-12-30),
     * poi RISOLTA da chat 2 alle 13:14 — GET /presidi espone
     * `canali.remote_guardia.cambiato_at` (Worker ab46eb66, persistito in
     * canale_progress id −7). Finché [cambioStatoAtMs] è null (campo
     * assente/illeggibile) questa funzione restituisce sempre NIENTE:
     * niente notifiche d'allarme inventate su un ancoraggio che non c'è.
     *
     * A campo presente: notifica solo un cambio posteriore all'ultimo
     * notificato e recente (<24 h); rientro notificato SOLO se l'allarme
     * era stato notificato (simmetria §11).
     */
    fun decisioneAllarme(
        allarmeInCorso: Boolean,
        cambioStatoAtMs: Long?,
        stato: StatoNotif,
        nowMs: Long,
    ): DecisioneAllarme {
        if (!stato.baselineFatta) return DecisioneAllarme.NIENTE
        if (allarmeInCorso) {
            val cambio = cambioStatoAtMs ?: return DecisioneAllarme.NIENTE
            val giaNotificato = stato.ultimoCambioAllarmeNotificatoMs
            if (giaNotificato != null && cambio <= giaNotificato) return DecisioneAllarme.NIENTE
            if (nowMs - cambio > RECENZA_ALLARME_MS) return DecisioneAllarme.NIENTE
            if (stato.allarmeNotificato && giaNotificato == cambio) return DecisioneAllarme.NIENTE
            return DecisioneAllarme.NOTIFICA_ALLARME
        }
        // Rientro: simmetrico, solo se l'allarme era stato notificato.
        return if (stato.allarmeNotificato) DecisioneAllarme.NOTIFICA_RIENTRO
        else DecisioneAllarme.NIENTE
    }
}
