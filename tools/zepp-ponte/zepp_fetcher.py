#!/usr/bin/env python3
"""Fetcher Zepp -> Neon: il ponte nuovo (un solo anello, sotto il nostro controllo).

Sostituisce il ponte EVO 2.0 a 3 anelli (PWA -> zepp-bia-refresh -> Apps Script
-> zepp-bia-ingest -> Supabase). Stesso schema del fetcher Google Health:
lettura lato server, grezzo conservato, giro registrato, credenziale in custodia.

Flusso di un giro:
  1. Legge user_id e apptoken da un file mode 600 (mai in chat/log/codice).
     L'apptoken e' quello ottenuto col login programmatico del 2026-12-24
     (zepp_login_try.py) e salvato in credentials.json: e' la sorgente
     allineata del ponte. (La custodia del connettore custom.zepp contiene
     un valore morto catturato dal portale privacy — 401 provato il
     2026-12-24 — e resta solo via di riserva documentata.)
     Se user_id o apptoken mancano: stop pulito (exit 2).
  2. GET https://{host}/users/{user_id}/members/{member}/weightRecords
     con header `apptoken` letto dal file; host primario
     api-mifit.zepp.com, fallback UE api-mifit-de2.zepp.com su 403 o
     risposta vuota; paginazione via `next`.
  3. Conserva ogni record grezzo in evoluzione.zepp_weight_raw (Neon).
  4. Trasforma le pesate nelle 5 righe BIA con la semantica di `zepp-bia-ingest`
     PORTATA PARI PARI dal codice recuperato (vedi ALLOWED e note sotto).
  5. Scrive in evoluzione.daily_values su Neon (progetto evo-sonda) via
     API SQL HTTPS, con protezione delle righe di altra fonte e upsert
     su (parameter_id, record_date).
  6. Registra il giro in evoluzione.ingestion_log (esito + conteggi) e
     aggiorna lo stato del token (token_state.json) per la sorveglianza
     della scadenza (~30 giorni).

Semantica ingest portata pari pari (codice zepp-bia-ingest v3, letto il 2026-12-24):
  - Solo 5 codici, unita' esatta e intervalli inclusivi (tabella ALLOWED).
  - Valori arrotondati a 2 decimali (Math.round(v*100)/100).
  - Righe non valide scartate in silenzio (qui: contate e motivate nel log).
  - Deduplica per (codice, giorno): vince la pesata con measured_at maggiore.
  - Parametri risolti da evoluzione.parameters solo se is_active; se un codice
    presente non e' attivo -> NESSUNA scrittura (era l'errore 409).
  - Protezione: una riga esistente con source != 'zepp_scale' non viene
    toccata (contata come skippedProtected).
  - confidence: 0.85 per muscle_mass_calc_kg, 0.90 per gli altri.
  - source_reference storica: "Zepp scale · member {member} · {generatedTime}".
  - Il peso (weight_kg) NON veniva scritto dal ponte: arrivava da Health
    Connect. Anche qui non lo scriviamo; serve solo per il calcolo muscolo.

Mapping dal summary di weightRecords (formato documentato dai client pubblici):
  muscle_percent      <- summary.muscleRate        (percentuale, 1 decimale)
  water_percent       <- summary.bodyWaterRate     (percentuale)
  visceral_fat        <- summary.visceralFat       (indice)
  bone_mass_kg        <- summary.boneMass          (kg)
  fat_percent         <- summary.fatRate           (percentuale; dal 2026-12-25,
                         prima arrivava da Health Connect, fermo al 15/12)
  bmr_kcal            <- summary.metabolism        (kcal; dal 2026-12-25,
                         prima da Health Connect, fermo al 18/12)
  skeletal_muscle_kg  <- summary.skeletalMuscle    (kg; dal 2026-12-27, quadro B)
  muscle_mass_calc_kg <- peso x muscleRate / 100   (calcolato, come in EVO 2.0)

Filtro pesate senza BIA (2026-12-27, quadro B.2): le percentuali
fat/muscle/water hanno min 1 (non piu' 0 inclusivo): una pesata
con BIA fallita riporta tutti i campi a 0,0 e lo 0% non e' un
valore fisiologico reale; il 24/12 (e il 10/12) erano entrati
in daily_values fat/muscle/water = 0. Gli altri codici
escludevano gia' lo 0 coi loro minimi (osso 0,3, viscerale 1,
bmr 500, muscolo calcolato 5).
  measured_at         <- generatedTime (unix, UTC)
  record_date         <- data di generatedTime in Europe/Rome (verificato
                         sulle 18 pesate storiche dal dry-run)

Uso:
  python3 zepp_fetcher.py             # giro completo
  python3 zepp_fetcher.py --dry-run   # legge e trasforma, NESSUNA scrittura
  python3 zepp_fetcher.py --status    # stato token + ultimo giro (JSON)
  python3 zepp_fetcher.py --writetest # prova il percorso di scrittura Neon
                                      # (1 riga raw TEST + 1 riga log TEST)
Exit code: 0 ok · 1 errore di giro · 2 credenziali mancanti/incomplete ·
           3 (solo --status) token in scadenza · 4 (solo --status) scaduto/assente
"""

