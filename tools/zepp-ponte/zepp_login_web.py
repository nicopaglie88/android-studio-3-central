#!/usr/bin/env python3
"""Prova di login Zepp con credenziali — decisione Nicola 2026-12-24 08:35.

FORMA CORRETTA (correzione 2026-12-24 12:0x, dopo il rifiuto 401
{'code': 9527021, 'message': 'invalid token'} ottenuto con la forma
precedente — form in chiaro + header webapp):

Il passo 1 NON e' piu' un form in chiaro: dalla issue argrento/huami-token
#118/#119 e dalla PR #126 "new-api-fix" (mergiata in master 2026-02-24)
risulta che l'app Zepp attuale cifra il corpo della prima richiesta.
Forma documentata corrente (huami-token master, huami_token/zepp.py +
constants.py; riscontri indipendenti: catture reali app in issue #118 e
TonyJiangWJ/mimotion#78; docs greymon226/Zepp-Life):

  1) POST https://api-user.zepp.com/v2/registrations/tokens
     header stile app: app_name/appname com.huami.midong, cv 151689_9.12.5,
       v 2.0, appplatform android_phone, vb 202509151347, vn 9.12.5,
       User-Agent Zepp/9.12.5, x-hm-ekv: 1,
       Content-Type application/x-www-form-urlencoded; charset=UTF-8
     corpo: form (emailOrPhone, state=REDIRECTION, client_id=HuaMi,
       password, redirect_uri successsignin, region, token=access,
       token=refresh, country_code) url-encoded e poi CIFRATO
       AES-128-CBC (PKCS7) con chiave/IV pubblici del client
       (ZEPP_ENCRYPTION_PARAMS in constants.py); si inviano i byte cifrati.
     atteso: 303 con Location ...?access=<code>&refresh=<tok>
  2) POST https://api-mifit.zepp.com/v2/client/login
     header stile webapp (huami-token HEADERS.ZEPP_LOGIN):
       app_name/appname com.huami.webapp, Origin/Referer user.zepp.com,
       User-Agent Firefox
     form: app_name=com.huami.midong, country_code, code=<access>,
       device_id=<uuid4>, device_model=android_phone, app_version=9.12.5,
       grant_type=access_token, allow_registration=false, dn=<domini>,
       third_name=huami, source=com.huami.watch.hmwatchmanager:9.12.5:151689,
       lang=en   (countryState omesso: presente solo nella variante US di
       huami-token, nessun valore documentato per account IT; assente
       nella cattura app issue #118)
     atteso: JSON token_info {app_token, login_token, user_id, app_ttl}

Parametri regionali per Nicola (Italia): country_code=IT,
region=eu-central-1; host generici (api-user / api-mifit) come nelle
catture reali dell'app — l'host generico api-mifit instrada sull'UE (de2).

Regole della prova: UNA sequenza con la coppia 2 (account in app);
l'altra coppia SOLO se l'autenticazione riesce ma lo user_id restituito
non corrisponde a quello atteso. Nessuna variante in serie.
Timeout 90 s. Mai stampare valori di password/token: solo status HTTP,
codici di errore, user_id restituito e conteggi.
AES: implementazione pura Python incorporata (nessuna dipendenza
nell'ambiente); verificata sui vettori FIPS-197 e NIST SP 800-38A.
"""

import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid

# Percorso credenziali: override via env ZEPP_CRED_PATH (GitHub Actions, E17
# Fase 1); default = credentials.json nella cartella padre dello script
# (zepp-probe/), che sulla VM coincide col percorso storico assoluto.
CRED_PATH = os.environ.get(
    "ZEPP_CRED_PATH",
    os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                 "credentials.json"),
)
EXPECTED_UID = "7086182375"
TIMEOUT = 90

STEP1_URL = "https://api-user.zepp.com/v2/registrations/tokens"
STEP2_URL = "https://api-mifit.zepp.com/v2/client/login"

# Chiave/IV pubblici del client Zepp (huami-token, ZEPP_ENCRYPTION_PARAMS).
ZEPP_KEY = b"xeNtBVqzDc6tuNTh"
ZEPP_IV = b"MAAAYAAAAAAAAABg"

STEP1_HEADERS = {
    "app_name": "com.huami.midong",
    "appname": "com.huami.midong",
    "cv": "151689_9.12.5",
    "v": "2.0",
    "appplatform": "android_phone",
    "vb": "202509151347",
    "vn": "9.12.5",
    "User-Agent": "Zepp/9.12.5 (Pixel 4; Android 12; Density/2.75)",
    "x-hm-ekv": "1",
    "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
}
STEP2_HEADERS = {
    "app_name": "com.huami.webapp",
    "appname": "com.huami.webapp",
    "Origin": "https://user.zepp.com",
    "Referer": "https://user.zepp.com/",
    "User-Agent": "Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0",
    "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
    "Accept": "application/json, text/plain, */*",
    "Accept-Language": "en-US,en;q=0.5",
}


