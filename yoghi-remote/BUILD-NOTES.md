# Note di build — Yoghi Remote

- 3.1 (versionCode 4): sblocco con segno 3x3. La run CI n. 4 sul commit del
  lotto 3.1 e' fallita in configurazione per HTTP 429 (Too Many Requests)
  di Maven Central sulle dipendenze del buildscript — errore transitorio
  di rete, nessun errore di codice. Questo file serve anche a ritriggerare
  la build sul branch `remote` (il workflow filtra sui path yoghi-remote/**,
  un commit vuoto non lo innesca).
