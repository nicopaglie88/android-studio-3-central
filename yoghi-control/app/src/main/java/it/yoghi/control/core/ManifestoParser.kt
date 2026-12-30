package it.yoghi.control.core

import org.json.JSONObject

// L2 · Parser del manifesto GET /aggiornamenti (forma fissata in SPECIFICHE-v1.md §2
// e nell'incarico L-EXT1 a chat 2). Parsing difensivo: una voce malformata viene
// scartata, mai fatta esplodere l'intera sezione; i campi mancanti rendono la
// build non offerta (CoreLogic.offertaValida resta il cancello finale).

object ManifestoParser {

    fun parse(json: String): Manifesto? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val appsJson = root.optJSONArray("apps") ?: return null
        val apps = mutableListOf<AppEntry>()
        for (i in 0 until appsJson.length()) {
            val a = appsJson.optJSONObject(i) ?: continue
            val pkg = a.optString("package").takeIf { it.isNotBlank() } ?: continue
            val latestJson = a.optJSONObject("latest")
            val latest = latestJson?.let { l ->
                BuildInfo(
                    versionCode = l.optLong("version_code", -1L),
                    versionName = l.optString("version_name"),
                    url = l.optString("url"),
                    sha256 = l.optString("sha256"),
                    state = l.optString("state"),
                    publishedAtEpochMs = l.optLong("published_at_epoch_ms")
                        .takeIf { l.has("published_at_epoch_ms") },
                )
            }
            apps += AppEntry(
                packageName = pkg,
                displayName = a.optString("display_name").ifBlank { pkg },
                signerCertSha256 = a.optString("signer_cert_sha256"),
                latest = latest,
            )
        }
        // L-FIXP3.2: il Worker serve generated_at in ISO 8601, non solo epoch —
        // epoch assente/0 -> ripiego ISO (SediParser.parseIso), mai 0 silenzioso.
        val epoch = root.optLong("generated_at_epoch_ms", 0L)
        val generatedMs = if (epoch > 0L) epoch
            else SediParser.parseIso(root.optString("generated_at")) ?: 0L
        return Manifesto(
            generatedAtEpochMs = generatedMs,
            apps = apps,
        )
    }

    /**
     * Lista di ripiego di fabbrica (SPECIFICHE §2): usata SOLO finché il canale
     * non ha mai risposto, e dichiarata in UI «elenco non ancora verificato dal
     * canale». Contiene solo pacchetti noti e verificati in questa sede.
     * L-FIXP3.4 (chat 5, 13:32): EVO mancava perfino dal ripiego — completato:
     * EVO, Yoghi Remote, YOGHI stessa (requisito «tutte le app»).
     */
    fun registroRipiego(): List<AppEntry> = listOf(
        AppEntry("it.evoluzione.evo4", "EVO", "", null),
        AppEntry("it.yoghi.remote", "Yoghi Remote", "", null),
        AppEntry("it.yoghi.control", "YOGHI", "", null),
    )
}
