package it.evoluzione.evo4.ui.allenamento

import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.home.fmtDecIT
import it.evoluzione.evo4.ui.seduta.presunteUnicaTesto
import it.evoluzione.evo4.ui.home.fmtIntIT
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.MergedSession

/**
 * Logica pura della sezione Allenamento — nessuna dipendenza Compose/Android,
 * verificabile su host. Regole oneste (SPEC-HOME §3):
 * - nessuna scheda/seduta locale = stato vuoto dichiarato, mai dati inventati;
 * - la seduta ACTIVE (in corso) ha sempre la precedenza in testata;
 * - le bozze DRAFT scadute (>7 giorni, regola EVO 3.0 LAB) NON sono proposte
 *   per la ripresa: restano nello storico solo le sedute completate;
 * - progresso e volume contano solo le serie completate.
 */
data class StartableDay(val planId: String, val planName: String, val day: PlanDayRecord) {
    val targetSets: Int get() = day.exercises.sumOf { it.targetSets }
    val summary: String get() = "${day.exercises.size} esercizi · $targetSets serie target"
}

data class PlanRow(
    val plan: WorkoutPlanRecord,
    val days: List<StartableDay>,
)

data class SessionRow(
    val session: WorkoutSessionRecord,
    val title: String,
    val progressText: String,
    val volumeText: String?,
)

/**
 * Lotto 528: scheda teorica della giornata proposta dalla scheda
 * attiva (anteprima di sola lettura) + giornate tra cui Nicola puo'
 * cambiare. Null se la scheda attiva non ha giornate.
 */
data class TheoreticalDayView(
    val planId: String,
    val planName: String,
    val proposed: PlanDayRecord,
    val lines: List<String>,
    val summary: String,
    val dayChoices: List<PlanDayRecord>,
)

data class AllenamentoState(
    val header: String,
    /** Seduta in corso da riprendere, se esiste. */
    val active: SessionRow?,
    /** Bozze non scadute da riprendere (mai le scadute). */
    val resumableDrafts: List<SessionRow>,
    val plans: List<PlanRow>,
    /** Ultime sedute completate, dalla piu' recente (max 5). */
    val recentCompleted: List<SessionRow>,
    /** Stato vuoto onesto quando non c'e' nulla da mostrare. */
    val emptyText: String?,
    /** Lotto 528: teorica della giornata proposta; null = nessuna. */
    val theoretical: TheoreticalDayView? = null,
    /** Lotto 535: opzioni di avvio PESI in un unico punto (libera o giornata di scheda). */
    val pesiStartOptions: List<PesiStartOption> = emptyList(),
    /** Lotto 883 (correzione K4): minuti cardio di OGGI dai dati Health
     * (daily_values cardio_training_min, gli stessi della Dashboard);
     * null = nessun dato Health per oggi. */
    val todayCardioMin: Double? = null,
    /** Lotto 883: passi di OGGI dai dati Health; null = nessun dato. */
    val todaySteps: Double? = null,
    /** Lotto 896 (scheda n. 12, E86) + 897: riga battito live/zona per
     *  la sessione Cardio attiva, calcolata dal chiamante (BLE + FCmax)
     *  e portata NELLO STATO: un parametro nuovo su AllenamentoScreen
     *  cambia la firma e invalida la baseline detekt (CI 1099). */
    val cardioLiveLine: String? = null,
    /** Lotto 908 (E93, scheda n. 15): ultime sedute Cardio/Camminata dal
     *  canale sessioni (MergedSession), righe distinte dalle Pesi. */
    val recentActivity: List<RecentActivityRow> = emptyList(),
    /** Lotto 909 (correzione CI del 908): apertura dell'analisi di una
     *  seduta attività — NELLO STATO, non come parametro di
     *  AllenamentoScreen: un parametro nuovo cambia la firma e invalida
     *  la baseline detekt (stesso schema del lotto 896, CI 1099). */
    val onOpenActivity: ((MergedSession) -> Unit)? = null,
    /** Lotto 976 (scheda n. 30, E113): cancellazione di una seduta
     *  attività registrata (pressione lunga + conferma sulle righe
     *  recentActivity) — NELLO STATO, stesso schema di onOpenActivity
     *  (la firma di AllenamentoScreen non cambia). */
    val onDeleteActivity: ((MergedSession) -> Unit)? = null,
)

