package it.evoluzione.evo4.ui.prove

/**
 * Logica pura del PIANO DI COLLAUDI AUTOMATICI SU EMULATORE IN CI
 * (passo 349, fronte 6 approvato da Nicola il 2026-12-23).
 * - PREPARAZIONE soltanto: questo piano dichiara scenari, passi,
 *   asserzioni e artefatti attesi dei test strumentati su emulatore;
 *   NON esegue nulla e NON attiva nessun workflow (l'attivazione del
 *   workflow CI la fa la chat principale via web, perche' i file
 *   .github/workflows non sono scrivibili via git);
 * - scenari ancorati alle prove che servono davvero: installazione
 *   sopra la versione precedente (stessa firma fissa), avvio,
 *   schermate chiave raggiungibili, provider widget registrato;
 * - lo stato di preparazione e' onesto: "attivazione_workflow" non
 *   puo' mai risultare dichiarato da questa preparazione.
 */

data class EmulatorScenario(
    val id: String,
    val title: String,
    val steps: List<String>,
    val assertions: List<String>,
    val artifactIds: List<String>,
)

val EmulatorTestPlan: List<EmulatorScenario> = listOf(
    EmulatorScenario(
        id = "install_over",
        title = "Installazione sopra la versione precedente",
        steps = listOf(
            "Installare sull'emulatore l'APK della release precedente",
            "Eseguire EmulatorMarkerWriteTest: scrive il marcatore di sessione",
            "Installare sopra l'APK della build corrente (adb install -r, senza disinstallare)",
            "Eseguire EmulatorMarkerVerifyTest: il marcatore deve esserci ancora",
        ),
        assertions = listOf(
            "Installazione sopra riuscita (firma identica)",
            "Marcatore di sessione ancora presente dopo l'aggiornamento",
            "Nessun crash all'avvio dopo l'aggiornamento",
        ),
        artifactIds = listOf("logcat", "screenshot_post_update"),
    ),
    EmulatorScenario(
        id = "avvio",
        title = "Avvio e schermata Oggi",
        steps = listOf(
            "Avviare MainActivity sull'emulatore",
            "Attendere la fine del caricamento dati locali",
        ),
        assertions = listOf(
            "Attivita' principale in primo piano",
            "Pacchetto it.evoluzione.evo4",
            "Nessun crash ne' ANR all'avvio",
        ),
        artifactIds = listOf("logcat", "screenshot_oggi"),
    ),
    EmulatorScenario(
        id = "schermate_chiave",
        title = "Schermate chiave raggiungibili",
        steps = listOf(
            "Dalla barra principale aprire Allenamento",
            "Tornare e aprire Diario",
            "Tornare e aprire Altro",
            "Da Altro aprire Evoluzione",
        ),
        assertions = listOf(
            "Ogni schermata chiave si apre senza crash",
            "Il ritorno alla schermata Oggi funziona",
        ),
        artifactIds = listOf("logcat", "screenshot_allenamento", "screenshot_diario", "screenshot_altro", "screenshot_evoluzione"),
    ),
    EmulatorScenario(
        id = "screenshot_schermate",
        title = "Screenshot delle schermate chiave",
        steps = listOf(
            "Sulla build corrente, aprire Oggi e catturare screenshot_oggi con adb screencap",
            "Aprire Allenamento, Diario, Altro ed Evoluzione catturando uno screenshot per schermata",
            "Raccogliere i PNG come artefatti della run (confronto visivo umano, mai un collaudo automatico di grafica)",
        ),
        assertions = listOf(
            "Uno screenshot PNG non vuoto per ogni schermata chiave",
            "Gli screenshot corrispondono alle schermate dichiarate (verifica visiva a posteriori)",
        ),
        artifactIds = listOf("screenshot_oggi", "screenshot_allenamento", "screenshot_diario", "screenshot_altro", "screenshot_evoluzione"),
    ),
    EmulatorScenario(
        id = "widget",
        title = "Provider widget registrato",
        steps = listOf(
            "Interrogare i provider AppWidget installati del pacchetto",
            "Cercare EvoWidgetProvider tra i provider dichiarati",
        ),
        assertions = listOf(
            "EvoWidgetProvider presente tra i provider del pacchetto",
        ),
        artifactIds = listOf("appwidget_dump"),
    ),
)

/** Preparazioni richieste prima che i collaudi possano girare in CI. */
val EmulatorPreparationIds: List<String> = listOf(
    "logica_piano",
    "test_strumentati",
    "bozza_workflow",
    "attivazione_workflow",
)

/**
 * Stato onesto della preparazione: [declaredIds] sono le sole
 * preparazioni dichiarate da chi ha fatto il lavoro. L'attivazione
 * del workflow NON e' mai dichiarabile da questa preparazione:
 * se presente in [declaredIds] viene rifiutata e conteggiata.
 */
data class EmulatorPreparationState(
    val declaredIds: List<String>,
    val missingIds: List<String>,
    val rejectedCount: Int,
    /** I collaudi girano solo con TUTTE le preparazioni, attivazione inclusa. */
    val readyToRun: Boolean,
    /** Preparazione (questo fronte) completa, attivazione esclusa per costruzione. */
    val preparationComplete: Boolean,
)

fun buildEmulatorPreparationState(declaredIds: List<String>): EmulatorPreparationState {
    val known = EmulatorPreparationIds.toSet()
    val accepted = declaredIds.filter { it in known && it != "attivazione_workflow" }.distinct()
    // Rifiuti = duplicati + id sconosciuti + attivazione dichiarata dalla preparazione.
    val rejectedCount = declaredIds.count { it !in known } +
        declaredIds.count { it == "attivazione_workflow" } +
        (declaredIds.size - declaredIds.distinct().size)
    val missing = EmulatorPreparationIds.filter { it !in accepted }
    return EmulatorPreparationState(
        declaredIds = accepted,
        missingIds = missing,
        rejectedCount = rejectedCount,
        readyToRun = missing.isEmpty(),
        preparationComplete = EmulatorPreparationIds.filter { it != "attivazione_workflow" }.all { it in accepted },
    )
}

fun emulatorTestPlanText(): String {
    val sb = StringBuilder()
    sb.append("COLLAUDI AUTOMATICI SU EMULATORE (CI) — SOLO PREPARAZIONE\n")
    sb.append("Attivazione workflow: NON fatta in questo fronte (chat principale via web).\n")
    for (s in EmulatorTestPlan) {
        sb.append("- [").append(s.id).append("] ").append(s.title).append('\n')
        for (a in s.assertions) sb.append("  atteso: ").append(a).append('\n')
        for (a in s.artifactIds) sb.append("  artefatto: ").append(a).append('\n')
    }
    return sb.toString().trimEnd()
}
