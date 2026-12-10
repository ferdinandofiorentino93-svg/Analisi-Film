# Alfred Community Foundation 1.0

**Stato:** prima implementazione collegata al backend Alfred dedicato; release candidate Android 0.13.9 in verifica CI e test funzionali  
**Repository:** `ferdinandofiorentino93-svg/Analisi-Film`  
**Target:** applicazione Android nativa in `android-app/`  
**Baseline verificata:** Alfred 0.13.5, branch `main`, commit `126bba08eeb6977e628c7211d6fd0c16b846b5c7`

## 1. Obiettivo

Costruire le fondamenta tecniche della Community senza compromettere l'esperienza personale e locale di Alfred.

Questa fase comprende:

1. account e autenticazione;
2. profilo cinematografico pubblico, con controlli privacy;
3. preferenze cinematografiche;
4. backend Alfred dedicato;
5. prima Home Community con feed personalizzato;
6. centro notifiche in-app, senza push nella prima release.

Non comprende ancora le stanze di discussione, Watch Together, Collezioni, Incontri, votazioni o la moderazione AI condivisa. Queste funzioni useranno i servizi e i contratti dati definiti qui.

## Stato di implementazione

**Completato nel branch di lavoro:**
- modelli di dominio e contratti repository indipendenti dal backend;
- progetto Supabase dedicato `Alfred-Community`, regione `eu-central-1` (Francoforte), quotato 0 USD/mese al momento della creazione;
- tabelle PostgreSQL per profili, interessi privati, preferenze e notifiche in-app, discussioni e reazioni;
- RLS attiva su tutte le tabelle esposte e privilegi limitati ai ruoli necessari;
- client Android basato sulle API Auth e PostgREST ufficiali, senza aggiungere un SDK cloud ulteriore;
- sessione persistita localmente con AES-GCM e chiave custodita da Android Keystore;
- accesso/registrazione email-password, recupero e nuovo invio verifica, profilo, privacy, interessi;
- bacheca condivisa con pubblicazione, lettura, apprezzamenti e cancellazione dei propri post;
- ordinamento iniziale che dà precedenza agli argomenti selezionati e poi usa la data;
- centro notifiche in-app e preferenze per categoria; nessuna push;
- nessun trasferimento automatico di Archivio, voti, Dialogo o Taccuino.

**Dipendenze operative ancora aperte:**
- il mittente email predefinito Supabase non invia email a indirizzi esterni al team. Prima di aprire le registrazioni al pubblico serve configurare SMTP con un provider gratuito e un dominio verificato; non disattivare la verifica email;
- il recupero password con ritorno all'app richiede un redirect URI consentito nella configurazione Auth;
- test reale con due account, test dispositivo Galaxy A35 e verifica dei flussi email dopo SMTP;
- nessuna procedura di eliminazione account o upload avatar nella prima build.

Nessun progetto Supabase Alfred è stato ancora creato e il progetto NostraTopus non viene utilizzato.

## 2. Vincoli rilevati nella repository

La progettazione è basata sul codice esistente, non su una nuova applicazione ipotetica.

- Android nativo: Kotlin, Jetpack Compose, un modulo Gradle principale.
- Application ID: `it.fuoricampo.alfred`.
- SDK attuali: compile SDK 36, target SDK 35, min SDK 26, JDK 17.
- Navigazione manuale in `AlfredApp`, con sei destinazioni nella barra inferiore: Home, Archivio, Taccuino, Dialogo, Corso e Streaming.
- La barra è volutamente compatta per gli schermi stretti.
- `LocalChatViewModel` gestisce modello locale, archivio, note, lezioni e cronologia.
- I dati personali sono salvati in `SharedPreferences("fuori_campo_ai")`, con serializzazione JSON e scritture su executor dedicato.
- Le richieste online aperte (Wikidata, Wikipedia e Openverse) usano OkHttp; l'integrazione TMDB è stata rimossa nella versione 0.13.6.
- Il manifest contiene già il permesso Internet. La prima release non integra FCM e non richiede il permesso runtime per notifiche push.
- Non risultano attualmente dipendenze Supabase o Firebase nel modulo Android.

### Regole di compatibilità

