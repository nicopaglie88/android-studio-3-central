"""One fixed EVOLUZIONE capability for Staffetta. No network or subprocess."""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import re
from pathlib import Path
import zipfile

JOB = ("EVOLUZIONE", "EVO2-104-SYNC-ROOT-CAUSE", 3)
PIN = "d5c5cb6ff1a48145b54f0e9a61454b7b4c00a464081d1a53a07e8dd0d4c7a710"
MAX_ARCHIVE = 512_000
MAX_MEMBER = 150_000
GRADLE = "android/app/build.gradle.kts"
MAIN = "android/app/src/main/java/it/evoluzione/app/MainActivity.kt"
HEALTH = "android/app/src/main/java/it/evoluzione/app/HealthReader.kt"
QA = "android/app/src/qa/assets/pwa/app.js"
PWA = "pwa/app.js"


def sha(b: bytes) -> str:
    return hashlib.sha256(b).hexdigest()


def encode(v: object) -> bytes:
    return (json.dumps(v, ensure_ascii=False, sort_keys=True, indent=2) + "\n").encode()


def inspect(base: Path, job: tuple, attempt: str) -> dict:
    if job != JOB:
        raise ValueError("Incarico non autorizzato per questo adattatore")
    if not re.fullmatch(r"[a-zA-Z0-9._:-]{1,120}", attempt):
        raise ValueError("Identità dell'esecuzione non valida")
    if base.is_symlink() or base.stat().st_size > MAX_ARCHIVE:
        raise ValueError("Archivio fuori perimetro")
    with base.open("rb") as f:
        archive = f.read(MAX_ARCHIVE + 1)
    if len(archive) > MAX_ARCHIVE or sha(archive) != PIN:
        raise ValueError("Archive SHA-256 not accepted")
    files = {}
    with zipfile.ZipFile(io.BytesIO(archive)) as z:
        names = z.namelist()
        for name in (GRADLE, MAIN, HEALTH, QA, PWA):
            if names.count(name) != 1 or z.getinfo(name).file_size > MAX_MEMBER:
                raise ValueError("File richiesto assente, doppio o oltre limite")
            files[name] = z.read(name)

    txt = {i: v.decode("utf-8") for i, v in files.items()}

    def anchor(name: str, pattern: str) -> dict:
        for i, line in enumerate(txt[name].splitlines(), 1):
            if pattern in line:
                return {"file": name, "line": i}
        raise ValueError(f"Contratto di lettura non soddisfatto: {name}")

    gradle = [anchor(GRADLE, pattern) for pattern in (
        'applicationId = "it.evoluzione.app.evo2"', 'versionCode = 104', 'versionName = "0.1.2"')]
    loading = anchor(MAIN, 'web.loadUrl(if (BuildConfig.OFFLINE_QA)')
    resume = txt[MAIN].split('override fun onResume() {', 1)[1].split('private fun postWorkoutSummary', 1)[0]
    if 'postWorkoutSummary(web)' not in resume or 'HealthReader' in resume:
        raise ValueError("Firma della gestione onResume diversa da quella attesa")
    health = [anchor(MAIN, '.put("valuesRead", valuesRead)'), anchor(HEALTH, 'row.put("sources", JSONArray(apps))')]
    qa = [anchor(QA, 'const healthOk=window.EvoluzioneHealth&&results[1]?.status==="fulfilled"'),
          anchor(QA, 'if(zeppOk&&healthOk)toast("I dati sono aggiornati")'),
          anchor(QA, 'return {skipped:true,throttled:true}')]
    cases = []
    # Truth-table reconstruction of the checked source, not Android execution.
    for title, zepp_items, hc_items, throttled in (
            ("niente di nuovo", 0, 0, False),
            ("Health Connect rinviato", 0, 0, True),
            ("Zepp nuovo, Health Connect vuoto", 1, 0, False),
            ("Health Connect nuovo, Zepp vuoto", 0, 1, False),
            ("entrambe le fonti con nuovi dati", 1, 1, False)):
        zepp_response = {"ok": True, "upserted": zepp_items}
        health_response = {"skipped": True, "throttled": True} if throttled else {"inserted": hc_items}
        both_promises_fulfilled = True
        actual = zepp_response["ok"] and both_promises_fulfilled
        expected = zepp_items > 0 and not throttled and health_response.get("inserted", 0) > 0
        cases.append({"case": title, "global_freshness_qa_model": actual, "both_sources_with_new_data": expected})
    return {
        "schema": "staffetta.ev104.sync-diagnosis.v1",
        "project": JOB[0], "task": JOB[1], "revision": JOB[2], "attempt": attempt,
        "scope": "exact_source_offline_diagnosis_not_device_acceptance",
        "source_sha256": PIN, "source_files": {i: sha(v) for i, v in sorted(files.items())},
        "build": {"package": "it.evoluzione.app.evo2", "version": "0.1.2", "code": 104, "evidence": gradle},
        "findings": [
            {"id": "qa-global-toast", "classification": "source_condition_reproduced_with_synthetic_model",
             "evidence": qa, "cases": cases,
             "summary": "Nel WebView offline il messaggio globale dipende dal successo delle chiamate, non dal fatto che i dati siano nuovi."},
            {"id": "native-resume-hook", "classification": "source_observation",
             "evidence": [anchor(MAIN, 'override fun onResume() {'), anchor(MAIN, 'postWorkoutSummary(web)'), *health],
             "summary": "Il callback nativo onResume pubblica il riepilogo Allenamenti; non invoca direttamente HealthReader. Il bridge sync restituisce il conteggio dei valori e gli aggregati possono indicare la fonte."},
            {"id": "qa-vs-live-webview", "classification": "requires_android_or_deployed_asset_evidence",
             "evidence": [loading], "same_qa_and_pwa_bytes": files[QA] == files[PWA],
             "summary": "Android live carica un URL, il laboratorio carica l’asset locale. Il ramo del toast riprodotto nell’asset QA non prova quale JavaScript fosse in esecuzione sul telefono."}
        ],
        "not_claimed": ["correction", "real_account_test", "android_emulator_test", "new_apk", "H24_live_dispatch"]
    }


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("verb", choices=["run", "verify"])
    p.add_argument("--source", type=Path, required=True)
    p.add_argument("--result", type=Path, required=True)
    p.add_argument("--project", required=True)
    p.add_argument("--task", required=True)
    p.add_argument("--revision", type=int, required=True)
    p.add_argument("--attempt", required=True)
    a = p.parse_args()
    expected = encode(inspect(a.source, (a.project, a.task, a.revision), a.attempt))
    if a.verb == "run":
        # No overwrite: uncertain attempts must reconcile by reading, not retrying blindly.
        with a.result.open("xb") as f:
            f.write(expected)
    else:
        if a.result.is_symlink() or a.result.stat().st_size != len(expected) or a.result.read_bytes() != expected:
            raise SystemExit("Product bytes do not match")
    print(f"{a.verb.upper()}_PASS SHA256={sha(expected)} bytes={len(expected)}")


if __name__ == "__main__":
    main()
