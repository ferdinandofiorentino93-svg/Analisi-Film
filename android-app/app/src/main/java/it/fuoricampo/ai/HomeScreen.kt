package it.fuoricampo.ai

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

private data class DailyFilm(
    val title: String,
    val year: String,
    val director: String,
    val introduction: String,
    val angle: String
)

private val posterHttpClient by lazy { OkHttpClient() }

/** Offline editorial rotation. A suggestion is never silently added to the archive. */
private val dailyFilmSelection = listOf(
    DailyFilm("Il terzo uomo", "1949", "Carol Reed", "Un'indagine nella Vienna del dopoguerra, tra amicizia, ambiguità morale e ombre.", "Luce, profondità e città"),
    DailyFilm("Tokyo Story", "1953", "Yasujirō Ozu", "Un viaggio familiare osserva con delicatezza il tempo, le distanze e i cambiamenti.", "Tempo e relazioni"),
    DailyFilm("Rashomon", "1950", "Akira Kurosawa", "Un delitto raccontato da prospettive incompatibili mette in crisi l'idea di verità.", "Punto di vista e racconto"),
    DailyFilm("La notte", "1961", "Michelangelo Antonioni", "Una giornata e una notte a Milano diventano il ritratto di una distanza emotiva.", "Spazio e alienazione"),
    DailyFilm("La regola del gioco", "1939", "Jean Renoir", "Una commedia corale mette a nudo gerarchie, rituali e contraddizioni sociali.", "Messa in scena e società"),
    DailyFilm("Ladri di biciclette", "1948", "Vittorio De Sica", "La ricerca di una bicicletta smarrita attraversa una città e una condizione collettiva.", "Realismo e quotidianità"),
    DailyFilm("Il settimo sigillo", "1957", "Ingmar Bergman", "Un cavaliere affronta domande sulla fede, la morte e il senso dell'esistenza.", "Allegoria e immagine"),
    DailyFilm("Pickpocket", "1959", "Robert Bresson", "Un giovane borseggiatore cerca una propria idea di libertà, tra isolamento, colpa e osservazione.", "Gesti, corpi e moralità"),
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
    onLoadDailyPoster: (String, String) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenNotebook: () -> Unit,
    onOpenDialogue: (String) -> Unit,
    onOpenCourse: () -> Unit,
    onOpenStreaming: (String) -> Unit,
    onOpenUpcoming: () -> Unit,
    onOpenFilmSuggestions: () -> Unit,
    onResumeFilm: (String) -> Unit,
    onResumeDialogue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { LocalDate.now() }
    val dailyFilm = remember(today) { filmOfTheDay(today) }
    val latestDiscussionFilm = state.films.firstOrNull { it.id == state.filmDiscussionFilmId }
    val latestFilm = latestDiscussionFilm ?: state.films.maxByOrNull { it.watchedAt }
    val hasFilmDiscussion = latestDiscussionFilm != null && state.filmDiscussionMessages.isNotEmpty()

    LaunchedEffect(dailyFilm.title, state.dailyPosterTitle) {
        if (state.dailyPosterTitle != dailyFilm.title) {
            onLoadDailyPoster(dailyFilm.title, dailyFilm.year)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(19.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("LA TUA SALA PRIVATA", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.3.sp))
            Text("Scopri il cinema", color = AlfredPalette.Ivory, style = MaterialTheme.typography.headlineMedium)
            Text("Una selezione da guardare, studiare e discutere.", color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodyMedium)
        }

        DailyFilmHero(
            film = dailyFilm,
            posterUrl = state.dailyPosterUrl.takeIf { state.dailyPosterTitle == dailyFilm.title }.orEmpty(),
            onDiscuss = {
                onOpenDialogue(
                    "Vorrei approfondire " + dailyFilm.title + " (" + dailyFilm.year + ") di " + dailyFilm.director +
                        ". Guidami nell'analisi del film: temi, linguaggio cinematografico e contesto."
                )
            },
            onStreaming = { onOpenStreaming(dailyFilm.title) }
        )

        Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpenUpcoming),
            color = AlfredPalette.Surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.42f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.Movie, contentDescription = null, tint = AlfredPalette.AntiqueGold, modifier = Modifier.size(25.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("PROSSIMAMENTE", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp))
                    Text("Film in arrivo, scelti per te", color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                    Text("Le prossime uscite nelle sale italiane in base alla tua cineteca.", color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Default.ArrowForward, contentDescription = "Apri le prossime uscite", tint = AlfredPalette.AntiqueGold)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpenFilmSuggestions),
            color = AlfredPalette.Surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AlfredPalette.Divider.copy(alpha = 0.9f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = AlfredPalette.AntiqueGold, modifier = Modifier.size(25.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("SCELTA SU MISURA", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp))
                    Text("Trova il prossimo film da vedere", color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                    Text("Scegli genere, epoca, durata, provenienza e atmosfera.", color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Default.ArrowForward, contentDescription = "Apri i consigli su misura", tint = AlfredPalette.AntiqueGold)
            }
        }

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

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Accessi rapidi", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAccessCard("Archivio", "La tua cineteca", Icons.Default.Movie, Modifier.weight(1f), onOpenArchive)
                QuickAccessCard("Taccuino", "Appunti e idee", Icons.Default.Edit, Modifier.weight(1f), onOpenNotebook)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAccessCard("Corso", "Studia il cinema", Icons.Default.School, Modifier.weight(1f), onOpenCourse)
                QuickAccessCard("Streaming", "Dove vederli", Icons.Default.Search, Modifier.weight(1f), { onOpenStreaming("") })
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                onOpenDialogue("Vorrei parlare di cinema. Proponimi un argomento interessante da cui iniziare.")
            },
            color = AlfredPalette.Surface,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, AlfredPalette.Divider.copy(alpha = 0.8f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, tint = AlfredPalette.AntiqueGold, modifier = Modifier.size(24.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Parla di cinema con Alfred", color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                    Text("Apri una conversazione libera", color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Default.ArrowForward, contentDescription = null, tint = AlfredPalette.AntiqueGold)
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun DailyFilmHero(
    film: DailyFilm,
    posterUrl: String,
    onDiscuss: () -> Unit,
    onStreaming: () -> Unit
) {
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
                DailyFilmPoster(film, posterUrl, Modifier.weight(0.82f).aspectRatio(0.68f))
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
private fun DailyFilmPoster(
    film: DailyFilm,
    posterUrl: String,
    modifier: Modifier = Modifier
) {
    val posterImage by produceState<ImageBitmap?>(initialValue = null, key1 = posterUrl) {
        value = if (posterUrl.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val request = Request.Builder().url(posterUrl).build()
                    posterHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            null
                        } else {
                            response.body?.bytes()?.let { bytes ->
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            }
                        }
                    }
                }.getOrNull()
            }
        }
    }

    val resolvedPoster = posterImage
    Box(
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(
            Brush.linearGradient(listOf(Color(0xFF3B171D), Color(0xFF17171C), Color(0xFF08090C)))
        )
    ) {
        if (resolvedPoster != null) {
            Image(
                bitmap = resolvedPoster,
                contentDescription = "Locandina di ${film.title}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.08f), Color.Black.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.88f))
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
                drawLine(AlfredPalette.AntiqueGold.copy(alpha = 0.22f), Offset(size.width * 0.18f, size.height * 0.24f), Offset(size.width * 0.82f, size.height * 0.76f), 1.dp.toPx())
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
        modifier = modifier.height(94.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick),
        color = AlfredPalette.Surface,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AlfredPalette.Divider.copy(alpha = 0.85f))
    ) {
        Row(modifier = Modifier.padding(horizontal = 11.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(icon, contentDescription = null, tint = AlfredPalette.AntiqueGold, modifier = Modifier.size(25.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}


@Composable
fun UpcomingRecommendationsScreen(
    state: AiUiState,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier.fillMaxSize().padding(horizontal = 15.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("ALFRED / CONSIGLI PERSONALIZZATI", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp))
                Text("Prossimamente", color = AlfredPalette.Ivory, style = MaterialTheme.typography.headlineMedium)
                Text("Uscite cinematografiche italiane dei prossimi quattro mesi.", color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onBack) { Text("Indietro", color = AlfredPalette.AntiqueGold) }
        }
        Surface(color = AlfredPalette.Surface, shape = RoundedCornerShape(11.dp), border = BorderStroke(1.dp, AlfredPalette.Divider)) {
            Text(
                "Alfred confronta i generi delle prossime uscite con i film che hai inserito nell'Archivio. Le valutazioni più alte pesano di più. I suggerimenti non vengono aggiunti automaticamente alla cineteca.",
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                color = AlfredPalette.MutedText,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("SELEZIONE PER I TUOI GUSTI", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onRefresh, enabled = !state.upcomingLoading) {
                Text(if (state.upcomingLoading) "Aggiorno…" else "Aggiorna")
            }
        }
        if (state.upcomingLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = AlfredPalette.AntiqueGold)
        }
        state.upcomingError?.let { message ->
            Surface(color = AlfredPalette.Surface, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, AlfredPalette.Divider)) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(message, color = AlfredPalette.Ivory, style = MaterialTheme.typography.bodyMedium)
                    if (message.contains("TMDB", ignoreCase = true) || message.contains("token", ignoreCase = true)) {
                        OutlinedButton(onClick = onOpenSettings) { Text("Apri Impostazioni") }
                    }
                }
            }
        }
        if (state.upcomingMovies.isEmpty() && !state.upcomingLoading) {
            if (state.upcomingError == null) {
                Text("Non ci sono ancora titoli da mostrare. Prova ad aggiornare tra poco.", color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(state.upcomingMovies, key = { it.tmdbId }) { movie ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AlfredPalette.Divider)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(11.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            UpcomingPoster(movie.posterUrl, movie.title, Modifier.width(88.dp).height(132.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(movie.title, color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("AL CINEMA DAL " + movie.releaseDate.split("-").reversed().joinToString("/"), color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                                if (movie.genres.isNotBlank()) Text(movie.genres, color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall)
                                Text(movie.matchReason, color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.bodySmall)
                                if (movie.overview.isNotBlank()) Text(movie.overview, color = AlfredPalette.Ivory.copy(alpha = 0.86f), style = MaterialTheme.typography.bodySmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                TextButton(onClick = { runCatching { uriHandler.openUri(movie.sourceUrl) } }) {
                                    Text("Scheda TMDB ↗", color = AlfredPalette.AntiqueGold)
                                }
                            }
                        }
                    }
                }
            }
        }
        Text(
            "Date italiane e dati dei film: TMDB. Le date possono variare; verifica la programmazione con il cinema.",
            color = AlfredPalette.MutedText,
            style = MaterialTheme.typography.labelSmall
        )
        Text(
            "This product uses the TMDB API but is not endorsed or certified by TMDB.",
            color = AlfredPalette.MutedText.copy(alpha = 0.72f),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun UpcomingPoster(url: String, title: String, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = url) {
        value = if (url.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val request = Request.Builder().url(url).build()
                    posterHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) null else response.body?.bytes()?.let { bytes ->
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }
                    }
                }.getOrNull()
            }
        }
    }
    Box(
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(
            Brush.linearGradient(listOf(Color(0xFF3B171D), Color(0xFF17171C), Color(0xFF08090C)))
        ),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap!!, contentDescription = "Locandina di $title", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text("ALFRED", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp))
        }
    }
}


