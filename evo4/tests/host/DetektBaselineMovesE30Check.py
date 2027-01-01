#!/usr/bin/env python3
"""E30 (lotto 759): guardia anti-recidiva estrazioni vs baseline detekt.

Lezione CI 993/994 (lotti 756/757): la baseline detekt ancora ogni
voce a file+proprietario+ firma. Quando un'estrazione E30 sposta un
simbolo fuori da MainActivity, una sua eventuale voce in baseline
diventa stantia e la voce reale risulta «nuova» per detekt
(maxIssues=0) -> CI rossa su detekt, non sulla compilazione.

Regola verificata qui, su host, prima della CI:
- per ogni file estratto E30, nessuna voce di baseline ancora il suo
  simbolo sotto MainActivity.kt$MainActivity$;
- le voci note di SecondaryScreensSection (LongMethod e
  LongParameterList) puntano a SecondaryScreensSection.kt con la
  firma top-level reale.
Chi sposta un simbolo con voce in baseline deve ri-ancorarla nello
stesso lotto: se questo check e' rosso, il lotto non si chiude.
"""
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
failures = []


def check(cond, msg):
    if not cond:
        failures.append(msg)


baseline = (ROOT / "config/detekt/detekt-baseline.xml").read_text()
main_dir = ROOT / "app/src/main/java/it/evoluzione/evo4"

# Simboli principali dei file estratti E30 (lotti 752-757): nome ->
# file che deve esistere nel package radice.
extracted = {
    "CrashHandlerWiring.kt": ["CrashHandlerWiring"],
    "RepositoryWiring.kt": ["createEvoRepository", "RepositorySessionHolder"],
    "NeonSessionWiring.kt": ["NeonSessionHolder"],
    "GhRawSessionWiring.kt": ["GhRawSessionHolder", "ghRawSessionConfigProvider"],
    "GhRawPersistenceWiring.kt": ["GhRawPersistence"],
    "SecondaryScreensSection.kt": ["SecondaryScreensSection"],
    "BackupExportWiring.kt": ["createExcelExportViewModel", "createJsonSchemaViewModel", "createImportPreflightViewModel"],
    "SystemToolsWiring.kt": ["createAggiornamentiViewModel"],
    "PersonalRecordsWiring.kt": ["createMisurePersViewModel", "createPianificazioneViewModel"],
    "AnalysisHealthWiring.kt": ["createWeightLossViewModel", "createChartsViewModel", "createHcGranularityViewModel", "createHcHistorySyncViewModel", "createFreshnessViewModel"],
    "SessionWiring.kt": ["createManualSessionViewModel", "createSessionMonitorViewModel"],
    "FoodToolsWiring.kt": ["createOcrViewModel", "createOcrLabelViewModel"],
    "AccountAuthWiring.kt": ["createAccountViewModel"],
    "SettingsWiring.kt": ["createImpostazioniViewModel", "createSettingsGroupsViewModel"],
    "TechnicalToolsWiring.kt": ["createAccessibilityViewModel", "createPerceivedLoadViewModel", "createFormulasViewModel", "createWidgetShortcutsViewModel", "createMealCopyViewModel"],
}
for fname, symbols in extracted.items():
    check((main_dir / fname).exists(), f"E30: file estratto {fname} assente")
    for sym in symbols:
        stale = f"MainActivity.kt$MainActivity$" in baseline and any(
            sym in line and "MainActivity.kt" in line
            for line in baseline.splitlines()
        )
        check(not stale, f"baseline detekt: voce stantia di {sym} ancora sotto MainActivity.kt (ri-ancorarla al file estratto, lezione CI 993/994)")

# Lotto 773 (riparazione CI 1005 su HEAD 8ceb5f7): le voci-eccezione
# generiche per file sono l'altro fratello della stessa classe. I catch
# del fetcher Gemini estratti da MainActivity col lotto 765 erano coperti
# dalle voci MainActivity.kt$MainActivity$e:; in FoodChatWiring.kt
# (top-level) risultano NUOVI per detekt -> 3 voci ri-ancorate col 772.
# Lotto 947: FoodChatWiring.kt RIMOSSO (guscio foodchat) — le sue voci
# eccezione sono uscite dalla baseline col file; il controllo storico
# del lotto 772 qui sotto e' sostituito dalla verifica di assenza.
for exc_id in (
    "SwallowedException:FoodChatWiring.kt$e: Exception",
    "SwallowedException:FoodChatWiring.kt$e: SocketTimeoutException",
    "TooGenericExceptionCaught:FoodChatWiring.kt$e: Exception",
):
    check(
        exc_id not in baseline,
        f"baseline detekt: voce eccezione {exc_id} ancora presente dopo la rimozione di FoodChatWiring (lotto 947)",
    )
