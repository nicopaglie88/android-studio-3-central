package it.evoluzione.evo4.ui.seduta

import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.defaultPerLeg
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.home.fmtDecIT

/**
 * Logica pura del dettaglio seduta — nessuna dipendenza Compose/Android,
 * verificabile su host. Regole oneste:
 * - progresso e volume contano SOLO le serie completate (come Allenamento);
 * - una seduta COMPLETED e' immutabile: toggle/modifiche la lasciano invariata;
 * - la chiusura richiede almeno una serie completata: chiudere una seduta
 *   vuota non e' consentito (sarebbe un dato falso nello storico); a 0
 *   serie il pulsante principale diventa «Annulla seduta» (lotto 597);
 * - reps/kg null restano N/D nel testo, mai zero inventati.
 */
data class SetRow(
    val exercisePosition: Int,
    val setPosition: Int,
    val label: String,
    val detailText: String,
    val completed: Boolean,
    /** Valori correnti della serie per gli stepper compatti (lotto 608). */
    val weightKg: Double? = null,
    val reps: Int? = null,
    /**
     * Lotto 890 (scheda n. 10): peso PROPOSTO (riproposto dalla serie
     * precedente appena confermata, non ancora confermato su questa
     * serie) — la schermata lo rende in ROSSO; a conferma avvenuta
     * (serie completata) torna del colore naturale per costruzione.
     */
    val weightProposed: Boolean = false,
)

data class ExerciseBlock(
    val position: Int,
    val name: String,
    val restText: String?,
    val progressText: String,
    val volumeText: String?,
    val sets: List<SetRow>,
    /** Pesi della sessione precedente a fianco (lotto 495): null = nessun precedente. */
    val previousText: String? = null,
    /** Riga target del mockup 15 (lotto 608): «Target 3 × 8-12 · pausa 150s». */
    val targetText: String? = null,
    /** Riga «Ultima volta» del mockup 15 (lotto 608). */
    val lastTimeText: String? = null,
    /** Lotto 822 (E75, spec. Nicola 2026-12-28 07:59): esercizio ESEGUITO
     *  (serie presenti e TUTTE completate) — la schermata lo rende VERDE. */
    val done: Boolean = false,
    /** Lotto 905 (E83, disposizione 2026-12-29 11:36): flag «peso del
     *  singolo manubrio» — la schermata mostra il marcatore manubrio
     *  accanto al nome, dentro lo spazio esistente. */
    val singleDumbbell: Boolean = false,
    /** Lotto 979 (scheda n. 35, E118): flag «peso PER GAMBA» derivato
     *  dal nome (defaultPerLeg) — la schermata mostra il marcatore
     *  «una gamba» accanto al nome, dentro lo spazio esistente.
     *  Semantico/visivo: il volume resta x1, invariato. */
    val perLeg: Boolean = false,
)

/** Lotto 905: il marcatore manubrio si mostra solo col flag attivo. */
fun dumbbellMarkVisible(block: ExerciseBlock): Boolean = block.singleDumbbell

/** Lotto 979: il marcatore «una gamba» si mostra solo sul per-gamba. */
fun legMarkVisible(block: ExerciseBlock): Boolean = block.perLeg

/**
 * Lotto 921 (A3/T6-36, dossier unico 2026-12-29): il dettaglio di una
 * seduta CONCLUSa e' SOLA LETTURA — il monitoraggio live (BLE battito)
 * si arma solo per una seduta non conclusa. Prima il chiamante avviava
 * il BLE per qualsiasi seduta aperta, anche dallo Storico.
 */
fun liveHrAllowed(session: WorkoutSessionRecord): Boolean =
    session.status != SessionStatus.COMPLETED

/** Azione del pulsante principale a fondo seduta (lotto 597, S2). */
enum class SedutaCloseAction { CLOSE, CANCEL, NONE }

data class SedutaState(
    val session: WorkoutSessionRecord,
    val header: String,
    val progressText: String,
    val volumeText: String?,
    val exercises: List<ExerciseBlock>,
    val canClose: Boolean,
    val closeHint: String,
    val isClosed: Boolean,
    /** Lotto 597 (S2): a 0 serie il pulsante principale ANNULLA la seduta. */
    val closeAction: SedutaCloseAction = SedutaCloseAction.NONE,
    val closeLabel: String = "Chiudi seduta",
    /**
     * Lotto 834 (E78 residuo): peso corporeo piu' recente (dalle pesate
     * locali), portato dal ViewModel per le calorie presunte MET nel
     * riepilogo della seduta chiusa. Null = nessuna pesata disponibile:
     * nessuna riga kcal, mai inventata.
     */
    val bodyWeightKg: Double? = null,
)

