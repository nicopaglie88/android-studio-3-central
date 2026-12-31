#!/usr/bin/env python3
"""L6 · Scrittore CI del manifesto (R10).

Pubblica la riga di manifesto della build appena prodotta sull'op
`manifest_publish` del canale e la VERIFICA rileggendo la vista.

Uso (dalla CI, dopo la creazione della release):
    publish-manifest.py --apk app-debug.apk --package it.yoghi.control \
        --display-name YOGHI --version-code 12 --version-name 0.12 \
        --url https://…/app-debug.apk --signer-cert-sha256 <64hex>

Ambiente:
    MANIFEST_PUBLISH_TOKEN  credenziale dedicata CI (GitHub Secret; mai in repo)
    MANIFEST_PUBLISH_URL    base del Worker (default: evo-canale)

Lo sha256 si calcola QUI sul file APK: mai un valore passato a mano.
Uscita diversa da zero su qualunque scarto: la CI diventa rossa, mai un
manifesto scritto a metà in silenzio.
"""
import argparse, hashlib, json, os, sys, urllib.request, urllib.error

DEFAULT_BASE = "https://evo-canale.nicopaglie.workers.dev"


def http(method, url, token, payload=None):
    req = urllib.request.Request(url, method=method)
    req.add_header("x-manifest-key", token)
    # User-Agent dichiarato: la richiesta CI senza UA viene fermata al
    # bordo Cloudflare (403 error 1010, run 52932061623 del 2026-12-31).
    req.add_header("User-Agent", "yoghi-ci-publish-manifest/1.0")
    data = None
    if payload is not None:
        data = json.dumps(payload).encode()
        req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, data=data, timeout=60) as r:
            body = r.read().decode()
            return r.status, json.loads(body) if body else {}
    except urllib.error.HTTPError as e:
        body = e.read().decode(errors="replace")
        try:
            return e.code, json.loads(body)
        except Exception:
            return e.code, {"error": body[:200]}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--apk", required=True)
    ap.add_argument("--package", required=True)
    ap.add_argument("--display-name", required=True)
    ap.add_argument("--version-code", required=True, type=int)
    ap.add_argument("--version-name", required=True)
    ap.add_argument("--url", required=True)
    ap.add_argument("--signer-cert-sha256", required=True)
    args = ap.parse_args()

    token = os.environ.get("MANIFEST_PUBLISH_TOKEN", "").strip()
    if not token:
        print("STOP: MANIFEST_PUBLISH_TOKEN assente")
        return 1
    base = os.environ.get("MANIFEST_PUBLISH_URL", DEFAULT_BASE).rstrip("/")

    with open(args.apk, "rb") as f:
        sha = hashlib.sha256(f.read()).hexdigest()

    payload = {
        "type": "manifest_publish",
        "package": args.package,
        "display_name": args.display_name,
        "signer_cert_sha256": args.signer_cert_sha256.lower(),
        "version_code": args.version_code,
        "version_name": args.version_name,
        "url": args.url,
        "sha256": sha,
        "release_kind": "official",
        "lifecycle_state": "published",
    }
    status, resp = http("POST", base + "/", token, payload)
    if status != 200 or not resp.get("ok"):
        print(f"STOP: pubblicazione rifiutata HTTP {status}: {resp}")
        return 1
    print("pubblicata:", resp.get("manifest_row"))

    status, vista = http("GET", base + "/aggiornamenti", token)
    if status != 200:
        print(f"STOP: rilettura vista HTTP {status}")
        return 1
    apps = vista.get("apps") or vista.get("manifesto", {}).get("apps") or []
    voce = next((a for a in apps if a.get("package") == args.package or a.get("packageName") == args.package), None)
    if voce is None:
        print("STOP: app assente dalla vista dopo la pubblicazione")
        return 1
    latest = voce.get("latest") or {}
    vc_visto = latest.get("version_code", latest.get("versionCode"))
    sha_vista = (latest.get("sha256") or "").lower()
    if vc_visto != args.version_code or sha_vista != sha:
        print(f"STOP: vista non allineata — atteso vc {args.version_code} sha {sha}, visto vc {vc_visto} sha {sha_vista}")
        return 1
    print(f"VERIFICA OK: vista latest = vc {vc_visto}, sha coincidente")
    return 0


if __name__ == "__main__":
    sys.exit(main())