import argparse
import http.client
import json
import math
import os
import sys
import time
import urllib.request
import urllib.error
import urllib.parse
from datetime import datetime, timezone, timedelta
from zoneinfo import ZoneInfo

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
PROBE_DIR = os.path.dirname(SCRIPT_DIR)
DEFAULT_CRED = os.path.join(PROBE_DIR, "credentials.json")
NEON_CRED = os.path.expanduser("~/.config/muse-neon/credentials")
STATE_FILE = os.path.join(SCRIPT_DIR, "token_state.json")
HOST_PRIMARY = "api-mifit.zepp.com"
HOST_FALLBACK = "api-mifit-de2.zepp.com"
TIMEOUT_S = 30
MAX_PAGES = 10
TOKEN_TTL_DAYS = 30
ROME = ZoneInfo("Europe/Rome")
SOURCE = "zepp_scale"
FETCHER_REF = "zepp-fetcher v1 · neon"

# --- Semantica zepp-bia-ingest, pari pari -----------------------------------
ALLOWED = {
    "muscle_percent":      {"unit": "%",      "min": 1,   "max": 100},
    "muscle_mass_calc_kg": {"unit": "kg",     "min": 5,   "max": 120},
    "water_percent":       {"unit": "%",      "min": 1,   "max": 100},
    "visceral_fat":        {"unit": "indice", "min": 1,   "max": 60},
    "bone_mass_kg":        {"unit": "kg",     "min": 0.3, "max": 12},
    # Aggiunti 2026-12-25: in EVO 2.0 arrivavano da Health Connect, ma la
    # rotta HC per questi due si e' fermata (fat_percent fermo al 15/12,
    # bmr_kcal al 18/12) mentre il grezzo Zepp li porta completi: il ponte
    # li scrive lui, con la stessa protezione per fonte (le righe HC
    # esistenti per un giorno non vengono toccate).
    "fat_percent":         {"unit": "%",      "min": 1,   "max": 100},
    "bmr_kcal":            {"unit": "kcal",   "min": 500, "max": 5000},
    # skeletal_muscle_kg (2026-12-27, quadro B): il grezzo Huami lo
    # porta (summary.skeletalMuscle, kg) ma il ponte non lo
    # scriveva; il parametro esiste in evoluzione.parameters e
    # l'app lo attende come ripiego. Intervallo come il muscolo
    # calcolato: esclude anche lo 0 delle pesate senza BIA.
    "skeletal_muscle_kg":  {"unit": "kg",     "min": 5,   "max": 120},
}
CONFIDENCE = {"muscle_mass_calc_kg": 0.85}
CONFIDENCE_DEFAULT = 0.90
DEFAULT_SOURCE_REFERENCE = "Zepp scale · account holder"  # default dell'ingest


def round2(v):
    """Math.round(v*100)/100 del JS, per valori positivi."""
    return math.floor(v * 100 + 0.5) / 100


# --- Credenziali --------------------------------------------------------------
def load_credentials(path):
    """Restituisce (credenziali, None) oppure (None, messaggio di stop pulito)."""
    if not os.path.exists(path):
        return None, (f"MANCA il file credenziali: {path}\n"
                      "Servono user_id e apptoken (da login programmatico, "
                      "vedi zepp_login_try.py). Vedi PIANO-PROVA.md.")
    mode = oct(os.stat(path).st_mode)[-3:]
    if mode != "600":
        return None, (f"Il file credenziali {path} ha permessi {mode}, attesi 600. "
                      "Nessuna lettura eseguita.")
    try:
        with open(path, "r", encoding="utf-8") as f:
            cred = json.load(f)
    except (json.JSONDecodeError, OSError) as e:
        return None, f"File credenziali illeggibile ({e}). Nessuna lettura eseguita."
    # Sorgente allineata (2026-12-24): l'apptoken sta nel file, ottenuto col
    # login programmatico. La custodia del connettore custom.zepp contiene un
    # valore morto (401 provato) e NON viene piu' usata dal fetcher.
    missing = [k for k in ("user_id", "apptoken") if not cred.get(k)]
    if missing:
        return None, (f"MANCANO nel file credenziali: {', '.join(missing)}. "
                      "Vedi PIANO-PROVA.md, sezione «Cosa serve da Nicola».")
    return cred, None