/**
 * Lotto 834 (E78): ultima pesata per data ISO dalla storia pesate
 * (coppie data->kg): vince la data piu' recente, non l'ordine della
 * lista; storia vuota o valore non positivo sulla data piu' recente
 * = null (mai un peso inventato o stantio spacciato per ultimo).
 */
fun latestBodyWeightKg(history: List<Pair<String, Double>>): Double? =
    history.maxByOrNull { it.first }?.second?.takeIf { it > 0 }

/**
 * Lotto 815 (E74, fuga T6-22 — collaudo chat 6 su 1031, 2026-12-28):
 * il banner di chiusura mostrava il timestamp ISO grezzo in UTC
 * («chiusa 2026-12-28T05:00:04.524472Z»). Qui l'istante ISO viene
 * reso leggibile in ora locale Europe/Rome («28 dic · 06:00»);
 * input assente o non parsabile = null (il banner omette l'orario,
 * mai la stringa grezza in facciata).
 */
fun fmtClosedAtIT(isoInstant: String?): String? {
    val raw = isoInstant?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val instant = runCatching { java.time.Instant.parse(raw) }.getOrNull() ?: return null
    val local = instant.atZone(java.time.ZoneId.of("Europe/Rome"))
    val months = listOf("gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic")
    val hh = local.hour.toString().padStart(2, '0')
    val mm = local.minute.toString().padStart(2, '0')
    return "${local.dayOfMonth} ${months[local.monthValue - 1]} · $hh:$mm"
}

/**
 * Lotto 890 (scheda n. 10): il peso di [s] e' una PROPOSTA quando la
 * serie precedente dello stesso esercizio e' appena stata confermata
 * con lo stesso peso e [s] e' ancora aperta. Controlli in sequenza
 * (niente condizione composta, come da correzione detekt lotto 833).
 */
private fun isProposedWeight(s: ExerciseSetRecord, prev: ExerciseSetRecord?): Boolean {
    if (s.completed || prev == null || !prev.completed) return false
    val w = s.weightKg ?: return false
    return prev.weightKg == w
}

private fun setDetail(reps: Int?, weightKg: Double?): String {
    val r = reps?.toString() ?: "N/D"
    val w = weightKg?.let { "${fmtDecIT(it, if (it % 1.0 == 0.0) 0 else 1)} kg" } ?: "N/D"
    return "$r reps · $w"
}

/**
 * Seduta palestra (lotto 608, disegno approvato da Nicola il 2026-12-26,
 * mockup 15) — logica pura della nuova schermata:
 * - data in italiano («25 dicembre»), mai il formato ISO nel titolo;
 * - esercizio CORRENTE = primo con serie non completate;
 * - G4: nome esercizio e contatore serie su righe SEPARATE (la
 *   schermata li rende in verticale, mai accostati sulla stessa riga);
 * - righe serie compatte con stepper kg (passo 2,5) e reps (passo 1)
 *   e grande ✓; kg/reps precaricati dall'ultima volta o dalla serie
 *   precedente appena completata;
 * - pausa: al ✓ parte il conto alla rovescia della pausa
 *   dell'esercizio, con +30s e Salta (stato nel ViewModel, testi qui).
 */
object GymSessionLogic {
    /** Diametro del pulsante ✓ di conferma serie (mockup 15: ≥46dp). */
    const val SET_OK_BUTTON_DP: Int = 46
    /** Passo dello stepper reps. */
    const val REPS_STEP: Int = 1
    /** Secondi aggiunti dal «+30s» della pausa. */
    const val REST_ADD_SECONDS: Int = 30
    /** Margine sicuro a fondo pagina sopra la barra (G5). */
    const val FOOTER_SAFE_PADDING_DP: Int = 120

    private val MONTHS_IT = listOf(
        "gennaio", "febbraio", "marzo", "aprile", "maggio", "giugno",
        "luglio", "agosto", "settembre", "ottobre", "novembre", "dicembre")

    /** «2026-12-25» -> «25 dicembre»; formato non ISO = invariato. */
    fun fmtDateIT(iso: String): String {
        val parts = iso.take(10).split("-")
        if (parts.size != 3) return iso
        val month = parts[1].toIntOrNull() ?: return iso
        val day = parts[2].toIntOrNull() ?: return iso
        if (month !in 1..12 || day !in 1..31) return iso
        return "$day ${MONTHS_IT[month - 1]}"
    }

