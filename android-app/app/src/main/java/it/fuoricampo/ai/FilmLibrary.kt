package it.fuoricampo.ai

data class FilmNote(
    val id: String,
    val timecode: String,
    val category: String,
    val text: String,
    val createdAt: String
)

data class FilmSearchResult(
    val id: String,
    val title: String,
    val originalTitle: String = "",
    val year: String = "",
    val director: String = "",
    val genres: String = "",
    val country: String = "",
    val overview: String = "",
    val posterUrl: String = "",
    val sourceUrl: String = ""
)

data class FilmEntry(
    val id: String,
    val title: String,
    val year: String = "",
    val director: String = "",
    val opinion: String = "",
    val notes: String = "",
    val rating: Int = 0,
    val watchedAt: String = "",
    val genres: String = "",
    val country: String = "",
    val synopsis: String = "",
    val posterUrl: String = "",
    val sourceUrl: String = "",
    val timeline: List<FilmNote> = emptyList()
)

data class LessonSection(
    val heading: String,
    val body: String,
    val example: String = ""
)

data class LessonTerm(
    val term: String,
    val definition: String
)

data class CourseQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class CourseLesson(
    val id: String,
    val unit: String,
    val title: String,
    val subtitle: String,
    val duration: String,
    val level: String,
    val objectives: List<String>,
    val sections: List<LessonSection>,
    val terms: List<LessonTerm>,
    val exercise: String,
    val questions: List<CourseQuestion>
)

