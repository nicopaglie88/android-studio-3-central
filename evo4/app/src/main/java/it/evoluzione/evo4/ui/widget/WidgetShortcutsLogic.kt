package it.evoluzione.evo4.ui.widget

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Logica pura WIDGET E SCORCIATOIE (checklist P2-02:
 * «Widget Android e scorciatoie (delta, passi, prossima azione)»).
 * - nessuna rete/Android API: i valori mostrati sono DICHIARATI
 *   dal chiamante (delta, passi con fonte+ora, prossima azione);
 *   un valore assente resta NON dichiarato, mai inventato;
 * - DELTA: segno unico come in Home (delta = introiti -
 *   fabbisogno, SPEC-HOME §3); delta non finito rifiutato
 *   conteggiato, mai corretto ne' stimato;
 * - PASSI: totale non negativo; split cardio/quotidiani mostrato
 *   SOLO se dichiarato (mai inventato, come in Home); fonte e ora
 *   sempre richieste per dichiarare i passi pronti: senza fonte
 *   i passi restano NON dichiarati, mai attribuiti a indovinare;
 *   passi negativi/non interi rifiutati conteggiati;
 * - PROSSIMA AZIONE: titolo dichiarato dal chiamante (in app
 *   deriva da heroFrom di HomeLogic); titolo vuoto = NON
 *   dichiarata; rotta sconosciuta rifiutata conteggiata, mai
 *   mappata a indovinare;
 * - SCORCIATOIE: struttura fissa di 4 scorciatoie ancorate a
 *   rotte reali dell'app (oggi/allenamento/diario/evoluzione,
 *   le voci della barra principale SPEC-HOME); una scorciatoia
 *   e' «pronta» solo se la sua rotta e' dichiarata presente dal
 *   chiamante, mai presunta;
 * - WIDGET ANDROID REALE collegato dal passo 343
 *   (widgetProviderConnected=true): EvoWidgetProvider
 *   (AppWidgetProvider registrato nel manifest, aggiornamento
 *   periodico 30 minuti) disegna questi contenuti dichiarati con
 *   RemoteViews; le scorciatoie dinamiche restano NON registrate;
 * - contenuti widget completi solo con delta, passi (con fonte)
 *   e prossima azione tutti dichiarati validi e zero rifiuti.
 */

data class WidgetShortcutSpec(val id: String, val label: String, val route: String)

val WidgetShortcutsSpec: List<WidgetShortcutSpec> = listOf(
    WidgetShortcutSpec("oggi", "Oggi", "oggi"),
    WidgetShortcutSpec("allenamento", "Allenamento", "allenamento"),
    WidgetShortcutSpec("diario", "Diario", "diario"),
    WidgetShortcutSpec("evoluzione", "Evoluzione", "evoluzione"),
)

val WidgetShortcutRoutes: Set<String> = WidgetShortcutsSpec.map { it.route }.toSet()

/** Dati dichiarati dal chiamante per i contenuti del widget. */
data class DeclaredWidgetData(
    val deltaKcal: Double? = null,
    val totalSteps: Long? = null,
    val cardioSteps: Long? = null,
    val dailySteps: Long? = null,
    val stepsSource: String? = null,
    val stepsTimeLabel: String? = null,
    val nextActionTitle: String? = null,
    val nextActionRoute: String? = null,
    /** Passo 397: etichetta del verdetto dell'analisi del mattino (solo da auto-feed Home reale); null = NON dichiarata. */
    val morningVerdictLabel: String? = null,
)

data class WidgetItemStatus(
    val id: String,
    val label: String,
    val ready: Boolean,
    val statusText: String,
)

data class WidgetShortcutsState(
    val items: List<WidgetItemStatus>,
    val deltaReady: Boolean,
    val stepsReady: Boolean,
    val nextActionReady: Boolean,
    /** Passo 397: verdetto del mattino pronto (riga aggiuntiva; non entra nella completezza storica delta/passi/azione). */
    val morningReady: Boolean = false,
    val readyShortcuts: Int,
    val totalShortcuts: Int,
    val rejectedCount: Int,
    /** Provider widget Android reale collegato dal passo 343 (EvoWidgetProvider). */
    val widgetProviderConnected: Boolean = true,
    /** Contenuti completi: solo dai dati dichiarati validi, zero rifiuti. */
    val contentComplete: Boolean,
    val statusText: String,
)

private fun fmtSteps(v: Long): String =
    String.format(java.util.Locale.ITALIAN, "%,d", v).replace(' ', '.').replace(',', '.')

