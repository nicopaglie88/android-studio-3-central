# MG3 LAB17: quattro avanzamenti veri su copia privata

Origine: [consegna H24/1 rev.18](https://github.com/nicopaglie88/android-studio-3-central/issues/9#issuecomment-7516756237), [decisione storica](https://github.com/nicopaglie88/android-studio-3-central/issues/9#issuecomment-7517762564), eccezione specifica confermata da Nico: Sentinel_6bc6273931f88191a7af959a323ec9c5. Le chiavi 80–83 sono quattro passi derivati dalla stessa consegna, non quattro nuovi messaggi delle Chat Madri. Nessun rinnovo di pause, route o permessi canonici.

Base LAB17 esatta SHA-256 `39ab5aa1867bd142b4fd5cdd4f91e781f33caf0996abfaeb693c11137a90aa88`. RC4 Play è diverso in tre file chiave e non è stato toccato. Applicare le quattro patch in ordine su una copia immutata di LAB17; l'applicazione è stata riprodotta con git apply su una nuova estrazione. Sono passati **21 test unitari offline**, zero failure/errori, e **4 test** del motore di patch/coda. Nessun APK/AAB, dispositivo, Android Auto reale, chiamata al provider, deploy app, pubblicazione o installazione. API di riferimento [Android for Cars](https://developer.android.com/reference/kotlin/androidx/car/app/Screen) e [Open-Meteo](https://open-meteo.com/en/docs).

Candidato CORE privato **TEST**: run `H24-MG3-LAB17-80-83-1796770844`, Worker `0338801c-4bac-44f4-8d0e-2475433f32e8`. Un solo innesco nativo, ogni lavoro ha ricostruito e persistito i file effettivi col relativo hash e solo poi generato il successore. Verifica indipendente delle 4 ricevute e degli hash di ogni prodotto. 3 passaggi automatici, nessuna duplicazione o intervento fra i quattro. Consumo accettato entro quota Free già esistente (65 operazioni Queue dell'account prima del test), nessuna nuova risorsa o spesa. Gate TEST disarmato, route/preview off e precedente Worker ripristinato. CORE di produzione non ha questa corsia: non dichiararlo operativo per ingest/dispatch automatico delle Chat Madri.

| Passo | Risultato | Claim | Queue ID | SHA-256 ricevuta |
|---|---|---|---|---|
|80|[Tap e dettaglio](80.patch)|da7577e8-a63a-4b46-949f-b4e8451502ed|fb104cafc49863d00ad46128c095c2e1|7f713deaf7e1c5618654283e0194663f7b5bc1b39a17be7ad9501bc449f16a90|
|81|[Sessione condivisa](81.patch)|b951d58e-ede3-4bdc-8d80-235308eaca22|95becf3607513adfa508bd6edbae5884|0bd32d9cd0c7b9864232f2c211174a11b2efe85708c4eb911ecd93344ec47f48|
|82|[Aggiornamento dati](82.patch)|c65cfa25-3f18-49cb-bf96-daa9af4471da|3dedb7aad4aec749e5c0b9b0c203e370|23c5a68c1b3929f2c9f352b997c9990ce58e1420b777dc5d24f1b797d848f265|
|83|[Campi orari Open-Meteo](83.patch)|dbb0c56d-a190-42d8-9433-5f881381784d|2869a78047eea07673d2155cc6e10990|4a6d09713c10ec1d63d28ab13f89d3837a31ea5c8e94cf6ef15736fc0099e854|