    /**
     * Lotto 822 (E75, spec. Nicola 2026-12-28 07:59 — «SALTARE un
     * esercizio» durante la seduta): posizione del prossimo esercizio
     * con serie ancora aperte DOPO [currentPos]; se nessuno segue, il
     * primo aperto diverso da [currentPos] (giro completo); se
     * [currentPos] e' l'unico aperto o tutti sono chiusi, null (il
     * salto non ha dove andare e la schermata non lo propone).
     */
    fun nextExercisePosition(session: WorkoutSessionRecord, currentPos: Int): Int? {
        val sorted = session.exercises.sortedBy { it.position }
        val open = sorted.filter { ex -> ex.sets.any { !it.completed } }
        return open.firstOrNull { it.position > currentPos }?.position
            ?: open.firstOrNull { it.position != currentPos }?.position
    }

    /**
     * Lotto 895 (scheda n. 11, fuga dal campo 2026-12-29): selezione di
     * vista EFFICACE. «Salta esercizio» e il tocco sulla lista fissano
     * selectedPos; finche' l'esercizio selezionato ha serie aperte la
     * selezione vale, ma quando diventa COMPLETATO la selezione scade
     * (null) e la schermata ricade su currentExercisePosition:
     * l'avanzamento automatico al prossimo esercizio riprende da solo,
     * come prima del salto. Selezione inesistente (esercizio rimosso)
     * = null. Classe «selezione fissata» (diagnosi chat 6, 2026-12-29).
     */
    fun effectiveSelectedPosition(session: WorkoutSessionRecord, selectedPos: Int?): Int? {
        if (selectedPos == null) return null
        val ex = session.exercises.firstOrNull { it.position == selectedPos } ?: return null
        return if (ex.sets.any { !it.completed }) selectedPos else null
    }

    /** Posizione dell'esercizio corrente: primo con serie aperte, altrimenti l'ultimo. */
    fun currentExercisePosition(session: WorkoutSessionRecord): Int? {
        val sorted = session.exercises.sortedBy { it.position }
        if (sorted.isEmpty()) return null
        return (sorted.firstOrNull { ex -> ex.sets.any { !it.completed } } ?: sorted.last()).position
    }

    /** Riga target: «Target 3 × 8-12 · pausa 150s» (reps dalla scheda, se note). */
    fun targetText(targetSets: Int, targetReps: String?, restSeconds: Int?): String {
        val sb = StringBuilder("Target $targetSets × ${targetReps?.takeIf { it.isNotBlank() } ?: "—"}")
        restSeconds?.let { sb.append(" · pausa ").append(it).append("s") }
        return sb.toString()
    }

    /**
     * Lotto 926 (A7/T6-41): testo della riga «A SEGUIRE» — il target
     * SENZA il prefisso «Target » (la riga corrente lo ha gia' nella sua
     * riga dedicata), ripiego sul progresso se il target manca. Il testo
     * e' SEMPRE completo: sul campo (1118) veniva troncato a destra
     * («pausa 1!» per «pausa 150s») perche' la schermata lo misurava
     * dopo il nome libero; ora la sede e' unica e verificabile e nella
     * schermata e' il nome a cedere spazio (weight + ellissi).
     */
    fun upcomingTargetText(block: ExerciseBlock): String =
        block.targetText?.removePrefix("Target ") ?: block.progressText

