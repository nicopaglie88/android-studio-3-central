# Esito: 4 diagnosi read-only, tre passaggi senza intervento in TEST EU

Il test isolato ha ricevuto un solo messaggio seed per il primo claim. Il relay privato ha usato il Worker Release Metadata via Service Binding RPC, con Workflow ed esecutore statici; nessun fetch HTTP, token, endpoint pubblico o nuovo timer. Il binding ha avviato tutte le quattro istanze; tre claim originati automaticamente dai risultati del predecessore. Una prova immutabile e un ACK per istanza, nessun duplicato, un tentativo per ciascun comando. Stop naturale dopo il quarto: nessun successore ammesso. Il pin del grafo e della release del Worker è stato verificato anche con le letture native separate del control plane; il corpo e il digest D1 sono stati ricalcolati e confrontati.

| Diagnosi | Avvio UTC dello step | ID | Dall'evento terminale precedente |
|---|---|---|---:|
| ledger-overlap | 2026-12-09T02:31:54.032Z | h24-e2e-r32-1 | seed |
| guards-sha | 2026-12-09T02:31:55.166Z | h24-e2e-r32-2 | 1016 |
| proof-isolation | 2026-12-09T02:31:56.712Z | h24-e2e-r32-3 | 1421 |
| nonterminal-writer-recovery | 2026-12-09T02:31:58.352Z | h24-e2e-r32-4 | 1506 |

L'analisi dei dati dei due database TEST ha riscontrato: nessuna sovrapposizione di writer aperti; entrambe le definizioni delle guardie leggibili con digest stabile; un risultato AI storico archiviato senza tabelle candidate nella fonte storica; zero lease Windows aperte/scadute nel broker TEST. I quattro incarichi sono diagnostiche infrastrutturali reali: non provano sviluppo di EVOLUZIONE/MG3, automazione di Chat Madri, inferenza AI nella nuova catena, né il servizio Windows permanente. Produzione non toccata. Un seed iniziale impartito; nessun comando manuale intermedio. I tempi in tabella sono millisecondi, non un'attesa della supervisione.
