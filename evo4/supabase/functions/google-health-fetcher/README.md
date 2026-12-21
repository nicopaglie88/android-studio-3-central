# google-health-fetcher — fetcher Google Health lato server (scheletro)

Passo 241 (lotto 7 collegamenti veri). Canale 1 dell'architettura dati
approvata da Nicola il 2026-12-21: webhook Google → questa Edge Function
→ punti grezzi Google Health API v4 archiviati in `google_health_raw` →
elaborazioni EVO separate e ricalcolabili (lato app:
`GoogleHealthPayloadParsing` / `GoogleHealthMapping`, passo 236).

## Stato onesto

Scheletro **non collaudato**: mai deployato su Supabase, mai eseguito con
un token reale, migrazione SQL non ancora applicata. Il controllo host
possibile qui è solo la verifica sintattica TypeScript (tsc --noEmit con
tipi Deno dichiarati a mano nel test host); non prova deploy, rete,
OAuth né webhook.

## Cosa serve per accenderlo (lotti successivi)

1. Applicare `supabase/migrations/20261221_google_health_raw.sql` sul
   progetto `evoluzione-database` e verificare la tabella.
2. Segreti Supabase (Function secrets, mai in codice/chat):
   `GOOGLE_HEALTH_CLIENT_ID`, `GOOGLE_HEALTH_CLIENT_SECRET`,
   `GOOGLE_HEALTH_REFRESH_TOKEN`, `GOOGLE_HEALTH_WEBHOOK_SECRET`
   (`SUPABASE_URL` e `SUPABASE_SERVICE_ROLE_KEY` sono forniti dalla
   piattaforma alle Edge Functions).
3. Consenso OAuth di Nicola (Google Health, scope readonly Restricted,
   progetto Google Cloud «Sonda Fitbit» già esistente in test-mode):
   da chiedere **una volta** quando il lotto di collegamento è pronto —
   intervento specifico di Nicola. In test-mode il consenso scade in
   fretta e va rinnovato; in parallelo va preparata la verifica
   Restricted-scope di Google per la produzione.
4. Deploy della funzione e registrazione del webhook lato Google con
   header `x-evo-webhook-secret`.

## Comportamento dichiarato

- Senza segreti completi: HTTP 503 `{error:"config_incomplete", missing:[…]}`.
- `GET`: stato di configurazione (mai «sincronizzato»: la sincronizzazione
  vera si legge dai record in `google_health_raw`).
- `POST` senza header segreto corretto: HTTP 401, nessun fetch.
- `POST` valido: scambio refresh token → per gli 8 tipi del piano,
  download di tutte le pagine (`nextPageToken`) → upsert dei grezzi su
  `(data_type, point_key)` → conteggi archiviati per tipo.
