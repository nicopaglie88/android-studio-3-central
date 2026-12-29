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
    "FoodChatWiring.kt": ["createFoodChatViewModel"],
    "FoodToolsWiring.kt": ["createCardioViewModel", "createOcrViewModel", "createOcrLabelViewModel", "createBarcodeViewModel"],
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
for exc_id in (
    "SwallowedException:FoodChatWiring.kt$e: Exception",
    "SwallowedException:FoodChatWiring.kt$e: SocketTimeoutException",
    "TooGenericExceptionCaught:FoodChatWiring.kt$e: Exception",
):
    check(
        exc_id in baseline,
        f"baseline detekt: voce eccezione {exc_id} assente (ri-ancoraggio lotto 772, lezione CI 1005)",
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

fcw_src = (main_dir / "FoodChatWiring.kt").read_text()
check(
    "import java.net.SocketTimeoutException" in fcw_src
    and "catch (e: SocketTimeoutException)" in fcw_src
    and "catch (e: java.net.SocketTimeoutException)" not in fcw_src,
    "FoodChatWiring: catch SocketTimeoutException non in forma corta con import (ID baseline non corrispondente, lezione CI 1006/1007)",
)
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
    "onToggleGeminiConfirm: (Int) -&gt; Unit = {}" in baseline,
    "baseline detekt: FoodChatCard non ancorata alla firma corrente (parametro onToggleGeminiConfirm del lotto 796 assente, lezione CI 1022/1023)",
)
check(
    "onFoodChatToggleGeminiConfirm: (Int) -&gt; Unit = {}" in baseline,
    "baseline detekt: DiarioScreen non ancorata alla firma corrente (parametro onFoodChatToggleGeminiConfirm del lotto 796 assente, lezione CI 1022/1023)",
)
check(
    baseline.count("onToggleGeminiConfirm: (Int)") == 2
    and baseline.count("onFoodChatToggleGeminiConfirm: (Int)") == 2,
    "baseline detekt: attese esattamente 2 occorrenze per parametro spunta Gemini (LongMethod+LongParameterList per ciascuna schermata)",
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
check(
    "val confirmedGemini = line.geminiPer100" in fcl_src
    and "line.saveToDb && line.matched == null && confirmedGemini != null" in fcl_src,
    "FoodChatLogic: estrazione confirmedGemini (forma lotto 810) assente in buildChatMeal",
)
check(
    "val confirmedGemini = if (line.geminiConfirmed) line.geminiPer100 else null" not in fcl_src,
    "FoodChatLogic: forma pre-810 di confirmedGemini (gate geminiConfirmed) tornata in buildChatMeal",
)
check(
    "line.geminiConfirmed && line.geminiPer100 != null" not in fcl_src,
    "FoodChatLogic: condizione Gemini a 4 clausole tornata in buildChatMeal (ComplexCondition, lezione CI 1022/1023)",
)

# Lotto 813 (riparazione CI su 810/811, run 52233450232 e 52233784117):
# il lotto 810 ha aggiunto onInsertLine a FoodChatCard e
# onFoodChatInsertLine a DiarioScreen e ha aggiornato il commento di
# onToggleGeminiConfirm, SENZA ri-ancorare i 4 ID baseline -> detekt
# FAILURE con 4 weighted issues (stessa classe di 798/799). Regole:
# gli ID correnti coi parametri 810 devono esserci (2 occorrenze per
# parametro: LongMethod+LongParameterList), il commento corrente 810
# deve essere in baseline, le forme stantie pre-810 assenti.
check(
    baseline.count("onInsertLine: (Int)") == 2,
    "baseline detekt: FoodChatCard non ancorata alla firma corrente (parametro onInsertLine del lotto 810 assente, lezione CI su 810/811)",
)
check(
    baseline.count("onFoodChatInsertLine: (Int, String)") == 2,
    "baseline detekt: DiarioScreen non ancorata alla firma corrente (parametro onFoodChatInsertLine del lotto 810 assente, lezione CI su 810/811)",
)
check(
    "RIMOSSA dalla facciata nel lotto 810 (E71); parametro conservato" in baseline,
    "baseline detekt: commento corrente del lotto 810 su onToggleGeminiConfirm assente (firma FoodChatCard stantia)",
)
check(
    "onToggleGeminiConfirm: (Int) -&gt; Unit = {}, // Lotto 767" not in baseline,
    "baseline detekt: forma stantia pre-810 di FoodChatCard ancora presente (onToggleGeminiConfirm seguito dal commento Lotto 767)",
)
check(
    "onFoodChatToggleGeminiConfirm: (Int) -&gt; Unit = {}, onFoodChatRetryGemini" not in baseline,
    "baseline detekt: forma stantia pre-810 di DiarioScreen ancora presente (onFoodChatInsertLine assente)",
)

# Lotto 819 (riparazione CI 52244145021/52244216598 su 816/817):
# il lotto 816 ha aggiunto onRemovePersonalFood/onUpdatePersonalFood a
# FoodChatCard e onFoodChatRemovePersonalFood/onFoodChatUpdatePersonalFood
# a DiarioScreen, e removePersonalFood/updatePersonalFood a
# FoodChatViewModel, SENZA ri-ancorare la baseline -> detekt FAILURE con
# 5 weighted issues (4 ID stantii + TooManyFunctions nuovo 25/25),
# terza recidiva della classe (798/799, 812/813). Regole: gli ID
# correnti coi parametri 816 devono esserci (2 occorrenze per parametro:
# LongMethod+LongParameterList per ciascuna schermata), le forme
# stantie pre-816 assenti, la voce TooManyFunctions del ViewModel
# ancorata, conteggio totale ID = 277 (276 + TooManyFunctions nuova,
# dichiarato nel manifesto 818-819).
check(
    baseline.count("onRemovePersonalFood: (String)") == 2,
    "baseline detekt: FoodChatCard non ancorata alla firma corrente (parametro onRemovePersonalFood del lotto 816 assente, lezione CI su 816/817)",
)
check(
    baseline.count("onUpdatePersonalFood: (String, Double?, Double?, Double?, Double?)") == 2,
    "baseline detekt: FoodChatCard non ancorata alla firma corrente (parametro onUpdatePersonalFood del lotto 816 assente, lezione CI su 816/817)",
)
check(
    baseline.count("onFoodChatRemovePersonalFood: (String)") == 2,
    "baseline detekt: DiarioScreen non ancorata alla firma corrente (parametro onFoodChatRemovePersonalFood del lotto 816 assente, lezione CI su 816/817)",
)
check(
    baseline.count("onFoodChatUpdatePersonalFood: (String, Double?, Double?, Double?, Double?)") == 2,
    "baseline detekt: DiarioScreen non ancorata alla firma corrente (parametro onFoodChatUpdatePersonalFood del lotto 816 assente, lezione CI su 816/817)",
)
check(
    "onFixedMealChange: (String) -&gt; Unit = {}, )" not in baseline,
    "baseline detekt: forma stantia pre-816 di FoodChatCard ancora presente (onFixedMealChange come ultimo parametro)",
)
check(
    "onFoodChatRemovePhoto: (Int) -&gt; Unit = {}, itemSearchState" not in baseline,
    "baseline detekt: forma stantia pre-816 di DiarioScreen ancora presente (onFoodChatRemovePersonalFood assente)",
)
check(
    "TooManyFunctions:FoodChatViewModel.kt$FoodChatViewModel" in baseline,
    "baseline detekt: voce TooManyFunctions di FoodChatViewModel assente (25 funzioni dopo i lotti 816, lezione CI su 816/817)",
)
check(
    baseline.count("<ID>") == 249,
    "baseline detekt: conteggio ID atteso 249 (277 fino al lotto 929; -4 lotto 930 Personalizzazione, -5 lotto 931 StatoSync, -1 lotto 932 Sostituzioni, -1 lotto 935 Registro, -4 lotto 936 GuidaChat, -2 lotto 937 Notifiche, -1 lotto 938 Cancellazione, -2 lotto 939 SicurezzaScreen, -3 lotto 940 ScreenshotQa, -2 lotto 941 FlussiMaestro, -1 lotto 943 Accettazione, -1 lotto 944 BarcodeScreen, -1 lotto 946 FoodSearchScreen: voci dei file rimossi, conteggi verificati per commit nel lotto 933)",
)

# --- Lotto 821 (E28, riparazione CI su 818/819): conteggio reale
# funzioni di FoodChatViewModel. La voce di baseline TooManyFunctions
# ancorata dal lotto 818 NON ha soppresso il rilievo in CI (run
# 52245951761 su HEAD 09d81ddb: 1 weighted issue residua, 25/25).
# Contromisura attiva: la classe resta SOTTO la soglia di detekt.yml
# (thresholdInClasses=25) per conteggio reale, qualunque sia il
# comportamento della baseline; recordGemini vive fuori dalla classe
# come recordGeminiDiagnostic in GeminiTextLogic.kt (lotto 820).
import re as _re821

_vm821 = (main_dir / "ui/foodchat/FoodChatViewModel.kt").read_text()
_gtl821 = (main_dir / "ui/foodchat/GeminiTextLogic.kt").read_text()
_class_body821 = _vm821[_vm821.index("class FoodChatViewModel("):]
_fun_count821 = len(_re821.findall(
    r"^    (?:private\s+|internal\s+|protected\s+|override\s+|suspend\s+)*fun\s+\w+",
    _class_body821, _re821.M))
check(
    _fun_count821 <= 24,
    f"FoodChatViewModel: conteggio funzioni della classe {_fun_count821} > 24 "
    "(soglia detekt TooManyFunctions=25; la baseline NON sopprime questa voce, "
    "lezione CI 52245951761 — estrarre un helper, non ancorare)",
)
check(
    "private fun recordGemini(" not in _vm821,
    "FoodChatViewModel: recordGemini tornato privato nella classe (lotto 820 lo ha estratto in GeminiTextLogic)",
)
check(
    "fun recordGeminiDiagnostic(hook: ((String) -> Unit)?, d: GeminiDiagnostic)" in _gtl821,
    "GeminiTextLogic: recordGeminiDiagnostic assente (forma estratta del lotto 820)",
)
check(
    _vm821.count("recordGeminiDiagnostic(geminiDiagnosticHook,") == 2,
    "FoodChatViewModel: call site recordGeminiDiagnostic(geminiDiagnosticHook, attesi 2 (vision+text, lotto 820)",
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
    baseline.count(
        "onFoodChatAnalyzePhotoBarcode: (List&lt;String&gt;, String?) -&gt; Unit = { b, _ -&gt; onFoodChatAnalyzePhoto(b) }, onFoodChatAnalyzePhotoBarcodeFixed"
    ) == 2,
    "baseline detekt: DiarioScreen non ancorata alla firma corrente post-826 (parametri barcode adiacenti senza commento, attese 2 occorrenze, lezione CI 1044)",
)
check(
    baseline.count("<ID>") == 249,
    "baseline detekt: conteggio ID atteso 249 anche dopo il ri-ancoraggio 828 (sostituzione, nessuna voce nuova; totale aggiornato nel lotto 933 dopo le rimozioni 930-932, nel lotto 935 dopo la rimozione Registro, nel lotto 936 dopo la rimozione GuidaChat, nel lotto 937 dopo la rimozione Notifiche, nel lotto 938 dopo la rimozione Cancellazione e nel lotto 939 dopo la rimozione SicurezzaScreen e nel lotto 940 dopo la rimozione ScreenshotQa e nel lotto 943 dopo la rimozione Accettazione e nel lotto 944 dopo la rimozione BarcodeScreen e nel lotto 946 dopo la rimozione FoodSearchScreen)",
)

if failures:
    for f in failures:
        print("FAIL:", f)
    sys.exit(1)
print("DETEKT-BASELINE-MOVES-E30-OK (nessuna voce stantia sotto MainActivity per i simboli estratti E30; SecondaryScreensSection ri-ancorata)")
