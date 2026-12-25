import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.impostazioni.*

/**
 * Lotto 550 (altezza confermata da Nicola il 2026-12-25, 09:36):
 * il Profilo EVO parte con altezza 169 cm PRECOMPILATA (supersede i
 * 179 cm della guida di gennaio 2027), resta modificabile e
 * cancellabile in modo esplicito; anno di nascita e sesso NON sono
 * precompilati. Con 169 cm il Mifflin di Nicola (89 kg, 39 anni, M)
 * = 890 + 1056,25 - 195 + 5 = 1756,25 kcal, vicino al BMR misurato
 * dalla bilancia (1.741 kcal del 15/12); con 179 cm sarebbe 1818,75.
 */
fun main() {
    check(EvoSettings.PREFILLED_HEIGHT_CM == 169) { "costante precompilata = 169" }
    check(EvoSettings().heightCm == 169) { "default: altezza 169 precompilata" }
    check(EvoSettings().birthYear == null && EvoSettings().sex == null && EvoSettings().waistCm == null) {
        "anno/sesso/vita mai precompilati" }
    check(parseSettings(null).heightCm == 169) { "nessun salvataggio: precompilata 169" }
    check(parseSettings("sex=M").heightCm == 169) {
        "salvataggi vecchi senza altezza: precompilata 169" }
    check(parseSettings("heightCm=").heightCm == null) {
        "altezza svuotata in modo esplicito: resta cancellata (null persistito)" }
    check(parseSettings("heightCm=180").heightCm == 180) { "altezza modificata da Nicola: rispettata" }
    check(parseSettings(serializeSettings(EvoSettings())) == EvoSettings()) { "round-trip default invariato" }

    val bmr = mifflinStJeorBmr(89.0, EvoSettings().heightCm, 39, "M")
    check(bmr != null && kotlin.math.abs(bmr - 1756.25) < 0.01) {
        "Mifflin con 169 cm = 1756,25 (bilancia: 1741): $bmr" }
    check(buildImpostazioni(EvoSettings()).profileText.contains("altezza 169 cm")) {
        "testo profilo dichiara la 169 precompilata" }

    val store = object : SettingsStore {
        var raw: String? = null
        override fun readRaw(): String? = raw
        override fun writeRaw(raw: String) { this.raw = raw }
    }
    val (okClear, _) = saveProfile(store, "", "1987", "M")
    check(okClear && parseSettings(store.raw).heightCm == null) {
        "svuotamento esplicito dal form: altezza cancellata e persistita" }
    val (okSet, _) = saveProfile(store, "169", "1987", "M")
    check(okSet && parseSettings(store.raw).heightCm == 169) { "169 salvata dal form: persiste" }

    println("ProfilePrefill550Check OK: altezza 169 cm precompilata (confermata da Nicola), modificabile/cancellabile con persistenza onesta, anno/sesso/vita mai precompilati, Mifflin 1756,25 vicino al BMR bilancia 1741")
}
