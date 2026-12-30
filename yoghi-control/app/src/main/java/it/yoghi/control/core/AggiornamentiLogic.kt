package it.yoghi.control.core

// L2 · Aggiornamenti sola lettura — logica PURA di presentazione (niente Android,
// niente rete): trasforma manifesto + versioni installate (lette dal chiamante via
// PackageManager) nelle righe e nella sintesi fissate da R1 (chat 4) e SPECIFICHE §2.
// Testi in UNA forma sola (R1): «Installata X · disponibile Y» / «Installata X · ultima X».
// Onestà dei dati: senza manifesto fresco la sezione NON dichiara «aggiornato»
// (CoreLogic.cachePuoDichiarareAggiornato); elenco di ripiego sempre dichiarato.

object AggiornamentiLogic {

    /** Riga pronta per la UI: tutto già derivato, la UI si limita a disegnare. */
    data class RigaAggiornamento(
        val packageName: String,
        val displayName: String,
        val stato: CoreLogic.StatoAggiornamento?,
        /** Testo versioni in forma unica R1; null se la fonte non è ancora leggibile. */
        val testoVersioni: String?,
        /** LED della riga/home: AMBRA se aggiornamento disponibile (nota chat 4, 09:46). */
        val fascia: Fascia,
        /** Pulsante «Aggiorna» visibile: solo dove serve e solo con offerta valida.
         *  L3: l'azione passa dal ponte locale Remote (PonteLogic/PonteRemoteClient);
         *  mai simulare un'installazione: esito solo da installStatus (SPECIFICHE §4). */
        val mostraAggiorna: Boolean,
        /** L3 · Valori attesi dell'offerta valida (manifesto): passati al ponte
         *  Remote, che scarica e verifica. Null quando non c'e offerta valida. */
        val urlOfferta: String? = null,
        val sha256Offerta: String? = null,
        val versionCodeAtteso: Long? = null,
    )

    /** Sintesi fissa in testa alla sezione (R1). */
    sealed interface Sintesi {
        data class Disponibili(val n: Int) : Sintesi
        data object TuttoAggiornato : Sintesi
        /** Fonte non leggibile o cache troppo vecchia: mai «tutto aggiornato» a vuoto. */
        data object NonVerificabile : Sintesi
    }

    fun sintesi(righe: List<RigaAggiornamento>, manifestoFresco: Boolean): Sintesi {
        if (!manifestoFresco) return Sintesi.NonVerificabile
        val n = righe.count { it.stato == CoreLogic.StatoAggiornamento.DISPONIBILE }
        return if (n > 0) Sintesi.Disponibili(n) else Sintesi.TuttoAggiornato
    }

    fun testoSintesi(s: Sintesi): String = when (s) {
        is Sintesi.Disponibili -> "${s.n} aggiornamenti disponibili"
        Sintesi.TuttoAggiornato -> "Tutto aggiornato"
        Sintesi.NonVerificabile -> "Stato non verificabile"
    }

    /**
     * Righe dal manifesto. [installate] = packageName → versionCode installato
     * (assente dalla mappa = app non installata). [manifestoAtEpochMs]/[nowEpochMs]
     * decidono la freschezza: manifesto stantio (>24 h) → stati non dichiarati.
     */
    fun righeDaManifesto(
        manifesto: Manifesto,
        installate: Map<String, Long>,
        nowEpochMs: Long,
    ): List<RigaAggiornamento> {
        val fresco = CoreLogic.cachePuoDichiarareAggiornato(manifesto.generatedAtEpochMs, nowEpochMs)
        return manifesto.apps.map { app -> riga(app, installate[app.packageName], fresco) }
    }

    /** Righe di ripiego di fabbrica (canale mai risposto): dichiarate in UI, stati ignoti. */
    fun righeRipiego(installate: Map<String, Long>): List<RigaAggiornamento> =
        ManifestoParser.registroRipiego().map { app -> riga(app, installate[app.packageName], fresco = false) }

    private fun riga(app: AppEntry, installataVc: Long?, fresco: Boolean): RigaAggiornamento {
        if (!fresco) {
            // Senza fonte fresca non si afferma nulla: LED grigio, nessun pulsante.
            return RigaAggiornamento(
                packageName = app.packageName,
                displayName = app.displayName,
                stato = null,
                testoVersioni = installataVc?.let { "Installata (versione non confrontabile senza canale)" },
                fascia = Fascia.GRIGIO,
                mostraAggiorna = false,
            )
        }
        val latest = app.latest
        val stato = CoreLogic.statoAggiornamento(installataVc, latest)
        val offertaOk = CoreLogic.offertaValida(latest) &&
            installataVc != null && latest != null &&
            CoreLogic.installazioneSensata(installataVc, latest.versionCode)
        val testo = when {
            installataVc == null -> "Non installata"
            latest == null -> "Installata ${nomeVersione(app, installataVc)} · ultima non nota"
            stato == CoreLogic.StatoAggiornamento.DISPONIBILE ->
                "Installata ${nomeVersione(app, installataVc)} · disponibile ${latest.versionName}"
            else -> "Installata ${nomeVersione(app, installataVc)} · ultima ${latest.versionName}"
        }
        return RigaAggiornamento(
            packageName = app.packageName,
            displayName = app.displayName,
            stato = stato,
            testoVersioni = testo,
            fascia = if (stato == CoreLogic.StatoAggiornamento.DISPONIBILE) Fascia.AMBRA else Fascia.GRIGIO,
            mostraAggiorna = stato == CoreLogic.StatoAggiornamento.DISPONIBILE && offertaOk,
            urlOfferta = if (offertaOk) latest?.url else null,
            sha256Offerta = if (offertaOk) latest?.sha256 else null,
            versionCodeAtteso = if (offertaOk) latest?.versionCode else null,
        )
    }

    // Il manifesto porta versionName solo per la build disponibile; per l'installata
    // il chiamante può sostituire questo testo col versionName da PackageManager.
    private fun nomeVersione(app: AppEntry, installataVc: Long): String =
        app.latest?.takeIf { it.versionCode == installataVc }?.versionName ?: installataVc.toString()
}
