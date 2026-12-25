import it.evoluzione.evo4.ui.impostazioni.*

/**
 * Lotto 571 (audit A12): il Profilo dichiara l'eta' calcolata dall'anno
 * di nascita e USA il campo Vita nel rapporto vita/altezza; valori
 * assenti o implausibili = nessuna riga inventata.
 */
fun main() {
    check(profileAgeYears(1987, 2026) == 39) { "eta' 1987 nel 2026 = 39" }
    check(profileAgeYears(null, 2026) == null) { "anno assente: eta' null" }
    check(profileAgeYears(1900, 2026) == null) { "eta' implausibile: null" }
    check(profileAgeYears(2020, 2026) == null) { "eta' sotto soglia: null" }

    check(waistHeightRatioText(100, 169) == "0,59") { "vita/altezza 100/169 = 0,59: ${waistHeightRatioText(100, 169)}" }
    check(waistHeightRatioText(null, 169) == null) { "vita assente: rapporto null" }
    check(waistHeightRatioText(100, null) == null) { "altezza assente: rapporto null" }
    check(waistHeightRatioText(30, 169) == null) { "rapporto implausibile: null" }

    val full = buildImpostazioni(
        EvoSettings(heightCm = 169, birthYear = 1987, sex = "M", waistCm = 100),
        currentYear = 2026,
    )
    check(full.profileText.contains("nato nel 1987 · 39 anni")) { "profilo con eta': ${full.profileText}" }
    check(full.profileText.contains("vita 100 cm") && full.profileText.contains("vita/altezza 0,59")) {
        "profilo con rapporto vita/altezza: ${full.profileText}" }

    val bare = buildImpostazioni(EvoSettings(), currentYear = 2026)
    check(!bare.profileText.contains("anni") && !bare.profileText.contains("vita/altezza")) {
        "profilo senza anno/vita: nessuna riga inventata: ${bare.profileText}" }

    println("ProfileAgeWaist571Check OK: eta' 39 da 1987 nel 2026, rapporto vita/altezza 0,59 da 100/169, assenze oneste")
}
