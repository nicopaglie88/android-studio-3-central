#!/usr/bin/env python3
"""Lotto 839 (E79): guardia sorgente del cablaggio «Collega chat pasti» —
EvoluzioneViewModel ha il caller di delega e la funzione collegaChatPasti
con guardia anti-doppio tocco; lo stato porta testo/running dedicati;
EvoluzioneScreen ha il tasto; MainActivity cabla il client con JWT
corrente + token di sessione salvato; il rinnovo parte a ogni login
riuscito (hook Account) e gira fuori dal thread principale in
AccountAuthWiring."""
import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
base = root / "app/src/main/java/it/evoluzione/evo4"
vm = (base / "ui/evoluzione/EvoluzioneViewModel.kt").read_text()
logic = (base / "ui/evoluzione/EvoluzioneLogic.kt").read_text()
screen = (base / "ui/evoluzione/EvoluzioneScreen.kt").read_text()
ma = (base / "MainActivity.kt").read_text()
accvm = (base / "ui/account/AccountViewModel.kt").read_text()
wiring = (base / "AccountAuthWiring.kt").read_text()
fails = []
def need(cond, msg):
    if not cond: fails.append(msg)
need("mealDelegateCaller" in vm, "parametro mealDelegateCaller assente nel ViewModel Evoluzione")
need("fun collegaChatPasti()" in vm, "funzione collegaChatPasti assente nel ViewModel Evoluzione")
need("mealDelegateRunning" in vm, "guardia anti-doppio tocco delega assente nel ViewModel")
need("MealDelegateLogic.statusText" in vm, "il testo di esito deve venire da MealDelegateLogic")
need("mealDelegateText" in logic and "mealDelegateRunning" in logic, "campi stato delega assenti in EvoluzioneUiState")
need("onCollegaChatPasti" not in screen, "tasto Collega chat pasti deve stare FUORI da EvoluzioneScreen (E128, lotto 1001)")
need("mealDelegateCaller" in ma, "MainActivity deve cablare mealDelegateCaller")
need("MealDelegateHttpClient" in ma, "MainActivity deve costruire MealDelegateHttpClient")
need("onCollegaChatPasti" not in ma, "MainActivity non deve piu' passare onCollegaChatPasti alla Screen (E128, lotto 1001)")
need("onSignInSuccess" in accvm, "hook di rinnovo delega a login assente in AccountViewModel")
need("MealDelegateHttpClient" in wiring, "AccountAuthWiring deve rinnovare la delega a login")
need("thread" in wiring, "il rinnovo delega deve girare fuori dal thread principale")
if fails:
    print("FAIL:", *fails, sep="\n- "); sys.exit(1)
print("MealDelegate839Check.py OK: caller delega cablato, tasto fuori da Evoluzione (E128), rinnovo a login in AccountAuthWiring")
