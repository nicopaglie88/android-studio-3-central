package it.yoghi.control.core

import org.json.JSONObject

// Control 2.0 Tappa 2 · Coda approvazioni (mockup 75; contratto chat 2 del
// 2027-01-01 12:29): GET /approvazioni -> {ok, in_attesa[], recenti[]}.
// L'app mostra e registra la decisione di Nicola (POST decisione, solo
// JWT); non esegue mai cio che viene approvato.
object ApprovazioniParser {

    fun parse(corpo: String): Pair<List<Approvazione>, List<Approvazione>>? {
        val root = runCatching { JSONObject(corpo) }.getOrNull() ?: return null
        // Forma del contratto obbligatoria: senza l'array `in_attesa` la
        // risposta NON e la coda (il Worker risponde 200 col suo payload
        // informativo sulle rotte non distribuite: finestra 0.26, la coda
        // mancante veniva resa come coda vuota). Come LineeParser: chiave
        // assente = lettura non riuscita, mai un vuoto dipinto.
        if (!root.has("in_attesa") || root.optJSONArray("in_attesa") == null) return null
        fun lista(chiave: String): List<Approvazione> {
            val arr = root.optJSONArray(chiave) ?: return emptyList()
            val out = mutableListOf<Approvazione>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                val cosa = o.optString("titolo_cosa").takeIf { it.isNotBlank() } ?: continue
                fun testo(k: String): String? =
                    if (o.has(k) && !o.isNull(k)) o.optString(k).takeIf { it.isNotBlank() } else null
                fun tempo(k: String): Long? =
                    if (o.has(k) && !o.isNull(k)) SediParser.parseIso(o.optString(k)) else null
                out += Approvazione(
                    id = id,
                    titoloCosa = cosa,
                    perche = testo("perche"),
                    richiedente = testo("richiedente"),
                    creataAtEpochMs = tempo("creata_at"),
                    stato = testo("stato") ?: "in_attesa",
                    decisaAtEpochMs = tempo("decisa_at"),
                    notaCosto = testo("nota_costo"),
                )
            }
            return out
        }
        return lista("in_attesa") to lista("recenti")
    }
}
