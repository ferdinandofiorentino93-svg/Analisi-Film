# Alfred — sviluppo Free-First

**Stato:** vincolo di progetto adottato per tutte le fasi successive  
**Obiettivo economico:** costo operativo obbligatorio pari a 0 € al mese; nessun addebito automatico  
**Documento collegato:** `01-community-foundations.md`

Questo documento integra e, dove necessario, prevale sulle decisioni della Community Foundation 1.0. La gratuità non deve essere ottenuta sacrificando privacy, sicurezza o funzionalità personali.

## 1. Regola fondamentale

Alfred deve poter essere installato e usato senza abbonamenti, crediti, API key personali o account obbligatori. Nessuna funzione essenziale deve dipendere da un servizio cloud a pagamento.

Prima di introdurre un servizio esterno, una libreria con costi, un piano hosting o un servizio di notifiche, verificare:
- che esista un piano realmente gratuito per l'uso previsto;
- i limiti, la sospensione per inattività e le condizioni di utilizzo;
- che non sia richiesta una carta o che non possa partire un upgrade/addebito automatico;
- che sia possibile disattivare il servizio senza perdere i dati personali;
- che esista un comportamento degradato/offline.

Non attivare mai un piano a pagamento o un servizio con costi senza una conferma esplicita dell'utente dopo aver comunicato il costo.

## 2. Architettura a tre livelli

### Livello A — Alfred personale, sempre gratuito e locale

Deve continuare a funzionare senza registrazione e, per i dati già presenti, senza connessione:
- Archivio, valutazioni e note;
- Taccuino;
- cronologia Dialogo e preferenze;
- Corso e progressi;
- impostazioni e modello AI locale;
- ricerca e analisi che possono essere eseguite dal modello locale sui dati già disponibili.

Nessun dato dell'Archivio o del Taccuino viene caricato automaticamente sul server. Nessun contenuto personale viene usato per addestrare modelli remoti.

Il modello AI resta on-device (LiteRT-LM e modelli compatibili distribuiti con licenze appropriate). Non introdurre API AI cloud, crediti a consumo o un fallback cloud automatico. Se il modello non è disponibile, Alfred deve mostrare un messaggio chiaro e mantenere accessibili le altre funzioni.

### Livello B — servizi online aperti e non essenziali

- Metadati cinematografici: Wikidata e Wikipedia, senza chiavi API.
- Immagini: Openverse, filtrando licenze compatibili con il riutilizzo commerciale e conservando autore, fonte e licenza. La disponibilità e la correttezza della licenza vanno verificate per ogni immagine; in assenza di un'immagine verificabile usare la copertina tipografica Alfred.
- Streaming: link di ricerca JustWatch Italia, senza scraping né API non autorizzate.
- Distribuzione e build: GitHub Actions e GitHub Releases secondo le quote gratuite applicabili.

Ogni richiesta deve avere timeout, gestione 429/5xx, numero massimo di tentativi e cache locale con scadenza. Evitare polling, richieste ripetute e caricamenti simultanei non necessari. La cache non deve essere cancellata quando l'utente aggiorna l'app.

### Cache e continuità del catalogo

La stabilizzazione 0.13.7 adotta questi valori iniziali, da rivedere con test reali e senza conservare dati personali:
- suggerimenti Wikidata: cache per 12 ore, uso del risultato già presente fino a 7 giorni se il servizio non risponde;
- ricerche Openverse: cache per 30 giorni, uso del risultato esistente fino a 90 giorni in caso di errore;
- cache collocata nella directory cache privata dell'app, con tetto di 60 file e 8 MB complessivi;
- ogni contenuto viene identificato tramite chiave SHA-256; non vengono scritti film, voti, note, preferenze o cronologia personale.

La ricerca dei consigli usa il nuovo endpoint Wikidata Query Service v2 tramite POST. Una query di integrazione rappresentativa viene eseguita nella pipeline CI. Il test di rete è distinto dalla compilazione: se il provider è temporaneamente indisponibile, va registrato come problema di dipendenza esterna e non deve bloccare la build APK.

Se un servizio è offline o limita le richieste, mostrare i dati in cache e un messaggio discreto; non bloccare l'app.

### Livello C — Community online, facoltativa

La Community resta separata dall'esperienza personale e richiede login solo quando viene aperta.

Supabase Free è il backend iniziale candidato, non una garanzia di gratuità illimitata:
- creare un progetto Alfred separato da NostraTopus solo dopo verifica del costo effettivo e conferma esplicita;
- nessuna funzione deve provocare upgrade automatici o spese;
- rispettare quote di database, traffico, autenticazione e storage;
- prevedere sospensione del progetto per inattività e una procedura di riattivazione;
- limitare dimensioni, frequenza e retention dei dati;
- evitare di caricare immagini o video pesanti; avatar opzionale e non necessario;
- esportazione/cancellazione dei dati e possibilità di usare Alfred personale anche se il backend non è disponibile.