# Regola generale: un file estratto E30 che contiene catch deve avere
# almeno una voce-eccezione ancorata a se' in baseline; se un'estrazione
# futura sposta dei catch, questo check diventa rosso PRIMA della CI.
for fname in extracted:
    src = main_dir / fname
    if src.exists() and "catch (e:" in src.read_text():
        anchored = any(
            (rule + ":" + fname + "$") in baseline
            for rule in ("SwallowedException", "TooGenericExceptionCaught")
        )
        check(
            anchored,
            f"baseline detekt: {fname} contiene catch ma nessuna voce eccezione ancorata al file (ri-ancorarla nello stesso lotto dell'estrazione, lezione CI 1005)",
        )
# Lotto 773: firma cambiata dal lotto 770 (records: DiagnosticRecords)
# non ri-ancorata dal lotto 771 -> voce LongParameterList stantia di
# saveCrashPrefs, CI 1005 rossa. L'ID corrente deve esserci, lo stantio no.
check(
    "records: DiagnosticRecords = DiagnosticRecords(), )" in baseline
    and "LongParameterList:DiagnosticaLogic.kt$( store: DiagnosticaStore" in baseline,
    "baseline detekt: LongParameterList di saveCrashPrefs non ancorata alla firma corrente (lotto 770/772)",
)
check(
    "ocrRecord: String? = null, )" not in baseline,
    "baseline detekt: voce stantia LongParameterList di saveCrashPrefs (firma pre-770 con ocrRecord) ancora presente",
)

check(
    "LongMethod:SecondaryScreensSection.kt$@Composable fun SecondaryScreensSection(" in baseline,
    "baseline detekt: LongMethod di SecondaryScreensSection non ancorata a SecondaryScreensSection.kt",
)
check(
    "LongParameterList:SecondaryScreensSection.kt$(id: String, hcGranularityViewModel" in baseline,
    "baseline detekt: LongParameterList di SecondaryScreensSection non ancorata a SecondaryScreensSection.kt",
)

# Lotto 775 (riparazione CI 1006/1007 su HEAD e1c3743): detekt costruisce
# l'ID baseline dal tipo-eccezione COME SCRITTO nel sorgente. Il catch
# `catch (e: java.net.SocketTimeoutException)` di FoodChatWiring (forma
# pienamente qualificata, unica in tutto il codice) non corrispondeva
# all'ID corto ancorato dal lotto 772 -> voce SwallowedException «nuova»
# a ogni CI (1 weighted issue). Regole:
# (a) FoodChatWiring importa il tipo e usa la forma corta;
# (b) in TUTTI i file estratti E30 nessun catch con tipo qualificato.
import re as _re775

# Lotto 947: FoodChatWiring.kt rimosso — resta solo la regola (b) sui file estratti.
for fname in extracted:
    src = main_dir / fname
    if src.exists():
        for m in _re775.finditer(r"catch \(e: ([\w.]+)\)", src.read_text()):
            check(
                "." not in m.group(1),
                f"{fname}: catch con tipo pienamente qualificato '{m.group(1)}' — usare import + nome corto, altrimenti l'ID baseline detekt non corrisponde (lezione CI 1006/1007)",
            )

