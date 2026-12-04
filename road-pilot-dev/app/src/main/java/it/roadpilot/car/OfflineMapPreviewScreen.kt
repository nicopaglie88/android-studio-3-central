package it.roadpilot.car

import it.roadpilot.preview.OfflinePreviewPack
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Header
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapController
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import it.roadpilot.preview.LocalDestinations
import it.roadpilot.preview.PreviewGate

/** Host-rendered preview only. Neither turn instructions nor navigation mode start here. */
internal class OfflineMapPreviewScreen(context: CarContext, pack: OfflinePreviewPack) : Screen(context) {
    private var status = "Da fermo, leggi la posizione e scegli la destinazione."
    private var mapAvailable = true
    private var hasRoute = false
    private val map = OfflinePreviewSurface(
        context.getCarService(AppManager::class.java), pack.raster, pack.minZoom, pack.maxZoom
    )
    private val preview = OfflinePreviewActions(
        context, lifecycle, pack.root, LocalDestinations(pack.revision, listOf(pack.destination)),
        status = ::show
    ) {
        map.accept(it)
        hasRoute = it.status() == PreviewGate.Status.PREVIEW
        show(when (it.status()) {
            PreviewGate.Status.PREVIEW -> previewStatus(it.turns().size)
            PreviewGate.Status.MISSING_SEGMENT -> "Zona non coperta dal pacchetto stradale."
            PreviewGate.Status.NO_ROUTE -> "Percorso offline non disponibile."
            PreviewGate.Status.INVALID_ENDPOINTS, PreviewGate.Status.INVALID_GEOMETRY ->
                "Non è stato possibile verificare il percorso."
            else -> "Seleziona la destinazione da fermo."
        })
    }
    private val destinationName = pack.destination.label()
    private val destinationAction = preview.choose(pack.revision, pack.destination.id())

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                mapAvailable = runCatching { map.attach() }.isSuccess
                if (!mapAvailable) show("Lo schermo dell’auto non ha aperto la mappa.")
            }
            override fun onStop(owner: LifecycleOwner) {
                runCatching { map.detach() }
            }
        })
    }

    private fun show(next: String) {
        if (status != next) {
            status = next
            invalidate()
        }
    }

    override fun onGetTemplate(): Template {
        val actions = Pane.Builder()
            .addRow(Row.Builder().setTitle(destinationName).addText(status).build())
        if (mapAvailable) {
            actions.addAction(Action.Builder().setTitle("Posizione").setOnClickListener(preview.acquireFix()).build())
            if (hasRoute)
                actions.addAction(Action.Builder().setTitle("Verifica GPS").setOnClickListener(preview.checkPath()).build())
            else actions.addAction(Action.Builder().setTitle("Percorso").setOnClickListener(destinationAction).build())
        }
        val pane = PaneTemplate.Builder(actions.build())
            .setHeader(Header.Builder().setTitle("Anteprima offline").setStartHeaderAction(Action.BACK).build())
            .build()
        return if (!mapAvailable) pane else MapWithContentTemplate.Builder()
            .setContentTemplate(pane)
            .setMapController(MapController.Builder().build())
            .build()
    }
}

internal fun previewStatus(turns: Int): String = when {
    turns == 1 -> "Percorso offline: 1 manovra. Solo anteprima."
    turns > 1 -> "Percorso offline: $turns manovre. Solo anteprima."
    else -> "Percorso offline calcolato. Solo anteprima, nessuna guida."
}
