import it.evoluzione.evo4.data.googlehealth.GoogleHealthApiPlan
import it.evoluzione.evo4.data.googlehealth.GoogleHealthVerification

/**
 * Verifica host materiale Restricted-scope (passo 244): copertura
 * completa e senza doppioni dei tipi del piano, scope = piano (tutti
 * readonly), giustificazioni non vuote, dichiarazioni d'uso complete,
 * sezioni informativa presenti, checklist con stati dichiarati e
 * prontezza alla sottomissione ONESTA (oggi falsa: mancano voci lato
 * Nicola, nessuna approvazione presunta).
 */
fun main() {
    // Copertura: ogni tipo del piano in esattamente una giustificazione.
    check(GoogleHealthVerification.uncoveredDataTypes().isEmpty()) {
        "tipi scoperti: ${GoogleHealthVerification.uncoveredDataTypes()}"
    }
    val covered = GoogleHealthVerification.SCOPE_JUSTIFICATIONS.flatMap { it.dataTypes }
    check(covered.size == GoogleHealthApiPlan.DATA_TYPES.size && covered.toSet() == GoogleHealthApiPlan.DATA_TYPES.toSet()) {
        "copertura senza doppioni: $covered vs ${GoogleHealthApiPlan.DATA_TYPES}"
    }

    // Scope: identici al piano, tutti readonly, giustificazioni sostanziali.
    check(GoogleHealthVerification.scopeMismatch().isEmpty()) {
        "scope fuori piano: ${GoogleHealthVerification.scopeMismatch()}"
    }
    check(GoogleHealthVerification.SCOPE_JUSTIFICATIONS.all { it.scope.endsWith(".readonly") }) { "solo readonly" }
    check(GoogleHealthVerification.SCOPE_JUSTIFICATIONS.all { it.justification.length >= 80 }) { "giustificazioni sostanziali" }

    // Dichiarazioni d'uso: le clausole chiave ci sono tutte.
    val decl = GoogleHealthVerification.DATA_USE_DECLARATIONS.joinToString("|")
    for (key in listOf(
        "uso_personale_singolo_utente", "sola_lettura", "archiviazione_grezzi_supabase",
        "elaborazioni_separate_ricalcolabili", "nessuna_vendita", "nessuna_pubblicita",
        "nessun_aggregatore", "revoca_e_cancellazione", "sicurezza_trasporto_e_segreti",
    )) check(decl.contains(key)) { "dichiarazione mancante: $key" }

    // Informativa: 8 sezioni dichiarate, incluse cancellazione e revoca.
    check(GoogleHealthVerification.PRIVACY_POLICY_SECTIONS.size == 8) { "sezioni informativa" }
    check("conservazione_e_cancellazione" in GoogleHealthVerification.PRIVACY_POLICY_SECTIONS) { "sezione cancellazione" }
    check("diritti_dell_utente_e_revoca" in GoogleHealthVerification.PRIVACY_POLICY_SECTIONS) { "sezione revoca" }

    // Checklist: id unici, materiale preparato presente, stati onesti.
    val ids = GoogleHealthVerification.CHECKLIST.map { it.id }
    check(ids.size == ids.toSet().size) { "id checklist unici" }
    check(GoogleHealthVerification.CHECKLIST.count { it.status == GoogleHealthVerification.ItemStatus.PREPARATO } == 3) {
        "3 voci preparate: ${GoogleHealthVerification.CHECKLIST}"
    }
    check(GoogleHealthVerification.CHECKLIST.any { it.id == "valutazione_google" && it.status == GoogleHealthVerification.ItemStatus.MANCA_GOOGLE }) {
        "valutazione Google dichiarata esterna"
    }
    // Onesta': oggi NON pronta da sottomettere (mancano azioni di Nicola).
    check(!GoogleHealthVerification.isReadyToSubmit()) { "non deve risultare pronta oggi" }

    println("GoogleHealthVerificationCheck OK: copertura 8/8 tipi senza doppioni, 3 scope = piano tutti readonly con giustificazioni, 10 dichiarazioni d'uso, 8 sezioni informativa, checklist 3 preparate / resto dichiarato mancante, isReadyToSubmit=false onesto")
}
