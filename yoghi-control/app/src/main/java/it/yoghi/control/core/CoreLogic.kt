package it.yoghi.control.core

// L1 · Core — logiche PURE (niente Android, niente rete): verificabili con check host.
// Soglie: SPECIFICHE-v1.md §2 (cache/aggiornamenti) e §3 (presidi).

object CoreLogic {

    const val GIORNO_MS: Long = 86_400_000L
    const val CACHE_MAX_ETA_MS: Long = 24 * 3_600_000L // oltre 24 h la cache non dichiara «aggiornato»

    /** Stato di una riga Aggiornamenti, derivato solo da versioni confrontate. */
    enum class StatoAggiornamento {
        AGGIORNATO,            // installata == ultima published
        DISPONIBILE,           // installata < ultima published → pulsante Aggiorna
        NON_INSTALLATA,        // app assente sul dispositivo (stato distinto, mai errore)
        PIU_RECENTE_DEL_CANALE // installata > ultima published: mai downgrade
    }

    fun statoAggiornamento(installataVersionCode: Long?, latest: BuildInfo?): StatoAggiornamento {
        if (installataVersionCode == null) return StatoAggiornamento.NON_INSTALLATA
        if (latest == null) return StatoAggiornamento.AGGIORNATO
        return when {
            installataVersionCode < latest.versionCode -> StatoAggiornamento.DISPONIBILE
            installataVersionCode > latest.versionCode -> StatoAggiornamento.PIU_RECENTE_DEL_CANALE
            else -> StatoAggiornamento.AGGIORNATO
        }
    }

    /** Solo build official sono offerte; le candidate restano distinte (SPECIFICHE §2). */
    fun offertaValida(build: BuildInfo?): Boolean =
        build != null && build.state == "official" && build.sha256.isNotBlank() && build.url.startsWith("https://")

    /** La cache può dichiarare «aggiornato» solo se fresca (≤24 h) — altrimenti «non verificabile». */
    fun cachePuoDichiarareAggiornato(manifestoAtEpochMs: Long, nowEpochMs: Long): Boolean =
        nowEpochMs - manifestoAtEpochMs in 0..CACHE_MAX_ETA_MS

    // ---- Presidi: fasce da soglie (SPECIFICHE §3) ----

    /** Scadenze a giorni (Neon, SonarCloud): >7 verde / 3–7 ambra / <3 o scaduta rosso. */
    fun fasciaScadenzaGiorni(scadenzaAtEpochMs: Long, nowEpochMs: Long): Fascia {
        val giorni = (scadenzaAtEpochMs - nowEpochMs).toDouble() / GIORNO_MS
        return when {
            giorni < 3.0 -> Fascia.ROSSO
            giorni <= 7.0 -> Fascia.AMBRA
            else -> Fascia.VERDE
        }
    }

    /** Stato vivo a ore (Worker, ponte Zepp): <3 h verde / <8 h ambra / ≥8 h rosso. */
    fun fasciaEtaOre(etaSecondi: Long): Fascia = when {
        etaSecondi < 3 * 3600 -> Fascia.VERDE
        etaSecondi < 8 * 3600 -> Fascia.AMBRA
        else -> Fascia.ROSSO
    }

    /** Guardia Remote: <15 min verde / 15–60 ambra / >60 o mai rosso; fonte giù = GRIGIO. */
    fun fasciaGuardiaRemote(etaSecondi: Long?, fonteNonRaggiungibile: Boolean): Fascia {
        if (fonteNonRaggiungibile) return Fascia.GRIGIO
        if (etaSecondi == null) return Fascia.ROSSO // mai contattato
        return when {
            etaSecondi < 15 * 60 -> Fascia.VERDE
            etaSecondi <= 60 * 60 -> Fascia.AMBRA
            else -> Fascia.ROSSO
        }
    }

    /** Monotonia versioni: un'offerta è accettabile solo se strettamente più nuova dell'installata. */
    fun installazioneSensata(installataVersionCode: Long, offertaVersionCode: Long): Boolean =
        offertaVersionCode > installataVersionCode
}