1. Non spostare Archivio, Taccuino, cronologia, corso o impostazioni del modello sul backend.
2. Non rendere obbligatorio il login per utilizzare Alfred personale.
3. Non aggiungere logica Community a `LocalChatViewModel` o ai suoi oggetti di stato.
4. Non aggiungere una settima destinazione alla barra inferiore in questa fase. L'accesso alla Community sarà disponibile dalla Home e da un'azione dedicata nell'intestazione; la navigazione definitiva sarà rivalutata dopo un test sul Galaxy A35.
5. Non modificare la logica LiteRT-LM, il download dei modelli o il flusso di build APK per introdurre le fondamenta Community.

## 3. Esperienza utente e accesso

### 3.1 Community facoltativa

Alfred mantiene due livelli:

- **Alfred personale:** funziona come oggi, anche senza account e senza connessione per le funzioni locali.
- **Alfred Community:** richiede una connessione e un account verificato.

Entrare nella Community non deve convertire automaticamente l'archivio personale in un archivio condiviso. L'utente deve poter usare l'AI locale senza registrarsi.

Quando l'utente apre la Community senza sessione valida, Alfred mostra una schermata di accesso/registrazione. La schermata spiega che account e profilo servono per partecipare alle attività pubbliche.

### 3.2 Metodo di autenticazione proposto

Prima implementazione consigliata:

- registrazione con email e password;
- verifica dell'indirizzo email;
- accesso e uscita;
- ripristino password tramite link/deep link verso Alfred;
- ripristino della sessione quando l'app viene riaperta.

Google Sign-In e altri provider sono rinviati. La scelta del metodo può essere rivista durante il test UX, ma non va implementata una registrazione senza verifica email.

Errori di rete, credenziali errate, email non verificata e sessione scaduta devono produrre messaggi chiari, senza bloccare l'app personale.

### 3.3 Flusso iniziale

1. L'utente apre la Community.
2. Accede o crea un account.
3. Verifica l'email e completa l'accesso.
4. Sceglie un nome pubblico univoco.
5. Compila, se lo desidera, bio e immagine.
6. Seleziona le preferenze cinematografiche.
7. Entra nella Home Community.

La creazione dell'account non richiede di compilare subito ogni campo. Le preferenze possono essere completate in seguito; la Home deve offrire un percorso di personalizzazione quando i dati sono insufficienti.

## 4. Profili

Ogni account Community dispone di un profilo pubblico distinto dai dati privati dell'account.

### Campi del profilo pubblico

- ID utente (UUID collegato a Supabase Auth);
- username univoco, normalizzato in minuscolo;
- nome visualizzato;
- presentazione breve;
- URL/avatar facoltativo;
- data di creazione e ultima modifica;
- impostazione di visibilità.

L'email non deve essere esposta nella tabella pubblica dei profili né mostrata negli altri profili.

Non esistono follower, seguiti, numero di follower o classifiche di popolarità. I profili servono a capire gli interessi cinematografici di un partecipante e a consultare i contenuti che decide di rendere pubblici.

### Privacy

L'utente controlla la visibilità di bio, immagine, generi preferiti e film preferiti. Archivio personale, valutazioni e appunti restano privati per impostazione predefinita e non vengono caricati automaticamente.

Sono previsti modifica del profilo, uscita dall'account, richiesta di cancellazione dell'account e indicazioni per la gestione dei dati personali.

## 5. Preferenze cinematografiche

Le preferenze sono il primo input del feed personalizzato. Devono poter essere modificate in qualsiasi momento.

Categorie iniziali:

- generi cinematografici;
- Paesi e cinematografie;
- periodi storici;
- registi;
- movimenti e correnti.

Attori, temi e sottogeneri potranno essere aggiunti in una fase successiva.

Le preferenze vengono salvate in modo strutturato, non in un unico campo libero. Ogni interesse può avere un peso semplice (normale o prioritario) e una categoria.

**Privacy:** le preferenze dettagliate sono private. Il feed viene personalizzato per l'utente che le ha espresse; gli altri membri non devono poterle interrogare tramite il profilo pubblico.

Non si deve caricare l'archivio personale per ricavare automaticamente gusti o valutazioni. In futuro potrà essere offerta una funzione esplicita di personalizzazione locale, calcolando sul dispositivo un insieme ridotto di interessi; nessun film, appunto o voto viene sincronizzato senza consenso specifico.