# --- Stato token / sorveglianza scadenza --------------------------------------
def load_state():
    if os.path.exists(STATE_FILE):
        try:
            with open(STATE_FILE, "r", encoding="utf-8") as f:
                return json.load(f)
        except (json.JSONDecodeError, OSError):
            pass
    return {}


def save_state(state):
    tmp = STATE_FILE + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        json.dump(state, f, indent=1, ensure_ascii=False)
    os.chmod(tmp, 0o600)
    os.replace(tmp, STATE_FILE)


def refresh_token_state(cred_path, extra=None):
    """Unisce `extra` allo stato e lo salva. captured_at/expires_at_expected
    descrivono la cattura del token corrente (login programmatico del
    2026-12-24, token in credentials.json) e vengono impostati esplicitamente
    a ogni nuova cattura (extra)."""
    state = load_state()
    if extra:
        state.update(extra)
    save_state(state)
    return state


def token_status(state):
    """(livello, giorni_rimanenti) — livelli: ok / warning / critical / expired / unknown."""
    exp = state.get("expires_at_expected")
    if not exp:
        return "unknown", None
    days = (datetime.fromisoformat(exp) - datetime.now(timezone.utc)).total_seconds() / 86400
    if state.get("token_rejected_at"):
        return "expired", days
    if days < 0:
        return "expired", days
    if days <= 2:
        return "critical", days
    if days <= 7:
        return "warning", days
    return "ok", days


# --- Lettura Zepp ---------------------------------------------------------------
# Chiamate dirette con l'apptoken letto da credentials.json (custodia 600):
# il valore viene solo messo nell'header `apptoken`, mai stampato ne' loggato.
# (Prima del 2026-12-24 le chiamate passavano dal surrogato del connettore
# custom.zepp; quella custodia contiene un valore morto — 401 provato — e
# resta via di riserva documentata in STATO.md / CONNECTOR.md.)


class _NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        raise RuntimeError("redirect refused on authenticated request")


def zepp_get(host, path, params, apptoken):
    """GET autenticata con header apptoken. Ritorna (status, payload):
    payload e' il JSON decodificato se possibile, altrimenti il testo.
    status None = errore di rete (payload = messaggio)."""
    url = f"https://{host}{path}"
    if params:
        url += "?" + urllib.parse.urlencode(params)
    req = urllib.request.Request(url, method="GET")
    req.add_header("User-Agent", "zepp-fetcher/1.0")
    req.add_header("apptoken", apptoken)
    # Identita' web (dal 2026-12-25 il token vive nello slot webapp):
    # senza appPlatform il token web riceve HTTP 500, senza appname la
    # lista torna vuota (misurato upstream, PR #27 SmartScaleConnect).
    req.add_header("appPlatform", "web")
    req.add_header("appname", "com.xiaomi.hm.health")
    opener = urllib.request.build_opener(_NoRedirect())
    # Ritentativi sugli errori di trasporto (correzione 2026-12-28,
    # fronte prestazioni Aggiorna): http.client.IncompleteRead NON e'
    # un URLError/OSError e prima NON veniva intercettato da nessuna
    # except — risaliva e uccideva il processo (rc=1, richieste 53-55
    # marcate failed) senza nemmeno provare l'host di riserva. Ora e'
    # un errore di rete come gli altri: fino a 3 tentativi, poi il
    # chiamante applica la sua logica (host fallback / auth / stop).
    # Gli HTTPError restano verdetti del server: mai ritentati qui.
    last_err = None
    for attempt in range(3):
        if attempt:
            time.sleep(3)
        try:
            with opener.open(req, timeout=TIMEOUT_S) as resp:
                body = resp.read().decode("utf-8", "replace")
                try:
                    return resp.status, json.loads(body)
                except json.JSONDecodeError:
                    return resp.status, body
        except urllib.error.HTTPError as e:
            body = e.read().decode("utf-8", "replace")
            try:
                return e.code, json.loads(body)
            except json.JSONDecodeError:
                return e.code, body
        except (urllib.error.URLError, TimeoutError, OSError, RuntimeError,
                http.client.HTTPException) as e:
            last_err = e
    return None, f"ERRORE DI RETE: {last_err}"


