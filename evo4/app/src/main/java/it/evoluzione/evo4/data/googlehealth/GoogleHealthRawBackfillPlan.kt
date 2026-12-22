package it.evoluzione.evo4.data.googlehealth

/**
 * Piano di completamento archivio grezzi (passo 252, logica pura):
 * dalla copertura per tipo (passo 251) dichiara che cosa manca per
 * una copertura completa del piano e che cosa una rilettura dovrebbe
 * recuperare. E' un PIANO dichiarato, non un'esecuzione: nessuna
 * rilettura parte da qui e nessun tipo mancante viene mai contato
 * come recuperato finche' un nuovo giro reale non lo porta.
 *
 * Onesta':
 * - completo solo se TUTTI i tipi del piano sono presenti nei
 *   giorni assemblati (stessa regola di [GoogleHealthRawCoverage]);
 * - tipi in archivio ma fuori finestra e tipi assenti sono due
 *   mancanze diverse e restano distinte nel piano;
 * - tipi solo-archivio (total-calories) non sono mai nel piano di
 *   completamento: restano solo archivio, come da passo 246.
 */
data class GoogleHealthRawBackfillPlan(
    val isComplete: Boolean,
    val missingTypes: List<String>,
    val outOfWindowTypes: List<String>,
    val presentTypes: List<String>,
) {
    /** Tipi da recuperare con una rilettura reale (assenti + fuori finestra). */
    val typesToRefetch: List<String> get() = missingTypes + outOfWindowTypes
}

object GoogleHealthRawBackfillPlanner {

    fun plan(build: GoogleHealthRawImportBuild): GoogleHealthRawBackfillPlan {
        val entries = GoogleHealthRawCoverage.entries(build)
        return GoogleHealthRawBackfillPlan(
            isComplete = entries.all { it.presentInDays },
            missingTypes = entries.filter { it.rowsInArchive == 0 }.map { it.dataType },
            outOfWindowTypes = entries.filter { it.archivedOutOfWindow }.map { it.dataType },
            presentTypes = entries.filter { it.presentInDays }.map { it.dataType },
        )
    }

    /**
     * Testo compatto del piano per il riepilogo Evoluzione:
     * completo dichiarato solo a copertura piena; altrimenti elenca
     * distintamente assenti e fuori finestra da rileggere.
     */
    fun planText(build: GoogleHealthRawImportBuild): String {
        val p = plan(build)
        if (p.isComplete) {
            return "piano completamento grezzi: copertura completa, nessuna rilettura necessaria"
        }
        return buildString {
            append("piano completamento grezzi: rilettura necessaria per ")
            append(p.typesToRefetch.joinToString(", "))
            append(" (piano dichiarato, non eseguito)")
            if (p.missingTypes.isNotEmpty()) append("; assenti: ${p.missingTypes.joinToString(", ")}")
            if (p.outOfWindowTypes.isNotEmpty()) {
                append("; in archivio ma fuori finestra: ${p.outOfWindowTypes.joinToString(", ")}")
            }
        }
    }
}