object CinemaCourse {
    val lessons = listOf(
        CourseLesson(
            id = "analysis_01",
            unit = "MODULO 1 · IL METODO",
            title = "Imparare a guardare: descrivere, analizzare, interpretare",
            subtitle = "Un metodo concreto per passare dalla visione all'argomentazione",
            duration = "15–20 min",
            level = "Fondamentale",
            objectives = listOf(
                "Distinguere ciò che il film mostra da ciò che pensiamo significhi",
                "Riconoscere le scelte formali che costruiscono una scena",
                "Sostenere un'interpretazione con prove visibili e udibili"
            ),
            sections = listOf(
                LessonSection(
                    "1. Il film non coincide con la sua trama",
                    "La trama è una sintesi degli avvenimenti: qualcuno parte, incontra un ostacolo, prende una decisione. L'analisi cinematografica comincia quando smettiamo di limitarci a raccontare che cosa succede e osserviamo come il film ci fa vivere quegli avvenimenti. La stessa azione può apparire minacciosa, comica, intima o insignificante a seconda della posizione della macchina da presa, della durata del piano, della luce, del suono e del montaggio.\n\nAnalizzare non significa cercare a tutti i costi un simbolo nascosto. Significa formulare domande precise sulle scelte del film e verificare le risposte attraverso ciò che vediamo e sentiamo."
                ),
                LessonSection(
                    "2. Tre livelli da non confondere",
                    "DESCRIZIONE: registra elementi osservabili senza attribuire loro subito un significato. «La donna resta sulla soglia; la macchina da presa è all'interno della stanza; il corridoio alle sue spalle è poco illuminato».\n\nANALISI: collega quegli elementi al modo in cui è costruita la scena. «La soglia divide due spazi; la posizione della macchina da presa ci fa condividere il punto di vista di chi è nella stanza; il corridoio resta uno spazio poco leggibile».\n\nINTERPRETAZIONE: propone un significato, che deve essere sostenuto dall'analisi. «La scena mette in forma un'esitazione: entrare significa oltrepassare un confine, mentre il buio conserva l'incertezza».\n\nLa valutazione personale viene dopo: puoi amare o detestare una scena, ma è utile spiegare quali scelte producono quella reazione.",
                    "Una buona analisi può essere discussa e persino contestata; non è una sentenza. Deve però mostrare il percorso che porta dall'osservazione all'idea."
                ),
                LessonSection(
                    "3. La sequenza come unità di lavoro",
                    "Per esercitarti, scegli una sequenza di uno o due minuti. Guardala una prima volta senza interromperla e annota l'impressione generale. Alla seconda visione, dividi mentalmente la sequenza in momenti: ingresso nello spazio, comparsa di un personaggio, cambio di inquadratura, gesto decisivo, reazione, uscita o interruzione.\n\nDomandati: chi possiede le informazioni? Che cosa sa lo spettatore e che cosa ignora il personaggio? Quale elemento richiama la tua attenzione? La scena cambia quando cambia l'inquadratura, il suono o il comportamento di qualcuno?",
                    "Non occorre descrivere ogni singolo taglio. Cerca i passaggi che modificano il rapporto fra personaggi, spazio, tempo e spettatore."
                ),
                LessonSection(
                    "4. Dall'impressione alla tesi",
                    "Un'impressione è un punto di partenza: «questa scena mi mette a disagio». Una tesi analitica prova a spiegare da dove nasce quel disagio: «la scena ritarda la rivelazione dello spazio, mantiene il personaggio fuori campo e lascia udire un rumore senza mostrarne la fonte; lo spettatore condivide così la sua incertezza».\n\nUna tesi utile è circoscritta, discutibile e verificabile. Evita frasi assolute come «il regista vuole dire che…» quando non hai prove sufficienti. Preferisci «la scena suggerisce», «l'inquadratura produce», «questa scelta può essere letta come…».",
                    "Formula di lavoro: «La scena produce ______ attraverso ______; lo si nota in particolare quando ______»."
                ),
                LessonSection(
                    "5. Contesto e interpretazioni alternative",
                    "Il contesto storico, produttivo e culturale può arricchire l'analisi, ma non deve sostituire l'osservazione del film. Sapere che un'opera è stata realizzata in un certo periodo non dimostra automaticamente che ogni sua scelta sia un commento diretto a quell'epoca.\n\nQuando formuli un'interpretazione, prova a costruire anche una seconda lettura possibile. Un personaggio che tace può essere spaventato, strategico o semplicemente incapace di trovare le parole. Quali dettagli della scena rendono più convincente una lettura rispetto alle altre?"
                )
            ),
            terms = listOf(
                LessonTerm("Forma", "L'insieme delle scelte visive, sonore, narrative e ritmiche con cui il film organizza la propria esperienza."),
                LessonTerm("Sequenza", "Unità narrativa o drammatica composta da una serie di inquadrature legate da una continuità di azione, luogo o idea."),
                LessonTerm("Tesi", "Affermazione interpretativa precisa, sostenuta da elementi osservabili."),
                LessonTerm("Punto di vista", "La posizione informativa e percettiva dalla quale il film organizza ciò che lo spettatore può sapere o vedere.")
            ),
            exercise = "Scegli una sequenza che ricordi bene. Scrivi tre righe di pura descrizione, tre righe di analisi delle scelte formali e una possibile interpretazione. Chiudi indicando un dettaglio concreto che potrebbe mettere in dubbio la tua lettura. Puoi registrare il lavoro nel Taccuino di visione.",
            questions = listOf(
                CourseQuestion(
                    "Quale frase è una descrizione, non ancora un'interpretazione?",
                    listOf("Il corridoio rappresenta la paura del protagonista", "La macchina da presa resta ferma mentre il personaggio attraversa il corridoio", "Il regista vuole denunciare la solitudine moderna"),
                    1,
                    "La seconda frase indica un elemento osservabile. Le altre attribuiscono già un significato o un'intenzione."
                ),
                CourseQuestion(
                    "Che cosa rende solida un'interpretazione?",
                    listOf("La certezza di conoscere le intenzioni del regista", "La quantità di simboli che riusciamo a trovare", "Il collegamento argomentato fra una tesi e dettagli della scena"),
                    2,
                    "Una lettura convince quando rende conto di elementi concreti e mostra come questi sostengano l'idea proposta."
                ),
                CourseQuestion(
                    "A che cosa serve cercare una lettura alternativa?",
                    listOf("A verificare se la prima interpretazione spiega davvero gli elementi della scena", "A dimostrare che ogni interpretazione è sbagliata", "A sostituire l'analisi con un'opinione personale"),
                    0,
                    "La seconda lettura è un controllo critico: aiuta a capire se la tua tesi è motivata o se stai ignorando indizi contrari."
                )
            )
        ),
        CourseLesson(
            id = "framing_02",
            unit = "MODULO 2 · L'IMMAGINE",
            title = "L'inquadratura: scala, angolazione e composizione",
            subtitle = "Come il film organizza lo spazio e dirige lo sguardo",
            duration = "18–22 min",
            level = "Fondamentale",
            objectives = listOf(
                "Riconoscere le principali scale di inquadratura",
                "Leggere angolazione, altezza e composizione",
                "Descrivere il rapporto fra personaggio, ambiente e fuori campo"
            ),
            sections = listOf(
                LessonSection(
                    "1. Che cos'è un'inquadratura",
                    "L'inquadratura è l'immagine delimitata dai bordi dello schermo durante un determinato intervallo. Non è una finestra neutrale: seleziona una porzione di spazio, esclude tutto il resto e stabilisce una distanza fra spettatore e soggetto. Ogni inquadratura è quindi una scelta di inclusione ed esclusione.\n\nQuando osservi un piano, non limitarti a nominare il soggetto. Chiediti dove si trova nel quadro, quanto spazio occupa, che cosa gli sta intorno e quali informazioni vengono lasciate fuori."
                ),
                LessonSection(
                    "2. La scala dei piani",
                    "Il campo lunghissimo presenta una porzione molto ampia di ambiente: il personaggio può essere minuscolo o quasi invisibile. Il campo lungo rende leggibile il corpo nel suo rapporto con il luogo. Il piano americano inquadra approssimativamente dalle ginocchia in su; il piano medio dalla vita; il mezzo primo piano dal torace; il primo piano concentra l'attenzione sul volto; il primissimo piano isola una parte del volto o un dettaglio.\n\nQueste categorie sono strumenti descrittivi, non significati automatici. Un primo piano può creare intimità, ma può anche risultare freddo o minaccioso, a seconda di durata, luce, recitazione, suono e contesto."
                ),
                LessonSection(
                    "3. Angolazione, altezza e asse",
                    "L'angolazione descrive l'inclinazione della macchina da presa rispetto al soggetto: frontale, dall'alto, dal basso, obliqua. L'altezza riguarda la posizione della macchina rispetto al terreno o agli occhi del personaggio. Non confondere un'inquadratura dall'alto con una ripresa aerea: la prima può essere realizzata anche da pochi metri.\n\nUna ripresa dal basso può rendere un personaggio imponente, ma non sempre lo esalta: può anche deformarlo o farlo apparire grottesco. Una ripresa dall'alto può suggerire vulnerabilità, ma può anche essere semplicemente necessaria per mostrare la disposizione dei corpi."
                ),
                LessonSection(
                    "4. Composizione e gerarchia visiva",
                    "La composizione è la disposizione di linee, masse, figure, colori e vuoti all'interno del quadro. La regola dei terzi è una convenzione utile, non una legge estetica. Simmetrie, diagonali, cornici interne, profondità e zone vuote possono organizzare l'attenzione.\n\nChiediti che cosa guardi per primo e perché. Il volto è isolato dalla luce? Un oggetto è collocato al centro? Un personaggio è schiacciato sul bordo? Le linee architettoniche portano verso una figura o la separano dagli altri? La composizione può creare legami e distanze prima ancora che qualcuno parli."
                ),
                LessonSection(
                    "5. Campo, fuori campo e profondità",
                    "Il campo è ciò che l'inquadratura mostra; il fuori campo è lo spazio che resta oltre i suoi bordi ma continua a essere evocato da sguardi, suoni, movimenti o entrate e uscite. Un rumore proveniente da dietro la macchina da presa può farci immaginare una presenza senza mostrarla.\n\nLa profondità di campo riguarda l'estensione dello spazio che appare nitido davanti e dietro il piano di fuoco. Una profondità ampia può mantenere leggibili più piani dell'immagine; una profondità ridotta può isolare un dettaglio e rendere meno leggibile lo sfondo. Anche la messa a fuoco selettiva guida lo sguardo."
                )
            ),
            terms = listOf(
                LessonTerm("Piano", "Porzione di film compresa fra due stacchi; spesso usato anche per indicare la scala di ripresa."),
                LessonTerm("Composizione", "Organizzazione degli elementi visivi entro i bordi dell'inquadratura."),
                LessonTerm("Fuori campo", "Spazio non visibile ma suggerito o attivo nella scena."),
                LessonTerm("Profondità di campo", "Estensione della zona dell'immagine che appare nitida.")
            ),
            exercise = "Metti in pausa una scena tre volte. Per ogni immagine annota: scala del piano, altezza e angolazione, posizione del personaggio, elemento più evidente, elemento escluso o fuori campo. Confronta poi le tre immagini: che cosa cambia nel nostro rapporto con il personaggio?",
            questions = listOf(
                CourseQuestion("Quale scelta descrive la composizione?", listOf("La disposizione di figure, linee e spazi nel quadro", "La velocità con cui scorrono i titoli di coda", "Il numero totale delle scene"), 0, "La composizione riguarda l'organizzazione visiva all'interno dei bordi dell'inquadratura."),
                CourseQuestion("Un suono proveniente da uno spazio non mostrato è un esempio di…", listOf("Profondità di campo", "Fuori campo", "Campo lunghissimo"), 1, "Il fuori campo comprende lo spazio esterno all'immagine ma evocato dalla scena."),
                CourseQuestion("Un primo piano significa sempre che il personaggio è emotivamente vicino allo spettatore?", listOf("Sì, per definizione", "No: l'effetto dipende anche da contesto, durata, luce e suono", "Sì, ma soltanto nei film muti"), 1, "La scala del piano contribuisce all'effetto, ma non determina da sola un significato.")
            )
        ),
        CourseLesson(
            id = "camera_03",
            unit = "MODULO 2 · L'IMMAGINE",
            title = "Movimenti di macchina e messa in scena",
            subtitle = "Il movimento della macchina da presa e quello dei corpi nello spazio",
            duration = "18–22 min",
            level = "Intermedio",
            objectives = listOf(
                "Distinguere panoramica, carrello, dolly, zoom e macchina a mano",
                "Osservare come si muovono attori e oggetti dentro il quadro",
                "Analizzare il rapporto fra movimento della macchina e informazione narrativa"
            ),
            sections = listOf(
                LessonSection(
                    "1. La macchina da presa può restare ferma o muoversi",
                    "Un'inquadratura fissa mantiene immutata la posizione della macchina da presa: ciò che cambia è quello che avviene davanti a essa. Una panoramica ruota la macchina sul proprio asse, orizzontalmente o verticalmente. Un carrello sposta fisicamente la macchina nello spazio; il movimento può avvicinare, allontanare o accompagnare un soggetto. Il dolly è una piattaforma mobile usata per movimenti fluidi, spesso su ruote o binari.\n\nLo zoom modifica la lunghezza focale dell'obiettivo senza spostare fisicamente la macchina. Per questo non produce esattamente lo stesso rapporto prospettico di un avvicinamento in carrello."
                ),
                LessonSection(
                    "2. Movimento e punto di vista",
                    "Una carrellata in avanti può avvicinarci a un dettaglio o trasformare un elemento dello sfondo nel centro dell'attenzione. Un arretramento può rivelare lo spazio attorno a un personaggio. Un movimento laterale può accompagnare un dialogo, mostrare nuovi elementi o farci percepire una distanza.\n\nNon assegnare un significato fisso ai movimenti. La domanda utile è: quale informazione viene rivelata, nascosta o trasformata durante il movimento? Il piano cambia il nostro rapporto con lo spazio e con il sapere dei personaggi?"
                ),
                LessonSection(
                    "3. La macchina a mano e la stabilità",
                    "La macchina a mano può introdurre oscillazioni e irregolarità, ma non è sinonimo automatico di realismo o urgenza. Può produrre vicinanza fisica, instabilità, disorientamento oppure una sensazione di osservazione spontanea. Anche una macchina perfettamente stabile può risultare inquietante, se mantiene una distanza imperturbabile da un evento violento.\n\nValuta sempre la relazione fra movimento, durata, recitazione, montaggio e suono."
                ),
                LessonSection(
                    "4. La messa in scena",
                    "La messa in scena comprende ciò che viene predisposto davanti alla macchina da presa: scenografia, oggetti, costumi, trucco, illuminazione, posizione e movimento degli attori. Non coincide con la sola scenografia. Un oggetto sul tavolo può diventare importante perché un personaggio lo evita, lo sposta o lo nasconde.\n\nOsserva le entrate e le uscite, le distanze fra i corpi, le linee di sguardo e i cambiamenti di posizione. La disposizione nello spazio può esprimere potere, dipendenza, intimità o conflitto senza bisogno di dichiararli nel dialogo."
                ),
                LessonSection(
                    "5. Blocking: coreografia dei personaggi",
                    "Il termine blocking indica l'organizzazione dei movimenti e delle posizioni degli attori durante la scena. Segui una conversazione e nota chi resta seduto, chi si alza, chi attraversa la stanza e chi rimane immobile. Il movimento di un personaggio può modificare la gerarchia della scena: chi occupa il centro? Chi controlla la porta? Chi è costretto a guardare verso l'alto?\n\nIl blocking è anche un modo per raccontare. Quando cambia la relazione fra i personaggi, può cambiare la loro posizione nello spazio."
                )
            ),
            terms = listOf(
                LessonTerm("Panoramica", "Rotazione della macchina da presa sul proprio asse."),
                LessonTerm("Carrello", "Spostamento fisico della macchina da presa nello spazio."),
                LessonTerm("Zoom", "Variazione della lunghezza focale senza traslazione della macchina."),
                LessonTerm("Messa in scena", "Organizzazione di corpi, oggetti, ambiente, costumi e luce davanti alla macchina da presa."),
                LessonTerm("Blocking", "Coreografia di posizioni e movimenti degli attori nella scena.")
            ),
            exercise = "Scegli una scena con due personaggi. Disegna o descrivi la pianta dello spazio: porte, tavolo, finestre e posizione iniziale dei corpi. Segna ogni movimento importante e indica quando la macchina da presa si muove. Domandati se il cambiamento di posizione modifica chi sembra avere il controllo.",
            questions = listOf(
                CourseQuestion("Qual è la differenza fondamentale fra carrello in avanti e zoom in avanti?", listOf("Il carrello sposta fisicamente la macchina; lo zoom cambia la focale", "Sono due termini identici", "Lo zoom sposta la macchina su binari"), 0, "Il carrello modifica la posizione della macchina nello spazio; lo zoom modifica la focale."),
                CourseQuestion("Che cosa comprende il blocking?", listOf("Solo il montaggio finale", "Posizioni e movimenti degli attori nello spazio", "La scelta della colonna sonora"), 1, "Il blocking organizza la coreografia dei corpi nella scena."),
                CourseQuestion("Per interpretare un movimento di macchina è più utile chiedersi…", listOf("Se il movimento è costoso", "Quale informazione o relazione cambia durante il movimento", "Se la macchina è sempre in movimento"), 1, "L'analisi parte dalla funzione concreta del movimento nel contesto della sequenza.")
            )
        ),
        CourseLesson(
            id = "light_04",
            unit = "MODULO 3 · FOTOGRAFIA E SUONO",
            title = "Luce, ombra e colore",
            subtitle = "La fotografia come organizzazione dell'atmosfera e dell'informazione",
            duration = "18–22 min",
            level = "Intermedio",
            objectives = listOf(
                "Riconoscere direzione, qualità e contrasto della luce",
                "Osservare palette cromatiche e variazioni di colore",
                "Evitare associazioni automatiche fra un colore e un'emozione"
            ),
            sections = listOf(
                LessonSection(
                    "1. La luce rende visibile e organizza",
                    "La fotografia cinematografica non consiste semplicemente nel rendere visibili gli oggetti. La luce seleziona, modella, separa e nasconde. Una figura può emergere da uno sfondo scuro, confondersi con esso oppure essere divisa in zone illuminate e in ombra.\n\nOsserva da dove sembra provenire la luce, quali superfici colpisce, quali dettagli lascia invisibili e quanto sono nette le ombre. La luce può sembrare naturale, artificiale, diffusa o direzionale; il suo effetto dipende dalla scena e dalla relazione con i personaggi."
                ),
                LessonSection(
                    "2. Direzione e qualità",
                    "La luce frontale illumina il soggetto da una posizione vicina alla macchina da presa e tende a ridurre alcune ombre sul volto. La luce laterale evidenzia i volumi e può dividere il volto in zone differenti. La controluce proviene da dietro il soggetto e può disegnarne il profilo o trasformarlo in una silhouette.\n\nUna luce dura produce ombre dai bordi netti; una luce morbida crea transizioni più graduali. Queste definizioni descrivono caratteristiche visive: non implicano di per sé mistero, bellezza o pericolo."
                ),
                LessonSection(
                    "3. Contrasto e rapporto fra luce e ombra",
                    "Il contrasto riguarda la differenza fra le zone più luminose e quelle più scure. Un'immagine ad alto contrasto può separare nettamente le forme e lasciare aree poco leggibili. Un'immagine a basso contrasto può apparire più uniforme e delicata.\n\nLa gestione delle ombre può avere una funzione narrativa. Se il volto di un personaggio resta parzialmente nascosto, lo spettatore riceve meno informazioni visive. Se un ambiente è illuminato in modo uniforme, lo spazio diventa più leggibile, ma non necessariamente più rassicurante."
                ),
                LessonSection(
                    "4. Il colore come relazione",
                    "Per analizzare il colore, individua prima i colori dominanti e le relazioni fra loro: colori caldi e freddi, saturazione, contrasto, ricorrenze e cambiamenti. Una palette può rimanere stabile per tutto il film oppure trasformarsi in corrispondenza con luoghi, relazioni o fasi narrative.\n\nEvita il dizionario rigido «rosso uguale passione» o «blu uguale tristezza». Lo stesso rosso può segnalare pericolo, festa, appartenenza politica, desiderio o semplicemente essere il colore di un oggetto importante. Il significato nasce dall'uso concreto e dal contesto."
                ),
                LessonSection(
                    "5. Continuità e trasformazione visiva",
                    "Confronta due momenti del film: la luce e il colore restano coerenti? Un personaggio cambia ambiente e viene illuminato diversamente? Un oggetto colorato ricompare in scene distanti? La continuità cromatica può unificare spazi e tempi; una rottura può segnalare una transizione, un ricordo o un cambiamento percettivo.\n\nLa fotografia va letta insieme a scenografia, costumi, trucco e post-produzione. Ciò che percepiamo come colore del film è il risultato di scelte che coinvolgono l'intera immagine."
                )
            ),
            terms = listOf(
                LessonTerm("Key light", "Luce principale che definisce l'illuminazione del soggetto."),
                LessonTerm("Fill light", "Luce di riempimento che controlla le ombre create dalla luce principale."),
                LessonTerm("Controluce", "Luce collocata dietro il soggetto rispetto alla macchina da presa."),
                LessonTerm("Saturazione", "Intensità o purezza percepita di un colore."),
                LessonTerm("Palette", "Insieme dei colori dominanti e delle loro relazioni in un'opera.")
            ),
            exercise = "Confronta due scene dello stesso film. Per ciascuna descrivi la direzione apparente della luce, la durezza delle ombre, i tre colori più evidenti e il loro rapporto con costumi e ambienti. Solo alla fine prova a spiegare che cosa cambia nell'atmosfera o nel punto di vista.",
            questions = listOf(
                CourseQuestion("Che cosa descrive una luce dura?", listOf("Ombre dai bordi relativamente netti", "Una scena con volume sonoro elevato", "Una luce sempre fredda"), 0, "La durezza della luce riguarda la definizione dei bordi delle ombre."),
                CourseQuestion("Perché è rischioso attribuire un significato fisso a ogni colore?", listOf("Perché i colori non sono mai visibili al cinema", "Perché il significato dipende dall'uso e dal contesto", "Perché ogni film usa soltanto bianco e nero"), 1, "Il colore va interpretato considerando ricorrenze, relazioni, oggetti e contesto narrativo."),
                CourseQuestion("Che cosa osserva l'analisi della palette?", listOf("Solo il colore dei titoli", "Le relazioni e le ricorrenze fra i colori dominanti", "Il numero di lampade sul set"), 1, "La palette è un sistema di relazioni cromatiche, non un elenco di singoli colori.")
            )
        ),
        CourseLesson(
            id = "editing_05",
            unit = "MODULO 4 · MONTAGGIO E NARRAZIONE",
            title = "Montaggio: continuità, ellissi e ritmo",
            subtitle = "Come gli stacchi costruiscono spazio, tempo e idee",
            duration = "20–25 min",
            level = "Intermedio",
            objectives = listOf(
                "Comprendere il piano e lo stacco come unità del montaggio",
                "Riconoscere raccordi, ellissi e montaggio alternato",
                "Analizzare il ritmo senza ridurlo alla velocità dei tagli"
            ),
            sections = listOf(
                LessonSection(
                    "1. Il montaggio crea relazioni",
                    "Il montaggio è il processo con cui le inquadrature vengono selezionate e ordinate. Non si limita a unire immagini: stabilisce rapporti fra luoghi, tempi, gesti, informazioni e punti di vista. Due immagini accostate possono sembrare appartenere allo stesso spazio, suggerire che un evento ne provoca un altro oppure creare un'associazione intellettuale.\n\nPer questo il significato di un piano non dipende soltanto da ciò che contiene, ma anche da ciò che lo precede e lo segue."
                ),
                LessonSection(
                    "2. Continuità e raccordi",
                    "Il montaggio di continuità cerca di rendere leggibile l'azione attraverso raccordi di sguardo, movimento, direzione e posizione. Il raccordo sull'asse mantiene una relazione spaziale simile fra due inquadrature di diversa scala. Il raccordo di sguardo mostra un personaggio che guarda e poi ciò che vede. Il campo-controcampo organizza spesso una conversazione alternando i due interlocutori.\n\nLa continuità è una convenzione potente, ma non è invisibile per definizione. Può essere interrotta o resa evidente quando il film vuole disorientare, sorprendere o far notare il dispositivo."
                ),
                LessonSection(
                    "3. Ellissi e durata",
                    "Un'ellissi elimina un segmento di tempo ritenuto non necessario alla comprensione o volutamente sottratto allo spettatore. Se vediamo una persona uscire di casa e poi arrivare in un'altra città, il viaggio può essere stato omesso. L'ellissi comprime il tempo del racconto rispetto al tempo degli eventi.\n\nAl contrario, un film può dilatare un momento attraverso ripetizioni, rallentamenti, attese o piani prolungati. Domandati perché un gesto ordinario riceve molto tempo, oppure perché un evento importante viene saltato."
                ),
                LessonSection(
                    "4. Montaggio alternato e parallelo",
                    "Il montaggio alternato passa da una linea d'azione a un'altra, spesso per far percepire che due eventi si svolgono nello stesso momento. Può creare attesa quando le linee stanno per incontrarsi. Il montaggio parallelo accosta invece azioni o situazioni per creare un confronto tematico o visivo; non è necessario che accadano nello stesso momento.\n\nQueste etichette descrivono procedimenti, non garantiscono un effetto. Per capire che cosa producono, verifica quali informazioni possiede lo spettatore e quale relazione viene suggerita fra le linee."
                ),
                LessonSection(
                    "5. Ritmo: più del numero di tagli",
                    "Il ritmo nasce dalla durata dei piani, dalla densità degli eventi, dai movimenti interni all'inquadratura, dal suono, dalla musica e dalle attese. Una sequenza con pochi tagli può essere tesa se la macchina si muove o se un suono annuncia qualcosa. Una successione di tagli rapidi può risultare energica, confusa, comica o meccanica.\n\nQuando descrivi il ritmo, indica sempre che cosa lo produce: durata, ripetizione, accelerazione, interruzione, contrasto fra immagini o rapporto con il suono."
                )
            ),
            terms = listOf(
                LessonTerm("Stacco", "Passaggio diretto da un'inquadratura alla successiva."),
                LessonTerm("Raccordo", "Relazione di continuità fra due inquadrature, per esempio di sguardo o movimento."),
                LessonTerm("Ellissi", "Omissione di un intervallo temporale del racconto."),
                LessonTerm("Campo-controcampo", "Alternanza di inquadrature che mostrano interlocutori o punti di vista contrapposti."),
                LessonTerm("Montaggio alternato", "Alternanza fra linee d'azione presentate come simultanee o convergenti.")
            ),
            exercise = "Prendi una conversazione di almeno un minuto. Conta gli stacchi e annota quando il film mostra chi parla, chi ascolta e lo spazio fra i due. Poi individua un momento in cui il montaggio modifica il significato della battuta o la tua attesa. Scrivi perché.",
            questions = listOf(
                CourseQuestion("Che cosa fa un'ellissi?", listOf("Mostra ogni secondo dell'azione", "Omette un intervallo di tempo", "Aumenta sempre il numero di inquadrature"), 1, "L'ellissi salta una porzione di tempo del racconto."),
                CourseQuestion("Che cosa distingue il montaggio alternato?", listOf("Alterna linee d'azione presentate come simultanee", "Usa soltanto immagini fisse", "Elimina ogni rapporto temporale"), 0, "L'alternanza crea una relazione fra eventi che lo spettatore percepisce come contemporanei o convergenti."),
                CourseQuestion("Il ritmo di una sequenza dipende soltanto dalla frequenza degli stacchi?", listOf("Sì, sempre", "No: anche durata, movimenti, suono e attese incidono", "Solo nei film muti"), 1, "Il ritmo è il risultato di più componenti audiovisive e narrative.")
            )
        ),
        CourseLesson(
            id = "sound_06",
            unit = "MODULO 3 · FOTOGRAFIA E SUONO",
            title = "Suono, voce, musica e silenzio",
            subtitle = "Ascoltare il film: ciò che è dentro e fuori dalla scena",
            duration = "18–22 min",
            level = "Intermedio",
            objectives = listOf(
                "Distinguere suono diegetico ed extradiegetico",
                "Riconoscere voce, rumore, ambiente e musica",
                "Osservare come il suono anticipa, contraddice o completa l'immagine"
            ),
            sections = listOf(
                LessonSection(
                    "1. Il suono non accompagna soltanto l'immagine",
                    "Nel cinema il suono costruisce lo spazio, orienta l'attenzione, produce aspettative e può contraddire ciò che vediamo. Un ambiente sonoro può far sembrare abitato un luogo vuoto; una voce fuori campo può collegare tempi e spazi diversi; una musica può trasformare il senso di un gesto.\n\nPer analizzare una scena, prova ad ascoltarla senza guardare lo schermo. Elenca voci, rumori, musica, silenzi e distanze. Poi riguardala e nota quali suoni sono associati a una fonte visibile."
                ),
                LessonSection(
                    "2. Diegetico ed extradiegetico",
                    "Un suono diegetico appartiene al mondo narrativo: un personaggio parla, una radio è accesa, un'auto passa nella strada. Un suono extradiegetico non proviene da una fonte presente nel mondo della scena, come spesso accade con la musica di commento composta per lo spettatore.\n\nLa distinzione può diventare ambigua: una musica extradiegetica può trasformarsi in musica proveniente da un giradischi mostrato in scena. Questo passaggio può modificare il rapporto dello spettatore con il film."
                ),
                LessonSection(
                    "3. Voce, rumore e ambiente",
                    "La voce trasmette parole ma anche esitazioni, accenti, respiri, intensità e distanza. Il rumore può rendere credibile un ambiente oppure diventare un elemento ritmico o simbolico. Il suono ambientale stabilisce la dimensione di uno spazio: riverbero, eco e attenuazione suggeriscono dimensioni e materiali differenti.\n\nChiediti se il suono è sincronizzato con la fonte, se è vicino o lontano, se resta costante o cambia durante la sequenza."
                ),
                LessonSection(
                    "4. Musica e rapporto con l'immagine",
                    "La musica può anticipare un pericolo, commentare un evento, creare contrasto ironico o prolungare una sensazione. Non dire soltanto «la musica rende la scena triste»: descrivi tempo, intensità, strumenti, andamento e punto in cui entra o si interrompe.\n\nUna musica allegra su un'immagine violenta può produrre straniamento; un'assenza di musica può rendere più evidente un rumore minimo. L'effetto nasce dal rapporto fra traccia sonora e immagine."
                ),
                LessonSection(
                    "5. Il silenzio è una scelta",
                    "Il silenzio cinematografico è spesso una riduzione selettiva del suono, non un'assenza assoluta. Può far emergere un respiro, un movimento o un rumore che in precedenza sarebbe passato inosservato. Può interrompere una continuità emotiva e costringere lo spettatore a osservare diversamente.\n\nIndividua quando il suono scompare, che cosa resta udibile e quanto dura la sospensione. Un silenzio breve può essere più incisivo di una lunga colonna musicale."
                )
            ),
            terms = listOf(
                LessonTerm("Diegetico", "Suono appartenente al mondo narrativo del film."),
                LessonTerm("Extradiegetico", "Suono che non proviene da una fonte interna al mondo della scena."),
                LessonTerm("Fuori campo sonoro", "Suono la cui fonte non è visibile nell'inquadratura."),
                LessonTerm("Sound design", "Progettazione e organizzazione complessiva dei suoni del film.")
            ),
            exercise = "Scegli una sequenza e crea una piccola mappa sonora: indica ogni ingresso o uscita di musica, voci, rumori e ambiente. Segna quali fonti sono visibili e quali no. Individua il momento in cui il suono cambia la tua interpretazione dell'immagine.",
            questions = listOf(
                CourseQuestion("Una canzone che esce da una radio mostrata nella scena è…", listOf("Diegetica", "Sempre extradiegetica", "Un effetto di montaggio"), 0, "La fonte appartiene al mondo narrativo e può essere riconosciuta dai personaggi."),
                CourseQuestion("Quale funzione può avere un rumore fuori campo?", listOf("Nessuna: è sempre decorativo", "Evocare uno spazio o una presenza non mostrata", "Sostituire il montaggio"), 1, "Il suono può ampliare lo spazio oltre i limiti dell'inquadratura."),
                CourseQuestion("Perché il silenzio può essere espressivo?", listOf("Perché elimina ogni informazione", "Perché rende percepibili suoni minimi e modifica l'attesa", "Perché significa sempre pace"), 1, "La sottrazione sonora cambia la gerarchia dell'ascolto e l'attenzione dello spettatore.")
            )
        ),
        CourseLesson(
            id = "story_07",
            unit = "MODULO 4 · MONTAGGIO E NARRAZIONE",
            title = "Sceneggiatura, personaggi e punto di vista",
            subtitle = "Come il film distribuisce informazioni, desideri e conflitti",
            duration = "20–25 min",
            level = "Intermedio",
            objectives = listOf(
                "Distinguere fabula, intreccio e ordine del racconto",
                "Analizzare obiettivi, ostacoli e trasformazioni dei personaggi",
                "Riconoscere chi sa che cosa e da quale prospettiva"
            ),
            sections = listOf(
                LessonSection(
                    "1. Storia e racconto",
                    "La fabula è la ricostruzione cronologica e causale degli eventi; l'intreccio è l'ordine in cui il film li presenta. Un film può iniziare dalla fine, introdurre un flashback o nascondere informazioni per poi rivelarle. La storia risponde alla domanda «che cosa è accaduto?»; il racconto chiede «in quale ordine e con quali informazioni lo veniamo a sapere?».\n\nLa differenza è importante perché il modo in cui il film distribuisce le informazioni determina attesa, sorpresa, mistero e coinvolgimento."
                ),
                LessonSection(
                    "2. Desiderio, obiettivo e ostacolo",
                    "Un personaggio non è definito soltanto da caratteristiche psicologiche o da un'etichetta morale. Osserva che cosa vuole ottenere, quale ostacolo incontra, quali strategie adotta e che cosa rischia di perdere. Un conflitto può essere esterno, fra personaggi o contro un ambiente, ma anche interno, fra desideri incompatibili.\n\nUn personaggio interessante non deve per forza cambiare: può restare coerente, fallire, irrigidirsi o scoprire che il suo obiettivo era mal posto. L'analisi descrive il percorso, non assegna diagnosi."
                ),
                LessonSection(
                    "3. Causalità e struttura",
                    "Le scene si collegano attraverso rapporti di causa, conseguenza, contrasto o semplice successione. Un evento può generare una decisione che produce un nuovo ostacolo. In altre opere, episodi relativamente autonomi costruiscono un ritratto di ambiente o personaggio.\n\nIndividua i momenti in cui qualcosa cambia: una decisione, una scoperta, un incontro, una perdita o un rifiuto. Non tutte le scene devono far avanzare la trama; alcune costruiscono atmosfera, relazioni o conoscenza del mondo."
                ),
                LessonSection(
                    "4. Focalizzazione e sapere dello spettatore",
                    "Il film può mostrarci ciò che sa un personaggio, offrirci informazioni che lui ignora oppure limitare il nostro sapere più di quanto ne sappiano gli altri personaggi. Questa distribuzione delle informazioni produce suspense, sorpresa, ironia drammatica o identificazione.\n\nDomandati chi vede, chi ascolta, chi conosce un segreto e quando lo spettatore viene messo al corrente. La macchina da presa non coincide sempre con lo sguardo di un personaggio, anche se può assumere temporaneamente il suo punto di vista."
                ),
                LessonSection(
                    "5. Dialogo e sottotesto",
                    "Il dialogo non comunica solo il contenuto letterale delle frasi. Una battuta può evitare una domanda, nascondere una paura, esercitare potere o cambiare argomento. Il sottotesto è ciò che la scena lascia intendere senza dichiararlo esplicitamente.\n\nConfronta parole, gesti, pause, sguardi e tono. Se un personaggio dice «va tutto bene» mentre evita lo sguardo e si allontana, il senso nasce dalla contraddizione fra linguaggio verbale e comportamento."
                )
            ),
            terms = listOf(
                LessonTerm("Fabula", "Ricostruzione cronologica e causale degli eventi della storia."),
                LessonTerm("Intreccio", "Ordine e modalità con cui il racconto presenta gli eventi."),
                LessonTerm("Focalizzazione", "Distribuzione delle informazioni rispetto al sapere o alla percezione dei personaggi."),
                LessonTerm("Sottotesto", "Significato implicito che emerge dalla relazione fra parole, gesti e contesto.")
            ),
            exercise = "Scegli un personaggio e ricostruisci il suo percorso in cinque passaggi: obiettivo iniziale, ostacolo, decisione, conseguenza e situazione finale. Poi indica una scena in cui lo spettatore sa qualcosa che il personaggio ignora, oppure il contrario.",
            questions = listOf(
                CourseQuestion("La fabula è…", listOf("L'ordine in cui il film mostra le scene", "La ricostruzione cronologica degli eventi", "Il dialogo principale"), 1, "La fabula organizza gli avvenimenti in ordine cronologico e causale."),
                CourseQuestion("Che cosa produce suspense in molte narrazioni?", listOf("La distribuzione controllata delle informazioni", "L'assenza di personaggi", "Il solo uso della musica"), 0, "La suspense dipende spesso da ciò che lo spettatore sa, sospetta o ignora."),
                CourseQuestion("Il sottotesto emerge soprattutto da…", listOf("Una spiegazione esplicita del narratore", "La relazione fra parole, gesti, pause e contesto", "La durata dei titoli di testa"), 1, "Il sottotesto è il significato implicito che nasce dalla scena nel suo insieme.")
            )
        ),
        CourseLesson(
            id = "history_08",
            unit = "MODULO 5 · STORIA E MOVIMENTI",
            title = "Dalle origini al cinema classico",
            subtitle = "Il cinema come invenzione tecnica, spettacolo e linguaggio",
            duration = "22–28 min",
            level = "Storico",
            objectives = listOf(
                "Comprendere la pluralità delle prime forme cinematografiche",
                "Distinguere attrazione, narrazione e sviluppo del montaggio",
                "Riconoscere alcuni principi del cinema classico"
            ),
            sections = listOf(
                LessonSection(
                    "1. Le origini non sono un unico momento",
                    "Il cinema nasce dall'intreccio di ricerche ottiche, fotografia, dispositivi di ripresa e proiezione e forme di spettacolo già esistenti. Il 1895 è una data convenzionale molto importante per le proiezioni pubbliche dei fratelli Lumière a Parigi, ma non esaurisce la storia delle immagini in movimento. Esperimenti, apparecchi e proiezioni erano già in corso in diversi paesi.\n\nStudiare le origini significa evitare il racconto semplicistico di un'invenzione attribuita a un solo individuo. Il cinema è il risultato di contributi tecnici e culturali molteplici."
                ),
                LessonSection(
                    "2. Lumière e Méliès: due tendenze, non due caselle",
                    "I film dei Lumière sono associati alla registrazione di scene quotidiane, vedute e attività sociali. Georges Méliès lavora invece con trucchi, trasformazioni, scenografie e mondi fantastici, portando nel cinema la propria esperienza teatrale e illusionistica.\n\nLa distinzione fra realismo e fantasia è utile per iniziare, ma non deve diventare una separazione assoluta. Le vedute Lumière sono comunque costruite attraverso una posizione della macchina e una scelta del soggetto; i film di Méliès possono raccontare storie e usare osservazioni del mondo reale."
                ),
                LessonSection(
                    "3. Dal quadro autonomo al racconto articolato",
                    "Nel primo cinema molte vedute sono costruite come attrazioni: invitano a guardare un evento, un gesto, un trucco o una composizione. Progressivamente si sviluppano forme narrative più articolate, con scene, raccordi e montaggi che collegano luoghi e azioni.\n\nIl montaggio consente di costruire uno spazio e un tempo non presenti in una singola ripresa. La crescita del linguaggio non è però una linea inevitabile verso un modello unico: pratiche diverse continuano a convivere."
                ),
                LessonSection(
                    "4. Il cinema classico hollywoodiano",
                    "Il cinema classico sviluppa convenzioni che rendono la narrazione generalmente leggibile: causalità, obiettivi dei personaggi, continuità spaziale, montaggio di raccordo e organizzazione del punto di vista. Lo spettatore è spesso guidato a seguire l'azione senza soffermarsi sul taglio.\n\nQuesto sistema non è una regola universale né una formula priva di eccezioni. È un insieme storico di pratiche estetiche e industriali. La sua efficacia sta anche nel rendere naturali convenzioni che sono state apprese e consolidate nel tempo."
                ),
                LessonSection(
                    "5. Guardare storicamente",
                    "Quando analizzi un film del passato, considera le tecnologie disponibili, i sistemi produttivi, i luoghi di proiezione, le aspettative del pubblico e le forme artistiche contemporanee. Non giudicare un'opera soltanto in base a ciò che il cinema ha fatto decenni dopo.\n\nConfronta le scelte del film con le possibilità del suo momento storico: che cosa sperimenta? Che cosa eredita? Quale convenzione usa in modo particolare?"
                )
            ),
            terms = listOf(
                LessonTerm("Veduta", "Breve ripresa che presenta un luogo, un evento o un'attività."),
                LessonTerm("Attrazione", "Forma spettacolare che mette in primo piano la capacità dell'immagine di stupire o mostrare."),
                LessonTerm("Continuità", "Organizzazione che rende leggibili rapporti spaziali e temporali fra inquadrature."),
                LessonTerm("Sistema classico", "Insieme storico di convenzioni narrative e formali consolidatesi soprattutto nell'industria hollywoodiana.")
            ),
            exercise = "Scegli una breve sequenza di cinema delle origini e una sequenza di un film classico. Confronta durata dei piani, organizzazione dello spazio, funzione dello spettatore e modo in cui le immagini costruiscono il racconto. Non chiederti quale sia «più evoluta»: descrivi le diverse funzioni.",
            questions = listOf(
                CourseQuestion("Perché il 1895 non basta da solo a raccontare la nascita del cinema?", listOf("Perché il cinema è stato inventato soltanto nel Novecento", "Perché la nascita coinvolge ricerche e dispositivi precedenti e paralleli", "Perché i Lumière non hanno mai proiettato film"), 1, "Le proiezioni pubbliche del 1895 sono una tappa simbolica, non l'intera storia dell'invenzione."),
                CourseQuestion("Quale aspetto è associato in modo particolare a Méliès?", listOf("Trucchi, trasformazioni e scenografie", "La sola registrazione di eventi sportivi", "Il sonoro stereofonico"), 0, "Méliès sperimenta con trucchi ottici, arresti di macchina e allestimenti scenici."),
                CourseQuestion("Il cinema classico è meglio inteso come…", listOf("Un insieme storico di convenzioni", "Una legge naturale del racconto", "Un genere cinematografico unico"), 0, "È un sistema di pratiche narrative e formali sviluppate storicamente, con molte varianti.")
            )
        ),
        CourseLesson(
            id = "movements_09",
            unit = "MODULO 5 · STORIA E MOVIMENTI",
            title = "Avanguardie, neorealismo e cinema moderno",
            subtitle = "Quando il cinema mette in discussione le proprie regole",
            duration = "25–30 min",
            level = "Storico",
            objectives = listOf(
                "Riconoscere alcuni tratti delle avanguardie degli anni Venti",
                "Comprendere il neorealismo come fenomeno storico ed estetico",
                "Individuare alcune rotture introdotte dal cinema moderno"
            ),
            sections = listOf(
                LessonSection(
                    "1. Le avanguardie non sono un unico stile",
                    "Negli anni Venti diversi movimenti sperimentano con forma, ritmo, spazio e montaggio. L'espressionismo tedesco usa scenografie deformate, ombre e prospettive non naturalistiche; l'impressionismo francese esplora soggettività, percezione e ritmo; il cinema sovietico studia il montaggio come costruzione di relazioni e idee; il dadaismo e il surrealismo sperimentano associazioni, gioco e immagini non subordinate alla logica narrativa tradizionale.\n\nQueste esperienze non costituiscono un blocco omogeneo. Hanno contesti, obiettivi e linguaggi diversi, ma condividono la volontà di ampliare le possibilità dell'immagine."
                ),
                LessonSection(
                    "2. Il montaggio sovietico",
                    "Per Sergej Ėjzenštejn il montaggio può funzionare come conflitto fra inquadrature: l'accostamento genera un'idea che non coincide con la semplice somma delle immagini. Dziga Vertov sviluppa una riflessione diversa sul cinema come occhio meccanico e organizzazione del reale. Lev Kulešov studia gli effetti prodotti dall'accostamento di immagini e dalla relazione fra un volto e ciò che lo circonda.\n\nNon ridurre il montaggio sovietico a «tagli veloci»: la sua posta in gioco è il modo in cui le immagini pensano e costruiscono relazioni."
                ),
                LessonSection(
                    "3. Il neorealismo italiano",
                    "Nel secondo dopoguerra, il neorealismo porta al centro condizioni materiali, lavoro, povertà, luoghi reali, conflitti sociali e soggetti spesso marginali. Rossellini, De Sica, Visconti e altri autori sviluppano percorsi differenti. Riprese in esterni e interpreti non professionisti sono pratiche importanti, ma non definiscono da sole il movimento.\n\nIl neorealismo è una risposta estetica e morale a un contesto storico. Non è semplicemente «girare per strada» né un sinonimo di documentario."
                ),
                LessonSection(
                    "4. La Nouvelle Vague e la libertà formale",
                    "Alla fine degli anni Cinquanta in Francia, la Nouvelle Vague mette in discussione convenzioni narrative e produttive. Riprese in esterni, troupe leggere, montaggio discontinuo, improvvisazione e riferimenti cinefili diventano strumenti di una ricerca personale. Godard, Truffaut, Varda e altri autori non condividono però un unico stile.\n\nLa discontinuità può rendere visibile il montaggio, creare un rapporto diretto con il presente o interrompere l'illusione di un racconto perfettamente fluido."
                ),
                LessonSection(
                    "5. Autorialità e cinema moderno",
                    "Nel cinema moderno il racconto può diventare più ambiguo, aperto e frammentato. I personaggi non sempre perseguono obiettivi chiari; le scene possono dilatare l'attesa; il finale può lasciare domande senza soluzione. Il film invita lo spettatore a partecipare alla costruzione del senso.\n\nNon confondere apertura con casualità. Anche un racconto ellittico o ambiguo organizza attentamente informazioni, tempi, immagini e suoni. L'analisi deve spiegare come viene prodotta l'incertezza."
                )
            ),
            terms = listOf(
                LessonTerm("Avanguardia", "Ricerca artistica che sperimenta e mette in discussione convenzioni consolidate."),
                LessonTerm("Montaggio intellettuale", "Accostamento di immagini pensato per produrre una relazione concettuale."),
                LessonTerm("Neorealismo", "Fenomeno storico e culturale del cinema italiano del dopoguerra, attento a realtà sociali e condizioni materiali."),
                LessonTerm("Cinema moderno", "Insieme di pratiche che rendono più visibili soggettività, discontinuità e ambiguità del racconto.")
            ),
            exercise = "Scegli un film appartenente a uno dei movimenti affrontati. Individua una scelta formale ricorrente e collegala al contesto storico senza ridurre il film a un documento del suo tempo. Formula una tesi e sostienila con due momenti precisi.",
            questions = listOf(
                CourseQuestion("Che cosa cerca il montaggio intellettuale?", listOf("Produrre una relazione concettuale fra immagini", "Nascondere ogni taglio", "Mantenere sempre la cronologia"), 0, "L'accostamento può produrre un'idea che emerge dal conflitto o dalla relazione fra inquadrature."),
                CourseQuestion("Il neorealismo è definito soltanto dall'uso di attori non professionisti?", listOf("Sì", "No: comprende scelte estetiche, produttive e storiche più ampie", "Sì, ma solo nei film a colori"), 1, "Il movimento è plurale e non si riduce a una singola tecnica produttiva."),
                CourseQuestion("Una narrazione moderna ambigua è necessariamente casuale?", listOf("Sì, non segue alcuna organizzazione", "No: l'ambiguità è costruita attraverso scelte precise", "Sì, perché non esistono più personaggi"), 1, "L'incertezza può essere un effetto attentamente organizzato dal film.")
            )
        ),
        CourseLesson(
            id = "writing_10",
            unit = "MODULO 6 · SCRIVERE E DISCUTERE",
            title = "Scrivere un'analisi cinematografica",
            subtitle = "Dagli appunti a un discorso chiaro, verificabile e aperto al dibattito",
            duration = "20–25 min",
            level = "Laboratorio",
            objectives = listOf(
                "Organizzare un'analisi con una tesi centrale",
                "Scegliere esempi pertinenti e descriverli con precisione",
                "Preparare domande e obiezioni per una discussione pubblica"
            ),
            sections = listOf(
                LessonSection(
                    "1. Scegliere un oggetto preciso",
                    "Un'analisi efficace non deve raccontare tutto il film. Può concentrarsi su una sequenza, una relazione fra personaggi, un motivo visivo ricorrente, un uso del suono o una scelta narrativa. Più l'oggetto è circoscritto, più puoi descriverlo con precisione.\n\nEvita argomenti troppo ampi come «il film parla della società». Prova a trasformarli in domande: «in che modo il film mette in rapporto il personaggio con lo spazio urbano?» oppure «come cambia il punto di vista quando la storia passa al passato?»."
                ),
                LessonSection(
                    "2. Formulare una tesi",
                    "La tesi è l'idea che vuoi sostenere. Deve essere abbastanza precisa da poter essere discussa e abbastanza ampia da organizzare gli esempi. Non basta dire «la fotografia è bella» o «il protagonista è solo». Spiega quali scelte producono quell'effetto e in quali momenti si vedono.\n\nUn modello possibile: «Il film costruisce la solitudine del personaggio attraverso ______; questo emerge soprattutto in ______ e viene messo in crisi da ______»."
                ),
                LessonSection(
                    "3. Usare prove e dettagli",
                    "Una prova può essere un'inquadratura, un movimento, un raccordo, un suono, una battuta, un oggetto o una ricorrenza. Descrivila in modo che anche chi non ha il film davanti possa comprenderla. Se usi un timecode, controlla che corrisponda alla versione che hai visto.\n\nNon accumulare esempi senza spiegarli. Dopo ogni dettaglio chiarisci quale aspetto della tesi sostiene e quali limiti presenta."
                ),
                LessonSection(
                    "4. Strutturare il testo",
                    "Un testo breve può avere quattro parti: introduzione dell'oggetto e della domanda; tesi; analisi di due o tre momenti; conclusione che riprende la tesi e apre un problema. Se il lavoro è più lungo, puoi aggiungere contesto storico, confronti con altre opere e interpretazioni alternative.\n\nLa conclusione non deve ripetere soltanto ciò che hai già scritto. Può indicare una tensione irrisolta o una domanda che il film lascia allo spettatore."
                ),
                LessonSection(
                    "5. Preparare il dibattito",
                    "Una discussione pubblica non è una gara a chi ha ragione. Presenta prima il film e il tema, poi la tua tesi con un esempio concreto. Formula una domanda aperta e ascolta le obiezioni. Una buona domanda non contiene già la risposta e permette a chi partecipa di tornare al film.\n\nPrepara anche un'obiezione seria alla tua lettura. Se riesci a rispondere senza ignorare i dettagli contrari, la tua posizione sarà più chiara. Se invece l'obiezione rivela un limite, puoi rivedere la tesi: è parte del lavoro critico."
                )
            ),
            terms = listOf(
                LessonTerm("Tesi", "Affermazione centrale che organizza l'analisi."),
                LessonTerm("Prova", "Dettaglio osservabile del film usato per sostenere un'argomentazione."),
                LessonTerm("Controargomentazione", "Obiezione o lettura alternativa che mette alla prova la tesi."),
                LessonTerm("Domanda aperta", "Domanda che invita a interpretare e discutere, senza imporre una risposta già contenuta nella formulazione.")
            ),
            exercise = "Prepara una mini-analisi di 250–350 parole su un film visto di recente. Inserisci una tesi, due prove con timecode o descrizione delle scene, una possibile lettura alternativa e una domanda finale da rivolgere al pubblico. Rileggila eliminando le frasi che esprimono giudizi senza motivarli.",
            questions = listOf(
                CourseQuestion("Quale tesi è più adatta a un'analisi?", listOf("Il film è bellissimo", "Il film usa ripetutamente soglie e porte per rappresentare il rapporto instabile del protagonista con la casa", "Il regista è un genio"), 1, "La seconda tesi è circoscritta e può essere verificata attraverso momenti e scelte formali."),
                CourseQuestion("A che cosa serve una controargomentazione?", listOf("A indebolire deliberatamente ogni discorso", "A mettere alla prova la tesi e riconoscerne i limiti", "A sostituire gli esempi con opinioni"), 1, "Una lettura alternativa permette di verificare la tenuta dell'argomento."),
                CourseQuestion("Quale domanda apre meglio un dibattito?", listOf("Non siete d'accordo che il finale sia sbagliato?", "Quale dettaglio del finale ha orientato la vostra interpretazione?", "Chi ha capito davvero il film?"), 1, "La domanda invita a tornare al testo e a condividere prove e letture differenti.")
            )
        ),

        CourseLesson(
            id = "genres_11",
            unit = "MODULO 6 · GENERI E FORME",
            title = "Generi cinematografici: codici, ibridazioni e aspettative",
            subtitle = "Come riconoscere le convenzioni e osservare quando un film le trasforma",
            duration = "20–25 min",
            level = "Intermedio",
            objectives = listOf("Riconoscere il genere come insieme di convenzioni storiche e culturali","Analizzare le aspettative create da immagini, suoni e strutture narrative","Individuare contaminazioni e trasformazioni dei codici di genere"),
            sections = listOf(
                LessonSection("1. Il genere è una promessa, non un'etichetta","Un genere raccoglie convenzioni narrative, visive e sonore che permettono al pubblico di formulare aspettative. Un noir, un melodramma, una commedia o un horror non si distinguono soltanto per la trama: costruiscono atmosfere, conflitti, personaggi e modi specifici di guardare il mondo. Le categorie cambiano nel tempo e assumono significati diversi nei vari contesti nazionali.","Prima di assegnare un'etichetta, chiediti quali elementi concreti la sostengono: ambienti, ritmo, illuminazione, musica, tipo di conflitto e rapporto con lo spettatore."),
                LessonSection("2. Convenzioni e variazioni","Le convenzioni aiutano a riconoscere un genere, ma non sono regole obbligatorie. Un film può utilizzare un detective, una città notturna e un'indagine senza aderire completamente al noir; può introdurre una minaccia tipica dell'horror e poi spostare l'attenzione sul dramma sociale. L'analisi deve distinguere la presenza di un codice dalla funzione che quel codice assume nell'opera.","Individua una convenzione e osserva se viene confermata, rovesciata, ironizzata o resa ambigua."),
                LessonSection("3. Ibridazione e attraversamento","Molti film combinano generi: una commedia può contenere elementi noir, un western può assumere la forma di un dramma familiare, un film di fantascienza può interrogare problemi politici contemporanei. Le contaminazioni mostrano quanto le categorie siano permeabili e quanto il cinema dialoghi con pubblici e tradizioni differenti.","Evita formule come «è un po' di tutto». Spiega quali codici convivono e che cosa produce il loro incontro."),
                LessonSection("4. Genere, industria e pubblico","I generi aiutano anche a comprendere il rapporto tra industria e spettatori. Promozione, star, cicli produttivi e abitudini di visione contribuiscono a rendere riconoscibili alcune forme. Il genere non è quindi soltanto una proprietà interna del film: è anche una categoria usata da produttori, distributori, critica e pubblico.","Quando analizzi un film, considera anche il periodo in cui è stato prodotto e le aspettative a cui poteva rispondere.")
            ),
            terms = listOf(LessonTerm("Convenzione","Elemento ricorrente che contribuisce a rendere riconoscibile una forma o un genere."),LessonTerm("Ibridazione","Combinazione di codici appartenenti a generi o tradizioni differenti."),LessonTerm("Ciclo","Insieme di produzioni legate da formule, temi, personaggi o strategie industriali."),LessonTerm("Aspettativa spettatoriale","Previsione che il pubblico costruisce sulla base di codici già conosciuti.")),
            exercise = "Scegli un film che mescola almeno due generi. Individua tre convenzioni riconoscibili, indica in quali momenti compaiono e spiega se vengono rispettate o trasformate. Concludi descrivendo l'effetto prodotto dalla contaminazione.",
            questions = listOf(
                CourseQuestion("Una convenzione di genere è…",listOf("Una legge immutabile che ogni film deve rispettare","Un elemento ricorrente che rende riconoscibile una forma","Un sinonimo di trama"),1,"Le convenzioni sono ricorrenze storiche e culturali, non regole assolute."),
                CourseQuestion("Che cosa indica l'ibridazione?",listOf("La combinazione di codici appartenenti a generi diversi","L'assenza di qualsiasi scelta stilistica","La durata complessiva del film"),0,"L'ibridazione mette in relazione codici e aspettative differenti."),
                CourseQuestion("Perché il genere riguarda anche l'industria?",listOf("Perché dipende solo dal budget","Perché orienta produzione, promozione e aspettative del pubblico","Perché è deciso soltanto dalla critica"),1,"Le categorie di genere sono utilizzate da diversi soggetti del sistema cinematografico.")
            )
        ),
        CourseLesson(
            id = "industry_12",
            unit = "MODULO 7 · AUTORI E CONTESTI",
            title = "Autori, industrie e culture cinematografiche",
            subtitle = "Leggere un film dentro il sistema culturale e produttivo che lo ha generato",
            duration = "22–28 min",
            level = "Avanzato",
            objectives = listOf("Comprendere il rapporto tra stile individuale e condizioni produttive","Distinguere autorialità, industria e contesto culturale","Costruire confronti tra cinematografie senza ridurle a stereotipi"),
            sections = listOf(
                LessonSection("1. Che cosa intendiamo per autore","Parlare di autore significa riconoscere continuità, scelte ricorrenti e una posizione creativa riconoscibile, non attribuire ogni dettaglio del film a una sola persona. La realizzazione cinematografica è un lavoro collettivo: fotografia, montaggio, scenografia, interpretazione, produzione e distribuzione contribuiscono alla forma finale. L'idea di autorialità è inoltre cambiata nella storia della critica e delle industrie.","Quando riconosci una firma stilistica, sostienila con ricorrenze osservabili e considera anche il contributo dei collaboratori."),
                LessonSection("2. Il film come lavoro collettivo","Le scelte estetiche sono legate a risorse, tempi, tecnologie, rapporti di lavoro e modelli produttivi. Un film indipendente, una grande produzione industriale e un'opera sostenuta da fondi pubblici possono affrontare vincoli e possibilità differenti. Questo non determina automaticamente la qualità o il significato dell'opera, ma aiuta a comprendere come è stata realizzata.","Domandati quali elementi del film possono essere collegati alle condizioni della produzione, evitando di dedurre intenzioni non documentate."),
                LessonSection("3. Le cinematografie non sono blocchi omogenei","Una cinematografia nazionale comprende generazioni, regioni, lingue, generi, istituzioni e autori molto diversi. Le etichette nazionali sono utili per organizzare lo studio, ma non devono trasformarsi in caratteri essenziali attribuiti a un intero paese. Le opere circolano inoltre tra festival, coproduzioni, piattaforme e pubblici internazionali.","Nel confronto tra due paesi, scegli un tema circoscritto e considera periodo storico, istituzioni, pubblico e forme espressive."),
                LessonSection("4. Costruire un confronto storico","Un confronto efficace non consiste nel cercare quale cinema sia più avanzato o più autentico. Può mettere in relazione il modo in cui due opere rappresentano la città, il lavoro, la famiglia, la memoria o il potere. Per rendere il confronto rigoroso, chiarisci che cosa stai comparando e quali differenze di contesto impediscono equivalenze troppo semplici.","Formula una domanda comune, poi osserva come ogni film la affronta con strumenti formali e condizioni culturali differenti.")
            ),
            terms = listOf(LessonTerm("Autorialità","Attribuzione di una posizione creativa riconoscibile all'interno di un processo collettivo."),LessonTerm("Sistema produttivo","Insieme di risorse, istituzioni, professionalità e procedure che rendono possibile un film."),LessonTerm("Coproduzione","Collaborazione produttiva tra soggetti appartenenti a paesi o sistemi differenti."),LessonTerm("Contesto culturale","Condizioni storiche, sociali, linguistiche e artistiche entro cui un'opera viene realizzata e interpretata.")),
            exercise = "Scegli due film di paesi diversi che affrontano un tema comune. Formula una domanda di confronto, descrivi una scelta formale per ciascun film e aggiungi due elementi di contesto produttivo o storico. Concludi indicando una somiglianza e una differenza che non possono essere spiegate soltanto dalla nazionalità.",
            questions = listOf(
                CourseQuestion("L'autorialità cinematografica…",listOf("Esclude il contributo di tutte le altre professionalità","Riguarda una posizione creativa dentro un processo collettivo","È determinata soltanto dal successo commerciale"),1,"Il cinema è un lavoro collettivo anche quando riconosciamo una firma autoriale."),
                CourseQuestion("Una cinematografia nazionale dovrebbe essere considerata…",listOf("Un insieme omogeneo con un unico stile","Un campo plurale di periodi, istituzioni, autori e linguaggi","Una categoria senza utilità storica"),1,"Le categorie nazionali aiutano a orientarsi, ma non cancellano la diversità interna."),
                CourseQuestion("Un confronto tra film di paesi diversi è rigoroso quando…",listOf("Cerca quale paese abbia il cinema migliore","Considera un tema comune e le differenze di contesto","Ignora le condizioni produttive"),1,"Un confronto deve esplicitare il criterio e rispettare le differenze storiche.")
            )
        )
    )
}


