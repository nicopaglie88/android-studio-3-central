package it.evoluzione.evo4.ui.prove

/**
 * CHECKLIST DI VERIFICA REMOTA DELLE NOVITA' 784-964 (passo 475,
 * estesa ai passi 478, 480, 481, 482, 483, 484, 485 e 492, al lotto 509 con le novita' 816-822 e misure corpo, al lotto 512 con le novita' 825 (innesco storico CORPO dai lotti 510/511), al lotto 529 con le novita' 826 (rinnovo sessione su Aggiorna, ripartenza monitoraggio, LED coerenti col valore, lotti 514-517), 835 (Home torna a oggi, import PDF veri, lotti 518-521) e scelta giorno (scheda teorica e cambio giornata, lotti 527/528) e al lotto 537 con le novita' 838 (nome scheda dal file PDF, lotto 531; ripartenza monitoraggio senza crash e registro con catena cause, lotto 532), 839 (elimina scheda con conteggi per scheda, lotto 533; reset data Diario alla ripresa, lotto 534) e 840 (avvio PESI con scelta unica manuale/giornata, lotto 535; apertura scheda con pausa, pesi e storico per esercizio, lotto 536) e al lotto 541 con le novita' 841 (eliminazione seduta con propagazione, lotto 539; eliminazione giornata esplicita ed elimina scheda anche dalla lista, lotti 539/540; peso diretto numerico in seduta, lotto 540) e al lotto 548 con le novita' 846 (guardia prerequisito permesso prima dell'avvio del monitoraggio, rinvio con restart_pending e startForeground protetto, lotto 544) e 848 (fix raddoppio import PDF sul file vero nuova.pdf, lotto 545; motore dispendio completato con riscontro Katch-McArdle e vita opzionale nel profilo, lotto 546; Home dal motore in tempo reale con obiettivo Diario automatico, lotto 547 — voci 848 preparate per la build che le contiene) e al lotto 552 con la novita' 850 (profilo con altezza 169 cm precompilata e confermata da Nicola, lotto 550; check motore/dashboard allineati ai valori reali, lotto 551 — voce 850 preparata per la build che la contiene) e al lotto 559 con la novita' 856 (CORPO che si aggiorna da Neon: sorgente remota del repository e del worker con sessione risolta e rinnovata a ogni lettura, lotto 558 — voce 856 preparata per la build che la contiene) e al lotto 561 con la novita' 857 (Home: solo CORPO usa l'ultimo valore, le altre sezioni mostrano solo il giorno in vista, lotto 560 — voce 857 preparata per la build che la contiene) e al lotto 588 con le novita' 872 (pacchetto Dashboard: pagina dal tasto centrale, Prossima azione in Allenamento, obiettivi macro modificabili, lotti 582-584) e 873 (foto etichetta nutrizionale in chat, lotti 585/586; celle Peso/Passi/Distanza della Dashboard toccabili verso il dettaglio, lotto 587 — voci 873 preparate per la build che le contiene) e al lotto 734 con il riallineamento alla build 964 (voci NOV-964 per Diario forma corrente E21/E23, Gemini sul testo E20/E27, superfici essenziali E40, rinvio FGS E42, motore energia E43/E44/E45, FCmax Tanaka E46; attesi NOV-802 e NOV-885 corretti sulle forme correnti); preparazione alla
 * prossima sessione remota concordata sul S25).
 * - elenca SOLO le novita' chiuse su host nelle release 784-964 che
 *   restano dichiarate «non provate» nel cancello di release: cosa
 *   guardare a vista sul dispositivo e cosa deve risultare;
 * - una voce risulta verificata SOLO se il suo id viene dichiarato
 *   esplicitamente dal chiamante dopo la vista reale: id fuori
 *   checklist rifiutato conteggiato, duplicato esatto rifiutato
 *   conteggiato, mai una voce presunta verificata;
 * - la checklist preparata non verifica nulla da sola: con zero
 *   dichiarazioni, verificate = 0 e lo stato lo dichiara.
 * Nessuna rete, nessun Android API in questo file.
 */

data class RemoteNoveltyItem(
    val itemId: String,
    val release: String,
    val title: String,
    val whatToCheck: String,
    val expected: String,
)

