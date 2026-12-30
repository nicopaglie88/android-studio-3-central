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
        return Manifesto(
            generatedAtEpochMs = root.optLong("generated_at_epoch_ms", 0L),
            apps = apps,
        )
    }

    /**
     * Lista di ripiego di fabbrica (SPECIFICHE §2): usata SOLO finché il canale
     * non ha mai risposto, e dichiarata in UI «elenco non ancora verificato dal
     * canale». Contiene solo pacchetti noti e verificati in questa sede:
     * YOGHI stessa e Yoghi Remote. EVO e le app future arrivano dal registro
     * Worker (nuova app = nuova voce di registro, nessuna modifica strutturale).
     */
    fun registroRipiego(): List<AppEntry> = listOf(
        AppEntry("it.yoghi.control", "YOGHI", "", null),
        AppEntry("it.yoghi.remote", "Yoghi Remote", "", null),
    )
}
