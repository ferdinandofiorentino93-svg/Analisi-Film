package it.fuoricampo.ai

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private data class DailyFilm(
    val title: String,
    val year: String,
    val director: String,
    val genre: String,
    val introduction: String,
    val angle: String
)

/**
 * Editorial rotation designed to alternate countries, periods, genres and filmmakers.
 * Repeated directors are deliberately spaced apart; the cycle changes only once per day.
 */
private val dailyFilmSelection = listOf(
    DailyFilm("M - Il mostro di Düsseldorf", "1931", "Fritz Lang", "Noir · Thriller", "Un'indagine su un assassino seriale mette in scena paura collettiva, caccia all'uomo e responsabilità.", "Città, montaggio e punto di vista"),
    DailyFilm("Come vinsi la guerra", "1926", "Buster Keaton", "Commedia · Avventura", "Un macchinista tenta di recuperare la propria locomotiva durante la Guerra di secessione.", "Gag fisica e spazio"),
    DailyFilm("Casablanca", "1942", "Michael Curtiz", "Melodramma · Sentimentale", "In una città di passaggio durante la guerra, una scelta privata si confronta con la Storia.", "Luce, sacrificio e racconto classico"),
    DailyFilm("Metropolis", "1927", "Fritz Lang", "Fantascienza · Espressionismo", "Una città futuristica divisa in classi diventa una visione monumentale del potere industriale.", "Architettura e composizione"),
    DailyFilm("Roma città aperta", "1945", "Roberto Rossellini", "Neorealismo · Guerra", "La Resistenza romana è raccontata attraverso vite quotidiane, urgenza e precarietà.", "Realismo e messa in scena"),
    DailyFilm("Tempi moderni", "1936", "Charlie Chaplin", "Commedia · Satira sociale", "Un operaio si perde nei ritmi della fabbrica e nelle contraddizioni della modernità.", "Corpo, ritmo e macchina"),
    DailyFilm("Ladri di biciclette", "1948", "Vittorio De Sica", "Dramma · Neorealismo", "La ricerca di una bicicletta attraversa Roma e rende visibile una condizione collettiva.", "Città e quotidianità"),
    DailyFilm("Rashomon", "1950", "Akira Kurosawa", "Giallo · Dramma", "Un delitto raccontato da prospettive incompatibili mette in crisi l'idea di verità.", "Punto di vista e racconto"),
    DailyFilm("Viale del tramonto", "1950", "Billy Wilder", "Noir · Dramma", "Hollywood diventa il teatro di una storia cupa su fama, oblio e industria dello spettacolo.", "Mito e industria"),
    DailyFilm("Viaggio a Tokyo", "1953", "Yasujirō Ozu", "Dramma familiare", "Una coppia anziana visita i figli: il tempo e le distanze trasformano i rapporti familiari.", "Inquadratura e tempo"),
    DailyFilm("La finestra sul cortile", "1954", "Alfred Hitchcock", "Thriller · Mistero", "Un osservatore costretto in casa trasforma le finestre dei vicini in uno spettacolo da interpretare.", "Sguardo e suspense"),
    DailyFilm("I sette samurai", "1954", "Akira Kurosawa", "Avventura · Epico", "Un villaggio chiede aiuto a un gruppo di samurai per difendersi da una minaccia ricorrente.", "Coralità e azione"),
    DailyFilm("La morte corre sul fiume", "1955", "Charles Laughton", "Thriller · Noir", "Due bambini fuggono da un predicatore inquietante in una fiaba nera sul bene e sul male.", "Luce, ombra e paesaggio"),
    DailyFilm("La parola ai giurati", "1957", "Sidney Lumet", "Dramma giudiziario", "Dodici giurati devono decidere un verdetto mentre pregiudizi e dubbi emergono nella stanza.", "Spazio chiuso e tensione"),
    DailyFilm("I quattrocento colpi", "1959", "François Truffaut", "Dramma · Nouvelle vague", "Un ragazzo cerca un posto nel mondo tra incomprensioni familiari e istituzioni.", "Corpo, strada e libertà"),
    DailyFilm("La dolce vita", "1960", "Federico Fellini", "Dramma · Satira", "Un giornalista attraversa la mondanità romana inseguendo un senso che continua a sfuggirgli.", "Spettacolo e disincanto"),
    DailyFilm("L'appartamento", "1960", "Billy Wilder", "Commedia · Sentimentale", "Un impiegato presta il proprio appartamento ai superiori e finisce dentro un gioco di potere e sentimenti.", "Sceneggiatura e spazio"),
    DailyFilm("La notte", "1961", "Michelangelo Antonioni", "Dramma · Modernità", "Una giornata e una notte a Milano diventano il ritratto di una distanza emotiva.", "Spazio e alienazione"),
    DailyFilm("Lawrence d'Arabia", "1962", "David Lean", "Avventura · Storico", "Un ufficiale britannico attraversa il deserto e si confronta con identità, politica e mito.", "Paesaggio e formato panoramico"),
    DailyFilm("8½", "1963", "Federico Fellini", "Dramma · Metacinema", "Un regista in crisi attraversa ricordi, desideri e immaginazione mentre cerca un nuovo film.", "Memoria e creazione"),
    DailyFilm("Per un pugno di dollari", "1964", "Sergio Leone", "Western", "Uno straniero arriva in una cittadina divisa da due famiglie rivali e ne sfrutta il conflitto.", "Attesa, dettaglio e montaggio"),
    DailyFilm("Persona", "1966", "Ingmar Bergman", "Dramma psicologico · Sperimentale", "Il rapporto tra un'attrice e un'infermiera diventa un'indagine su identità e rappresentazione.", "Identità e linguaggio"),
    DailyFilm("2001: Odissea nello spazio", "1968", "Stanley Kubrick", "Fantascienza · Filosofico", "Un viaggio nello spazio mette in relazione evoluzione, tecnologia e mistero.", "Immagine e suono"),
    DailyFilm("Il conformista", "1970", "Bernardo Bertolucci", "Dramma politico", "La ricerca di normalità di un uomo si intreccia con conformismo, potere e responsabilità.", "Composizione e politica"),
    DailyFilm("Il padrino", "1972", "Francis Ford Coppola", "Crime · Dramma familiare", "La successione in una famiglia mafiosa racconta potere, lealtà e trasformazione.", "Luce, famiglia e potere"),
    DailyFilm("Aguirre, furore di Dio", "1972", "Werner Herzog", "Avventura · Storico", "Una spedizione nella giungla si trasforma in un viaggio ossessivo verso il delirio.", "Paesaggio e ossessione"),
    DailyFilm("Lo squalo", "1975", "Steven Spielberg", "Thriller · Avventura", "Una comunità costiera affronta una minaccia che mette in crisi sicurezza e autorità.", "Suspense e suono"),
    DailyFilm("Taxi Driver", "1976", "Martin Scorsese", "Dramma · Noir urbano", "Un tassista solitario attraversa una New York notturna sempre più alienante.", "Voce, città e soggettività"),
    DailyFilm("Alien", "1979", "Ridley Scott", "Fantascienza · Horror", "Un equipaggio nello spazio affronta una presenza sconosciuta in un ambiente industriale claustrofobico.", "Design, attesa e spazio"),
    DailyFilm("Stalker", "1979", "Andrej Tarkovskij", "Fantascienza · Filosofico", "Un viaggio in un territorio enigmatico esplora desiderio, fede e possibilità di scelta.", "Durata e paesaggio"),
    DailyFilm("Toro scatenato", "1980", "Martin Scorsese", "Dramma · Sportivo", "La parabola di un pugile racconta autodistruzione, gelosia e incapacità di comunicare.", "Corpo, bianco e nero"),
    DailyFilm("Blade Runner", "1982", "Ridley Scott", "Fantascienza · Noir", "Un cacciatore di replicanti si confronta con il confine tra umano e artificiale.", "Atmosfera e identità"),
    DailyFilm("Paris, Texas", "1984", "Wim Wenders", "Road movie · Dramma", "Un uomo riappare dopo anni di assenza e prova a ricostruire il rapporto con la famiglia.", "Paesaggio, colore e silenzio"),
    DailyFilm("Ran", "1985", "Akira Kurosawa", "Epico · Storico", "Un signore anziano divide il proprio regno tra i figli e precipita in una tragedia di potere.", "Colore e composizione"),
    DailyFilm("Fa' la cosa giusta", "1989", "Spike Lee", "Dramma sociale · Commedia", "Una giornata estiva in un quartiere di Brooklyn porta in superficie tensioni e conflitti.", "Spazio urbano e coralità"),
    DailyFilm("Pulp Fiction", "1994", "Quentin Tarantino", "Crime · Commedia nera", "Storie criminali intrecciate giocano con cronologia, dialoghi e convenzioni di genere.", "Tempo e struttura"),
    DailyFilm("Chungking Express", "1994", "Wong Kar-wai", "Romantico · Dramma urbano", "Due storie d'amore solitarie si sfiorano in una Hong Kong notturna e frenetica.", "Colore, musica e attesa"),
    DailyFilm("Principessa Mononoke", "1997", "Hayao Miyazaki", "Animazione · Fantasy", "Un viaggio in una foresta contesa mette in discussione il rapporto tra esseri umani e natura.", "Ecologia e immaginario"),
    DailyFilm("Matrix", "1999", "Lana e Lilly Wachowski", "Fantascienza · Azione", "Un programmatore scopre che la realtà in cui vive nasconde un sistema di controllo.", "Corpo, tecnologia e percezione"),
    DailyFilm("In the Mood for Love", "2000", "Wong Kar-wai", "Romantico · Dramma", "Due vicini costruiscono un legame trattenuto, fatto di gesti, attese e spazi condivisi.", "Colore e desiderio"),
    DailyFilm("Il favoloso mondo di Amélie", "2001", "Jean-Pierre Jeunet", "Commedia · Sentimentale", "Una giovane donna decide di intervenire con piccoli gesti nella vita degli altri.", "Colore e punto di vista"),
    DailyFilm("La città di Dio", "2002", "Fernando Meirelles", "Crime · Dramma", "La crescita di due ragazzi in una favela racconta violenza, ambizione e disuguaglianza.", "Montaggio e sguardo"),
    DailyFilm("Se mi lasci ti cancello", "2004", "Michel Gondry", "Fantascienza · Sentimentale", "Una coppia decide di cancellare i ricordi della relazione, ma la memoria resiste.", "Montaggio e memoria"),
    DailyFilm("Il labirinto del fauno", "2006", "Guillermo del Toro", "Fantasy · Storico", "Una bambina cerca rifugio in un mondo fantastico durante la Spagna franchista.", "Fiaba, mostri e Storia"),
    DailyFilm("Il petroliere", "2007", "Paul Thomas Anderson", "Dramma · Storico", "L'ascesa di un magnate del petrolio diventa un ritratto di avidità e isolamento.", "Suono, paesaggio e potere"),
    DailyFilm("Una separazione", "2011", "Asghar Farhadi", "Dramma familiare · Giudiziario", "Una separazione coniugale si trasforma in un conflitto morale dalle molte prospettive.", "Informazione e ambiguità"),
    DailyFilm("Mad Max: Fury Road", "2015", "George Miller", "Azione · Post-apocalittico", "Una fuga attraverso il deserto trasforma il movimento in una forma di racconto.", "Montaggio e geografia dell'azione"),
    DailyFilm("Moonlight", "2016", "Barry Jenkins", "Dramma · Coming-of-age", "Tre momenti della vita di un ragazzo raccontano identità, vulnerabilità e appartenenza.", "Colore, ellissi e intimità"),
    DailyFilm("Scappa - Get Out", "2017", "Jordan Peele", "Horror · Satira sociale", "Una visita alla famiglia della compagna si trasforma in un incubo costruito su tensioni sociali.", "Genere e allegoria"),
    DailyFilm("Parasite", "2019", "Bong Joon-ho", "Thriller · Satira sociale", "Due famiglie di classi diverse entrano in relazione in un gioco di attrazione e conflitto.", "Spazio, scale e classe"),
    DailyFilm("Ritratto della giovane in fiamme", "2019", "Céline Sciamma", "Romantico · Dramma storico", "Una pittrice e la sua modella costruiscono uno sguardo reciproco in una casa isolata.", "Sguardo e rappresentazione"),
    DailyFilm("Drive My Car", "2021", "Ryūsuke Hamaguchi", "Dramma · Letterario", "Un regista e la sua autista condividono viaggi e silenzi mentre affrontano un lutto.", "Tempo, parola e ascolto"),
    DailyFilm("Everything Everywhere All at Once", "2022", "Daniel Kwan e Daniel Scheinert", "Fantascienza · Commedia", "Una donna si trova coinvolta in universi alternativi e in una crisi familiare.", "Montaggio e possibilità"),
    DailyFilm("Povere creature!", "2023", "Yorgos Lanthimos", "Fantasy · Satira", "Una donna riscopre il mondo attraverso un percorso radicale di autonomia e conoscenza.", "Scenografia e punto di vista"),
    DailyFilm("La zona d'interesse", "2023", "Jonathan Glazer", "Dramma storico · Sperimentale", "La quotidianità di una famiglia rivela l'orrore attraverso ciò che resta fuori campo.", "Fuori campo e suono")
)

