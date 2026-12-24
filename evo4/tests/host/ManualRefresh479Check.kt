import it.evoluzione.evo4.ui.evoluzione.*
/** Passo 479: tasto «Aggiorna» entrambi i canali — canali, contratto segnalino, stati onesti, prova di aggiornamento. */
fun main() {
    check(ManualRefreshLogic.CHANNELS == listOf(RefreshChannel.GOOGLE_HEALTH, RefreshChannel.ZEPP)) { "canali: entrambi, Google+Zepp" }
    val payload = ManualRefreshLogic.signalPayload("2026-12-24T07:00:00Z")
    check(payload.contains("\"google_health\"") && payload.contains("\"zepp\"")) { "payload segnalino con entrambi i canali: $payload" }
    check(payload.contains("2026-12-24T07:00:00Z") && payload.contains("evo4_app")) { "payload con istante e fonte: $payload" }
    val reg = ManualRefreshLogic.statusText(RefreshSignalOutcome.REGISTERED, "2026-12-24T07:00:00Z", true)
    check(reg.contains("Richiesta registrata") && reg.contains("Non ancora aggiornato")) { "REGISTERED mai 'aggiornato': $reg" }
    val nc = ManualRefreshLogic.statusText(RefreshSignalOutcome.NOT_CONFIGURED, "2026-12-24T07:00:00Z", true)
    check(nc.contains("NON e' stata registrata") && nc.contains("non innescato")) { "NOT_CONFIGURED onesto: $nc" }
    check(!nc.contains("Richiesta registrata")) { "NOT_CONFIGURED non deve sembrare registrato" }
    val ne = ManualRefreshLogic.statusText(RefreshSignalOutcome.NETWORK_ERROR, "2026-12-24T07:00:00Z", false)
    check(ne.contains("rete") && ne.contains("non e' partita")) { "NETWORK_ERROR distinto: $ne" }
    check(ne.contains("non avviata")) { "senza lettore HC lo stato lo dichiara: $ne" }
    check(ManualRefreshLogic.isUpdated("2026-12-24T07:00:00Z", "2026-12-24T07:05:00Z")) { "posteriore = aggiornato" }
    check(!ManualRefreshLogic.isUpdated("2026-12-24T07:00:00Z", "2026-12-24T07:00:00Z")) { "uguale = non aggiornato" }
    check(!ManualRefreshLogic.isUpdated("2026-12-24T07:00:00Z", "2026-12-24T06:59:00Z")) { "anteriore = non aggiornato" }
    check(!ManualRefreshLogic.isUpdated(null, "2026-12-24T07:05:00Z")) { "senza richiesta mai aggiornato" }
    check(!ManualRefreshLogic.isUpdated("2026-12-24T07:00:00Z", null)) { "senza lettura mai aggiornato" }
    check(ManualRefreshLogic.updatedText("2026-12-24T07:05:00Z").startsWith("Aggiornato:")) { "testo aggiornato solo con prova" }
    val st = buildEvoluzioneState(emptyList(), null, 0, manualRefreshText = nc)
    check(st.manualRefreshText == nc && !st.manualRefreshRunning) { "stato UI porta il testo del tasto" }
    println("ManualRefresh479Check OK")
}