@Composable
fun FilmRecommendationsScreen(
    state:AiUiState,
    onSearch:(FilmSuggestionFilters)->Unit,
    onBack:()->Unit,
    onOpenSettings:()->Unit,
    modifier:Modifier=Modifier
){
    val genres=listOf(
        0 to "Tutti i generi",18 to "Dramma",35 to "Commedia",53 to "Thriller",
        80 to "Crime",878 to "Fantascienza",27 to "Horror",10749 to "Romantico",
        12 to "Avventura",28 to "Azione",16 to "Animazione",99 to "Documentario",
        9648 to "Mistero",36 to "Storico",14 to "Fantasy",37 to "Western"
    )
    val periods=listOf(
        "any" to "Qualsiasi periodo","pre_1970" to "Prima del 1970",
        "1970s_80s" to "Anni 70–80","1990s" to "Anni 90",
        "2000s" to "Anni 2000","2010s" to "Anni 2010","2020s" to "Anni 2020"
    )
    val durations=listOf(
        "any" to "Qualsiasi durata","short" to "Breve · fino a 90 min",
        "standard" to "90–120 min","long" to "Oltre 120 min"
    )
    val origins=listOf(
        "any" to "Ovunque","italy" to "Italia","europe" to "Europa",
        "north_america" to "Nord America","asia" to "Asia",
        "japan" to "Giappone","korea" to "Corea del Sud"
    )
    val tones=listOf(
        "any" to "Qualsiasi atmosfera","light" to "Leggera e brillante",
        "intense" to "Intensa e drammatica","dark" to "Cupa e misteriosa",
        "contemplative" to "Contemplativa"
    )
    val styles=listOf(
        "balanced" to "Equilibrata","critics" to "Più apprezzati dalla critica",
        "discovery" to "Scoperte meno mainstream"
    )
    var genreId by remember{mutableStateOf(0)}
    var period by remember{mutableStateOf("any")}
    var duration by remember{mutableStateOf("any")}
    var origin by remember{mutableStateOf("any")}
    var tone by remember{mutableStateOf("any")}
    var style by remember{mutableStateOf("balanced")}
    val uriHandler=LocalUriHandler.current

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal=14.dp,vertical=8.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)
    ){
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
                Text("ALFRED / SELEZIONE PERSONALIZZATA",color=AlfredPalette.AntiqueGold,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.1.sp))
                Text("Che film guardiamo?",color=AlfredPalette.Ivory,style=MaterialTheme.typography.headlineMedium)
                Text("Imposta i tuoi criteri: Alfred cercherà titoli adatti alla serata.",color=AlfredPalette.MutedText,style=MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick=onBack){Text("Fine",color=AlfredPalette.AntiqueGold)}
        }

        Card(
            colors=CardDefaults.cardColors(containerColor=AlfredPalette.Surface),
            shape=RoundedCornerShape(14.dp),
            border=BorderStroke(1.dp,AlfredPalette.Divider)
        ){
            Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                Text("I TUOI PARAMETRI",color=AlfredPalette.AntiqueGold,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.2.sp))
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    SuggestionFilterDropdown("Genere",genres.first{it.first==genreId}.second,genres,{genreId=it},Modifier.weight(1f))
                    SuggestionFilterDropdown("Periodo",periods.first{it.first==period}.second,periods,{period=it},Modifier.weight(1f))
                }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    SuggestionFilterDropdown("Durata",durations.first{it.first==duration}.second,durations,{duration=it},Modifier.weight(1f))
                    SuggestionFilterDropdown("Provenienza",origins.first{it.first==origin}.second,origins,{origin=it},Modifier.weight(1f))
                }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    SuggestionFilterDropdown("Atmosfera",tones.first{it.first==tone}.second,tones,{tone=it},Modifier.weight(1f))
                    SuggestionFilterDropdown("Selezione",styles.first{it.first==style}.second,styles,{style=it},Modifier.weight(1f))
                }
                Text(
                    "L'atmosfera è una preferenza orientativa ricavata dai generi associati ai film, non un'etichetta ufficiale di TMDB.",
                    color=AlfredPalette.MutedText,style=MaterialTheme.typography.labelSmall
                )
                Button(
                    onClick={onSearch(FilmSuggestionFilters(genreId,period,duration,origin,tone,style))},
                    enabled=!state.filmSuggestionsLoading,
                    modifier=Modifier.fillMaxWidth()
                ){
                    Icon(Icons.Default.Search,contentDescription=null)
                    Spacer(Modifier.width(7.dp))
                    Text(if(state.filmSuggestionsLoading)"Sto cercando film…" else "Trova film per me")
                }
                if(state.filmSuggestionsLoading)LinearProgressIndicator(modifier=Modifier.fillMaxWidth(),color=AlfredPalette.AntiqueGold)
            }
        }

        state.filmSuggestionsError?.let{message->
            Card(
                colors=CardDefaults.cardColors(containerColor=AlfredPalette.Surface),
                shape=RoundedCornerShape(12.dp),
                border=BorderStroke(1.dp,AlfredPalette.Divider)
            ){
                Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(message,color=AlfredPalette.Ivory,style=MaterialTheme.typography.bodySmall)
                    if(message.contains("TMDB",ignoreCase=true)||message.contains("token",ignoreCase=true)){
                        OutlinedButton(onClick=onOpenSettings,modifier=Modifier.fillMaxWidth()){Text("Apri Impostazioni")}
                    }
                }
            }
        }

        if(state.filmSuggestions.isNotEmpty()){
            Text(
                "FILM SCELTI PER TE · \${state.filmSuggestions.size}",
                color=AlfredPalette.AntiqueGold,fontWeight=FontWeight.Bold,
                style=MaterialTheme.typography.labelSmall.copy(letterSpacing=1.2.sp)
            )
            state.filmSuggestions.forEach{movie->
                Card(
                    colors=CardDefaults.cardColors(containerColor=AlfredPalette.Surface),
                    shape=RoundedCornerShape(13.dp),
                    border=BorderStroke(1.dp,AlfredPalette.Divider)
                ){
                    Row(
                        Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement=Arrangement.spacedBy(11.dp),
                        verticalAlignment=Alignment.Top
                    ){
                        UpcomingPoster(movie.posterUrl,movie.title,Modifier.width(88.dp).height(132.dp))
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                            Text(movie.title,color=AlfredPalette.Ivory,fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.titleMedium)
                            Text(listOf(movie.year,movie.genres).filter{it.isNotBlank()}.joinToString(" · "),color=AlfredPalette.MutedText,style=MaterialTheme.typography.labelSmall)
                            if(movie.voteAverage>0.0)Text("TMDB \${String.format(java.util.Locale.ITALY,"%.1f",movie.voteAverage)}/10",color=AlfredPalette.AntiqueGold,style=MaterialTheme.typography.labelSmall)
                            Text(movie.matchReason,color=AlfredPalette.AntiqueGold,style=MaterialTheme.typography.bodySmall)
                            if(movie.overview.isNotBlank())Text(movie.overview,color=AlfredPalette.Ivory.copy(alpha=.88f),style=MaterialTheme.typography.bodySmall,maxLines=5,overflow=TextOverflow.Ellipsis)
                            TextButton(onClick={runCatching{uriHandler.openUri(movie.sourceUrl)}},contentPadding=PaddingValues(horizontal=4.dp,vertical=0.dp)){
                                Text("Scheda TMDB ↗",color=AlfredPalette.AntiqueGold)
                            }
                        }
                    }
                }
            }
        }else if(!state.filmSuggestionsLoading&&state.filmSuggestionsError==null){
            Text("I risultati compariranno qui. Puoi provare prima con criteri ampi e poi restringere la ricerca.",color=AlfredPalette.MutedText,style=MaterialTheme.typography.bodySmall)
        }
        Text(
            "I film già presenti nel tuo Archivio vengono esclusi. Le proposte usano dati e generi TMDB; la spiegazione di affinità è una stima di Alfred.",
            color=AlfredPalette.MutedText,style=MaterialTheme.typography.labelSmall
        )
        Text(
            "This product uses the TMDB API but is not endorsed or certified by TMDB.",
            color=AlfredPalette.MutedText.copy(alpha=.72f),style=MaterialTheme.typography.labelSmall
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SuggestionFilterDropdown(
    label:String,
    selectedLabel:String,
    options:List<Pair<String,String>>,
    onSelected:(String)->Unit,
    modifier:Modifier=Modifier
){
    var expanded by remember{mutableStateOf(false)}
    Box(modifier){
        Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
            Text(label.uppercase(),color=AlfredPalette.MutedText,style=MaterialTheme.typography.labelSmall)
            OutlinedButton(
                onClick={expanded=true},
                modifier=Modifier.fillMaxWidth().heightIn(min=45.dp),
                contentPadding=PaddingValues(horizontal=9.dp,vertical=6.dp)
            ){
                Text(selectedLabel,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.labelMedium)
                Text("⌄",color=AlfredPalette.AntiqueGold)
            }
        }
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
            options.forEach{option->
                DropdownMenuItem(text={Text(option.second)},onClick={onSelected(option.first);expanded=false})
            }
        }
    }
}