private fun filmOfTheDay(date: LocalDate): DailyFilm {
    val index = Math.floorMod(date.toEpochDay(), dailyFilmSelection.size.toLong()).toInt()
    return dailyFilmSelection[index]
}

@Composable
fun HomeScreen(
    state: AiUiState,
    onOpenArchive: () -> Unit,
    onOpenNotebook: () -> Unit,
    onOpenDialogue: (String) -> Unit,
    onOpenCourse: () -> Unit,
    onOpenStreaming: (String) -> Unit,
    onResumeFilm: (String) -> Unit,
    onResumeDialogue: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    tmdbToken: String = ""
) {
    val today = remember { LocalDate.now() }
    val dailyFilm = remember(today) { filmOfTheDay(today) }
    val latestDiscussionFilm = state.films.firstOrNull { it.id == state.filmDiscussionFilmId }
    val latestFilm = latestDiscussionFilm ?: state.films.maxByOrNull { it.watchedAt }
    val hasFilmDiscussion = latestDiscussionFilm != null && state.filmDiscussionMessages.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    "Alfred",
                    color = AlfredPalette.Ivory,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 39.sp,
                        lineHeight = 40.sp,
                        fontWeight = FontWeight.Normal
                    )
                )
                Canvas(Modifier.width(126.dp).height(4.dp)) {
                    drawLine(
                        color = AlfredPalette.Burgundy,
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                Text(
                    "Il tuo compagno di cinema",
                    color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontStyle = FontStyle.Italic
                    )
                )
            }
            IconButton(onClick = onSettings) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = "Impostazioni",
                    tint = AlfredPalette.AntiqueGold,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        DailyFilmHero(
            film = dailyFilm,
            tmdbToken = tmdbToken,
            onDiscuss = {
                onOpenDialogue(
                    "Vorrei approfondire " + dailyFilm.title + " (" + dailyFilm.year + ") di " + dailyFilm.director +
                        ". Guidami nell'analisi del film: temi, linguaggio cinematografico e contesto."
                )
            },
            onStreaming = { onOpenStreaming(dailyFilm.title) }
        )

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Riprendi da dove eri rimasto", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
            when {
                hasFilmDiscussion && latestDiscussionFilm != null -> {
                    ResumeCard(
                        title = latestDiscussionFilm.title,
                        subtitle = "Continua la conversazione sul film",
                        detail = "Dialogo · " + state.filmDiscussionMessages.size + " messaggi",
                        actionLabel = "Riprendi",
                        onClick = { onResumeFilm(latestDiscussionFilm.id) }
                    )
                }
                latestFilm != null -> {
                    ResumeCard(
                        title = latestFilm.title,
                        subtitle = "Nella tua cineteca personale",
                        detail = listOf(latestFilm.year, latestFilm.director).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Apri una nuova analisi" },
                        actionLabel = "Apri",
                        onClick = { onResumeFilm(latestFilm.id) }
                    )
                }
                state.messages.isNotEmpty() -> {
                    ResumeCard(
                        title = "Conversazione con Alfred",
                        subtitle = "Riprendi il tuo ultimo dialogo",
                        detail = state.messages.lastOrNull()?.text.orEmpty().take(92),
                        actionLabel = "Riprendi",
                        onClick = onResumeDialogue
                    )
                }
                state.completedLessons.isNotEmpty() -> {
                    ResumeCard(
                        title = "Il tuo percorso di cinema",
                        subtitle = "Continua a studiare",
                        detail = state.completedLessons.size.toString() + " lezioni completate",
                        actionLabel = "Continua",
                        onClick = onOpenCourse
                    )
                }
                else -> {
                    ResumeCard(
                        title = "La tua cineteca inizia da qui",
                        subtitle = "Aggiungi i film che hai visto e costruisci il tuo archivio.",
                        detail = "Puoi annotare, valutare e discutere ogni titolo.",
                        actionLabel = "Apri Archivio",
                        onClick = onOpenArchive
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Accesso rapido", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                QuickAccessCard("Archivio", "La tua cineteca", Icons.Default.Movie, Modifier.weight(1f), onOpenArchive)
                QuickAccessCard("Taccuino", "Appunti e idee", Icons.Default.Edit, Modifier.weight(1f), onOpenNotebook)
                QuickAccessCard(
                    "Dialogo",
                    "Parla con Alfred",
                    Icons.Default.ChatBubbleOutline,
                    Modifier.weight(1f)
                ) {
                    onOpenDialogue("Vorrei parlare di cinema. Proponimi un argomento interessante da cui iniziare.")
                }
            }
        }
        Spacer(Modifier.height(5.dp))
    }
}

