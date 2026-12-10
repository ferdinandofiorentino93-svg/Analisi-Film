# Alfred — Android

## Roadmap e sostenibilità
- [Roadmap Community Foundation 1.0](../docs/roadmap/01-community-foundations.md)
- [Politica di sviluppo Free-First](../docs/roadmap/02-free-first-development-policy.md)

Alfred segue un approccio **Free-First**: AI locale, dati personali sul dispositivo, servizi online aperti e Community facoltativa. Nessuna API a pagamento o upgrade automatico. Le funzioni online rispettano i limiti dei piani gratuiti e prevedono cache e modalità degradata.

## Versione 0.13.8
- Aggiunti in Home gli accessi a **Film in sala** e **Community**.
- La sezione Film in sala permette di impostare la città e aprire il palinsesto locale di ComingSoon; non importa automaticamente i dati del sito.
- È possibile salvare una proiezione inserendo film, cinema, giorno e ora, e programmare una notifica Android locale 15, 30, 60 o 120 minuti prima.
- I promemoria sono conservati sul dispositivo e riprogrammati dopo il riavvio. Non richiedono FCM, account o un server push; Android può ritardare gli allarmi in base alle proprie regole di risparmio energetico.
- La schermata Community è ora raggiungibile da Home e mostra l'architettura prevista e lo stato del collegamento. Autenticazione, profili e feed condiviso non sono ancora attivi: manca il backend Alfred dedicato.
- La raccomandazione automatica dei soli film effettivamente in programmazione resta sospesa in attesa di un feed con licenza compatibile con distribuzione commerciale. L'app non usa API private non documentate né servizi gratuiti limitati all'uso non commerciale.

## Versione 0.13.7
- Migrata la ricerca dei consigli al nuovo endpoint Wikidata Query Service v2 tramite POST.
- Alleggerita la query: recupera prima una lista limitata di identificativi e date, poi arricchisce soltanto i film selezionati tramite l'API entità di Wikidata.
- Corrette le aggregazioni e l'ordinamento dei risultati per evitare variabili SPARQL non aggregate e ridurre il rischio di HTTP 400.
- Aggiunta una cache persistente dei soli metadati pubblici: 12 ore per i consigli, 7 giorni di fallback offline; 30 giorni per Openverse, 90 giorni di fallback.
- Cache locale limitata a 60 file e 8 MB; archivio, voti, appunti, preferenze e cronologia non vengono inclusi.
- Aggiunto un test smoke del servizio Wikidata v2 nella pipeline CI. Il test di rete è separato dalla build Android e può segnalare indisponibilità temporanee del provider.

## Versione 0.13.6
- Rimossa l'integrazione con il catalogo cinematografico precedente e cancellata dalle preferenze locali la vecchia credenziale, se presente.
- Sostituito il motore dei consigli con una ricerca aperta su Wikidata: genere, periodo, durata, provenienza e affinità con i gusti annotati nell'Archivio.
- Corretta la costruzione delle query dei consigli: non vengono più inviati i parametri del vecchio endpoint che provocava la risposta HTTP 400.
- Introdotta la ricerca di immagini in Openverse con filtro per riutilizzo commerciale e verifica di una lista ammessa di licenze; fonte e licenza sono mostrate quando un'immagine viene utilizzata.
- Se non viene trovata un'immagine idonea, Alfred genera una copertina tipografica originale con titolo e anno: non viene mostrata una locandina non autorizzata.
- Rimossa la sezione delle uscite italiane future, perché non è disponibile una fonte di programmazione affidabile sostitutiva.
- La ricerca streaming apre direttamente JustWatch Italia senza passare da un catalogo intermedio.

