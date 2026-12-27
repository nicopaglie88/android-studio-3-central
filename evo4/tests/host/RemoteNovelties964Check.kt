import it.evoluzione.evo4.ui.prove.*
import java.io.File

/** Lotto 734 (voce 2 approvazione 16:06): checklist in app riallineata alla
 * build 964 — 70 voci (62 storiche + 8 NOV-964), attesi NOV-802/NOV-885
 * corretti sulle forme correnti, dichiarazioni salvate intatte. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 70) { "voci attese 70: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 70) { "id univoci" }
    val nuovi = listOf(
        "NOV-964-DIARIO-FASCIA", "NOV-964-GEMINI-TESTO", "NOV-964-DASHBOARD-ESSENZIALE",
        "NOV-964-DIARIO-ESSENZIALE", "NOV-964-ALLENAMENTO-ALTRO", "NOV-964-FGS-RINVIO",
        "NOV-964-MOTORE-OBIETTIVO", "NOV-964-FCMAX-TANAKA",
    )
    for (id in nuovi) {
        check(ids.contains(id)) { "voce nuova presente: $id" }
        check(RemoteNoveltiesChecklist.single { it.itemId == id }.release == "EVO4-964") { "release 964 per $id" }
        check(ids.indexOf(id) > ids.indexOf("NOV-886-SEDUTA-PALESTRA")) { "$id dopo le voci storiche" }
    }
    // Attesi riallineati: NOV-802 non descrive piu' il layout superato.
    val n802 = RemoteNoveltiesChecklist.single { it.itemId == "NOV-802-DIARIO6" }
    check(!n802.expected.contains("tasto grande")) { "NOV-802: atteso ancora sul layout superato" }
    check(n802.expected.contains("pannello chat e' aperto subito")) { "NOV-802: forma corrente E21/E23 assente" }
    // NOV-885: Gestione dietro «Altro ›» (lotto 729).
    val n885 = RemoteNoveltiesChecklist.single { it.itemId == "NOV-885-ALLENAMENTO-PALESTRA" }
    check(n885.expected.contains("Altro ›")) { "NOV-885: spostamento E40-b non dichiarato" }
    // Dichiarazioni legacy intatte, nuove voci mai presunte verificate.
    val legacy = parseRemoteNoveltiesVerified("NOV-859-CORPO-VISTA\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("2/70")) { "stato legacy onesto: ${st.statusText}" }
    check(st.statusText.contains("784-964")) { "intervallo stato aggiornato: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-964") }) { "voci 964 mai verificate per estensione" }
    val zero = buildRemoteNoveltiesState(emptyList())
    check(zero.verifiedCount == 0 && zero.statusText.contains("70 voci preparate")) { "zero dichiarazioni onesto: ${zero.statusText}" }
    // Piano prove allineato (testo sorgente).
    val plan = File("app/src/main/java/it/evoluzione/evo4/ui/prove/EmulatorTestPlanLogic.kt").readText()
    check(plan.contains("70 voci") && plan.contains("784-964")) { "piano prove non allineato (conteggio/intervallo)" }
    check(plan.contains("NOV-964-FCMAX-TANAKA")) { "piano prove non cita le voci NOV-964" }
    println("RemoteNovelties964Check OK")
}
