#!/usr/bin/env python3
"""Guardia sorgente lotto 981 (E121, scheda n. 37 lato app): la lettura
session_matches esiste (SessionMatchLogic + fetchMatches nel client
gemello), la vista Rilevamenti passa le righe server al costruttore e
usa verdictTextFor, il ViewModel applica solo righe lette
(applyServerMatches), MainActivity cabela fetchMatches nel giro di
avvio; TABLES_IN_ORDER del canale workout NON contiene session_matches
(la tabella non entra nel giro di sync conteggi)."""
import pathlib, sys

root = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
logic = (root / "data/sync/SessionMatchLogic.kt").read_text()
client = (root / "data/sync/ManualSessionSyncHttpClient.kt").read_text()
view_logic = (root / "ui/sessioni/SessionsViewLogic.kt").read_text()
vm = (root / "ui/sessioni/ManualSessionViewModel.kt").read_text()
main = (root / "MainActivity.kt").read_text()
sync = (root / "data/sync/WorkoutSyncLogic.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check('const val TABLE: String = "session_matches"' in logic, "TABLE session_matches assente")
check("fun parseMatches" in logic and "fun forSession" in logic, "parse/forSession assenti")
check("fun verdictTextFor" in logic and "serverVerdictText" in logic, "testo server assente")
check("fun fetchMatches(): SessionMatchPullResult" in client, "fetchMatches assente nel client")
check("serverMatches: List<it.evoluzione.evo4.data.sync.SessionMatch>" in view_logic,
      "buildSessionsView non accetta serverMatches")
check("SessionMatchLogic.verdictTextFor(m, serverMatches)" in view_logic,
      "la vista non usa verdictTextFor")
check("fun applyServerMatches" in vm, "applyServerMatches assente nel ViewModel")
check("manualClient.fetchMatches()" in main, "MainActivity non cabela fetchMatches")
check("SessionMatchPullOutcome.FETCHED" in main, "MainActivity non condiziona a FETCHED")
check('"session_matches"' not in sync, "session_matches non deve entrare in WorkoutSyncLogic/TABLES_IN_ORDER")
print("SessionMatch981Check.py OK: lettura session_matches cablata (logica, client, VM, vista, MainActivity)")