    /**
     * Riga «Ultima volta» dall'ultima seduta completata con questo
     * esercizio: serie precedente in posizione [setIndex] (0-based)
     * tra quelle completate con peso e reps reali (ripiego: serie con
     * peso e reps). Lotto 978 (scheda n. 36, difetto dal campo):
     * prima l'indice era FERMO sulla prima serie e Nicola vedeva
     * sempre peso/reps della prima serie della volta prima; ora
     * buildSeduta passa il numero di serie gia' spuntate in questa
     * seduta, cosi' alla spunta il riferimento passa alla serie
     * SUCCESSIVA della volta precedente. Se la serie successiva non
     * esiste (indice oltre la lista) resta l'ULTIMA serie precedente
     * disponibile: il riferimento piu' vicino, mai valori inventati.
     * Nessun precedente = «prima volta in EVO» (mockup 15).
     */
    fun lastTimeText(
        exerciseName: String, previous: WorkoutSessionRecord?,
        currentSingleDumbbell: Boolean = false,
        setIndex: Int = 0,
    ): String {
        val ex = previous?.exercises?.firstOrNull {
            it.exerciseName.lowercase() == exerciseName.lowercase()
        }
        val ordered = ex?.sets?.sortedBy { it.position }.orEmpty()
        val completed = ordered.filter { it.completed && it.weightKg != null && it.reps != null }
        val source = if (completed.isNotEmpty()) completed
            else ordered.filter { it.weightKg != null && it.reps != null }
        val set = source.getOrNull(setIndex.coerceAtLeast(0)) ?: source.lastOrNull()
        if (set == null) return "Ultima volta: — (prima volta in EVO)"
        // Lotto 924 (A5/T6-40): il peso precedente si legge nella
        // convenzione della seduta corrente (vedi la funzione pura).
        val kg = previousWeightInCurrentConvention(
            set.weightKg!!, ex?.singleDumbbell ?: false, currentSingleDumbbell)
        val w = fmtDecIT(kg, if (kg % 1.0 == 0.0) 0 else 1)
        return "Ultima volta: $w kg × ${set.reps}"
    }

    /** Testo del conto alla rovescia pausa: «Pausa 2:30». */
    fun restText(remainingSec: Long): String {
        val t = remainingSec.coerceAtLeast(0)
        return "Pausa ${t / 60}:${(t % 60).toString().padStart(2, '0')}"
    }

    /**
     * Lotto 965 (E109/T6-43, ricollaudo chat 6 sulla 1167): secondi da
     * mostrare nel «⏱» di testata. Il timer vive SOLO a seduta attiva:
     * seduta COMPLETED -> durata finale FERMA (endedAt - startedAt),
     * mai il tempo trascorso dall'inizio (sul campo: «18:31:49» che
     * scorreva su una seduta chiusa il giorno prima); COMPLETED senza
     * endedAt -> null (riga omessa, nessun conteggio vivo inventato);
     * seduta non conclusa -> nowMs - startedAt (conteggio vivo).
     * startedAt assente/non parsabile -> null.
     */
    fun sessionElapsedSec(session: WorkoutSessionRecord, nowMs: Long): Long? {
        val startMs = session.startedAt?.let {
            runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull()
        } ?: return null
        if (session.status == SessionStatus.COMPLETED) {
            val endMs = session.endedAt?.let {
                runCatching { java.time.Instant.parse(it).toEpochMilli() }.getOrNull()
            } ?: return null
            return ((endMs - startMs) / 1000).coerceAtLeast(0)
        }
        return ((nowMs - startMs) / 1000).coerceAtLeast(0)
    }

    /** Testo del tempo seduta trascorso: «12:40» (ore solo se servono: «1:12:40»). */
    fun elapsedText(elapsedSec: Long): String {
        val t = elapsedSec.coerceAtLeast(0)
        return if (t >= 3600) "${t / 3600}:${((t % 3600) / 60).toString().padStart(2, '0')}:${(t % 60).toString().padStart(2, '0')}"
        else "${t / 60}:${(t % 60).toString().padStart(2, '0')}"
    }

    /** Frazione di progresso per la barra: serie completate / totali (0 se vuota). */
    fun progressFraction(session: WorkoutSessionRecord): Float =
        if (session.totalSets == 0) 0f else session.completedSets.toFloat() / session.totalSets.toFloat()
}

/**
 * Lotto 924 (A5/T6-40, rilievo chat 6 sulla 1118): conversione di un
 * peso letto dalla seduta PRECEDENTE nella convenzione della seduta
 * corrente, rispetto al flag «peso del singolo manubrio» (lotto 889).
 * Il peso salvato in una seduta senza flag e' il TOTALE (es. due
 * manubri insieme); in una seduta con flag e' il SINGOLO manubrio.
 * Convenzioni diverse = il numero grezzo cambierebbe significato (e
 * il volume raddoppierebbe o si dimezzerebbe): totale->singolo si
 * dimezza, singolo->totale si raddoppia, convenzioni uguali invariato.
 * Invariante: il volume rappresentato dal peso convertito, contato
 * con la convenzione corrente, e' quello reale della seduta precedente.
 */
fun previousWeightInCurrentConvention(
    weightKg: Double, previousSingleDumbbell: Boolean, currentSingleDumbbell: Boolean,
): Double = when {
    currentSingleDumbbell && !previousSingleDumbbell -> weightKg / 2.0
    !currentSingleDumbbell && previousSingleDumbbell -> weightKg * 2.0
    else -> weightKg
}