## 6. Backend dedicato

### 6.1 Scelta architetturale

Supabase è il backend proposto per:

- Supabase Auth;
- PostgreSQL;
- Row Level Security (RLS);
- Storage per avatar, se attivato;
- Realtime per le fasi successive;
- Nessuna Edge Function è necessaria nella Foundation 1.0; valutarla soltanto quando una funzione concreta lo richiederà e dopo verifica dei limiti gratuiti.

Il progetto Supabase deve essere **dedicato ad Alfred**. Non riutilizzare il progetto NostraTopus e non collegare i dati dei due prodotti.

Il progetto dedicato `Alfred-Community` è stato creato separatamente da NostraTopus nella regione `eu-central-1` (Francoforte). Il costo restituito dal controllo preventivo era 0 USD/mese. NostraTopus non è stato modificato né riutilizzato.

Il piano gratuito può sospendere i progetti inattivi e non offre capacità illimitata: i limiti e le condizioni del piano devono essere ricontrollati nel tempo.

### 6.2 Integrazione Android

Creare un livello Community indipendente, con repository e ViewModel dedicati. Struttura suggerita:

```
android-app/app/src/main/java/it/fuoricampo/ai/
  community/
    data/
      remote/
      dto/
      repository/
    domain/
      model/
      repository/
      usecase/
    ui/
      auth/
      onboarding/
      profile/
      home/
      settings/
    CommunityDependencies.kt
    CommunityViewModel.kt
```

Interfacce di dominio iniziali:

- `AuthRepository`: registrazione, accesso, uscita, recupero password e stato sessione;
- `ProfileRepository`: lettura e modifica del profilo;
- `InterestRepository`: lettura e aggiornamento delle preferenze;
- `CommunityFeedRepository`: caricamento e aggiornamento degli elementi del feed;
- `NotificationRepository`: preferenze, elenco notifiche e stato di lettura;

Non introdurre Hilt o una migrazione architetturale generale solo per questa funzione: usare inizialmente una composizione esplicita e testabile, coerente con il progetto attuale.

Il client Supabase va inizializzato una volta sola. Valutare il Supabase Kotlin SDK e fissare versioni compatibili con Kotlin 2.4.21, Android e JDK 17 dopo una prova di compilazione isolata. La documentazione Supabase consultata distingue la linea 3.x dalla linea 4.x indicata come Public Alpha: non adottare una release alpha nella prima build Community senza una valutazione esplicita. Il client deve includere soltanto i moduli realmente utilizzati.

OkHttp continua a essere usato per le richieste online aperte già presenti; non introdurre SDK o servizi cloud aggiuntivi senza verificare prima costi, limiti e necessità.

### 6.3 Configurazione e segreti

- URL Supabase e publishable key sono presenti in `community/config/CommunityConfig.kt`. La chiave `sb_publishable_` è una chiave pubblicabile, non un segreto; il repository è pubblico e la sua esposizione è intenzionale.
- Non inserire mai nel client Android una Supabase secret key o la vecchia service-role key.
- Non creare chiavi di servizio o segreti server-side per la prima release; se un futuro servizio server-side li richiederà, conservarli esclusivamente nel backend e mai nell'APK.
- Access e refresh token non sono scritti nei log: sono conservati cifrati con AES-GCM e una chiave Android Keystore.
- La publishable key è utilizzabile nel client solo insieme a policy RLS corrette: non è un sostituto dell'autorizzazione lato database.

## 7. Modello dati della prima fase

Tabelle iniziali proposte nello schema esposto `public`:

### `profiles`

- `id uuid primary key references auth.users(id)`;
- `username text unique not null`;
- `display_name text not null`;
- `bio text null`;
- `avatar_path text null`;
- `profile_visibility text not null default 'community'`;
- `created_at timestamptz`;
- `updated_at timestamptz`.

### `profile_interests`

- `id uuid primary key`;
- `user_id uuid references auth.users(id)`;
- `interest_type text`;
- `interest_key text`;
- `priority smallint default 1`;
- `created_at timestamptz`.

Aggiungere un vincolo univoco su `(user_id, interest_type, interest_key)`. I valori devono usare identificativi normalizzati e stabili, non etichette localizzate come chiavi primarie.

### `notification_preferences`