## Versione 0.13.5
- Integrato **Gemma 4 E2B IT** nel formato LiteRT-LM standard (gemma-4-E2B-it.litertlm, circa 2,59 GB).
- Gemma viene eseguito esclusivamente su CPU tramite LiteRT-LM/XNNPACK sul Galaxy A35; la variante GPU specializzata non viene usata.
- Prima dell'avvio Alfred controlla che Android segnali almeno 2 GB di RAM disponibili. Il download richiede 3,5 GB di spazio libero.
- Se il caricamento fallisce o la memoria non basta, Alfred ripristina automaticamente Qwen3 1.7B (o 0.6B se è l'unico disponibile); il file Gemma resta sul dispositivo per eventuali nuovi tentativi.
- Le opzioni Qwen3 1.7B e 4B restano disponibili; i file dei modelli non vengono eliminati durante il cambio.

## Versione 0.13.4
- Aggiunta la prova sperimentale di **Qwen3 4B INT4** come modello locale superiore, con download dedicato (circa 2,3 GB).
- Aggiornato LiteRT-LM Android a 0.19.1, necessario per il percorso GPU del nuovo export Qwen3 4B.
- Il 4B viene provato solo su GPU: se l'avvio fallisce o la memoria non basta, Alfred ripristina automaticamente Qwen3 1.7B. Il modello standard non viene eliminato e resta disponibile il comando per tornare manualmente a 1.7B.
- Per il download sperimentale vengono richiesti almeno 3,2 GB liberi per file e cache.
- Aggiunta la funzione **Consigliami un film**: selezione per genere, periodo, durata, provenienza, atmosfera e profilo della selezione.
- I consigli utilizzano la cineteca per assegnare più peso ai generi dei film apprezzati, escludono i titoli già archiviati e spiegano il motivo della proposta.
- Sistemata la ricerca del catalogo film e la visualizzazione dei risultati dei consigli.

## Versione 0.13.3
- Aggiunta modalità lettura nella Conversazione: intestazione e selettore Archivio compatti, area messaggi più ampia e compositore ridotto a una barra espandibile.
- Tipografia delle risposte più ariosa, con corpo 17 sp e interlinea 29 sp.
- Le richieste di analisi cinematografica riconosciute nella chat generale ricevono un budget iniziale più ampio.
- Se una generazione si interrompe senza completare l'ultima frase, Alfred continua automaticamente fino a due passaggi aggiuntivi, evitando di ripetere l'analisi già scritta.
- Quando una richiesta nomina un film presente nell'Archivio, la conversazione passa automaticamente alla sessione dedicata e usa scheda, opinione, appunti e Taccuino del film.

## Versione 0.13.2
- Portato il budget di generazione delle discussioni sui film da 420 a 850 token; la chat libera resta a 520 token.
- Istruzioni di analisi aggiornate: Alfred deve sviluppare i nuclei argomentativi e chiudere ogni risposta con una conclusione completa, senza lasciare sezioni a metà.
- Aggiunta formattazione nativa dei messaggi Markdown nella conversazione: titoli, grassetto e corsivo sono leggibili senza mostrare i marcatori grezzi.
- Conservati gli aggiornamenti streaming dell'interfaccia limitati a quattro al secondo e la gestione delle cronologie in background.

## Versione 0.13.1
- Ridotti gli aggiornamenti dell'interfaccia durante la generazione locale: il testo progressivo viene pubblicato al massimo quattro volte al secondo.
- Ridotto il limite di generazione a 420 token per evitare risposte eccessivamente lunghe sul telefono.
- La discussione dedicata invia la domanda, senza ripetere a ogni turno l'intera scheda del film e le istruzioni già presenti nel contesto.
- Limitate le note di contesto alle otto annotazioni più recenti, con dimensione massima per singola nota.
- Spostata la serializzazione di Archivio e cronologia su un esecutore in background; cronologia attiva limitata a 60 messaggi.

## Versione 0.13.0
- Introdotta la prima versione della selezione personalizzata di film, poi sostituita nella versione 0.13.6 dal catalogo aperto Wikidata.
- Aggiunto nella Conversazione un selettore per iniziare direttamente una discussione su qualsiasi film dell'Archivio.
- Le discussioni dedicate continuano a usare parere personale, appunti e annotazioni del Taccuino come contesto.

## Versione 0.12.1
- Migliorata la persistenza locale delle preferenze di ricerca online e la conferma del loro salvataggio.
- Corretto il passaggio dell'immagine della locandina al componente Compose per superare la compilazione Kotlin.

## Versione 0.12.0
- Barre di stato e navigazione Android gestite con aree di sicurezza esplicite: la testata e la barra delle sei sezioni non vengono più coperte dai controlli di sistema.
- Aggiunto il recupero online della locandina del film del giorno, con copertina grafica di riserva quando l'immagine non è disponibile.
- Rotazione editoriale del film del giorno con un regista diverso per ogni titolo del ciclo corrente.
- Raffinamento della palette noir, delle gerarchie tipografiche e dei dettagli delle superfici.

## Versione 0.9.0
- Dettatura vocale in chat e nella discussione dei film tramite il servizio Android SpeechRecognizer.
- Trascrizione in italiano inserita nel campo di testo, modificabile prima dell'invio; riconoscimento on-device quando disponibile, con ripiego sul servizio vocale di sistema.
- Richiesta del permesso microfono solo quando l'utente avvia la dettatura; l'app non conserva registrazioni audio.
- Introduzione guidata al primo avvio, con avanzamento e possibilità di saltare; può essere riaperta dalle Impostazioni.
- Rinnovo del tema grafico in stile cinema classico/noir: antracite, avorio, oro smorzato, accento bordeaux e tipografia serif per i titoli.

## Versione 0.8.0
- Dialogo cinematografico meno compiacente: Alfred valuta le tesi dell'utente e non dà ragione in automatico.
- Analisi più propositive: spiega il rapporto tra scelte formali ed effetto sullo spettatore, propone letture alternative e dettagli da osservare.
- Prompt più esplicito contro parafrasi, approvazioni automatiche e interpretazioni non supportate.
- Nuova icona launcher: monogramma “A” avorio con dettaglio oro su fondo antracite.

## Versione 0.7.0
- Chat generale e dialogo sul film ora usano sessioni del modello separate.
- La discussione sul film riceve anche sinossi e fonte della scheda, oltre a opinione, appunti e timecode.
- Istruzioni di dialogo focalizzate sul film selezionato e sulla domanda specifica, con limiti contro digressioni e dettagli inventati.
- Cronologia del dialogo sul film salvata separatamente e ripristinata nel contesto della stessa opera.

Assistente cinematografico personale: aiuta a osservare il linguaggio dei film, conservare appunti durante la visione, sviluppare le proprie interpretazioni e imparare storia e teoria del cinema. Alfred non assegna verdetti al posto dell'utente: facilita la comprensione e il confronto.

## Modello locale — versione 0.6

- **Modello principale:** Qwen3 1.7B INT4 in formato LiteRT-LM, circa 932 MB, scaricato separatamente dall'APK.
- **Compatibilità:** LiteRT-LM Android 0.18.0; accelerazione GPU con ripiego su CPU se il backend GPU non si inizializza.
- **Modello precedente:** Qwen3 0.6B resta sul dispositivo come fallback, se l'1.7B non riesce ad avviarsi.
- **Generazione:** modalità thinking disattivata per le risposte standard, temperatura 0.7, top-k 20, top-p 0.8, limite di 720 token per risposta e penalità leggera contro le ripetizioni.
- **Dati:** modello, archivio, taccuino, note e cronologia restano locali. Il download del nuovo modello avviene solo quando l'utente lo avvia dalle Impostazioni.

La famiglia Qwen3 supporta la modalità thinking; LiteRT-LM permette di configurarla per singolo messaggio. In Alfred la modalità diretta è scelta per ridurre latenza e impedire che il budget di risposta venga consumato dal ragionamento prima del testo visibile.

## Funzioni

- **Chat locale:** conversazione con Alfred e cronologia locale.
- **Cineteca:** ricerca online tramite Wikidata e Wikipedia italiana/inglese per titolo, anno, descrizione, regia, generi e provenienza quando i dati sono presenti. L'immagine viene cercata separatamente in Openverse e viene mostrata solo se i metadati indicano una licenza ammessa per uso commerciale; altrimenti viene usata una copertina tipografica Alfred.
- **Inserimento tra i visti:** il film viene registrato soltanto quando l'utente seleziona il risultato corretto. Il parere personale resta vuoto e viene aggiunto successivamente, a scelta dell'utente.
- **Taccuino di visione:** annotazioni durante la proiezione con timecode, categoria e testo libero, collegate al film.
- **Discussione con Alfred:** usa anche le annotazioni timecode del taccuino per avviare il confronto.
- **Scuola di cinema:** lezioni strutturate, glossario, esercizi e verifiche.
- **Dove vedere un film:** collegamento diretto alla ricerca JustWatch Italia.

## Dispositivo target

Samsung Galaxy A35 5G (Exynos 1380). Il modello 1.7B INT4 è più grande e richiede più memoria del vecchio 0.6B. Le prestazioni effettive del backend GPU sul Galaxy A35 non sono state ancora misurate; se il backend GPU non si inizializza, Alfred prova la CPU. Le prestazioni possono variare con RAM disponibile, temperatura e carico del telefono.

## Build

Aprire la cartella `android-app` in Android Studio con JDK 17 e Android SDK 36. Da terminale eseguire `gradle assembleDebug`. L'APK sarà in `app/build/outputs/apk/debug/app-debug.apk`.

## Installazione e aggiornamento

La versione 0.6 mantiene l'identificativo dell'app Alfred (`it.fuoricampo.alfred`) e la chiave debug stabile configurata nella workflow GitHub Actions. Può essere installata come aggiornamento della versione precedente. Non disinstallare l'app: così restano disponibili archivio, appunti, cronologia e modello 0.6B. Il nuovo 1.7B si scarica separatamente dalle Impostazioni.

## Cataloghi aperti e immagini

Alfred usa Wikidata e Wikipedia per le informazioni cinematografiche. La copertura dei metadati non è uniforme: genere, durata, regia o provenienza possono mancare per alcuni titoli. I consigli personalizzati lavorano sui dati effettivamente disponibili e non inventano i campi assenti.

Per le immagini, Alfred interroga Openverse con il filtro di riutilizzo commerciale e accetta soltanto immagini marcate CC0, Public Domain Mark, CC BY o CC BY-SA. La schermata mostra attribuzione, fonte e licenza. I metadati delle licenze forniti dai cataloghi non costituiscono una garanzia legale: prima di un rilascio commerciale occorre verificare il singolo file e rispettare le condizioni della licenza. In assenza di un'immagine adatta viene mostrata una copertina tipografica originale di Alfred.

## Limiti noti

La ricerca del catalogo dipende dalla connessione e dai servizi esterni. Il modello 1.7B offre più capacità rispetto al 0.6B, ma resta un modello locale compatto: non raggiunge la qualità di un grande modello cloud. Sul Galaxy A35 non sono ancora disponibili benchmark fisici della velocità; la scelta GPU/CPU è verificata al caricamento ma la velocità va provata sul dispositivo reale.

## Roadmap Community

La progettazione della prima fase Community è documentata in [Community Foundation 1.0](../docs/roadmap/01-community-foundations.md) e nella [politica Free-First](../docs/roadmap/02-free-first-development-policy.md).

Il primo strato Android è presente in `community/`: modelli di dominio, contratti repository e contenitore esplicito delle dipendenze. Non aggiunge SDK cloud né credenziali. Autenticazione, profili, preferenze, feed e notifiche in-app non sono ancora attivi nell'APK: richiedono il backend Alfred separato e la verifica delle policy RLS.