def extract_items(payload):
    if isinstance(payload, list):
        return payload, None
    if isinstance(payload, dict):
        for key in ("items", "data", "result"):
            if isinstance(payload.get(key), list):
                return payload[key], payload.get("next")
        return [], payload.get("next")
    return [], None


WEB_DN = ("account.huami.com,api-user.huami.com,auth.huami.com,"
          "api-mifit.huami.com,api-open.huami.com")


def renew_app_token(cred, cred_path=None):
    """Rinnovo SENZA login (sistema stabile, provato sul campo 2026-12-25):
    GET account.zepp.com/v1/client/app_tokens con il login_token salvato
    (slot com.huami.webapp) -> nuovo app_token. Nessuna password, nessun
    passo 1, la sessione dell'app sul telefono non viene toccata.
    Aggiorna cred in memoria e, se cred_path e' dato, credentials.json.
    Ritorna True/False; mai stampa valori."""
    login_token = cred.get("login_token")
    if not login_token:
        return False
    url = "https://account.zepp.com/v1/client/app_tokens?" + urllib.parse.urlencode(
        {"app_name": "com.huami.webapp", "dn": WEB_DN, "login_token": login_token})
    req = urllib.request.Request(url, method="GET")
    req.add_header("User-Agent", "zepp-fetcher/1.0")
    try:
        with urllib.request.urlopen(req, timeout=TIMEOUT_S) as resp:
            payload = json.loads(resp.read().decode("utf-8", "replace"))
    except Exception:
        return False
    if not isinstance(payload, dict):
        return False
    info = payload.get("token_info") or payload
    new_token = info.get("app_token") or info.get("apptoken")
    if not new_token:
        return False
    cred["apptoken"] = new_token
    if cred_path:
        try:
            with open(cred_path) as f:
                saved = json.load(f)
            saved["apptoken"] = new_token
            with open(cred_path, "w") as f:
                json.dump(saved, f, indent=1)
        except Exception:
            pass
    return True


def fetch_all(cred, cred_path=None):
    """Come _fetch_all_once, ma al 401 prova PRIMA il rinnovo senza login
    dal login_token (una volta) e ripete la lettura: il login completo
    resta l'ultima risorsa, gestita da chi chiama (job/manuale)."""
    res = _fetch_all_once(cred)
    if not res.get("ok") and res.get("error") == "auth":
        if renew_app_token(cred, cred_path):
            res2 = _fetch_all_once(cred)
            res2["renewed_via_login_token"] = True
            return res2
    return res


def _fetch_all_once(cred):
    """Legge tutte le pagine di weightRecords. Ritorna dict con esito:
    {ok, records, host, pages, status} oppure {ok: False, error, status}."""
    user_id = str(cred["user_id"])
    member = str(cred.get("member") or "-1")
    hosts = [cred.get("host") or HOST_PRIMARY]
    if hosts[0] != HOST_FALLBACK:
        hosts.append(HOST_FALLBACK)
    last_err = None
    for hi, host in enumerate(hosts):
        records, pages, to_time, status = [], 0, None, None
        while pages < MAX_PAGES:
            params = {"limit": 200}
            if to_time:
                params["toTime"] = to_time
            status, payload = zepp_get(
                host, f"/users/{user_id}/members/{member}/weightRecords", params,
                cred["apptoken"])
            if status is None:
                last_err = {"error": "network", "detail": str(payload), "host": host}
                break
            if status == 401:
                return {"ok": False, "error": "auth", "status": 401, "host": host,
                        "detail": "apptoken rifiutato (401): scaduto o non valido"}
            if status != 200:
                last_err = {"error": f"http_{status}", "host": host,
                            "detail": str(payload)[:300]}
                break
            if not isinstance(payload, (dict, list)):
                last_err = {"error": "non_json", "host": host}
                break
            items, nxt = extract_items(payload)
            records.extend(items)
            pages += 1
            if not items or not nxt:
                break
            to_time = nxt
        else:
            items = []
        if records:
            return {"ok": True, "records": records, "host": host, "pages": pages}
        # Nessun record da questo host: se e' il primario, prova il fallback
        # (host regionale sbagliato = 403 o vuoto, da PIANO-PROVA).
        if hi == 0 and len(hosts) > 1:
            continue
        if last_err:
            return {"ok": False, **last_err}
        return {"ok": True, "records": [], "host": host, "pages": pages}
    return {"ok": False, **(last_err or {"error": "unknown"})}


