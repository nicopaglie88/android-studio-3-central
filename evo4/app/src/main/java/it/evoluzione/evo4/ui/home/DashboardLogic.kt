package it.evoluzione.evo4.ui.home

import kotlin.math.roundToLong

/**
 * Pagina DASHBOARD (lotto 582, decisioni di Nicola del 2026-12-25
 * 15:04–15:33; mockup approvato «07-Dashboard-EVO4.png»):
 * - si apre dal tasto CENTRALE della barra inferiore, che diventa
 *   un cerchio verde con icona riepilogo ed etichetta «Dashboard»
 *   (il vecchio «+» centrale sparisce dalla barra);
 * - UNA sola facciata, nessuno scorrimento: Aggiorna, allenamento
 *   attivo, BILANCIO (delta atteso), macro a confronto, Peso/Passi/
 *   Distanza, minuti attivi a sole icone, Salute·Sonno compatto
 *   [SUPERATO dal lotto 630: col disegno 22 la pagina non sta piu'
 *   in una schermata e ora SCORRE per intero — difetto di campo
 *   confermato da Nicola il 2026-12-26 14:52];
 * - l'inserimento manuale vive SOLO come ultima voce della barra
 *   scorrevole, «+ Inserisci» dopo «Altro» (scelta finale di Nicola
 *   15:33): nessun pulsante flottante, nessuna pressione lunga.
 * Logica pura, verificabile su host; la schermata rende solo questo.
 */
object DashboardLogic {
    const val ROUTE: String = "dashboard"
    const val LABEL: String = "Dashboard"
    const val INSERT_LABEL: String = "+ Inserisci"

    /** Colori icone minuti attivi fissati da Nicola (2026-12-25 15:31). */
    const val CARDIO_ICON_HEX: String = "#E5484D"
    const val STRENGTH_ICON_HEX: String = "#2FCE7E"

    /** Etichetta del delta atteso (lotto 786, E58: segno unico I-DAT-05,
     *  delta = presunto − assunte): positivo = deficit, negativo = surplus. */
    fun deltaTag(deltaKcal: Double?): String = when {
        deltaKcal == null -> "N/D"
        deltaKcal > 0 -> "DEFICIT ATTESO"
        deltaKcal < 0 -> "SURPLUS ATTESO"
        else -> "IN PARI"
    }

    /** Testo del delta: segno esplicito e «kcal»; null = «N/D». */
    fun deltaText(deltaKcal: Double?): String =
        deltaKcal?.let { fmtSignedKcal(it) } ?: "N/D"

    /** Frazione barra macro [0,1]; obiettivo nullo/negativo = nessuna barra (0). */
    fun macroFraction(takenG: Double, goalG: Int): Float =
        if (goalG <= 0) 0f else (takenG / goalG).toFloat().coerceIn(0f, 1f)

    /** Riga macro: «assunti / obiettivo g». */
    fun macroText(takenG: Double, goalG: Int): String =
        "${takenG.roundToLong()} / $goalG g"

    // ---- Dashboard dinamica MIX2 (lotto 592, approvata 2026-12-25 18:30) ----

    /** Colori macro dentro il Bilancio (mockup 11): proteine/carboidrati/grassi. */
    const val PROTEIN_HEX: String = "#4DA3E8"
    const val CARBS_HEX: String = "#E8B54D"
    const val FAT_HEX: String = "#B07FE8"

    /**
     * Percentuale dell'anello Bilancio: consumate finora / presunte
     * fine giornata, 0-100 intero. Motore assente o presunto non
     * positivo = null (anello non disegnato, mai una percentuale inventata).
     */
    fun ringPercent(soFarKcal: Double?, projectedKcal: Double?): Int? {
        if (soFarKcal == null || projectedKcal == null || projectedKcal <= 0) return null
        return (soFarKcal / projectedKcal * 100).toInt().coerceIn(0, 100)
    }

