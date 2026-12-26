# Ponte Zepp → Neon (E17 Fase 1)

Script del ponte bilancia Amazfit A2003 → Neon, copiati dalla VM di Muse
(`~/workspace/zepp-probe/ponte/`) il 2026-12-26 per la migrazione dei giri
automatici su GitHub Actions (account di Nicola) — fronte E17, SPEC-07.

- `zepp_fetcher.py` — giro giornaliero: legge weightRecords da Zepp,
  scrive grezzi + `daily_values` su Neon. Solo libreria standard.
- `zepp_login_web.py` — login identità WEB Huami e rinnovo token.
  MAI usare il vecchio `zepp_login_try.py` (deprecato, non presente qui).

Credenziali: MAI in questo repo. A runtime arrivano dai GitHub Actions
Secrets e vengono materializzate in file locali (permessi 600):
- Zepp: `<padre di questa cartella>/credentials.json`
  (override: env `ZEPP_CRED_PATH` per `zepp_login_web.py`,
  arg `--credentials` per `zepp_fetcher.py`);
- Neon: `~/.config/muse-neon/credentials` (righe `NEON_CONN=…`,
  `NEON_PROJECT_ID=…`).

Il workflow schedulato (`.github/workflows/zepp-ponte.yml`) è in bozza
fuori dal repo: i file workflow non sono scrivibili da Muse via git e
vanno creati con intervento specifico via web GitHub.