# Lotto 799 (riparazione CI 1022/1023 su 796/797): il lotto 796 ha
# aggiunto un parametro (spunta Gemini) alle firme di FoodChatCard e
# DiarioScreen -> 4 ID baseline (LongMethod+LongParameterList di
# entrambe) stantii, piu' una ComplexCondition NUOVA in buildChatMeal
# corretta nel codice dal lotto 798 (val confirmedGemini), NON ancorata.
# Regole: gli ID correnti con il parametro devono esserci; le forme
# stantie (parametro adiacente assente) no; nessuna voce
# ComplexCondition in baseline per la condizione Gemini; il sorgente
# contiene l'estrazione e non la condizione a 4 clausole.
check(
    "onToggleGeminiConfirm" not in baseline and "onFoodChat" not in baseline,
    "baseline detekt: parametri foodchat ancora presenti dopo la rimozione del guscio (lotto 947)",
)
check(
    "ComplexCondition:FoodChatLogic.kt$line.saveToDb" not in baseline
    or "line.labelHasRealName" in baseline.split("ComplexCondition:FoodChatLogic.kt$line.saveToDb")[1].split("<")[0],
    "baseline detekt: ComplexCondition Gemini di buildChatMeal ancorata invece che corretta nel codice (lotto 798)",
)
check(
    "line.geminiConfirmed && line.geminiPer100 != null" not in baseline,
    "baseline detekt: voce ComplexCondition con la condizione Gemini a 4 clausole (va corretta nel codice, non ancorata)",
)
fcl_src = (main_dir / "ui/foodchat/FoodChatLogic.kt").read_text()
# Forma aggiornata dal lotto 813: il lotto 810 (E71, manifesto 810-811)
# ha cambiato la semantica di confirmedGemini (ora = geminiPer100 senza
# gate geminiConfirmed, perche' la spunta di conferma e' stata rimossa
# da Nicola) senza aggiornare questa guardia, rossa su host da allora.
# Lotto 949: buildChatMeal RIMOSSA (simbolo morto certo, censimento
# metodo K con usi intra-file: nessun consumatore in src/main) -> la
# guardia sulla sua forma interna si converte in regola di assenza.
check(
    "fun buildChatMeal" not in fcl_src
    and "val confirmedGemini = line.geminiPer100" not in fcl_src,
    "FoodChatLogic: buildChatMeal (e la sua estrazione confirmedGemini) tornata dopo la rimozione del lotto 949",
)
check(
    "val confirmedGemini = if (line.geminiConfirmed) line.geminiPer100 else null" not in fcl_src,
    "FoodChatLogic: forma pre-810 di confirmedGemini (gate geminiConfirmed) tornata in buildChatMeal",
)
check(
    "line.geminiConfirmed && line.geminiPer100 != null" not in fcl_src,
    "FoodChatLogic: condizione Gemini a 4 clausole tornata in buildChatMeal (ComplexCondition, lezione CI 1022/1023)",
)

# Lotto 813/819 (storico): le ancore sulle firme FoodChatCard/DiarioScreen
# coi parametri foodchat sono SUPERATE dal lotto 947 (guscio rimosso):
# resta la regola di assenza totale dei parametri foodchat in baseline.
check(
    "onInsertLine" not in baseline and "onRemovePersonalFood" not in baseline,
    "baseline detekt: parametri del guscio foodchat ancora presenti (lotto 947)",
)

# Lotto 819 (storico): superato dal lotto 947 come il blocco 813.

check(
    baseline.count("<ID>") == 233,
    "baseline detekt: conteggio ID atteso 233 (+2 lotto 1002: voci LongParameterList delle nuove viste EvoluzioneDetailView/EvoluzioneTechView del lotto 1001; -1 lotto 1002: voce LongMethod della vecchia EvoluzioneScreen monolitica, funzione sotto soglia dopo la scomposizione; 232 fino al lotto 1001; 234 fino al lotto 952;234 fino al lotto 952; -2 lotto 953 CardioScreen: voci del file rimosso; 236 fino al lotto 947; -2 lotto 948 Logic orfane foodchat: voci di BarcodePhotoLogic; 249 fino al lotto 946; -13 lotto 947 guscio foodchat: voci dei file rimossi FoodChatScreen/FoodChatViewModel/FoodChatWiring; 277 fino al lotto 929; -4 lotto 930 Personalizzazione, -5 lotto 931 StatoSync, -1 lotto 932 Sostituzioni, -1 lotto 935 Registro, -4 lotto 936 GuidaChat, -2 lotto 937 Notifiche, -1 lotto 938 Cancellazione, -2 lotto 939 SicurezzaScreen, -3 lotto 940 ScreenshotQa, -2 lotto 941 FlussiMaestro, -1 lotto 943 Accettazione, -1 lotto 944 BarcodeScreen, -1 lotto 946 FoodSearchScreen: voci dei file rimossi, conteggi verificati per commit nel lotto 933)",
)

