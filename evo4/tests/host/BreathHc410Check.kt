import it.evoluzione.evo4.data.health.HealthConnectPlan

/**
 * Passo 410 (A, fronte 7): respiro Health Connect — permesso nel piano e
 * selezione pura dell'ultimo campione reale: solo fresco (<= 5 min), in
 * banda plausibile (4-60 atti/min), mai futuro; altrimenti null = n.d.
 */
fun main() {
    check("android.permission.health.READ_RESPIRATORY_RATE" in HealthConnectPlan.READ_PERMISSIONS) {
        "permesso respiro nel piano" }
    check(HealthConnectPlan.READ_PERMISSIONS.size == 11) { "11 permessi nel piano" }

    val now = 1_700_000_000L
    fun s(at: Long, rate: Double) = HealthConnectPlan.HcBreathSample(at, rate)

    check(HealthConnectPlan.latestBreathRate(emptyList(), now) == null) { "vuoto = n.d." }
    check(HealthConnectPlan.latestBreathRate(listOf(s(now - 60, 14.0)), now) == 14.0) { "fresco valido" }
    check(HealthConnectPlan.latestBreathRate(listOf(s(now - 300, 15.0)), now) == 15.0) { "esattamente 5 min = valido" }
    check(HealthConnectPlan.latestBreathRate(listOf(s(now - 301, 15.0)), now) == null) { "oltre 5 min = n.d., mai vecchio per buono" }
    check(HealthConnectPlan.latestBreathRate(listOf(s(now + 10, 15.0)), now) == null) { "futuro = scartato" }
    check(HealthConnectPlan.latestBreathRate(listOf(s(now - 10, 3.0)), now) == null) { "sotto banda = scartato" }
    check(HealthConnectPlan.latestBreathRate(listOf(s(now - 10, 61.0)), now) == null) { "sopra banda = scartato" }
    check(HealthConnectPlan.latestBreathRate(listOf(s(now - 10, Double.NaN)), now) == null) { "NaN = scartato" }
    // Il piu' recente VALIDO vince: un campione recente fuori banda non maschera quello buono prima.
    check(HealthConnectPlan.latestBreathRate(listOf(s(now - 120, 13.0), s(now - 10, 99.0)), now) == 13.0) {
        "recente fuori banda non maschera il valido" }
    check(HealthConnectPlan.latestBreathRate(listOf(s(now - 120, 13.0), s(now - 30, 16.5)), now) == 16.5) {
        "il piu' recente valido vince" }
    println("BreathHc410Check OK")
}
