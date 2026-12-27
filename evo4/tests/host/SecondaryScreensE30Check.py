import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
sec = (root/"app/src/main/java/it/evoluzione/evo4/SecondaryScreensSection.kt").read_text()
fails=[]
if "fun SecondaryScreensSection" in main: fails.append("definizione residua in MainActivity")
if main.count("SecondaryScreensSection(") != 1: fails.append(f"attesa 1 chiamata in MainActivity, trovate {main.count('SecondaryScreensSection(')}")
if "@Composable\nfun SecondaryScreensSection(id: String" not in sec: fails.append("definizione top-level @Composable assente")
ids = ["hcGranularita","hcSync","freschezza","accessibilita","personalizzazione","carico","formule","statoSync","flussiMaestro","accettazione","widget","prove","pianoCollaudo","checklistRemota","screenshotQa","guidaChat","account"]
for i in ids:
    if f'id == "{i}"' not in sec: fails.append(f"ramo schermata assente: {i}")
for needle in ["HcGranularityScreen(","HcHistorySyncScreen(","FreshnessScreen(","AccessibilityScreen(","PersonalizationScreen(","PerceivedLoadScreen(","FormulasScreen(","SyncStatusScreen(","MasterFlowsScreen(","AcceptanceGatesScreen(","WidgetShortcutsScreen(","ChecklistEvidenceScreen(","DeviceTestPlanScreen(","RemoteNoveltiesScreen(","ScreenshotQaScreen(","ChatGuideScreen(","AccountScreen("]:
    if needle not in sec: fails.append(f"schermata assente: {needle}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("SecondaryScreensE30Check OK")
