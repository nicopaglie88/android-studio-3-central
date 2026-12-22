package it.evoluzione.evo4.data.googlehealth

/**
 * Confronto tra due giri grezzi consecutivi della sessione
 * (passo 255, logica pura): cosa e' cambiato rispetto al giro
 * precedente — tipi diventati presenti, tipi non piu' presenti
 * in QUESTO giro, variazione delle righe in archivio per tipo.
 *
 * Onesta':
 * - «non piu' presente in questo giro» NON significa cancellato:
 *   puo' dipendere dalla finestra di rilettura (7/30 giorni);
 *   il testo lo dichiara come esito del giro, mai come perdita;
 * - le variazioni righe sono differenze tra conteggi deduplicati
 *   dichiarati dai due build, mai misure nuove;
 * - senza giro precedente non esiste confronto: deltaText = null.
 */
data class GoogleHealthRawSessionDelta(
    val newPresentTypes: List<String>,
    val noLongerPresentTypes: List<String>,
    val rowsDeltaByType: Map<String, Int>,
    val totalRowsDelta: Int,
)

object GoogleHealthRawSessionDeltaLogic {

    fun delta(
        previous: GoogleHealthRawImportBuild,
        current: GoogleHealthRawImportBuild,
    ): GoogleHealthRawSessionDelta {
        val prevPresent = previous.presentDataTypes.toSet()
        val curPresent = current.presentDataTypes.toSet()
        val types = (previous.rowsByDataType.keys + current.rowsByDataType.keys)
        val rowsDelta = types.associateWith { type ->
            (current.rowsByDataType[type] ?: 0) - (previous.rowsByDataType[type] ?: 0)
        }.filterValues { it != 0 }
        return GoogleHealthRawSessionDelta(
            newPresentTypes = GoogleHealthApiPlan.DATA_TYPES.filter { it in curPresent && it !in prevPresent },
            noLongerPresentTypes = GoogleHealthApiPlan.DATA_TYPES.filter { it in prevPresent && it !in curPresent },
            rowsDeltaByType = rowsDelta,
            totalRowsDelta = rowsDelta.values.sum(),
        )
    }

    /** Testo di confronto per il riepilogo; null senza giro precedente. */
    fun deltaText(
        previous: GoogleHealthRawImportBuild?,
        current: GoogleHealthRawImportBuild,
    ): String? {
        if (previous == null) return null
        val d = delta(previous, current)
        return buildString {
            append("confronto col giro precedente: ")
            append(
                when {
                    d.newPresentTypes.isEmpty() && d.noLongerPresentTypes.isEmpty() ->
                        "nessun cambio nei tipi presenti"
                    else -> listOfNotNull(
                        d.newPresentTypes.takeIf { it.isNotEmpty() }
                            ?.let { "nuovi tipi presenti: ${it.joinToString(", ")}" },
                        d.noLongerPresentTypes.takeIf { it.isNotEmpty() }
                            ?.let { "tipi non presenti in questo giro: ${it.joinToString(", ")}" },
                    ).joinToString("; ")
                }
            )
            append("; variazione righe archivio: ${if (d.totalRowsDelta >= 0) "+" else ""}${d.totalRowsDelta}")
        }
    }
}