/**
 * Precarico kg/reps (mockup 15): le serie NON completate e senza valori
 * ereditano, nell'ordine: (1) la stessa serie dell'ultima seduta con
 * quell'esercizio; (2) la serie precedente dello stesso esercizio in
 * questa seduta (valori gia' scritti o appena completati). Seduta
 * chiusa o valori gia' presenti = invariati, mai sovrascritti.
 * Lotto 924: il peso ereditato dalla seduta precedente passa dalla
 * conversione di convenzione singolo-manubrio (mai quello grezzo se
 * i flag differiscono); le reps non hanno convenzione, invariate.
 */
fun prefillFromPrevious(
    session: WorkoutSessionRecord,
    previous: WorkoutSessionRecord?,
): WorkoutSessionRecord {
    if (session.status == SessionStatus.COMPLETED) return session
    val prevByName = previous?.exercises?.associateBy { it.exerciseName.lowercase() } ?: emptyMap()
    return session.copy(exercises = session.exercises.map { ex ->
        val prevEx = prevByName[ex.exerciseName.lowercase()]
        var lastKg: Double? = null
        var lastReps: Int? = null
        ex.copy(sets = ex.sets.sortedBy { it.position }.map { s ->
            val prevSet = prevEx?.sets?.firstOrNull { it.position == s.position }
            val prevKg = prevSet?.weightKg?.let {
                previousWeightInCurrentConvention(
                    it, prevEx?.singleDumbbell ?: false, ex.singleDumbbell)
            }
            val filled = if (!s.completed && (s.weightKg == null || s.reps == null)) {
                s.copy(
                    weightKg = s.weightKg ?: prevKg ?: lastKg,
                    reps = s.reps ?: prevSet?.reps ?: lastReps,
                )
            } else s
            if (filled.weightKg != null) lastKg = filled.weightKg
            if (filled.reps != null) lastReps = filled.reps
            filled
        })
    })
}

/**
 * Al completamento di una serie, la successiva ancora vuota dello
 * stesso esercizio eredita kg/reps da quella appena completata.
 * Lotto 890 (scheda n. 10): la PRIMA serie aperta successiva riceve
 * il PESO appena confermato anche se gia' valorizzata (es. target di
 * scheda): e' la riproposizione che Nicola conferma o modifica; le
 * reps si ereditano solo se vuote, come prima, e le serie oltre la
 * prima aperta non si toccano.
 * Lotto 982 (E120/T6-47): ECCEZIONE dichiarata nel manifesto — se la
 * serie successiva porta il PRE-RIEMPIMENTO STORICO della seduta
 * precedente alla stessa posizione (prefillFromPrevious, conversione
 * di convenzione 924), quel peso VINCE sulla riproposizione e non
 * viene sovrascritto: lo storico per-serie e' un dato della volta
 * precedente, non un target da riproporre. [previous] null (chiamanti
 * senza storico) = comportamento 890 invariato.
 */
fun fillNextFromCompleted(
    session: WorkoutSessionRecord, exercisePosition: Int, setPosition: Int,
    previous: WorkoutSessionRecord? = null,
): WorkoutSessionRecord {
    if (session.status == SessionStatus.COMPLETED) return session
    return session.copy(exercises = session.exercises.map { ex ->
        if (ex.position != exercisePosition) ex else {
            val done = ex.sets.firstOrNull { it.position == setPosition } ?: return@map ex
            if (!done.completed) return@map ex
            val nextOpen = ex.sets.filter { it.position > setPosition && !it.completed }
                .minByOrNull { it.position }
            // Lotto 982: peso storico atteso alla posizione della serie
            // successiva (stesso esercizio per nome, stessa posizione,
            // conversione 924) — sede unica della protezione.
            val prevEx = previous?.exercises?.firstOrNull {
                it.exerciseName.lowercase() == ex.exerciseName.lowercase()
            }
            val historicKg = nextOpen?.let { open ->
                prevEx?.sets?.firstOrNull { it.position == open.position }?.weightKg?.let {
                    previousWeightInCurrentConvention(it, prevEx?.singleDumbbell ?: false, ex.singleDumbbell)
                }
            }
            val historicProtected = nextOpen != null && historicKg != null &&
                nextOpen.weightKg == historicKg && historicKg != done.weightKg
            ex.copy(sets = ex.sets.map { s ->
                when {
                    historicProtected && s.position == nextOpen?.position -> s
                    s.position == nextOpen?.position -> s.copy(
                        weightKg = done.weightKg ?: s.weightKg,
                        reps = s.reps ?: done.reps,
                    )
                    s.position > setPosition && !s.completed && (s.weightKg == null || s.reps == null) ->
                        s.copy(weightKg = s.weightKg ?: done.weightKg, reps = s.reps ?: done.reps)
                    else -> s
                }
            })
        }
    })
}