- `user_id uuid references auth.users(id)`;
- `category text`;
- `in_app_enabled boolean`;
- `updated_at timestamptz`.

### `notifications`

- `id uuid primary key`;
- `user_id uuid references auth.users(id)`;
- `category text`;
- `title text`;
- `body text`;
- `payload jsonb`;
- `created_at timestamptz`;
- `read_at timestamptz null`;
- `expires_at timestamptz null`.


### Tabelle aggiuntive per la prima bacheca

La prima bacheca utilizza anche:
- `discussions`: testo breve, autore, argomento e timestamp;
- `discussion_likes`: relazione univoca tra discussione e utente che l'ha apprezzata.

I contenuti sono testuali per contenere traffico e storage. Commenti, immagini, video e caricamento avatar restano fuori dalla prima versione.

## 8. Sicurezza Supabase e RLS

RLS deve essere attivata su ogni tabella esposta.

Principi minimi:

- un utente autenticato può creare e aggiornare soltanto il proprio profilo;
- l'username deve essere univoco e validato lato database;
- i profili pubblici espongono solo i campi previsti, mai email o metadati privati;
- ogni utente può leggere e modificare soltanto le proprie preferenze;
- ogni utente può leggere soltanto le proprie notifiche;
- ogni utente può aggiornare il solo stato di lettura delle proprie notifiche;
- nessuna policy deve affidarsi a campi di `user_metadata` modificabili dal client per decidere autorizzazioni;
- ogni policy di UPDATE deve contenere controlli coerenti sia in `USING` sia in `WITH CHECK`.

Le operazioni amministrative non devono essere eseguite direttamente dall'app con privilegi elevati.

Non creare trigger `SECURITY DEFINER` per automatizzare la profilazione nella prima versione. Dopo verifica email, l'app può creare il profilo autenticato tramite una normale operazione consentita da RLS. Se in futuro un trigger privilegiato si rivelasse necessario, dovrà essere isolato e sottoposto a revisione di sicurezza.

## 9. Feed personalizzato: prima versione

Il feed non segue le persone: segue gli interessi cinematografici.

Non esistono follower né una classifica basata sulla popolarità personale.

### Fonti previste

Il contratto del feed deve poter accogliere, nelle fasi successive:

- discussioni in diretta;
- Watch Together in programma;
- collezioni pubblicate;
- incontri pubblici;
- proposta del Film della Community.

La prima bacheca contiene discussioni create dai membri e apprezzamenti. Non vengono inseriti post o attività fittizie. Watch Together, collezioni, incontri e proposte del Film della Community restano fonti future.

### Ordinamento iniziale

Usare un ranking trasparente e deterministico basato su:

1. corrispondenza con generi, Paesi, periodi, registi e movimenti selezionati;
2. pertinenza rispetto alle attività esplicitamente salvate o avviate nella Community;
3. vicinanza temporale dell'evento, quando applicabile;
4. freschezza del contenuto;
5. diversificazione, per evitare una Home composta sempre dallo stesso genere o dalla stessa cinematografia.

Non usare follower, dati di contatto, posizione precisa o cronologia personale non condivisa per costruire il ranking.

Nella prima versione, l'ordinamento può essere calcolato dall'app usando le preferenze dell'utente e i metadati pubblici degli elementi ricevuti. Evitare di esporre tutte le preferenze private in una query pubblica. Se servirà un ranking server-side, verrà definita una funzione RPC con accesso minimo e verifiche RLS.

### Stati della Home

- caricamento;
- feed disponibile;
- feed vuoto, con invito a completare gli interessi;
- offline, con messaggio chiaro e possibilità di riprovare;
- errore temporaneo, senza bloccare le sezioni personali di Alfred.

## 10. Notifiche: prima versione in-app

La Foundation 1.0 prevede soltanto il centro notifiche interno, persistito nella tabella `notifications`, con preferenze per categoria e stato di lettura. Il centro è collegato, ma resta vuoto finché una funzione Community concreta non genera notifiche: non vengono creati messaggi di prova.

Le categorie potranno includere:
- account e sicurezza;
- risposte e interazioni Community;
- inviti e attività;
- eventi in programma;
- aggiornamenti Alfred.

Le categorie senza una funzionalità sorgente non devono generare notifiche di prova o messaggi fittizi.

