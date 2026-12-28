#!/usr/bin/env python3
"""Lotto 808 (E68, V4-03): le azioni primarie di salvataggio hanno un
corpo da pulsante (SaveActionButton = Material3 Button), non sono piu'
testo-link Text+clickable. Fratelli censiti col metodo K: FoodChat
«Salva»/«Salva valori», Impostazioni (obiettivi/profilo/macro/chiave),
Notifiche (orari silenziosi)."""
import pathlib, sys
base = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
fails = []
theme = (base / "ui/theme/SaveActionButton.kt")
if not theme.exists():
    fails.append("SaveActionButton assente in ui/theme")
else:
    t = theme.read_text()
    if "Button(onClick" not in t: fails.append("SaveActionButton senza Button")
    if "fun SaveActionButton" not in t: fails.append("SaveActionButton: firma assente")
food = (base / "ui/foodchat/FoodChatScreen.kt").read_text()
if 'SaveActionButton("Salva")' not in food: fails.append("FoodChat: Salva non e' SaveActionButton")
if 'SaveActionButton("Salva valori")' not in food: fails.append("FoodChat: Salva valori non e' SaveActionButton")
if 'Text("Salva",' in food: fails.append("FoodChat: resta il testo-link Salva")
imp = (base / "ui/impostazioni/ImpostazioniScreen.kt").read_text()
for label in ["Salva obiettivi\"", "Salva profilo\"", "Salva obiettivi macro\"", "Salva chiave\""]:
    if f'SaveActionButton("{label}' not in imp: fails.append(f"Impostazioni: {label} non e' SaveActionButton")
    if f'Text("{label}' in imp: fails.append(f"Impostazioni: resta il testo-link {label}")
notif = (base / "ui/notifiche/NotificheScreen.kt").read_text()
if 'SaveActionButton("Salva orari silenziosi")' not in notif: fails.append("Notifiche: Salva orari non e' SaveActionButton")
if 'Text("Salva orari silenziosi"' in notif: fails.append("Notifiche: resta il testo-link")
for f in fails: print("FAIL:", f)
sys.exit(1 if fails else 0)