private fun fmtDelta(v: Double): String {
    val s = fmtSteps(abs(v).roundToLong())
    return when { v < 0 -> "−$s kcal"; v > 0 -> "+$s kcal"; else -> "0 kcal" }
}

/**
 * Bozza LOCALE dei campi «Dati dichiarati» (lotto 557 — propagazione
 * della regola del lotto 554, guasto provato sul campo il 2026-12-25
 * sulla build 852 in Impostazioni): gli 8 campi erano legati con
 * `remember(d)` sull'INTERO oggetto dati dichiarati, cosi' QUALSIASI
 * ripubblicazione dei dati salvati (es. dichiarare/rimuovere una rotta
 * scorciatoia, che salva e ripubblica lo stato) REINIZIALIZZAVA tutti i
 * campi dai valori salvati e cancellava ogni testo non salvato.
 * Regola: la bozza nasce UNA volta dai valori salvati, vive in locale
 * mentre Nicola scrive e viene applicata SOLO dal pulsante di
 * salvataggio dati; una ripubblicazione non la sovrascrive MAI.
 */
data class WidgetFieldDrafts(
    val delta: String,
    val totalSteps: String,
    val cardioSteps: String,
    val dailySteps: String,
    val stepsSource: String,
    val stepsTime: String,
    val actionTitle: String,
    val actionRoute: String?,
)

/** Bozza iniziale dai soli valori salvati (formattazione della schermata). */
fun draftsFromDeclaredData(d: DeclaredWidgetData): WidgetFieldDrafts = WidgetFieldDrafts(
    delta = d.deltaKcal?.toString().orEmpty(),
    totalSteps = d.totalSteps?.toString().orEmpty(),
    cardioSteps = d.cardioSteps?.toString().orEmpty(),
    dailySteps = d.dailySteps?.toString().orEmpty(),
    stepsSource = d.stepsSource.orEmpty(),
    stepsTime = d.stepsTimeLabel.orEmpty(),
    actionTitle = d.nextActionTitle.orEmpty(),
    actionRoute = d.nextActionRoute,
)

/**
 * Dati salvati ripubblicati mentre l'utente scrive: la bozza in corso
 * VINCE sempre, invariata. Solo il salvataggio esplicito la applica.
 */
fun widgetDraftsAfterSavedState(draft: WidgetFieldDrafts, saved: DeclaredWidgetData): WidgetFieldDrafts = draft

