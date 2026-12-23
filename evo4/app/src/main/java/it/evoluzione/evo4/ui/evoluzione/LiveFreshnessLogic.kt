package it.evoluzione.evo4.ui.evoluzione

/**
 * Freschezza LIVE a colori (passo 408, porting sonda Analisi Fitbit v2.7 —
 * regola provata sul campo e chiesta da Nicola): per i dati che devono
 * essere «in tempo reale» (battito live, campione HR, aggiornamento API)
 * l'eta' del dato si dichiara in secondi con soglie fisse:
 * VERDE <= 10 s, GIALLO <= 30 s, ROSSO oltre 30 s.
 * Eta' assente o incoerente (negativa) = N.D. dichiarato, mai un colore
 * inventato. Diversa dalla freschezza per fonte a livello di giorno
 * (FreshnessLogic): qui contano i secondi, li' le ore/giorni.
 * Logica pura: nessun orologio di sistema, l'eta' la calcola il chiamante.
 */

enum class LiveFreshnessLevel(val label: String) {
    VERDE("verde"),
    GIALLO("giallo"),
    ROSSO("rosso"),
    ND("n.d."),
}

const val LIVE_FRESH_GREEN_MAX_SEC: Long = 10L
const val LIVE_FRESH_YELLOW_MAX_SEC: Long = 30L

data class LiveFreshness(
    val level: LiveFreshnessLevel,
    /** Eta' dichiarata in secondi; null = eta' non nota. */
    val ageSec: Long?,
    val text: String,
)

fun liveFreshness(ageSec: Long?): LiveFreshness {
    if (ageSec == null || ageSec < 0) {
        return LiveFreshness(LiveFreshnessLevel.ND, null, "freschezza n.d. (eta' del dato non nota)")
    }
    val level = when {
        ageSec <= LIVE_FRESH_GREEN_MAX_SEC -> LiveFreshnessLevel.VERDE
        ageSec <= LIVE_FRESH_YELLOW_MAX_SEC -> LiveFreshnessLevel.GIALLO
        else -> LiveFreshnessLevel.ROSSO
    }
    return LiveFreshness(level, ageSec, "dato di $ageSec s fa (${level.label})")
}
