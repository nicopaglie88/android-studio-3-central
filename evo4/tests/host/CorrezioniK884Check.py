#!/usr/bin/env python3
"""Lotto 884 — guardia sorgente correzioni K (883 + T6-29)."""
import pathlib, sys
B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
def read(p): return (B / p).read_text(encoding="utf-8")
fails = []
def chk(cond, msg):
    if not cond: fails.append(msg)

logic = read("ui/allenamento/AllenamentoLogic.kt")
chk("cardioDoneToday" in logic and "cardioDayRows" in logic and "camminataDayRows" in logic, "logica 883 assente")
chk("cardio_training_min" in logic or "dati Health" in logic, "fonte Health non dichiarata in logica")
vm = read("ui/allenamento/AllenamentoViewModel.kt")
chk("repository.snapshot" in vm and "todayCardioMin = snap.cardioTrainingMin" in vm and "todaySteps = snap.steps" in vm, "ViewModel non cabla lo snapshot Health")
scr = read("ui/allenamento/AllenamentoScreen.kt")
chk("cardioDayLines(state.todayCardioMin, todayCardioRow)" in scr and "camminataDayRows(state.todaySteps)" in scr, "Screen non usa le righe Health")
chk("fatto oggi" in scr, "Screen senza fatto-oggi Health")
chk("Avvia una nuova sessione" in scr, "avvio secondario assente")
dia = read("ui/diario/DiarioLogic.kt")
chk("Apre la chat ChatGPT, fuori dall'app" in dia, "testo K8 onesto assente")
# Fratelli metodo K: il vecchio sottotitolo falso assente da TUTTO il sorgente app.
for p in B.rglob("*.kt"):
    t = p.read_text(encoding="utf-8", errors="ignore")
    if "qui dentro, senza uscire" in t:
        fails.append(f"vecchio testo K8 ancora in {p}")
if fails:
    print("CorrezioniK884Check FAIL:"); [print(" -", f) for f in fails]; sys.exit(1)
print("CorrezioniK884Check OK: cablaggio Health 883 + testo K8 onesto, nessun fratello")