/** Stepper reps (lotto 608): +/- passi da 1, mai sotto 0; null = resta null. */
fun quickAdjustReps(currentReps: Int?, steps: Int): Int? =
    currentReps?.let { (it + steps * GymSessionLogic.REPS_STEP).coerceAtLeast(0) }

fun buildSeduta(
    session: WorkoutSessionRecord,
    previous: WorkoutSessionRecord? = null,
    targetRepsByExercise: Map<String, String?> = emptyMap(),
    bodyWeightKg: Double? = null,
): SedutaState {
    val title = session.planDayLabel ?: "Seduta libera"
    val blocks = session.exercises.sortedBy { it.position }.map { ex ->
        ExerciseBlock(
            position = ex.position,
            name = ex.exerciseName,
            previousText = previousLine(ex.exerciseName, previous, session),
            restText = ex.restSeconds?.let { "recupero ${it}s" },
            progressText = "${ex.completedSets}/${ex.sets.size} serie",
            volumeText = if (ex.volumeKg > 0.0)
                "volume ${fmtDecIT(ex.volumeKg, if (ex.volumeKg % 1.0 == 0.0) 0 else 1)} kg" else null,
            sets = ex.sets.sortedBy { it.position }.mapIndexed { idx, s ->
                // Lotto 890: proposto = serie aperta il cui peso e'
                // quello della serie precedente APPENA confermata.
                val sorted = ex.sets.sortedBy { it.position }
                SetRow(ex.position, s.position, "Serie ${s.position + 1}",
                    setDetail(s.reps, s.weightKg), s.completed, s.weightKg, s.reps,
                    weightProposed = isProposedWeight(s, sorted.getOrNull(idx - 1)))
            },
            targetText = GymSessionLogic.targetText(
                ex.sets.size, targetRepsByExercise[ex.exerciseName.lowercase()], ex.restSeconds),
            // Lotto 978: l'indice segue le spunte di QUESTA seduta
            // (serie completate dell'esercizio), cosi' «Ultima volta»
            // avanza alla serie successiva della volta precedente.
            lastTimeText = GymSessionLogic.lastTimeText(ex.exerciseName, previous, ex.singleDumbbell,
                setIndex = ex.completedSets),
            done = ex.sets.isNotEmpty() && ex.sets.all { it.completed },
            singleDumbbell = ex.singleDumbbell,
            // Lotto 979: marcatore «una gamba» derivato dal nome,
            // sede unica defaultPerLeg (nessuna persistenza nuova).
            perLeg = defaultPerLeg(ex.exerciseName),
        )
    }
    val closed = session.status == SessionStatus.COMPLETED
    val canClose = !closed && session.completedSets > 0
    // Lotto 597 (S2, collaudo 2026-12-25 19:24): una seduta a 0 serie non
    // si chiude ma si ANNULLA (eliminazione con conferma) — mai una
    // seduta senza via d'uscita.
    val closeAction = when {
        closed -> SedutaCloseAction.NONE
        session.completedSets > 0 -> SedutaCloseAction.CLOSE
        else -> SedutaCloseAction.CANCEL
    }
    return SedutaState(
        session = session,
        header = "$title · ${GymSessionLogic.fmtDateIT(session.sessionDate)}",
        progressText = "${session.completedSets}/${session.totalSets} serie completate",
        volumeText = if (session.totalVolumeKg > 0.0)
            "volume ${fmtDecIT(session.totalVolumeKg, if (session.totalVolumeKg % 1.0 == 0.0) 0 else 1)} kg" else null,
        exercises = blocks,
        canClose = canClose,
        closeHint = when {
            closed -> "Seduta completata${fmtClosedAtIT(session.endedAt)?.let { " · chiusa $it" } ?: ""}"
            session.completedSets == 0 -> "Nessuna serie completata: puoi annullare la seduta, viene eliminata"
            else -> "Chiudi la seduta: restera' nello storico come completata"
        },
        isClosed = closed,
        closeAction = closeAction,
        closeLabel = when (closeAction) {
            SedutaCloseAction.CANCEL -> "Annulla seduta"
            SedutaCloseAction.NONE -> "Seduta completata"
            else -> "Chiudi seduta"
        },
        bodyWeightKg = bodyWeightKg,
    )
}

