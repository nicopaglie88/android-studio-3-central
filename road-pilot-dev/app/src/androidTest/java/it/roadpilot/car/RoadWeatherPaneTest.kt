package it.roadpilot.car

import androidx.car.app.OnDoneCallback
import androidx.car.app.model.Row
import androidx.car.app.serialization.Bundleable
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.roadpilot.ui.DpcLevel
import it.roadpilot.ui.DpcNationalStatus
import it.roadpilot.ui.ForecastPeriod
import it.roadpilot.ui.WeatherDevCity
import it.roadpilot.ui.WeatherSky
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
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

    @Test fun historicalYellowNeverLooksLikeACurrentNotice() {
        val template = roadDpcHistoryPane(historicalDpcQa)
        val rows = template.pane.rows
        assertEquals(3, rows.size)
        assertEquals("Dati storici del 02/12/2026", rows[0].title?.toCharSequence()?.toString())
        assertTrue(rows[0].texts.map { it.toCharSequence().toString() }
            .contains("Protezione Civile · non attuale"))
        assertEquals("Temporali · Allerta gialla", rows[1].title?.toCharSequence()?.toString())
        assertTrue(rows.all { it.onClickDelegate == null })
    }
    @Test fun historicalPanelKeepsThreeRisksDistinct() {
        val rows = roadDpcHistoryPane(historicalDpcQa).pane.rows
        assertEquals("Idrogeologico · Allerta gialla", rows[1].texts.single().toCharSequence().toString())
        assertEquals("Idraulico · Nessuna allerta", rows[2].title?.toCharSequence()?.toString())
    }
    @Test fun missingBulletinDoesNotImplyNoAlert() {
        val rows = roadDpcHistoryPane(null).pane.rows
        assertEquals(listOf("Bollettino non disponibile"), rows.map { it.title?.toCharSequence()?.toString() })
        assertFalse(rows.single().texts.any { it.toCharSequence().toString().contains("allerta", true) })
    }
    @Test fun historicalPanelUsesSeparateParkedOnlyHostCallback() {
        val delivered = CountDownLatch(1)
        val selected = AtomicReference<String?>()
        val failure = AtomicReference<Bundleable?>()
        val template = weatherCityTemplate(onHistorical = { selected.set("storico") }) { city ->
            selected.set(city.label)
        }
        val rows = checkNotNull(template.singleList).items.map { it as Row }
        assertEquals(listOf("Firenze", "Verona", "Bollettino storico (test)"),
            rows.map { it.title?.toCharSequence()?.toString() })
        assertTrue(rows.all { it.onClickDelegate?.isParkedOnly() == true })
        assertNull(selected.get())
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            checkNotNull(rows[2].onClickDelegate).sendClick(object : OnDoneCallback {
                override fun onSuccess(response: Bundleable?) { delivered.countDown() }
                override fun onFailure(response: Bundleable) { failure.set(response); delivered.countDown() }
            })
        }
        assertTrue(delivered.await(5, TimeUnit.SECONDS))
        assertNull(failure.get())
        assertEquals("storico", selected.get())
    }

    @Test fun nationalBulletinIsNotAnAlertForTheRoadAndExpiresOnNextLocalDay() {
        val status = DpcNationalStatus.Published("Zona di prova", LocalDate.of(2026, 1, 15),
            now.minusSeconds(30), DpcLevel.NONE, DpcLevel.YELLOW, DpcLevel.ORANGE)
        val rows = roadDpcNationalPane("Verona", now, status, loading = false).pane.rows
        assertEquals("Temporali · Allerta gialla", rows[1].title?.toCharSequence()?.toString())
        assertEquals("Dato di zona, non della singola strada", rows[2].texts.single().toCharSequence().toString())
        assertEquals("Bollettino non disponibile",
            roadDpcNationalPane("Verona", now.plusSeconds(86400), status, loading = false)
                .pane.rows.single().title?.toCharSequence()?.toString())
    }

    @Test fun nationalBulletinKeepsAmbiguousAndLoadingSeparate() {
        val rows = roadDpcNationalPane("Firenze", now, DpcNationalStatus.Ambiguous, loading = false).pane.rows
        assertEquals("Zona non univoca", rows.single().title?.toCharSequence()?.toString())
        val pending = roadDpcNationalPane("Firenze", now, DpcNationalStatus.Missing, loading = true).pane.rows
        assertEquals("Verifica del bollettino in corso", pending.single().title?.toCharSequence()?.toString())
    }

    @Test fun nationalEntryAndCityCheckAreParkedOnly() {
        val top = weatherCityTemplate(onNational = { throw AssertionError("not selected") }) {} 
        val items = checkNotNull(top.singleList).items.map { it as Row }
        assertEquals("Bollettino nazionale", items.last().title?.toCharSequence()?.toString())
        assertTrue(items.last().onClickDelegate?.isParkedOnly() == true)
        val choices = checkNotNull(nationalCityTemplate { throw AssertionError("not selected") }.singleList)
            .items.map { it as Row }
        assertEquals(listOf("Firenze", "Verona"), choices.map { it.title?.toCharSequence()?.toString() })
        assertTrue(choices.all { it.onClickDelegate?.isParkedOnly() == true })
    }
}
