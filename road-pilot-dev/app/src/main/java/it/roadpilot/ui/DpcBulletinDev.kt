package it.roadpilot.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.zip.ZipInputStream

internal const val DPC_REPO = "https://github.com/pcm-dpc/DPC-Bollettini-Criticita-Idrogeologica-Idraulica"
private const val REPO_SLUG = "pcm-dpc/DPC-Bollettini-Criticita-Idrogeologica-Idraulica"
internal const val DPC_REF = "https://api.github.com/repos/" + REPO_SLUG + "/git/ref/heads/master"
private const val RAW_DPC = "https://raw.githubusercontent.com/" + REPO_SLUG + "/"
private const val REPORT_LIMIT = 64_000
private const val MAP_LIMIT = 2_500_000
private const val ARCHIVE_LIMIT = 8_000_000
private val rome = ZoneId.of("Europe/Rome")
private val editionPattern = Regex("[0-9]{8}_[0-9]{4}")
private val revisionPattern = Regex("[0-9a-f]{40}")
private val editionTime = DateTimeFormatter.ofPattern("uuuuMMdd_HHmm", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)

internal enum class DpcLevel(val label: String) {
    NONE("Nessuna allerta"),
    YELLOW("Allerta gialla"),
    ORANGE("Allerta arancione"),
    RED("Allerta rossa")
}

internal sealed interface DpcNationalStatus {
    data object Missing : DpcNationalStatus
    data object Ambiguous : DpcNationalStatus
    data class Published(
        val area: String,
        val date: LocalDate,
        val issued: Instant,
        val hydrology: DpcLevel,
        val storms: DpcLevel,
        val hydrogeology: DpcLevel
    ) : DpcNationalStatus
}

private fun readBounded(stream: InputStream, max: Int): ByteArray {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = stream.read(buffer)
        if (n < 0) break
        if (result.size() + n > max) throw IOException("Report too large")
        result.write(buffer, 0, n)
    }
    return result.toByteArray()
}

private fun fetchDpcPublic(url: String, max: Int): ByteArray {
    // All paths are composed below from one pinned official repo and a validated immutable revision.
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.instanceFollowRedirects = false
        c.connectTimeout = 5_000
        c.readTimeout = 7_000
        c.useCaches = false
        c.setRequestProperty("Accept-Encoding", "identity")
        c.setRequestProperty("User-Agent", "RoadPilot-PrivateWeatherQA")
        if (c.responseCode != 200 || c.contentLengthLong > max) throw IOException("Report unavailable")
        return c.inputStream.use { readBounded(it, max) }
    } finally { c.disconnect() }
}

private fun json(bytes: ByteArray, cap: Int): JSONObject {
    require(bytes.size in 1..cap)
    return JSONObject(bytes.toString(Charsets.UTF_8))
}

private fun editionOfZip(bytes: ByteArray): String {
    require(bytes.size in 1..ARCHIVE_LIMIT)
    val names = mutableSetOf<String>()
    var total = 0
    val capSize = 10_000_000
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        val buffer = ByteArray(8192)
        while (true) {
            val entry = zip.nextEntry ?: break
            require(names.size < 32 && !entry.isDirectory)
            require(entry.name.matches(Regex("[a-zA-Z0-9_.-]+")) && entry.name !in setOf(".", ".."))
            require(names.add(entry.name) && entry.size <= capSize - total)
            while (true) {
                val n = zip.read(buffer)
                if (n < 0) break
                total += n
                require(total <= capSize)
            }
        }
    }
    val prefix = Regex("Cap_([0-9]{8}_[0-9]{4})[.]xml")
    val id = names.mapNotNull { prefix.matchEntire(it)?.groupValues?.get(1) }.single()
    require(listOf("today", "tomorrow").all { id + "_" + it + ".shp" in names })
    return id
}

private fun decodePeriod(bytes: ByteArray, edition: String, period: String): org.json.JSONArray {
    val name = edition + "_" + period
    val topo = json(bytes, MAP_LIMIT)
    require(topo.getString("type") == "Topology")
    val objects = topo.getJSONObject("objects")
    require(objects.length() == 1)
    val collection = objects.getJSONObject(name)
    require(collection.getString("type") == "GeometryCollection")
    return collection.getJSONArray("geometries").also { require(it.length() in 1..512) }
}

private fun level(properties: JSONObject, field: String): DpcLevel {
    val value = properties.getString(field).substringAfterLast(" / ").trim()
    return DpcLevel.entries.single { it.label.uppercase(Locale.ROOT) == value }
}

/**
 * Read the national weather/hydrology bulletin only. Use manual city name and the DPC
 * municipality index: only a single mapped zone can be shown, never infer a precise position.
 * No municipality, location, account or credential is sent to GitHub.
 */
internal fun checkDpcNational(
    city: WeatherDevCity,
    now: Instant,
    get: (String, Int) -> ByteArray
): DpcNationalStatus {
    return try {
        val ref = json(get(DPC_REF, REPORT_LIMIT), REPORT_LIMIT)
        require(ref.getString("ref") == "refs/heads/master")
        val refObject = ref.getJSONObject("object")
        require(refObject.getString("type") == "commit")
        val revision = refObject.getString("sha")
        require(revisionPattern.matches(revision))
        val root = RAW_DPC + revision + "/files/"
        val id = editionOfZip(get(root + "all/latest_all.zip", ARCHIVE_LIMIT))
        require(editionPattern.matches(id))
        val time = LocalDateTime.parse(id, editionTime).atZone(rome)
        val meta = json(get(root + id + ".json", REPORT_LIMIT), REPORT_LIMIT)
        val publication = Instant.parse(meta.getString("date"))
        require(publication <= now && publication >= time.toInstant()
            && publication.atZone(rome).toLocalDate() == time.toLocalDate())
        val day = now.atZone(rome).toLocalDate()
        val period = when (day) {
            time.toLocalDate() -> "today"
            time.toLocalDate().plusDays(1) -> "tomorrow"
            else -> return DpcNationalStatus.Missing
        }
        // Real source publishes its two periods in separate commits; no mixing or stale fallback.
        val maps = listOf("today", "tomorrow").associateWith { p ->
            val relative = "topojson/" + id + "_" + p + ".json"
            require(meta.getJSONObject(p).getString("topo_json") == RAW_DPC + "master/files/" + relative)
            decodePeriod(get(root + relative, MAP_LIMIT), id, p)
        }
        val geometries = maps.getValue(period)
        val matchingZones = (0 until geometries.length()).mapNotNull { i ->
            val props = geometries.getJSONObject(i).getJSONObject("properties")
            val towns = props.getJSONArray("Comuni")
            require(towns.length() <= 1000)
            props.takeIf { (0 until towns.length()).any { j -> towns.getString(j).trim().equals(city.label, ignoreCase = true) } }
        }
        if (matchingZones.size > 1) return DpcNationalStatus.Ambiguous
        val p = matchingZones.singleOrNull() ?: return DpcNationalStatus.Missing
        val area = p.getString("Nome zona")
        require(area.length in 1..256 && !area.any { it.isISOControl() })
        DpcNationalStatus.Published(area, day, publication, level(p, "Per rischio idraulico"),
            level(p, "Per rischio temporali"), level(p, "Per rischio idrogeologico"))
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        DpcNationalStatus.Missing
    }
}

internal suspend fun loadDpcNationalDev(city: WeatherDevCity, now: Instant): DpcNationalStatus =
    withContext(Dispatchers.IO) { checkDpcNational(city, now, ::fetchDpcPublic) }
