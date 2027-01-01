#!/usr/bin/env python3
"""Guardia sorgente lotto 1002: scomposizione EvoluzioneScreen
(pannello permessi, card dettaglio fonte, box Aggiorna, card sync,
box azioni tecniche, card analisi) e baseline detekt ri-ancorata
alle firme correnti di EvoluzioneScreen/EvoluzioneViewModel."""
import pathlib, sys

base = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
screen = (base / "ui/evoluzione/EvoluzioneScreen.kt").read_text()
baseline = pathlib.Path("config/detekt/detekt-baseline.xml").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

for fn in ("EvoluzionePermissionsPanel", "SourceDetailCard", "SourceRefreshBox",
           "SyncCard", "TechActionBox", "MorningTechCard"):
    check(f"private fun {fn}" in screen, f"composable estratta assente: {fn}")
check("EvoluzionePermissionsPanel(state, onRequestHealthConnectPermissions)" in screen,
      "pannello permessi non invocato dalla facciata")
check("SourceDetailCard(detail)" in screen and "SourceRefreshBox(state, onManualRefresh)" in screen,
      "dettaglio fonte non scomposto")
check("SyncCard(state, onSyncNow)" in screen and "MorningTechCard(morning)" in screen,
      "vista tecnica non scomposta")
check("onCollegaChatPasti" not in screen, "callback chat pasti rientrata in Evoluzione")
check("card: SourceCardModel, padding: PaddingValues, onBackToList" in baseline,
      "baseline: firma EvoluzioneDetailView non ancorata")
check("padding: PaddingValues, onBackToSource" in baseline,
      "baseline: firma EvoluzioneTechView non ancorata")
check("sourceMarksLoader" in baseline and "sourceMarksSaver" in baseline,
      "baseline: firma costruttore VM non ri-ancorata ai loader/saver marche (lotto 1000)")
check("LongMethod:EvoluzioneScreen.kt" not in baseline,
      "baseline: voce LongMethod della vecchia EvoluzioneScreen monolitica ancora presente")
print("DetektEvoluzione1002Check.py OK: scomposizione presente e baseline allineata alle firme correnti")
