package it.evoluzione.evo4.data.googlehealth

/**
 * Persistenza della RIPRESA grezzi tra un RIAVVIO e l'altro
 * (passo 419, fronte 1: anello residuo del passo 418).
 *
 * Il custode di ripresa (passo 418) viveva solo in memoria nel
 * ViewModel: un parziale conservato andava perso se l'app veniva
 * chiusa (dal sistema o da Nicola) prima del giro successivo, e il
 * giro ripartiva da pagina 1 rileggendo pagine gia' persistite.
 * Qui il parziale viene ridotto al MINIMO necessario alla ripresa
 * e serializzato in una sola riga:
 * - pagine gia' lette (pagesUsed) e pagina del fallimento
 *   (failedPage): da sole decidono la pagina di ripartenza
 *   ([GoogleHealthRawResumePlan.resumeStartPage]);
 * - stato del fallimento e riepilogo dichiarato, per onesta'
 *   del riepilogo del giro ripreso;
 * - la finestra (date ISO, in ordine): la ripresa vale SOLO per
 *   la stessa finestra (regola del passo 418).
 * La build delle pagine lette NON viaggia qui: e' gia' persistita
 * dal chiamante via applyGoogleHealth idempotente (passo 416).
 *
 * Regole oneste:
 * - si serializza SOLO un parziale coerente (piano 417): ogni
 *   altro esito produce null = «nessun record» (il chiamante
 *   cancella il record salvato, mai una ripresa stantia);
 * - il parse e' tollerante e RIVALIDA la coerenza: formato guasto,
 *   conteggi incoerenti (pagesUsed != failedPage - 1), stato
 *   ignoto, date non ISO o finestra vuota = nessun record, mai
 *   un'eccezione e mai una ripresa presunta;
 * - nessun token o segreto viaggia nel record: solo conteggi,
 *   stato tecnico e date della finestra.
 */

/** Record minimo serializzabile di un giro grezzi parziale. */
data class GoogleHealthRawResumeRecord(
    val dates: List<String>,
    val pagesUsed: Int,
    val failedPage: Int,
    val state: GoogleHealthRawReadState,
    val summary: String,
    /** Passo 420: istante (epoch ms) in cui il parziale e' stato
     *  salvato; 0 = NON noto (record scritti prima del passo 420):
     *  l'eta' del record non si dichiara mai da un dato assente. */
    val createdEpochMillis: Long = 0,
) {
    /** Esito ricostruito per il piano di ripresa: build nulla (gia' persistita a parte). */
    fun toResult(): GoogleHealthRawReadResult = GoogleHealthRawReadResult(
        state = state,
        failure = null,
        build = null,
        pagesUsed = pagesUsed,
        truncated = false,
        summary = summary,
        partial = true,
        failedPage = failedPage,
    )
}

/**
 * Porta di persistenza iniettata nel ViewModel (passo 419):
 * l'implementazione Android (SharedPreferences) vive in
 * MainActivity; su host e senza cablaggio resta null e la ripresa
 * resta solo in memoria, come al passo 418 — mai presunta.
 */
interface GoogleHealthRawResumePersistence {
    fun load(slot: String): String?
    fun save(slot: String, record: String?)
}

object GoogleHealthRawResumeStore {

    /** Slot dei due giri: breve e storico hanno finestre e custodi separati (passo 418). */
    const val SLOT_SHORT: String = "short"
    const val SLOT_HISTORY: String = "history"

    private const val VERSION: String = "v1"
    private val DATE_SHAPE = Regex("""\d{4}-\d{2}-\d{2}""")

    /**
     * Serializza l'esito [result] sulla finestra [dates] SOLO se e'
     * un parziale coerente da cui si puo' riprendere; altrimenti
     * null (nessuna ripresa da conservare).
     */
    fun serialize(
        result: GoogleHealthRawReadResult,
        dates: List<String>,
        nowEpochMillis: Long = 0,
    ): String? {
        if (GoogleHealthRawResumePlan.resumeStartPage(result) == null) return null
        if (dates.isEmpty() || dates.any { !DATE_SHAPE.matches(it) }) return null
        if (result.summary.isBlank()) return null
        val failed = result.failedPage ?: return null
        val fields = mutableListOf(
            VERSION,
            result.pagesUsed.toString(),
            failed.toString(),
            result.state.name,
            dates.size.toString(),
        )
        dates.forEach { fields += escapeField(it) }
        fields += escapeField(result.summary)
        // Passo 420: campo finale opzionale con l'istante di salvataggio,
        // scritto SOLO se noto (>0): il formato senza istante dei passi
        // 419 resta invariato e leggibile.
        if (nowEpochMillis > 0) fields += nowEpochMillis.toString()
        return fields.joinToString("|")
    }

