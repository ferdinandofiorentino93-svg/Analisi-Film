package it.fuoricampo.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fuoricampo.ai.community.data.DiscussionRoomMessageRecord
import it.fuoricampo.ai.community.data.DiscussionRoomRecord
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class DiscussionRoomDraft(
    val title: String,
    val year: Int?,
    val director: String,
    val synopsis: String,
    val posterUrl: String,
    val hostAnalysis: String,
    val openingQuestion: String
)

data class DiscussionModeratorRequest(
    val title: String,
    val year: String,
    val director: String,
    val synopsis: String,
    val hostAnalysis: String,
    val openingQuestion: String,
    val phaseTitle: String,
    val phaseGoal: String,
    val recent: String,
    val fallback: String
)

private data class DiscussionRoomPhase(
    val title: String,
    val goal: String,
    val starter: String
)

private val discussionRoomPhases = listOf(
    DiscussionRoomPhase(
        "Impressioni e pareri generali",
        "Far emergere le reazioni personali e mettere in dialogo i primi punti di vista.",
        "Cominciamo dalle vostre impressioni. Che cosa vi è rimasto più impresso del film? Quale sensazione prevale e c'è un momento che continua a tornarvi in mente?"
    ),
    DiscussionRoomPhase(
        "Regia e linguaggio cinematografico",
        "Collegare le scelte formali agli effetti che producono sullo spettatore.",
        "Entriamo nel linguaggio del film. Quali scelte di regia, inquadratura, fotografia, montaggio, ritmo o suono hanno guidato maggiormente la vostra esperienza? In che modo la forma sostiene o mette in crisi il racconto?"
    ),
    DiscussionRoomPhase(
        "Personaggi e costruzione narrativa",
        "Analizzare personaggi, relazioni, conflitti e struttura del racconto.",
        "Concentriamoci sui personaggi e sulla struttura narrativa. Le loro decisioni vi sono sembrate libere, necessarie o condizionate? Che cosa cambia nel modo in cui li comprendiamo man mano che il film procede?"
    ),
    DiscussionRoomPhase(
        "Temi, simboli e interpretazioni",
        "Confrontare letture diverse e cercare elementi del film che le sostengano.",
        "Quali temi attraversano il film e quali immagini, oggetti o situazioni acquistano un valore simbolico? Proviamo a mettere a confronto interpretazioni diverse, chiedendoci quali dettagli le rendano plausibili."
    ),
    DiscussionRoomPhase(
        "Rilettura e conclusione",
        "Ricostruire il percorso del confronto e lasciare emergere le domande ancora aperte.",
        "Torniamo alla proposta iniziale. Dopo aver ascoltato gli altri, è cambiato qualcosa nella vostra interpretazione? Quale idea si è rafforzata e quale domanda, invece, rimane senza una risposta definitiva?"
    )
)