# --- Trasformazione + validazione (port dell'ingest) ---------------------------
def record_time(rec):
    for key in ("generatedTime", "generated_time", "time", "timestamp", "dateTime"):
        v = rec.get(key)
        if isinstance(v, (int, float)) and v > 0:
            return int(v)
    return None


def transform_records(records, member="-1"):
    """weightRecords -> righe ingest. Ritorna (righe_dedup, scarti, conteggi).
    Ogni scarto e' (motivo, dettaglio) per il registro di validazione."""
    raw_rows, rejected = [], []
    for rec in records:
        ts = record_time(rec)
        summary = rec.get("summary") if isinstance(rec, dict) else None
        if ts is None or not isinstance(summary, dict):
            rejected.append(("record_senza_tempo_o_summary", str(rec)[:120]))
            continue
        measured = datetime.fromtimestamp(ts, tz=timezone.utc)
        record_date = measured.astimezone(ROME).date().isoformat()
        measured_iso = measured.isoformat().replace("+00:00", "Z")
        ref = f"Zepp scale · member {member} · {ts}"
        weight = summary.get("weight")
        muscle_pct = summary.get("muscleRate")
        candidates = [
            ("muscle_percent", muscle_pct, "%"),
            ("water_percent", summary.get("bodyWaterRate"), "%"),
            ("visceral_fat", summary.get("visceralFat"), "indice"),
            ("bone_mass_kg", summary.get("boneMass"), "kg"),
            ("fat_percent", summary.get("fatRate"), "%"),
            ("bmr_kcal", summary.get("metabolism"), "kcal"),
            ("skeletal_muscle_kg", summary.get("skeletalMuscle"), "kg"),
        ]
        if isinstance(weight, (int, float)) and isinstance(muscle_pct, (int, float)):
            candidates.append(("muscle_mass_calc_kg", weight * muscle_pct / 100.0, "kg"))
        else:
            rejected.append(("muscle_mass_calc_kg_non_calcolabile",
                             f"peso={weight!r} muscleRate={muscle_pct!r}"))
        for code, value, unit in candidates:
            rule = ALLOWED[code]
            if not isinstance(value, (int, float)) or isinstance(value, bool):
                rejected.append((f"{code}: valore assente o non numerico", repr(value)))
                continue
            v = float(value)
            if v < rule["min"] or v > rule["max"] or unit != rule["unit"]:
                rejected.append((f"{code}: fuori intervallo o unita'",
                                 f"{v} {unit} (atteso {rule['min']}..{rule['max']} {rule['unit']})"))
                continue
            raw_rows.append({
                "code": code,
                "record_date": record_date,
                "value_numeric": round2(v),
                "unit": rule["unit"],
                "measured_at": measured_iso,
                "source": SOURCE,
                "source_reference": ref,
            })
    # Deduplica per (codice, giorno): vince measured_at maggiore (come l'ingest).
    deduped = {}
    for r in raw_rows:
        key = (r["code"], r["record_date"])
        old = deduped.get(key)
        if old is None or r["measured_at"] > old["measured_at"]:
            deduped[key] = r
    return list(deduped.values()), rejected


