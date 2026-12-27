package it.roadpilot.car

import androidx.car.app.hardware.common.CarValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VehicleHostValueTest {
    private val t = 20_000L
    private fun sample(field: VehicleField, n: Float?, status: Int = CarValue.STATUS_SUCCESS) =
        VehicleHostValue(field, status, n, t)

    @Test fun onlySuccessfulFinitePercentagesAreShown() {
        assertEquals("Carburante: 41%", sample(VehicleField.FUEL, 41f).display(t))
        assertEquals("Carburante: dato non valido", sample(VehicleField.FUEL, 101f).display(t))
        assertEquals("Carburante: dato non valido", sample(VehicleField.FUEL, Float.NaN).display(t))
        assertEquals("Carburante: dato non valido", sample(VehicleField.FUEL, null).display(t))
    }

    @Test fun unsupportedHostDoesNotExposeAStaleOrPretendValue() {
        val n = sample(VehicleField.RANGE, 42f, CarValue.STATUS_UNIMPLEMENTED)
        assertEquals("Autonomia stimata: non supportato dall'host", n.display(t))
        assertNull(n.expiresAt())
        val s = sample(VehicleField.SPEED, 1f, CarValue.STATUS_UNAVAILABLE)
        assertEquals("Velocità veicolo: non disponibile", s.display(t))
    }

    @Test fun reverseUsesMagnitudeAndDisplayExpiresOnMonotonicReceiptTime() {
        val r = sample(VehicleField.SPEED, -10f)
        assertEquals("Velocità veicolo: 36 km/h", r.display(t + 7_999))
        assertEquals("Velocità veicolo: dato non aggiornato", r.display(t + 8_000))
        assertEquals("Velocità veicolo: dato non aggiornato", r.display(t - 1))
        assertEquals("Velocità veicolo: dato non valido", sample(VehicleField.SPEED, 200f).display(t))
    }

    @Test fun odometerKilometresAreNotDividedAsIfTheyWereMetres() {
        assertEquals("Odometro: 4128,5 km", sample(VehicleField.ODOMETER, 4128.5f).display(t))
        assertEquals("Autonomia stimata: 214,0 km", sample(VehicleField.RANGE, 214_000f).display(t))
        assertEquals("Odometro: dato non valido", sample(VehicleField.ODOMETER, -1f).display(t))
    }

    @Test fun callbacksFromClosedOrReplacedRegistrationsAreIgnored() {
        val g = VehicleSessionGate()
        val a = g.open()
        assertTrue(g.accepts(a))
        g.close()
        assertFalse(g.accepts(a))
        val b = g.open()
        assertFalse(g.accepts(a))
        assertTrue(g.accepts(b))
        val c = g.open()
        assertFalse(g.accepts(b))
        assertTrue(g.accepts(c))
    }
}