/** Inverte lo stato completata di una serie. Seduta chiusa = invariata. */
fun toggleSet(session: WorkoutSessionRecord, exercisePosition: Int, setPosition: Int): WorkoutSessionRecord {
    if (session.status == SessionStatus.COMPLETED) return session
    return session.copy(exercises = session.exercises.map { ex ->
        if (ex.position != exercisePosition) ex else ex.copy(
            sets = ex.sets.map { s -> if (s.position == setPosition) s.copy(completed = !s.completed) else s })
    })
}

/** Aggiorna reps/kg di una serie (null ammessi = N/D). Seduta chiusa = invariata. */
fun updateSet(
    session: WorkoutSessionRecord, exercisePosition: Int, setPosition: Int,
    reps: Int?, weightKg: Double?,
): WorkoutSessionRecord {
    if (session.status == SessionStatus.COMPLETED) return session
    return session.copy(exercises = session.exercises.map { ex ->
        if (ex.position != exercisePosition) ex else ex.copy(
            sets = ex.sets.map { s -> if (s.position == setPosition) s.copy(reps = reps, weightKg = weightKg) else s })
    })
}

/**
 * Lotto 822 (E75, spec. Nicola 2026-12-28 07:59 — «CANCELLARE un
 * esercizio» durante la seduta): rimuove l'esercizio [position] dalla
 * seduta in corso. Seduta COMPLETED = invariata (immutabile, come
 * toggle/update); posizione assente = invariata. La persistenza e'
 * del ViewModel (saveSession riscrive esercizi e serie: la rimozione
 * resta). Le serie completate degli ALTRI esercizi non si toccano.
 */
fun removeExercise(session: WorkoutSessionRecord, position: Int): WorkoutSessionRecord {
    if (session.status == SessionStatus.COMPLETED) return session
    if (session.exercises.none { it.position == position }) return session
    return session.copy(exercises = session.exercises.filter { it.position != position })
}

/**
 * Lotto 823 (E75, spec. Nicola 2026-12-28 07:59 + 08:03): RIEPILOGO +
 * ANALISI della seduta, stessa superficie a fine sessione e al tap
 * sullo Storico. Solo dati che l'app ha davvero: durata da
 * startedAt/endedAt (assente = riga omessa, mai inventata), serie
 * completate/totali, volume totale e per esercizio (sole serie
 * completate). Le kcal della seduta NON sono registrate nel modello
 * (T6-23): compaiono SOLO come presunte MET del lotto 831 (E78) quando
 * il chiamante fornisce il peso corporeo — mai senza, mai «misurate».
 */