/**
 * «Prossima azione» (lotto 583, decisione di Nicola 2026-12-25 15:04):
 * la card esce dalla Home/Oggi e vive qui in Allenamento. Testo dalla
 * seduta in corso, dalla giornata teorica proposta o, in assenza,
 * dall'intestazione di stato — mai un'azione inventata.
 */
fun nextActionText(state: AllenamentoState): String = when {
    state.active != null -> "Riprendi la seduta in corso: ${state.active.title}"
    // G7 (verifica remota 2026-12-25): la proposta e' A ROTAZIONE —
    // mai «Oggi:» davanti a un nome-giorno diverso da oggi.
    state.theoretical != null -> "Prossima giornata: ${state.theoretical.proposed.label} (${state.theoretical.planName}) — avvio dalla card proposta qui sotto"
    state.plans.isEmpty() -> "Crea la tua prima scheda per iniziare"
    else -> state.header
}

/**
 * Pagina Allenamento «Palestra» (lotto 607, disegno approvato da Nicola
 * il 2026-12-26, mockup 14): logica pura della nuova impaginazione.
 * - UNA sola proposta (G7): etichetta fissa «Prossima giornata della
 *   scheda», mai «Oggi» con un altro nome-giorno;
 * - le altre giornate sono righe compatte avviabili al tocco;
 * - monitoraggio in UNA parola (attivo/fermo), dettagli solo in
 *   Evoluzione/Diagnostica;
 * - G3: i due pulsanti della card proposta hanno la STESSA altezza
 *   dichiarata (48dp) e testo su una riga;
 * - G6: l'etichetta dei quadrati ha margine interno dichiarato, mai a
 *   filo del bordo del quadrato.
 */
object GymHomeLogic {
    /** Altezza unica dei pulsanti AVVIA / Cambia giornata (G3). */
    const val PROPOSAL_BUTTON_HEIGHT_DP: Int = 48
    /** Margine interno orizzontale dell'etichetta nei quadrati (G6). */
    const val SQUARE_LABEL_H_PADDING_DP: Int = 6
    /** Diametro del LED della riga monitoraggio compatta. */
    const val MONITOR_LED_DP: Int = 9
    /** Lotto 782 (E54, quadro C.3): quadrati sessione compatti (erano ~290 px). */
    const val SQUARE_ICON_DP: Int = 28
    const val SQUARE_V_PADDING_DP: Int = 10

    /**
     * Lotto 782 (E54, quadro C.3): con una seduta in corso la primaria è
     * UNA sola — «Riprendi» (striscia in testa). La card proposta non
     * compete: AVVIA resta visibile ma disabilitato finché la seduta
     * non viene ripresa o chiusa.
     */
    fun proposalBlockedByActive(state: AllenamentoState): Boolean = state.active != null

    /** Nota mostrata nella card proposta quando l'avvio è bloccato dalla seduta in corso. */
    fun proposalBlockedText(state: AllenamentoState): String =
        "Seduta in corso: riprendila o chiudila prima di avviarne un'altra"

    /** Etichetta della card proposta: mai «Oggi», sempre la rotazione. */
    fun proposalLabel(planName: String): String =
        "PESI · PROSSIMA GIORNATA DELLA SCHEDA «${planName.uppercase()}»"

    /** Dettaglio proposta: «8 esercizi · 17 serie · pause 90-150s». */
    fun proposalDetail(day: PlanDayRecord): String {
        val base = "${day.exercises.size} esercizi · ${day.exercises.sumOf { it.targetSets }} serie"
        val rests = day.exercises.mapNotNull { it.restSeconds }.distinct().sorted()
        return when {
            rests.isEmpty() -> base
            rests.size == 1 -> "$base · pausa ${rests.first()}s"
            else -> "$base · pause ${rests.first()}-${rests.last()}s"
        }
    }

    /** Giornate diverse dalla proposta, in ordine di scheda (righe «Le altre giornate»). */
    fun otherDays(state: AllenamentoState): List<PlanDayRecord> {
        val theo = state.theoretical ?: return emptyList()
        return theo.dayChoices.filter { it.position != theo.proposed.position }
    }

    /** Riga compatta di una giornata alternativa: «7 esercizi · 17 serie». */
    fun otherDayDetail(day: PlanDayRecord): String =
        "${day.exercises.size} esercizi · ${day.exercises.sumOf { it.targetSets }} serie"

