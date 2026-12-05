package it.roadpilot.car

import androidx.car.app.OnDoneCallback
import androidx.car.app.model.Row
import androidx.car.app.serialization.Bundleable
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.roadpilot.ui.ForecastPeriod
import it.roadpilot.ui.WeatherDevCity
import it.roadpilot.ui.WeatherSky
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class RoadWeatherPaneTest {
    private val now = Instant.parse("2026-01-15T17:00:00Z")
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun panelHasThreeReadOnlyHourlyEntriesAndWeatherIcons() {
        val periods = (0L..4L).map { hour -> 
            ForecastPeriod(now.plusSeconds(hour * 3600), now.plusSeconds((hour + 1) * 3600),
                WeatherSky.CLOUDY, 8, 10)
        }
        val rows = roadWeatherPane(context, "Firenze", now, periods).pane.rows
        assertEquals(3, rows.size)
        assertEquals("18:00", rows[0].title?.toCharSequence()?.toString())
        assertNotNull(rows[0].image)
        assertNull(rows[0].onClickDelegate)
    }
    @Test fun unknownLocationNeverShowsExamplesAsRealForecasts() {
        val item = ForecastPeriod(now, now.plusSeconds(3600), WeatherSky.RAIN, 4, 90)
        val rows = roadWeatherPane(context, null, now, listOf(item)).pane.rows
        assertEquals(1, rows.size)
        assertEquals("Previsioni non disponibili", rows[0].title?.toCharSequence()?.toString())
    }
    @Test fun realIntervalIsLabelledWhenHourlyDataIsMissing() {
        val item = ForecastPeriod(now.plusSeconds(3600), now.plusSeconds(10800),
            WeatherSky.UNKNOWN, 4, null)
        val rows = roadWeatherPane(context, "Firenze", now, listOf(item)).pane.rows
        assertEquals(1, rows.size)
        assertEquals("19:00 – 21:00", rows[0].title?.toCharSequence()?.toString())
        assertNull(rows[0].image)
    }
    @Test fun noCityIsReadUntilTheParkedOnlyHostCallback() {
        val delivered = CountDownLatch(1)
        val selected = AtomicReference<WeatherDevCity?>()
        val failure = AtomicReference<Bundleable?>()
        val template = weatherCityTemplate { city -> selected.set(city) }
        val rows = checkNotNull(template.singleList).items.map { it as Row }
        assertEquals(listOf("Firenze", "Verona"), rows.map { it.title?.toCharSequence()?.toString() })
        assertTrue(rows.all { it.onClickDelegate?.isParkedOnly() == true })
        assertNull(selected.get())
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            checkNotNull(rows[1].onClickDelegate).sendClick(object : OnDoneCallback {
                override fun onSuccess(response: Bundleable?) { delivered.countDown() }
                override fun onFailure(response: Bundleable) { failure.set(response); delivered.countDown() }
            })
        }
        assertTrue(delivered.await(5, TimeUnit.SECONDS))
        assertNull(failure.get())
        assertEquals(WeatherDevCity.VERONA, selected.get())
    }
}
