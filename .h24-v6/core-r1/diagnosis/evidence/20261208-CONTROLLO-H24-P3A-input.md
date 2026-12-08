# CONTROLLO_H24 · P3A rev. 3 · interazioni offline

Incarico diretto di Nico Sentinel_18d753f7ae98819195c610321e90ec49; proseguimento della decisione #7491283045. Esecuzione diretta in browser Chromium headless, su dati demo, non partenza automatica Staffetta e non collaudo Android.

- APK pilota originale SHA-256 `e06ba130ab32d04d05ad8e7d51f119cda58a82d7b412f80d20395c490da1a085`; asset estratto SHA-256 `66cd77b33b81f7115c5d83a6ec34386477be5cddb245a6e63cc2d9ac0fa55036`.
- Asset candidato della patch P3A [checkpoint](https://drive.google.com/file/d/16WDwBoGAxRxY0uNcVbm2xuzbLLEST5yw/view), SHA-256 `c7e8985984067a29a2251282dff5cdd49ebe88ff8129072dffe1b62c226f8ae4`.
- Accessibilità aggiuntiva rispetto al precedente controllo visivo: invio reale da tastiera, focus, albero di accessibilità, sequenza touch del browser, confronto col medesimo asset incluso nell'APK senza ricompilarlo. In entrambi exit 0 e 7 controlli; sul candidato il bersaglio del dettaglio è cresciuto da 34 a 44 pixel CSS. La prova non attesta TalkBack, Android WebView o connessioni live.
- Riproduzione: estrarre assets/index.html dall'APK; aprire localmente i due HTML con viewport mobile 360×800, emulazione touch, rete esterna disattiva. Con Tab controllare il primo focus; Enter aggiorna solo demo; Tab porta al filtro; tap su summary apre e richiude. Confrontare i nomi accessibili, la regione status, scrollWidth, altezza del summary e risorse caricate.
- P3A resta bloccato sulla prova Android/WebView con accessibilità e interazione. Nessuna nuova build, installazione, permesso, feed live o costo. Non sblocca P3B/P3C.

Uscita dei due controlli, APK e candidato nell'ordine:
```text
{
  "tests": [
    "4 schede demo alla prima apertura",
    "focus visibile sul primo controllo",
    "refresh da tastiera aggiorna solo la demo",
    "filtro raggiungibile da tastiera",
    "tap apre e richiude il dettaglio",
    "nomi accessibili e regione di stato presenti",
    "nessun overflow o risorsa di rete nel caso provato"
  ],
  "metrics": {
    "width": 360,
    "scroll": 360,
    "detailHeight": 34,
    "network": 0
  }
}
{
  "tests": [
    "4 schede demo alla prima apertura",
    "focus visibile sul primo controllo",
    "refresh da tastiera aggiorna solo la demo",
    "filtro raggiungibile da tastiera",
    "tap apre e richiude il dettaglio",
    "nomi accessibili e regione di stato presenti",
    "nessun overflow o risorsa di rete nel caso provato"
  ],
  "metrics": {
    "width": 360,
    "scroll": 360,
    "detailHeight": 44,
    "network": 0
  }
}
```
