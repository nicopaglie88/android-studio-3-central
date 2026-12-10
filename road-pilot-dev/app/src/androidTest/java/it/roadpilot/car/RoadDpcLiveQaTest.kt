package it.roadpilot.car

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.roadpilot.ui.DpcNationalStatus
import it.roadpilot.ui.WeatherDevCity
import it.roadpilot.ui.loadDpcNationalDev
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.ZoneId

/** Only invoked by an explicitly tagged private canary, never by the offline suite. */
@RunWith(AndroidJUnit4::class)
class RoadDpcLiveQaTest {
    @Test fun publicFixedCityCanReadTheCurrentNationalBulletin() {
        assertEquals("it.roadpilot.cloudroutingdev.weathercarqa",
            InstrumentationRegistry.getInstrumentation().targetContext.packageName)
        val now = Instant.now()
        val r = runBlocking { loadDpcNationalDev(WeatherDevCity.VERONA, now) }
        assertTrue("No current unambiguous DPC bulletin available at verification time",
            r is DpcNationalStatus.Published)
        val result = r as DpcNationalStatus.Published
        assertEquals(now.atZone(ZoneId.of("Europe/Rome")).toLocalDate(), result.date)
        val rows = roadDpcNationalPane("Verona", now, result, false).pane.rows
        assertEquals("Verona · zona DPC", rows[0].title?.toCharSequence()?.toString())
        assertTrue(rows[0].texts.any { it.toCharSequence().toString().startsWith("Protezione Civile · emissione ") })
        assertEquals("Dato di zona, non della singola strada", rows[2].texts.single().toCharSequence().toString())
    }
}
