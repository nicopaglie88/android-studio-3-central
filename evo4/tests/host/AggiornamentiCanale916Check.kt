import it.evoluzione.evo4.data.remote.UpdateChannelLogic

/**
 * Lotto 916 (E98) — RI-ANCORATO dal lotto 997 (E127): il contratto
 * originario (rotta dedicata mai attivata + scaricamento dall'app)
 * e' SUPERATO dal sistema aggiornamenti unico (regola di Nicola
 * 2026-12-31). Questo check resta come guardia storica minima:
 * etichette release e nome file atteso invariati; il contratto
 * vigente e' verificato per intero da AggiornamentiUnico997Check.
 */
fun main() {
    val logic = UpdateChannelLogic
    check(logic.parseReleaseLabel("EVO4-1104") == 1104) { "label 1104" }
    check(logic.parseReleaseLabel(" EVO4-915 ") == 915) { "label con spazi" }
    check(logic.parseReleaseLabel(null) == null) { "label null" }
    check(logic.parseReleaseLabel("1.0.0") == null) { "label senza EVO4" }
    check(logic.expectedFileName(1105) == "EVO4-1105.apk") { "nome file atteso" }
    println("AggiornamentiCanale916Check OK (ri-ancorato 997): label/nome file invariati; contratto vigente = manifesto unico (AggiornamentiUnico997Check)")
}
