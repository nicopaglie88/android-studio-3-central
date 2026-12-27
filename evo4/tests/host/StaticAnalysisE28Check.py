#!/usr/bin/env python3
"""E28 (metodo J, SPEC-08): verifica host del cablaggio di analisi statica.

Stato atteso dopo il lotto 733 (assegnazione E28 del 2026-12-27 16:08):
- config/detekt/detekt.yml valido, maxIssues 0, solo ruleset a basso
  rumore (come dal lotto 708);
- app/build.gradle: plugin detekt 1.23.8 applicato; blocco detekt con
  config dalla radice e baseline in config/detekt/detekt-baseline.xml
  (percorso atteso dal job CI static-analysis-baseline); blocco lint
  con abortOnError, report e baseline file('lint-baseline.xml');
  aggancio di detekt/lintDebug a assembleDebug/verifyRoborazziDebug
  presente e CONDIZIONATO all'esistenza delle baseline;
- nessuna baseline finta nel repo: le baseline le genera il job CI
  dedicato e si committano in un lotto separato e dichiarato;
- regressione lotto 715: mai 'textOutput' nel blocco lint (AGP 9).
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
plugins_block = gradle.split("plugins {")[1].split("}")[0]
check("io.gitlab.arturbosch.detekt" in plugins_block, "build.gradle: plugin detekt assente dal blocco plugins")
check("1.23.8" in plugins_block, "build.gradle: versione detekt 1.23.8 non dichiarata nel blocco plugins")
check("detekt {" in gradle, "build.gradle: blocco detekt assente")
check('config.setFrom(files("$rootDir/config/detekt/detekt.yml"))' in gradle, "build.gradle: detekt config non punta a config/detekt/detekt.yml dalla radice")
check('baseline = file("$rootDir/config/detekt/detekt-baseline.xml")' in gradle, "build.gradle: baseline detekt non dichiarata in config/detekt/detekt-baseline.xml")
check("lint {" in gradle, "build.gradle: blocco lint assente")
check("abortOnError true" in gradle, "build.gradle: lint abortOnError assente")
check("xmlReport true" in gradle, "build.gradle: lint xmlReport assente")
check("baseline file('lint-baseline.xml')" in gradle, "build.gradle: baseline lint non dichiarata (app/lint-baseline.xml)")
check("textOutput" not in gradle, "build.gradle: lint textOutput presente (regressione CI 954/955, lotto 715: AGP 9 non accetta la stringa stdout in valutazione)")
check("verifyRoborazziDebug" in gradle and "assembleDebug" in gradle, "build.gradle: aggancio ai task CI (assembleDebug/verifyRoborazziDebug) assente")
check("detektBaselinePresente" in gradle and "lintBaselinePresente" in gradle, "build.gradle: aggancio non condizionato all'esistenza delle baseline")
check("dependsOn tasks.named('detekt')" in gradle, "build.gradle: dipendenza dal task detekt assente")
check("dependsOn tasks.named('lintDebug')" in gradle, "build.gradle: dipendenza dal task lintDebug assente")
check((ROOT / "app/lint-baseline.xml").exists(), "lint-baseline.xml assente: e' stata committata col lotto 745 dall'artifact CI 976 e deve restare")
check((ROOT / "config/detekt/detekt-baseline.xml").exists(), "detekt-baseline.xml assente: e' stata committata col lotto 751 dall'artifact CI 987 e deve restare")
baseline_detekt = (ROOT / "config/detekt/detekt-baseline.xml").read_text()
check("LongMethod:SecondaryScreensSection.kt$@Composable fun SecondaryScreensSection(" in baseline_detekt, "detekt-baseline: voce LongMethod di SecondaryScreensSection non ri-ancorata al file estratto (lotto 758: la CI 993/994 falliva perche' la voce era ancora sotto MainActivity.kt)")
check("LongParameterList:SecondaryScreensSection.kt$(id: String, hcGranularityViewModel" in baseline_detekt, "detekt-baseline: voce LongParameterList di SecondaryScreensSection non ri-ancorata al file estratto (lotto 758)")
check("MainActivity.kt$MainActivity$@Composable private fun SecondaryScreensSection" not in baseline_detekt, "detekt-baseline: voce stantia LongMethod SecondaryScreensSection sotto MainActivity (lotto 758)")
check("LongParameterList:MainActivity.kt$MainActivity$(id: String, hcGranularityViewModel" not in baseline_detekt, "detekt-baseline: voce stantia LongParameterList SecondaryScreensSection sotto MainActivity (lotto 758)")

lpl = complexity.get("LongParameterList", {})
check("ignoreDefaultParameters" in lpl, "detekt.yml: LongParameterList deve usare ignoreDefaultParameters (nome valido detekt 1.23.8)")
check("ignoreDefault" not in lpl, "detekt.yml: LongParameterList.ignoreDefault non esiste in detekt 1.23.8 (CI 983: detektBaseline FAILED per config invalida, nessuna baseline prodotta)")

if failures:
    for f in failures:
        print("FAIL:", f)
    sys.exit(1)
print("STATIC-ANALYSIS-E28-OK (detekt 1.23.8 cablato + lint con baseline dichiarata; aggancio attivo a baseline committate; baseline detekt+lint committate dai run CI 976/987)")
