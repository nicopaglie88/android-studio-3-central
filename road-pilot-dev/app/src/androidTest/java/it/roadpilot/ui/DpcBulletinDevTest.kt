package it.roadpilot.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class DpcBulletinDevTest {
    private val id = "20261204_1407"
    private val sha = "a".repeat(40)
    private val now = Instant.parse("2026-12-05T02:30:00Z")
    private val raw = "https://raw.githubusercontent.com/pcm-dpc/DPC-Bollettini-Criticita-Idrogeologica-Idraulica/"
    private val pinned = raw + sha + "/files/"

    private fun zip(vararg names: String): ByteArray = ByteArrayOutputStream().let { bytes ->
        ZipOutputStream(bytes).use { archive ->
            names.forEach { name ->
                archive.putNextEntry(ZipEntry(name))
                archive.write(1)
                archive.closeEntry()
            }
        }
        bytes.toByteArray()
    }

    private fun meta(url: String = raw + "master/files/topojson/" + id + "_tomorrow.json"): ByteArray =
        JSONObject().put("date", "2026-12-04T13:27:35.270Z")
            .put("today", JSONObject().put("topo_json", raw + "master/files/topojson/" + id + "_today.json"))
            .put("tomorrow", JSONObject().put("topo_json", url)).toString().toByteArray()

    private fun map(period: String, extraZone: Boolean = false): ByteArray {
        fun properties(label: String) = JSONObject().put("properties", JSONObject()
            .put("Comuni", JSONArray(listOf("Verona")))
            .put("Nome zona", label)
            .put("Per rischio idraulico", "Assenza di fenomeni significativi prevedibili / NESSUNA ALLERTA")
            .put("Per rischio temporali", "Ordinaria / ALLERTA GIALLA")
            .put("Per rischio idrogeologico", "Ordinaria / ALLERTA GIALLA"))
        val rows = JSONArray().put(properties("Zona sintetica A"))
        if (extraZone) rows.put(properties("Zona sintetica B"))
        return JSONObject().put("type", "Topology").put("objects",
            JSONObject().put(id + "_" + period, JSONObject().put("type", "GeometryCollection")
                .put("geometries", rows))).toString().toByteArray()
    }

    private fun sources() = mutableMapOf(
        DPC_REF to JSONObject().put("ref", "refs/heads/master")
            .put("object", JSONObject().put("type", "commit").put("sha", sha)).toString().toByteArray(),
        pinned + "all/latest_all.zip" to zip("Cap_" + id + ".xml", id + "_today.shp", id + "_tomorrow.shp"),
        pinned + id + ".json" to meta(),
        pinned + "topojson/" + id + "_today.json" to map("today"),
        pinned + "topojson/" + id + "_tomorrow.json" to map("tomorrow")
    )

    @Test fun resolvesTodayOnALocalCalendarAndPinsEveryFile() {
        val hits = mutableListOf<String>()
        val files = sources()
        val r = checkDpcNational(WeatherDevCity.VERONA, now) { path, _ ->
            hits.add(path)
            checkNotNull(files[path])
        } as DpcNationalStatus.Published
        assertEquals(LocalDate.of(2026, 12, 5), r.date)
        assertEquals(DpcLevel.YELLOW, r.storms)
        assertEquals(DpcLevel.NONE, r.hydrology)
        assertEquals(5, hits.size)
        assertEquals(DPC_REF, hits[0])
        assertTrue(hits.drop(1).all { it.startsWith(pinned) && !it.contains("Verona") })
    }

    @Test fun interruptedPublicationDoesNotFallBackToNoAlertOrAnotherRevision() {
        val files = sources()
        files.remove(pinned + "topojson/" + id + "_tomorrow.json")
        val r = checkDpcNational(WeatherDevCity.VERONA, now) { path, _ ->
            files[path] ?: throw IOException("Fixture 404")
        }
        assertEquals(DpcNationalStatus.Missing, r)
    }

    @Test fun linksInsideMetadataCannotChangeHostAndExpiredDataStopsBeforeMaps() {
        val files = sources()
        files[pinned + id + ".json"] = meta("https://example.com/would-not-load")
        val hits = mutableListOf<String>()
        assertEquals(DpcNationalStatus.Missing, checkDpcNational(WeatherDevCity.VERONA, now) { u, _ ->
            hits.add(u)
            checkNotNull(files[u])
        })
        assertFalse(hits.any { it.contains("example.com") })
        hits.clear()
        assertEquals(DpcNationalStatus.Missing, checkDpcNational(WeatherDevCity.VERONA, now.plusSeconds(86400)) { u, _ ->
            hits.add(u)
            checkNotNull(files[u])
        })
        assertFalse(hits.any { it.contains("topojson") })
    }

    @Test fun aMunicipalityInMultipleZonesIsNotAssignedAnAlertScore() {
        val files = sources()
        files[pinned + "topojson/" + id + "_tomorrow.json"] = map("tomorrow", extraZone = true)
        assertEquals(DpcNationalStatus.Ambiguous, checkDpcNational(WeatherDevCity.VERONA, now) { u, _ ->
            checkNotNull(files[u])
        })
    }

    @Test fun mixedArchiveEditionAndInvalidRevisionAreRejected() {
        val files = sources()
        files[pinned + "all/latest_all.zip"] = zip("Cap_" + id + ".xml", id + "_today.shp", "different_tomorrow.shp")
        assertEquals(DpcNationalStatus.Missing, checkDpcNational(WeatherDevCity.VERONA, now) { u, _ ->
            checkNotNull(files[u])
        })
        var calls = 0
        assertEquals(DpcNationalStatus.Missing, checkDpcNational(WeatherDevCity.VERONA, now) { _, _ ->
            calls++
            """{"ref":"refs/heads/master","object":{"type":"commit","sha":"../../untrusted"}}""".toByteArray()
        })
        assertEquals(1, calls)
    }
}
