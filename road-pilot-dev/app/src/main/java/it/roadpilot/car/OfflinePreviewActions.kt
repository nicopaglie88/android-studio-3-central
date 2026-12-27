package it.roadpilot.car

import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import androidx.car.app.CarContext
import androidx.car.app.model.ParkedOnlyOnClickListener
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import it.roadpilot.preview.BRouterPreviewEngine
import it.roadpilot.preview.LocalDestinations
import it.roadpilot.preview.ParkedPreviewLocation
import it.roadpilot.preview.ParkedRouteSelection
import it.roadpilot.preview.PreviewCoordinator
import it.roadpilot.preview.PreviewGate
import it.roadpilot.preview.RoutePositionEvidence
import java.io.File
import java.util.concurrent.Executors

/**
 * Source-only DEV binding between Android Auto actions, foreground Android location, 
 * the validated catalog and the offline Android engine. Not a navigation session.
 * The caller may show a simple result/status while moving; never interactive map controls,
 * guidance or automatic routing. Do not mount before the bundle and source build are verified.
 */
internal class OfflinePreviewActions(
    private val context: CarContext,
    private val lifecycle: Lifecycle,
    root: File,
    catalog: LocalDestinations,
    private val status: (String) -> Unit,
    private val result: (PreviewCoordinator.Update) -> Unit
) : DefaultLifecycleObserver {
    private var ready: ParkedRouteSelection.Position? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val location = ParkedPreviewLocation(context)
    private val engine = BRouterPreviewEngine(root)
    private val handler = Handler(Looper.getMainLooper())
    private var probeId = 0L
    private var routeShape = emptyList<PreviewGate.Point>()
    private val coordinator = PreviewCoordinator.withAnnotations(engine::detailed, worker, context.mainExecutor, engine::coverage) {
        probeId++
        location.cancel()
        routeShape = if (it.status() == PreviewGate.Status.PREVIEW) it.preview() else emptyList()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) result(it)
    }
    private val selection = ParkedRouteSelection(coordinator, catalog,
        ParkedPreviewLocation.MAX_AGE_SECONDS, ParkedPreviewLocation.MAX_ACCURACY_METERS)

    init { lifecycle.addObserver(this) }

    fun acquireFix(): ParkedOnlyOnClickListener = ParkedOnlyOnClickListener.create {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            ready = null
            selection.hostChanged(PreviewGate.Host.UNKNOWN)
            if (engine.coverage().isEmpty()) status("Pacchetto offline non disponibile.")
            else if (!location.hasPrecisePermission()) status("Posizione precisa non autorizzata.")
            else {
                status("Ricerca della posizione.")
                location.requestCurrent { fix ->
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        ready = fix
                        status(if (fix == null) "Posizione attendibile non disponibile." else "Seleziona la destinazione da fermo.")
                    }
                }
            }
        }
    }

    /** Diagnostic check only, called by the host while parked. No subscription or navigation. */
    fun checkPath(): ParkedOnlyOnClickListener = ParkedOnlyOnClickListener.create {
        val shape = routeShape
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) || shape.isEmpty()) return@create
        if (!location.hasPrecisePermission()) {
            status("Posizione precisa non autorizzata. Solo anteprima.")
            return@create
        }
        val id = ++probeId
        val checker = runCatching { RoutePositionEvidence(shape) }.getOrNull() ?: return@create
        fun stillValid() = id == probeId && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && routeShape === shape
        status("Verifica GPS da fermo. Nessuna guida.")
        location.requestCurrent first@{ initial ->
            if (!stillValid()) return@first
            if (initial == null) {
                status("GPS non verificato. Solo anteprima.")
                return@first
            }
            checker.observe(initial.asEvidenceFix(), SystemClock.elapsedRealtimeNanos())
            handler.postDelayed({
                if (!stillValid()) return@postDelayed
                location.requestCurrent second@{ later ->
                    if (!stillValid()) return@second
                    val evidence = later?.let { checker.observe(it.asEvidenceFix(), SystemClock.elapsedRealtimeNanos()) }
                    status(if (evidence == null) "GPS non verificato sul percorso. Solo anteprima."
                        else "Due posizioni GPS coerenti con il percorso. Solo anteprima.")
                }
            }, 550L)
        }
    }

    private fun ParkedRouteSelection.Position.asEvidenceFix() =
        RoutePositionEvidence.Fix(point(), elapsedNanos(), accuracyMeters(), false)

    fun choose(revision: Long, id: String): ParkedOnlyOnClickListener = ParkedOnlyOnClickListener.create {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            val current = ready
            // Callback is entered only after host enforcement; this is not a sensor
            // state or assurance of future parked status. No routing from a GPS callback.
            location.cancel()
            ready = null
            selection.hostChanged(PreviewGate.Host.PARKED)
            val requested = selection.choose(revision, id, current, SystemClock.elapsedRealtimeNanos())
            when (requested) {
                ParkedRouteSelection.Result.REQUESTED -> status("Calcolo dell’anteprima offline.")
                ParkedRouteSelection.Result.LOCATION_UNAVAILABLE -> status("Richiedi di nuovo la posizione da fermo.")
                ParkedRouteSelection.Result.REFRESH_DESTINATIONS -> status("Aggiorna l’elenco destinazioni.")
                else -> status("Azione disponibile da fermo.")
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        probeId++
        handler.removeCallbacksAndMessages(null)
        location.cancel()
        ready = null
        selection.hostChanged(PreviewGate.Host.UNKNOWN)
    }
    override fun onDestroy(owner: LifecycleOwner) {
        onStop(owner)
        worker.shutdownNow()
        lifecycle.removeObserver(this)
    }
}
