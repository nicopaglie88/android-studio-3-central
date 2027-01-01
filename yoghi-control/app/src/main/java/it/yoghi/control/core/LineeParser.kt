package it.yoghi.control.core

import org.json.JSONObject

// L-LINEE (S12) · Parser di GET /stato-linee: specchio della tabella
// evoluzione.stato_linee (contratto chat 2, deploy 586eda97: chiavi =
// colonne della tabella). Difensivo: sezione o riga malformata = la riga
// si salta, mai eccezioni alla UI; tempi via SediParser.parseIso.
object LineeParser {

    fun parse(corpo: String): List<Linea>? {
        val root = runCatching { JSONObject(corpo) }.getOrNull() ?: return null
        val arr = root.optJSONArray("linee") ?: return null
        val out = mutableListOf<Linea>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val chiave = o.optString("linea").takeIf { it.isNotBlank() } ?: continue
            val nome = o.optString("nome").takeIf { it.isNotBlank() } ?: continue
            fun testo(k: String): String? =
                if (o.has(k) && !o.isNull(k)) o.optString(k).takeIf { it.isNotBlank() } else null
            fun tempo(k: String): Long? =
                if (o.has(k) && !o.isNull(k)) SediParser.parseIso(o.optString(k)) else null
            out += Linea(
                linea = chiave,
                nome = nome,
                proprietario = testo("proprietario"),
                ultimoFatto = testo("ultimo_fatto"),
                ultimoFattoAtEpochMs = tempo("ultimo_fatto_at"),
                ultimoFattoFonte = testo("ultimo_fatto_fonte"),
                prossimoAtteso = testo("prossimo_atteso"),
                prossimoAttesoAtEpochMs = tempo("prossimo_atteso_at"),
                statoDichiarato = testo("stato_dichiarato"),
                ultimoVerdetto = testo("ultimo_verdetto"),
                ultimoVerdettoAtEpochMs = tempo("ultimo_verdetto_at"),
                aggiornatoAtEpochMs = tempo("updated_at"),
            )
        }
        return out
    }
}