    /** Parse tollerante + rivalidazione: record guasto o incoerente = null. */
    fun parse(raw: String?): GoogleHealthRawResumeRecord? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split("|")
        if (parts.size < 6 || parts[0] != VERSION) return null
        val pagesUsed = parts[1].toIntOrNull() ?: return null
        val failedPage = parts[2].toIntOrNull() ?: return null
        val state = runCatching { GoogleHealthRawReadState.valueOf(parts[3]) }.getOrNull() ?: return null
        if (state == GoogleHealthRawReadState.OK) return null
        val datesCount = parts[4].toIntOrNull() ?: return null
        // Passo 420: ammesso UN campo finale in piu' (istante di salvataggio).
        if (datesCount <= 0 || (parts.size != 5 + datesCount + 1 && parts.size != 5 + datesCount + 2)) return null
        val dates = (0 until datesCount).map { unescapeField(parts[5 + it]) }
        if (dates.any { !DATE_SHAPE.matches(it) }) return null
        val summary = unescapeField(parts[5 + datesCount])
        if (summary.isBlank()) return null
        // Istante assente (formato 419) o illeggibile/negativo = NON noto (0),
        // mai un record scartato ne' un istante inventato per un campo secondario.
        val epoch = if (parts.size == 5 + datesCount + 2) {
            parts[5 + datesCount + 1].trim().toLongOrNull()?.takeIf { it > 0 } ?: 0
        } else {
            0
        }
        val record = GoogleHealthRawResumeRecord(dates, pagesUsed, failedPage, state, summary, epoch)
        // Rivalidazione col piano stesso: solo un parziale coerente torna.
        if (GoogleHealthRawResumePlan.resumeStartPage(record.toResult()) == null) return null
        return record
    }

    fun escapeField(value: String): String =
        value.replace("%", "%25").replace("|", "%7C").replace("\n", "%0A").replace("\r", "%0D")

    fun unescapeField(value: String): String =
        value.replace("%0D", "\r").replace("%0A", "\n").replace("%7C", "|").replace("%25", "%")
}

/**
 * Eta' e scadenza del record di ripresa (passo 420, fronte 1).
 *
 * Finora un parziale persistito (passo 419) restava riprendibile
 * per sempre: dopo giorni l'archivio grezzi lato server puo' essere
 * cambiato (nuove sincronizzazioni del fetcher) e riprendere da una
 * pagina vecchia avrebbe dichiarato un completamento costruito su
 * pagine non piu' allineate, senza che nessuno lo dichiarasse.
 * Regole oneste:
 * - oltre [MAX_RESUME_AGE_MILLIS] (7 giorni) il record e' STANTIO:
 *   non si riprende, il giro riparte da zero e il record va
 *   cancellato — mai una ripresa vecchia spacciata per fresca;
 * - istante assente (record pre-420), orologio assente o orologio
 *   indietro rispetto all'istante = eta' NON nota: il record NON e'
 *   dichiarato stantio (nessuna scadenza inventata) e l'eta' non
 *   viene dichiarata;
 * - l'eta' dichiarata usa le stesse fasce dello storico fallimenti
 *   (passi 404/405, singolari corretti).
 */
object GoogleHealthRawResumeAge {

    const val MAX_RESUME_AGE_MILLIS: Long = 7L * 24 * 60 * 60 * 1000

    /** True SOLO con istanti noti e coerenti e eta' >= soglia. */
    fun isStale(createdEpochMillis: Long, nowEpochMillis: Long): Boolean {
        if (createdEpochMillis <= 0 || nowEpochMillis <= 0) return false
        if (nowEpochMillis < createdEpochMillis) return false
        return nowEpochMillis - createdEpochMillis >= MAX_RESUME_AGE_MILLIS
    }