    /** Stato monitoraggio in una parola sola (riga compatta palestra). */
    fun monitorWord(running: Boolean): String = if (running) "attivo" else "fermo"

    /** Testo della riga monitoraggio compatta: LED + stato in una parola. */
    fun monitorRowText(running: Boolean): String =
        "Rilevamento automatico ${monitorWord(running)}"
}

/**
 * Lotto 597 (S1, collaudo 2026-12-25 19:24): le card in testa ad
 * Allenamento (intestazione «Seduta in corso» e «Prossima azione»)
 * devono essere TOCCABILI e portare alla seduta in corso, come la card
 * in lista. Id della seduta da riprendere, o null se non ce n'e' una
 * attiva (le card restano testo, mai un tocco morto che promette).
 */
fun resumeTargetId(state: AllenamentoState): String? = state.active?.session?.id

/**
 * Lotto 597 (S4, collaudo 2026-12-25 19:24): su Neon risultavano DUE
 * sedute ACTIVE della stessa giornata nello stesso giorno. All'avvio
 * di una giornata, se esiste gia' una seduta ACTIVE (o DRAFT non
 * scaduta) per quella giornata e quella data, si RIPRENDE quella —
 * mai crearne una seconda.
 */
fun existingSessionForDay(
    sessions: List<WorkoutSessionRecord>, dayLabel: String, dateIso: String,
): WorkoutSessionRecord? = sessions
    .filter {
        it.planDayLabel == dayLabel && it.sessionDate == dateIso &&
            (it.status == SessionStatus.ACTIVE ||
                (it.status == SessionStatus.DRAFT && !WorkoutSessionRecord.isDraftExpired(it, dateIso)))
    }
    .sortedByDescending { it.startedAt ?: it.sessionDate }
    .firstOrNull()

/**
 * Lotto 871 (pacchetto K, K3/K4 — mockup chat 4 n. 31–34): selettore
 * tipo in testa e UNA scheda del tipo scelto. Modi dell'azione di
 * avvio nella scheda: PRIMARIO pieno quando oggi quel tipo non è
 * ancora fatto (l'unica azione possibile è avviare), SECONDARIO a
 * contorno quando è già fatto, BLOCCATO finché una seduta è aperta.
 */
enum class TipoCardMode { PRIMARIO, SECONDARIO, BLOCCATO }

fun tipoStartMode(doneToday: Boolean, anyActive: Boolean): TipoCardMode = when {
    anyActive -> TipoCardMode.BLOCCATO
    doneToday -> TipoCardMode.SECONDARIO
    else -> TipoCardMode.PRIMARIO
}

/** Seduta PESI completata OGGI (la più recente), o null: la scheda «fatto oggi». */
fun todayCompletedPesi(state: AllenamentoState, todayIso: String): SessionRow? =
    state.recentCompleted.firstOrNull { it.session.sessionDate == todayIso }

/** Durata in minuti tra due istanti ISO; null onesto se assenti o non parsabili. */
fun sessionDurationMinutes(startedAt: String?, endedAt: String?): Int? {
    val start = startedAt?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() } ?: return null
    val end = endedAt?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() } ?: return null
    val minutes = java.time.Duration.between(start, end).toMinutes()
    return if (minutes >= 0) minutes.toInt() else null
}

/**
 * Righe della scheda PESI fatto-oggi (mockup 31): scheda/giornata,
 * esercizi e serie, volume, durata, calorie presunte salvate alla
 * chiusura (E78) quando presenti — mai valori inventati.
 */
fun pesiDoneRows(row: SessionRow): List<String> {
    val s = row.session
    val rows = mutableListOf<String>()
    rows += "${row.title} · ${s.exercises.size} esercizi · ${row.progressText}"
    row.volumeText?.let { rows += it.replaceFirstChar { c -> c.uppercase() } }
    sessionDurationMinutes(s.startedAt, s.endedAt)?.let { rows += "Durata $it′" }
    // Lotto 925 (A6/T6-37): fornitore unico delle presunte di seduta —
    // stessa riga del dettaglio e della Dashboard (istantanea di chiusura).
    presunteUnicaTesto(s)?.takeIf { testo -> testo.isNotBlank() }?.let { rows += it }
    return rows
}

/**
 * Ultima riga nota del tipo dalle righe della vista sessioni
 * (manuali fuse + automatiche, formato «TIPO hh:mm–hh:mm (…)»):
 * per Cardio/Camminata la scheda mostra l'ultima sessione registrata
 * dal canale sessioni, senza inventare misure che quel canale non ha.
 */
