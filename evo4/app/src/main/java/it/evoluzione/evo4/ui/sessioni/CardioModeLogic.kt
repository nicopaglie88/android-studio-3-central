package it.evoluzione.evo4.ui.sessioni

/**
 * Logica pura della SCELTA MODALITA' all'avvio di una sessione Cardio
 * (lotto 914, E96, scheda n. 18 di Nicola 2026-12-29). Regole oneste:
 * - modi: MINUTI (obiettivo di durata), CHILOMETRI (obiettivo di
 *   distanza), INTENSITA (SOLO predisposizione: la forma va studiata
 *   con Nicola — NON avviabile e mai inventata), LIBERO (parte e si
 *   chiude al tap di Nicola);
 * - obiettivi validati: minuti 1..1440; chilometri >0 e <=200 con al
 *   piu' un decimale — fuori range = scelta rifiutata con motivo;
 * - la distanza in sessione NON e' disponibile in tempo reale (vincolo
 *   scheda n. 12): l'obiettivo km si misura a fine sessione dalla
 *   fonte, e ogni testo lo dichiara — nessun numero live inventato;
 * - la scelta e' serializzabile in una riga tollerante per la
 *   persistenza dello stato sessione (ManualSessionControlLogic).
 */
enum class CardioStartMode { MINUTI, CHILOMETRI, INTENSITA, LIBERO }

data class CardioModeOption(
    val mode: CardioStartMode,
    val label: String,
    val detail: String,
    /** false = predisposizione non avviabile (Intensita', da studiare). */
    val startable: Boolean,
)

fun cardioModeOptions(): List<CardioModeOption> = listOf(
    CardioModeOption(CardioStartMode.MINUTI, "A minuti",
        "Obiettivo di durata: la sessione si segue col tempo trascorso.", startable = true),
    CardioModeOption(CardioStartMode.CHILOMETRI, "A chilometri",
        "Obiettivo di distanza: i chilometri si leggono dalla fonte a fine sessione, non in diretta.", startable = true),
    CardioModeOption(CardioStartMode.INTENSITA, "A intensità",
        "Da studiare con Nicola: per ora è solo predisposto, non si avvia.", startable = false),
    CardioModeOption(CardioStartMode.LIBERO, "Libero",
        "Parte subito e si chiude al tuo tap, senza obiettivo.", startable = true),
)

/** Scelta validata: obiettivo in minuti (MINUTI) o in km (CHILOMETRI); null per LIBERO. */
data class CardioModeChoice(val mode: CardioStartMode, val target: Double? = null)

/** Valida la scelta: ritorna la scelta o null con motivo in [reason]. */
fun validateCardioChoice(mode: CardioStartMode, targetText: String?): Pair<CardioModeChoice?, String?> {
    val option = cardioModeOptions().first { it.mode == mode }
    if (!option.startable) {
        return null to "Modalità a intensità non ancora avviabile: va studiata con Nicola (predisposizione scheda n. 18)"
    }
    return when (mode) {
        CardioStartMode.LIBERO -> CardioModeChoice(mode) to null
        CardioStartMode.MINUTI -> {
            val min = targetText?.trim()?.toIntOrNull()
            if (min == null || min !in 1..1440) null to "Obiettivo minuti non valido (1-1440)"
            else CardioModeChoice(mode, min.toDouble()) to null
        }
        CardioStartMode.CHILOMETRI -> {
            val km = targetText?.trim()?.replace(',', '.')?.toDoubleOrNull()
            if (km == null || km <= 0.0 || km > 200.0) null to "Obiettivo chilometri non valido (oltre 0, fino a 200)"
            else CardioModeChoice(mode, km) to null
        }
        CardioStartMode.INTENSITA -> null to "Modalità a intensità non avviabile"
    }
}

/** Serializzazione a una riga: «MINUTI|30», «CHILOMETRI|5.0», «LIBERO|». */
fun serializeCardioChoice(choice: CardioModeChoice?): String = when {
    choice == null -> ""
    choice.target == null -> "${choice.mode.name}|"
    choice.target == choice.target.toLong().toDouble() -> "${choice.mode.name}|${choice.target.toLong()}"
    else -> "${choice.mode.name}|${choice.target}"
}

/** Parse tollerante: formato ignoto o obiettivo fuori range = null (mai una scelta inventata). */
fun parseCardioChoice(raw: String?): CardioModeChoice? {
    if (raw.isNullOrBlank()) return null
    val p = raw.trim().split("|")
    if (p.size != 2) return null
    val mode = runCatching { CardioStartMode.valueOf(p[0].trim()) }.getOrNull() ?: return null
    if (mode == CardioStartMode.INTENSITA) return null
    if (mode == CardioStartMode.LIBERO) return CardioModeChoice(mode)
    val (choice, _) = validateCardioChoice(mode, p[1].trim())
    return choice
}

/** Riga obiettivo mostrata IN sessione: per i km dichiara la fonte a fine sessione. */
fun cardioModeActiveLine(choice: CardioModeChoice?): String? = when {
    choice == null -> null
    choice.mode == CardioStartMode.MINUTI ->
        "Obiettivo: ${choice.target?.toLong()} min (modalità a minuti)"
    choice.mode == CardioStartMode.CHILOMETRI ->
        "Obiettivo: ${formatKm(choice.target)} km — distanza dalla fonte a fine sessione, non in diretta"
    choice.mode == CardioStartMode.LIBERO -> "Modalità libera: si chiude al tuo tap"
    else -> null
}

fun formatKm(km: Double?): String {
    if (km == null) return "—"
    return if (km == km.toLong().toDouble()) km.toLong().toString()
    else km.toString().replace('.', ',')
}