# --- Neon (API SQL HTTPS; ritentativo solo su guasti di connessione) ------------
class Neon:
    def __init__(self, cred_path=NEON_CRED):
        cred = {}
        with open(cred_path, "r", encoding="utf-8") as f:
            for line in f.read().splitlines():
                if "=" in line:
                    k, v = line.split("=", 1)
                    cred[k.strip()] = v.strip()
        self.conn = cred["NEON_CONN"]  # mai stampata
        host = self.conn.split("@", 1)[1].split("/")[0]
        self.url = f"https://{host}/sql"

    def q(self, sql, params=None):
        """Singola query via API SQL HTTPS. Ritenta SOLO i guasti di
        connessione (l'endpoint chiude connessioni a intermittenza —
        osservato sul campo il 2026-12-24, anche a compute sveglio: senza
        ritentativo un giro da ~130 scritture idempotenti non chiude mai).
        Le risposte HTTP di errore (400/4xx/5xx) NON si ritentano: sono
        verdetti del server e risalgono subito. Scritture idempotenti
        (upsert su chiave), quindi il ritentativo e' sicuro."""
        body = json.dumps({"query": sql, "params": params or []}).encode()
        last = None
        # Cadute di connessione MISURATE il 2026-12-24: episodi di
        # RemoteDisconnected con tasso variabile (15% in calma, ~50% nelle
        # raffiche, serie di 8+ cadute di fila su minuti osservate); le query
        # sono giuste — appena l'episodio passa, la stessa chiamata riesce in
        # ~0,8 s. I backoff brevi NON bastano (giri morti con orizzonti da
        # 30 s, 2 min e 9 min sulla stessa SELECT corretta). Politica
        # PROVATA sul primo giro completo (2026-12-24): poche chiamate
        # (scritture in blocco, ~6 in tutto) e ritentativo a passo fisso
        # 45 s su orizzonte lungo (~22 min per chiamata) — il giro ha
        # chiuso cosi', con 6 cadute assorbite. Caso tipico: primo
        # tentativo, ~0,8 s. NOTA: il ritentativo e' at-least-once — se la
        # risposta si perde dopo l'esecuzione, la scrittura si ripete:
        # innocuo per gli upsert (raw, daily_values), puo' duplicare la
        # riga di ingestion_log (successo nel primo giro: 2 righe 'applied'
        # identiche — deduplicare in lettura).
        # Orizzonte ritentativi parametrizzabile (2026-12-28, fronte
        # prestazioni): il giro giornaliero non presidiato tiene la
        # politica lunga storica (default: 45 s x 29); il poller
        # «Aggiorna», dove un'attesa di 45 s a chiamata brucia minuti
        # percepiti da Nicola, passa ZEPP_Q_WAITS con passi brevi.
        # IncompleteRead aggiunto agli errori ritentati: e' un
        # HTTPException, non un OSError — prima risaliva e uccideva
        # il giro (richieste 53-55 del 2026-12-28).
        waits_env = os.environ.get("ZEPP_Q_WAITS", "")
        if waits_env:
            try:
                waits = tuple(float(x) for x in waits_env.split(",") if x.strip())
            except ValueError:
                waits = (0,) + (45,) * 29
        else:
            waits = (0,) + (45,) * 29
        for attempt, wait in enumerate(waits):
            if wait:
                time.sleep(wait)
            req = urllib.request.Request(self.url, data=body, method="POST")
            req.add_header("Neon-Connection-String", self.conn)
            req.add_header("Content-Type", "application/json")
            try:
                with urllib.request.urlopen(req, timeout=90) as resp:
                    return json.loads(resp.read())
            except urllib.error.HTTPError:
                raise
            except (http.client.RemoteDisconnected, ConnectionError,
                    TimeoutError, OSError, urllib.error.URLError,
                    http.client.HTTPException) as e:
                last = e
        raise last


RAW_DDL = """
CREATE TABLE IF NOT EXISTS evoluzione.zepp_weight_raw (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  point_key text NOT NULL UNIQUE,
  payload jsonb NOT NULL,
  fetched_at timestamptz NOT NULL DEFAULT now(),
  created_at timestamptz NOT NULL DEFAULT now()
)"""


def ensure_raw_table(neon):
    neon.q(RAW_DDL)


def write_raw(neon, records):
    """Scrittura raw in UNA sola chiamata (INSERT multi-riga): l'endpoint
    Neon chiude le connessioni sotto raffica di chiamate singole (provato
    2026-12-24: due giri morti dopo 36 POST in sequenza), quindi il giro
    intero usa ~6 chiamate in tutto. Semantica invariata: upsert su
    point_key, un record per generatedTime."""
    usable = [(record_time(rec), rec) for rec in records]
    usable = [(ts, rec) for ts, rec in usable if ts is not None]
    if not usable:
        return 0
    values, params = [], []
    for i, (ts, rec) in enumerate(usable):
        values.append(f"(${2 * i + 1}, ${2 * i + 2}::jsonb)")
        params += [str(ts), json.dumps(rec, ensure_ascii=False)]
    neon.q(
        "INSERT INTO evoluzione.zepp_weight_raw (point_key, payload) VALUES "
        + ", ".join(values)
        + " ON CONFLICT (point_key) DO UPDATE SET payload = EXCLUDED.payload, fetched_at = now()",
        params,
    )
    return len(usable)


