# Verifica Restricted-scope Google Health — materiale di sottomissione

Passo 244. Fonte unica verificabile da test host:
`app/src/main/java/it/evoluzione/evo4/data/googlehealth/GoogleHealthVerification.kt`
(giustificazioni, dichiarazioni, sezioni informativa, checklist) +
`tests/host/GoogleHealthVerificationCheck.kt`.

## Stato onesto

Materiale **preparato, non sottomesso**. Gli scope Google Health sono
Restricted: finché Google non approva la verifica, il progetto resta in
modalità test (consenso a scadenza breve, solo utenti di test). Nessuna
approvazione è presunta in questo documento.

## Perché servono gli scope (sintesi per il modulo Google)

EVO 4.0 è l'app personale a utente singolo di Nicola (titolare dei
dati): diario atleta con storico, delta e recupero. Il fetcher server
(Supabase Edge Function) legge in **sola lettura** i tipi del piano
(`GoogleHealthApiPlan`: steps, distance, floors, sleep,
daily-resting-heart-rate, weight, daily-oxygen-saturation,
daily-heart-rate-variability) e li archivia **grezzi** in
`google_health_raw` (RLS attiva, nessuna policy, solo service role);
le elaborazioni EVO sono separate e ricalcolabili dai grezzi — per
questo servono i punti e non i soli totali aggregati di Google.
Dettaglio per-scope e per-tipo: `SCOPE_JUSTIFICATIONS` nel file Kotlin.

## Uso dei dati (da riportare identico in informativa e modulo)

Vedi `DATA_USE_DECLARATIONS` nel file Kotlin: uso personale singolo
utente, sola lettura, nessuna vendita, nessuna pubblicità, nessun
aggregatore di terze parti, nessun uso per AI generica, revoca del
consenso e cancellazione dei grezzi su richiesta, segreti OAuth solo
come Function secrets (mai in codice/chat/repo).

## Cosa manca per sottomettere (checklist dichiarata nel codice)

- PREPARATO: giustificazioni scope, dichiarazioni d'uso, questo documento.
- MANCA_NICOLA: informativa privacy a URL pubblico stabile; homepage
  pubblica del progetto per il brand OAuth; sottomissione dalla Google
  Cloud Console del suo account (progetto «Sonda Fitbit» riusabile in
  test-mode). Sono interventi specifici di Nicola: non aggirabili.
- NON_INIZIATO: video dimostrativo dell'uso degli scope nell'app
  (richiesto da Google per gli scope Restricted) — da registrare quando
  il collegamento fetcher+consenso è attivo in test-mode.
- MANCA_GOOGLE: valutazione privacy/sicurezza dopo la sottomissione.

## Ordine pratico

1. Accensione test-mode del fetcher (deploy + segreti + consenso OAuth
   di Nicola, lotto di collegamento separato).
2. Informativa pubblica + homepage (decisione di Nicola su dove
   pubblicarle).
3. Video dimostrativo sul collegamento reale in test-mode.
4. Sottomissione dalla Console e attesa valutazione Google.