fun lastManualRowFor(rows: List<String>, type: it.evoluzione.evo4.ui.sessioni.ManualSessionType): String? =
    rows.lastOrNull { it.startsWith(type.name) }

/**
 * Lotto 883 (correzione K4, collaudo chat 6 su 1085): la giornata Cardio
 * si presenta DAI DATI HEALTH di oggi (cardio_training_min di
 * daily_values, lo stesso numero che la Dashboard mostra), non solo
 * dalle sessioni locali: con 129' di cardio Health la scheda NON puo'
 * dire «non ancora oggi». Il ripiego «Ultima» resta solo se oggi non
 * c'e' cardio nei dati Health.
 */
fun cardioDoneToday(todayCardioMin: Double?): Boolean =
    todayCardioMin != null && todayCardioMin > 0.0

/**
 * Riga del TOTALE giornaliero Cardio dai dati Health (movimento
 * complessivo del giorno, NON la durata di una seduta): dal lotto 954
 * (scheda n. 25) l'etichetta lo dichiara «totale», per non confonderlo
 * con la durata vera della seduta registrata (cardioSessionLine).
 * Vuote senza cardio oggi.
 */
fun cardioDayRows(todayCardioMin: Double?): List<String> =
    if (cardioDoneToday(todayCardioMin)) listOf("Cardio totale oggi: ${fmtIntIT(todayCardioMin!!)}′ · movimento giornaliero dai dati Health")
    else emptyList()

/**
 * Lotto 954 (C1, scheda n. 25): seduta Cardio di OGGI dal registro
 * sessioni (la riga più recente di recentActivity con data Rome =
 * oggi), o null: senza una seduta registrata vera la scheda NON ha
 * un tap-analisi da offrire (mai una seduta inventata, I-ALL-01).
 */
fun todayCardioActivity(state: AllenamentoState, todayIso: String): RecentActivityRow? =
    state.recentActivity.firstOrNull { it.title == "Cardio" && it.dateText == todayIso }

/** Lotto 954: riga della seduta Cardio registrata — durata VERA della
 *  seduta e suoi orari (detailText), distinta dal totale giornaliero. */
fun cardioSessionLine(row: RecentActivityRow): String =
    "Seduta registrata: ${row.detailText} · tocca la scheda per l'analisi"

/**
 * Lotto 954: righe della scheda giornata Cardio in ordine di lettura:
 * prima la seduta registrata di oggi (se c'è), poi il totale
 * giornaliero Health (se c'è). Vuote senza entrambi.
 */
fun cardioDayLines(todayCardioMin: Double?, todaySession: RecentActivityRow?): List<String> =
    (todaySession?.let { listOf(cardioSessionLine(it)) } ?: emptyList()) + cardioDayRows(todayCardioMin)

/**
 * Lotto 883 — Camminata: daily_values non ha un contatore minuti
 * distinto per la camminata (le sessioni di cammino confluiscono nel
 * cardio, I-DAT-04). La giornata si presenta coi PASSI di oggi dai
 * dati Health, dichiarati come passi: mai una seduta inventata.
 * Vuote senza passi oggi.
 */
fun camminataDayRows(todaySteps: Double?): List<String> =
    if (todaySteps != null && todaySteps > 0.0) listOf("Oggi: ${fmtIntIT(todaySteps)} passi · dati Health")
    else emptyList()

data class AllenamentoInput(
    val plans: List<WorkoutPlanRecord>,
    val sessions: List<WorkoutSessionRecord>,
    val todayIso: String,
    /** Lotto 883: dati Health di oggi (snapshot daily_values), se presenti. */
    val todayCardioMin: Double? = null,
    val todaySteps: Double? = null,
    /** Lotto 908 (E93): sedute chiuse del canale sessioni (registro
     *  ManualControlState.closed); default vuoto = comportamento di prima. */
    val closedMerged: List<MergedSession> = emptyList(),
)

/**
 * Lotto 908 (E93, scheda n. 15): riga «Ultime sedute» per una seduta
 * Cardio/Camminata del canale sessioni. Porta la MergedSession vera:
 * il tap apre la sua analisi esistente (riepilogo summaryLines),
 * mai una seduta Pesi costruita.
 */
