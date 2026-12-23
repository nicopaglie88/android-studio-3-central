package it.evoluzione.evo4.ui.widget

import it.evoluzione.evo4.ui.home.BalanceState
import it.evoluzione.evo4.ui.home.HeroKind
import it.evoluzione.evo4.ui.home.HomeState
import it.evoluzione.evo4.ui.home.MorningVerdict
import it.evoluzione.evo4.ui.home.StepsState
import kotlin.math.roundToLong

/**
 * Logica pura dell'ALIMENTAZIONE AUTOMATICA DEL WIDGET DAI DATI VERI
 * (passo 377, fronte 3, sotto-aree A+B). Finora il widget mostrava solo
 * contenuti DICHIARATI A MANO nella sua schermata: con la Home reale
 * (passo 353) i dati veri esistono in app ma non arrivavano mai al
 * widget. Ora:
 * (A) AUTO-FEED DA HOME — widgetDataFromHome costruisce i contenuti del
 *     widget SOLO dagli stati pronti della Home reale:
 *     - delta solo da BalanceState.Ready (segno unico, come in Home);
 *       NotCalculable/Empty/ProfileIncomplete = delta NON alimentato;
 *     - passi solo da StepsState.Ready: totale non negativo e intero
 *       (passi frazionari = rifiuto conteggiato, mai arrotondati);
 *       split cardio/quotidiani alimentato SOLO se entrambi presenti,
 *       interi e coerenti col totale (somma diversa = passi rifiutati
 *       conteggiati, mai corretti); fonte vuota = passi NON alimentati
 *       (mai attribuiti a indovinare, come in Home);
 *     - prossima azione dal titolo hero reale, con rotta mappata SOLO
 *       per tipo hero dichiarato: allenamento (riprendi/inizia/crea
 *       scheda) -> «allenamento», pasto mancante -> «diario», tutto il
 *       resto (peso, riposo, errore) -> «oggi»; titolo vuoto = azione
 *       NON alimentata.
 * (B) FRESCHEZZA ONESTA — widgetFreshness dichiara l'eta' dei dati del
 *     widget dall'istante di alimentazione persistito: mai alimentato
 *     = dichiarato; istante nel futuro = rifiutato dichiarato; entro
 *     il periodo del provider (30 minuti) = fresco; oltre = STALE
 *     dichiarato con l'eta', mai presentato come attuale.
 * Nessuna rete, nessuna API Android: il cablaggio (ViewModel +
 * MainActivity + provider) persiste dati+istante nelle stesse
 * SharedPreferences «evo4_widget» e chiede l'aggiornamento al provider.
 */

data class WidgetAutoFeedResult(
    val data: DeclaredWidgetData,
    val fedFields: List<String>,
    val rejectedCount: Int,
    val statusText: String,
)

private fun integralSteps(v: Double): Long? =
    if (v.isFinite() && v >= 0.0 && v == v.roundToLong().toDouble()) v.roundToLong() else null