Le notifiche push Android tramite Firebase Cloud Messaging, i token d'installazione, il permesso Android `POST_NOTIFICATIONS` e l'invio tramite Edge Function sono rinviati. Non fanno parte della prima release Free-First. Vedere `02-free-first-development-policy.md`.

## 11. Integrazione UI nella versione 0.13.x

### Entry point

Per non comprimere la barra inferiore a sette voci:

- aggiungere nella Home personale un riquadro riconoscibile "Community";
- aggiungere un accesso account/profilo nell'intestazione, senza sostituire il pulsante Impostazioni;
- mantenere le sei destinazioni esistenti;
- dopo l'accesso, aprire una Home Community dedicata.

### Schermate della prima fase

1. **Accesso:** email, password, registrazione, recupero password.
2. **Verifica email:** istruzioni e possibilità di reinviare la verifica.
3. **Profilo iniziale:** username, nome visualizzato, bio e avatar facoltativi.
4. **Interessi:** selezione di generi, cinematografie, periodi e registi.
5. **Home Community:** intestazione, sezione "Per te", stato feed ed entry point per le future aree.
6. **Profilo:** visualizzazione e modifica dei dati pubblici e dei controlli privacy.
7. **Preferenze Community:** modifica degli interessi e delle categorie di notifica.

### Stile

Riutilizzare `AlfredTheme`, `AlfredPalette`, componenti e tipografia già presenti. La Community deve sembrare una parte di Alfred, non una seconda applicazione con un tema differente.

## 12. Sequenza di implementazione

### 1A — Preparazione tecnica

- creare il progetto Supabase dedicato ad Alfred, dopo verifica di regione e costi;
- verificare la compatibilità della versione stabile del client Kotlin con il progetto;
- aggiungere configurazione sicura locale e CI;
- introdurre il livello `community/` senza modificare il ViewModel locale.

### 1B — Account

- inizializzazione client;
- registrazione, verifica email, login, logout;
- recupero password;
- gestione e ripristino sessione;
- gating solo sulla Community.

### 1C — Profilo e interessi

- creazione e modifica profilo;
- vincolo username;
- preferenze cinematografiche strutturate;
- impostazioni privacy.

### 1D — Home e feed

- Home Community;
- contratto `CommunityFeedItem`;
- repository e ordinamento personalizzato;
- stati vuoti, offline ed errore.

### 1E — Centro notifiche in-app

- preferenze per categoria;
- elenco notifiche;
- stato di lettura;
- test di isolamento tra account tramite RLS.

### 1F — Verifica

- build APK su GitHub Actions;
- test account e sessione;
- test RLS con due utenti distinti;
- test offline e ritorno online;
- test su Galaxy A35;
- verifica che i dati locali precedenti restino intatti.

## 13. Criteri di accettazione

La Foundation 1.0 è pronta solo se:

- Alfred personale continua ad avviarsi senza account;
- Archivio, Taccuino, Dialogo, Corso, Streaming e modello locale continuano a funzionare come prima;
- la Community richiede un account solo quando viene aperta;
- due utenti possono registrarsi con account differenti;
- un utente non può modificare il profilo o le preferenze di un altro;
- email e dati privati non sono esposti nei profili;
- le preferenze persistono tra sessioni;
- il feed cambia coerentemente al variare delle preferenze;
- non vengono mostrati contenuti di Community inesistenti;
- le notifiche possono essere rifiutate e successivamente riattivate;
- un utente non autenticato non può leggere dati privati o partecipare a contenuti riservati;
- nessun dato dell'Archivio personale viene trasferito automaticamente al backend;
- la build APK e l'installazione di aggiornamento non compromettono i dati già presenti.

## 14. Decisioni ancora da confermare prima del codice

Questa specifica definisce l'architettura, ma alcuni dettagli operativi richiedono una scelta prima dell'implementazione:

- conferma del metodo email/password come unico accesso iniziale;
- conferma della creazione di un progetto Supabase dedicato ad Alfred e relativa regione/piano;
- conferma dei campi obbligatori del profilo pubblico e del livello minimo di visibilità.

## 15. Non-obiettivi della Foundation 1.0

