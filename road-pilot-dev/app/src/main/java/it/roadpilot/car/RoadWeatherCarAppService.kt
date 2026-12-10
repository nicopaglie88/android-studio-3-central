package it.roadpilot.car

import android.content.Intent
import android.os.SystemClock
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.ParkedOnlyOnClickListener
import androidx.car.app.model.Row
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import it.roadpilot.ui.DpcNationalStatus
import it.roadpilot.ui.loadDpcNationalDev
import it.roadpilot.ui.ForecastPeriod
import it.roadpilot.ui.WeatherDevCity
import it.roadpilot.ui.loadWeatherDev
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.launch

/** Explicit private Weather-category QA only; not a navigation service or a public release. */
class RoadWeatherCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator = roadPilotHostValidator(this)

    override fun onCreateSession(): Session = object : Session() {
        private val requestGate = WeatherRequestGate()
        private val nationalGate = WeatherRequestGate()
        override fun onCreateScreen(intent: Intent): Screen = WeatherCitySelection(carContext, requestGate, nationalGate)
    }
}

private class WeatherRequestGate {
    private var last: Long? = null

    fun allow(): Boolean {
        val elapsed = SystemClock.elapsedRealtime()
        if (last?.let { elapsed - it < 120_000L } == true) return false
        last = elapsed
        return true
    }
}

private class WeatherCitySelection(context: CarContext, private val gate: WeatherRequestGate,
    private val nationalGate: WeatherRequestGate) : Screen(context) {
    override fun onGetTemplate(): ListTemplate = weatherCityTemplate(onHistorical = {
        screenManager.push(object : Screen(carContext) {
            override fun onGetTemplate() = roadDpcHistoryPane(historicalDpcQa)
        })
    }, onNational = {
        screenManager.push(NationalCitySelection(carContext, nationalGate))
    }) { city ->
        screenManager.push(WeatherOnlyScreen(carContext, city, gate))
    }
}

internal fun weatherCityTemplate(
    onHistorical: (() -> Unit)? = null,
    onNational: (() -> Unit)? = null,
    select: (WeatherDevCity) -> Unit
): ListTemplate {
    val list = ItemList.Builder()
    WeatherDevCity.entries.forEach { city ->
        list.addItem(Row.Builder().setTitle(city.label).addText("Open-Meteo, centro città")
            .setOnClickListener(ParkedOnlyOnClickListener.create {
                select(city)
            }).build())
    }
    if (onHistorical != null) {
        list.addItem(Row.Builder().setTitle("Bollettino storico (test)")
            .addText("Protezione Civile · senza dati in diretta")
            .setOnClickListener(ParkedOnlyOnClickListener.create { onHistorical() }).build())
    }
    if (onNational != null) {
        list.addItem(Row.Builder().setTitle("Bollettino nazionale")
            .addText("Protezione Civile · verifica da fermo")
            .setOnClickListener(ParkedOnlyOnClickListener.create { onNational() }).build())
    }
    return ListTemplate.Builder().setSingleList(list.build())
        .setHeader(Header.Builder().setTitle("Meteo: scegli la città da fermo")
            .setStartHeaderAction(Action.APP_ICON).build())
        .build()
}

private class WeatherOnlyScreen(context: CarContext, private val city: WeatherDevCity,
    private val gate: WeatherRequestGate) : Screen(context) {
    private var attempted = false
    private var periods: List<ForecastPeriod> = emptyList()

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (attempted) return
                attempted = true
                if (!gate.allow()) return
                lifecycleScope.launch {
                    try {
                        periods = loadWeatherDev(city)
                    } catch (_: IOException) {
                        periods = emptyList()
                    } catch (_: SecurityException) {
                        periods = emptyList()
                    }
                    invalidate()
                }
            }
        })
    }

    override fun onGetTemplate() = roadWeatherPane(carContext, city.label, Instant.now(), periods)
}


private class NationalCitySelection(context: CarContext, private val gate: WeatherRequestGate) : Screen(context) {
    override fun onGetTemplate(): ListTemplate = nationalCityTemplate { city ->
        screenManager.push(NationalBulletinScreen(carContext, city, gate))
    }
}

internal fun nationalCityTemplate(select: (WeatherDevCity) -> Unit): ListTemplate {
    val items = ItemList.Builder()
    WeatherDevCity.entries.forEach { city ->
        items.addItem(Row.Builder().setTitle(city.label).addText("Bollettino nazionale per il comune")
            .setOnClickListener(ParkedOnlyOnClickListener.create { select(city) }).build())
    }
    return ListTemplate.Builder().setSingleList(items.build())
        .setHeader(Header.Builder().setTitle("Bollettino · scegli da fermo")
            .setStartHeaderAction(Action.BACK).build()).build()
}

private class NationalBulletinScreen(context: CarContext, private val city: WeatherDevCity,
    private val gate: WeatherRequestGate) : Screen(context) {
    private var attempted = false
    private var pending = true
    private var status: DpcNationalStatus = DpcNationalStatus.Missing

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (attempted) {
                    invalidate()
                    return
                }
                attempted = true
                if (!gate.allow()) {
                    pending = false
                    invalidate()
                    return
                }
                lifecycleScope.launch {
                    status = loadDpcNationalDev(city, Instant.now())
                    pending = false
                    invalidate()
                }
            }
        })
    }

    override fun onGetTemplate() = roadDpcNationalPane(city.label, Instant.now(), status, pending)
}
