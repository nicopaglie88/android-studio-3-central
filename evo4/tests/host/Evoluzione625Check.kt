import it.evoluzione.evo4.data.health.HealthConnectPermissionRequest
import it.evoluzione.evo4.ui.evoluzione.EvoluzioneCatalog
import it.evoluzione.evo4.ui.statosync.SyncSourcesSpec
import java.io.File

fun ck625(cond: Boolean, msg: String) { if (!cond) throw AssertionError("Evoluzione625Check: $msg") }

/**
 * Lotto 625 (direttive Nicola 2026-12-26 13:44 + audit 13:51):
 * (1) TASTO UNICO autorizzazioni: un solo tasto, un solo flusso,
 *     tutto il mancante insieme; (2) tab Evoluzione riprogettata:
 *     davanti stato fonti + Aggiorna + tasto unico, il resto dietro
 *     «Dettagli tecnici» senza eliminare nulla; (3) testi superati
 *     corretti: backend = Neon, non Supabase.
 */
fun main() {
    // Tasto unico: etichetta e insieme completo richiesto in un colpo solo.
    ck625(HealthConnectPermissionRequest.REQUEST_LABEL == "Consenti tutte le autorizzazioni",
        "etichetta tasto unico: ${HealthConnectPermissionRequest.REQUEST_LABEL}")
    ck625(HealthConnectPermissionRequest.permissionsToRequest().size == 12,
        "il flusso unico chiede tutti i 12 permessi insieme: ${HealthConnectPermissionRequest.permissionsToRequest().size}")

    // Testi superati: catalogo Evoluzione e pagina Fonti dicono Neon.
    ck625(EvoluzioneCatalog.none { it.howItConnects.contains("Supabase") }, "catalogo senza Supabase")
    // Lotto 865 (E77 voce 2): il catalogo quotidiano non nomina piu' il backend:
    // testo semplice per l'utente; il nome Neon resta nelle superfici tecniche.
    ck625(EvoluzioneCatalog.none { it.howItConnects.contains("Neon") }, "catalogo quotidiano senza nome backend")
    ck625(SyncSourcesSpec.none { it.label.contains("Supabase") }, "fonti sync senza Supabase")
    ck625(SyncSourcesSpec.any { it.label.contains("Neon") }, "fonti sync citano Neon")

    // Schermata: struttura davanti/dietro e nulla eliminato.
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/evoluzione/EvoluzioneScreen.kt").readText()
    val idxPermessi = screen.indexOf("hcRequestText")
    val idxFonti = screen.indexOf("state.rows.forEach")
    val idxTecnici = screen.indexOf("Dettagli tecnici ›")
    ck625(idxPermessi in 1 until idxFonti, "tasto unico DAVANTI, prima delle fonti")
    ck625(idxFonti in 1 until idxTecnici, "fonti davanti, dettagli tecnici dopo")
    ck625(screen.indexOf("RAW_HISTORY_LABEL") > idxTecnici, "storico grezzi dietro i dettagli tecnici")
    ck625(screen.indexOf("SINCRONIZZAZIONE") > idxTecnici, "sync manuale dietro i dettagli tecnici")
    ck625(screen.contains("onImportHealthConnect") && screen.contains("onImportGoogleHealth") &&
        screen.contains("morningText") && screen.contains("checklistText") && screen.contains("ghRawText"),
        "nulla eliminato: import, grezzi, checklist e analisi restano raggiungibili")
    println("Evoluzione625Check OK")
}
