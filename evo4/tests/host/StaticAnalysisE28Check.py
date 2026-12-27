#!/usr/bin/env python3
"""Lotto 708 (E28, metodo J): verifica host dei prerequisiti di analisi
statica. Controlla che:
- config/detekt/detekt.yml sia YAML valido, dichiari maxIssues 0 e attivi
  SOLO ruleset a basso rumore (complexity, exceptions, style limitato a
  codice morto, potential-bugs spento sulle regole non dichiarate);
- app/build.gradle contenga il blocco lint con abortOnError e i report,
  NON agganci lint a assembleDebug in questo lotto e NON referenzi una
  baseline inesistente (stato onesto dichiarato in FRONTI E28);
- il plugin detekt NON sia applicato (decisione di compatibilita'
  registrata: 1.23.8 vs Kotlin 2.2.21/AGP 9.1.1; 2.0 alpha);
- nessuna baseline finta esista nel repo (lint-baseline.xml /
  detekt-baseline.xml assenti finche' non generati da un run reale).
"""
import pathlib
import sys

import yaml

ROOT = pathlib.Path(__file__).resolve().parents[2]
failures = []


def check(cond, msg):
    if not cond:
        failures.append(msg)


cfg = yaml.safe_load((ROOT / "config/detekt/detekt.yml").read_text())
check(isinstance(cfg, dict), "detekt.yml non e' una mappa YAML")
check(cfg.get("build", {}).get("maxIssues") == 0, "detekt.yml: maxIssues deve essere 0")
allowed_rulesets = {"build", "complexity", "exceptions", "style", "potential-bugs"}
check(set(cfg.keys()) <= allowed_rulesets, f"detekt.yml: ruleset fuori dal perimetro a basso rumore: {set(cfg.keys()) - allowed_rulesets}")
complexity = cfg.get("complexity", {})
for rule in ("ComplexMethod", "LongMethod", "LongParameterList"):
    check(complexity.get(rule, {}).get("active") is True, f"detekt.yml: {rule} deve essere attiva")
exceptions = cfg.get("exceptions", {})
check(exceptions.get("TooGenericExceptionCaught", {}).get("active") is True, "detekt.yml: TooGenericExceptionCaught deve essere attiva")
style = cfg.get("style", {})
check(style.get("UnusedPrivateMember", {}).get("active") is True, "detekt.yml: UnusedPrivateMember deve essere attiva")
check(style.get("UnusedImports", {}).get("active") is not True, "detekt.yml: UnusedImports deve restare spenta (rumore)")

gradle = (ROOT / "app/build.gradle").read_text()
check("lint {" in gradle, "build.gradle: blocco lint assente")
check("abortOnError true" in gradle, "build.gradle: lint abortOnError assente")
check("xmlReport true" in gradle, "build.gradle: lint xmlReport assente")
check("textOutput" not in gradle, "build.gradle: lint textOutput presente (regressione CI 954/955, lotto 715: AGP 9 non accetta la stringa stdout in valutazione)")
check("baseline file(" not in gradle and "baseline =" not in gradle, "build.gradle: NON deve referenziare una baseline inesistente in questo lotto")
check("detekt" not in gradle.split("plugins {")[1].split("}")[0], "build.gradle: plugin detekt non deve essere applicato in questo lotto")
check(not (ROOT / "app/lint-baseline.xml").exists(), "lint-baseline.xml finta presente: le baseline si generano da un run reale")
check(not (ROOT / "app/detekt-baseline.xml").exists(), "detekt-baseline.xml finta presente: le baseline si generano da un run reale")

if failures:
    for f in failures:
        print("FAIL:", f)
    sys.exit(1)
print("STATIC-ANALYSIS-E28-OK (config detekt a basso rumore + lint configurato; baseline e aggancio dichiarati in FRONTI E28)")