Non creare ambienti Supabase branch/preview o risorse aggiuntive a consumo. Non usare il progetto NostraTopus.

## 3. Notifiche: priorità senza costi ricorrenti

La prima versione Community deve includere il centro notifiche in-app, non notifiche push.

FCM, credenziali Firebase e invio push sono rinviati: non sono necessari per validare la Community e introducono dipendenze operative e di configurazione. Se in futuro le push saranno richieste, dovranno essere opzionali, verificare prima le condizioni gratuite e non impedire l'uso senza Google Play Services.

## 4. Decisioni della Foundation 1.0 da modificare

Le sezioni del documento Community Foundation che prevedono FCM, token push, Edge Function per invio push o notifiche push nella prima fase sono rinviate. La prima implementazione comprende:
1. account Community e sessione;
2. profilo pubblico e privacy;
3. preferenze cinematografiche private;
4. Home Community e feed essenziale;
5. centro notifiche in-app;
6. test di sicurezza RLS e funzionamento offline.

La tabella `push_installations`, la richiesta del permesso Android `POST_NOTIFICATIONS` e la configurazione Firebase non fanno parte della prima release.

## 5. Distribuzione

- APK di test e release possono essere pubblicati tramite GitHub Releases.
- La pubblicazione su Google Play è facoltativa e comporta una quota di registrazione una tantum; non è un requisito per distribuire Alfred.
- F-Droid può essere valutato se il progetto, tutte le dipendenze e il processo di build rispettano le sue regole di software libero e riproducibilità.
- Non introdurre SDK pubblicitari, analytics invasivi, tracker o acquisti in-app.

## 6. Controllo costi e dipendenze

A ogni release verificare:
- nessuna API key a pagamento o segreto di servizio incorporato nell'APK;
- nessuna dipendenza da endpoint a pagamento;
- nessun piano cloud con fatturazione attiva;
- nessun task CI che crea risorse cloud;
- nessun upload automatico di dati personali;
- limiti di rete, cache e fallback offline;
- dipendenze con licenze compatibili con distribuzione e uso commerciale.

Mantenere un inventario delle dipendenze esterne con funzione, licenza, limiti gratuiti, dati trasmessi e alternativa in caso di dismissione.

## 7. Roadmap aggiornata

### Fase 0 — Stabilizzazione Free-First
- completare la rimozione dell'integrazione TMDB;
- validare la ricerca Wikidata e la gestione dell'errore HTTP 400;
- validare Openverse, attribuzione e fallback;
- aggiungere cache, rate limit lato client e gestione offline;
- mantenere il modello AI locale senza fallback cloud.

### Fase 1 — Community Foundation essenziale
- dominio Android indipendente dal backend già predisposto: modelli e repository contracts per account, profili, interessi, feed e notifiche in-app;
- il primo strato non aggiunge SDK cloud né credenziali e non modifica il ViewModel personale;
- verificare Supabase Free e i suoi limiti prima di creare il progetto Alfred;
- verificare Supabase Free e i suoi limiti prima di creare il progetto;
- integrare il backend separato solo dopo conferma del costo nullo;
- account, profilo, interessi e RLS;
- feed personalizzato essenziale;
- notifiche esclusivamente in-app;
- nessun push, storage media o funzione a consumo nella prima release.

### Fase 2 — Funzioni social
- introdurre discussioni, Watch Together, collezioni e incontri solo dopo aver misurato consumi reali;
- privilegiare contenuti testuali e metadati leggeri;
- fissare limiti di frequenza, dimensione e conservazione;
- non promettere capacità illimitata sul piano gratuito.

### Fase 3 — Distribuzione pubblica
- APK firmato e aggiornamenti documentati;
- valutazione F-Droid;
- Google Play soltanto se l'utente decide di sostenere la quota una tantum;
- verifica licenze di modelli, librerie, immagini e marchi.

## 8. Criteri di accettazione Free-First

La roadmap è conforme solo se:
- l'app personale è utilizzabile senza account;
- nessun servizio a pagamento è richiesto per le funzioni principali;
- l'app non contiene API key segrete o token a consumo;
- il login Community è facoltativo;
- nessun upgrade o addebito può essere attivato automaticamente dal codice;
- offline e limiti dei servizi online non causano crash o perdita di dati;
- il backend Community è separato da NostraTopus;
- il costo obbligatorio di esercizio previsto è 0 € al mese;
- eventuali costi una tantum di distribuzione sono dichiarati prima della scelta.

**Nota:** “gratuito” significa assenza di costi obbligatori per l'utente e per il mantenimento ordinario nelle quote gratuite disponibili. Non significa disponibilità garantita illimitata da fornitori terzi: i loro piani e limiti possono cambiare e vanno ricontrollati prima di ogni rilascio.
