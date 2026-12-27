package it.roadpilot.car

import androidx.car.app.hardware.common.CarValue
import java.util.Locale
import kotlin.math.abs

/** Values from the projected host only. No fallback to phone GPS, weather, or stored MG3 details. */
internal enum class VehicleField(val label: String, val maxAgeMs: Long) {
    FUEL("Carburante", 120_000),
    RANGE("Autonomia stimata", 120_000),
    SPEED("Velocità veicolo", 8_000),
    ODOMETER("Odometro", 120_000)
}

internal class VehicleSessionGate {
    private var sequence = 0L
    private var active: Long? = null
    fun open(): Long = (++sequence).also { active = it }
    fun close() { active = null }
    fun accepts(ticket: Long): Boolean = ticket == active
}

internal data class VehicleHostValue(
    val field: VehicleField,
    val status: Int,
    val number: Float?,
    val receivedMs: Long
) {
    fun expiresAt(): Long? = sanitized()?.let {
        if (receivedMs < 0 || receivedMs > Long.MAX_VALUE - field.maxAgeMs) null
        else receivedMs + field.maxAgeMs
    }

    private fun sanitized(): Float? {
        val n = number?.takeIf { it.isFinite() } ?: return null
        if (status != CarValue.STATUS_SUCCESS) return null
        val valid = when (field) {
            VehicleField.FUEL -> n in 0f..100f
            VehicleField.RANGE -> n in 0f..3_000_000f
            VehicleField.SPEED -> abs(n) <= 120f
            VehicleField.ODOMETER -> n in 0f..5_000_000f
        }
        return n.takeIf { valid }
    }

    fun display(nowMs: Long): String {
        val prefix = field.label + ": "
        val state = when (status) {
            CarValue.STATUS_UNIMPLEMENTED -> "non supportato dall'host"
            CarValue.STATUS_UNAVAILABLE -> "non disponibile"
            CarValue.STATUS_SUCCESS -> null
            else -> "in attesa"
        }
        if (state != null) return prefix + state
        val n = sanitized() ?: return prefix + "dato non valido"
        val expiry = expiresAt() ?: return prefix + "dato non valido"
        if (nowMs < receivedMs || nowMs >= expiry) return prefix + "dato non aggiornato"
        return prefix + when (field) {
            VehicleField.FUEL -> n.toInt().toString() + "%"
            VehicleField.RANGE -> String.format(Locale.ITALY, "%.1f km", n / 1000f)
            VehicleField.SPEED -> String.format(Locale.ITALY, "%.0f km/h", abs(n) * 3.6f)
            VehicleField.ODOMETER -> String.format(Locale.ITALY, "%.1f km", n)
        }
    }
}
