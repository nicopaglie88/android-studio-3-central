package it.yoghi.control.core

import org.json.JSONObject
import java.time.Instant

// L7 · Parser della sezione `sedi` di GET /presidi (SPECIFICHE §10, S2 chat 2:
// campo `sedi: [...]` con evidenze grezze per riga; cache Worker ~30 s).
// Date ISO-8601 dal canale (es. 2026-12-30T11:31:00+00:00) → epoch ms;
// una data illeggibile diventa null (evidenza assente), mai un'ora inventata.
// Parsing difensivo come gli altri parser: riga malformata scartata.

object SediParser {

    fun parse(json: String): List<SedeStato>? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val arr = root.optJSONArray("sedi") ?: return emptyList()
        val out = mutableListOf<SedeStato>()
        for (i in 0 until arr.length()) {
            val v = arr.optJSONObject(i) ?: continue
            val sede = v.optString("sede").takeIf { it.isNotBlank() } ?: continue
            out += SedeStato(
                sede = sede,
                kind = v.optString("kind"),
                enabled = when {
                    v.isNull("enabled") || !v.has("enabled") -> null
                    else -> v.optBoolean("enabled")
                },
                cadence = v.optString("cadence").takeIf { it.isNotBlank() && !v.isNull("cadence") },
                lastEvidenceAtEpochMs = parseIso(v.optString("last_evidence_at")),
                lastEvidenceSource = v.optString("last_evidence_source"),
                lastOutcome = v.optString("last_outcome"),
                payloadGrezzo = v.optJSONObject("payload")?.toString() ?: v.optString("payload"),
                updatedAtEpochMs = parseIso(v.optString("updated_at")),
            )
        }
        return out
    }

    /** ISO-8601 → epoch ms; vuoto/illeegibile = null (mai un valore di ripiego). */
    fun parseIso(s: String?): Long? {
        val t = s?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { Instant.parse(t).toEpochMilli() }.getOrNull()
            ?: runCatching {
                java.time.OffsetDateTime.parse(t).toInstant().toEpochMilli()
            }.getOrNull()
    }
}
