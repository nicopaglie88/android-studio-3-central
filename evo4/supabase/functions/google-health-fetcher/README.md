# google-health-fetcher — fetcher Google Health lato server

Passo 241 (scheletro), corretto al passo 242. Canale 1 dell'architettura
dati approvata da Nicola il 2026-12-21: webhook Google → questa Edge
Function → punti Google Health API v4 archiviati in `google_health_raw`
→ elaborazioni EVO separate e ricalcolabili (lato app:
`GoogleHealthPayloadParsing` / `GoogleHealthMapping`, passo 236).

## Stato onesto

Funzione **deployata ma non ancora accesa** (passo 246, 2026-12-21):
deploy su Supabase via Management API riuscito — slug
`google-health-fetcher`, versione 1, stato ACTIVE, `verify_jwt=false`
(il webhook Google non porta JWT Supabase: la protezione è l'header
segreto della funzione). Mai eseguita con un token reale: i segreti
non sono impostati, quindi l'endpoint risponde 503
`config_incomplete` con l'elenco dei mancanti. Endpoint pubblico:
`https://vpbifqqenekvhgbdeaow.supabase.co/functions/v1/google-health-fetcher`.
Il controllo host resta la verifica sintattica TypeScript
(tsc --noEmit con tipi Deno dichiarati a mano nel test host,
passo 242 OK); non prova rete Google, OAuth né webhook.

**Migrazione applicata (passo 242):**
`supabase/migrations/20261221_google_health_raw.sql` è stata applicata
il 2026-12-21 sul progetto `evoluzione-database` via Management API e
verificata con letture SQL: tabella `public.google_health_raw`
presente (colonne id/data_type/point_key/payload/fetched_at/created_at),
UNIQUE (data_type, point_key), RLS attiva, 0 policy, 0 righe.

## Correzione rollup-only (passo 242)

Prova sul campo della sonda 3 vie (sera 2026-12-21) + documentazione
ufficiale Google (developers.google.com/health/aggregate-data,
verificata il 2026-12-21): `floors` e `total-calories` **non supportano
list** («List is not supported… supported: rollup, dailyRollup»).

- 7 tipi via list: steps, distance, sleep, daily-resting-heart-rate,
  weight, daily-oxygen-saturation, daily-heart-rate-variability.
- `floors` e `total-calories` via `POST dataPoints:dailyRollUp`:
  finestre civili di 1 giorno (fuso Europe/Rome), range chiuso-aperto,
  ultimi 90 giorni per giro, pezzi da max 90 giorni (floors) / 14
  giorni (total-calories) per richiesta, paginazione nel body.
- I DailyRollupDataPoint si archiviano tali e quali con chiave
  `rollup:<data civile ISO>`: è l'unica forma che Google espone per
  questi tipi — eccezione dichiarata alla regola «solo punti grezzi».
- `total-calories` è dichiarato **non mappato** lato app (nessun codice
  backend EVO verificato): solo archivio, nessuna elaborazione.
- Il parsing/mapping lato app dei punti rollup floors è stato chiuso
  al passo 243 (`GoogleHealthPayloadParsing`/`GoogleHealthRollupCheck`):
  resta vero che l'app non legge ancora da questa tabella (lettura vera
  solo dopo deploy fetcher + consenso, vedi sotto).

## Cosa serve per accenderlo (lotti successivi)

1. Segreti Supabase (Function secrets, mai in codice/chat):
   `GOOGLE_HEALTH_CLIENT_ID`, `GOOGLE_HEALTH_CLIENT_SECRET`,
   `GOOGLE_HEALTH_REFRESH_TOKEN`, `GOOGLE_HEALTH_WEBHOOK_SECRET`
   (`SUPABASE_URL` e `SUPABASE_SERVICE_ROLE_KEY` sono forniti dalla
   piattaforma alle Edge Functions).
2. Consenso OAuth di Nicola (Google Health, scope readonly Restricted,
   progetto Google Cloud «Sonda Fitbit» già esistente in test-mode):
   da chiedere **una volta** quando il lotto di collegamento è pronto —
   intervento specifico di Nicola. In test-mode il consenso scade in
   fretta e va rinnovato; in parallelo va preparata la verifica
   Restricted-scope di Google per la produzione.
3. ~~Deploy della funzione~~ FATTO al passo 246. Resta la
   registrazione del webhook lato Google con header
   `x-evo-webhook-secret` (dopo i segreti).

## Comportamento dichiarato

- Senza segreti completi: HTTP 503 `{error:"config_incomplete", missing:[…]}`.
- `GET`: stato di configurazione (mai «sincronizzato»: la sincronizzazione
  vera si legge dai record in `google_health_raw`), con elenchi
  listTypes / rollupOnlyTypes / notMappedTypes.
- `POST` senza header segreto corretto: HTTP 401, nessun fetch.
- `POST` valido: scambio refresh token → tipi list con tutte le pagine
  (`nextPageToken`) + tipi rollup-only via dailyRollUp → upsert su
  `(data_type, point_key)` → conteggi archiviati per tipo.
