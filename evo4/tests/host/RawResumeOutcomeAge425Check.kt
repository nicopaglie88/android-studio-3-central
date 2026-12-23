import it.evoluzione.evo4.data.googlehealth.*

/** Passo 425 (fronte 1): istante + scadenza onesta dell'esito ripresa persistito. */
fun main() {
    val partial = GoogleHealthRawReadResult(GoogleHealthRawReadState.NETWORK_ERROR, null, null, 1, false, "parziale", true, 2)
    val ok = GoogleHealthRawReadResult(GoogleHealthRawReadState.OK, null, null, 3, false, "ok", false, null)
    val now = 1_800_000_000_000L
    val day = 24L*60*60*1000
    // Round-trip con istante
    val r = GoogleHealthRawResumeOutcomeStore.serializeOutcome(partial, ok, now)
    val rec = GoogleHealthRawResumeOutcomeStore.parseOutcomeRecord(r)
    check(rec != null && rec.createdEpochMillis == now && rec.text.contains("COMPLETATA")) { "round-trip istante: $r" }
    // Formato 423 senza istante: leggibile, istante ignoto
    val rOld = GoogleHealthRawResumeOutcomeStore.serializeOutcome(partial, ok)
    val recOld = GoogleHealthRawResumeOutcomeStore.parseOutcomeRecord(rOld)
    check(recOld != null && recOld.createdEpochMillis == 0L) { "pre-425 istante ignoto" }
    // Istante illeggibile = ignoto, record non scartato
    val recBad = GoogleHealthRawResumeOutcomeStore.parseOutcomeRecord(rOld + "|abc")
    check(recBad != null && recBad.createdEpochMillis == 0L) { "istante illeggibile ignoto" }
    // pickFresh: fresco mostrato, stantio non mostrato come attuale ma dichiarato
    check(GoogleHealthRawResumeOutcomeRestore.pickFresh(false, null, recOld.text, 0, null, 0, now) == recOld.text) { "ignoto mai stantio" }
    check(GoogleHealthRawResumeOutcomeRestore.pickFresh(false, null, rec.text, now, null, 0, now + 6*day) == rec.text) { "fresco 6 giorni" }
    val stale = GoogleHealthRawResumeOutcomeRestore.pickFresh(false, null, rec.text, now, null, 0, now + 7*day)
    check(stale != null && stale.contains("STANTIO")) { "stantio dichiarato: $stale" }
    // Slot fresco vince su stantio
    check(GoogleHealthRawResumeOutcomeRestore.pickFresh(false, null, "BREVE", now, "STORICO", now - 8*day, now) == "BREVE") { "fresco vince su stantio" }
    // Sessione vince sempre
    check(GoogleHealthRawResumeOutcomeRestore.pickFresh(true, "SESSIONE", rec.text, now, null, 0, now + 9*day) == "SESSIONE") { "sessione vince" }
    check(GoogleHealthRawResumeOutcomeRestore.pickFresh(true, null, rec.text, now, null, 0, now + 9*day) == null) { "sessione nulla non resuscita" }
    println("RawResumeOutcomeAge425Check OK")
}