# --- Lotto 821 (storico): FoodChatViewModel RIMOSSO col lotto 947.
# Resta la forma estratta in GeminiTextLogic (file che resta nel repo).
_gtl821 = (main_dir / "ui/foodchat/GeminiTextLogic.kt").read_text()
# Lotto 949: recordGeminiDiagnostic RIMOSSA (simbolo morto certo,
# censimento metodo K) -> la guardia sulla forma estratta del lotto
# 820 si converte in regola di assenza.
check(
    "fun recordGeminiDiagnostic" not in _gtl821,
    "GeminiTextLogic: recordGeminiDiagnostic tornata dopo la rimozione del lotto 949",
)
check(
    "TooManyFunctions:FoodChatViewModel.kt$FoodChatViewModel" not in baseline,
    "baseline detekt: voce TooManyFunctions di FoodChatViewModel ancora presente dopo la rimozione (lotto 947)",
)

# Lotto 829 (riparazione CI 1044 su 826/827): il lotto 826 ha riscritto
# DiarioScreen rimuovendo i commenti inline DENTRO la firma
# (// Lotto 655, // Lotto 657, // Lotto 748, // Lotto 810) SENZA
# ri-ancorare la baseline: l'ID detekt e' costruito sul testo sorgente
# della firma, commenti inclusi -> LongMethod+LongParameterList di
# DiarioScreen «nuovi» per detekt (2 weighted issues, CI 1044 FAILURE).
# Quarta recidiva della classe (798/799, 812/813, 818/819). Regole:
# gli ID DiarioScreen in baseline non contengono i commenti pre-826;
# la forma corrente (parametri adiacenti senza commento in mezzo) e'
# ancorata in entrambe le voci; conteggio ID invariato 277.
_diario_ids829 = [
    line for line in baseline.splitlines()
    if "DiarioScreen.kt$" in line
]
check(
    len(_diario_ids829) == 2,
    "baseline detekt: attese esattamente 2 voci ancorate a DiarioScreen.kt (LongMethod+LongParameterList)",
)
for _stale_comment829 in ("// Lotto 655", "// Lotto 657", "// Lotto 748", "// Lotto 810 (E71)"):
    check(
        all(_stale_comment829 not in line for line in _diario_ids829),
        f"baseline detekt: ID DiarioScreen stantio, contiene ancora il commento di firma pre-826 '{_stale_comment829}' (ri-ancorare, lezione CI 1044)",
    )
check(
    "onFoodChatAnalyzePhotoBarcode" not in baseline,
    "baseline detekt: parametri foodchat ancora presenti dopo la rimozione del guscio (lotto 947)",
)
check(
    baseline.count("<ID>") == 233,
    "baseline detekt: conteggio ID atteso 233 anche dopo il ri-ancoraggio 828 e i ri-ancoraggi firme del lotto 1002 (sostituzioni EvoluzioneScreen/EvoluzioneViewModel, nessuna voce nuova oltre le due dichiarate) (sostituzione, nessuna voce nuova; totale aggiornato nel lotto 933 dopo le rimozioni 930-932, nel lotto 935 dopo la rimozione Registro, nel lotto 936 dopo la rimozione GuidaChat, nel lotto 937 dopo la rimozione Notifiche, nel lotto 938 dopo la rimozione Cancellazione e nel lotto 939 dopo la rimozione SicurezzaScreen e nel lotto 940 dopo la rimozione ScreenshotQa e nel lotto 943 dopo la rimozione Accettazione e nel lotto 944 dopo la rimozione BarcodeScreen e nel lotto 946 dopo la rimozione FoodSearchScreen e nel lotto 948 dopo la rimozione BarcodePhotoLogic e nel lotto 953 dopo la rimozione CardioScreen)",
)

if failures:
    for f in failures:
        print("FAIL:", f)
    sys.exit(1)
print("DETEKT-BASELINE-MOVES-E30-OK (nessuna voce stantia sotto MainActivity per i simboli estratti E30; SecondaryScreensSection ri-ancorata)")