fun sessionAnalysisLines(
    session: WorkoutSessionRecord,
    bodyWeightKg: Double? = null,
): List<String> {
    val lines = mutableListOf<String>()
    it.evoluzione.evo4.ui.storici.sessionDurationText(session.startedAt, session.endedAt)
        ?.let { lines += it.replaceFirstChar { c -> c.uppercase() } }
    lines += "Serie completate: ${session.completedSets}/${session.totalSets}"
    val vol = session.totalVolumeKg
    lines += "Volume totale: ${fmtDecIT(vol, if (vol % 1.0 == 0.0) 0 else 1)} kg"
    session.exercises.sortedBy { it.position }.forEach { ex ->
        val v = ex.volumeKg
        lines += "${ex.exerciseName}: ${ex.completedSets}/${ex.sets.size} serie · " +
            "volume ${fmtDecIT(v, if (v % 1.0 == 0.0) 0 else 1)} kg"
    }
    // Lotto 831 (E78, metodo chat 5 2026-12-28): calorie PRESUNTE MET e
    // sforzo della seduta Pesi — SOLO con durata vera e peso corporeo
    // disponibile; senza uno dei due, nessuna riga kcal (mai inventata,
    // come già per il T6-23). Le presunte sono analisi di dettaglio e
    // NON entrano nel Bilancio giornaliero.
    // Lotto 845 (E78): se il risultato è SALVATO sulla seduta (calcolato
    // alla chiusura), quella riga VINCE sul ricalcolo e compare anche
    // senza peso corrente — è il risultato congelato alla chiusura.
    val durationMin = sessionDurationMinutes(session)
    val weightKg = bodyWeightKg
    val storedTesto = session.presunteTesto
    if (storedTesto != null) {
        // Lotto 925 (A6/T6-37): il testo viene dal FORNITORE UNICO
        // (istantanea di chiusura; il ricalcolo 889 con la regola
        // corrente resta ma col peso di chiusura, non corrente) —
        // stessa riga di hub e Dashboard, mai un secondo numero.
        lines += presunteUnicaTesto(session) ?: storedTesto
        val completedRpes = session.exercises.flatMap { it.sets }
            .filter { it.completed }.mapNotNull { it.rpe }
        val sessionRpe = if (completedRpes.isNotEmpty() &&
            completedRpes.size == session.completedSets
        ) completedRpes.average() else null
        lines += pesiSforzoLines(vol, durationMin ?: 0.0, sessionRpe)
            .filter { !it.startsWith("Volume di carico") }
    } else if (durationMin != null && weightKg != null) {
        // Lotto 833: condizione estratta in val (ComplexCondition detekt
        // sulla forma a 4 termini del lotto 831, CI 1047).
        val hasPresunteBase = durationMin > 0 && weightKg > 0
        if (hasPresunteBase) {
        val perExercise = session.exercises.associate { it.exerciseName to it.volumeKg }
        lines += pesiMet(
            PesiMetInput(
                durationMin, weightKg, vol,
                session.exercises.map { it.exerciseName }, circuit = false,
                volumePerEsercizio = perExercise,
            ),
        ).testo
        val completedRpes = session.exercises.flatMap { it.sets }
            .filter { it.completed }.mapNotNull { it.rpe }
        val sessionRpe = if (completedRpes.isNotEmpty() &&
            completedRpes.size == session.completedSets
        ) completedRpes.average() else null
        lines += pesiSforzoLines(vol, durationMin, sessionRpe)
            .filter { !it.startsWith("Volume di carico") }
        }
    }
    return lines
}

/** Durata seduta in minuti da startedAt/endedAt ISO; null se assenti o non parsabili. */
fun sessionDurationMinutes(session: WorkoutSessionRecord): Double? {
    val start = session.startedAt ?: return null
    val end = session.endedAt ?: return null
    return try {
        val seconds = java.time.Duration.between(
            java.time.Instant.parse(start), java.time.Instant.parse(end),
        ).seconds
        if (seconds > 0) seconds / 60.0 else null
    } catch (e: java.time.format.DateTimeParseException) {
        // Lotto 833: catch specifico (TooGeneric/Swallowed detekt, CI 1047);
        // Instant.parse lancia questa — comportamento invariato: null.
        null
    }
}

/**
 * Eliminazione seduta (lotto 539, dal collaudo sul campo del 2026-12-25:
 * le sedute non si potevano eliminare dall'interfaccia): ritorna la lista
 * senza la seduta indicata; id assente = lista invariata. La cancellazione
 * fisica (Room) e la propagazione Neon restano a ViewModel/repository.
 */
fun sessionsAfterDelete(
    sessions: List<WorkoutSessionRecord>, sessionId: String,
): List<WorkoutSessionRecord> = sessions.filter { it.id != sessionId }

/**
 * Inserimento peso DIRETTO numerico in seduta (lotto 540, dal collaudo sul
 * campo del 2026-12-25: esistevano solo gli stepper ±2,5 kg): interpreta
 * il testo digitato (virgola o punto decimale) e ritorna il peso in kg,
 * oppure null se il testo non e' un numero valido nell'intervallo
 * 0..1000 kg — mai un valore inventato o troncato in silenzio.
 */
fun parseDirectWeight(text: String): Double? {
    val clean = text.trim().replace(',', '.')
    if (clean.isEmpty()) return null
    val value = clean.toDoubleOrNull() ?: return null
    return value.takeIf { it.isFinite() && it in 0.0..1000.0 }
}

/**
 * Chiude la seduta: COMPLETED con endedAt, solo se attiva/bozza e con almeno
 * una serie completata. Altrimenti ritorna la seduta invariata.
 */
fun closeSession(session: WorkoutSessionRecord, endedAtIso: String): WorkoutSessionRecord {
    if (session.status == SessionStatus.COMPLETED || session.completedSets == 0) return session
    return session.copy(status = SessionStatus.COMPLETED, endedAt = endedAtIso)
}
