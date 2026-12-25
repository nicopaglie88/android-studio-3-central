import it.evoluzione.evo4.ui.misura.*
import it.evoluzione.evo4.ui.notifiche.*

/**
 * Lotto 556 — propagazione della regola bozza locale del lotto 554
 * (guasto provato sul campo 2026-12-25 sulla build 852: i campi
 * cancellavano il testo non salvato quando lo stato salvato veniva
 * ripubblicato) alle altre due schermate con la stessa classe di guasto:
 * - Misura/Acqua: campi legati a remember(state.weightKg/waterLiters) —
 *   sequenza guida: digita il peso -> il salvataggio dell'acqua ricarica
 *   lo snapshot e ripubblica lo stato -> il peso digitato RESTA; poi
 *   «Salva pesata» produce il record reale dai valori della bozza.
 * - Notifiche: campi orari legati a remember(prefs.quietStartMin/End) —
 *   sequenza guida: digita l'inizio -> un toggle ripubblica le prefs ->
 *   l'orario digitato RESTA; «Salva orari silenziosi» lo applica.
 */
fun main() {
    // --- Misura: bozza iniziale vuota, come da disegno schermata ---
    val misura0 = draftsFromMisuraState(MisuraState("2026-12-25", 88.8, 1.25))
    check(misura0.weight == "" && misura0.waterMl == "") { "bozza Misura iniziale deve essere vuota: $misura0" }

    // Digita peso e acqua, poi lo stato salvato viene ripubblicato
    // (snapshot ricaricato con valori diversi): la bozza vince.
    val misuraTyped = misura0.copy(weight = "88,4", waterMl = "250")
    val misuraAfter = misuraDraftsAfterSavedState(misuraTyped, MisuraState("2026-12-25", 90.1, 1.5))
    check(misuraAfter == misuraTyped) { "bozza Misura sovrascritta dallo stato ripubblicato: $misuraAfter" }

    // Il salvataggio usa la bozza: record reali con la semantica esistente.
    val wRec = weightRecord("2026-12-25", misuraAfter.weight)
    check(wRec != null && wRec.valueNumeric == 88.4 && wRec.parameterCode == WEIGHT_CODE) { "record peso da bozza errato: $wRec" }
    val aRec = waterRecord("2026-12-25", 1.25, misuraAfter.waterMl)
    check(aRec != null && aRec.valueNumeric == 1.5 && aRec.parameterCode == WATER_CODE) { "record acqua da bozza errato: $aRec" }

    // --- Notifiche: bozza iniziale dai valori salvati ---
    val prefs = NotificationPrefs(quietEnabled = true, quietStartMin = 22 * 60, quietEndMin = 7 * 60)
    val notif0 = draftsFromPrefs(prefs)
    check(notif0.quietStart == "22:00" && notif0.quietEnd == "07:00") { "bozza Notifiche iniziale errata: $notif0" }

    // Digita il nuovo inizio, poi le prefs vengono ripubblicate (toggle
    // categoria): la bozza vince; la fine resta quella digitata/salvata.
    val notifTyped = notif0.copy(quietStart = "23:30")
    val notifAfter = notificheDraftsAfterSavedState(notifTyped, prefs.copy(quietStartMin = 21 * 60))
    check(notifAfter == notifTyped) { "bozza Notifiche sovrascritta dalle prefs ripubblicate: $notifAfter" }

    // «Salva orari silenziosi» applica la bozza con il parse esistente.
    check(parseMinuteOfDay(notifAfter.quietStart) == 23 * 60 + 30) { "parse inizio da bozza errato" }
    check(parseMinuteOfDay(notifAfter.quietEnd) == 7 * 60) { "parse fine da bozza errato" }

    println("FIELD-DRAFT-556 OK")
}
