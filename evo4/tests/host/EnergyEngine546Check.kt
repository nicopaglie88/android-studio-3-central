import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.impostazioni.*

/**
 * Lotto 546 (dettatura Nicola 2026-12-25 09:08, motore dispendio in
 * tempo reale): (a) riscontro Katch-McArdle dalla massa magra BIA
 * reale — 370 + 21,6 x magra — con delta verso Mifflin dichiarato nel
 * bilancio; senza grasso reale o fuori range: nessun riscontro;
 * (b) profilo con VITA opzionale: parse/serialize/save, mai
 * precompilata, mai richiesta per il BMR; salvataggio profilo senza
 * campo vita conserva il valore salvato.
 */
fun main() {
    // (a) Katch: 89 kg, grasso 31,7% -> magra 60,787 kg -> 370+1313,0 = 1683,0
    val katch = katchMcArdleBmr(89.0, 31.7)
    check(katch != null && kotlin.math.abs(katch - (370.0 + 21.6 * 89.0 * 0.683)) < 0.01) { "Katch da BIA reale: $katch" }
    check(katchMcArdleBmr(89.0, null) == null) { "senza grasso: nessun riscontro inventato" }
    check(katchMcArdleBmr(null, 31.7) == null) { "senza peso: nessun riscontro" }
    check(katchMcArdleBmr(89.0, 0.0) == null) { "grasso 0 (impedenza fallita): nessun riscontro" }
    check(katchMcArdleBmr(89.0, 80.0) == null) { "grasso fuori range: nessun riscontro" }

    // Bilancio con riscontro: Mifflin resta il BMR del motore (1818,75)
    val bal = computeEnergyBalance(89.0, 179, 1987, "M", "2026-12-25", 720, 800.0, fatPercent = 31.7)
    check(bal != null && kotlin.math.abs(bal.bmrKcal - 1818.75) < 0.01) { "BMR motore = Mifflin: $bal" }
    check(bal != null && bal.katchBmrKcal != null && kotlin.math.abs(bal.katchBmrKcal!! - katch!!) < 0.01) {
        "riscontro Katch nel bilancio: $bal" }
    check(bal != null && bal.katchDeltaKcal != null && kotlin.math.abs(bal.katchDeltaKcal!! - (katch!! - 1818.75)) < 0.01) {
        "delta Katch-Mifflin dichiarato: $bal" }
    val balNoFat = computeEnergyBalance(89.0, 179, 1987, "M", "2026-12-25", 720, 800.0)
    check(balNoFat != null && balNoFat.katchBmrKcal == null && balNoFat.katchDeltaKcal == null) {
        "senza BIA: bilancio valido, riscontro assente dichiarato: $balNoFat" }

    // (b) vita: default null (mai precompilata), round-trip, validazione
    check(EvoSettings().waistCm == null) { "vita vuota di default" }
    check(parseWaistCm("") == (true to null)) { "vita vuota valida (opzionale)" }
    check(parseWaistCm("100") == (true to 100)) { "vita 100 cm valida" }
    check(!parseWaistCm("20").first && !parseWaistCm("300").first && !parseWaistCm("abc").first) {
        "vita fuori range/non numerica rifiutata" }
    val prof = EvoSettings(heightCm = 179, birthYear = 1987, sex = "M", waistCm = 100)
    check(parseSettings(serializeSettings(prof)) == prof) { "round-trip profilo con vita" }
    check(parseSettings(serializeSettings(EvoSettings())) == EvoSettings()) { "round-trip default invariato" }
    check(parseSettings("heightCm=179\nsex=M").waistCm == null) { "serializzazioni vecchie senza vita: vita resta null" }

    val store = object : SettingsStore {
        var raw: String? = null
        override fun readRaw(): String? = raw
        override fun writeRaw(raw: String) { this.raw = raw }
    }
    val (ok1, st1) = saveProfile(store, "179", "1987", "M", "100")
    check(ok1 && parseSettings(store.raw).waistCm == 100 && st1.profileText.contains("vita 100 cm")) {
        "saveProfile persiste la vita e la dichiara: ${st1.profileText}" }
    val (ok2, _) = saveProfile(store, "179", "1987", "M")
    check(ok2 && parseSettings(store.raw).waistCm == 100) { "saveProfile senza campo vita: valore conservato" }
    val (ok3, _) = saveProfile(store, "179", "1987", "M", "20")
    check(!ok3 && parseSettings(store.raw).waistCm == 100) { "vita fuori range: rifiutata, nulla scritto" }
    val (ok4, _) = saveProfile(store, "179", "1987", "M", "")
    check(ok4 && parseSettings(store.raw).waistCm == null) { "vita svuotata esplicitamente: cancellata" }

    println("EnergyEngine546Check OK: Katch-McArdle da BIA reale come riscontro con delta, profilo con vita opzionale (parse/save/round-trip, mai precompilata, conservazione senza campo)")
}