val RemoteNoveltiesChecklist: List<RemoteNoveltyItem> = listOf(
    RemoteNoveltyItem(
        itemId = "NOV-784-LED",
        release = "EVO4-784",
        title = "Freschezza solo a LED in Home",
        whatToCheck = "Aprire Oggi e guardare le sezioni CORPO, ATTIVITA', SALUTE, SONNO, DIARIO",
        expected = "Accanto a ogni dato solo un LED piccolino verde (aggiornato) o rosso (fermo/mai arrivato); nessuna scritta di freschezza e nessun testo colorato; dato mai arrivato = riga breve con LED rosso",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-784-DATA",
        release = "EVO4-784",
        title = "Navigazione per data in Home",
        whatToCheck = "Usare le frecce del selettore data e il tocco sulla data (scelta giorno), poi tornare a oggi",
        expected = "La dashboard mostra valori e LED del giorno scelto, mai i valori di oggi su un altro giorno; la freccia avanti si ferma a oggi; il pulsante Oggi compare solo guardando un altro giorno",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-785-BARRA",
        release = "EVO4-785",
        title = "Barra inferiore fluttuante stile EVO 2.0",
        whatToCheck = "Guardare la barra in basso in Home e far scorrere la pagina sotto di lei",
        expected = "Barra sollevata dal bordo, angoli arrotondati, mai coperta dalla barra di navigazione di sistema, resta ferma mentre la pagina scorre, etichette intere su una riga (Allenamento compresa)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-786-FETCHER",
        release = "EVO4-786",
        title = "Stato fetcher con ultima lettura grezzi in Evoluzione",
        whatToCheck = "Aprire Altro > Evoluzione e leggere lo stato Google Health",
        expected = "Lo stato dichiara l'ultimo aggiornamento dati solo da un giro reale di questa sessione; senza giro dichiara che l'ora dell'ultimo dato non e' nota, mai un istante inventato",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-787-ANALISI",
        release = "EVO4-787",
        title = "Dettaglio analisi tecnica in Evoluzione",
        whatToCheck = "In Evoluzione cercare la card ANALISI TECNICA",
        expected = "Card presente con verdetto e righe tecniche dai dati locali; senza dati locali una sola riga breve che dichiara l'analisi non calcolabile, mai un verdetto inventato",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-788-WIDGET",
        release = "EVO4-788",
        title = "Widget alimentato dalla Home dashboard",
        whatToCheck = "Guardare il widget in home del telefono dopo aver aperto Oggi con dati aggiornati",
        expected = "Il widget mostra i passi solo se in dashboard sono di oggi con LED verde; con LED rosso o altro giorno selezionato il widget non viene alimentato da questa via",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-790-BARRA",
        release = "EVO4-790",
        title = "Barra globale rifinita in ogni schermata",
        whatToCheck = "Aprire Allenamento, Diario, Altro e una schermata secondaria e guardare la barra",
        expected = "Barra presente e funzionante in ogni schermata, un po' piu' bassa, un pelo trasparente, un po' piu' stretta; navigazione tra le voci senza schermate bloccate",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-790-OFF",
        release = "EVO4-790",
        title = "Ricerca Open Food Facts automatica con lista",
        whatToCheck = "Nella chat alimenti scrivere un cibo assente dal database locale (es. un prodotto mai salvato) con la quantita'",
        expected = "La ricerca parte in automatico e mostra una lista di risultati reali selezionabili (nome, marca, kcal e macro per 100 g); il risultato scelto si applica con la quantita' scritta; un guasto di rete si dichiara come ricerca non riuscita, mai come non trovato",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-791-DISTANZA",
        release = "EVO4-791",
        title = "Ultima riga raggiungibile in ogni schermata",
        whatToCheck = "In una schermata secondaria lunga (es. Diario o Storici) scorrere fino in fondo",
        expected = "L'ultima riga si legge per intero sopra la barra fluttuante, mai coperta, in ogni schermata e non solo in Home",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-793-CHECKLIST",
        release = "EVO4-793",
        title = "Checklist di verifica remota consultabile in app",
        whatToCheck = "Aprire Altro > Checklist verifica remota, dichiarare una voce dopo averla guardata a vista, chiudere e riaprire la schermata",
        expected = "La schermata elenca tutte le voci con release, cosa guardare e atteso; la dichiarazione resta salvata alla riapertura; senza dichiarazioni lo stato resta 0 verificate, mai una voce presunta verificata dalla sola apertura",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-794-BARRA2",
        release = "EVO4-794",
        title = "Barra fluttuante allungata e risollevata",
        whatToCheck = "Guardare la barra in basso in Home e in una schermata secondaria",
        expected = "Le 5 voci entrano intere senza scorrimento orizzontale (Altro compresa, mai tagliata al bordo) e la barra sta un po' piu' sollevata dal bordo inferiore, sempre sopra la barra di navigazione di sistema",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-794-DIARIO",
        release = "EVO4-794",
        title = "Ricerca alimenti nel modulo del Diario",
        whatToCheck = "In Diario, nel modulo Aggiungi voce al pasto, scrivere un alimento nel campo Alimento e toccare CERCA ALIMENTO, poi scegliere un risultato",
        expected = "Parte la stessa ricerca della chat alimenti (prima database integrato/storico, poi Open Food Facts con lista selezionabile); il risultato scelto compila i campi del modulo scalati sulla quantita' scritta, modificabili a mano; un guasto di rete si dichiara come ricerca non riuscita, mai come non trovato",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-797-AGGIORNA",
        release = "EVO4-797",
        title = "Tasto Aggiorna per entrambi i canali in Evoluzione",
        whatToCheck = "In Evoluzione toccare «Aggiorna (Health Connect + server)» e leggere lo stato che compare",
        expected = "Parte subito la rilettura Health Connect sul telefono; lo stato dichiara onestamente che il segnalino server non e' ancora attivo (richiesta server NON registrata); mai «aggiornato» alla sola pressione del tasto",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-798-AGGIORNA-HOME",
        release = "EVO4-798",
        title = "Riga Aggiorna in Home al posto della striscia sync",
        whatToCheck = "In Home guardare la riga in alto dove prima c'era «Sync non collegata · dati locali sul telefono» e toccarla",
        expected = "La riga mostra «Zepp» da una parte e «Health» dall'altra separate da una barretta verticale corta, ed e' piu' stretta in verticale delle card; il contorno e' verde se entrambi i canali sono aggiornati, giallo se uno solo, rosso se nessuno, coerente con i LED delle sezioni; il tocco avvia l'aggiornamento manuale di entrambi i canali (stesso comando del tasto in Evoluzione); i distintivi sono testuali (Z arancio, H blu): le icone originali delle app Zepp e Google Health non sono asset del progetto",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-799-ESTENSIONE",
        release = "EVO4-799",
        title = "Checklist remota estesa alle novita' 784-799 (15 voci)",
        whatToCheck = "Aprire Altro > Checklist verifica remota e scorrere l'elenco fino in fondo",
        expected = "L'elenco mostra 15 voci in ordine di release, dalle novita' 784 fino a questa estensione della 799 compresa; le dichiarazioni gia' salvate per le voci 784-798 restano al loro posto; senza nuove dichiarazioni ogni voce resta NON verificata, mai presunta dalla sola apertura",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-801-CHAT-DIARIO",
        release = "EVO4-801",
        title = "Chat alimenti nel Diario visibile subito",
        whatToCheck = "Aprire il Diario e guardare in alto, sopra i pasti, appena la schermata si apre (anche con rete lenta)",
        expected = "La card «Chat alimenti» compare SUBITO all'apertura, costruita dai dati gia' sul telefono, con la sync storica dichiarata in corso; al termine della sync la card si aggiorna (testo di sync e dimensione catalogo) senza sparire ne' azzerarsi; un errore di sync lascia la card visibile con la dichiarazione onesta, mai il Diario senza chat",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-802-DIARIO6",
        release = "EVO4-802",
        title = "Diario: riepilogo a 6 pasti che sceglie il pasto (forma corrente E21/E23, riallineata al lotto 734)",
        whatToCheck = "Aprire il Diario: guardare il riepilogo pasti, toccare una riga pasto, poi provare la chat con «postworkout 50g farina avena»",
        expected = "Sotto «Oggi» e la riga calorie consumate/obiettivo stanno le sei righe pasto in ordine (Colazione, Postworkout, Pranzo, Spuntino, Cena, Prenanna) con somme per pasto e TOTALE GIORNATA intera sopra le barre di sistema; il pannello chat e' aperto subito sotto il riepilogo (forma corrente E21/E23: niente tasto «+ Aggiungi pasto» ne' modulo separato, superati); il tocco su una riga sceglie quel pasto per l'inserimento; la chat riconosce il pasto Postworkout e usa i 50 g scritti senza richiederli; nessun blocco informativo in testa alla chat (le fonti stanno sotto «Database e fonti ›» chiuso in fondo)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-804-DIARIO-INPUT",
        release = "EVO4-804",
        title = "Diario: ingressi chat a un tap (fotocamera, foto, microfono) e scanner barcode",
        whatToCheck = "Nel Diario aprire «+ Aggiungi pasto» e toccare una sola volta Fotocamera, Foto / screen e Microfono nella chat; poi da Lista pasti toccare Codice a barre e scansionare un prodotto",
        expected = "UN TAP solo: la fotocamera si apre subito (nessuna conferma intermedia), la foto scattata viene letta e il testo entra da solo nell'analisi della chat; Foto / screen apre subito il selettore immagini e vale lo stesso passaggio OCR-chat; Microfono avvia la dettatura in italiano e il testo va nel campo, modificabile prima di Analizza (se la dettatura non e' disponibile, la chat lo dichiara); lo scanner barcode si apre al primo tap e il codice letto parte subito in ricerca",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-812-HC",
        release = "EVO4-812",
        title = "Permessi Health Connect: la schermata di sistema si apre",
        whatToCheck = "In Evoluzione toccare «Concedi permessi Health Connect» e concedere i permessi nella schermata di sistema che si apre",
        expected = "La schermata di sistema dei permessi Health Connect COMPARE (sulla 811 il contratto tornava subito con insieme vuoto e nessuna schermata); dopo la concessione l'app dichiara la fonte collegata e l'import Health Connect viene eseguito; dalle Impostazioni di sistema, la voce dei permessi sanitari di EVO apre la schermata di spiegazione dell'app",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-816-PDF",
        release = "EVO4-816",
        title = "Scheda da PDF e registrazione palestra con pesi precedenti",
        whatToCheck = "In Schede importare il PDF della scheda e avviare una seduta; nella schermata Seduta inserire un peso con i tasti rapidi",
        expected = "L'import crea le giornate e gli esercizi del PDF con le pause; in seduta compare la riga dei pesi della sessione precedente a fianco e i tasti -/+ 2,5 kg modificano il peso della serie senza mai andare sotto zero",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-819-AGGIORNA-WORKOUT",
        release = "EVO4-819",
        title = "Tasto Aggiorna: richiesta ai fetcher e invio schede/sedute verificato",
        whatToCheck = "Con schede o sedute locali presenti, in Evoluzione toccare il tasto di aggiornamento manuale e leggere il testo di esito",
        expected = "Il testo dichiara la richiesta registrata per entrambi i canali e l'invio schede/sedute con verifica dei conteggi sul server; mai la parola aggiornato prima che i dati nuovi siano arrivati e letti in app",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-822-CANCELLAZIONI",
        release = "EVO4-822",
        title = "Cancellazioni schede/sedute propagate al server",
        whatToCheck = "Cancellare in locale una scheda o seduta gia' inviata, poi toccare Aggiorna in Evoluzione e leggere il testo di esito",
        expected = "La cancellazione viene propagata al server nello stesso giro (invio, poi cancellazioni, poi ripristino) e la voce cancellata NON ricompare dopo l'aggiornamento; con il locale completamente vuoto l'aggiornamento dichiara il blocco di protezione dello storico e non cancella nulla sul server",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-CORPO-STORICO",
        release = "EVO4-822+",
        title = "Misure CORPO: ultimo valore reale dallo storico completo",
        whatToCheck = "In Evoluzione avviare la sincronizzazione (tasto Aggiorna), poi aprire Oggi e guardare la sezione CORPO",
        expected = "CORPO mostra l'ultimo set reale della bilancia (grasso, muscolo, acqua, massa ossea, grasso viscerale) anche se vecchio di settimane, con LED rosso se oltre 7 giorni; una pesata con composizione a zero non sostituisce mai l'ultimo valore reale; il peso di oggi resta con LED verde",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-825-AGGIORNA-STORICO",
        release = "EVO4-825+",
        title = "Tasto Aggiorna in Home: scarico storico e ricarica automatica",
        whatToCheck = "In Home toccare la riga Aggiorna (Zepp/Health), attendere la fine del giro senza cambiare schermata, poi leggere il testo di esito in Evoluzione",
        expected = "Al termine del giro la Home si ricarica da sola e la sezione CORPO mostra l'ultimo set reale della bilancia (grasso 31,7%, muscolo 51,7 kg, acqua 48,7%, massa ossea 3,1 kg, grasso viscerale 14) con LED rosso perche' vecchio di oltre 7 giorni; il testo di esito dichiara anche lo scarico storico da ottobre 2026, mai la parola aggiornato prima che i dati nuovi siano arrivati e letti in app",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-825-HOME-AUTOSYNC",
        release = "EVO4-825+",
        title = "Apertura Home: scarico storico automatico se CORPO e' vuoto o vecchio",
        whatToCheck = "Aprire l'app su Oggi senza passare da Evoluzione, con lo store locale CORPO vuoto oppure con l'ultimo set vecchio di oltre 7 giorni",
        expected = "La Home si mostra subito dai dati locali senza bloccarsi; lo scarico storico parte da solo una sola volta nella sessione e al termine la sezione CORPO si popola con l'ultimo valore reale per metrica e LED a tre bande (verde oggi, giallo 1-7 giorni, rosso oltre 7 giorni); con un set recente (entro 7 giorni) o senza sessione remota nessun giro parte",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-826-RINNOVO",
        release = "EVO4-826",
        title = "Sessione rinnovata da sola su Aggiorna e sync",
        whatToCheck = "Con sessione scaduta (oltre un'ora dall'ultimo accesso), toccare «Aggiorna» in Home senza aprire Account",
        expected = "La richiesta viene registrata dopo il rinnovo automatico della sessione; «serve l'accesso in Account» compare solo se il rinnovo fallisce davvero; mai un nuovo login chiesto per la sola scadenza",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-826-MONITORAGGIO",
        release = "EVO4-826",
        title = "Monitoraggio sessioni riparte da solo dopo aggiornamento app e riavvio",
        whatToCheck = "Con il monitoraggio attivo, installare un aggiornamento dell'app (o riavviare il telefono) e aprire Allenamento senza toccare «Avvia monitoraggio»",
        expected = "Il monitoraggio risulta attivo da solo e le sessioni automatiche tornano a essere rilevate; se il monitoraggio era fermo prima, resta fermo e dichiarato",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-826-LED-VALORE",
        release = "EVO4-826",
        title = "LED coerente col valore mostrato (N/D mai verde)",
        whatToCheck = "In Home guardare Sonno «Efficienza», Diario «Dispendio» e Attivita' «Kcal totali» quando il valore e' N/D o di un giorno diverso da passi e distanza",
        expected = "Un valore N/D ha sempre LED rosso, mai verde; il LED delle kcal segue la data del record kcal stesso, non quella di passi o distanza; i testi della schermata Aggiornamenti sono brevi e in linguaggio utente",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-835-DATA-HOME",
        release = "EVO4-835",
        title = "Home torna a oggi al ritorno in app e al cambio giorno",
        whatToCheck = "In Home navigare a ieri con le frecce, uscire dall'app e tornare; poi guardare la card Prossima azione mentre si guarda un giorno passato",
        expected = "Al ritorno la Home mostra OGGI, non il giorno lasciato selezionato; guardando un giorno passato la card si riferisce al giorno selezionato, mai a «oggi»",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-835-PDF-VERI",
        release = "EVO4-835",
        title = "Import PDF scheda sui file veri di gennaio",
        whatToCheck = "In Schede importare i due PDF veri della scheda di gennaio 2027 (Ottimizzata e Ipertrofia) scegliendo il file col selettore di sistema",
        expected = "L'import crea 4 giornate e 30 esercizi per ciascun PDF, con pause lette e serie a regime pieno; il riepilogo dichiara giornate ed esercizi creati; mai «nessun esercizio riconosciuto» su questi file",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-835-TEORICA",
        release = "EVO4-835",
        title = "Scheda teorica della giornata e cambio giornata da Home",
        whatToCheck = "In Home, dalla card Prossima azione aprire la scheda teorica della giornata proposta; poi usare «Cambia giornata», scegliere un'altra giornata e avviare la seduta con conferma",
        expected = "La teorica mostra in sola lettura esercizi, serie x ripetizioni, pause e pesi della giornata; cambiando giornata la teorica si aggiorna su quella scelta e la seduta registrata e' sulla giornata scelta, dichiarata nella seduta; la proposta resta un consiglio, mai un vincolo",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-838-NOME-SCHEDA",
        release = "EVO4-838",
        title = "Scheda importata col nome del file PDF scelto",
        whatToCheck = "In Schede importare un PDF col selettore di sistema e leggere il nome della scheda creata nell'elenco",
        expected = "La scheda porta il nome del file scelto (senza estensione .pdf), mai il nome fisso generico; con un nome non leggibile compare il ripiego dichiarato «Scheda importata»",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-838-MONITORAGGIO",
        release = "EVO4-838",
        title = "Ripartenza monitoraggio senza crash dopo aggiornamento",
        whatToCheck = "Con il monitoraggio attivo, installare l'aggiornamento alla 838 e aprire l'app; poi guardare il Registro diagnostica",
        expected = "L'app NON si chiude all'aggiornamento (crash 837 «Unable to start service SessionMonitorService» chiuso): il monitoraggio riparte da solo o alla prima apertura; un eventuale errore di ripartenza resta nel registro con la catena completa delle cause, mai un'uscita silenziosa",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-839-ELIMINA-SCHEDA",
        release = "EVO4-839",
        title = "Elimina scheda e conteggi per scheda nell'elenco",
        whatToCheck = "In Schede leggere il riepilogo di ogni scheda in elenco, poi eliminare una scheda non attiva con la conferma in due tocchi e, a parte, la scheda attiva",
        expected = "Ogni scheda dichiara «N giornate · M esercizi · S serie» (gli import si enumerano a vista: attesi 4/30 per ciascun PDF vero); l'eliminazione chiede conferma e rimuove la scheda; eliminando la scheda attiva, la prima restante diventa attiva, mai due attive insieme",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-839-DATA-DIARIO",
        release = "EVO4-839",
        title = "Diario torna a oggi alla ripresa",
        whatToCheck = "In Diario navigare a un giorno passato, uscire dall'app e tornare il giorno dopo (o con data cambiata)",
        expected = "Alla ripresa il Diario mostra OGGI, non il giorno lasciato selezionato (stessa regola della Home, recidiva 518 chiusa anche nel Diario); a pari giorno nessun reset",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-840-PESI-SCELTA",
        release = "EVO4-840+",
        title = "Avvio PESI: scelta unica manuale o giornata di scheda",
        whatToCheck = "In Allenamento, senza sessione attiva, toccare il quadrato PESI e guardare il dialogo che si apre",
        expected = "Un unico punto di scelta: prima «Sessione libera (manuale)», poi le giornate della scheda attiva in ordine con la proposta di oggi marcata e i conteggi esercizi/serie; libera avvia la sessione manuale, una giornata avvia la seduta su quella giornata; senza scheda attiva resta solo la libera, mai giornate inventate",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-840-SCHEDA-DETTAGLIO",
        release = "EVO4-840+",
        title = "Apertura scheda: pausa in riga, campo pausa e storico per esercizio",
        whatToCheck = "Aprire una scheda nell'editor e leggere le righe esercizio; aggiungere un esercizio col campo «Pausa (s)»; sotto una riga guardare lo storico",
        expected = "Ogni riga mostra nome, serie x ripetizioni, pausa in secondi, peso e note (la pausa non resta nascosta nei dati); il modulo di aggiunta accetta la pausa in secondi; sotto ogni esercizio compaiono le ultime sedute completate con quel esercizio (solo serie completate, piu' recente prima, mai eseguito = nulla mostrato)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-841-ELIMINA-SEDUTA",
        release = "EVO4-842+",
        title = "Eliminazione seduta con conferma",
        whatToCheck = "Aprire una seduta e usare «Elimina seduta», confermare col secondo tocco e guardare la lista Allenamento; poi premere «Aggiorna» in Home",
        expected = "La seduta sparisce dalla lista e non ricompare dopo l'aggiornamento (cancellazione propagata); senza conferma la seduta resta; mai cancellazioni al primo tocco",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-841-ELIMINAZIONI-SCHEDE",
        release = "EVO4-842+",
        title = "Elimina giornata esplicita ed elimina scheda anche dalla lista",
        whatToCheck = "Nell'editor schede usare «Elimina giornata» con conferma; nella lista schede usare «Elimina scheda» su una riga con conferma",
        expected = "La giornata sparisce e le restanti si rinumerano senza buchi; la scheda sparisce anche eliminandola dalla lista (stessa conferma in due tocchi dell'editor); se era attiva, la prima restante diventa attiva, mai due attive",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-841-PESO-DIRETTO",
        release = "EVO4-842+",
        title = "Peso diretto numerico in seduta",
        whatToCheck = "In una seduta non chiusa scrivere un peso nel campo «Kg» di una serie (anche con la virgola) e premere «Applica kg»; provare anche un valore non valido",
        expected = "Il peso della serie diventa quello scritto, ripetizioni invariate; valore non valido o fuori intervallo non cambia nulla e non inventa valori; gli stepper +/-2,5 kg restano disponibili",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-846-FGS-GUARDIA",
        release = "EVO4-846",
        title = "Ripartenza monitoraggio senza crash: guardia permesso FGS health",
        whatToCheck = "Con il monitoraggio attivo, installare l'aggiornamento alla 846 e aprire l'app; poi guardare Allenamento e il Registro diagnostica",
        expected = "Nessun dialogo di crash all'aggiornamento (SecurityException FGS health della 841 chiusa): se il prerequisito permesso manca in quel contesto, l'avvio e' RINVIATO con segnale restart_pending e riparte alla prima apertura in foreground, mai tentato e mai un'uscita silenziosa; un errore dentro startForeground resta nel registro e il servizio si ferma pulito",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-848-PDF-DEDUP",
        release = "EVO4-848+",
        title = "Re-import PDF nuova.pdf senza raddoppio (4 giornate, 30 esercizi)",
        whatToCheck = "Eliminare la scheda doppia esistente, poi in Schede re-importare il file vero nuova.pdf e leggere il riepilogo della scheda creata",
        expected = "La scheda creata dichiara 4 giornate e 30 esercizi (mai 8/60): l'estrattore non emette piu' il testo due volte e il parser scarta giornate identiche duplicate; i PDF guida di gennaio restano 4/30 ciascuno",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-848-KATCH-VITA",
        release = "EVO4-848+",
        title = "Motore dispendio: riscontro Katch-McArdle e vita opzionale nel profilo",
        whatToCheck = "In Impostazioni guardare il campo «Vita cm (opzionale)» del profilo; in Home, sezione CORPO, cercare la riga «BMR Katch (riscontro)» con una composizione BIA reale presente",
        expected = "La vita e' opzionale: vuota resta non impostata e non viene mai precompilata; la riga Katch compare solo con BIA reale e motore attivo e dichiara il riscontro verso Mifflin, che resta il BMR del motore; senza BIA reale nessuna riga Katch e nessun valore inventato",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-848-HOME-MOTORE",
        release = "EVO4-848+",
        title = "Home dal motore in tempo reale e obiettivo Diario automatico",
        whatToCheck = "Con il profilo compilato, in Home guardare ATTIVITA' (Kcal consumate e Kcal presunte fine giornata) e DIARIO OGGI (obiettivo e Delta)",
        expected = "ATTIVITA' mostra «Kcal consumate» = BMR pro-rata fino a ora + attive e la riga «Kcal presunte fine giornata» (il totale server non e' piu' il valore in vista, resta riscontro in Evoluzione); DIARIO usa come obiettivo il presunto fine giornata e dichiara «Delta: presunto - assunte»; senza profilo/motore restano i valori precedenti dichiarati, mai numeri inventati",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-850-ALTEZZA-169",
        release = "EVO4-850+",
        title = "Profilo con altezza 169 cm precompilata (confermata da Nicola)",
        whatToCheck = "Aprire Impostazioni alla prima apertura dopo l'aggiornamento e guardare il campo Altezza del profilo; poi modificarlo o svuotarlo, salvare e riaprire",
        expected = "Alla prima apertura il campo Altezza mostra 169 (valore confermato da Nicola il 2026-12-25, mai i 179 della guida superata); un valore diverso salvato da Nicola resta intatto e non viene mai sovrascritto; il campo svuotato esplicitamente resta vuoto e non viene riprecompilato; anno di nascita, sesso e vita non sono mai precompilati; con anno/sesso compilati il motore Mifflin usa 169 (circa 1.756 kcal a 89 kg/39 anni, vicino al BMR misurato dalla bilancia)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-853-PROFILO-BOZZA",
        release = "EVO4-853+",
        title = "Campi Profilo e Impostazioni: il testo non salvato non sparisce piu'",
        whatToCheck = "In Impostazioni scrivere l'anno di nascita, poi toccare il campo Sesso e scrivere M, poi premere UNA volta «Salva profilo»; ripetere la prova con un campo obiettivo",
        expected = "Il testo digitato RESTA nei campi quando il focus passa a un altro campo (guasto della 852 chiuso: «1987» svaniva toccando Sesso); un solo «Salva profilo» persiste anno e sesso insieme e il motore kcal si attiva; stessa regola per i campi obiettivo, applicati solo a «Salva obiettivi»",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-856-CORPO-NEON",
        release = "EVO4-856+",
        title = "CORPO si aggiorna da Neon: lettura daily_values con sessione rinnovata a ogni giro",
        whatToCheck = "Dopo una pesata completa sulla bilancia, aprire l'app (o premere «Aggiorna») e guardare la sezione CORPO in Home; ripetere il giorno dopo con una nuova pesata",
        expected = "CORPO mostra l'ultimo set BIA reale arrivato su Neon (grasso, muscolo, acqua, ossa, viscerale e BMR della pesata piu' recente) con LED coerente; chiuso il guasto della 852 (CORPO fermo al set del 15/12 pur con il set del giorno completo su Neon): la lettura remota risolve la sessione a ogni giro e la rinnova se scaduta, non usa piu' la config fotografata all'avvio dell'app",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-857-HOME-GIORNO",
        release = "EVO4-857+",
        title = "Home: solo CORPO usa l'ultimo valore, le altre sezioni mostrano il giorno in vista",
        whatToCheck = "In un giorno senza allenamento guardare «Ore attive» in ATTIVITA' e «Respiro» in SALUTE; poi spostarsi col selettore di data sul giorno dell'ultima seduta e guardare le stesse voci e «Kcal totali»",
        expected = "Nel giorno senza allenamento «Ore attive» e' N/D (mai i minuti dell'ultima seduta, guasto visto il 2026-12-25: 3h50 di un altro giorno) e «Respiro» e' N/D se quel giorno non ha il dato; nella vista del giorno della seduta compaiono i SUOI minuti e le SUE kcal totali; solo CORPO/BIA continua a mostrare l'ultimo set reale con la sua banda LED (regola di Nicola 2026-12-25 13:30, lotto 560)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-858-DATA-TORNA",
        release = "EVO4-858+",
        title = "Selettore data Home: ritorno a oggi come pulsante «Torna a oggi»",
        whatToCheck = "In Home spostarsi col selettore su un giorno passato e guardare la riga della data; poi premere il pulsante e controllare la freccia avanti su oggi",
        expected = "Accanto alla data del giorno passato NON compare la scritta «Oggi» leggibile come etichetta di quel giorno (guasto visto il 2026-12-25 13:30 sulla vista 24/12): compare un pulsante «Torna a oggi» che riporta a oggi; la freccia avanti si disattiva su oggi e dal selettore non si puo' andare oltre oggi (lotto 562)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-859-CORPO-VISTA",
        release = "EVO4-859+",
        title = "CORPO in vista passata: ultimo set reale fino al giorno in vista",
        whatToCheck = "In Home spostarsi su un giorno passato senza pesata completa (es. un giorno con pesata a composizione zero o senza pesata) e guardare la sezione CORPO",
        expected = "CORPO mostra l'ultimo set BIA reale fino a quel giorno (mai N/D perche' il giorno esatto non ha il set, audit A7 del 2026-12-25; mai un set di un giorno successivo alla vista), con la banda LED calcolata sull'eta' del set rispetto al giorno in vista; le altre sezioni restano sul solo giorno in vista (lotto 563)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-872-DASHBOARD",
        release = "EVO4-872",
        title = "Pagina Dashboard dal tasto centrale della barra",
        whatToCheck = "Toccare il tasto centrale verde della barra inferiore e guardare la pagina che si apre; poi scorrere la barra fino in fondo",
        expected = "Si apre la Dashboard in UNA facciata senza scorrimento: riga Aggiorna, eventuale allenamento attivo, BILANCIO con delta atteso a fine giornata (dispendio presunto meno assunte) con etichetta DEFICIT/SURPLUS, macro assunti/obiettivo con barre, Peso/Passi/Distanza, minuti attivi a sole icone (cuore rosso cardio, manubrio verde pesi), Salute-Sonno compatto; in fondo alla barra scorrevole c'e' «+ Inserisci» dopo «Altro» e nessun pulsante flottante (lotti 582-584)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-873-ETICHETTA",
        release = "EVO4-873+",
        title = "Foto di etichetta nutrizionale nella chat alimenti",
        whatToCheck = "Nel Diario aprire la chat alimenti e inviare la foto di una tabella nutrizionale; poi scrivere solo la quantita' (es. «200 grammi di questo»); infine provare foto confezione + foto tabella in sequenza",
        expected = "La chat mostra SOLO la proposta pulita coi valori per 100 g dell'etichetta, mai il testo grezzo della foto; il messaggio di sola quantita' crea la voce nel pasto senza chiedere il nome (nome provvisorio «Da etichetta», niente salvataggio nel database senza nome); con il nome scritto, prodotto e valori si salvano nel database privato; confezione+tabella si fondono in un unico prodotto (lotti 585/586)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-873-DASHBOARD-TAP",
        release = "EVO4-873+",
        title = "Celle Peso, Passi e Distanza toccabili nella Dashboard",
        whatToCheck = "Nella Dashboard toccare a turno le celle Peso, Passi e Distanza",
        expected = "Peso apre il dettaglio Misura, Passi e Distanza aprono Oggi (sezione ATTIVITA'); ogni blocco della Dashboard porta al suo dettaglio, come da specifica approvata (lotto 587)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-876-DASHBOARD-DINAMICA",
        release = "EVO4-876+",
        title = "Dashboard dinamica MIX2: anello Bilancio, macro dentro, sparkline peso",
        whatToCheck = "Aprire la Dashboard dal tasto centrale (62dp, sollevato) e guardare il riquadro Bilancio e la griglia sotto",
        expected = "Il Bilancio ha sfumatura verde-blu, ANELLO con la percentuale del dispendio di oggi gia' consumata, DEFICIT/SURPLUS atteso in grande, barre Consumate/Assunte e le tre barre MACRO colorate DENTRO il riquadro (proteine azzurro, carboidrati giallo, grassi viola); il riquadro PESO mostra sparkline degli ultimi 7 giorni e chip del delta solo con almeno 3 pesate nella finestra, mai dati inventati; Minuti a icone cuore rosso/manubrio verde e Sonno-Salute compatto in griglia; tutto in UNA facciata (lotti 592/593)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-878-BLE-DIRETTO",
        release = "EVO4-878+",
        title = "Battito live in sessione da connessione diretta al Fitbit Air associato",
        whatToCheck = "Avviare una sessione di allenamento col Fitbit Air al polso e guardare la riga battito",
        expected = "Il battito arriva dalla connessione diretta al dispositivo associato (indirizzo salvato al primo collegamento); se il dispositivo non risponde, dopo i tentativi diretti e la scansione di riserva l'app dichiara «Fitbit Air non trovato» con l'indicazione di aprire Google Health per riattivare la condivisione — mai «ricerca in corso» senza fine (lotto 595)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-879-SESSIONE",
        release = "EVO4-879+",
        title = "Seduta in corso: ripresa dalle card in testa, annullamento a 0 serie, niente doppie attive",
        whatToCheck = "Con una seduta in corso aprire Allenamento e toccare la card in testa (o «Prossima azione»); avviare una seduta vuota e guardare il pulsante in fondo alla sua schermata; provare ad avviare di nuovo la stessa giornata",
        expected = "Le card in testa APRONO la seduta in corso; a 0 serie il pulsante dice «Annulla seduta» e con la conferma la seduta sparisce (la lista si aggiorna subito, senza fantasmi); aprire una seduta eliminata dichiara «Seduta non trovata» con Indietro; avviare la stessa giornata propone la ripresa della seduta esistente, mai una seconda attiva (lotto 597)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-879-AGGIORNAMENTO",
        release = "EVO4-879+",
        title = "Aggiornamento all'apertura e attesa attiva del tasto Aggiorna",
        whatToCheck = "Aprire l'app e guardare i dati; poi toccare «Aggiorna» in Home e restare nella pagina",
        expected = "All'apertura i dati si rileggono sul posto (Health Connect + Neon) e, se fermi oltre soglia, parte la richiesta ai fetcher; al tap su Aggiorna la riga mostra l'attesa e, quando i fetcher completano, i valori si aggiornano SUL POSTO senza chiudere e riaprire l'app; oltre 15 minuti la riga dichiara «ancora in arrivo», mai «aggiornato» senza dati letti (lotto 598)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-880-KCAL-TOTALI-HC",
        release = "EVO4-881+",
        title = "Kcal totali del giorno da Health Connect sul telefono (sistema EVO 2.0)",
        whatToCheck = "Concedere il nuovo permesso Health Connect «calorie totali» se richiesto, poi guardare la Home (sezione Attivita', motore spento) o il dettaglio del giorno e confrontare le kcal totali con quelle mostrate da Google Health/Fitbit per lo stesso giorno",
        expected = "Le kcal totali sono il totale Fitbit del giorno letto da Health Connect sul telefono (come in EVO 2.0), con LED di freschezza del giorno stesso; i giorni senza lettura Health Connect mostrano l'archivio server come riserva; il dispendio del Diario resta quello del motore (BMR calcolato + attive), distinto dal totale (lotto 602)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-883-BARRA-SCOMPARSA",
        release = "EVO4-883+",
        title = "Barra a scomparsa: auto-hide, maniglia e richiamo",
        whatToCheck = "Aprire la Dashboard e non toccare nulla per ~3 secondi; poi toccare il bordo inferiore (o scorrere verso l'alto dal bordo). In una pagina con scorrimento (Home/Diario), scorrere verso il basso e poi verso l'alto",
        expected = "Sulla Dashboard la barra scivola in basso e SCOMPARE dopo ~3 s: resta solo la linea-maniglia sottile centrata e i contenuti usano l'altezza piena; tocco sul bordo inferiore o swipe verso l'alto la fa RIAPPARIRE (e riscompare dopo ~3 s). Sulle pagine con scroll la barra si nasconde scorrendo in basso e riappare scorrendo in alto, visibile a inizio pagina (lotto 604)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-884-DASHBOARD-ARMONIOSA",
        release = "EVO4-883+",
        title = "Dashboard armoniosa: altezze uguali e Sonno-Salute senza accavallamenti",
        whatToCheck = "Aprire la Dashboard e guardare la griglia 2x2 sotto il Bilancio (screenshot remoto)",
        expected = "Peso e Passi-Distanza hanno la STESSA altezza, e Minuti attivi e Sonno-Salute hanno la STESSA altezza (niente spazio morto sotto Minuti); Minuti attivi mostra TRE righe nominate (Cardio rosso, Pesi verde, Ore attive) con valore a destra; Sonno-Salute mostra QUATTRO righe separate (Sonno, FC riposo, HRV, SpO2), ognuna su una riga sola con valore a destra, mai a capo e mai sovrapposte (lotto 605)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-885-ALLENAMENTO-PALESTRA",
        release = "EVO4-885+",
        title = "Allenamento ridisegnato: quadrati in cima, proposta unica, monitoraggio compatto",
        whatToCheck = "Aprire Allenamento (screenshot remoto): ordine della pagina, card proposta, riga monitoraggio, voce «Altro ›» in fondo (altre giornate, ultime sedute e Gestione stanno dietro di lei dal lotto 729/E40-b); in Schede guardare la riga esercizio e le azioni Elimina scheda",
        expected = "In cima i TRE quadrati PESI/CARDIO/CAMMINATA interi (CAMMINATA non tocca il bordo); UNA sola card proposta con etichetta «Prossima giornata della scheda» (mai «Oggi» con un altro nome-giorno), AVVIA e Cambia giornata alla stessa altezza su una riga; monitoraggio in una riga (LED + attivo/fermo + Avvia/Ferma), senza muro di testo tecnico; in fondo la sola voce «Altro ›», che apre altre giornate in righe compatte avviabili, ultime sedute e «Gestione: Schede e esercizi» (spostamento E40-b, lotto 729: nulla rimosso). In Schede: «rimuovi» intero su una riga e «Elimina scheda» presente UNA sola volta (lotti 607 e 609, correzioni G1/G2/G3/G6/G7)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-886-SEDUTA-PALESTRA",
        release = "EVO4-885+",
        title = "Seduta palestra: esercizio corrente, serie compatte, pausa e ultima volta",
        whatToCheck = "Aprire una seduta di scheda (screenshot remoto): testata, card dell'esercizio corrente, righe serie, completamento di una serie, lista A seguire e fondo pagina",
        expected = "Testata con data in italiano, barra di progresso e «n/N serie», riga viva con battito, tempo seduta e — dopo un ✓ — conto alla rovescia della pausa con +30s e Salta; esercizio corrente in card evidenziata con nome e contatore su righe separate (mai «appoggio0/3»), riga Target e riga Ultima volta (o «prima volta in EVO»); serie su UNA riga con stepper kg (±2,5) e reps (±1), tocco sul valore per l'inserimento diretto e grande ✓ tondo; kg/reps precaricati dall'ultima volta o dalla serie precedente; esercizi successivi compatti in «A SEGUIRE» toccabili; Chiudi seduta e Annulla affiancati con spazio libero sotto, mai coperti dalla barra (lotto 608, correzioni G4/G5)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-964-DIARIO-FASCIA",
        release = "EVO4-964",
        title = "Diario: pannello aperto subito sul pasto della fascia oraria (E21/E23, lotti 679 e 732)",
        whatToCheck = "Aprire il Diario a un'ora nota (es. pomeriggio) senza toccare nulla e guardare quale pasto e' selezionato nel pannello chat",
        expected = "Il pannello chat e' visibile subito sotto il riepilogo, aperto sul pasto della fascia oraria corrente (pomeriggio = Spuntino), mai sull'ultimo pasto usato in una sessione precedente; la barra TOTALE GIORNATA si legge per intero sopra la barra di sistema anche a barra a scomparsa nascosta",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-964-GEMINI-TESTO",
        release = "EVO4-964",
        title = "Chat alimenti: Gemini analizza anche il testo, con attesa visibile (E20/E27, lotti 666 e 685/686)",
        whatToCheck = "Nella chat del Diario scrivere «Skyr lidl 25g proteine 200g post workout» e inviare, guardando lo stato durante l'attesa",
        expected = "Compare subito lo stato «Analisi in corso» (mai invio muto); la proposta e' UNA riga «skyr lidl» 200 g nel pasto Postworkout (il descrittore «25g proteine» non diventa un alimento e le quantita' non si scambiano); con chiave Gemini la proposta arriva da Gemini, senza chiave/rete resta il ripiego locale dichiarato",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-964-DASHBOARD-ESSENZIALE",
        release = "EVO4-964",
        title = "Dashboard essenziale: Bilancio a 2 celle, macro nel dettaglio (E40-a, lotto 727)",
        whatToCheck = "Aprire la Dashboard: guardare il riquadro Bilancio e provare a scorrere la pagina; toccare il Bilancio per il dettaglio",
        expected = "La Dashboard sta in un unico piano SENZA scorrimento; il Bilancio mostra delta numerico e barra lineare con due sole celle (la cella duplicata «Assunte» e il sottotitolo esplicativo non ci sono piu'); i macro non sono in facciata ma restano nel Diario e nel dettaglio a tocco sul Bilancio (spostamento dichiarato, nulla perso)",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-964-DIARIO-ESSENZIALE",
        release = "EVO4-964",
        title = "Diario essenziale: testa in una riga (E40-c, lotto 728)",
        whatToCheck = "Aprire il Diario e guardare la testa della pagina sopra le righe pasto",
        expected = "La testa e' UNA riga sola «Oggi · consumate/obiettivo»; l'etichetta «RIEPILOGO PASTI» non c'e' piu' (le righe pasto si spiegano da sole); righe pasto, pannello chat e TOTALE sono invariati e raggiungibili come prima",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-964-ALLENAMENTO-ALTRO",
        release = "EVO4-964",
        title = "Allenamento essenziale: secondarie dietro «Altro ›» (E40-b, lotto 729)",
        whatToCheck = "Aprire Allenamento, scorrere in fondo e toccare «Altro ›»; avviare una giornata da li' e guardare il dialogo di conferma",
        expected = "In facciata restano quadrati, proposta e monitoraggio; «Altre giornate», «Ultime sedute» e «Gestione: Schede e esercizi» si aprono da «Altro ›» (un tocco in piu', dichiarato) e «Nascondi ‹» le richiude; il dialogo «Iniziare la giornata?» e' uno solo per ogni avvio, mai duplicato",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-964-FGS-RINVIO",
        release = "EVO4-964",
        title = "Monitoraggio: un rifiuto di sistema del FGS e' un rinvio, mai un crash (E42, lotti 701 e 731)",
        whatToCheck = "In Diagnostica leggere le voci di monitoraggio dopo una ripartenza con prerequisito mancante o un rifiuto di sistema «Starting FGS with type health»",
        expected = "Il rifiuto compare come RINVIO GESTITO con data/ora e il messaggio di sistema conservato (chiave last_deferral), mai come «Crash registrato»; il monitoraggio ritenta in foreground alla prossima apertura dell'app; i crash veri restano registrati come crash con data/ora",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-964-MOTORE-OBIETTIVO",
        release = "EVO4-964",
        title = "Motore energia unico: obiettivo Diario = Dashboard, kcal sessioni contate (E43/E44/E45, lotti 692-700)",
        whatToCheck = "Confrontare l'obiettivo kcal del Diario con quello della Dashboard per oggi, e il delta Bilancio dopo una seduta con kcal registrate",
        expected = "Diario e Dashboard mostrano lo STESSO obiettivo: il presunto del motore (BMR dal Profilo + attive efficaci, comprese le kcal delle sessioni); il totale Google non e' mai usato come obiettivo/fabbisogno in nessuna superficie; senza Profilo l'energia si dichiara NON calcolabile invece di inventare un numero",
    ),
    RemoteNoveltyItem(
        itemId = "NOV-964-FCMAX-TANAKA",
        release = "EVO4-964",
        title = "Zone cardio con FCmax di Tanaka 208-0,7xeta' (E46, lotto 695)",
        whatToCheck = "Aprire il dettaglio cardio/zone e confrontare la FCmax stimata con l'eta' del Profilo (38 anni -> 181)",
        expected = "La FCmax stimata segue Tanaka (208-0,7xeta': 38 anni = 181 bpm) e le zone sono calcolate su quella; nessun testo in app cita piu' la formula 220-eta'",
    ),
)