data class CinemaCountryPath(val id:String,val name:String,val subtitle:String,val syllabus:List<String>)
data class CinemaMacroRegion(val id:String,val title:String,val subtitle:String,val overview:String,val countries:List<CinemaCountryPath>)

object WorldCinemaCourse{
    val regions=listOf(
        CinemaMacroRegion("europe","Europa","Tradizioni, avanguardie e cinema d'autore","Un continente di cinematografie in dialogo: sistemi produttivi diversi, movimenti artistici e profonde trasformazioni storiche.",listOf(
            CinemaCountryPath("italy","Italia","Dal cinema delle origini al contemporaneo",listOf("Le origini, il muto e il cinema popolare","Neorealismo e modernità","Commedia, generi e industria nazionale","Autori contemporanei")),
            CinemaCountryPath("france","Francia","Dalle avanguardie alla Nouvelle Vague",listOf("Le origini e le avanguardie","Realismo e dopoguerra","Nouvelle Vague e politiche degli autori","Cinema contemporaneo")),
            CinemaCountryPath("germany","Germania","Espressionismo, storia e nuove onde",listOf("Espressionismo e Weimar","Cinema e fratture del dopoguerra","Nuovo cinema tedesco","Memoria e autori contemporanei")),
            CinemaCountryPath("uk","Regno Unito","Realismo sociale e industria",listOf("Tradizione documentaria","Studio system e cinema popolare","Free Cinema e nuove onde","Cinema contemporaneo")),
            CinemaCountryPath("spain","Spagna","Dittatura, transizione e libertà espressiva",listOf("Cinema durante il franchismo","Nuovo cinema e transizione","Autorialità e identità","Panorama contemporaneo")),
            CinemaCountryPath("nordic","Paesi nordici","Paesaggio, modernità e ricerca formale",listOf("Origini e scuole nazionali","Autorialità e modernismo","Società e realismo","Nuove generazioni")),
            CinemaCountryPath("eastern","Europa centrale e orientale","Poetiche, censura e trasformazioni politiche",listOf("Avanguardie e scuole nazionali","Cinema sotto i regimi socialisti","Nuove onde e allegoria","Dopo il 1989"))
        )),
        CinemaMacroRegion("north_america","America settentrionale","Hollywood, cinema indipendente e identità canadesi","Dal sistema industriale hollywoodiano al documentario, alla sperimentazione e alle diverse culture audiovisive del Canada.",listOf(
            CinemaCountryPath("usa","Stati Uniti","Hollywood e le cinematografie indipendenti",listOf("Studio system e cinema classico","Generi e New Hollywood","Cinema indipendente e documentario","Industria globale e autori recenti")),
            CinemaCountryPath("canada","Canada","Pluralità linguistica e documentario",listOf("Origini e istituzioni pubbliche","National Film Board","Cinema francofono e anglofono","Identità multiculturali e autori contemporanei"))
        )),
        CinemaMacroRegion("east_asia","Asia orientale","Giappone, Corea, Cina, Hong Kong e Taiwan","Una regione di industrie potenti, tradizioni visive differenti, modernizzazioni rapide e scambi transnazionali.",listOf(
            CinemaCountryPath("japan","Giappone","Tradizioni classiche, modernità e animazione",listOf("Cinema muto e studio system","Classici e dopoguerra","Nuove onde e animazione","Autori contemporanei")),
            CinemaCountryPath("south_korea","Corea del Sud","Dalla storia politica alla nuova onda",listOf("Cinema e trasformazioni politiche","Industria e modernizzazione","Nuova onda e cinema di genere","Espansione internazionale")),
            CinemaCountryPath("china","Cina","Generazioni e cinema indipendente",listOf("Prime generazioni e periodo socialista","Quinta e sesta generazione","Industria contemporanea","Memoria e mutamenti sociali")),
            CinemaCountryPath("hong_kong","Hong Kong","Cinema urbano e arti marziali",listOf("Studio system cantonese","Arti marziali e poliziesco","Nuova onda e autorialità","Trasformazioni dopo il 1997")),
            CinemaCountryPath("taiwan","Taiwan","Nuovo cinema, memoria e identità",listOf("Industria e cinema popolare","New Taiwan Cinema","Memoria, spazio e durata","Autori contemporanei"))
        )),
        CinemaMacroRegion("latin_america","America Latina","Cinema politico, identità e sperimentazione","Le cinematografie latinoamericane hanno elaborato risposte originali a colonialismo, disuguaglianze, trasformazioni politiche e identità culturali.",listOf(
            CinemaCountryPath("mexico","Messico","Età dell'oro e cinema contemporaneo",listOf("Cinema classico e industria popolare","Modernità e sperimentazione","Nuovo cinema messicano","Autori contemporanei")),
            CinemaCountryPath("brazil","Brasile","Cinema Novo e pluralità delle forme",listOf("Origini e cinema industriale","Cinema Novo e critica sociale","Cinema marginale","Autori contemporanei")),
            CinemaCountryPath("argentina","Argentina","Memoria, politica e cinema indipendente",listOf("Cinema classico","Dittatura e memoria","Nuovo cinema argentino","Documentario e produzioni recenti")),
            CinemaCountryPath("chile","Cile","Esilio, memoria e nuove generazioni",listOf("Origini e cinema politico","Dittatura ed esilio","Transizione democratica","Autori contemporanei")),
            CinemaCountryPath("cuba","Cuba","Rivoluzione e sperimentazione",listOf("Cinema pre-rivoluzionario","ICAIC e nuovo cinema","Documentario e sperimentazione","Trasformazioni recenti"))
        )),
        CinemaMacroRegion("africa_middle_east","Africa e Medio Oriente","Decolonizzazione, oralità e nuove prospettive","Un insieme vasto e non omogeneo di storie, lingue e sistemi produttivi: cinema come memoria, rappresentazione e confronto con le trasformazioni sociali.",listOf(
            CinemaCountryPath("egypt","Egitto","Una delle grandi industrie del mondo arabo",listOf("Origini ed età d'oro","Melodramma e star system","Cinema d'autore","Nuove generazioni")),
            CinemaCountryPath("nigeria","Nigeria","Nollywood e modelli produttivi",listOf("Video-film e forme popolari","Nollywood: produzione e distribuzione","Generi e pubblici transnazionali","Piattaforme e nuove professionalità")),
            CinemaCountryPath("senegal","Senegal","Decolonizzazione e sguardi africani",listOf("Cinema postcoloniale","Ousmane Sembène","Lingua, oralità e identità","Reti panafricane")),
            CinemaCountryPath("south_africa","Sudafrica","Apartheid, rappresentazione e riconciliazione",listOf("Cinema coloniale e apartheid","Cinema di resistenza","Transizione e memoria","Autori contemporanei")),
            CinemaCountryPath("iran","Iran","Metafora e realismo poetico",listOf("Cinema pre-rivoluzionario","Rivoluzione e industria","Metafora e realismo","Cinema indipendente")),
            CinemaCountryPath("turkey","Turchia","Dalla tradizione popolare al contemporaneo",listOf("Yeşilçam e industria popolare","Cinema sociale","Autorialità contemporanea","Identità e città"))
        ))
    )
}