data class RecentActivityRow(
    val merged: MergedSession,
    val title: String,
    val detailText: String,
    val dateText: String,
    /** Lotto 974 (scheda n. 33): tipo della riga, per il riepilogo separato per tipo. */
    val type: ManualSessionType = merged.type,
)

/**
 * Lotto 986 (E111/T6-46): riga della derivazione UNICA di «Ultime
 * sedute» — esattamente una sorgente valorizzata (Pesi Room oppure
 * attivita' del registro sessioni), con l'istante di FINE reale
 * usato per l'ordine comune. Sostituisce le due derivazioni a
 * blocchi dei lotti 908/974 (recentPesiForTipo/recentActivityForTipo,
 * rimosse): la sezione mostrava le liste in blocco, senza ordine di
 * recenza comune ne' tetto complessivo, e la Pesi del 29/12 restava
 * fuori (riprova chat 6 sulla 1170).
 */
data class RecentUnifiedRow(
    val endSec: Long,
    val pesi: SessionRow? = null,
    val activity: RecentActivityRow? = null,
) {
    val type: ManualSessionType get() = if (pesi != null) ManualSessionType.PESI else activity!!.type
}

/** Istante di fine (epoch sec) di una seduta Pesi: endedAt ISO,
 *  ripiego startedAt, ripiego sessionDate a fine giornata
 *  Europe/Rome — mai un istante inventato fuori dal giorno vero. */
fun pesiEndEpochSec(s: WorkoutSessionRecord): Long {
    val iso = s.endedAt ?: s.startedAt
    if (iso != null) {
        runCatching { return java.time.Instant.parse(iso).epochSecond }
    }
    return java.time.LocalDate.parse(s.sessionDate)
        .atTime(23, 59, 59)
        .atZone(java.time.ZoneId.of("Europe/Rome"))
        .toEpochSecond()
}

/**
 * Lotto 986 (E111/T6-46): derivazione unica di «Ultime sedute» —
 * fusione delle due liste, ordine per istante di fine reale
 * decrescente (a pari istante ordine stabile: Pesi prima delle
 * attivita'), UN tetto complessivo [limit] (default 6, la
 * dimensione osservata della sezione nel rilievo). I pool di
 * ingresso restano le derivazioni esistenti (max 5 per tipo).
 */
fun recentUnifiedRows(
    pesi: List<SessionRow>,
    activity: List<RecentActivityRow>,
    limit: Int = 6,
): List<RecentUnifiedRow> =
    (pesi.map { RecentUnifiedRow(pesiEndEpochSec(it.session), pesi = it) } +
        activity.map { RecentUnifiedRow(it.merged.endSec, activity = it) })
        .sortedByDescending { it.endSec }
        .take(limit)

/**
 * Lotto 986 (scheda n. 33 / E116, ex lotto 974): la separazione per
 * tipo resta, come FILTRO sulla derivazione unica — in Pesi solo
 * Pesi, in Cardio solo Cardio, in Camminata solo Camminata.
 */
fun recentUnifiedForTipo(rows: List<RecentUnifiedRow>, tipo: ManualSessionType): List<RecentUnifiedRow> =
    rows.filter { it.type == tipo }

private fun hhmmRomeOf(sec: Long): String =
    java.time.Instant.ofEpochSecond(sec)
        .atZone(java.time.ZoneId.of("Europe/Rome"))
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))

private fun dateRomeOf(sec: Long): String =
    java.time.Instant.ofEpochSecond(sec)
        .atZone(java.time.ZoneId.of("Europe/Rome"))
        .toLocalDate().toString()

/**
 * Lotto 908: ultime sedute CARDIO/CAMMINATA dal registro sessioni,
 * dalla piu' recente (inizio decrescente), max [limit]. Le MergedSession
 * PESI del registro restano fuori: le sedute Pesi hanno gia' la loro
 * derivazione Room in recentCompleted — niente doppioni.
 */
fun recentActivityRows(closed: List<MergedSession>, limit: Int = 5): List<RecentActivityRow> =
    closed
        .filter { it.type == ManualSessionType.CARDIO || it.type == ManualSessionType.CAMMINATA }
        .sortedByDescending { it.startSec }
        .take(limit)
        .map { m ->
            val title = if (m.type == ManualSessionType.CARDIO) "Cardio" else "Camminata"
            RecentActivityRow(
                merged = m,
                title = title,
                detailText = "${m.durationSec / 60}′ · ${hhmmRomeOf(m.startSec)}–${hhmmRomeOf(m.endSec)}",
                dateText = dateRomeOf(m.startSec),
            )
        }

