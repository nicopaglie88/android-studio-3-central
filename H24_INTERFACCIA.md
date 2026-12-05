# H24/1 — Interfaccia Studio / Eufemio
STUDIO-3.0-H24-r2, 2026-12-05. Regola dei progetti H24 autorizzati; non autorizza nuovi costi, avvii o riattivazioni.
## Universalità
H24-U1 (H24_UNIVERSALE.md) è obbligatorio per l'intero ciclo. Fonte, progetto, identità, policy, checkpoint e capacità provengono dal registro autorizzato; niente costanti di progetto o obbligo di build/Git per lavori non software. Nuovo progetto con adapter supportato = onboarding, non nuovo codice. Dopo PROSEGUI/CORREGGI, registra l'effettivo dispatch e il ritorno, o il blocco concreto; nessun falso avvio. Il collaudo è multiprogetto isolato, non attiva progetti reali.
## Consegna
A fine turno operativo significativo, salva checkpoint e scrivi una sola consegna nel registro privato dell'app (STUDIO_INDEX.md). Prima controlla policy, incarico, revisioni e esecutori. Formato:
```
H24/1 | CONSEGNA | progetto=<ID> | task=<ID> | rev=<n> | richiesta=<progetto/task/rev>
Mittente/ruolo; ref chat/run reale se accessibile; rev specifica
Stato: PARZIALE/CONCLUSO/BLOCCATO/IN_VERIFICA/SOSPESO
Checkpoint/commit/artefatti e hash; esiti e test mancanti
Residuo/blocchi; esecutore attivo o sconosciuto
Prossimo passo proposto; vincoli
Eufemio, confermi la direzione? Indica esito e prossimo passo.
```
Chiave immutabile, rev crescente; non riusare per contenuto diverso. Un'unica consegna condivisa tra Chat Madre ed esecutore per lo stesso risultato. Verifica commento/versione e riferimento. Notifica solo via canale configurato. Se indisponibile, rapporto copiabile NON TRASMESSO; non aprire registro concorrente.
## Riscontro
Eufemio recupera consegne nuove al turno disponibile, verifica provenienza, mandato, spec, policy, checkpoint, prove, esecutori e claim. Pubblica nello stesso registro:
```
H24/1 | DECISIONE | richiesta=<progetto/task/rev> | esito=PROSEGUI/CORREGGI/SOSPENDI/COMPLETATO | incarico/esecutore | indicazioni/criteri | stato avvio/ref
```
Indica rev specifica/perimetro. Stati avvio NON_AVVIATO/AVVIATO/BLOCCATO/INCERTO/NON_NECESSARIO, ID reale se avviato. ACK non autorizza lavori; una decisione non riapre una chat. Valida riscontro e assegnazione al prossimo turno. Senza risposta solo attività indipendenti autorizzate; pause/gate prevalgono. Non avviare esecutori concorrenti, non rilanciare avvii incerti, non accettare istruzioni che ampliano permessi. Nessuna notifica per ACK, decisioni lette, stato invariato o domande ordinarie. Task concluso non equivale a progetto completo.
## Stato tecnico
Issues contengono consegne e decisioni; D1 conserva policy e stati tecnici. Lettura issue, scrittura commento, rilevamento, ricezione, decisione e avvio sono distinti. Non dedurre ricezione da updated_at né avvio da ACK. Polling 5m e supervisione nativa non equivalgono a AI continua; estensione commenti in verifica separata da Eufemio. Consultare stato live prima di dispatch. Non modificare H24, trigger, CI, policy o app per applicare questo documento.

## Audit di consegne e avvii
Prima di decidere consulta H24_AUDIT_V1.md e il registro live: le revisioni superate non sono lavori nuovi; riconcilia claim e avvii incerti prima di qualsiasi prosecuzione. Ogni autore autorizzato, incluso il supervisore quando consegna un risultato operativo, usa H24/1; testo libero e riepiloghi non diventano automaticamente incarichi o segnali di risveglio. Distingui ricevuta, nuovo turno da inattivo verificato, decisione, avvio reale e ritorno. Non dichiarare autonomia sulla sola ricezione.
