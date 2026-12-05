# Avvio — Android Autonomous Software Studio 3.0 / STUDIO-3.0-H24-r2

## 1. Progetto ChatGPT
Applica `ISTRUZIONI_PROGETTO.txt` corrente e `FONTI.md`, `PROTOCOLLO_OPERATIVO_CENTRALE.md`, `H24_INTERFACCIA.md`. Allegati snapshot: verifica main e revisione. Conserva storico fuori dalle fonti attive. Apri una Chat normale, chiamala CHAT MADRE — Project Manager e scrivi `CHAT MADRE` (oppure `RIPRISTINA DIREZIONE` per un progetto già avviato). Non attivare Work durante l'inizializzazione.

## 2. Repository
La Chat madre deve prima verificare accessi, app esistenti e strutture. Per ogni repository pertinente integra `AGENTS.md` nella radice, preservando eventuali istruzioni già esistenti, e copia la versione approvata del protocollo nella radice. Adatta i modelli in `templates/` solo dove mancano registri equivalenti. STUDIO_INDEX.md va in un registro centrale condiviso, PROJECT_STATE.md nel repo dell'app. Usa GitHub Issues per incarichi. Non caricare segreti.

## 3. CI Android (GitHub.com)
Il modello è per progetto nativo Gradle con wrapper alla radice, modulo `app`, variante `debug`, JDK 17 e runner Ubuntu ospitato da GitHub. Non è universale: verifica AGP/Gradle/JDK/SDK, modulo, flavor, posizione wrapper e output APK; installa SDK/NDK mancanti in modo controllato. Per Flutter/React Native o monorepo adatta build e percorsi. Conserva workflow esistenti e verifica le action; per produzione pinna a SHA completi verificati e applica le policy del repo. Copia `.github/workflows/android-ci.yml` solo dopo review. Il workflow deve essere presente sulla branch predefinita per l'avvio manuale da Actions.

- In Settings > Secrets and variables > Actions > Variables puoi impostare `ANDROID_CI_JDK` e `ANDROID_CI_MODULE` (per esempio `mobile/app` con percorso Gradle corrispondente; adatta manualmente per mappature non standard).
- Verifica quote, budget e runner. Di default la CI esegue job solo su avvio manuale. Actions > Android CI - debug > Run workflow: seleziona branch e conferma solo dopo autorizzazione ai consumi. Dopo una prima run riuscita, abilita `ANDROID_CI_AUTO=true` solo se desiderato: build sui push rilevanti alla branch predefinita. Il workflow può mostrare run saltate per altri push.
- La pipeline esegue lint, test unitari e assembleDebug. Se riuscita, rende disponibili APK in Artifacts; conserva i rapporti disponibili anche in caso di fallimento. Timeout 30 minuti, annullamento della run precedente sullo stesso ref, conservazione 7 giorni. Questi sono limiti operativi, non garanzie di costo zero.
- Debug APK firmato con chiave debug del runner: potrebbe non aggiornare una installazione firmata con una chiave diversa. Non disinstallare senza verificare backup dati. Firma release e pubblicazione richiedono configurazione separata e consenso. Non include test UI/emulatore o Android Auto fisico. Non considera automaticamente superati test mancanti.

## 4. Uso quotidiano
Chat madre: richieste ordinarie. Quando ricevi `PASSA A WORK/CODEX`, apri la modalità indicata e incolla il comando con repo e ID. Dopo il rapporto usa H24_INTERFACCIA.md nei progetti H24; Eufemio legge e decide nel registro. RIENTRO resta fallback manuale quando la riattivazione non è supportata. `RISPARMIO` riduce il ricorso a modalità avanzate; `NORMALE` ripristina la politica ordinaria.

## 5. Stato della consegna
Questo pacchetto contiene modelli e istruzioni, non una CI installata. Riallineamento documentale: non prova build, test o collegamento H24/1 completo. La prima esecuzione reale deve verificare prerequisiti e risultati. I nomi e percorsi possono essere adattati senza cambiare la funzione del protocollo; non sostituire dati esistenti alla cieca.

Riferimenti tecnici ufficiali:
- https://docs.github.com/en/actions/tutorials/build-and-test-code/java-with-gradle
- https://github.com/actions/checkout
- https://github.com/actions/setup-java
- https://github.com/actions/upload-artifact
- https://developers.openai.com/cookbook/examples/codex/iterating-development-workflows-with-codex

## 6. Sincronizzazione
Leggi FONTI.md e revisione GitHub. Aggiorna copie Drive e fonti ChatGPT dopo ogni revisione; verifica contenuto/versione. Chat locali richiedono checkout/istruzioni esplicite. Per H24 controlla issue autorizzata, policy e decisioni correnti.

## Norma condivisa H24-U1
H24_UNIVERSALE.md è obbligatorio. Collega ogni progetto autorizzato mediante registro e adapter esistente; non clonare timer, prompt o motori. Aggiorna fonti, istruzioni e procedure di ripristino in modo verificato; le copie storiche non prevalgono.