private fun sessionRow(s: WorkoutSessionRecord): SessionRow {
    val title = s.planDayLabel ?: "Seduta libera"
    val progress = "${s.completedSets}/${s.totalSets} serie"
    val volume = if (s.totalVolumeKg > 0.0) "volume ${fmtDecIT(s.totalVolumeKg, if (s.totalVolumeKg % 1.0 == 0.0) 0 else 1)} kg" else null
    return SessionRow(s, title, progress, volume)
}

fun buildAllenamento(input: AllenamentoInput): AllenamentoState {
    val active = input.sessions
        .filter { it.status == SessionStatus.ACTIVE }
        .sortedByDescending { it.startedAt ?: it.sessionDate }
        .firstOrNull()?.let { sessionRow(it) }

    val drafts = input.sessions
        .filter { it.status == SessionStatus.DRAFT && !WorkoutSessionRecord.isDraftExpired(it, input.todayIso) }
        .sortedByDescending { it.sessionDate }
        .map { sessionRow(it) }

    // Scheda attiva prima, poi le altre per nome: ordine stabile e prevedibile.
    val orderedPlans = input.plans.sortedWith(
        compareByDescending<WorkoutPlanRecord> { it.isActive }.thenBy { it.name })
    val planRows = orderedPlans.map { plan ->
        PlanRow(plan, plan.days.sortedBy { it.position }.map { StartableDay(plan.id, plan.name, it) })
    }

    val recent = input.sessions
        .filter { it.status == SessionStatus.COMPLETED }
        .sortedWith(compareByDescending<WorkoutSessionRecord> { it.sessionDate }.thenByDescending { it.endedAt ?: "" })
        .take(5)
        .map { sessionRow(it) }

    val header = when {
        active != null -> "Seduta in corso: ${active.title} · ${active.progressText}"
        input.plans.isEmpty() -> "Nessuna scheda: crea la prima scheda per iniziare"
        else -> {
            val activePlan = orderedPlans.firstOrNull { it.isActive } ?: orderedPlans.first()
            // G7: l'intestazione usa la STESSA proposta a rotazione della
            // card proposta — mai due giornate diverse nella stessa pagina.
            val nextDay = PlanDayChoiceLogic.proposedDay(activePlan, input.sessions, input.todayIso)
            if (nextDay != null) "Prossima: ${activePlan.name} · ${nextDay.label}"
            else "${fmtIntIT(input.plans.size.toDouble())} schede · nessuna giornata definita"
        }
    }

    // Lotto 908 (E93): sedute Cardio/Camminata dal canale sessioni.
    val recentActivity = recentActivityRows(input.closedMerged)

    // Lotto 909: condizione in due passi sotto la soglia detekt
    // ComplexCondition (la forma a 5 termini del 908 ha fallito la CI).
    val noSessions = drafts.isEmpty() && recent.isEmpty() && recentActivity.isEmpty()
    val emptyText = if (input.plans.isEmpty() && active == null && noSessions)
        "Nessuna scheda e nessuna seduta su questo telefono: le schede si creano qui, le sedute restano su questo telefono"
    else null

    // Lotto 528: teorica della giornata proposta dalla scheda attiva
    // (stessa proposta della Home, PlanDayChoiceLogic lotto 527).
    val theoretical = orderedPlans.firstOrNull()?.let { plan ->
        PlanDayChoiceLogic.proposedDay(plan, input.sessions, input.todayIso)?.let { proposed ->
            TheoreticalDayView(
                planId = plan.id,
                planName = plan.name,
                proposed = proposed,
                lines = PlanDayChoiceLogic.theoreticalLines(proposed),
                summary = PlanDayChoiceLogic.theoreticalSummary(proposed),
                dayChoices = PlanDayChoiceLogic.orderedDays(plan),
            )
        }
    }

    // Lotto 535: opzioni di avvio PESI dalla stessa scheda della
    // teorica (attiva prima nell'ordinamento): libera + sue giornate.
    val pesiStartOptions = PesiStartChoiceLogic.options(
        orderedPlans.firstOrNull(), input.sessions, input.todayIso)

    return AllenamentoState(header, active, drafts, planRows, recent, emptyText, theoretical, pesiStartOptions,
        todayCardioMin = input.todayCardioMin, todaySteps = input.todaySteps,
        recentActivity = recentActivity)
}
