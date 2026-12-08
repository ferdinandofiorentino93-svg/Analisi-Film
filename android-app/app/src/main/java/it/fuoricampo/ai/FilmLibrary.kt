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

data class CourseLesson(
    val id: String,
    val unit: String,
    val title: String,
    val subtitle: String,
    val duration: String,
    val content: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

object CinemaCourse {
    val lessons = listOf(
        CourseLesson(
            "look", "UNITÀ 1 · IMPARARE A GUARDARE", "Dal racconto al linguaggio",
            "Un film non è soltanto ciò che racconta", "5 min",
            "Quando guardiamo un film possiamo seguire la storia, ma anche osservare come viene costruita. Una stessa azione cambia significato in base alla distanza della macchina da presa, alla durata dell'inquadratura, alla luce, al suono e a ciò che il montaggio decide di mostrare o nascondere.\n\nPrimo esercizio: scegli una scena e descrivi prima ciò che vedi e senti, senza interpretarlo. Solo dopo chiediti quale effetto produce e perché.",
            "Quale distinzione è più utile per iniziare un'analisi?",
            listOf("Descrivere ciò che si vede prima di interpretarlo", "Cercare subito il messaggio nascosto", "Riassumere tutta la trama"),
            0,
            "Separare osservazione e interpretazione evita di attribuire al film significati che non abbiamo ancora motivato con elementi concreti."
        ),
        CourseLesson(
            "origins", "UNITÀ 2 · LE ORIGINI", "Lumière e Méliès",
            "Il cinema tra registrazione del reale e meraviglia", "6 min",
            "Alla fine dell'Ottocento il cinematografo apre una nuova possibilità: registrare e proiettare immagini in movimento. I film dei fratelli Lumière sono spesso associati a scene di vita quotidiana e all'osservazione del mondo. Georges Méliès esplora invece trucchi, scenografie, trasformazioni e mondi immaginari.\n\nNon si tratta di una divisione assoluta: fin dall'inizio il cinema documenta, mette in scena e manipola. Questa tensione tra realtà e artificio continuerà per tutta la sua storia.",
            "Quale aspetto è particolarmente associato al cinema di Méliès?",
            listOf("Trucchi visivi e trasformazioni sceniche", "Il montaggio invisibile hollywoodiano", "Il sonoro sincronizzato"),
            0,
            "Méliès proviene dal mondo della magia e del teatro: usa arresti di macchina, sovrimpressioni e scenografie per creare meraviglia."
        ),
        CourseLesson(
            "editing", "UNITÀ 3 · IL LINGUAGGIO", "Come il montaggio costruisce senso",
            "Dalla continuità all'associazione delle immagini", "7 min",
            "Il montaggio non serve soltanto a unire le scene. Può rendere chiara un'azione, comprimere il tempo, creare ritmo o mettere in relazione immagini lontane. Il montaggio di continuità cerca spesso di rendere leggibile lo spazio e l'azione; altre pratiche rendono visibile il taglio e invitano lo spettatore a costruire un collegamento.\n\nIl cosiddetto effetto Kulešov è un celebre esempio didattico di come il significato di un'inquadratura possa cambiare in relazione a quella che la precede o la segue.",
            "Che cosa può cambiare quando accostiamo due inquadrature?",
            listOf("Il significato percepito di entrambe", "Soltanto la durata totale del film", "La risoluzione tecnica della pellicola"),
            0,
            "Il montaggio produce relazioni: il senso non risiede sempre in una singola immagine, ma anche nel loro accostamento."
        ),
        CourseLesson(
            "expressionism", "UNITÀ 4 · LE AVANGUARDIE", "L'espressionismo tedesco",
            "Ombre, scenografie e soggettività", "6 min",
            "Nel cinema tedesco degli anni Venti, opere come Il gabinetto del dottor Caligari mostrano ambienti deformati, prospettive innaturali, ombre marcate e scenografie dipinte. Lo spazio non cerca necessariamente il realismo: può rendere visibile uno stato psicologico, un'angoscia o un mondo instabile.\n\nQuando analizzi una scena, chiediti se lo spazio sembra appartenere a un luogo oggettivo oppure alla percezione di un personaggio.",
            "Quale funzione può avere una scenografia deformata?",
            listOf("Esprimere una condizione psicologica", "Garantire sempre un realismo documentario", "Sostituire completamente gli attori"),
            0,
            "L'espressionismo trasforma lo spazio e la luce in elementi espressivi, non in semplici sfondi."
        ),
        CourseLesson(
            "soviet", "UNITÀ 5 · LE AVANGUARDIE", "Il montaggio sovietico",
            "Il conflitto tra immagini", "7 min",
            "Negli anni Venti registi e teorici sovietici studiano il montaggio come principio capace di generare idee. Sergej Ėjzenštejn sviluppa una concezione del montaggio fondata anche sul conflitto tra inquadrature: lo scontro tra immagini può produrre un significato che nessuna delle due possiede isolatamente.\n\nLa corazzata Potëmkin è un riferimento centrale, ma il montaggio sovietico comprende esperienze e teorie diverse, da Kulešov a Vertov.",
            "Nella concezione del montaggio intellettuale, che cosa conta in modo particolare?",
            listOf("La relazione e il conflitto tra immagini", "L'assenza totale di tagli", "La sola fedeltà cronologica degli eventi"),
            0,
            "L'accostamento può diventare un ragionamento visivo: il montaggio non registra soltanto il tempo, ma costruisce idee."
        ),
        CourseLesson(
            "neorealism", "UNITÀ 6 · IL CINEMA ITALIANO", "Il neorealismo",
            "Corpi, luoghi e trasformazioni del dopoguerra", "7 min",
            "Nel secondo dopoguerra il neorealismo italiano porta al centro del racconto le condizioni materiali della vita, il lavoro, la povertà, le città e le tensioni sociali. Registi come Roberto Rossellini, Vittorio De Sica e Luchino Visconti sviluppano percorsi differenti.\n\nLe riprese in esterni e l'uso di interpreti non professionisti sono elementi importanti, ma non costituiscono una ricetta obbligatoria. Il neorealismo è un insieme di scelte estetiche, produttive e morali, non un semplice sinonimo di film girato per strada.",
            "Quale elemento è centrale per molte opere neorealiste?",
            listOf("L'attenzione alle condizioni sociali del dopoguerra", "La fuga sistematica dalla realtà quotidiana", "L'uso esclusivo di set fantascientifici"),
            0,
            "Il neorealismo interroga la realtà storica e sociale, dando spazio a persone e situazioni spesso marginalizzate."
        ),
        CourseLesson(
            "nouvellevague", "UNITÀ 7 · IL CINEMA MODERNO", "La Nouvelle Vague",
            "La libertà della macchina da presa", "7 min",
            "Alla fine degli anni Cinquanta in Francia emerge la Nouvelle Vague, legata anche alla cultura cinefila dei Cahiers du cinéma. Registi come Jean-Luc Godard, François Truffaut, Agnès Varda e altri sperimentano forme narrative più libere, riprese in esterni, montaggio discontinuo e un rapporto diretto con il presente.\n\nNon esiste un unico stile condiviso da tutti. La lezione importante è che le regole formali possono essere conosciute, usate e messe in discussione.",
            "Quale scelta è spesso associata alla Nouvelle Vague?",
            listOf("Sperimentazione formale e montaggio discontinuo", "Obbligo di rispettare sempre la continuità classica", "Eliminazione delle riprese in esterni"),
            0,
            "Molti autori della Nouvelle Vague cercano un cinema agile, personale e consapevole della propria forma."
        ),
        CourseLesson(
            "newhollywood", "UNITÀ 8 · IL CINEMA CONTEMPORANEO", "La New Hollywood",
            "Autori, generi e nuove ambiguità", "7 min",
            "Tra la fine degli anni Sessanta e gli anni Settanta, il cinema statunitense attraversa una trasformazione industriale e culturale. Una nuova generazione di registi rinnova i generi, mette in scena personaggi ambigui e affronta le inquietudini del presente. Film come Il laureato, Il padrino e Taxi Driver mostrano percorsi diversi di questo cambiamento.\n\nOsserva come il contesto storico influenzi temi, personaggi e forme, senza ridurre ogni scelta del film a un'allegoria del suo tempo.",
            "Quale tratto caratterizza una parte significativa della New Hollywood?",
            listOf("Personaggi ambigui e rilettura dei generi", "Ritorno obbligatorio ai finali rassicuranti", "Rifiuto di ogni influenza del cinema europeo"),
            0,
            "La New Hollywood rende più instabili le figure eroiche e sperimenta con generi e forme ereditati dal cinema classico."
        )
    )
}