    /** Frazione barra confronto nel Bilancio [0,1] rispetto al presunto. */
    fun vsFraction(valueKcal: Double?, projectedKcal: Double?): Float {
        if (valueKcal == null || projectedKcal == null || projectedKcal <= 0) return 0f
        return (valueKcal / projectedKcal).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Chip delta peso 7 giorni dalla sparkline esistente (TrendSparkline):
     * disponibile solo con sparkline disponibile (>=3 pesate) e delta
     * calcolabile; formato del mockup 11, es. «▼ −0,6 kg in 7 giorni».
     * Calo = freccia giu' (verde in schermata), aumento = freccia su'.
     */
    fun weightDeltaChipText(spark: WeekSparkline?): String? {
        val d = spark?.takeIf { it.available }?.deltaKg?.let { kotlin.math.round(it * 10) / 10 } ?: return null
        val arrow = when { d < -0.05 -> "▼"; d > 0.05 -> "▲"; else -> "■" }
        val sign = when { d > 0 -> "+"; d < 0 -> "−"; else -> "" }
        val absText = kotlin.math.abs(d).toString().replace('.', ',')
            .let { if (it.contains(',')) it.trimEnd('0').trimEnd(',') else it }
        return "$arrow $sign$absText kg · 7 gg"
    }

    /** Il calo di peso e' l'esito positivo della chip (verde); l'aumento no. */
    fun weightDeltaIsDrop(spark: WeekSparkline?): Boolean =
        (spark?.deltaKg ?: 0.0) < -0.05

    /**
     * Classe della chip delta peso (fix D2, verifica remota
     * 2026-12-25 19:10): calo = DROP (verde), pari entro la soglia
     * 0,05 kg = FLAT (NEUTRO, mai rosso: la 876 mostrava «0 kg»
     * con fondo rosso), aumento = RISE (rosso). Null se la chip
     * non e' calcolabile.
     */
    enum class WeightChipKind { DROP, FLAT, RISE }

    fun weightDeltaChipKind(spark: WeekSparkline?): WeightChipKind? {
        val d = spark?.takeIf { it.available }?.deltaKg ?: return null
        return when { d < -0.05 -> WeightChipKind.DROP; d > 0.05 -> WeightChipKind.RISE; else -> WeightChipKind.FLAT }
    }

    // ---- Budget altezze facciata unica (fix D1, verifica remota 19:10) ----
    // La 876 copriva MINUTI e SONNO-SALUTE con la barra fluttuante:
    // anello e spaziature ridotti finche' tutta la pagina sta sopra
    // la barra con la clearance prevista, senza scorrimento.
    // RESIDUO D1 (verifica remota build 880, 2026-12-25 20:45): la
    // compressione 596 NON bastava — MINUTI e SONNO-SALUTE restavano
    // tagliate a meta' dalla barra. Lotto 600: seconda compressione
    // dichiarata (~160 dp di budget in meno, vedi facadeBudgetDp):
    // anello 84->68, delta da headlineLarge a headlineMedium, barre
    // confronto/macro piu' basse, sparkline 22->16, righe salute
    // 5->3 di margine, e NIENTE spacer di clearance in coda (la
    // pagina non scorre: lo spacer da 96 dp del 596 spingeva le
    // tessere sotto la barra; la distanza dal contenitore la da'
    // gia' il padding del contenitore in MainActivity).
    const val RING_SIZE_DP: Int = 68
    // Lotto 742 (E40 giro 2, feedback campo di Nicola sulla 971,
    // 2026-12-27 17:05: «Dashboard ancora troppo grande»): terza
    // compressione, sole misure — padding Bilancio 7->5, padding
    // tessere 8->6, gap sezioni 5->4, padding pagina 4->3,
    // sparkline 10->8, margine righe salute 3->2, spacer Bilancio
    // 4->2; valori statistica 28->22sp e icone Minuti 22->20dp
    // nella schermata. Budget facciata 460->425 dp.
    const val BILANCIO_V_PADDING_DP: Int = 5
    const val TILE_PADDING_DP: Int = 6
    const val SECTION_GAP_DP: Int = 4
    const val PAGE_V_PADDING_DP: Int = 3
    const val VS_BAR_TOP_DP: Int = 3
    const val VS_BAR_HEIGHT_DP: Int = 6
    const val MACRO_BAR_TOP_DP: Int = 4
    const val BILANCIO_SPACER_DP: Int = 2
    const val SPARK_HEIGHT_DP: Int = 8
    // Lotto 790 (E62, quadro C.12): dinamica del Bilancio — il delta
    // conta fino al valore vero e la barra cresce con un tween di
    // questa durata; il vuoto sotto la facciata (budget ~425 dp su
    // schermi alti) si distribuisce in VOID_SPACERS spacer a peso
    // tra le sezioni invece del fondo nero unico, pagina sempre
    // non scorrevole (PAGE_SCROLLS resta false, I-DAS-01).
    const val BALANCE_ANIM_MS: Int = 650
    const val VOID_SPACERS: Int = 2
    const val HEALTH_ROW_TOP_DP: Int = 2
    const val DASHBOARD_CLEARANCE_SPACER_DP: Int = 0

    /**
     * Budget stimato dell'altezza della facciata (dp), somma delle
     * stime dichiarate dei componenti con le costanti qui sopra:
     * titolo 34 + riga Aggiorna 44 + Bilancio (padding, riga anello/
     * delta 76, divisori e spacer, 2 barre confronto, testata macro
     * e 3 barre macro) + riga Peso/Passi (padding, etichetta, valore,
     * sparkline, chip) + riga Minuti/Sonno-Salute (padding,
     * etichetta, 3 righe salute) + spaziature tra sezioni + padding
     * pagina. Stima su host, NON una misura sul dispositivo: la
     * prova finale resta a vista sul S25 (voce NOV-876).
     * Budget 596 equivalente: ~721 dp; lotto 600: ~559 dp.
     */
    /**
     * Lotto 632 (direttiva di Nicola del 2026-12-26 15:19): la
     * Dashboard deve stare in UN'UNICA SCHERMATA senza scorrere —
     * «un unico piano, un unico sfondo; se serve, scritte un po'
     * piu' piccole». Compattazione: titolo e valori statistiche a
     * titleLarge, delta a headlineLarge, righe Sonno-Salute a
     * bodyMedium, margini extra di schermata azzerati (le macro e
     * le righe salute usano SOLO le costanti qui dichiarate, niente
     * +4/+3 nascosti nella schermata). Bersaglio dichiarato: il
     * budget facciata resta sotto ONE_SCREEN_TARGET_DP; lo
     * scorrimento del lotto 630 resta SOLO come rete di sicurezza.
     */
    const val ONE_SCREEN_TARGET_DP: Int = 600

    fun facadeBudgetDp(): Int {
        // Lotto 624 (disegno 22) + compattazione 632: Bilancio
        // SENZA anello — etichetta 16 + riga delta 40 + sottoriga
        // 16 + barra lineare (5+7) + etichette assunte/obiettivo 16
        // + griglia 3 celle 40 + divisore + 3 macro a riga piena
        // (nome/valore 18 + barra 6 + margine MACRO_BAR_TOP_DP).
        // Riga statistiche a TRE tessere (Peso con sparkline+chip,
        // Passi, Distanza), valori a titleLarge (28). Minuti e
        // Sonno-Salute a TUTTA larghezza: Minuti = etichetta + 1
        // riga icone; Sonno-Salute = etichetta + 2 righe bodyMedium
        // (18) col solo margine HEALTH_ROW_TOP_DP.
        // Lotto 648: sottotitolo a UNA riga (16), riga Assunte/
        // Obiettivo a UNA riga (16), celle con etichetta corta a
        // UNA riga (valore 20 + etichetta 16 = 36), chip Peso a
        // UNA riga (18) e sparkline bassa (SPARK_HEIGHT_DP).
        // Lotto 727 (E40-a): Bilancio essenziale — niente
        // sottotitolo (16), niente terza cella duplicata, niente
        // macro in facciata (divisore 1 + 3 barre macro): restano
        // etichetta 16 + riga delta 40 + barra (5+altezza) + riga
        // Assunte/Obiettivo 16 + griglia 2 celle 36.
        // Lotto 742: valori statistica a 22 (era 28) e riga
        // Minuti con icone a 20 (era 22) nella formula.
        val bilancio = BILANCIO_V_PADDING_DP * 2 + 16 + 40 +
            (5 + VS_BAR_HEIGHT_DP) + 16 + 36
        // Lotto 869 (K6): riga statistiche uniforme — etichetta 16 +
        // valore 22 + riga di contesto (3+18); la sparkline e la chip
        // del Peso (K5) non occupano piu' spazio in facciata.
        val rowWeightSteps = TILE_PADDING_DP * 2 + 16 + 22 + (3 + 18)
        // Lotto 869 (K7): tessera Minuti = etichetta 16 + TRE righe
        // separate (margine MINUTES_ROW_TOP_DP + riga 20 ciascuna).
        val rowMinutesHealth = (TILE_PADDING_DP * 2 + 16 + 3 * (DashboardTilesLogic.MINUTES_ROW_TOP_DP + 20)) +
            (TILE_PADDING_DP * 2 + 16 + 2 * (HEALTH_ROW_TOP_DP + 18))
        return 28 + 44 + bilancio + rowWeightSteps + rowMinutesHealth +
            SECTION_GAP_DP * 5 + PAGE_V_PADDING_DP * 2 + DASHBOARD_CLEARANCE_SPACER_DP
    }

    /** Testo dentro l'anello (fix D3): una sola parola corta, mai sopra l'arco. */
    const val RING_CAPTION: String = "dispendio"

    // ---- Dashboard RIPENSATA (lotto 624, disegno 22 approvato da
    // Nicola 2026-12-26 13:44): NIENTE banner «Allenamento attivo»
    // in Dashboard (resta in Home e in Allenamento), NIENTE anello
    // Bilancio: delta come NUMERO grande + barra lineare. Senza
    // motore il Bilancio e' UNA riga compatta di attesa, mai un
    // N/D gigante come elemento principale; assunte e macro
    // restano comunque visibili. ----

    // ---- Dashboard SCORREVOLE (lotto 630, STORIA SUPERATA dal
    // lotto 703): nel 2026-12-26 la pagina fu resa scorrevole per
    // il taglio del blocco SONNO · SALUTE sulla 897, con spacer di
    // coda pari alla clearance della barra fluttuante. ----
    // Lotto 703 (E2, misura di campo sulla 938, 2026-12-27): la
    // rete di sicurezza del 630 e' diventata il difetto — con lo
    // spacer di coda da 96 dp l'escursione di scorrimento misurata
    // era ~20 dp, cioe' la facciata senza spacer sta nel piano
    // unico con ~76 dp di margine. La pagina NON scorre piu'
    // (I-DAS-01); la costante dello spacer resta a 0 solo come
    // riferimento storico, la schermata non la usa piu'.
    const val PAGE_SCROLLS: Boolean = false
    const val SCROLL_END_SPACER_DP: Int = 0

    const val BALANCE_LABEL: String = "BILANCIO DI OGGI"

    // ---- Bilancio COMPATTO a righe singole (lotto 648, correzione
    // da verifica remota 2026-12-26 16:18 sulla 902): coi dati veri
    // il sottotitolo andava su 2 righe, «Obiettivo automatico …»
    // a capo accanto ad «Assunte …» e le 3 etichette statistiche
    // su 2 righe ciascuna (~130-160 dp di sforamento). Ora: una
    // riga sola per sottotitolo, una riga sola Assunte/Obiettivo,
    // etichette corte a riga singola. ----
    /** Riga unica sotto la barra: «Assunte 0 · Consumo presunto 2.203 kcal».
     *  Lotto 960 (D2, decisione di Nicola 2026-12-29): il valore e' il
     *  consumo PRESUNTO (projectedKcal), non l'obiettivo del Diario
     *  (che e' quello macro, scheda n. 13): l'etichetta lo dice. */
    fun intakeObjectiveText(intakeKcal: Double, projectedKcal: Double?): String =
        "Assunte ${fmtIntIT(intakeKcal)} · Consumo presunto ${projectedKcal?.let { fmtIntIT(it) } ?: "N/D"} kcal"

    /**
     * Etichette corte delle celle statistiche del Bilancio, a riga
     * singola. Lotto 727 (E40-a): celle da 3 a 2 — la cella
     * «Assunte» duplicava la riga Assunte/Obiettivo qui sopra.
     * Il vecchio sottotitolo esplicativo BALANCE_SUBTITLE e' stato
     * rimosso con la facciata essenziale (numero+contesto, niente
     * spiegazioni lunghe).
     */
    val BALANCE_CELL_LABELS: List<String> = listOf("Consumate", "Presunte")

    /** Bilancio calcolabile solo con motore completo (delta, finora e presunto presenti). */
    fun balanceAvailable(sum: DashboardSummary?): Boolean =
        sum != null && sum.deltaKcal != null && sum.soFarKcal != null && sum.projectedKcal != null

    /**
     * Riga compatta quando il motore non e' disponibile: dichiara
     * l'attesa e dove si sblocca, senza inventare la causa precisa.
     */
    fun balancePendingText(sum: DashboardSummary?): String =
        if (sum == null) "Bilancio in attesa: i dati di questo giorno non sono ancora disponibili"
        else "Bilancio in attesa: dispendio non disponibile per questo giorno — se manca un permesso, concedilo col tasto unico in Evoluzione"

    /** Frazione della barra lineare del Bilancio: assunte / obiettivo automatico (presunto). */
    fun intakeFraction(sum: DashboardSummary?): Float =
        vsFraction(sum?.intakeKcal, sum?.projectedKcal)

    /**
     * Due righe piene SONNO · SALUTE del disegno 22 (scheda a tutta
     * larghezza, non piu' mezza tessera): riga 1 sonno+efficienza,
     * riga 2 FC riposo/HRV/SpO2. Dato assente = «N/D» puntuale,
     * mai valori di un altro giorno.
     */
    fun sleepHealthLines(sum: DashboardSummary?): List<String> {
        val durata = sum?.sleepText?.substringBefore(" ·")
        val line1 = buildString {
            append("Sonno ")
            append(durata ?: "N/D")
            sum?.sleepEffPct?.let { append(" · efficienza ${it.toInt()}%") }
        }
        val line2 = buildString {
            append("FC riposo ")
            append(sum?.restingHrBpm?.let { fmtIntIT(it) } ?: "N/D")
            append(" · HRV ")
            append(sum?.hrvMs?.let { "${fmtIntIT(it)} ms" } ?: "N/D")
            append(" · SpO2 ")
            append(sum?.spo2Pct?.let { "${fmtIntIT(it)}%" } ?: "N/D")
        }
        return listOf(line1, line2)
    }

    // ---- Dashboard ARMONIOSA (lotto 605, scelta A di Nicola
    // 2026-12-25 22:01, mockup «12-Dashboard-armoniosa-A»): griglia
    // 2x2 sotto il Bilancio con ALTEZZE UGUALI per riga, gap 12dp,
    // padding e raggi uguali per tutte le tessere. ----

    const val GRID_GAP_DP: Int = 12
    const val TILE_RADIUS_DP: Int = 18

    /** Righe della tessera MINUTI ATTIVI: icona+nomi (mockup A, sostituisce «solo icone» per questa tessera). */
    val MINUTES_ROW_LABELS: List<String> = listOf("Cardio", "Pesi", "Ore attive")

    /** Lotto 768 (E50, quadro C.1): gap e icona della riga minuti —
     * con gap 18dp e freccia in coda il terzo valore («2h48») veniva
     * tagliato a «2h» sulla 986; i tre gruppi stanno a peso uguale. */
    const val MINUTES_ROW_GAP_DP: Int = 8
    const val MINUTES_ICON_DP: Int = 18

    /** Ore attive dal totale minuti attivi del giorno: formato «0h56»; assente = «—». */
    fun activeHoursText(totalMin: Double?): String {
        if (totalMin == null) return "—"
        val total = totalMin.roundToLong().coerceAtLeast(0)
        return "${total / 60}h${(total % 60).toString().padStart(2, '0')}"
    }

    /**
     * QUATTRO righe separate della tessera SONNO·SALUTE (mockup A):
     * Sonno (durata · efficienza), FC riposo, HRV, SpO2 — una per
     * dato, mai combinate («HRV · SpO2» in una riga sola si
     * accavallava, guasto visto sul campo sulla 882). Etichetta e
     * valore stanno su UNA riga sola in schermata (ellissi se serve).
     */
    fun healthRows(sum: DashboardSummary?): List<Pair<String, String>> = listOf(
        "Sonno" to buildString {
            append(sum?.sleepText?.substringBefore(" ·") ?: "N/D")
            sum?.sleepEffPct?.let { append(" · ${it.toInt()}%") }
        },
        "FC riposo" to (sum?.restingHrBpm?.let { "${fmtIntIT(it)} bpm" } ?: "N/D"),
        "HRV" to (sum?.hrvMs?.let { "${fmtIntIT(it)} ms" } ?: "N/D"),
        "SpO2" to (sum?.spo2Pct?.let { "${fmtIntIT(it)}%" } ?: "N/D"),
    )

    /** Minuti attivi per icona: assente = «—», mai i minuti di un altro giorno. */
    fun minutesText(min: Double?): String = min?.let { "${it.roundToLong()}′" } ?: "—"

    /** Blocchi della facciata: ognuno porta al suo dettaglio (spec. approvata). */
    enum class Block { ACTIVE_WORKOUT, BALANCE, WEIGHT, STEPS, DISTANCE, ACTIVE_MINUTES, HEALTH_SLEEP }

    /**
     * Rotta di navigazione per blocco: BILANCIO -> Diario (assunte/macro),
     * Peso -> DETTAGLIO MISURA (lotto 894, scheda n. 6/V4-01, decisione
     * della principale 2026-12-29: supera la rotta «andamento» del
     * lotto 789/E61 per questo tap; l'Andamento resta da Salute-Sonno),
     * Passi e Distanza -> Oggi
     * (sezione ATTIVITA' della Home), allenamento e minuti -> Allenamento,
     * Salute-Sonno -> dettaglio andamento. Rotte gia' gestite dal
     * contenitore (barNavigate), nessuna rotta inventata.
     */
    fun tapRouteFor(block: Block): String = when (block) {
        Block.ACTIVE_WORKOUT -> "allenamento"
        Block.BALANCE -> "diario"
        Block.WEIGHT -> "misura"
        Block.STEPS -> "oggi"
        Block.DISTANCE -> "oggi"
        Block.ACTIVE_MINUTES -> "allenamento"
        Block.HEALTH_SLEEP -> "andamento"
    }
}

/**
 * Pacchetto K (lotto 869): logica pura delle tessere Dashboard
 * K5/K6/K7 — oggetto separato per non appesantire DashboardLogic
 * (TooManyFunctions) e per tenere insieme le regole del pacchetto.
 */
object DashboardTilesLogic {
// ---- Pacchetto K (2026-12-28, scheda Registro unico n. 1) ----

/**
 * K5 (mockup 35 chat 4; diagnosi chat 6 sulla 1075: sparkline
 * ~15 px, tagliata e coperta dalla pillola): la variazione peso
 * 7 giorni come TESTO leggibile — «−0,4 kg in 7 giorni»,
 * «+0,9 kg in 7 giorni», «0 kg in 7 giorni» (pari senza segno,
 * soglia ±0,05 come la chip). Storico scarso = null onesto.
 */
fun weightVariationText(spark: WeekSparkline?): String? {
    val d = spark?.takeIf { it.available }?.deltaKg?.let { kotlin.math.round(it * 10) / 10 } ?: return null
    val sign = when { d > 0.05 -> "+"; d < -0.05 -> "−"; else -> "" }
    val absText = kotlin.math.abs(d).toString().replace('.', ',')
        .let { if (it.contains(',')) it.trimEnd('0').trimEnd(',') else it }
    return "$sign$absText kg in 7 giorni"
}

/**
 * Lotto 907 (E92, scheda n. 14): forma BREVE della variazione per la
 * riga di contesto della tessera (1/3 di schermo, riga singola): gli
 * stessi numeri di weightVariationText (segno, cifra, soglia ±0,05),
 * dicitura abbreviata dichiarata in manifesto — «+0,9 kg · 7 gg»,
 * «−0,4 kg · 7 gg», «0 kg · 7 gg». La forma lunga tagliata a metà
 * parola dall'ellissi era il difetto della foto di Nicola.
 */
fun weightVariationShortText(spark: WeekSparkline?): String? {
    val d = spark?.takeIf { it.available }?.deltaKg?.let { kotlin.math.round(it * 10) / 10 } ?: return null
    val sign = when { d > 0.05 -> "+"; d < -0.05 -> "−"; else -> "" }
    val absText = kotlin.math.abs(d).toString().replace('.', ',')
        .let { if (it.contains(',')) it.trimEnd('0').trimEnd(',') else it }
    return "$sign$absText kg · 7 gg"
}

/** Riga di contesto della tessera Peso: variazione BREVE scritta o «—» (lotto 907). */
fun weightContextText(spark: WeekSparkline?): String = weightVariationShortText(spark) ?: "—"

/** Lotto 907: tetto di lunghezza dei testi di contesto delle tessere
 *  (forma breve per costruzione; i casi reali stanno a ≤14). */
const val TILE_CONTEXT_MAX_CHARS: Int = 16

/**
 * K6: scrittura uniforme delle tre tessere — il valore sta su
 * UNA riga e l'unita' si rende piu' piccola accanto: qui si
 * separano valore e unita' dai testi metrici esistenti
 * («89,7 kg» -> 89,7|kg; «19.982» -> 19.982|nessuna;
 * «13,9 km» -> 13,9|km; «N/D» intatto).
 */
fun statValueParts(valueText: String): Pair<String, String?> {
    val parts = valueText.trim().split(" ")
    return if (parts.size == 2) parts[0] to parts[1] else valueText to null
}

/**
 * K6: riga di contesto Passi = obiettivo dalle Impostazioni,
 * con «✓» SOLO se raggiunto oggi; passi assenti = «—» (mai
 * l'obiettivo presentato come dato di un altro giorno).
 */
fun stepsContextText(stepsToday: Double?, goal: Int): String = when {
    stepsToday == null -> "—"
    stepsToday >= goal -> "ob. ${fmtIntIT(goal.toDouble())} ✓"
    else -> "ob. ${fmtIntIT(goal.toDouble())}"
}

/** K6: riga di contesto Distanza (mockup 35). */
const val DISTANCE_CONTEXT_TEXT: String = "oggi"

/** Margine sopra ogni riga della tessera Minuti attivi (K7). */
const val MINUTES_ROW_TOP_DP: Int = 4

/** K7: le tre righe separate della tessera Minuti attivi. */
enum class MinutesRow { CARDIO, PESI, ACTIVE_HOURS }

/**
 * K7 (difetto provato dalla chat 6 sulla 1075: «Cardio 129′»
 * apriva la scheda PESI perche' le righe condividevano la
 * destinazione della tessera): ogni riga ha la SUA rotta;
 * le ore attive restano inerti (null = nessuna destinazione),
 * come chiesto da Nicola («le ore attive ci stanno come sono»).
 * La preselezione del tipo dentro Allenamento arriva col
 * selettore K3/K4; MainActivity intanto apre Allenamento.
 */
fun minutesRowRoute(row: MinutesRow): String? = when (row) {
    MinutesRow.CARDIO -> "allenamento-cardio"
    MinutesRow.PESI -> "allenamento-pesi"
    MinutesRow.ACTIVE_HOURS -> null
}
}