fun widgetDataFromHome(home: HomeState): WidgetAutoFeedResult {
    var rejected = 0
    val fed = ArrayList<String>()

    val delta = when (val b = home.balance) {
        is BalanceState.Ready -> { fed.add("delta"); b.deltaKcal }
        else -> null
    }

    var stepsData: DeclaredWidgetData? = null
    when (val s = home.steps) {
        is StepsState.Ready -> {
            val total = integralSteps(s.total)
            when {
                total == null -> rejected++
                s.sourceLabel.isBlank() -> { /* fonte assente: NON alimentati, mai attribuiti */ }
                else -> {
                    var cardio: Long? = null
                    var daily: Long? = null
                    var splitOk = true
                    if (s.cardioSteps != null && s.dailySteps != null) {
                        val c = integralSteps(s.cardioSteps)
                        val d = integralSteps(s.dailySteps)
                        if (c == null || d == null || c + d != total) splitOk = false
                        else { cardio = c; daily = d }
                    }
                    if (!splitOk) rejected++
                    else {
                        fed.add("passi")
                        stepsData = DeclaredWidgetData(
                            totalSteps = total, cardioSteps = cardio, dailySteps = daily,
                            stepsSource = s.sourceLabel, stepsTimeLabel = s.sourceTime,
                        )
                    }
                }
            }
        }
        else -> { /* NoSource/Waiting: passi NON alimentati */ }
    }

    val actionTitle = home.hero.title.takeIf { it.isNotBlank() }
    val actionRoute = if (actionTitle == null) null else when (home.hero.kind) {
        HeroKind.RESUME_WORKOUT, HeroKind.TODAY_WORKOUT, HeroKind.CREATE_FIRST_PLAN -> "allenamento"
        HeroKind.MISSING_MEAL -> "diario"
        HeroKind.MISSING_WEIGHT, HeroKind.REST, HeroKind.ERROR -> "oggi"
    }
    if (actionTitle != null) fed.add("prossima_azione")

    // Passo 397: verdetto del mattino alimentato SOLO da un'analisi reale
    // con verdetto calcolato; DATI_INSUFFICIENTI o analisi assente = NON
    // alimentato dichiarato, mai un verdetto inventato.
    val morningLabel = home.morning?.takeIf { it.verdict != MorningVerdict.DATI_INSUFFICIENTI }?.verdict?.label
    if (morningLabel != null) fed.add("mattino")

    val data = DeclaredWidgetData(
        deltaKcal = delta,
        totalSteps = stepsData?.totalSteps, cardioSteps = stepsData?.cardioSteps,
        dailySteps = stepsData?.dailySteps, stepsSource = stepsData?.stepsSource,
        stepsTimeLabel = stepsData?.stepsTimeLabel,
        nextActionTitle = actionTitle, nextActionRoute = actionRoute,
        morningVerdictLabel = morningLabel,
    )
    val statusText = buildString {
        append("Widget alimentato dai dati veri della Home: campi alimentati ${fed.size}/4 (${fed.joinToString(", ").ifEmpty { "nessuno" }})")
        if (delta == null) append("; delta NON alimentato (bilancio non pronto in Home)")
        if (stepsData == null) append("; passi NON alimentati (fonte non pronta in Home)")
        if (actionTitle == null) append("; prossima azione NON alimentata (hero senza titolo)")
        if (morningLabel == null) append("; mattino NON alimentato (analisi assente o dati insufficienti in Home)")
        if (rejected > 0) append("; $rejected valori Home rifiutati (passi frazionari o split incoerente), mai corretti ne' arrotondati")
        append("; cio' che non e' alimentato resta «NON dichiarato» sul widget, mai inventato")
    }
    return WidgetAutoFeedResult(data, fed, rejected, statusText)
}

// ---------- (B) Freschezza ----------

enum class WidgetFreshnessKind { NEVER_FED, FRESH, STALE, INVALID }

data class WidgetFreshness(
    val kind: WidgetFreshnessKind,
    val ageMinutes: Long?,
    val statusText: String,
)

fun widgetFreshness(fedAtEpochMillis: Long?, nowEpochMillis: Long): WidgetFreshness {
    if (fedAtEpochMillis == null || fedAtEpochMillis <= 0L) return WidgetFreshness(
        WidgetFreshnessKind.NEVER_FED, null,
        "Dati widget: mai alimentati dai dati veri (solo contenuti dichiarati a mano, se presenti)")
    val ageMs = nowEpochMillis - fedAtEpochMillis
    if (ageMs < 0) return WidgetFreshness(
        WidgetFreshnessKind.INVALID, null,
        "Dati widget: istante di alimentazione nel futuro, rifiutato dichiarato, mai presentato come attuale")
    val ageMin = ageMs / 60_000L
    return if (ageMs <= EvoWidgetUpdateSpec.updatePeriodMillis.toLong()) WidgetFreshness(
        WidgetFreshnessKind.FRESH, ageMin,
        "Dati widget aggiornati ${if (ageMin <= 0) "ora" else "$ageMin min fa"} dai dati veri della Home")
    else WidgetFreshness(
        WidgetFreshnessKind.STALE, ageMin,
        "Dati widget NON recenti: alimentati $ageMin min fa (oltre il periodo di ${EvoWidgetUpdateSpec.updatePeriodMillis / 60000} min), dichiarati STALE, mai presentati come attuali")
}

/** Parse tollerante dell'istante persistito: non numerico/non positivo = mai alimentato. */
fun parseWidgetFedAt(raw: String?): Long? = raw?.trim()?.toLongOrNull()?.takeIf { it > 0 }
