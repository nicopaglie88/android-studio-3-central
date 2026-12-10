package it.roadpilot.vehicle

/** Vehicle profile based on the owner's declared trim/year and identifiers.
 * These identifiers are recorded for diagnostics; they do not imply an OEM control API.
 */
data class Mg3HybridPlusProfile(
    val model: String = "MG3 Hybrid+",
    val trim: String = "Luxury",
    val modelYear: Int = 2026,
    val infotainmentMainframe: String = "RXW_ZP22MY25CR_FICM_PGL4.2.9_MAP_SECURE_20250616_R",
    val communicationModule: String = "YCTSRAP011Z3S",
    val hasHeatedFrontSeats: Boolean = true,
    val hasHeatedSteeringWheel: Boolean = true,
    val hasAndroidAuto: Boolean = true,
    val has10_25InchInfotainment: Boolean = true,
    val oemClimateControlApiVerified: Boolean = false,
    val hybridTelemetryApiVerified: Boolean = false,
) {
    val compatibilitySummary: String
        get() = "Hardware confermato da allestimento; API OEM non verificate"

    companion object {
        val OWNER_VEHICLE = Mg3HybridPlusProfile()
    }
}