# --- AES-128 (solo cifratura), CBC + PKCS7 — FIPS-197, vettori verificati ---
def _build_sbox():
    sbox = [0] * 256
    p = q = 1
    while True:
        p = p ^ ((p << 1) & 0xFF) ^ (0x1B if p & 0x80 else 0)
        q ^= (q << 1) & 0xFF
        q ^= (q << 2) & 0xFF
        q ^= (q << 4) & 0xFF
        if q & 0x80:
            q ^= 0x09
        q &= 0xFF
        x = q
        for shift, rshift in ((1, 7), (2, 6), (3, 5), (4, 4)):
            x ^= ((q << shift) | (q >> rshift)) & 0xFF
        sbox[p] = (x ^ 0x63) & 0xFF
        if p == 1:
            break
    sbox[0] = 0x63
    return sbox


_SBOX = _build_sbox()
_RCON = [0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40, 0x80, 0x1B, 0x36]


def _xtime(a):
    return ((a << 1) & 0xFF) ^ (0x1B if a & 0x80 else 0)


def _expand_key(key):
    w = list(key)
    for i in range(4, 44):
        t = w[4 * (i - 1):4 * i]
        if i % 4 == 0:
            t = [_SBOX[t[1]] ^ _RCON[i // 4 - 1], _SBOX[t[2]],
                 _SBOX[t[3]], _SBOX[t[0]]]
        w += [w[4 * (i - 4) + j] ^ t[j] for j in range(4)]
    return [w[16 * r:16 * (r + 1)] for r in range(11)]


def _encrypt_block(rk, block):
    # stato s[r][c]; input/output in ordine per colonne (byte 4c+r)
    s = [[block[4 * c + r] for c in range(4)] for r in range(4)]

    def add_rk(rnd):
        for c in range(4):
            for r in range(4):
                s[r][c] ^= rk[rnd][4 * c + r]

    def sub():
        for r in range(4):
            for c in range(4):
                s[r][c] = _SBOX[s[r][c]]

    def shift():
        for r in range(1, 4):
            row = [s[r][c] for c in range(4)]
            for c in range(4):
                s[r][c] = row[(c + r) % 4]

    def mix():
        for c in range(4):
            a = [s[r][c] for r in range(4)]
            s[0][c] = _xtime(a[0]) ^ (_xtime(a[1]) ^ a[1]) ^ a[2] ^ a[3]
            s[1][c] = a[0] ^ _xtime(a[1]) ^ (_xtime(a[2]) ^ a[2]) ^ a[3]
            s[2][c] = a[0] ^ a[1] ^ _xtime(a[2]) ^ (_xtime(a[3]) ^ a[3])
            s[3][c] = (_xtime(a[0]) ^ a[0]) ^ a[1] ^ a[2] ^ _xtime(a[3])

    add_rk(0)
    for rnd in range(1, 10):
        sub()
        shift()
        mix()
        add_rk(rnd)
    sub()
    shift()
    add_rk(10)
    return bytes(s[r][c] for c in range(4) for r in range(4))


def zepp_encrypt_payload(data: bytes, key: bytes, iv: bytes) -> bytes:
    """AES-128-CBC con padding PKCS7 (equivalente a helpers.zepp_encrypt_payload)."""
    pad_len = 16 - (len(data) % 16)
    data = data + bytes([pad_len]) * pad_len
    rk = _expand_key(key)
    out = b""
    prev = iv
    for i in range(0, len(data), 16):
        blk = bytes(b ^ p for b, p in zip(data[i:i + 16], prev))
        enc = _encrypt_block(rk, blk)
        out += enc
        prev = enc
    return out


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


OPENER = urllib.request.build_opener(NoRedirect)


def post_bytes(url, data, headers):
    """POST di byte grezzi senza seguire redirect.
    Ritorna (status, headers, body). status None = errore di rete."""
    req = urllib.request.Request(url, data=data, method="POST")
    for k, v in headers.items():
        req.add_header(k, v)
    try:
        with OPENER.open(req, timeout=TIMEOUT) as resp:
            return resp.status, resp.headers, resp.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        body = e.read().decode("utf-8", "replace") if e.fp else ""
        return e.code, e.headers, body
    except Exception as e:  # rete/timeout
        return None, {}, f"NETERR: {e}"


def post_form(url, pairs, headers):
    data = urllib.parse.urlencode(pairs).encode()
    return post_bytes(url, data, headers)


def error_fields(body):
    """Estrae solo campi di errore da un corpo JSON (mai valori token)."""
    try:
        obj = json.loads(body)
    except (json.JSONDecodeError, TypeError):
        return None
    if isinstance(obj, dict):
        out = {k: obj[k] for k in ("code", "error", "error_code", "message",
                                   "error_message", "result") if k in obj}
        ti = obj.get("token_info")
        if isinstance(ti, dict) and "app_token" not in ti:
            out["token_info_keys"] = sorted(ti.keys())
        return out or {"json_keys": sorted(obj.keys())}
    return None


def try_login(username, password, label):
    """Esegue la sequenza per una coppia. Ritorna dict esito (senza segreti
    nei campi stampabili; app_token/login_token solo in memoria)."""
    print(f"--- Coppia {label} ---")
    pairs1 = [
        ("emailOrPhone", username),
        ("state", "REDIRECTION"),
        ("client_id", "HuaMi"),
        ("password", password),
        ("redirect_uri", "https://s3-us-west-2.amazonaws.com/hm-registration/successsignin.html"),
        ("region", "eu-central-1"),
        ("token", "access"),
        ("token", "refresh"),
        ("country_code", "IT"),
    ]
    encoded = urllib.parse.urlencode(pairs1).encode()
    encrypted = zepp_encrypt_payload(encoded, ZEPP_KEY, ZEPP_IV)
    status, headers, body = post_bytes(STEP1_URL, encrypted, STEP1_HEADERS)
    print(f"passo 1 (registrations/tokens, corpo cifrato): HTTP {status}")
    if status is None:
        return {"ok": False, "step": 1, "detail": body}
    location = headers.get("Location") if headers else None
    access = None
    if location:
        q = urllib.parse.parse_qs(urllib.parse.urlparse(location).query)
        if q.get("error"):
            return {"ok": False, "step": 1,
                    "detail": f"redirect con error={q['error'][0]}"
                              + (f", attempts={q['attempts'][0]}" if q.get("attempts") else "")}
        if q.get("access"):
            access = q["access"][0]
            print("passo 1: codice access presente nella Location"
                  f" (refresh presente: {'refresh' in q})")
    if access is None:
        ef = error_fields(body)
        if ef and isinstance(ef, dict):
            try:
                obj = json.loads(body)
                if isinstance(obj, dict) and obj.get("access"):
                    access = str(obj["access"])
                    print("passo 1: codice access presente nel corpo JSON")
            except (json.JSONDecodeError, TypeError):
                pass
        if access is None:
            return {"ok": False, "step": 1,
                    "detail": f"nessun codice access; campi errore: {ef}"}
    # Passo 2: scambio codice -> token_info
    pairs2 = [
        ("app_name", "com.huami.webapp"),
        ("country_code", "IT"),
        ("code", access),
        ("device_id", str(uuid.uuid4())),
        ("device_model", "web"),
        ("app_version", "9.12.5"),
        ("grant_type", "access_token"),
        ("allow_registration", "false"),
        ("dn", "api-mifit.zepp.com,api-user.zepp.com,api-mifit.zepp.com,"
               "api-watch.zepp.com,app-analytics.zepp.com,auth.zepp.com,"
               "api-analytics.zepp.com"),
        ("third_name", "huami"),
        ("source", "com.huami.watch.hmwatchmanager:9.12.5:151689"),
        ("lang", "en"),
    ]
    status2, _h2, body2 = post_form(STEP2_URL, pairs2, STEP2_HEADERS)
    print(f"passo 2 (client/login): HTTP {status2}")
    try:
        obj2 = json.loads(body2)
    except (json.JSONDecodeError, TypeError):
        return {"ok": False, "step": 2, "detail": f"HTTP {status2}, corpo non JSON"}
    ti = obj2.get("token_info") if isinstance(obj2, dict) else None
    if status2 == 200 and isinstance(ti, dict) and ti.get("app_token"):
        uid = str(ti.get("user_id"))
        print(f"passo 2: token_info OK, user_id restituito = {uid}"
              f" (atteso {EXPECTED_UID}: {'CORRISPONDE' if uid == EXPECTED_UID else 'NON corrisponde'})"
              f", app_ttl presente: {'app_ttl' in ti}")
        return {"ok": True, "user_id": uid,
                "app_token": ti["app_token"],
                "login_token": ti.get("login_token")}
    return {"ok": False, "step": 2,
            "detail": f"HTTP {status2}; campi errore: {error_fields(body2)}"}


def main():
    with open(CRED_PATH, "r", encoding="utf-8") as f:
        cred = json.load(f)

    result = try_login(str(cred["app_username_2"]), str(cred["app_password_2"]),
                       "2 (account in app, nicopaglie2)")
    chosen = None
    if result["ok"] and result["user_id"] == EXPECTED_UID:
        chosen = result
    elif result["ok"]:
        print("Identita' diversa da quella attesa: provo l'altra coppia (da brief).")
        result1 = try_login(str(cred["app_username"]), str(cred["app_password"]),
                            "1 (bye6)")
        if result1["ok"] and result1["user_id"] == EXPECTED_UID:
            chosen = result1
        else:
            print(f"Esito coppia 1: ok={result1['ok']}"
                  + (f", user_id={result1.get('user_id')}" if result1["ok"]
                     else f", fermata al passo {result1['step']}: {result1['detail']}"))
    else:
        print(f"Sequenza fermata al passo {result['step']}: {result['detail']}")

    if chosen is None:
        print("RISULTATO: nessun token salvato.")
        return 1

    cred["apptoken"] = chosen["app_token"]
    if chosen.get("login_token"):
        cred["login_token"] = chosen["login_token"]
    fd = os.open(CRED_PATH, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    with os.fdopen(fd, "w", encoding="utf-8") as f:
        json.dump(cred, f, ensure_ascii=False, indent=1)
    os.chmod(CRED_PATH, 0o600)
    print("RISULTATO: app_token salvato in credentials.json come 'apptoken'"
          " (e login_token, se presente). File 600.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
