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
    "SystemToolsWiring.kt": ["createAggiornamentiViewModel", "createNotificheViewModel", "createSicurezzaViewModel", "createCancellazioneViewModel"],
    "PersonalRecordsWiring.kt": ["createRegistroViewModel", "createMisurePersViewModel", "createPianificazioneViewModel", "createSostituzioniViewModel"],
    "AnalysisHealthWiring.kt": ["createWeightLossViewModel", "createChartsViewModel", "createHcGranularityViewModel", "createHcHistorySyncViewModel", "createFreshnessViewModel"],
    "SessionWiring.kt": ["createManualSessionViewModel", "createSessionMonitorViewModel"],
    "FoodChatWiring.kt": ["createFoodChatViewModel"],
}
for fname, symbols in extracted.items():
    check((main_dir / fname).exists(), f"E30: file estratto {fname} assente")
    for sym in symbols:
        stale = f"MainActivity.kt$MainActivity$" in baseline and any(
            sym in line and "MainActivity.kt" in line
            for line in baseline.splitlines()
        )
        check(not stale, f"baseline detekt: voce stantia di {sym} ancora sotto MainActivity.kt (ri-ancorarla al file estratto, lezione CI 993/994)")

check(
    "LongMethod:SecondaryScreensSection.kt$@Composable fun SecondaryScreensSection(" in baseline,
    "baseline detekt: LongMethod di SecondaryScreensSection non ancorata a SecondaryScreensSection.kt",
)
check(
    "LongParameterList:SecondaryScreensSection.kt$(id: String, hcGranularityViewModel" in baseline,
    "baseline detekt: LongParameterList di SecondaryScreensSection non ancorata a SecondaryScreensSection.kt",
)

if failures:
    for f in failures:
        print("FAIL:", f)
    sys.exit(1)
print("DETEKT-BASELINE-MOVES-E30-OK (nessuna voce stantia sotto MainActivity per i simboli estratti E30; SecondaryScreensSection ri-ancorata)")
