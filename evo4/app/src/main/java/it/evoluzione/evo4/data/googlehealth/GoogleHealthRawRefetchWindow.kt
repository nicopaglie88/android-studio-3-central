package it.evoluzione.evo4.data.googlehealth

/**
 * Finestra di rilettura grezzi guidata dal piano (passo 253, logica
 * pura): dal giro precedente (il suo [GoogleHealthRawImportBuild])
 * decide quanti giorni rileggere al giro successivo.
 *
 * Regole dichiarate:
 * - nessun giro precedente = finestra base
 *   ([GoogleHealthImport.IMPORT_DAYS], 7 giorni): il primo giro non
 *   sa ancora nulla dell'archivio;
 * - tipi «in archivio ma fuori finestra» nel piano (passo 252) =
 *   finestra estesa [EXTENDED_DAYS] (30 giorni, entro il tetto
 *   SyncCoordinator.MAX_DAYS=31): le righe ESISTONO e una finestra
 *   piu' ampia puo' assemblarle;
 * - tipi ASSENTI non estendono la finestra: l'assenza non e' un
 *   problema di ampiezza (rileggere piu' giorni non crea righe che
 *   l'archivio non ha) — dichiarato nel testo, mai estensione
 *   silenziosa;
 * - copertura completa = finestra base: si rileggono solo i giorni
 *   recenti per i dati nuovi.
 *
 * La decisione e' una funzione del giro precedente, non un
 * recupero eseguito: i giorni richiesti restano quelli dichiarati
 * da [windowDates] e l'esito reale resta quello del giro.
 */
object GoogleHealthRawRefetchWindow {

    const val EXTENDED_DAYS: Int = 30

    /** Giorni da rileggere in base al giro precedente (null = primo giro). */
    fun daysFor(previous: GoogleHealthRawImportBuild?): Int {
        if (previous == null) return GoogleHealthImport.IMPORT_DAYS
        val plan = GoogleHealthRawBackfillPlanner.plan(previous)
        return if (plan.outOfWindowTypes.isNotEmpty()) EXTENDED_DAYS else GoogleHealthImport.IMPORT_DAYS
    }

    /**
     * Etichetta del pulsante di import dai grezzi (passo 254):
     * dichiara la finestra che il PROSSIMO giro usera' davvero —
     * base o estesa secondo il giro precedente. Mai un'etichetta
     * fissa a 7 giorni quando il giro ne rilegge 30 (bug onesta'
     * chiuso qui: dal passo 253 la finestra e' dinamica).
     */
    fun importLabel(previous: GoogleHealthRawImportBuild?): String =
        "Importa dai grezzi Google Health (ultimi ${daysFor(previous)} giorni)"

    /** Date della finestra di rilettura che termina a [endIso] (inclusa). */
    fun windowDates(endIso: String, previous: GoogleHealthRawImportBuild?): List<String> =
        GoogleHealthImport.windowDates(endIso, daysFor(previous))

    /**
     * Testo della scelta per il riepilogo Evoluzione: dichiara
     * sempre l'ampiezza usata e il perche'; l'estensione cita i tipi
     * fuori finestra che l'hanno motivata.
     */
    fun windowText(previous: GoogleHealthRawImportBuild?): String {
        if (previous == null) {
            return "finestra rilettura grezzi: ${GoogleHealthImport.IMPORT_DAYS} giorni (primo giro, nessun giro precedente)"
        }
        val plan = GoogleHealthRawBackfillPlanner.plan(previous)
        return when {
            plan.outOfWindowTypes.isNotEmpty() ->
                "finestra rilettura grezzi: $EXTENDED_DAYS giorni (estesa: righe in archivio fuori finestra per " +
                    "${plan.outOfWindowTypes.joinToString(", ")}; i tipi assenti non estendono la finestra)"
            plan.isComplete ->
                "finestra rilettura grezzi: ${GoogleHealthImport.IMPORT_DAYS} giorni (copertura completa, solo giorni recenti)"
            else ->
                "finestra rilettura grezzi: ${GoogleHealthImport.IMPORT_DAYS} giorni (solo tipi assenti: l'ampiezza non li recupera)"
        }
    }
}
