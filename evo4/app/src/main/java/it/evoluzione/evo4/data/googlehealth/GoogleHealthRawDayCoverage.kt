package it.evoluzione.evo4.data.googlehealth

/**
 * Copertura grezzi PER GIORNO (passo 256, logica pura): per ogni
 * data della finestra di rilettura dichiara quali tipi del piano
 * hanno prodotto un record elaborato quel giorno e quali no.
 *
 * Base = i record del mapping del build (codici DailyValueRecord
 * ricondotti ai tipi del piano): e' un fatto dell'elaborazione,
 * non una misura nuova.
 *
 * Onesta':
 * - un giorno «senza record elaborati» NON e' dichiarato «dati
 *   persi»: puo' essere un giorno senza attivita'/sincronizzazione;
 *   il testo lo dice come esito dell'elaborazione, mai come perdita;
 * - date fuori dalla finestra passata non vengono inventate: si
 *   valutano SOLO le date dichiarate dal chiamante, deduplicate e
 *   in ordine; date non ISO sono scartate e conteggiate a parte;
 * - i tipi solo-archivio (total-calories) non entrano mai: non
 *   sono nel piano app.
 */
data class GoogleHealthRawDayCoverageEntry(
    val date: String,
    val presentTypes: List<String>,
    val missingTypes: List<String>,
) {
    val isComplete: Boolean get() = missingTypes.isEmpty()
    val isEmpty: Boolean get() = presentTypes.isEmpty()
}

object GoogleHealthRawDayCoverageLogic {

    /** Codice record del mapping -> tipo del piano Google Health. */
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps",
        "distance_km" to "distance",
        "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate",
        "sleep_duration_min" to "sleep",
        "weight_kg" to "weight",
        "spo2_percent" to "daily-oxygen-saturation",
        "hrv_ms" to "daily-heart-rate-variability",
    )

    fun entries(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): List<GoogleHealthRawDayCoverageEntry> {
        val validDates = dates.distinct().filter { date ->
            runCatching { java.time.LocalDate.parse(date) }.isSuccess
        }.sorted()
        val presentByDate: Map<String, Set<String>> =
            build.outcome.mapping.records.groupBy({ it.recordDate }, { it.parameterCode })
                .mapValues { (_, codes) ->
                    codes.mapNotNull { CODE_TO_TYPE[it] }.toSet()
                }
        return validDates.map { date ->
            val present = GoogleHealthApiPlan.DATA_TYPES.filter {
                it in (presentByDate[date] ?: emptySet())
            }
            GoogleHealthRawDayCoverageEntry(
                date = date,
                presentTypes = present,
                missingTypes = GoogleHealthApiPlan.DATA_TYPES.filter { it !in present },
            )
        }
    }

    /** Testo per-giorno per il riepilogo; null se nessuna data valida. */
    fun dayCoverageText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val entries = entries(build, dates)
        if (entries.isEmpty()) return null
        val total = GoogleHealthApiPlan.DATA_TYPES.size
        val complete = entries.count { it.isComplete }
        val empty = entries.count { it.isEmpty }
        val firstIncomplete = entries.firstOrNull { !it.isComplete && !it.isEmpty }
        return buildString {
            append("copertura per giorno: giorni completi $complete/${entries.size}")
            append("; giorni senza record elaborati $empty (esito dell'elaborazione, non dati persi dichiarati)")
            if (firstIncomplete != null) {
                append("; primo giorno parziale ${firstIncomplete.date}: " +
                    "${firstIncomplete.presentTypes.size}/$total tipi, " +
                    "mancano ${firstIncomplete.missingTypes.joinToString(", ")}")
            }
        }
    }
}