def write_daily_values(neon, rows):
    """Applica protezione + upsert. Ritorna (upserted, skippedProtected).
    Solleva RuntimeError('parameter_not_active:...') se un codice non e' attivo
    (equivalente del 409 dell'ingest: nessuna scrittura)."""
    codes = sorted({r["code"] for r in rows})
    res = neon.q(
        "SELECT id, code FROM evoluzione.parameters "
        "WHERE code = ANY($1) AND is_active = true",
        [codes],
    )
    param_ids = {r["code"]: r["id"] for r in res["rows"]}
    unresolved = [c for c in codes if c not in param_ids]
    if unresolved:
        raise RuntimeError("parameter_not_active:" + ",".join(unresolved))
    dates = [r["record_date"] for r in rows]
    res = neon.q(
        "SELECT parameter_id, record_date::text AS d, source FROM evoluzione.daily_values "
        "WHERE parameter_id = ANY($1) AND record_date BETWEEN $2 AND $3",
        [list(param_ids.values()), min(dates), max(dates)],
    )
    existing = {(r["parameter_id"], r["d"]): r["source"] for r in res["rows"]}
    to_write, skipped = [], 0
    for r in rows:
        pid = param_ids[r["code"]]
        prior = existing.get((pid, r["record_date"]))
        if prior is not None and prior != SOURCE:
            skipped += 1
            continue
        to_write.append((pid, r))
    if to_write:
        # UNA sola chiamata multi-riga (vedi write_raw: niente raffiche).
        values, params = [], []
        for i, (pid, r) in enumerate(to_write):
            b = 8 * i
            values.append(f"(${b + 1}, ${b + 2}, ${b + 3}, ${b + 4}, ${b + 5}, "
                          f"${b + 6}, ${b + 7}, ${b + 8})")
            params += [pid, r["record_date"], r["value_numeric"], r["unit"], SOURCE,
                       r["source_reference"],
                       CONFIDENCE.get(r["code"], CONFIDENCE_DEFAULT), r["measured_at"]]
        neon.q(
            "INSERT INTO evoluzione.daily_values "
            "(parameter_id, record_date, value_numeric, unit, source, source_reference, confidence, measured_at) "
            "VALUES " + ", ".join(values) + " "
            "ON CONFLICT (parameter_id, record_date) DO UPDATE SET "
            "value_numeric = EXCLUDED.value_numeric, unit = EXCLUDED.unit, "
            "source = EXCLUDED.source, source_reference = EXCLUDED.source_reference, "
            "confidence = EXCLUDED.confidence, measured_at = EXCLUDED.measured_at, "
            "updated_at = now()",
            params,
        )
    return len(to_write), skipped


def log_run(neon, status, counts, messages, detected_date=None):
    neon.q(
        "INSERT INTO evoluzione.ingestion_log "
        "(source, source_reference, detected_date, detected_category, status, "
        " extracted_payload, validation_messages, applied_at) "
        "VALUES ($1, $2, $3, $4, $5, $6::jsonb, $7::jsonb, "
        " CASE WHEN $5 IN ('applied','partial','test') THEN now() ELSE NULL END)",
        [SOURCE, FETCHER_REF, detected_date, "body_composition", status,
         json.dumps(counts, ensure_ascii=False), json.dumps(messages, ensure_ascii=False)],
    )


# --- Giro ------------------------------------------------------------------------
def run(cred_path, dry_run=False):
    cred, err = load_credentials(cred_path)
    if cred is None:
        print(err)
        return 2
    member = str(cred.get("member") or "-1")
    fetched = fetch_all(cred, cred_path)
    state_extra = {"last_run_at": datetime.now(timezone.utc).isoformat()}

    if not fetched["ok"]:
        state_extra["last_run_status"] = "error:" + str(fetched.get("error"))
        if fetched.get("error") == "auth":
            state_extra["token_rejected_at"] = datetime.now(timezone.utc).isoformat()
        refresh_token_state(cred_path, state_extra)
        # Registro il fallimento anche su Neon, se raggiungibile.
        try:
            neon = Neon()
            ensure_raw_table(neon)
            log_run(neon, "auth_error" if fetched.get("error") == "auth" else "error",
                    {"host": fetched.get("host"), "detail": str(fetched.get("detail"))[:300]},
                    [f"lettura Zepp fallita: {fetched.get('error')}"])
        except Exception as e:
            print(f"(registro su Neon non riuscito: {e})")
        print(f"GIRO FALLITO: {fetched.get('detail') or fetched.get('error')}")
        return 1

    records = fetched["records"]
    rows, rejected = transform_records(records, member=member)
    counts = {
        "host": fetched["host"], "pages": fetched["pages"],
        "records_received": len(records), "rows_accepted": len(rows),
        "rows_rejected": len(rejected),
    }
    messages = [f"{m}: {d}" for m, d in rejected[:50]]
    state_extra["last_run_status"] = "dry_run" if dry_run else "ok"
    # La lettura è riuscita: il token corrente NON è rifiutato — cancella
    # l'eventuale marcatore di rifiuto rimasto da un giro precedente
    # (senza questa riga lo stato restava «expired» per sempre: difetto
    # trovato col giro del 2026-12-25, marcatore del 2026-12-24 17:58Z
    # sopravvissuto al rinnovo login riuscito 16 s dopo).
    state_extra["token_rejected_at"] = None
    state_extra["last_counts"] = counts

    if dry_run:
        refresh_token_state(cred_path, state_extra)
        print(json.dumps({"counts": counts, "rows": rows}, indent=1, ensure_ascii=False))
        return 0

    neon = Neon()
    ensure_raw_table(neon)
    counts["raw_saved"] = write_raw(neon, records)
    try:
        upserted, skipped = write_daily_values(neon, rows) if rows else (0, 0)
        counts["upserted"] = upserted
        counts["skipped_protected"] = skipped
        status = "applied" if upserted else "no_new_data"
        if rows and upserted == 0 and skipped == 0:
            status = "no_new_data"
    except RuntimeError as e:
        counts["write_error"] = str(e)
        log_run(neon, "error", counts, messages + [str(e)])
        refresh_token_state(cred_path, {**state_extra, "last_run_status": "error:write"})
        print(f"GIRO FALLITO in scrittura: {e}")
        return 1
    detected = max((r["record_date"] for r in rows), default=None)
    log_run(neon, status, counts, messages, detected_date=detected)
    state_extra["last_counts"] = counts
    refresh_token_state(cred_path, state_extra)
    print(json.dumps(counts, indent=1, ensure_ascii=False))
    return 0