fun buildWidgetShortcutsState(
    data: DeclaredWidgetData,
    declaredRoutes: Set<String>,
): WidgetShortcutsState {
    var rejected = 0

    // Delta: non finito = rifiutato, mai corretto.
    val deltaValid = when {
        data.deltaKcal == null -> false
        !data.deltaKcal.isFinite() -> { rejected++; false }
        else -> true
    }
    // Passi: negativi rifiutati; split parziale (un solo valore) rifiutato come incoerente.
    var stepsValid = false
    if (data.totalSteps != null) {
        when {
            data.totalSteps < 0 -> rejected++
            (data.cardioSteps == null) != (data.dailySteps == null) -> rejected++
            data.cardioSteps != null && (data.cardioSteps < 0 || data.dailySteps!! < 0) -> rejected++
            data.cardioSteps != null && data.cardioSteps + data.dailySteps!! != data.totalSteps -> rejected++
            data.stepsSource.isNullOrBlank() || data.stepsTimeLabel.isNullOrBlank() -> { /* non pronti, non rifiutati: fonte/ora mancanti dichiarate */ }
            else -> stepsValid = true
        }
    }
    // Prossima azione: titolo vuoto = non dichiarata; rotta sconosciuta = rifiutata.
    var nextValid = false
    if (!data.nextActionTitle.isNullOrBlank()) {
        if (data.nextActionRoute != null && data.nextActionRoute !in WidgetShortcutRoutes) rejected++
        else nextValid = true
    }

    val items = listOf(
        WidgetItemStatus("delta", "Delta del giorno", deltaValid,
            if (deltaValid) "Delta: ${fmtDelta(data.deltaKcal!!)} (segno unico Home, introiti − fabbisogno)"
            else "Delta: NON dichiarato, mai inventato"),
        WidgetItemStatus("passi", "Passi", stepsValid,
            if (stepsValid) {
                val split = if (data.cardioSteps != null) " (cardio ${fmtSteps(data.cardioSteps)} · quotidiani ${fmtSteps(data.dailySteps!!)})" else ""
                "Passi: ${fmtSteps(data.totalSteps!!)}$split · fonte ${data.stepsSource} · ${data.stepsTimeLabel}"
            } else "Passi: NON dichiarati con fonte e ora, mai inventati ne' attribuiti a indovinare"),
        WidgetItemStatus("prossima_azione", "Prossima azione", nextValid,
            if (nextValid) "Prossima azione: ${data.nextActionTitle}" +
                (data.nextActionRoute?.let { " → $it" } ?: "")
            else "Prossima azione: NON dichiarata, mai inventata"),
        // Passo 397: verdetto del mattino — pronto solo con etichetta non vuota; mai inventato.
        WidgetItemStatus("mattino", "Analisi del mattino", !data.morningVerdictLabel.isNullOrBlank(),
            if (!data.morningVerdictLabel.isNullOrBlank()) "Mattino: ${data.morningVerdictLabel.trim()}"
            else "Mattino: NON dichiarato, mai inventato"),
    )
    val morningValid = !data.morningVerdictLabel.isNullOrBlank()

    val readyShortcuts = WidgetShortcutsSpec.count { it.route in declaredRoutes }
    val unknownRoutes = declaredRoutes.count { it !in WidgetShortcutRoutes }
    if (unknownRoutes > 0) rejected += unknownRoutes

    val contentComplete = deltaValid && stepsValid && nextValid && rejected == 0 &&
        readyShortcuts == WidgetShortcutsSpec.size
    val statusText = buildString {
        append("Contenuti widget dai soli dati dichiarati: delta ${if (deltaValid) "pronto" else "NON dichiarato"}, passi ${if (stepsValid) "pronti con fonte e ora" else "NON dichiarati"}, prossima azione ${if (nextValid) "pronta" else "NON dichiarata"}, mattino ${if (morningValid) "pronto" else "NON dichiarato"}")
        append("; scorciatoie con rotta reale dichiarata $readyShortcuts/${WidgetShortcutsSpec.size}")
        if (rejected > 0) append("; $rejected valori dichiarati rifiutati (non finiti, negativi, incoerenti o rotte sconosciute), mai corretti ne' mappati")
        append(if (contentComplete) "; contenuti widget completi DICHIARATI" else "; contenuti widget completi NON dichiarati")
        append("; provider widget Android reale collegato dal passo 343 (EvoWidgetProvider): questa logica prepara i contenuti dichiarati che il provider disegna, scorciatoie dinamiche NON registrate")
    }
    return WidgetShortcutsState(
        items = items, deltaReady = deltaValid, stepsReady = stepsValid, nextActionReady = nextValid,
        morningReady = morningValid,
        readyShortcuts = readyShortcuts, totalShortcuts = WidgetShortcutsSpec.size,
        rejectedCount = rejected, widgetProviderConnected = true,
        contentComplete = contentComplete, statusText = statusText,
    )
}

// ---------- Persistenza tollerante ----------

/** Una riga: delta|totale|cardio|quotidiani|fonte|ora|azione|rottaAzione|verdettoMattino (vuoto = NON dichiarato; passo 397: il 9° campo e' opzionale, le righe storiche a 8 campi restano leggibili col mattino NON dichiarato). */
fun serializeWidgetData(data: DeclaredWidgetData): String = listOf(
    data.deltaKcal?.toString().orEmpty(),
    data.totalSteps?.toString().orEmpty(),
    data.cardioSteps?.toString().orEmpty(),
    data.dailySteps?.toString().orEmpty(),
    data.stepsSource.orEmpty(),
    data.stepsTimeLabel.orEmpty(),
    data.nextActionTitle.orEmpty(),
    data.nextActionRoute.orEmpty(),
    data.morningVerdictLabel.orEmpty(),
).joinToString("|")

/** Parse tollerante: campi non numerici/non finiti lasciati NON dichiarati, mai corretti. */
fun parseWidgetData(raw: String?): DeclaredWidgetData {
    if (raw.isNullOrBlank()) return DeclaredWidgetData()
    val f = raw.split("|")
    if (f.size != 8 && f.size != 9) return DeclaredWidgetData()
    fun dbl(i: Int): Double? = f[i].trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
    fun lng(i: Int): Long? = f[i].trim().toLongOrNull()
    fun txt(i: Int): String? = f[i].trim().ifBlank { null }
    return DeclaredWidgetData(
        deltaKcal = dbl(0), totalSteps = lng(1), cardioSteps = lng(2), dailySteps = lng(3),
        stepsSource = txt(4), stepsTimeLabel = txt(5), nextActionTitle = txt(6), nextActionRoute = txt(7),
        morningVerdictLabel = if (f.size == 9) txt(8) else null,
    )
}