    /** Eta' dichiarata del record; istante ignoto/incoerente = null. */
    fun ageText(createdEpochMillis: Long, nowEpochMillis: Long): String? {
        if (createdEpochMillis <= 0 || nowEpochMillis <= 0) return null
        if (nowEpochMillis < createdEpochMillis) return null
        val elapsedMin = (nowEpochMillis - createdEpochMillis) / 60_000
        val whenText = when {
            elapsedMin < 60 -> "meno di un'ora fa"
            elapsedMin < 24 * 60 -> if (elapsedMin / 60 == 1L) "1 ora fa" else "${elapsedMin / 60} ore fa"
            else -> if (elapsedMin / (24 * 60) == 1L) "1 giorno fa" else "${elapsedMin / (24 * 60)} giorni fa"
        }
        return "record di ripresa grezzi salvato $whenText"
    }

    /** Dichiarazione di stantio per il riepilogo; record fresco o eta' ignota = null. */
    fun staleText(createdEpochMillis: Long, nowEpochMillis: Long): String? {
        if (!isStale(createdEpochMillis, nowEpochMillis)) return null
        return "record di ripresa grezzi STANTIO dichiarato: salvato oltre 7 giorni fa, non ripreso; il giro riparte da zero, mai una ripresa vecchia presunta fresca"
    }
}

/**
 * Passo 421: AVVISO DI RIPRESA dichiarato in Evoluzione. I passi
 * 417-420 decidevano la ripresa (candidato, persistenza, stantio)
 * ma la decisione non arrivava mai in schermata: l'eta' del record
 * e lo scarto per stantio restavano invisibili. Regole oneste:
 * - nessun parziale conservato = nessun avviso (null), mai un
 *   testo di ripresa senza un parziale reale;
 * - parziale STANTIO (passo 420) = avviso di scarto dichiarato,
 *   mai una ripresa silenziosamente saltata;
 * - parziale di un'ALTRA finestra = avviso dichiarato (il giro
 *   parte da zero), mai una ripresa su dati altrui presunta;
 * - parziale valido sulla stessa finestra = avviso con pagine
 *   conservate, pagina di ripresa ed eta' SOLO se l'istante e'
 *   noto (record in sessione o pre-420 = «eta' non nota»).
 */
object GoogleHealthRawResumeNotice {

    fun noticeFor(
        stored: GoogleHealthRawReadResult?,
        storedDates: List<String>?,
        dates: List<String>,
        createdEpochMillis: Long,
        nowEpochMillis: Long,
    ): String? {
        val current = stored ?: return null
        GoogleHealthRawResumeAge.staleText(createdEpochMillis, nowEpochMillis)?.let { return it }
        if (storedDates != dates) {
            return "Ripresa grezzi NON usata, dichiarato: il parziale conservato riguarda un'altra finestra; il giro parte da zero"
        }
        val startPage = GoogleHealthRawResumePlan.resumeStartPage(current) ?: return null
        val age = GoogleHealthRawResumeAge.ageText(createdEpochMillis, nowEpochMillis)
            ?: "eta' del record di ripresa grezzi non nota"
        // resumeStartPage e' l'indice 0-based del piano (passo 417): in schermata si dichiara la pagina 1-based.
        return "Ripresa grezzi dichiarata: parziale di ${current.pagesUsed} pagine conservate ($age); il giro riprende dalla pagina ${startPage + 1}"
    }
}

/**
 * Passo 422: ESITO DELLA RIPRESA dichiarato in Evoluzione. Il passo
 * 421 mostrava l'avviso PRIMA del giro («il giro riprende dalla
 * pagina N»), ma l'esito reale della ripresa restava implicito nel
 * riepilogo: completata, di nuovo parziale o mai partita. Regole:
 * - nessuna ripresa tentata (resumeFrom nullo o non coerente) =
 *   nessun esito (null), mai un esito di ripresa inventato;
 * - giro ripreso COMPLETO (esito non parziale) = esito dichiarato
 *   con pagine totali assolute del giro;
 * - giro ripreso di nuovo PARZIALE = esito dichiarato con la nuova
 *   pagina assoluta del fallimento, mai un completamento presunto;
 * - giro ripreso FALLITO senza progresso nuovo (esito non parziale
 *   e non OK) = fallimento della ripresa dichiarato alla pagina di
 *   ripresa, mai un successo presunto.
 */
object GoogleHealthRawResumeOutcome {

