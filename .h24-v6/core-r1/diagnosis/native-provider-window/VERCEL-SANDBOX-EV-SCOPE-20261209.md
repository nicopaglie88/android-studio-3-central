# Backend Linux opzionale: Vercel Sandbox

Prova diretta in ambiente temporaneo, non avvio CORE. Nessun deploy o modifica del progetto; nessun dispositivo, account sanitario, build, credenziale o traffico applicativo. Un vCPU, zero route pubbliche, firewall deny-all, persistenza disattivata. Il perimetro di piano non dispone di Pro/Enterprise secondo API; Hobby senza eccedenze fatturate secondo [documentazione ufficiale](https://vercel.com/docs/sandbox/pricing). Questo non è un contatore disponibile per la coda H24.

- Sessione `sbx_qGwdDWPhRtoSnRBpC3n6HxOg3o0v`, comando `cmd_1d59d0fe283443e7a02b3ee7cce4`, exit 0, durata comando 75 ms e sessione 13714 ms; readback nativo. Sessione arrestata esplicitamente e riletta `stopped`; nessuno snapshot persistente richiesto. CPU attiva misurata 1292 ms.
- Rilettura del baselining da byte effettivi: 19 asset, 18 riferimenti del service worker riconciliati. Il service worker usa la radice della cache e cancella le altre cache della stessa origine; percorsi distinti sullo stesso host non sono un isolamento sufficiente. Per Evo2 si raccomanda origine distinta soltanto dopo autorizzazione, verifica degli accessi e compatibilità passkey. Stabile preservata. La prova non implica funzionamento runtime Android, collaudo utente o rollout.
- L'inventario eventi accessibile non espone un completamento nativo del comando. Sessione + comando + SHA sono leggibili; l'avvio CORE autenticato e il ritorno immediato restano da collegare. Non sostituire il callback Workers AI, né introdurre un timer.

Output nativo (SHA-256 ricalcolata sui byte della prima riga):

```text
{"archive_sha256":"6bf9ffd2ad056e7294776261bb597f61f40524a2edf22ddf88abe04f57f4eee2","cache_name":"evoluzione-shell-v01137","conclusion":"same-origin path alone is insufficient; separate origin candidate only; review login and passkey before any switch","flags":{"all_sw_shell_paths_present":true,"legacy_version_script_inserted_by_worker":true,"other_same_origin_caches_deleted":true,"root_navigation_cache":true,"service_worker_registered":true,"uses_passkeys":true},"manifest_version":"0.11.32","shell_paths":18,"verified_files":19}
RESULT_SHA256 957f641b006071330c94949af7fcae70620b00da745ba93413d148609aa962af
```
