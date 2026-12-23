import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeStore

/** Passo 423 (fronte 1): l'esito della ripresa dichiarato (422) PERSISTE tra riavvii. */
fun main() {
    val partial = GoogleHealthRawReadResult(GoogleHealthRawReadState.NETWORK_ERROR, null, null, 1, false, "parziale", true, 2)
    val ok = GoogleHealthRawReadResult(GoogleHealthRawReadState.OK, null, null, 3, false, "ok", false, null)
    val partialAgain = GoogleHealthRawReadResult(GoogleHealthRawReadState.NETWORK_ERROR, null, null, 2, false, "p2", true, 3)
    val failed = GoogleHealthRawReadResult(GoogleHealthRawReadState.NETWORK_ERROR, null, null, 1, false, "f", false, null)

    check(GoogleHealthRawResumeOutcomeStore.serializeOutcome(null, ok) == null) { "senza ripresa nessun record" }
    val r1 = GoogleHealthRawResumeOutcomeStore.serializeOutcome(partial, ok)
    check(r1 != null && GoogleHealthRawResumeOutcomeStore.parseOutcomeText(r1)!!.contains("COMPLETATA")) { "round-trip completata: $r1" }
    val r2 = GoogleHealthRawResumeOutcomeStore.serializeOutcome(partial, partialAgain)
    check(r2 != null && GoogleHealthRawResumeOutcomeStore.parseOutcomeText(r2)!!.contains("PARZIALE")) { "round-trip parziale: $r2" }
    val r3 = GoogleHealthRawResumeOutcomeStore.serializeOutcome(partial, failed)
    check(r3 != null && GoogleHealthRawResumeOutcomeStore.parseOutcomeText(r3)!!.contains("FALLITA")) { "round-trip fallita: $r3" }
    check(GoogleHealthRawResumeOutcomeStore.parseOutcomeText(null) == null) { "null" }
    check(GoogleHealthRawResumeOutcomeStore.parseOutcomeText("v9|COMPLETATA|2|3|0|x") == null) { "versione guasta" }
    check(GoogleHealthRawResumeOutcomeStore.parseOutcomeText("v1|PARZIALE|2|3|0|testo PARZIALE") == null) { "parziale senza pagina fallimento" }
    check(GoogleHealthRawResumeOutcomeStore.parseOutcomeText("v1|COMPLETATA|2|3|5|testo COMPLETATA") == null) { "completata con pagina fallimento" }
    check(GoogleHealthRawResumeOutcomeStore.parseOutcomeText("v1|COMPLETATA|2|3|0|testo diverso") == null) { "testo senza tipo" }
    println("RawResumeOutcomeStore423Check OK")
}