fun serializeDeclaredRoutes(routes: Set<String>): String =
    routes.filter { it in WidgetShortcutRoutes }.sorted().joinToString(",")

fun parseDeclaredRoutes(raw: String?): Set<String> {
    if (raw.isNullOrBlank()) return emptySet()
    return raw.split(",").map { it.trim() }.filter { it in WidgetShortcutRoutes }.toSet()
}

// ---------- Stato schermata (passo 188) ----------

data class WidgetShortcutsUiState(
    val data: DeclaredWidgetData,
    val declaredRoutes: Set<String>,
    val widget: WidgetShortcutsState,
    /** Provider widget Android reale collegato dal passo 343 (EvoWidgetProvider). */
    val widgetProviderConnected: Boolean = true,
    val savedMessage: String? = null,
) {
    val statusText: String get() = widget.statusText
}

fun buildWidgetShortcutsUiState(
    data: DeclaredWidgetData,
    declaredRoutes: Set<String>,
): WidgetShortcutsUiState = WidgetShortcutsUiState(
    data = data,
    declaredRoutes = declaredRoutes,
    widget = buildWidgetShortcutsState(data, declaredRoutes),
    widgetProviderConnected = true,
)

data class WidgetDataOpResult(val data: DeclaredWidgetData, val reason: String?)

private fun hasWidgetSeparator(s: String?): Boolean =
    s != null && (s.contains('|') || s.contains('\n'))

/**
 * Sostituisce i dati dichiarati: un campo testuale con separatori
 * | o a capo = rifiuto senza modifiche, mai riscritto; gli altri
 * valori restano dichiarati com'e' e li valida buildWidgetShortcutsState
 * (non finiti/negativi/incoerenti rifiutati conteggiati, mai corretti).
 */
fun setDeclaredWidgetData(
    current: DeclaredWidgetData,
    newData: DeclaredWidgetData,
): WidgetDataOpResult {
    if (hasWidgetSeparator(newData.stepsSource) || hasWidgetSeparator(newData.stepsTimeLabel) ||
        hasWidgetSeparator(newData.nextActionTitle) || hasWidgetSeparator(newData.nextActionRoute))
        return WidgetDataOpResult(current, "Campo testuale con separatore | o a capo: rifiutato senza modifiche, mai riscritto")
    return WidgetDataOpResult(newData, null)
}

data class WidgetRouteOpResult(val routes: Set<String>, val reason: String?)

/** Dichiara o rimuove la presenza di una rotta: rotta sconosciuta = rifiuto senza modifiche, mai mappata. */
fun setDeclaredWidgetRoute(
    routes: Set<String>,
    route: String,
    present: Boolean,
): WidgetRouteOpResult {
    if (route !in WidgetShortcutRoutes)
        return WidgetRouteOpResult(routes, "Rotta «$route» sconosciuta alle scorciatoie: rifiutata, mai mappata a indovinare")
    return WidgetRouteOpResult(if (present) routes + route else routes - route, null)
}

/** Parse numero dichiarato per la schermata: vuoto = NON dichiarato (null valido); non numerico/non finito = rifiutato (sentinella NaN). */
fun parseWidgetDouble(raw: String?): Double? =
    raw?.trim()?.takeIf { it.isNotEmpty() }?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() }

fun parseWidgetLong(raw: String?): Long? =
    raw?.trim()?.takeIf { it.isNotEmpty() }?.toLongOrNull()

interface WidgetShortcutsStore {
    fun readDataRaw(): String?
    fun writeDataRaw(raw: String)
    fun readRoutesRaw(): String?
    fun writeRoutesRaw(raw: String)
}

fun persistWidgetShortcutsData(
    store: WidgetShortcutsStore,
    data: DeclaredWidgetData,
    declaredRoutes: Set<String>,
    message: String = "Contenuti widget e scorciatoie salvati su questo dispositivo",
): WidgetShortcutsUiState {
    store.writeDataRaw(serializeWidgetData(data))
    store.writeRoutesRaw(serializeDeclaredRoutes(declaredRoutes))
    return buildWidgetShortcutsUiState(data, declaredRoutes).copy(savedMessage = message)
}
