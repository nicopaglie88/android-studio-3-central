# Riproduzione R6: incarico arrivato dopo l'avvio

Prova del Worker originale del backup R6 su SQLite in memoria e richieste locali `Request` con chiavi effimere. Nessuna chiamata a Cloudflare, nessun servizio Windows configurato o avviato. La prova applicativa della stessa istanza Windows resta separata.

1. In una directory temporanea, verificare SHA-256 del backup privato R6: `87b7924def0bdf3447bde5551c3f2b0ff18e8880015a4e293316dc023795a494`.
2. Estrarre solo `verify-v2-integration.mjs`, `worker-v2.mjs` e `migration.sql`; copiare il test in `verify-r6-late-arrival.mjs` e aggiungere il seguente blocco in coda. Avviare con Node 24.
3. Il job tardivo risulta pronto, ma col precedente ID l'API risponde 409; senza un ID preassegnato risponde 400; con l'ID esatto del lavoro tardivo risponde 200. Quindi un loop del servizio, da solo, non basta: il runner deve ricevere o acquisire un nuovo incarico autorizzato tramite CORE. Non allentare la guardia esistente del TEST.

```js
const late = 'H24-V6-LATE-ARRIVAL-OFFLINE';
db.prepare("INSERT INTO h24_v6_test_broker_job_v2(task_ref,artifact_sha256) VALUES (?,?)").run(late,sha);
db.prepare("INSERT INTO h24_v6_test_broker_outbox_v2(task_ref,state) VALUES (?,'send_uncertain')").run(late);
let lateAck=0;
await worker.queue({queue,messages:[{id:'offline-late-id',body:{kind:'v6-service-ready-v2',task:late,sha256:sha},ack(){lateAck++},retry(){throw Error('test retry')}}]},env);
assert.equal(lateAck,1);
assert.equal(db.prepare("SELECT state FROM h24_v6_test_broker_job_v2 WHERE task_ref=?").get(late).state,'ready');
const oldLease=await worker.fetch(req(lease,body),env,ctx);
assert.equal(oldLease.status,409);
const discovery=await worker.fetch(req(lease,{}),env,ctx);
assert.equal(discovery.status,400);
const exact=await worker.fetch(req(lease,{task_id:late}),env,ctx);
assert.equal(exact.status,200);
assert.equal((await exact.json()).task_id,late);
console.log('PASS reproducer: late job ready; old task returns 409, discovery without task ID returns 400, exact late ID returns 200.');
```
