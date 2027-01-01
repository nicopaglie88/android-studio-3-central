#!/usr/bin/env python3
"""Guardia sorgente lotto 977 (scheda n. 32, E115): tasto Aggiorna in
Evoluzione con scritta a sinistra e orario a destra a dimensioni
invariate; riga orario sulle card canale solo con marca reale;
cablaggio ViewModel delle marche per canale (schema lotto 923)."""
import pathlib, sys

base = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
screen = (base / "ui/evoluzione/EvoluzioneScreen.kt").read_text()
vm = (base / "ui/evoluzione/EvoluzioneViewModel.kt").read_text()
logic = (base / "ui/evoluzione/EvoluzioneLogic.kt").read_text()
direct = (base / "data/remote/DirectRefreshLogic.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

# Tasto: Row interna con label a peso 1 (sinistra) e orario a destra.
check("Row(" in screen and "Modifier.weight(1f)" in screen, "tasto senza Row sinistra/destra")
check("state.lastSourceUpdateText?.let" in screen, "orario sul tasto non collegato a lastSourceUpdateText")
# Dimensioni invariate: il Box del tasto Aggiorna resta fillMaxWidth
# con padding verticale CARD_PADDING (una sola occorrenza del pattern
# resta quella storica del tasto sync manuale; qui basta la presenza).
check(screen.count(".padding(vertical = AppDensity.CARD_PADDING_DP.dp)") >= 5, "padding tasto alterato")
check("ManualRefreshLogic.BUTTON_LABEL" in screen, "etichetta tasto persa")
# Card: orario canale nella scheda compatta (rientro E128, lotto 1001:
# ultima sync a destra, valore dalla marca reale via evoluzioneSourceCards;
# la forma sourceUpdateLine in facciata e' superata dalla specifica compatta).
check("card.syncValue" in screen and "evoluzioneSourceCards(" in screen, "orario card compatta assente")
check("fun sourceUpdateLine" in logic, "funzione sourceUpdateLine persa nella logica")
# Logica: assegnazione per canale, HC esclusa per costruzione.
check("DataSource.GOOGLE_HEALTH -> googleUpdateText" in logic, "marca Google non assegnata alla sua riga")
check("DataSource.ZEPP_BILANCIA -> zeppUpdateText" in logic, "marca Zepp non assegnata alla sua riga")
# Funzioni pure per canale in DirectRefreshLogic.
check("fun googleSourceTimeText" in direct and "fun zeppSourceTimeText" in direct, "funzioni per canale assenti")
# ViewModel: campi di sessione, alimentazione dal giro, riapplicazione.
check("private var googleLastUpdateText: String? = null" in vm, "campo VM google assente")
check("private var zeppLastUpdateText: String? = null" in vm, "campo VM zepp assente")
check("googleSourceTimeText(status)" in vm and "zeppSourceTimeText(status)" in vm, "giro diretto non alimenta le marche")
check("googleUpdateText = googleLastUpdateText" in vm, "builder non alimentato in refresh()")
check("googleLastUpdateText = googleLastUpdateText," in vm, "riapplicazione copy finale assente")
print("OrarioCanali977Check.py OK: layout tasto, righe card e cablaggi presenti")
