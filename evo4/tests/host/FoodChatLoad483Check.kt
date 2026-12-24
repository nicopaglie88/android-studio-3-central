import it.evoluzione.evo4.ui.foodchat.FoodChatLoadLogic
/** Passo 483 (A): la card chat alimenti nel Diario compare SUBITO — ordine di pubblicazione locale->sync->aggiornato e testi di fase onesti e distinti. */
fun main() {
    check(FoodChatLoadLogic.publishOrder == listOf("LOCAL_STATE", "HISTORY_SYNC", "UPDATED_STATE")) { "ordine di pubblicazione: prima lo stato locale, poi la sync, poi l'aggiornato" }
    val init = FoodChatLoadLogic.initialSyncText(42)
    check(init.contains("in corso") && init.contains("42 alimenti") && init.contains("subito utilizzabile")) { "testo iniziale dichiara sync in corso e catalogo locale: $init" }
    val nc = FoodChatLoadLogic.notConnectedText(7)
    check(nc.contains("non collegato") && nc.contains("7 alimenti") && nc != init) { "testo non collegato distinto: $nc" }
    val fail = FoodChatLoadLogic.syncFailedText(0)
    check(fail.contains("non riuscita (rete)") && fail.contains("resta utilizzabile") && fail.contains("0 alimenti")) { "testo sync fallita onesto, catalogo locale dichiarato anche a 0: $fail" }
    check(!fail.contains("non trovato") && !init.contains("non riuscita")) { "mai un guasto di rete presentato come non trovato o come fallimento nella fase iniziale" }
    println("FoodChatLoad483Check OK")
}
