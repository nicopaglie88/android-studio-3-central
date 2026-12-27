#!/usr/bin/env python3
"""E29 (lotto 714) — guardia sulla rimozione della via morta Supabase Auth.

Verifica su host, senza emulatore:
1. nessun file di produzione (app/src/main) cita i simboli rimossi
   (SupabaseAuthHttpClient, SupabaseAuthPoster, HttpUrlConnectionAuthPoster,
   supabaseAuthBaseUrl) — la via GoTrue/Supabase Auth e' morta dalla
   migrazione Neon (2026-12-24) e non deve rientrare in silenzio;
2. i trasporti vivi restano cablati: NeonAuthHttpClient istanziato in
   MainActivity ed EvoSyncWorker, SupabaseRestTransport costruito da
   RemoteSourceFactory (trasporto dati vivo verso Neon Data API);
3. i tipi condivisi di SupabaseAuthLogic (SupabaseAuthSession,
   SupabaseSignInResult) restano presenti: sono vivi, usati da NeonAuth*,
   SessionEnsurer e Account — rimuoverli sarebbe un difetto.
Esce 0 e stampa TRASPORTO-MORTO-E29-OK se tutto verde.
"""
import pathlib, sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
MAIN = ROOT / "app" / "src" / "main"
files = {str(p.relative_to(MAIN)): p.read_text(encoding="utf-8", errors="ignore")
         for p in MAIN.rglob("*.kt")}
ALL = "\n".join(files.values())

errors = []
for sym in ("SupabaseAuthHttpClient", "SupabaseAuthPoster",
            "HttpUrlConnectionAuthPoster", "supabaseAuthBaseUrl"):
    if sym in ALL:
        errors.append(f"simbolo rimosso presente in produzione: {sym}")

def has(path, needle):
    return needle in files.get(path, "")

if not has("java/it/evoluzione/evo4/data/remote/NeonAuthHttpClient.kt", "class NeonAuthHttpClient"):
    errors.append("NeonAuthHttpClient assente")
for path in ("java/it/evoluzione/evo4/MainActivity.kt",
             "java/it/evoluzione/evo4/data/sync/EvoSyncWorker.kt"):
    if not has(path, "NeonAuthHttpClient()"):
        errors.append(f"NeonAuthHttpClient non istanziato in {path}")
if not has("java/it/evoluzione/evo4/data/remote/RemoteSourceFactory.kt", "SupabaseRestTransport("):
    errors.append("RemoteSourceFactory non costruisce SupabaseRestTransport (trasporto vivo)")
if not has("java/it/evoluzione/evo4/data/remote/SupabaseRestTransport.kt", "NEON_DATA_API_URL"):
    errors.append("SupabaseRestTransport non punta alla Data API Neon")
if not has("java/it/evoluzione/evo4/data/remote/SupabaseAuthLogic.kt", "data class SupabaseAuthSession"):
    errors.append("SupabaseAuthSession (tipo vivo condiviso) assente")

if errors:
    print("TRASPORTO-MORTO-E29 FAIL")
    for e in errors:
        print(" -", e)
    sys.exit(1)
print("TRASPORTO-MORTO-E29-OK")
