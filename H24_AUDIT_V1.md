# H24 — audit delle evidenze v1

Addendum tecnico a H24-U1 e H24/1. Vista D1 di sola lettura, installata il 6 dicembre 2026. Non sostituisce il contratto di consegna, le autorizzazioni, il controllo dei claim o il motore di risveglio. Non cambia timer, policy, permessi, dati storici o stato dei lavori.

## Supervisione e consegne
- Prima di ogni decisione o avvio consultare la vista e il registro live, verificare mandato, specifica, policy, checkpoint, identità, esecutori e capacità. PENDING_REVIEW significa solo da esaminare, mai autorizzazione. SUPERSEDED è storico: non rilanciare né contare come lavoro nuovo. CONFLICT, RECONCILE_CLAIM e RECONCILE_DISPATCH richiedono riconciliazione, anche per revisioni precedenti; UNREGISTERED e PAUSED non autorizzano avvii. Controllare anche claim concorrenti e revisione più recente immediatamente prima del dispatch; la vista non è un lock.
- Gli aggiornamenti operativi significativi, anche se provenienti dal supervisore o da un esecutore, richiedono il formato H24/1 dell'interfaccia ufficiale. Un esito tecnico da consegnare ha una chiave nuova e non conflittuale, checkpoint verificato e residuo concreto; ACK, decisioni, rapporti periodici e semplice chiusura del turno non sono nuovi incarichi. Riconciliare aggiornamenti non strutturati con l'autore autorizzato; non convertire automaticamente testo libero in autorizzazioni o eventi di risveglio. Non reinviare consegne equivalenti.
- Distingui rilevazione (comment_id e richiesta registrata), ricezione (ricevuta), risveglio da inattivo (evidenza temporale indipendente del nuovo turno, trigger associato, non sovrapposto a turno programmato/manuale), decisione correlata, prenotazione, avvio reale con ref esecutore verificata, risultato e ritorno verificati. RECORDED_COMPLETION indica solo registrazione di un completamento, non prova indipendente né avvio autonomo. Una ricevuta accettata non è un risveglio. Non sommare dispatch manuali ai risvegli automatici.
- Usa i controlli 5m/30m già esistenti, senza timer nuovi. Per il passaggio da test a live occorre prova completa con un evento autorizzato, un solo risveglio da inattivo e un incarico realmente avviato e riconsegnato; non attivare progetti reali per test, non inventare metadati o righe di prova, non ripetere una prova già consumata. Se la piattaforma non consente questa evidenza, dichiarare BLOCCATO. Nessuna automazione di invio UI.

## Lettura e rollback
```sql
SELECT audit_state,COUNT(*) AS n FROM h24_handoff_audit_v1 GROUP BY audit_state;
SELECT request_key,latest_revision,audit_state,receipt_state,dispatch_evidence FROM h24_handoff_audit_v1 WHERE recorded_status='pending';
SELECT COUNT(*) AS n FROM h24_halfhour_dispatch;
SELECT mode FROM h24_handoff_wake_control;
```
Il conteggio della tabella di conferma non costituisce da solo una prova di risveglio da inattivo. Interpretare ciascuna evidenza separatamente. Rollback della sola vista, dopo verifica delle dipendenze: DROP VIEW h24_handoff_audit_v1; nessuna cancellazione di righe.

## SQL installato (riletto da D1)
```sql
CREATE VIEW h24_handoff_audit_v1 AS
WITH latest AS (
  SELECT project_id, source_ref, task, MAX(revision) AS latest_revision
  FROM h24_handoff_request GROUP BY project_id, source_ref, task
)
SELECT r.request_key, r.project_id, r.source_ref, r.task, r.revision,
  l.latest_revision, r.comment_id, r.status AS recorded_status,
  r.conflict, p.mode AS policy_mode,
  CASE
    WHEN p.mode IS NULL OR route.source_ref IS NULL THEN 'UNREGISTERED'
    WHEN r.conflict<>0 THEN 'CONFLICT'
    WHEN d.state IN ('reserved','running','uncertain') THEN 'RECONCILE_DISPATCH'
    WHEN r.status='claimed' THEN 'RECONCILE_CLAIM'
    WHEN r.revision<l.latest_revision THEN 'SUPERSEDED'
    WHEN p.mode<>'active' THEN 'PAUSED'
    WHEN r.status='decided' THEN 'DECIDED'
    WHEN r.status='pending' THEN 'PENDING_REVIEW'
    ELSE 'UNKNOWN'
  END AS audit_state,
  r.outcome, r.decision_id, r.decided_at,
  w.receipt_state, w.received_at,
  r.dispatch AS reported_dispatch, d.state AS recorded_dispatch_state,
  d.native_ref AS executor_ref, d.status_at AS executor_status_at,
  CASE WHEN d.state='completed' AND NULLIF(TRIM(d.native_ref),'') IS NOT NULL
       THEN 'RECORDED_COMPLETION'
       WHEN d.state='running' AND NULLIF(TRIM(d.native_ref),'') IS NOT NULL
       THEN 'RECORDED_RUNNING'
       WHEN d.state IS NOT NULL THEN 'REVIEW_'||UPPER(d.state)
       ELSE 'NO_REGISTERED_DISPATCH' END AS dispatch_evidence
FROM h24_handoff_request r
JOIN latest l ON l.project_id=r.project_id AND l.source_ref=r.source_ref AND l.task=r.task
LEFT JOIN h24_project_policy p ON p.project_id=r.project_id
LEFT JOIN h24_handoff_route route ON route.source_ref=r.source_ref AND route.project_id=r.project_id
LEFT JOIN h24_handoff_wake_outbox w ON w.request_key=r.request_key
LEFT JOIN h24_handoff_dispatch d ON d.request_key=r.request_key;
```

## Verifica
Test SQLite isolato, 13 assert superati: due progetti fittizi, task omonimo, isolamento della fonte, pausa, conflitto, duplicato, claim, dispatch incerto, supersessione, ricevuta distinta da avvio, completamento registrato e nessuna mutazione di record. Nessun test sintetico su dati reali. Readback D1 effettuato. Integrazione nei prompt e prova end-to-end da verificare separatamente: non dichiarare l'intero automatismo operativo.
