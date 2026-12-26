import it.evoluzione.evo4.ui.impostazioni.SETTINGS_GROUPS_TECH_LABEL
import it.evoluzione.evo4.ui.impostazioni.buildSettingsLayout
import java.io.File

fun ck627(cond: Boolean, msg: String) { if (!cond) throw AssertionError("ImpostazioniTech627Check: $msg") }

/**
 * Lotto 627 (audit ottimizzazioni 2026-12-26 13:51, voce 2): i gruppi
 * «Impostazioni quotidiane» (impalcatura checklist P1) stanno dietro
 * l'intestazione «Area tecnica», chiusa di default in Impostazioni;
 * la struttura dei gruppi resta intera (nulla eliminato).
 */
fun main() {
    ck627(SETTINGS_GROUPS_TECH_LABEL == "Area tecnica — Impostazioni quotidiane",
        "etichetta area tecnica: $SETTINGS_GROUPS_TECH_LABEL")
    val layout = buildSettingsLayout()
    ck627(layout.dailyGroups.size + layout.otherGroups.size == 8,
        "8 gruppi conservati: ${layout.dailyGroups.size}+${layout.otherGroups.size}")
    ck627(layout.totalEntries == 27 && layout.complete,
        "struttura intera dietro l'area tecnica: ${layout.totalEntries} voci, completa=${layout.complete}")
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/impostazioni/ImpostazioniScreen.kt").readText()
    ck627(screen.contains("SETTINGS_GROUPS_TECH_LABEL"), "la schermata mostra l'intestazione tecnica")
    ck627(screen.contains("techOpen"), "la sezione tecnica e' apribile al tocco")
    val techIdx = screen.indexOf("SETTINGS_GROUPS_TECH_LABEL")
    val sectionIdx = screen.indexOf("SettingsGroupsSection(groupsState")
    ck627(techIdx in 0 until sectionIdx, "intestazione tecnica prima del contenuto gruppi")
    println("ImpostazioniTech627Check OK")
}
