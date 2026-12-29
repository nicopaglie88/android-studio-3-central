package it.evoluzione.evo4.ui.aggiornamenti

import it.evoluzione.evo4.data.remote.UpdateChannelLogic
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Logica pura OTA DIFFERIBILE, NOTE, VERSIONE/BUILD E ROLLBACK
 * (checklist P1-23: «OTA differibile, note, versione/build in Altro
 * e istruzioni di rollback»). Estende la sezione Aggiornamenti
 * (passi iniziali: sola versione installata reale e controllo
 * NOT_CONNECTED onesto) con la parte dichiarata di P1-23.
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API in questo file e NESSUN canale OTA
 *   reale collegato ([OtaState.channelConnected] sempre false,
 *   dichiarato): la versione disponibile, le sue note e la
 *   versione precedente sono SOLO quelle DICHIARATE dal chiamante;
 *   assenti = dichiarate assenti, mai «sei aggiornato» presunto,
 *   mai una versione o una nota inventate;
 * - un aggiornamento esiste solo se il codice build dichiarato
 *   disponibile e' STRETTAMENTE maggiore del codice installato:
 *   codice uguale o minore = NON un aggiornamento, dichiarato e
 *   mai proposto; codice installato non leggibile (<=0) =
 *   confronto non calcolabile dichiarato, mai presunto;
 * - NOTE DI RILASCIO solo dalle righe dichiarate (righe vuote
 *   scartate): nessuna riga valida = «note non dichiarate»,
 *   mai un testo di novita' inventato;
 * - DIFFERIMENTO solo per durate dichiarate in
 *   [OTA_DEFER_DAYS] (1/3/7 giorni) a partire da un istante
 *   dichiarato reale AAAA-MM-GGTHH:MM: durata fuori elenco o
 *   istante non reale = rifiuto dichiarato, mai corretto; lo
 *   stato differito/scuduto si giudica solo contro un istante
 *   di riferimento dichiarato reale, mai un «adesso» presunto;
 *   nessun aggiornamento viene MAI installato da questa logica:
 *   il differimento sposta solo il promemoria dichiarato;
 * - ROLLBACK: istruzioni generate solo se una versione
 *   precedente DICHIARATA (nome non vuoto e codice build
 *   strettamente minore dell'installato) esiste; le istruzioni
 *   dichiarano onestamente che Android non installa una build
 *   inferiore sopra la corrente (serve disinstallare, con
 *   perdita dei dati SOLO locali dichiarata, e i dati su
 *   backend si recuperano con nuovo accesso e sync); nessuna
 *   versione precedente dichiarata = rollback non disponibile
 *   dichiarato, mai una versione precedente inventata.
 * Nessuna rete, nessun Android API in questo file.
 */

/** Durate di differimento dichiarate, in giorni: le uniche ammesse. */
val OTA_DEFER_DAYS: List<Long> = listOf(1L, 3L, 7L)

/** Versione dichiarata dal chiamante (installata, disponibile o precedente). */
data class OtaVersion(
    val versionName: String,
    val versionCode: Long,
)

/** Aggiornamento dichiarato disponibile, con le sue note dichiarate. */
data class OtaAvailableUpdate(
    val version: OtaVersion,
    /** Righe di note di rilascio dichiarate; vuote = note non dichiarate. */
    val notes: List<String> = emptyList(),
    /** Istante di pubblicazione dichiarato AAAA-MM-GGTHH:MM; null = non dichiarato. */
    val publishedAt: String? = null,
)

/** Differimento dichiarato: promemoria rinviato fino a un istante, con conteggio rinvi. */
data class OtaDeferral(
    /** Istante fino a cui il promemoria e' rinviato, AAAA-MM-GGTHH:MM normalizzato. */
    val deferredUntil: String,
    /** Quante volte l'aggiornamento e' stato rinviato (dichiarato). */
    val deferCount: Int,
)

data class OtaState(
    /** Etichetta versione installata (da [buildAggiornamenti], sola fonte reale). */
    val installedLabel: String,
    /** Codice build installato dichiarato; <=0 = non leggibile, confronto non calcolabile. */
    val installedCode: Long,
    /** Aggiornamento valido dichiarato (codice strettamente maggiore); null = nessuno dichiarato/valido. */
    val available: OtaAvailableUpdate?,
    /** Note valide dell'aggiornamento (righe vuote scartate); vuote = non dichiarate. */
    val notes: List<String>,
    /** La versione dichiarata disponibile non era un aggiornamento (codice <= installato). */
    val availableRejected: Boolean,
    /** Differimento dichiarato salvato; null = nessun rinvio dichiarato. */
    val deferral: OtaDeferral?,
    /** Differimento attivo rispetto al riferimento dichiarato; null = riferimento non valido. */
    val deferralActive: Boolean?,
    /** Versione precedente dichiarata valida per il rollback; null = nessuna dichiarata/valida. */
    val previous: OtaVersion?,
    /** Istruzioni di rollback generate dalla versione precedente dichiarata; vuote = non disponibile. */
    val rollbackSteps: List<String>,
    /** Canale OTA reale: mai collegato per ora (dichiarato), nessun download avviene qui. */
    val channelConnected: Boolean = false,
    val statusText: String,
) {
    val updateAvailable: Boolean get() = available != null
    val rollbackAvailable: Boolean get() = rollbackSteps.isNotEmpty()
    val notesText: String
        get() = if (notes.isEmpty()) "Note di rilascio non dichiarate per questa versione, mai inventate"
        else notes.joinToString("\n") { "• $it" }
}

private val OTA_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm")
        .withResolverStyle(java.time.format.ResolverStyle.STRICT)

private fun parseOtaInstantOrNull(text: String?): LocalDateTime? {
    if (text.isNullOrBlank()) return null
    return runCatching { LocalDateTime.parse(text.trim(), OTA_FORMAT) }.getOrNull()
}

/** Istante dichiarato normalizzato AAAA-MM-GGTHH:MM; null = non reale, mai corretto. */
fun parseOtaInstant(raw: String?): String? =
    parseOtaInstantOrNull(raw)?.format(OTA_FORMAT)

private fun validVersion(v: OtaVersion?): OtaVersion? {
    if (v == null) return null
    val name = v.versionName.trim()
    return if (name.isNotEmpty() && v.versionCode > 0) OtaVersion(name, v.versionCode) else null
}

/**
 * Istruzioni di rollback SOLO da una versione precedente
 * dichiarata valida (codice strettamente minore
 * dell'installato); altrimenti lista vuota dichiarata.
 */
fun buildRollbackSteps(installed: OtaVersion, previous: OtaVersion?): List<String> {
    val prev = validVersion(previous) ?: return emptyList()
    if (prev.versionCode >= installed.versionCode) return emptyList()
    return listOf(
        "1. Fai un backup/export completo dei dati da Altro > Backup / Export e conservalo fuori dall'app",
        "2. Scarica il pacchetto della versione precedente dichiarata ${prev.versionName} (build ${prev.versionCode}) SOLO dal canale ufficiale di distribuzione dell'app",
        "3. Android non installa una build inferiore sopra la ${installed.versionName} (build ${installed.versionCode}): disinstalla EVO 4.0 — i dati SOLO locali non ancora sincronizzati andranno persi, dichiarato",
        "4. Installa il pacchetto della versione precedente ${prev.versionName} (build ${prev.versionCode})",
        "5. Accedi con le tue credenziali e lascia completare la sync: dati e storico su backend tornano dall'account, senza copie manuali",
        "6. Verifica in Altro > Aggiornamenti che la versione installata sia ${prev.versionName} (build ${prev.versionCode}) prima di riprendere l'uso",
    )
}

/**
 * Stato OTA dai soli dati dichiarati dal chiamante: installato,
 * disponibile (con note), differimento salvato, versione
 * precedente e istante di riferimento per giudicare il rinvio.
 */
fun buildOtaState(
    installedName: String?,
    installedCode: Long,
    available: OtaAvailableUpdate?,
    deferral: OtaDeferral?,
    previous: OtaVersion?,
    referenceAt: String?,
    releaseLabel: String? = null,
): OtaState {
    val installedLabel = buildAggiornamenti(installedName, installedCode, releaseLabel).versionLabel
    val declared = validVersion(available?.version)?.let { v ->
        available?.copy(version = v, publishedAt = parseOtaInstant(available.publishedAt))
    }
    val notes = declared?.notes?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
    var rejected = false
    val validAvailable = when {
        declared == null -> null
        installedCode <= 0 -> null // confronto non calcolabile: dichiarato sotto, mai presunto aggiornamento
        declared.version.versionCode > installedCode -> declared.copy(notes = notes)
        else -> { rejected = true; null }
    }
    val ref = parseOtaInstantOrNull(referenceAt)
    val deferralUntil = parseOtaInstantOrNull(deferral?.deferredUntil)
    val cleanDeferral = if (deferral != null && deferralUntil != null && deferral.deferCount > 0)
        OtaDeferral(deferralUntil.format(OTA_FORMAT), deferral.deferCount) else null
    val deferralActive = when {
        cleanDeferral == null -> false
        ref == null -> null
        else -> ref.isBefore(deferralUntil)
    }
    val prev = validVersion(previous)
    val steps = if (installedCode > 0)
        buildRollbackSteps(OtaVersion(installedName?.trim().orEmpty(), installedCode), prev)
    else emptyList()
    // Lotto 517 (rilievo E verifica remota 826): stato in linguaggio
    // utente breve — una frase per fatto, niente paragrafi tecnici.
    val statusText = buildString {
        append("Aggiornamenti da file APK.")
        when {
            installedCode <= 0 -> append(" Versione installata non leggibile.")
            validAvailable != null -> append(" Disponibile: ${validAvailable.version.versionName} (build ${validAvailable.version.versionCode}).")
            rejected -> append(" La versione indicata non e' piu' nuova di quella installata.")
            else -> append(" Nessuna versione piu' nuova indicata qui.")
        }
        if (validAvailable != null) {
            when (deferralActive) {
                true -> append(" Promemoria rinviato fino al ${cleanDeferral?.deferredUntil}.")
                false -> if (cleanDeferral != null) append(" Rinvio scaduto: promemoria di nuovo visibile.")
                null -> append(" Rinvio: data di riferimento non valida.")
            }
        }
        if (steps.isNotEmpty()) append(" Rollback possibile.")
    }
    return OtaState(
        installedLabel = installedLabel,
        installedCode = installedCode,
        available = validAvailable,
        notes = if (validAvailable != null) notes else emptyList(),
        availableRejected = rejected,
        deferral = cleanDeferral,
        deferralActive = deferralActive,
        previous = prev,
        rollbackSteps = steps,
        channelConnected = false,
        statusText = statusText,
    )
}

data class OtaDeferResult(
    val deferral: OtaDeferral?,
    val reason: String?,
)

/**
 * Rinvia il promemoria di un aggiornamento DICHIARATO: durata
 * solo tra quelle dichiarate [OTA_DEFER_DAYS] e istante di
 * partenza reale, altrimenti rifiuto dichiarato senza modifiche.
 * Il rinvio sposta solo il promemoria: nessun download o
 * installazione viene mai avviato da questa logica.
 */
fun deferOtaUpdate(current: OtaDeferral?, days: Long, fromInstant: String): OtaDeferResult {
    if (days !in OTA_DEFER_DAYS) {
        return OtaDeferResult(current, "Durata di rinvio di $days giorni non tra quelle dichiarate (${OTA_DEFER_DAYS.joinToString("/") } giorni): rinvio rifiutato, mai corretto")
    }
    val from = parseOtaInstantOrNull(fromInstant)
        ?: return OtaDeferResult(current, "Istante di partenza «$fromInstant» non valido (serve AAAA-MM-GGTHH:MM, data e ora reali): rinvio rifiutato, mai corretto")
    val count = (current?.takeIf { parseOtaInstantOrNull(it.deferredUntil) != null && it.deferCount > 0 }?.deferCount ?: 0) + 1
    return OtaDeferResult(OtaDeferral(from.plusDays(days).format(OTA_FORMAT), count), null)
}

/** Annulla il rinvio dichiarato: nessun rinvio presente = rifiuto dichiarato. */
fun clearOtaDeferral(current: OtaDeferral?): OtaDeferResult {
    if (current == null || parseOtaInstantOrNull(current.deferredUntil) == null) {
        return OtaDeferResult(null, "Nessun rinvio dichiarato da annullare: operazione rifiutata")
    }
    return OtaDeferResult(null, null)
}

// ---------- Stato schermata Aggiornamenti estesa (passo 136) ----------

/**
 * Stato schermata OTA (P1-23): versione installata reale (da
 * [buildAggiornamenti]) + parte dichiarata — aggiornamento
 * disponibile, versione precedente e istante di riferimento sono
 * SOLO quelli DICHIARATI in questa schermata e salvati in locale;
 * il canale OTA reale NON e' collegato (channelConnected=false
 * dichiarato): nessun controllo, download o installazione avviene
 * qui e non viene mai presunto un «sei aggiornato».
 */
data class OtaUiState(
    val base: AggiornamentiUiState,
    val installedName: String?,
    val installedCode: Long,
    /** Aggiornamento DICHIARATO in schermata (grezzo, prima della validazione di [buildOtaState]); null = non dichiarato. */
    val declaredAvailable: OtaAvailableUpdate?,
    /** Differimento dichiarato salvato; null = nessun rinvio dichiarato. */
    val deferral: OtaDeferral?,
    /** Versione precedente DICHIARATA in schermata (grezza); null = non dichiarata. */
    val declaredPrevious: OtaVersion?,
    /** Istante di riferimento dichiarato normalizzato; null = non impostato/valido dichiarato. */
    val referenceAt: String?,
    /** Stato OTA derivato dai soli dati dichiarati. */
    val ota: OtaState,
    val channelConnected: Boolean = false,
    val savedMessage: String? = null,
    /**
     * Stato del canale «APK Yoghi» via Worker (lotto 916, E98):
     * NOT_CHECKED finché Nicola non tocca «Controlla aggiornamenti»;
     * l'esito vero del controllo lo porta solo il ViewModel dopo la
     * chiamata reale — mai un esito presunto in questa sede.
     */
    val channel: UpdateChannelLogic.UpdateChannelState = UpdateChannelLogic.UpdateChannelState(),
) {
    val statusText: String get() = ota.statusText
}

/** Stato schermata dai soli dati dichiarati: riferimento non reale = null dichiarato, mai un «adesso» presunto. */
fun buildOtaUiState(
    installedName: String?,
    installedCode: Long,
    declaredAvailable: OtaAvailableUpdate?,
    deferral: OtaDeferral?,
    declaredPrevious: OtaVersion?,
    referenceAtRaw: String?,
    releaseLabel: String? = null,
): OtaUiState {
    val referenceAt = parseOtaInstant(referenceAtRaw)
    return OtaUiState(
        base = buildAggiornamenti(installedName, installedCode, releaseLabel),
        installedName = installedName,
        installedCode = installedCode,
        declaredAvailable = declaredAvailable,
        deferral = deferral,
        declaredPrevious = declaredPrevious,
        referenceAt = referenceAt,
        ota = buildOtaState(installedName, installedCode, declaredAvailable, deferral, declaredPrevious, referenceAt, releaseLabel),
        channelConnected = false,
    )
}

data class OtaAvailableResult(
    val available: OtaAvailableUpdate?,
    val reason: String?,
)

/**
 * Dichiara una versione disponibile: nome non vuoto e codice >0
 * richiesti, istante di pubblicazione (se presente) reale,
 * altrimenti rifiuto dichiarato senza modifiche; le note restano
 * solo le righe dichiarate (vuote scartate dalla logica pura).
 * La dichiarazione NON e' un controllo OTA: il canale resta non
 * collegato dichiarato.
 */
fun setOtaDeclaredAvailable(
    name: String,
    code: Long,
    notes: List<String>,
    publishedAt: String?,
): OtaAvailableResult {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return OtaAvailableResult(null, "Nome della versione disponibile vuoto: dichiarazione rifiutata")
    if (code <= 0) return OtaAvailableResult(null, "Codice build della versione disponibile «$code» non valido (serve un codice positivo): dichiarazione rifiutata")
    val published = if (publishedAt.isNullOrBlank()) null else parseOtaInstant(publishedAt)
        ?: return OtaAvailableResult(null, "Istante di pubblicazione «$publishedAt» non valido (serve AAAA-MM-GGTHH:MM reale): dichiarazione rifiutata, mai corretta")
    return OtaAvailableResult(OtaAvailableUpdate(OtaVersion(cleanName, code), notes, published), null)
}

data class OtaPreviousResult(
    val previous: OtaVersion?,
    val reason: String?,
)

/** Dichiara una versione precedente per il rollback: nome non vuoto e codice >0, altrimenti rifiuto dichiarato. */
fun setOtaDeclaredPrevious(name: String, code: Long): OtaPreviousResult {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return OtaPreviousResult(null, "Nome della versione precedente vuoto: dichiarazione rifiutata")
    if (code <= 0) return OtaPreviousResult(null, "Codice build della versione precedente «$code» non valido (serve un codice positivo): dichiarazione rifiutata")
    return OtaPreviousResult(OtaVersion(cleanName, code), null)
}

interface OtaStore {
    fun readDeclaredRaw(): String?
    fun writeDeclaredRaw(raw: String)
    fun readDeferralRaw(): String?
    fun writeDeferralRaw(raw: String)
    fun readReferenceRaw(): String?
    fun writeReferenceRaw(raw: String)
}

/** Salvataggio: persiste dichiarazioni (disponibile+precedente), differimento e riferimento dichiarato. */
fun persistOtaData(
    store: OtaStore,
    installedName: String?,
    installedCode: Long,
    declaredAvailable: OtaAvailableUpdate?,
    deferral: OtaDeferral?,
    declaredPrevious: OtaVersion?,
    referenceAt: String?,
    message: String = "Dati OTA dichiarati salvati su questo dispositivo",
    releaseLabel: String? = null,
): OtaUiState {
    store.writeDeclaredRaw(serializeOtaDeclared(declaredAvailable, declaredPrevious))
    store.writeDeferralRaw(serializeOtaDeferral(deferral))
    store.writeReferenceRaw(referenceAt ?: "")
    return buildOtaUiState(installedName, installedCode, declaredAvailable, deferral, declaredPrevious, referenceAt, releaseLabel)
        .copy(savedMessage = message)
}

// ---------- Persistenza tollerante delle dichiarazioni ----------
// Righe: AVAILABLE|nome|codice|pubblicatoIl ; NOTE|riga ; PREVIOUS|nome|codice

fun serializeOtaDeclared(available: OtaAvailableUpdate?, previous: OtaVersion?): String {
    val lines = ArrayList<String>()
    if (available != null) {
        lines.add("AVAILABLE|${available.version.versionName}|${available.version.versionCode}|${available.publishedAt ?: ""}")
        available.notes.map { it.trim() }.filter { it.isNotEmpty() }.forEach { lines.add("NOTE|$it") }
    }
    if (previous != null) lines.add("PREVIOUS|${previous.versionName}|${previous.versionCode}")
    return lines.joinToString("\n")
}

fun parseOtaDeclared(raw: String?): Pair<OtaAvailableUpdate?, OtaVersion?> {
    if (raw.isNullOrBlank()) return null to null
    var available: OtaAvailableUpdate? = null
    var previous: OtaVersion? = null
    val notes = ArrayList<String>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        when (f.firstOrNull()?.trim()) {
            "AVAILABLE" -> {
                if (f.size >= 3) {
                    val name = f[1].trim()
                    val code = f[2].trim().toLongOrNull()
                    val published = if (f.size >= 4) parseOtaInstant(f[3]) else null
                    if (name.isNotEmpty() && code != null && code > 0) {
                        available = OtaAvailableUpdate(OtaVersion(name, code), emptyList(), published)
                    }
                }
            }
            "NOTE" -> if (f.size >= 2 && available != null) {
                val note = f.drop(1).joinToString("|").trim()
                if (note.isNotEmpty()) notes.add(note)
            }
            "PREVIOUS" -> {
                if (f.size >= 3) {
                    val name = f[1].trim()
                    val code = f[2].trim().toLongOrNull()
                    if (name.isNotEmpty() && code != null && code > 0) previous = OtaVersion(name, code)
                }
            }
        }
    }
    if (available != null && notes.isNotEmpty()) available = available.copy(notes = notes)
    return available to previous
}

// ---------- Persistenza tollerante del differimento (una riga: finoA|conteggio) ----------

fun serializeOtaDeferral(deferral: OtaDeferral?): String =
    if (deferral == null) "" else "${deferral.deferredUntil}|${deferral.deferCount}"

fun parseOtaDeferral(raw: String?): OtaDeferral? {
    if (raw.isNullOrBlank()) return null
    val f = raw.trim().split("|")
    if (f.size < 2) return null
    val until = parseOtaInstantOrNull(f[0]) ?: return null
    val count = f[1].trim().toIntOrNull()?.takeIf { it > 0 } ?: return null
    return OtaDeferral(until.format(OTA_FORMAT), count)
}
