import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.ui.account.*
import it.evoluzione.evo4.ui.altro.*
import it.evoluzione.evo4.ui.home.*

fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

/**
 * Passo 407 — pulizia da verifica remota completa (2026-12-23 21:03-21:38):
 * (1) etichetta barra con margine reale, (2) Account pulita, (3) menu'
 * Altro raggruppato, (4) testi brevi (catalogo + mattino).
 * Il punto (5) Allenamento e' in schermata (azioni impilate, maxLines=1).
 */
fun main() {
    // (1) Barra: ogni etichetta entra intera nella larghezza utile minima
    // col margine di sicurezza reale; «Allenamento» piu' piccola delle corte.
    NAV_BAR_LABELS.forEach { label ->
        val spec = navLabelSpec(label)
        check(spec.maxLines == 1 && !spec.softWrap) { "$label: deve restare su una riga, parola intera" }
        check(navLabelFits(label, spec.fontSizeSp)) { "$label: a ${spec.fontSizeSp}sp non entra in ${NAV_LABEL_SLOT_MIN_DP}dp col margine ${NAV_LABEL_SAFETY}" }
        check(navLabelStaysWhole(label)) { "$label: navLabelStaysWhole deve essere true" }
    }
    val allenamento = navLabelSpec("Allenamento")
    check(allenamento.fontSizeSp < navLabelSpec("Oggi").fontSizeSp) { "Allenamento deve essere ridotta rispetto a Oggi" }
    check(allenamento.fontSizeSp in 7..8) { "Allenamento: dimensione con margine reale fuori banda 7..8: ${allenamento.fontSizeSp}" }
    check(!navLabelFits("Allenamento", 9)) { "a 9sp Allenamento NON deve risultare intera col margine reale (era il guasto sul dispositivo)" }

    // (2) Account: catalogo pulito — accesso email disponibile in primo
    // piano, le altre 5 opzioni in UNA voce contenitore, nessun testo falso.
    check(AccountCatalog.size == 2) { "catalogo Account deve avere 2 voci (email + contenitore): ${AccountCatalog.size}" }
    val emailEntry = AccountCatalog[0]
    check(emailEntry.label == "Accesso con email e password" && emailEntry.available) { "accesso email deve essere disponibile: $emailEntry" }
    val group = AccountCatalog[1]
    check(group.label == ACCOUNT_GROUP_LABEL && !group.available) { "voce contenitore errata: $group" }
    check(group.groupedLabels == AccountGroupedOptions && group.groupedLabels.size == 5) { "il contenitore deve raggruppare le 5 opzioni: ${group.groupedLabels}" }
    check(AccountCatalog.none { it.statusText.contains("non ancora configurata") || it.statusText.contains("chiave per-progetto") }) {
        "nessun testo falso sulla chiave nel catalogo"
    }
    // Stato con sessione reale attiva: nessuna contraddizione.
    val now = 1_800_000_000_000L
    val active = buildAccountState(null, now, authEmail = "nicopaglie@gmail.com")
    check(active.connection == AuthConnection.CONNECTED) { "con sessione reale: CONNECTED" }
    check(active.sessionText == "Sessione attiva per nicopaglie@gmail.com") { "sessione attiva dichiarata: ${active.sessionText}" }
    check(!active.sessionText.contains("Nessuna sessione")) { "mai 'nessuna sessione' sopra una sessione attiva" }
    val inactive = buildAccountState(null, now)
    check(inactive.connection == AuthConnection.NOT_CONNECTED && !inactive.sessionText.contains("attiva per")) { "senza sessione reale: nessuna attiva dichiarata" }
    val expired = buildAccountState(StoredSession("nicopaglie@gmail.com", now - 1), now)
    check(expired.sessionText.contains("scaduta")) { "scaduta dichiarata: ${expired.sessionText}" }

    // (3) Altro: 4 voci in primo piano nell'ordine di Nicola, resto nel
    // contenitore, nessuna voce persa, descrizioni brevi da utente.
    val altro = buildAltroState(10, 2)
    check(altro.primaryEntries.map { it.label } == listOf("Evoluzione", "Storici", "Impostazioni", "Account")) {
        "primo piano Altro errato: ${altro.primaryEntries.map { it.label }}"
    }
    check(altro.groupedEntries.size == altro.entries.size - 4) { "contenitore: ${altro.groupedEntries.size} su ${altro.entries.size}" }
    check((altro.primaryEntries + altro.groupedEntries).map { it.label }.toSet() == altro.entries.map { it.label }.toSet()) { "nessuna voce persa nel raggruppamento" }
    check(altro.groupedEntries.any { it.label == "Backup / Export" } && altro.groupedEntries.any { it.label == "Aggiornamenti" }) { "Backup e Aggiornamenti nel contenitore" }
    check(AltroCatalog.all { it.description.length <= 62 }) { "descrizioni brevi: ${AltroCatalog.filter { it.description.length > 62 }.map { it.label }}" }
    check(AltroCatalog.none { it.description.contains("dichiarat") || it.description.contains("INC") || it.description.contains("passo 3") }) {
        "niente linguaggio da specifica nel catalogo Altro"
    }

    // (4) Mattino: testi NON calcolabile in forma breve, conteggi conservati.
    val few = (1..3).map { d ->
        DaySnapshot("2026-12-2$d", mapOf("weight_kg" to DailyValueRecord("weight_kg", "2026-12-2$d", 90.0, "kg", "test")))
    }
    val morning = buildMorningAnalysis(few, emptyMap(), "2026-12-24")
    check(morning.weightText.contains("NON calcolabile") && morning.weightText.contains("giorni con pesata")) { "peso: conteggi conservati (giorni con pesata, lotto 566): ${morning.weightText}" }
    val allText = morning.lines.joinToString("\n") + "\n" + morning.statusText
    check(!allText.contains("mai inventato") && !allText.contains("mai giudicat") && !allText.contains("mai stimato")) {
        "mattino: ripetizioni tagliate: $allText"
    }
    println("Cleanup407Check OK")
}