- non sincronizzare l'Archivio personale;
- non introdurre follower;
- non introdurre messaggi privati tra utenti;
- non costruire già le stanze, le collezioni o gli incontri;
- non realizzare ancora un algoritmo AI remoto;
- non cambiare il modello locale;
- non sostituire la navigazione attuale con sette voci;
- non creare un backend condiviso con NostraTopus.

---

## Riferimenti tecnici consultati

- [Repository Alfred – Analisi-Film](https://github.com/ferdinandofiorentino93-svg/Analisi-Film)
- [README Android Alfred](https://github.com/ferdinandofiorentino93-svg/Analisi-Film/blob/main/android-app/README.md)
- [Supabase Kotlin – Android quickstart](https://supabase.com/docs/guides/getting-started/quickstarts/kotlin)
- [Supabase Kotlin – installazione e moduli](https://supabase.com/docs/reference/kotlin/installing)
- [Supabase – sicurezza API e RLS](https://supabase.com/docs/guides/api/securing-your-api)

**Nota di stato:** questo documento introduce il primo punto della roadmap nella progettazione della repository. Non sono stati ancora creati progetti cloud, tabelle, chiavi o modifiche al codice APK.


## 15. Stato reale della release 0.13.9

**Backend:** progetto `Alfred-Community`, ref `etsckijkovwwygjqbeeg`, regione Francoforte. Tabelle esposte verificate con RLS attiva; il controllo advisor di sicurezza ha restituito zero avvisi. Il controllo advisor non sostituisce un test end-to-end con utenti reali.

**Funzioni già cablate nell'app:** login/registrazione, profilo pubblico, preferenze private, bacheca testuale, apprezzamenti, preferenze notifiche in-app. I token vengono cifrati sul dispositivo; le richieste scadute provano a rinnovare la sessione.

**Limiti da risolvere prima di una beta aperta:** SMTP per email esterne, redirect consentito per il recupero password, test con due utenti e test sul dispositivo. Il servizio email predefinito non è un mittente per una community pubblica: non abbassare il livello di sicurezza disattivando le conferme email.


## 16. Watch Together e dibattito guidato — release 0.14.0

**Stato:** prima implementazione condivisa aggiunta nel branch; compilazione Android e test sul dispositivo in verifica.

### Watch Together
- Una persona crea una stanza e seleziona un film dall'Archivio oppure inserisce titolo, anno e sinossi.
- Alfred prova a recuperare la durata da Wikidata (proprietà runtime). Se non trova una corrispondenza esatta o una durata verificabile, l'organizzatore può inserirla manualmente.
- La pausa centrale è impostata a 10 minuti per default, modificabile entro limiti brevi, e viene programmata a metà della durata dichiarata.
- L'organizzatore avvia l'orologio comune; i partecipanti si uniscono alle stanze aperte e vedono lo stesso punto del timer.
- Il timer calcola prima parte, pausa, seconda parte e apertura automatica della conversazione. Le stanze e i messaggi vengono aggiornati con polling moderato, senza Realtime o push.

**Confine funzionale:** Alfred non trasmette il film e non sincronizza il player esterno. Ogni partecipante deve avviare la propria copia sulla piattaforma che utilizza. La stanza condivide il riferimento temporale, il punto della pausa e il dibattito. Il timer dipende dall'orologio di avvio impostato dall'organizzatore.

### Discussione moderata
Il confronto si apre al termine della durata del film più la pausa ed è organizzato in cinque passaggi:
1. Primo impatto e impressioni generali di tutti.
2. Regia e linguaggio cinematografico.
3. Personaggi e interpretazioni.
4. Temi, simboli e ambiguità.
5. Rilettura e conclusione.

L'organizzatore apre la fase successiva quando il gruppo ha avuto il tempo di discutere. Il suo dispositivo chiede al modello locale Alfred di formulare uno spunto in base al film e agli interventi recenti; il testo viene salvato nella stanza come messaggio di Alfred e diventa visibile a tutti. Se il modello locale non è pronto o non produce una risposta, viene utilizzata la traccia guidata predefinita. Il moderatore non è un servizio AI remoto e non genera costi API.

### Tabelle e accesso
- `watch_together_sessions`: film, durata, pausa, organizzatore, stato, timestamp di avvio e fase corrente.
- `watch_together_participants`: partecipanti, data di ingresso e campo predisposto per il parere iniziale (la conversazione pubblica della prima release usa i messaggi della fase 1).
- `watch_together_messages`: interventi e spunti di Alfred.
- RLS attiva su tutte le tabelle; i messaggi sono leggibili solo dai membri della stanza. Un messaggio marcato come Alfred può essere inserito soltanto dall'organizzatore; le transizioni di fase e la chiusura sono riservate all'organizzatore.
- Le sessioni aperte sono elencate nella Community; non sono richieste notifiche push.

### Correzione del salvataggio profilo
La sessione cifrata veniva persistita con il campo `user_id`, ma il ripristino cercava esclusivamente `id`. Dopo il riavvio il valore diventava vuoto e PostgREST rifiutava il filtro UUID. Il parser ora accetta entrambi i campi e recupera il `sub` dal token firmato come fallback; l'identificativo viene validato prima di chiamare le API.

### Limiti e verifiche ancora necessari
- Test end-to-end con almeno due account distinti: creazione stanza, accesso da un secondo account, timer, pausa, messaggi, spunti condivisi e chiusura.
- Test sul Galaxy A35, compreso il modello locale Gemma già installato e la generazione dei cinque spunti.
- La durata automatica dipende dalla presenza di una corrispondenza precisa in Wikidata; la modifica manuale resta disponibile.
- Il piano Free Supabase può sospendere il progetto dopo inattività e le stanze utilizzano polling invece di Realtime.
- L'advisor Auth segnala che la protezione delle password compromesse è disattivata: va abilitata nella configurazione Auth prima di un'apertura più ampia. Anche SMTP per email esterne e redirect sicuro per il recupero password restano da configurare.


## 17. Sala di discussione — release 0.14.1

La Sala di discussione è una seconda tipologia di stanza Community, distinta da Watch Together. Riutilizza l'identità visiva, la struttura della conversazione e la moderazione locale di Alfred, ma non contiene timer, riproduzione sincronizzata o pausa.

### Esperienza
- L'organizzatore sceglie un film dall'Archivio locale oppure inserisce titolo, anno, regista e sinossi.
- Scrive una breve presentazione/analisi della propria lettura (10–2.400 caratteri) e, facoltativamente, una domanda iniziale.
- Alla creazione viene aperta la stanza e Alfred formula il primo intervento usando come contesto il film, l'analisi dell'organizzatore e la domanda proposta.
- Gli altri membri possono trovare le sale aperte, partecipare e condividere i propri interventi.
- Locandina e metadati restano facoltativi: la sala non richiede un servizio a pagamento per la creazione.

### Percorso a cinque fasi
1. Impressioni e pareri generali.
2. Regia e linguaggio cinematografico.
3. Personaggi e costruzione narrativa.
4. Temi, simboli e interpretazioni.
5. Rilettura e conclusione.

L'organizzatore apre la fase successiva. Il modello Alfred installato sul suo dispositivo legge la presentazione iniziale e gli interventi recenti, poi formula un nuovo spunto che viene salvato nella cronologia condivisa. Se il modello locale non è pronto o non produce una risposta, viene pubblicato il prompt guidato della fase.

### Backend distinto
- `discussion_rooms`: film, metadati, presentazione dell'organizzatore, domanda iniziale, stato e fase corrente.
- `discussion_room_participants`: adesioni alla stanza.
- `discussion_room_messages`: interventi e spunti del moderatore.
- Tutte e tre le tabelle hanno RLS attiva.
- Le stanze aperte sono elencate nella Community; una sala conclusa resta leggibile dai membri che vi hanno partecipato e dall'organizzatore.
- Soltanto l'organizzatore può aggiornare la fase o chiudere la stanza.
- Il database permette messaggi `author_type = 'alfred'` soltanto all'organizzatore; i partecipanti non possono impersonare il moderatore.
- Aggiornamento con polling HTTP moderato; nessun servizio AI remoto, nessuna push e nessun timer.
- I dati del film presenti nell'Archivio locale vengono copiati nella sala soltanto quando l'organizzatore seleziona il film e crea esplicitamente la stanza.

**Verifica necessaria:** build Android della 0.14.1, test end-to-end con due account, invio dei messaggi, avanzamento delle cinque fasi, generazione locale e consultazione dopo la chiusura.