@Composable
private fun DailyFilmHero(film: DailyFilm, tmdbToken: String, onDiscuss: () -> Unit, onStreaming: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.38f))
    ) {
        Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = AlfredPalette.Burgundy, shape = RoundedCornerShape(5.dp)) {
                    Text(
                        "FILM DEL GIORNO",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        color = AlfredPalette.Ivory,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    LocalDate.now().let { "%02d/%02d".format(it.dayOfMonth, it.monthValue) },
                    color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.Top) {
                DailyFilmPoster(film, tmdbToken, Modifier.weight(0.82f).aspectRatio(0.68f))
                Column(modifier = Modifier.weight(1.18f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(film.title, color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(film.director + " · " + film.year, color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.bodySmall)
                    Text(film.genre.uppercase(), color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(film.introduction, color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall, maxLines = 5, overflow = TextOverflow.Ellipsis)
                    Text(film.angle, color = AlfredPalette.Ivory.copy(alpha = 0.88f), style = MaterialTheme.typography.labelSmall)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDiscuss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AlfredPalette.Burgundy, contentColor = AlfredPalette.Ivory)
                ) {
                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scopri", maxLines = 1)
                }
                OutlinedButton(onClick = onStreaming, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Dove vederlo", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DailyFilmPoster(
    film: DailyFilm,
    tmdbToken: String,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val cacheDirectory = remember(context) {
        File(context.cacheDir, "daily-film-posters").apply { mkdirs() }
    }
    val posterBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = "${film.title}|${film.year}|${tmdbToken.hashCode()}"
    ) {
        value = withContext(Dispatchers.IO) {
            val safeName = film.title.lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
            val cacheFile = File(cacheDirectory, "${safeName}_${film.year}.jpg")
            val cached = if (cacheFile.isFile && cacheFile.length() > 0L) {
                BitmapFactory.decodeFile(cacheFile.absolutePath)?.asImageBitmap()
            } else null

            cached ?: runCatching {
                val posterUrl = findDailyFilmPosterUrl(film, tmdbToken)
                if (posterUrl.isBlank()) return@runCatching null

                val connection = URL(posterUrl).openConnection().apply {
                    connectTimeout = 8000
                    readTimeout = 10000
                    setRequestProperty("User-Agent", "Alfred Android cinema companion")
                    setRequestProperty("Accept", "image/avif,image/webp,image/*,*/*")
                }
                val bytes = connection.getInputStream().use { it.readBytes() }
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: return@runCatching null
                runCatching { cacheFile.outputStream().use { it.write(bytes) } }
                bitmap.asImageBitmap()
            }.getOrNull()
        }
    }

    Box(
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(
            Brush.linearGradient(listOf(Color(0xFF3B171D), Color(0xFF17171C), Color(0xFF08090C)))
        )
    ) {
        if (posterBitmap != null) {
            Image(
                bitmap = posterBitmap!!,
                contentDescription = "Locandina di ${film.title}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent, Color.Black.copy(alpha = 0.82f))
                    )
                )
            )
        } else {
            Canvas(Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.52f, size.height * 0.43f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(AlfredPalette.AntiqueGold.copy(alpha = 0.36f), AlfredPalette.Burgundy.copy(alpha = 0.16f), Color.Transparent),
                        center = center,
                        radius = size.minDimension * 0.58f
                    ),
                    radius = size.minDimension * 0.58f,
                    center = center
                )
                drawCircle(AlfredPalette.AntiqueGold.copy(alpha = 0.50f), size.minDimension * 0.30f, center, style = Stroke(width = 1.dp.toPx()))
                drawCircle(AlfredPalette.AntiqueGold.copy(alpha = 0.22f), size.minDimension * 0.22f, center, style = Stroke(width = 1.dp.toPx()))
                drawLine(AlfredPalette.Ivory.copy(alpha = 0.20f), Offset(size.width * 0.10f, size.height * 0.12f), Offset(size.width * 0.90f, size.height * 0.12f), 1.dp.toPx(), cap = StrokeCap.Round)
                drawLine(AlfredPalette.Ivory.copy(alpha = 0.18f), Offset(size.width * 0.10f, size.height * 0.88f), Offset(size.width * 0.90f, size.height * 0.88f), 1.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        Column(modifier = Modifier.fillMaxSize().padding(9.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text("ALFRED", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(film.title.uppercase(), color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleMedium, maxLines = 4, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
                Text(film.year, color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/**
 * Prefer TMDB's official poster when the user's optional read token is configured.
 * If it is unavailable, query both Italian and English Wikipedia before falling back.
 */
private fun findDailyFilmPosterUrl(film: DailyFilm, tmdbToken: String): String {
    if (tmdbToken.isNotBlank()) {
        findTmdbDailyFilmPosterUrl(film, tmdbToken)?.let { return it }
    }
    for (language in listOf("it", "en")) {
        findWikipediaDailyFilmPosterUrl(film, language)?.let { return it }
    }
    return ""
}

private fun findTmdbDailyFilmPosterUrl(film: DailyFilm, token: String): String? = runCatching {
    val query = URLEncoder.encode(film.title, "UTF-8")
    val endpoint = "https://api.themoviedb.org/3/search/movie?query=$query&primary_release_year=${film.year}&language=it-IT&include_adult=false"
    val connection = URL(endpoint).openConnection().apply {
        connectTimeout = 7000
        readTimeout = 8000
        setRequestProperty("Authorization", "Bearer $token")
        setRequestProperty("Accept", "application/json")
    }
    val results = connection.getInputStream().bufferedReader(Charsets.UTF_8).use { reader ->
        JSONObject(reader.readText()).optJSONArray("results")
    } ?: return@runCatching null

    fun normalize(value: String) = value.lowercase().filter { it.isLetterOrDigit() }
    val expected = normalize(film.title)
    val candidates = (0 until results.length()).mapNotNull { results.optJSONObject(it) }
        .filter { it.optString("poster_path").isNotBlank() && it.optString("poster_path") != "null" }
    val selected = candidates.firstOrNull {
        val names = listOf(it.optString("title"), it.optString("original_title")).map(::normalize)
        it.optString("release_date").startsWith(film.year) && names.any { name -> name == expected }
    } ?: candidates.firstOrNull {
        val names = listOf(it.optString("title"), it.optString("original_title")).map(::normalize)
        it.optString("release_date").startsWith(film.year) && names.any { name ->
            name.contains(expected) || expected.contains(name)
        }
    } ?: candidates.firstOrNull { it.optString("release_date").startsWith(film.year) }

    selected?.optString("poster_path")?.takeIf { it.isNotBlank() && it != "null" }
        ?.let { "https://image.tmdb.org/t/p/w500$it" }
}.getOrNull()

private fun findWikipediaDailyFilmPosterUrl(film: DailyFilm, language: String): String? = runCatching {
    val queryText = "${film.title} ${film.year} ${film.director} film"
    val query = URLEncoder.encode(queryText, "UTF-8")
    val endpoint = "https://${language}.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$query&gsrlimit=8&prop=pageimages%7Cextracts&piprop=thumbnail&pithumbsize=700&exintro=1&explaintext=1&format=json&redirects=1"
    val connection = URL(endpoint).openConnection().apply {
        connectTimeout = 7000
        readTimeout = 8000
        setRequestProperty("User-Agent", "Alfred Android cinema companion")
        setRequestProperty("Accept", "application/json")
    }
    val pages = connection.getInputStream().bufferedReader(Charsets.UTF_8).use { reader ->
        JSONObject(reader.readText()).optJSONObject("query")?.optJSONObject("pages")
    } ?: return@runCatching null

    fun normalize(value: String) = value.lowercase().filter { it.isLetterOrDigit() }
    val expected = normalize(film.title)
    val directorSurname = film.director.substringAfterLast(" ").lowercase()
    val candidates = pages.keys().asSequence().mapNotNull { key -> pages.optJSONObject(key) }
        .filter { it.optJSONObject("thumbnail")?.optString("source").orEmpty().isNotBlank() }
        .toList()

    val selected = candidates.mapNotNull { page ->
        val title = normalize(page.optString("title"))
        val extract = page.optString("extract")
        var score = 0
        if (title == expected) score += 100
        if (title.startsWith(expected) || expected.startsWith(title)) score += 55
        if (expected.length >= 5 && title.contains(expected.take(5))) score += 25
        if (extract.contains(film.year)) score += 18
        if (directorSurname.isNotBlank() && extract.contains(directorSurname, ignoreCase = true)) score += 18
        if (extract.contains("film", ignoreCase = true) || extract.contains("movie", ignoreCase = true)) score += 5
        if (score > 0) page to score else null
    }.maxByOrNull { it.second }?.first

    selected?.optJSONObject("thumbnail")?.optString("source")
        ?.takeIf { it.isNotBlank() && it != "null" }
}.getOrNull()

@Composable
private fun ResumeCard(title: String, subtitle: String, detail: String, actionLabel: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
        color = AlfredPalette.Surface,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AlfredPalette.Divider.copy(alpha = 0.8f))
    ) {
        Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(AlfredPalette.Burgundy.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = AlfredPalette.Ivory)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (detail.isNotBlank()) Text(detail, color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(actionLabel, color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelMedium)
            Icon(Icons.Default.ArrowForward, contentDescription = null, tint = AlfredPalette.AntiqueGold, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun QuickAccessCard(title: String, subtitle: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(88.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick),
        color = AlfredPalette.Surface,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.52f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = AlfredPalette.AntiqueGold, modifier = Modifier.size(23.dp))
            Spacer(Modifier.height(5.dp))
            Text(
                title,
                color = AlfredPalette.Ivory,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                color = AlfredPalette.MutedText,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
