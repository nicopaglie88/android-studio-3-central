package it.roadpilot.preview

import btools.router.FormatJson
import btools.router.RoutingContext
import btools.router.RoutingEngine
import btools.router.RoutingParamCollector
import org.json.JSONObject
import java.io.File

/**
 * In-process offline engine for the isolated DEV preview.
 * Config is provisioned offline in app-private storage, never downloaded from the car screen.
 * This intentionally publishes geometry only, not manoeuvres or guidance.
 */
internal class BRouterPreviewEngine(private val root: File) : PreviewCoordinator.OfflineRouter {
    private val segments = File(root, "segments")
    private val profile = File(root, "profiles/car-fast.brf")
    private val lookup = File(root, "profiles/lookups.dat")

    // Use this only with a provisioned, verified bundle (not arbitrary files supplied on the car screen).
    fun coverage(): Set<String> =
        if (!profile.isFile || !lookup.isFile) emptySet()
        else segments.listFiles()?.asSequence()
            ?.filter { it.isFile && it.length() > 0 && tile.matches(it.name) }
            ?.map { it.name }?.toSet().orEmpty()

    override fun compute(from: PreviewGate.Point, to: PreviewGate.Point): List<PreviewGate.Point>? {
        val installed = coverage()
        val fromTile = PreviewGate.segment(from) ?: return null
        val toTile = PreviewGate.segment(to) ?: return null
        if (fromTile !in installed || toTile !in installed) return null
        val context = RoutingContext().apply { localFunction = profile.absolutePath }
        val collector = RoutingParamCollector()
        val waypoints = collector.readPositions(
            doubleArrayOf(from.lon(), to.lon()), doubleArrayOf(from.lat(), to.lat())
        )
        val engine = RoutingEngine(null, null, segments, waypoints, context, RoutingEngine.BROUTER_ENGINEMODE_ROUTING)
        engine.quite = true
        engine.doRun(5_000L)
        if (engine.errorMessage != null) return null
        val result = engine.foundTrack ?: return null
        val json = FormatJson(context).format(result)
        if (json.length > 4_000_000) return null
        val features = JSONObject(json).getJSONArray("features")
        val featuresWithRoute = (0 until features.length()).map { features.getJSONObject(it) }
            .filter { it.optJSONObject("geometry")?.optString("type") == "LineString" }
        val coordinates = featuresWithRoute.singleOrNull()?.getJSONObject("geometry")?.getJSONArray("coordinates") ?: return null
        if (coordinates.length() !in 2..40_000) return null
        return (0 until coordinates.length()).map { i ->
            val p = coordinates.getJSONArray(i)
            val lon = (p.get(0) as? Number)?.toDouble() ?: return null
            val lat = (p.get(1) as? Number)?.toDouble() ?: return null
            PreviewGate.Point(lat, lon).also { if (PreviewGate.segment(it) == null) return null }
        }
    }

    private companion object {
        val tile = Regex("[EW][0-9]{1,3}_[NS][0-9]{1,2}\\.rd5")
    }
}