def writetest():
    """Prova del percorso di scrittura Neon: 1 riga raw marcata TEST e
    1 riga di log marcata TEST. Nessuna scrittura in daily_values."""
    neon = Neon()
    ensure_raw_table(neon)
    payload = {"test": True, "kind": "zepp_fetcher_writetest",
               "note": "riga di prova del percorso di scrittura, NON una pesata",
               "at": datetime.now(timezone.utc).isoformat()}
    neon.q(
        "INSERT INTO evoluzione.zepp_weight_raw (point_key, payload) VALUES ($1, $2::jsonb) "
        "ON CONFLICT (point_key) DO UPDATE SET payload = EXCLUDED.payload, fetched_at = now()",
        ["TEST-zepp-fetcher", json.dumps(payload)],
    )
    log_run(neon, "test", {"test": True, "raw_rows": 1},
            ["riga di prova: percorso di scrittura Neon verificato, nessuna pesata scritta"])
    back = neon.q("SELECT point_key, payload FROM evoluzione.zepp_weight_raw WHERE point_key = $1",
                  ["TEST-zepp-fetcher"])
    ok = len(back["rows"]) == 1 and back["rows"][0]["payload"].get("test") is True
    print("writetest:", "OK — riga raw TEST scritta e riletta" if ok else "FALLITO")
    return 0 if ok else 1


def show_status(cred_path):
    state = load_state()
    if os.path.exists(cred_path) and not state.get("captured_at"):
        state = refresh_token_state(cred_path)
    level, days = token_status(state)
    out = {
        "credentials_file": cred_path,
        "credentials_present": os.path.exists(cred_path),
        "captured_at": state.get("captured_at"),
        "expires_at_expected": state.get("expires_at_expected"),
        "token_level": level,
        "days_left": (round(days, 1) if days is not None else None),
        "token_rejected_at": state.get("token_rejected_at"),
        "last_run_at": state.get("last_run_at"),
        "last_run_status": state.get("last_run_status"),
        "last_counts": state.get("last_counts"),
    }
    print(json.dumps(out, indent=1, ensure_ascii=False))
    if level == "expired" or not out["credentials_present"]:
        return 4
    if level in ("warning", "critical"):
        return 3
    return 0


def main():
    ap = argparse.ArgumentParser(description="Fetcher Zepp -> Neon (ponte nuovo)")
    ap.add_argument("--credentials", default=DEFAULT_CRED)
    ap.add_argument("--dry-run", action="store_true", help="legge e trasforma, nessuna scrittura")
    ap.add_argument("--status", action="store_true", help="stato token e ultimo giro (JSON)")
    ap.add_argument("--writetest", action="store_true", help="prova scrittura Neon (raw+log TEST)")
    args = ap.parse_args()
    if args.status:
        return show_status(args.credentials)
    if args.writetest:
        return writetest()
    return run(args.credentials, dry_run=args.dry_run)


if __name__ == "__main__":
    sys.exit(main())
