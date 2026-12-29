import it.evoluzione.evo4.ui.altro.*

/**
 * Lotto 942 (sezione B, rimozione 9c, scheda n. 24): rimozione
 * Prove (pacchetto ui/prove, famiglia QA interna).
 * Il catalogo Altro non deve piu' contenere le voci «Tracciabilita'
 * prove», «Piano di collaudo», «Checklist verifica remota» ne' le
 * rotte «prove», «pianocollaudo», «checklistremota».
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Tracciabilita' prove" }) {
        "voce Tracciabilita' prove ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { it.label == "Piano di collaudo" }) {
        "voce Piano di collaudo ancora nel catalogo Altro"
    }
    check(s.entries.none { it.label == "Checklist verifica remota" }) {
        "voce Checklist verifica remota ancora nel catalogo Altro"
    }
    check(s.entries.none { routeFor(it) in listOf("prove", "pianocollaudo", "checklistremota") }) {
        "rotte prove ancora presenti nel catalogo Altro"
    }
    check(s.entries.size == 24) { "catalogo Altro atteso a 25 voci dopo la rimozione: ${s.entries.size}" }
    check(s.entries.map { it.label }.take(3) == listOf("Evoluzione", "Storici", "Impostazioni")) {
        "testa del catalogo invariata: ${s.entries.map { it.label }.take(3)}"
    }
    println("RimozioneProve942Check OK")
}
