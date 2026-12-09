# Ciclo H24 00:50–05:50 CET · candidato ritorno Codex

Mandato Nico del 9 dicembre, ore 00:50:32 CET. Scadenza 05:50:32 CET (04:50:32Z). CORE e D1 restano la sola autorità; nessun costo, nessun job fittizio come prova finale. CONTROLLO_H24 resta manual_only. Stop e vincoli di progetto invariati.

## Incremento verificato in ambiente locale
- `adapter.mjs`: invio Codex Cloud via CLI documentata, tentativo singolo, verifiche di policy, commit sorgente, ambiente privato e quote; esito incerto senza replay; correlazione, ricevuta e riscontro indipendente del risultato.
- `completion.mjs`: ingresso privato autenticato, ID+nonce già persistiti, verifica indipendente prima di chiusura e outbox atomiche; pubblicazione della sola chiave outbox dopo commit, recupero sul controllo esistente. Una pausa può impedire il prossimo avvio senza perdere la ricevuta precedente.
- `closure-candidate.sql` e `d1-close.mjs`: candidato SQL TEST per chiudere stato e outbox nello stesso statement; prova storica salvata anche durante pausa, senza successore.
- Diciassette test locali passati (12 Node, 5 SQLite). Questi sono test di contratto e non attestano un nuovo avvio Codex, una consegna produttiva o quattro lavori reali in produzione.

## Accesso e limite effettivo
- Cloud del Dot: CLI 0.172.0-alpha.2 vede l’accesso ChatGPT, ma `codex cloud list --limit 4 --json` restituisce HTTP 401. Non usare il token di questo ambiente per un broker. Nessun tentativo di invio.
- Linear EUF-5 leggibile, ma Backlog senza delegato. L’integrazione documentata usa l’identità del creatore, non prova un avvio da CORE né che il connettore possa operare come quell’identità.
- GitHub Actions: prima di avviare serve verifica nuova di quota e spesa zero; un runner self-hosted non prova indipendenza dal PC. Nessun workflow o spesa avviati.
- Le funzioni `enter`, `lookup`, `proofCheck`, `closeAndOutbox` e `notify` sono contratti: collegare il ledger R1 esistente e provare i contratti su D1/Queue TEST prima di qualunque promozione. `lookup` non può correlare un job da titolo o orario; senza correlazione supportata e senza ID persistito, conservare incerto.

## Ripresa
1. Verificare su PC Nicola il binario ufficiale, `codex login status` e il vero `codex cloud list` senza esportare token. Verificare ambiente e quote incluse. In parallelo, verificare un ritorno ufficiale Linear via attore autorizzato senza modificare EUF-5.
2. Riutilizzare la coda e il ledger isolati; integrare il nuovo `closeAndOutbox` transazionale nell’effettivo ingresso privato e completare il consumo durevole con rivalidazione decisione/pausa, poi preflight di integrazione. Non riarmare i piloti chiusi. Non alterare la route di produzione per un healthcheck.
3. Legare prime consegne vere EV alla revisione corrente solo dopo verifica di fonte esatta, decisione, checkpoint, dipendenze, criteri e capacità. Non ripetere MG3 80–83 o i lavori verificati; nessuna build prima del Revisore. Fare collaudo con 4 nuovi lavori reali, 3 passaggi, zero duplicati/interventi, Windows e cloud indipendente dimostrati sul percorso effettivo.

Fonti ufficiali: https://learn.chatgpt.com/docs/cli/reference · https://learn.chatgpt.com/docs/third-party/linear · https://docs.github.com/en/rest/actions/workflows · https://docs.github.com/en/actions/concepts/billing-and-usage

## Riscontro nativo successivo
Vedi [RISCONTRI-NATIVI.md](RISCONTRI-NATIVI.md) per Cloudflare D1 TEST e quota/trasporto Codex su PC Nicola; questi riscontri aggiornano il preflight iniziale.

## Punto di ripresa più recente
Il [riscontro nativo](RISCONTRI-NATIVI.md) include una revisione Codex CLI reale su Windows e le relative correzioni. Restano da collegare il consumer privato reale al provider, la riconciliazione dopo arresto su Windows, l’esecutore cloud indipendente e quattro incarichi nuovi in coda canonica.

Il consumer TEST atomico e la rivalidazione finale della decisione e della route sono nel candidato (36 test locali). Prossimo passo: prova nativa della catena aggiornata, poi collegamento a un provider effettivo con esito autorevole.