    fun outcomeFor(
        resumeFrom: GoogleHealthRawReadResult?,
        result: GoogleHealthRawReadResult,
    ): String? {
        val from = resumeFrom ?: return null
        val startPage = GoogleHealthRawResumePlan.resumeStartPage(from) ?: return null
        // resumeStartPage e' 0-based (passo 417): in schermata la pagina e' 1-based.
        return when {
            result.partial -> "Esito ripresa grezzi dichiarato: ripresa dalla pagina ${startPage + 1} di nuovo PARZIALE alla pagina ${result.failedPage ?: "?"} (pagine assolute conservate: ${result.pagesUsed}); mai un completamento presunto"
            result.state == GoogleHealthRawReadState.OK -> "Esito ripresa grezzi dichiarato: ripresa dalla pagina ${startPage + 1} COMPLETATA, ${result.pagesUsed} pagine totali nel giro"
            else -> "Esito ripresa grezzi dichiarato: ripresa dalla pagina ${startPage + 1} FALLITA senza progresso nuovo (stato ${result.state}); le pagine gia' conservate restano, mai un successo presunto"
        }
    }
}

/**
 * Persistenza dell'ESITO della ripresa grezzi (passo 423, fronte 1:
 * anello residuo del passo 422). L'esito dichiarato viveva solo in
 * memoria nel ViewModel: chiudendo l'app si perdeva la dichiarazione
 * (completata / di nuovo parziale / fallita) e al riavvio la schermata
 * non diceva piu' come era finito l'ultimo giro ripreso.
 * Regole oneste: si serializza SOLO un esito reale (outcomeFor non
 * nullo); il parse rivalida versione, tipo, conteggi e che il testo
 * contenga il tipo dichiarato — record guasto o incoerente = null,
 * mai un esito inventato; nessun token nel record.
 */
data class GoogleHealthRawResumeOutcomeRecord(
    val text: String,
    /** Passo 425: istante di salvataggio (epoch ms); 0 = NON noto (record pre-425). */
    val createdEpochMillis: Long = 0,
)

object GoogleHealthRawResumeOutcomeStore {

    private const val VERSION: String = "v1"

    fun serializeOutcome(
        resumeFrom: GoogleHealthRawReadResult?,
        result: GoogleHealthRawReadResult,
        nowEpochMillis: Long = 0,
    ): String? {
        val text = GoogleHealthRawResumeOutcome.outcomeFor(resumeFrom, result) ?: return null
        val from = resumeFrom ?: return null
        val startPage = GoogleHealthRawResumePlan.resumeStartPage(from) ?: return null
        val kind = when {
            result.partial -> "PARZIALE"
            result.state == GoogleHealthRawReadState.OK -> "COMPLETATA"
            else -> "FALLITA"
        }
        val failed = if (kind == "PARZIALE") (result.failedPage ?: return null) else 0
        val fields = mutableListOf(VERSION, kind, (startPage + 1).toString(), result.pagesUsed.toString(),
            failed.toString(), GoogleHealthRawResumeStore.escapeField(text))
        // Passo 425: campo finale opzionale con l'istante di salvataggio,
        // scritto SOLO se noto (>0): il formato a 6 campi del passo 423
        // resta invariato e leggibile (istante ignoto, mai stantio inventato).
        if (nowEpochMillis > 0) fields += nowEpochMillis.toString()
        return fields.joinToString("|")
    }

    /** Passo 425: esito persistito con l'istante di salvataggio (0 = ignoto, record pre-425). */
    fun parseOutcomeRecord(raw: String?): GoogleHealthRawResumeOutcomeRecord? {
        val text = parseOutcomeText(raw) ?: return null
        val parts = raw!!.split("|")
        val epoch = if (parts.size == 7) parts[6].trim().toLongOrNull()?.takeIf { it > 0 } ?: 0 else 0
        return GoogleHealthRawResumeOutcomeRecord(text, epoch)
    }

    /** Testo dell'esito persistito, o null se il record e' guasto/incoerente. */
    fun parseOutcomeText(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split("|")
        if ((parts.size != 6 && parts.size != 7) || parts[0] != VERSION) return null
        val kind = parts[1]
        if (kind !in setOf("COMPLETATA", "PARZIALE", "FALLITA")) return null
        val startPage = parts[2].toIntOrNull() ?: return null
        val pagesUsed = parts[3].toIntOrNull() ?: return null
        val failed = parts[4].toIntOrNull() ?: return null
        if (startPage < 1 || pagesUsed < 0) return null
        if (kind == "PARZIALE" && failed < 1) return null
        if (kind != "PARZIALE" && failed != 0) return null
        val text = GoogleHealthRawResumeStore.unescapeField(parts[5])
        if (text.isBlank() || !text.contains(kind)) return null
        return text
    }
}
