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
    val introduction: String,
    val angle: String
)

/** Offline editorial rotation. A suggestion is never silently added to the archive. */
private val dailyFilmSelection = listOf(
    DailyFilm("Il terzo uomo", "1949", "Carol Reed", "Un'indagine nella Vienna del dopoguerra, tra amicizia, ambiguità morale e ombre.", "Luce, profondità e città"),
    DailyFilm("Tokyo Story", "1953", "Yasujirō Ozu", "Un viaggio familiare osserva con delicatezza il tempo, le distanze e i cambiamenti.", "Tempo e relazioni"),
    DailyFilm("Rashomon", "1950", "Akira Kurosawa", "Un delitto raccontato da prospettive incompatibili mette in crisi l'idea di verità.", "Punto di vista e racconto"),
    DailyFilm("La notte", "1961", "Michelangelo Antonioni", "Una giornata e una notte a Milano diventano il ritratto di una distanza emotiva.", "Spazio e alienazione"),
    DailyFilm("La regola del gioco", "1939", "Jean Renoir", "Una commedia corale mette a nudo gerarchie, rituali e contraddizioni sociali.", "Messa in scena e società"),
    DailyFilm("Ladri di biciclette", "1948", "Vittorio De Sica", "La ricerca di una bicicletta smarrita attraversa una città e una condizione collettiva.", "Realismo e quotidianità"),
    DailyFilm("Il settimo sigillo", "1957", "Ingmar Bergman", "Un cavaliere affronta domande sulla fede, la morte e il senso dell'esistenza.", "Allegoria e immagine"),
    DailyFilm("Persona", "1966", "Ingmar Bergman", "Il rapporto tra un'attrice e un'infermiera diventa un'indagine su identità e rappresentazione.", "Identità e linguaggio"),
    DailyFilm("8½", "1963", "Federico Fellini", "Un regista in crisi attraversa ricordi, desideri e immaginazione mentre cerca un nuovo film.", "Memoria e creazione"),
    DailyFilm("La finestra sul cortile", "1954", "Alfred Hitchcock", "Un osservatore costretto in casa trasforma le finestre dei vicini in uno spettacolo da interpretare.", "Sguardo e suspense"),
    DailyFilm("Viale del tramonto", "1950", "Billy Wilder", "Hollywood diventa il teatro di una storia cupa su fama, oblio e industria dello spettacolo.", "Mito e industria"),
    DailyFilm("In the Mood for Love", "2000", "Wong Kar-wai", "Due vicini costruiscono un legame trattenuto, fatto di gesti, attese e spazi condivisi.", "Colore e desiderio"),
    DailyFilm("2001: Odissea nello spazio", "1968", "Stanley Kubrick", "Un viaggio nello spazio mette in relazione evoluzione, tecnologia e mistero.", "Immagine e suono"),
    DailyFilm("Il conformista", "1970", "Bernardo Bertolucci", "La ricerca di normalità di un uomo si intreccia con conformismo, potere e responsabilità.", "Composizione e politica"),
    DailyFilm("Stalker", "1979", "Andrej Tarkovskij", "Un viaggio in un territorio enigmatico esplora desiderio, fede e possibilità di scelta.", "Durata e paesaggio")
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
    modifier: Modifier = Modifier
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
private fun DailyFilmHero(film: DailyFilm, onDiscuss: () -> Unit, onStreaming: () -> Unit) {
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
                DailyFilmPoster(film, Modifier.weight(0.82f).aspectRatio(0.68f))
                Column(modifier = Modifier.weight(1.18f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(film.title, color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text(film.director + " · " + film.year, color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.bodySmall)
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
private fun DailyFilmPoster(film: DailyFilm, modifier: Modifier = Modifier) {
    val posterBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = film.title,
        key2 = film.year
    ) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val posterUrl = findDailyFilmPosterUrl(film)
                if (posterUrl.isBlank()) return@runCatching null

                val connection = URL(posterUrl).openConnection().apply {
                    connectTimeout = 7000
                    readTimeout = 7000
                    setRequestProperty("User-Agent", "Alfred Android")
                }
                connection.getInputStream().use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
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
 * Loads the page thumbnail associated with this film from Wikipedia.
 * Network work is invoked from Dispatchers.IO in DailyFilmPoster.
 * Any lookup or decoding failure leaves the existing Alfred artwork visible.
 */
private fun findDailyFilmPosterUrl(film: DailyFilm): String {
    fun normalize(value: String) = value.lowercase().filter { it.isLetterOrDigit() }
    val expectedTitle = normalize(film.title)
    val expectedYear = normalize(film.year)

    // Search the Italian article first, then English. Ignore disambiguation
    // pages without a thumbnail before ranking results; this is important for
    // titles such as "Persona", which also has a generic encyclopedia page.
    for (language in listOf("it", "en")) {
        val queryText = if (language == "it") {
            "${film.title} film ${film.year}"
        } else {
            "${film.title} ${film.year} film"
        }
        val query = URLEncoder.encode(queryText, "UTF-8")
        val endpoint = "https://$language.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$query&gsrlimit=10&gsrnamespace=0&prop=pageimages&piprop=thumbnail&pithumbsize=700&format=json&redirects=1"
        val poster = runCatching {
            val connection = URL(endpoint).openConnection().apply {
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", "Alfred Android cinema companion")
                setRequestProperty("Accept", "application/json")
            }
            val pages = connection.getInputStream().bufferedReader(Charsets.UTF_8).use { reader ->
                JSONObject(reader.readText()).optJSONObject("query")?.optJSONObject("pages")
            } ?: return@runCatching ""

            val candidatesWithImages = pages.keys().asSequence()
                .mapNotNull { key -> pages.optJSONObject(key) }
                .mapNotNull { page ->
                    val imageUrl = page.optJSONObject("thumbnail")?.optString("source").orEmpty()
                    if (imageUrl.isBlank()) null else page to imageUrl
                }
                .sortedBy { it.first.optInt("index", Int.MAX_VALUE) }
                .toList()

            val selected = candidatesWithImages.firstOrNull { (page, _) ->
                val title = normalize(page.optString("title"))
                title.contains(expectedTitle) && title.contains(expectedYear)
            } ?: candidatesWithImages.firstOrNull { (page, _) ->
                normalize(page.optString("title")) == expectedTitle
            } ?: candidatesWithImages.firstOrNull { (page, _) ->
                normalize(page.optString("title")).contains(expectedTitle)
            } ?: candidatesWithImages.firstOrNull()

            selected?.second.orEmpty()
        }.getOrDefault("")

        if (poster.isNotBlank()) return poster
    }
    return ""
}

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
