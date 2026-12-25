import it.evoluzione.evo4.data.health.HealthConnectPermissionRequest
import it.evoluzione.evo4.data.health.HealthConnectPlan
import it.evoluzione.evo4.data.health.HcAvailability
import it.evoluzione.evo4.ui.evoluzione.currentEvoluzioneState

/**
 * Verifica host richiesta permessi Health Connect (passo 29): il launcher
 * ha senso solo con HC disponibile e permessi mancanti; l'esito è calcolato
 * dai permessi realmente concessi (piena/parziale/nessuna), mai collegata
 * con concessione parziale; stato UI coerente (pulsante visibile/nascosto).
 */
fun main() {
    val all = HealthConnectPlan.READ_PERMISSIONS
    val oneMissing = all - "android.permission.health.READ_STEPS"
    val missingSet = setOf("android.permission.health.READ_STEPS")

    check(HealthConnectPermissionRequest.permissionsToRequest() == all) { "permessi richiesti = piano sola lettura" }
    check(HealthConnectPermissionRequest.permissionsToRequest().size == 12) { "12 permessi" }

    // canRequest: solo AVAILABLE + mancanti.
    check(HealthConnectPermissionRequest.canRequest(HcAvailability.AVAILABLE, missingSet)) { "disponibile+mancanti = richiedibile" }
    check(!HealthConnectPermissionRequest.canRequest(HcAvailability.AVAILABLE, emptySet())) { "tutti concessi = nulla da chiedere" }
    check(!HealthConnectPermissionRequest.canRequest(HcAvailability.UNAVAILABLE, missingSet)) { "non disponibile = launcher inutile" }
    check(!HealthConnectPermissionRequest.canRequest(HcAvailability.UPDATE_REQUIRED, missingSet)) { "update = launcher inutile" }

    // Testo pulsante con conteggio; nascosto quando non richiedibile.
    check(HealthConnectPermissionRequest.requestText(HcAvailability.AVAILABLE, missingSet)
        ?.contains("1 di 12 mancanti") == true) { "testo conteggio" }
    check(HealthConnectPermissionRequest.requestText(HcAvailability.AVAILABLE, emptySet()) == null) { "testo null se completo" }
    check(HealthConnectPermissionRequest.requestText(HcAvailability.UNAVAILABLE, missingSet) == null) { "testo null se non disponibile" }

    // Esiti dalla concessione reale.
    check(HealthConnectPermissionRequest.missingAfterResult(all).isEmpty()) { "tutti concessi = 0 mancanti" }
    check(HealthConnectPermissionRequest.missingAfterResult(oneMissing) == missingSet) { "parziale = 1 mancante" }
    check(HealthConnectPermissionRequest.isConnectedAfterResult(HcAvailability.AVAILABLE, all)) { "piena = collegata" }
    check(!HealthConnectPermissionRequest.isConnectedAfterResult(HcAvailability.AVAILABLE, oneMissing)) { "parziale != collegata" }
    check(!HealthConnectPermissionRequest.isConnectedAfterResult(HcAvailability.UNAVAILABLE, all)) { "non disponibile != collegata" }
    check(HealthConnectPermissionRequest.outcomeText(HcAvailability.AVAILABLE, all).contains("collegata")) { "esito piena" }
    check(HealthConnectPermissionRequest.outcomeText(HcAvailability.AVAILABLE, oneMissing).contains("mancano ancora 1 di 12")) { "esito parziale" }
    check(HealthConnectPermissionRequest.outcomeText(HcAvailability.AVAILABLE, emptySet()).contains("Nessun permesso")) { "esito nessuna" }
    check(HealthConnectPermissionRequest.outcomeText(HcAvailability.UNAVAILABLE, emptySet()).contains("non disponibile")) { "esito non disponibile" }

    // Stato UI: pulsante visibile solo quando richiedibile.
    val uiReq = currentEvoluzioneState(5, null, hcCanRequestPermissions = true,
        hcRequestText = HealthConnectPermissionRequest.requestText(HcAvailability.AVAILABLE, missingSet))
    check(uiReq.hcCanRequestPermissions && uiReq.hcRequestText != null) { "UI pulsante visibile" }
    val uiDone = currentEvoluzioneState(5, null)
    check(!uiDone.hcCanRequestPermissions && uiDone.hcRequestText == null) { "UI default pulsante nascosto" }

    println("HealthConnectPermissionCheck OK: launcher solo AVAILABLE+mancanti, richiesti gli 12 READ del piano, esiti piena/parziale(1 di 12)/nessuna/non-disponibile onesti, parziale mai collegata, UI pulsante visibile solo se richiedibile")
}