data class RemoteNoveltiesState(
    val items: List<RemoteNoveltyItem>,
    val verifiedIds: List<String>,
    val verifiedCount: Int,
    val unknownRejected: Int,
    val duplicateRejected: Int,
    /** Vero solo quando OGNI voce e' stata dichiarata verificata a vista. */
    val allVerified: Boolean,
    val statusText: String,
)

fun buildRemoteNoveltiesState(declaredVerifiedIds: List<String>): RemoteNoveltiesState {
    val known = RemoteNoveltiesChecklist.map { it.itemId }.toSet()
    var unknownRejected = 0
    var duplicateRejected = 0
    val verified = ArrayList<String>()
    val seen = HashSet<String>()
    for (raw in declaredVerifiedIds) {
        val id = raw.trim()
        if (id !in known) { unknownRejected++; continue }
        if (!seen.add(id)) { duplicateRejected++; continue }
        verified.add(id)
    }
    val all = verified.size == RemoteNoveltiesChecklist.size
    return RemoteNoveltiesState(
        items = RemoteNoveltiesChecklist,
        verifiedIds = verified,
        verifiedCount = verified.size,
        unknownRejected = unknownRejected,
        duplicateRejected = duplicateRejected,
        allVerified = all,
        statusText = when {
            verified.isEmpty() ->
                "Verifica remota novita' 784-964: ${RemoteNoveltiesChecklist.size} voci preparate, 0 verificate a vista — tutte NON provate sul dispositivo, mai presunte"
            all ->
                "Verifica remota novita' 784-964: tutte le ${verified.size} voci dichiarate verificate a vista sul dispositivo"
            else ->
                "Verifica remota novita' 784-964: ${verified.size}/${RemoteNoveltiesChecklist.size} voci dichiarate verificate a vista; le altre restano NON provate, mai presunte"
        },
    )
}

