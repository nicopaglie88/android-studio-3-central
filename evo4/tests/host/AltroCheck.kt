import it.evoluzione.evo4.ui.altro.*

/**
 * Verifica host sezione Altro: catalogo SPEC §2.8 completo in ordine,
 * solo Evoluzione disponibile con rotta reale, testata da fatti locali.
 */
fun main() {
    val empty = buildAltroState(localDays = 0, planCount = 0)
    check(empty.entries.map { it.label } == listOf(
        "Evoluzione", "Storici", "Impostazioni", "Backup / Export", "Aggiornamenti", "Account", "Allegati", "Notifiche", "Sicurezza", "Cancellazione guidata", "Diagnostica", "Registro modifiche", "Misure personalizzate", "Pianificazione settimanale", "Sostituzioni e storico", "Cardio", "OCR schede", "OCR etichette", "Barcode", "Copia pasti e template", "Ricerca alimenti", "Dimagrimento", "Grafici", "Granularita' Health Connect", "Storico e sync Health Connect", "Freschezza globale", "Accessibilita'", "Personalizzazione", "Carico percepito", "Formule", "Stato sync unico", "Guida diario da chat", "Prove screenshot", "Flussi maestro", "Porte di accettazione", "Widget e scorciatoie", "Tracciabilita' prove", "Piano di collaudo", "Checklist verifica remota")) {
        "ordine catalogo SPEC 2.8 + Account + Allegati + Notifiche + Sicurezza + Cancellazione + Diagnostica + Registro + MisurePers + Pianificazione + Sostituzioni + Cardio + OCR + OcrEtichette + Barcode + CopiaPasti + RicercaAlimenti + Dimagrimento + Grafici + HcGranularita + HcSync + Freschezza: ${empty.entries.map { it.label }}"
    }
    check(empty.entries.count { it.available } == 39 && routeFor(empty.entries[0]) == "evoluzione" && routeFor(empty.entries[1]) == "storici" && routeFor(empty.entries[2]) == "impostazioni" && routeFor(empty.entries[3]) == "backup" && routeFor(empty.entries[4]) == "aggiornamenti" && routeFor(empty.entries[5]) == "account" && routeFor(empty.entries[6]) == "allegati" && routeFor(empty.entries[7]) == "notifiche" && routeFor(empty.entries[8]) == "sicurezza" && routeFor(empty.entries[9]) == "cancellazione" && routeFor(empty.entries[10]) == "diagnostica" && routeFor(empty.entries[11]) == "registro" && routeFor(empty.entries[12]) == "misurepers" && routeFor(empty.entries[13]) == "pianificazione" && routeFor(empty.entries[14]) == "sostituzioni" && routeFor(empty.entries[15]) == "cardio" && routeFor(empty.entries[16]) == "ocr" && routeFor(empty.entries[17]) == "ocrlabel" && routeFor(empty.entries[18]) == "barcode" && routeFor(empty.entries[19]) == "copiapasti" && routeFor(empty.entries[20]) == "foodsearch" && routeFor(empty.entries[21]) == "dimagrimento" && routeFor(empty.entries[22]) == "grafici" && routeFor(empty.entries[23]) == "hcgranularita" && routeFor(empty.entries[24]) == "hcsync" && routeFor(empty.entries[25]) == "freschezza" && routeFor(empty.entries[26]) == "accessibilita" && routeFor(empty.entries[27]) == "personalizzazione" && routeFor(empty.entries[28]) == "carico" && routeFor(empty.entries[29]) == "formule" && routeFor(empty.entries[30]) == "statosync" && routeFor(empty.entries[31]) == "guidachat" && routeFor(empty.entries[32]) == "screenshotqa" && routeFor(empty.entries[33]) == "flussimaestro" && routeFor(empty.entries[34]) == "accettazione" && routeFor(empty.entries[35]) == "widget" && routeFor(empty.entries[36]) == "prove" && routeFor(empty.entries[37]) == "pianocollaudo" && routeFor(empty.entries[38]) == "checklistremota") {
        "tutte e 39 le voci disponibili con rotta reale: ${empty.entries}"
    }
    check(empty.headerText.contains("Nessun dato locale")) { "header vuoto: ${empty.headerText}" }

    val withData = buildAltroState(localDays = 69, planCount = 2)
    check(withData.headerText == "Dati locali: 69 giorni · 2 schede") { "header dati: ${withData.headerText}" }

    val onlyPlans = buildAltroState(localDays = 0, planCount = 1)
    check(onlyPlans.headerText.contains("Schede locali: 1")) { "header solo schede: ${onlyPlans.headerText}" }

    val onlyDays = buildAltroState(localDays = 3, planCount = 0)
    check(onlyDays.headerText.contains("nessuna scheda")) { "header solo giorni: ${onlyDays.headerText}" }

    val clamped = buildAltroState(localDays = -5, planCount = -1)
    check(clamped.headerText == empty.headerText) { "negativi clampati a 0: ${clamped.headerText}" }

    println("AltroCheck OK: catalogo 5 voci SPEC 2.8 + Account + Allegati + Notifiche + Sicurezza + Cancellazione + Diagnostica + Registro + MisurePers + Pianificazione + Sostituzioni + Cardio + OCR + OcrEtichette + Barcode + CopiaPasti + RicercaAlimenti + Dimagrimento + Grafici + HcGranularita + HcSync + Freschezza + Accessibilita + Personalizzazione + CaricoPercepito + Formule + StatoSyncUnico + GuidaChat + ProveScreenshot + FlussiMaestro + PorteAccettazione + WidgetScorciatoie + TracciabilitaProve + PianoCollaudo in ordine, tutte e 38 con rotta reale, header vuoto/69 giorni+2 schede/solo schede/solo giorni, negativi clampati")
}
