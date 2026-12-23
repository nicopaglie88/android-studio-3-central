package it.evoluzione.evo4.ui.impostazioni

/**
 * Riorganizzazione Impostazioni (correzione da collaudo Nicola
 * 2026-12-23 17:40): in primo piano SOLO l'uso quotidiano e le voci
 * gia' presenti in EVO 2.0; tutto il resto sotto «Altre impostazioni».
 * Logica pura: partizione dichiarata degli 8 gruppi esistenti —
 * nessun gruppo/voce eliminato, mai: quotidiani + altre = struttura
 * intera, disgiunti, ordine originale conservato in ciascuna parte.
 * L'obiettivo personale (passi/allenamenti/peso) resta in primo
 * piano sopra i gruppi: e' la voce quotidiana per eccellenza.
 */
val DailySettingsGroupIds: List<String> = listOf(
    "obiettivi_calcoli",
    "notifiche",
    "aspetto_accessibilita",
)

const val OTHER_SETTINGS_TITLE = "Altre impostazioni"

data class SettingsLayout(
    val dailyGroups: List<SettingsGroupSpec>,
    val otherGroups: List<SettingsGroupSpec>,
    val dailyEntries: Int,
    val otherEntries: Int,
    val totalEntries: Int,
    val complete: Boolean,
    val otherHeaderText: String,
    val statusText: String,
)

fun buildSettingsLayout(): SettingsLayout {
    val daily = SettingsGroupsSpec.filter { it.id in DailySettingsGroupIds }
    val other = SettingsGroupsSpec.filter { it.id !in DailySettingsGroupIds }
    val dailyEntries = daily.sumOf { it.entries.size }
    val otherEntries = other.sumOf { it.entries.size }
    val total = SettingsGroupsSpec.sumOf { it.entries.size }
    val complete = dailyEntries + otherEntries == total &&
        daily.map { it.id }.intersect(other.map { it.id }.toSet()).isEmpty() &&
        daily.size + other.size == SettingsGroupsSpec.size
    return SettingsLayout(
        dailyGroups = daily,
        otherGroups = other,
        dailyEntries = dailyEntries,
        otherEntries = otherEntries,
        totalEntries = total,
        complete = complete,
        otherHeaderText = "$OTHER_SETTINGS_TITLE ($otherEntries voci)",
        statusText = "In primo piano: obiettivi e ${daily.size} gruppi quotidiani " +
            "(${dailyEntries} voci). $OTHER_SETTINGS_TITLE: ${other.size} gruppi, " +
            "$otherEntries voci — nessuna voce eliminata" +
            if (complete) "." else " — PARTIZIONE INCOMPLETA, dichiarata.",
    )
}

/** Filtra i risultati gruppi (con stati/ricerca) secondo la partizione. */
fun dailyGroupResults(layout: SettingsLayout, groups: List<SettingsGroupResult>): List<SettingsGroupResult> {
    val ids = layout.dailyGroups.map { it.id }.toSet()
    return groups.filter { it.group.id in ids }
}

fun otherGroupResults(layout: SettingsLayout, groups: List<SettingsGroupResult>): List<SettingsGroupResult> {
    val ids = layout.otherGroups.map { it.id }.toSet()
    return groups.filter { it.group.id in ids }
}