fun remoteNoveltiesChecklistText(): String =
    RemoteNoveltiesChecklist.joinToString("\n") { item ->
        "${item.itemId} (${item.release}) ${item.title}: ${item.whatToCheck} -> ${item.expected}"
    }

/**
 * Persistenza delle dichiarazioni (passo 476): le voci dichiarate
 * verificate a vista si salvano in locale come id separati da
 * newline, nell'ordine della checklist. La lettura e' tollerante
 * ma onesta: righe vuote ignorate, id ignoti e duplicati scartati
 * (lo stato risultante li conta tramite buildRemoteNoveltiesState
 * solo se passati grezzi; qui il parse restituisce solo id validi
 * univoci, mai inventati).
 */
fun serializeRemoteNoveltiesVerified(verifiedIds: List<String>): String {
    val state = buildRemoteNoveltiesState(verifiedIds)
    return RemoteNoveltiesChecklist.map { it.itemId }
        .filter { it in state.verifiedIds }
        .joinToString("\n")
}

fun parseRemoteNoveltiesVerified(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    val declared = buildRemoteNoveltiesState(raw.lines()).verifiedIds.toSet()
    return RemoteNoveltiesChecklist.map { it.itemId }.filter { it in declared }
}

/** Store locale delle dichiarazioni di verifica remota (passo 476). */
interface RemoteNoveltiesStore {
    fun readVerifiedRaw(): String?
    fun writeVerifiedRaw(raw: String)
}

/** Persiste le dichiarazioni e restituisce lo stato risultante. */
fun persistRemoteNoveltiesVerified(
    store: RemoteNoveltiesStore,
    verifiedIds: List<String>,
): RemoteNoveltiesState {
    store.writeVerifiedRaw(serializeRemoteNoveltiesVerified(verifiedIds))
    return buildRemoteNoveltiesState(parseRemoteNoveltiesVerified(store.readVerifiedRaw()))
}