@Composable
fun DiscussionRoomHub(
    rooms: List<DiscussionRoomRecord>,
    films: List<FilmEntry>,
    onRefresh: () -> Unit,
    onCreate: (DiscussionRoomDraft, (String) -> Unit, (String) -> Unit) -> Unit,
    onEnter: (DiscussionRoomRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreate by remember { mutableStateOf(false) }
    var filmTitle by remember { mutableStateOf("") }
    var filmYear by remember { mutableStateOf("") }
    var director by remember { mutableStateOf("") }
    var synopsis by remember { mutableStateOf("") }
    var posterUrl by remember { mutableStateOf("") }
    var hostAnalysis by remember { mutableStateOf("") }
    var openingQuestion by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            onRefresh()
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { if (!creating) showCreate = false },
            containerColor = AlfredPalette.Charcoal,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("NUOVA SALA", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                    Text("Proponi un film", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Presenta l'opera e condividi la tua lettura. Alfred userà il tuo testo per aprire il confronto.",
                        color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            text = {
                Column(
                    Modifier.fillMaxWidth().height(530.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (films.isNotEmpty()) {
                        Text("SCEGLI DAL TUO ARCHIVIO", color = AlfredPalette.AntiqueGold,
                            style = MaterialTheme.typography.labelSmall)
                        films.take(10).forEach { film ->
                            TextButton(
                                onClick = {
                                    filmTitle = film.title
                                    filmYear = film.year.filter(Char::isDigit).take(4)
                                    director = film.director
                                    synopsis = film.synopsis.take(1200)
                                    posterUrl = film.posterUrl
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "${film.title}${if (film.year.isNotBlank()) " · ${film.year}" else ""}",
                                    color = AlfredPalette.Ivory
                                )
                            }
                        }
                    }
                    Text("IL FILM", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                    OutlinedTextField(
                        value = filmTitle, onValueChange = { filmTitle = it.take(150) },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Titolo del film") }, colors = discussionFieldColors()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = filmYear, onValueChange = { filmYear = it.filter(Char::isDigit).take(4) },
                            modifier = Modifier.weight(0.7f), singleLine = true,
                            label = { Text("Anno") }, colors = discussionFieldColors()
                        )
                        OutlinedTextField(
                            value = director, onValueChange = { director = it.take(120) },
                            modifier = Modifier.weight(1.3f), singleLine = true,
                            label = { Text("Regista") }, colors = discussionFieldColors()
                        )
                    }
                    OutlinedTextField(
                        value = synopsis, onValueChange = { synopsis = it.take(1200) },
                        modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4,
                        label = { Text("Breve sinossi (facoltativa)") }, colors = discussionFieldColors()
                    )
                    Text("LA TUA PRESENTAZIONE", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                    OutlinedTextField(
                        value = hostAnalysis, onValueChange = { hostAnalysis = it.take(2400) },
                        modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 7,
                        label = { Text("Perché hai scelto questo film? Qual è la tua interpretazione?") },
                        supportingText = {
                            Text("${hostAnalysis.length}/2400 · minimo 10 caratteri", color = AlfredPalette.MutedText)
                        },
                        colors = discussionFieldColors()
                    )
                    OutlinedTextField(
                        value = openingQuestion, onValueChange = { openingQuestion = it.take(500) },
                        modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 3,
                        label = { Text("Una domanda per gli altri (facoltativa)") },
                        colors = discussionFieldColors()
                    )
                    if (error.isNotBlank()) discussionRoomMessage(error, true)
                }
            },
            confirmButton = {
                Button(
                    enabled = !creating && filmTitle.isNotBlank() && hostAnalysis.trim().length >= 10,
                    onClick = {
                        creating = true
                        error = ""
                        onCreate(
                            DiscussionRoomDraft(
                                title = filmTitle.trim(),
                                year = filmYear.toIntOrNull(),
                                director = director.trim(),
                                synopsis = synopsis.trim(),
                                posterUrl = posterUrl,
                                hostAnalysis = hostAnalysis.trim(),
                                openingQuestion = openingQuestion.trim()
                            ),
                            {
                                showCreate = false
                                creating = false
                                filmTitle = ""; filmYear = ""; director = ""; synopsis = ""
                                posterUrl = ""; hostAnalysis = ""; openingQuestion = ""
                            },
                            { error = it; creating = false }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlfredPalette.AntiqueGold,
                        contentColor = AlfredPalette.Charcoal
                    )
                ) {
                    if (creating) CircularProgressIndicator(Modifier.size(18.dp), color = AlfredPalette.Charcoal, strokeWidth = 2.dp)
                    else Text("Apri la sala")
                }
            },
            dismissButton = {
                TextButton(enabled = !creating, onClick = { showCreate = false }) {
                    Text("Annulla", color = AlfredPalette.MutedText)
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("SALA DI DISCUSSIONE", color = AlfredPalette.AntiqueGold,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp))
                Text("Un film, molte interpretazioni", color = AlfredPalette.Ivory,
                    style = MaterialTheme.typography.titleLarge)
                Text("Proponi un'opera e avvia un confronto moderato da Alfred.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Aggiorna sale", tint = AlfredPalette.AntiqueGold)
            }
        }
        Button(
            onClick = { showCreate = true; error = "" },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = AlfredPalette.AntiqueGold,
                contentColor = AlfredPalette.Charcoal
            )
        ) {
            Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Crea una sala di discussione")
        }

        if (rooms.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                border = BorderStroke(1.dp, AlfredPalette.Divider),
                shape = RoundedCornerShape(13.dp)
            ) {
                Text(
                    "Non ci sono ancora sale aperte. Proponi un film, racconta la tua lettura e invita gli altri a discuterne.",
                    modifier = Modifier.fillMaxWidth().padding(13.dp),
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            rooms.forEach { room ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                    border = BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.32f)),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (room.status == "open") "CONFRONTO APERTO" else "DISCUSSIONE CONCLUSA",
                                color = AlfredPalette.AntiqueGold,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Spacer(Modifier.weight(1f))
                            Text("${room.participantCount} partecipanti", color = AlfredPalette.MutedText,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Text(room.filmTitle, color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                        Text(
                            listOfNotNull(room.filmYear?.toString(), room.director.takeIf { it.isNotBlank() })
                                .joinToString(" · ").ifBlank { "Film proposto dalla Community" },
                            color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            room.hostAnalysis,
                            color = AlfredPalette.Ivory.copy(alpha = 0.88f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 3
                        )
                        Text("Proposta da @${room.hostUsername}", color = AlfredPalette.MutedText,
                            style = MaterialTheme.typography.labelSmall)
                        Button(
                            onClick = { onEnter(room) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlfredPalette.Charcoal,
                                contentColor = AlfredPalette.AntiqueGold
                            )
                        ) {
                            Text(
                                when {
                                    room.status == "completed" -> "Rileggi la discussione"
                                    room.joinedByMe -> "Apri la discussione"
                                    else -> "Partecipa alla discussione"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DiscussionRoomScreen(
    room: DiscussionRoomRecord,
    messages: List<DiscussionRoomMessageRecord>,
    currentUserId: String,
    errorMessage: String,
    infoMessage: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSendMessage: (String) -> Unit,
    onAdvanceWithAlfred: (DiscussionModeratorRequest, (String?) -> Unit) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    var messageText by remember(room.id) { mutableStateOf("") }
    var moderatorBusy by remember(room.id) { mutableStateOf(false) }
    var localError by remember(room.id) { mutableStateOf("") }
    var localInfo by remember(room.id) { mutableStateOf("") }
    var clockTick by remember(room.id) { mutableLongStateOf(0L) }
    val host = room.hostId == currentUserId
    val phaseIndex = room.discussionStage.coerceIn(0, 4)
    val phase = discussionRoomPhases[phaseIndex]

    LaunchedEffect(room.id, room.status) {
        while (room.status == "open") {
            delay(20_000)
            clockTick++
            onRefresh()
        }
    }
    // Reading the state makes the refresh tick participate in recomposition.
    @Suppress("UNUSED_VARIABLE")
    val refreshPulse = clockTick

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Torna alla Community", tint = AlfredPalette.Ivory)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("SALA DI DISCUSSIONE", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                Text(room.filmTitle, color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
                Text(
                    listOfNotNull(room.filmYear?.toString(), room.director.takeIf { it.isNotBlank() })
                        .joinToString(" · ").ifBlank { "Proposta cinematografica" },
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Aggiorna", tint = AlfredPalette.AntiqueGold)
            }
        }
        if (errorMessage.isNotBlank()) discussionRoomMessage(errorMessage, true)
        if (infoMessage.isNotBlank()) discussionRoomMessage(infoMessage, false)

        Card(
            colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
            border = BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.42f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("IL FILM PROPOSTO", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.weight(1f))
                    Text("${room.participantCount} partecipanti", color = AlfredPalette.MutedText,
                        style = MaterialTheme.typography.labelSmall)
                }
                Text(room.filmTitle, color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleLarge)
                if (room.synopsis.isNotBlank()) {
                    Text(room.synopsis, color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                }
                Text("Organizzata da ${room.hostName} (@${room.hostUsername})",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall)
                Text("LA LETTURA DELL'ORGANIZZATORE", color = AlfredPalette.AntiqueGold,
                    style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(room.hostAnalysis, color = AlfredPalette.Ivory, style = MaterialTheme.typography.bodyMedium)
                if (room.openingQuestion.isNotBlank()) {
                    Surface(color = AlfredPalette.SurfaceRaised, shape = RoundedCornerShape(9.dp)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("DOMANDA INIZIALE", color = AlfredPalette.AntiqueGold,
                                style = MaterialTheme.typography.labelSmall)
                            Text(room.openingQuestion, color = AlfredPalette.Ivory, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (room.status == "completed") {
            discussionRoomPanel(
                "DISCUSSIONE CONCLUSA",
                "La sala è stata chiusa dall'organizzatore. Tutti gli interventi e gli spunti di Alfred restano consultabili.",
                AlfredPalette.AntiqueGold
            )
        } else {
            Card(
                colors = CardDefaults.cardColors(containerColor = AlfredPalette.SurfaceRaised),
                border = BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("FASE ${phaseIndex + 1} DI 5", color = AlfredPalette.AntiqueGold,
                                style = MaterialTheme.typography.labelSmall)
                            Text(phase.title, color = AlfredPalette.Ivory,
                                style = MaterialTheme.typography.titleLarge)
                        }
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Moderazione Alfred",
                            tint = AlfredPalette.AntiqueGold, modifier = Modifier.size(24.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(5) { index ->
                            Surface(
                                modifier = Modifier.weight(1f).height(4.dp),
                                color = if (index <= phaseIndex) AlfredPalette.AntiqueGold else AlfredPalette.Divider,
                                shape = RoundedCornerShape(3.dp)
                            ) {}
                        }
                    }
                    Text(phase.goal, color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                    Text("Organizza la sala: @${room.hostUsername}", color = AlfredPalette.MutedText,
                        style = MaterialTheme.typography.labelSmall)
                    if (host) {
                        Text(
                            if (room.discussionStage < 4)
                                "Quando il gruppo ha sviluppato questa fase, puoi chiedere ad Alfred di rilanciare il confronto."
                            else "Quando il confronto è arrivato a una conclusione, puoi chiudere la sala.",
                            color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                        )
                        if (room.discussionStage < 4) {
                            Button(
                                enabled = !moderatorBusy,
                                onClick = {
                                    moderatorBusy = true
                                    localError = ""
                                    localInfo = "Alfred sta rileggendo la proposta e gli ultimi interventi…"
                                    val recent = messages.takeLast(18)
                                        .joinToString("\n") { "${it.authorName}: ${it.body}" }
                                    val next = discussionRoomPhases[room.discussionStage + 1]
                                    val request = DiscussionModeratorRequest(
                                        title = room.filmTitle,
                                        year = room.filmYear?.toString().orEmpty(),
                                        director = room.director,
                                        synopsis = room.synopsis,
                                        hostAnalysis = room.hostAnalysis,
                                        openingQuestion = room.openingQuestion,
                                        phaseTitle = next.title,
                                        phaseGoal = next.goal,
                                        recent = recent,
                                        fallback = next.starter
                                    )
                                    onAdvanceWithAlfred(request) { result ->
                                        moderatorBusy = false
                                        if (result != null) {
                                            localError = result
                                            localInfo = ""
                                        } else {
                                            localInfo = "Alfred ha aperto la fase successiva."
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AlfredPalette.AntiqueGold,
                                    contentColor = AlfredPalette.Charcoal
                                )
                            ) {
                                if (moderatorBusy) CircularProgressIndicator(
                                    Modifier.size(18.dp), color = AlfredPalette.Charcoal, strokeWidth = 2.dp
                                ) else Text("Chiedi ad Alfred di approfondire")
                            }
                        } else {
                            Button(
                                onClick = onFinish,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AlfredPalette.AntiqueGold,
                                    contentColor = AlfredPalette.Charcoal
                                )
                            ) { Text("Concludi la discussione") }
                        }
                    } else {
                        Text(
                            "Alfred modera il confronto. L'organizzatore apre la fase successiva quando il gruppo è pronto.",
                            color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (localInfo.isNotBlank()) Text(localInfo, color = AlfredPalette.AntiqueGold,
                        style = MaterialTheme.typography.labelSmall)
                    if (localError.isNotBlank()) discussionRoomMessage(localError, true)
                }
            }
        }

        Text("CONVERSAZIONE", color = AlfredPalette.AntiqueGold,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp))
        if (messages.isEmpty()) {
            discussionRoomPanel(
                "ALFRED STA PREPARANDO LA DISCUSSIONE",
                "La prima domanda apparirà qui. Intanto potete rileggere la proposta dell'organizzatore.",
                AlfredPalette.AntiqueGold
            )
        } else {
            var currentStage = -1
            messages.forEach { message ->
                if (message.stage != currentStage) {
                    currentStage = message.stage
                    Text(
                        "FASE ${currentStage + 1} · ${discussionRoomPhases[currentStage.coerceIn(0, 4)].title.uppercase()}",
                        color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall
                    )
                }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (message.authorType == "alfred")
                            AlfredPalette.SurfaceRaised else AlfredPalette.Surface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (message.authorType == "alfred")
                            AlfredPalette.AntiqueGold.copy(alpha = 0.4f) else AlfredPalette.Divider
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (message.authorType == "alfred") "ALFRED · MODERATORE" else message.authorName,
                                color = if (message.authorType == "alfred")
                                    AlfredPalette.AntiqueGold else AlfredPalette.Ivory,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(discussionRoomTime(message.createdAt), color = AlfredPalette.MutedText,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Text(message.body, color = AlfredPalette.Ivory, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (room.status == "open") {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it.take(2400) },
                    modifier = Modifier.weight(1f),
                    minLines = 2,
                    maxLines = 5,
                    placeholder = { Text("Condividi la tua interpretazione…") },
                    colors = discussionFieldColors()
                )
                IconButton(
                    enabled = messageText.isNotBlank(),
                    onClick = {
                        val text = messageText.trim()
                        messageText = ""
                        onSendMessage(text)
                    }
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Invia intervento", tint = AlfredPalette.AntiqueGold)
                }
            }
            Text(
                "Gli interventi sono condivisi con tutti i membri della sala. Alfred non sostituisce le vostre interpretazioni: le mette in dialogo e le approfondisce.",
                color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun discussionRoomPanel(title: String, body: String, accent: androidx.compose.ui.graphics.Color) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        shape = RoundedCornerShape(13.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = accent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(body, color = AlfredPalette.Ivory, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun discussionRoomMessage(message: String, isError: Boolean) {
    Surface(
        color = AlfredPalette.Surface,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (isError) AlfredPalette.MutedText else AlfredPalette.AntiqueGold.copy(alpha = 0.4f))
    ) {
        Text(
            message,
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            color = if (isError) AlfredPalette.Ivory else AlfredPalette.AntiqueGold,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun discussionFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AlfredPalette.Ivory,
    unfocusedTextColor = AlfredPalette.Ivory,
    focusedBorderColor = AlfredPalette.AntiqueGold,
    unfocusedBorderColor = AlfredPalette.Divider,
    focusedLabelColor = AlfredPalette.AntiqueGold,
    unfocusedLabelColor = AlfredPalette.MutedText,
    cursorColor = AlfredPalette.AntiqueGold
)

private fun discussionRoomTime(raw: String): String = runCatching {
    DateTimeFormatter.ofPattern("HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.parse(raw))
}.getOrDefault("")
