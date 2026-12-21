# Consenso OAuth Google Health — preparazione e accensione (passo 245)

Fonte unica verificabile da test host:
`app/src/main/java/it/evoluzione/evo4/data/googlehealth/GoogleHealthOAuth.kt`
+ `tests/host/GoogleHealthOAuthCheck.kt` (URL di autorizzazione, validazione
risposta token, stati consenso). Piano scope/tipi: `GoogleHealthApiPlan`.

## Stato onesto

**Preparato, non acceso.** Nessun consenso è stato chiesto né concesso in
questo lotto: mancano deploy del fetcher su Supabase, i segreti funzione e
l'intervento specifico di Nicola (il consenso, UNA volta). Finché uno di
questi manca, l'app dichiara la fonte non collegata
(`GoogleHealthImport.statusText`) e nessun import viene eseguito.

## Il flusso, quando il lotto di collegamento sarà pronto

1. Muse genera l'URL di autorizzazione con `authorizationUrl(...)` usando
   il client OAuth del progetto Google Cloud «Sonda Fitbit» (già esistente,
   test-mode) — client id passato come parametro, mai scritto in repo/chat.
2. Nicola apre l'URL, accede con il suo account Google e concede i 3 scope
   readonly del piano (`access_type=offline`, `prompt=consent`: servono a
   ottenere il refresh token per il fetcher 24/7).
3. Il codice di callback (state verificato con `isCallbackStateValid`)
   viene scambiato lato server; la risposta si valida con
   `parseTokenResponse` + `isUsableForFetcher` (refresh token presente e
   scope completi, altrimenti esito dichiarato, mai presunto).
4. Refresh token e client secret vanno salvati SOLO come Function secrets
   di Supabase (`GOOGLE_HEALTH_REFRESH_TOKEN`, `GOOGLE_HEALTH_CLIENT_SECRET`,
   `GOOGLE_HEALTH_CLIENT_ID`, `GOOGLE_HEALTH_WEBHOOK_SECRET`) — mai in
   codice, repo o chat.
5. Il fetcher dichiara lo stato reale a ogni giro (`GoogleHealthOAuth.evaluate`):
   in test-mode il refresh token scade in ~7 giorni → stato
   «scaduto dichiarato», da rinnovare ripetendo il consenso; la produzione
   richiede la verifica Restricted-scope (materiale al passo 244,
   `docs/google-health-verification/`).

## Cosa resta (interventi specifici, non aggirabili da host)

- Deploy della Edge Function `google-health-fetcher` su Supabase.
- Segreti funzione impostati su Supabase.
- Consenso OAuth di Nicola (passo 2 sopra), da chiedere una volta sola
  quando deploy+segreti sono pronti.
