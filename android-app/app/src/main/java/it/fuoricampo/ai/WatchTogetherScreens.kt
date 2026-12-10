package it.fuoricampo.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fuoricampo.ai.community.data.WatchTogetherMessageRecord
import it.fuoricampo.ai.community.data.WatchTogetherSessionRecord
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class WatchDiscussionPhase(
    val title: String,
    val goal: String,
    val starter: String
)

private val watchDiscussionPhases = listOf(
    WatchDiscussionPhase(
        "Il primo impatto",
        "Far emergere le impressioni immediate prima di interpretare o giudicare il film.",
        "Prima di analizzarlo, fermiamoci alla sensazione che ha lasciato. Quale momento, immagine o emozione vi è rimasto più impresso? E che cosa vi ha sorpreso?"
    ),
    WatchDiscussionPhase(
        "Regia e linguaggio cinematografico",
        "Osservare come le scelte formali costruiscono il punto di vista e orientano lo spettatore.",
        "Spostiamo l'attenzione su come il film è costruito: regia, inquadrature, montaggio, ritmo, luce e suono. Quale scelta formale vi sembra aver guidato maggiormente la vostra esperienza?"
    ),
    WatchDiscussionPhase(
        "Personaggi e interpretazioni",
        "Esaminare personaggi, relazioni, recitazione e trasformazioni senza fermarsi alla trama.",
        "Che cosa avete capito dei personaggi attraverso i loro gesti, silenzi e rapporti? Le interpretazioni vi hanno avvicinato a loro o mantenuto una distanza?"
    ),
    WatchDiscussionPhase(
        "Temi, simboli e ambiguità",
        "Far emergere i temi e confrontare letture diverse, motivandole con elementi del film.",
        "Quali temi sembrano attraversare il film? C'è un'immagine, un oggetto, un luogo o una situazione che assume un significato diverso da quello letterale?"
    ),
    WatchDiscussionPhase(
        "Rilettura e conclusione",
        "Raccogliere le interpretazioni e capire che cosa è cambiato dopo il confronto.",
        "Dopo aver ascoltato gli altri, è cambiato qualcosa nella vostra interpretazione? Quale domanda resta aperta e quale idea portereste via da questa visione?"
    )
)

@Composable
fun WatchTogetherHub(
    sessions: List<WatchTogetherSessionRecord>,
    films: List<FilmEntry>,
    onRefresh: () -> Unit,
    onResolveRuntime: (String, (Int, String) -> Unit, (String) -> Unit) -> Unit,
    onCreate: (String, Int?, String, Int, Int, (String) -> Unit, (String) -> Unit) -> Unit,
    onEnter: (WatchTogetherSessionRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreate by remember { mutableStateOf(false) }
    var filmTitle by remember { mutableStateOf("") }
    var filmYear by remember { mutableStateOf("") }
    var synopsis by remember { mutableStateOf("") }
    var runtimeText by remember { mutableStateOf("") }
    var breakText by remember { mutableStateOf("10") }
    var runtimeBusy by remember { mutableStateOf(false) }
    var createBusy by remember { mutableStateOf(false) }
    var runtimeInfo by remember { mutableStateOf("") }
    var dialogError by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            delay(25_000)
            onRefresh()
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { if (!createBusy) showCreate = false },
            containerColor = AlfredPalette.Charcoal,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("NUOVA SESSIONE", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                    Text("Crea un Watch Together", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
                    Text("Scegli il film: Alfred calcolerà il punto della pausa e guiderà il confronto finale.",
                        color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                }
            },
            text = {
                Column(
                    Modifier.fillMaxWidth().height(510.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (films.isNotEmpty()) {
                        Text("SCEGLI DALL'ARCHIVIO", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                        films.take(8).forEach { film ->
                            TextButton(
                                onClick = {
                                    filmTitle = film.title
                                    filmYear = film.year.filter(Char::isDigit).take(4)
                                    synopsis = film.synopsis.take(1200)
                                    runtimeInfo = "Titolo caricato dall'Archivio. Verifica la durata."
                                }
                            ) {
                                Text("${film.title}${if (film.year.isNotBlank()) " · ${film.year}" else ""}",
                                    color = AlfredPalette.Ivory)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = filmTitle,
                        onValueChange = { filmTitle = it.take(150); runtimeText = ""; runtimeInfo = "" },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Titolo del film") },
                        colors = watchFieldColors()
                    )
                    OutlinedTextField(
                        value = filmYear,
                        onValueChange = { filmYear = it.filter(Char::isDigit).take(4) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Anno (facoltativo)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = watchFieldColors()
                    )
                    OutlinedTextField(
                        value = synopsis,
                        onValueChange = { synopsis = it.take(1200) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        label = { Text("Sinossi per Alfred (facoltativa)") },
                        colors = watchFieldColors()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = runtimeText,
                            onValueChange = { runtimeText = it.filter(Char::isDigit).take(3) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("Durata in minuti") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = watchFieldColors()
                        )
                        Button(
                            enabled = filmTitle.isNotBlank() && !runtimeBusy && !createBusy,
                            onClick = {
                                runtimeBusy = true
                                dialogError = ""
                                runtimeInfo = ""
                                onResolveRuntime(
                                    filmTitle,
                                    { minutes, matchedTitle ->
                                        runtimeText = minutes.toString()
                                        runtimeBusy = false
                                        runtimeInfo = "Durata trovata per $matchedTitle: $minutes minuti."
                                    },
                                    { reason ->
                                        runtimeBusy = false
                                        runtimeInfo = "Durata non trovata automaticamente: inseriscila manualmente."
                                        dialogError = reason
                                    }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlfredPalette.Surface,
                                contentColor = AlfredPalette.AntiqueGold
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
                        ) {
                            if (runtimeBusy) CircularProgressIndicator(Modifier.size(17.dp), color = AlfredPalette.AntiqueGold, strokeWidth = 2.dp)
                            else Text("Calcola")
                        }
                    }
                    if (runtimeInfo.isNotBlank()) {
                        Text(runtimeInfo, color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedTextField(
                        value = breakText,
                        onValueChange = { breakText = it.filter(Char::isDigit).take(2) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Pausa centrale (minuti)") },
                        supportingText = { Text("Predefinita: 10 minuti. La pausa viene collocata a metà del film.", color = AlfredPalette.MutedText) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = watchFieldColors()
                    )
                    if (runtimeText.toIntOrNull() != null && runtimeText.toInt() in 20..360) {
                        val half = (runtimeText.toInt() + 1) / 2
                        Text(
                            "Alfred programmerà la pausa dopo circa $half minuti, poi riprenderà la seconda parte.",
                            color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (dialogError.isNotBlank()) watchMessage(dialogError, true)
                }
            },
            confirmButton = {
                Button(
                    enabled = !createBusy && !runtimeBusy && filmTitle.isNotBlank() &&
                        (runtimeText.toIntOrNull() ?: 0) in 20..360 &&
                        (breakText.toIntOrNull() ?: 0) in 5..20,
                    onClick = {
                        createBusy = true
                        dialogError = ""
                        onCreate(
                            filmTitle.trim(),
                            filmYear.toIntOrNull(),
                            synopsis.trim(),
                            runtimeText.toInt(),
                            breakText.toInt(),
                            { showCreate = false; createBusy = false; filmTitle = ""; filmYear = ""; synopsis = ""; runtimeText = ""; breakText = "10" },
                            { dialogError = it; createBusy = false }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlfredPalette.AntiqueGold, contentColor = AlfredPalette.Charcoal)
                ) {
                    if (createBusy) CircularProgressIndicator(Modifier.size(18.dp), color = AlfredPalette.Charcoal, strokeWidth = 2.dp)
                    else Text("Crea stanza")
                }
            },
            dismissButton = {
                TextButton(enabled = !createBusy, onClick = { showCreate = false }) {
                    Text("Annulla", color = AlfredPalette.MutedText)
                }
            }
        )
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("WATCH TOGETHER", color = AlfredPalette.AntiqueGold,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp))
                Text("Guardiamo e discutiamo insieme", color = AlfredPalette.Ivory,
                    style = MaterialTheme.typography.titleLarge)
                Text("Una stanza condivisa, una pausa centrale e una conversazione guidata da Alfred.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Aggiorna stanze", tint = AlfredPalette.AntiqueGold)
            }
        }
        Button(
            onClick = { showCreate = true; dialogError = ""; runtimeInfo = "" },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = AlfredPalette.AntiqueGold, contentColor = AlfredPalette.Charcoal)
        ) {
            Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Crea una sessione Watch Together")
        }
        if (sessions.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                border = BorderStroke(1.dp, AlfredPalette.Divider),
                shape = RoundedCornerShape(13.dp)
            ) {
                Text(
                    "Non ci sono sessioni aperte. Creane una, scegli il film e gli altri membri possono trovarla nell'elenco delle sessioni aperte.",
                    modifier = Modifier.fillMaxWidth().padding(13.dp),
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            sessions.forEach { session ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                    border = BorderStroke(1.dp, if (session.status == "started") AlfredPalette.AntiqueGold.copy(alpha = 0.55f) else AlfredPalette.Divider),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (session.status == "started") "IN CORSO" else "IN ATTESA",
                                color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall
                            )
                            Spacer(Modifier.weight(1f))
                            Text("${session.participantCount} partecipanti", color = AlfredPalette.MutedText,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Text(session.filmTitle, color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${session.filmYear?.toString()?.let { "$it · " }.orEmpty()}${session.runtimeMinutes} min · pausa ${session.breakMinutes} min",
                            color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                        )
                        Text("Organizza @${session.hostUsername}", color = AlfredPalette.MutedText,
                            style = MaterialTheme.typography.labelSmall)
                        Button(
                            onClick = { onEnter(session) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlfredPalette.Charcoal,
                                contentColor = AlfredPalette.AntiqueGold
                            )
                        ) {
                            Text(if (session.joinedByMe) "Apri stanza" else "Partecipa")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WatchTogetherRoomScreen(
    session: WatchTogetherSessionRecord,
    messages: List<WatchTogetherMessageRecord>,
    currentUserId: String,
    modelReady: Boolean,
    errorMessage: String,
    infoMessage: String,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onStart: () -> Unit,
    onSendMessage: (String) -> Unit,
    onAdvanceWithAlfred: (Int, String, String, String, String, (String?) -> Unit) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    var messageText by remember(session.id) { mutableStateOf("") }
    var moderatorBusy by remember(session.id) { mutableStateOf(false) }
    var localError by remember(session.id) { mutableStateOf("") }
    var localInfo by remember(session.id) { mutableStateOf("") }
    var clockTick by remember(session.id) { mutableLongStateOf(0L) }

    LaunchedEffect(session.id, session.status) {
        while (session.status != "completed") {
            delay(20_000)
            clockTick++
            onRefresh()
        }
    }

    val isHost = session.hostId == currentUserId
    val phase = watchDiscussionPhases[session.discussionStage.coerceIn(0, 4)]
    val timeline = remember(session.id, session.startedAt, session.runtimeMinutes, session.breakMinutes, clockTick) {
        watchTimeline(session)
    }
    val currentStageMessages = messages.filter { it.stage == session.discussionStage }
    val alfredPrompt = currentStageMessages.lastOrNull { it.authorType == "alfred" }?.body ?: phase.starter
    val participantsInStage = currentStageMessages.count { it.authorType == "participant" }

    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Torna alla Community", tint = AlfredPalette.Ivory)
            }
            Column(Modifier.weight(1f)) {
                Text("WATCH TOGETHER", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                Text(session.filmTitle, color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
                Text("${session.runtimeMinutes} minuti · pausa ${session.breakMinutes} minuti · ${session.participantCount} partecipanti",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Aggiorna", tint = AlfredPalette.AntiqueGold)
            }
        }

        if (errorMessage.isNotBlank()) watchMessage(errorMessage, true)
        if (infoMessage.isNotBlank()) watchMessage(infoMessage, false)

        if (session.status == "completed") {
            watchPanel("SESSIONE CONCLUSA", "La visione e il confronto sono terminati. Potete rileggere gli interventi della serata.",
                AlfredPalette.AntiqueGold)
            Text("CONVERSAZIONE", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
            messages.forEach { item ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.authorType == "alfred") AlfredPalette.SurfaceRaised else AlfredPalette.Surface
                    ),
                    border = BorderStroke(1.dp, if (item.authorType == "alfred") AlfredPalette.AntiqueGold.copy(alpha = 0.4f) else AlfredPalette.Divider),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (item.authorType == "alfred") "ALFRED · MODERATORE" else item.authorName,
                            color = if (item.authorType == "alfred") AlfredPalette.AntiqueGold else AlfredPalette.Ivory,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(item.body, color = AlfredPalette.Ivory, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        } else if (session.status == "waiting") {
            watchPanel("STANZA APERTA", "Organizza: @${session.hostUsername}. Quando tutti sono pronti, l'organizzatore avvia il timer condiviso. La riproduzione del film avviene sulla piattaforma scelta dai partecipanti.",
                AlfredPalette.AntiqueGold)
            if (isHost) {
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AlfredPalette.AntiqueGold, contentColor = AlfredPalette.Charcoal)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Inizia la visione")
                }
            } else {
                Text("In attesa che l'organizzatore inizi la visione…", color = AlfredPalette.MutedText)
            }
        } else if (timeline.part == WatchTimelinePart.DISCUSSION) {
            watchPanel(
                "LA VISIONE È TERMINATA",
                "È il momento del confronto. Alfred propone un percorso in cinque passaggi: prima le impressioni, poi il linguaggio, i personaggi, i temi e infine una rilettura comune.",
                AlfredPalette.AntiqueGold
            )
            Card(
                colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                border = BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("FASE ${session.discussionStage + 1} DI 5", color = AlfredPalette.AntiqueGold,
                        style = MaterialTheme.typography.labelSmall)
                    Text(phase.title, color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
                    Text(phase.goal, color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                    Text(alfredPrompt, color = AlfredPalette.Ivory, style = MaterialTheme.typography.bodyMedium)
                    if (isHost && session.discussionStage < 4) {
                        Text("$participantsInStage interventi in questa fase", color = AlfredPalette.MutedText,
                            style = MaterialTheme.typography.labelSmall)
                        Button(
                            enabled = !moderatorBusy,
                            onClick = {
                                moderatorBusy = true
                                localError = ""
                                localInfo = if (modelReady) "Alfred sta preparando uno spunto con il modello locale…" else "Alfred userà lo spunto guidato."
                                val recent = messages
                                    .filter { it.authorType == "participant" }
                                    .takeLast(12)
                                    .joinToString("\n") { "${it.authorName}: ${it.body}" }
                                onAdvanceWithAlfred(
                                    session.discussionStage + 1,
                                    watchDiscussionPhases[session.discussionStage + 1].title,
                                    watchDiscussionPhases[session.discussionStage + 1].goal,
                                    recent,
                                    watchDiscussionPhases[session.discussionStage + 1].starter
                                ) { result ->
                                    moderatorBusy = false
                                    if (result != null) localError = result else localInfo = "Nuova fase aperta da Alfred."
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = AlfredPalette.AntiqueGold, contentColor = AlfredPalette.Charcoal)
                        ) {
                            if (moderatorBusy) CircularProgressIndicator(Modifier.size(18.dp), color = AlfredPalette.Charcoal, strokeWidth = 2.dp)
                            else Text("Prossimo spunto di Alfred")
                        }
                    } else if (isHost) {
                        Button(
                            onClick = onFinish,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = AlfredPalette.AntiqueGold, contentColor = AlfredPalette.Charcoal)
                        ) { Text("Concludi il confronto") }
                    }
                    if (!isHost) {
                        Text("L'organizzatore apre la fase successiva dopo il confronto. Tutti possono intervenire qui sotto.",
                            color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall)
                    }
                    if (localInfo.isNotBlank()) Text(localInfo, color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                    if (localError.isNotBlank()) watchMessage(localError, true)
                }
            }
            Text("CONVERSAZIONE", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
            messages.forEach { item ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.authorType == "alfred") AlfredPalette.SurfaceRaised else AlfredPalette.Surface
                    ),
                    border = BorderStroke(1.dp, if (item.authorType == "alfred") AlfredPalette.AntiqueGold.copy(alpha = 0.4f) else AlfredPalette.Divider),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (item.authorType == "alfred") "ALFRED · MODERATORE" else item.authorName,
                            color = if (item.authorType == "alfred") AlfredPalette.AntiqueGold else AlfredPalette.Ivory,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(item.body, color = AlfredPalette.Ivory, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it.take(2400) },
                    modifier = Modifier.weight(1f),
                    minLines = 2,
                    maxLines = 5,
                    placeholder = { Text("Condividi la tua lettura…") },
                    colors = watchFieldColors()
                )
                IconButton(
                    enabled = messageText.isNotBlank(),
                    onClick = { val text = messageText.trim(); messageText = ""; onSendMessage(text) }
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Invia intervento", tint = AlfredPalette.AntiqueGold)
                }
            }
        } else {
            val text = when (timeline.part) {
                WatchTimelinePart.FIRST_HALF -> "Prima parte del film"
                WatchTimelinePart.BREAK -> "Pausa di ${session.breakMinutes} minuti"
                WatchTimelinePart.SECOND_HALF -> "Seconda parte del film"
                WatchTimelinePart.DISCUSSION -> "Confronto"
            }
            watchPanel(
                text.uppercase(),
                when (timeline.part) {
                    WatchTimelinePart.FIRST_HALF ->
                        "Il timer è partito. La pausa è prevista alle ${timeline.milestoneTime}. La prima parte dura circa ${timeline.halfMinutes} minuti."
                    WatchTimelinePart.BREAK ->
                        "È il momento della pausa centrale. Riprendete alle ${timeline.milestoneTime}; Alfred riaprirà il confronto al termine del film."
                    WatchTimelinePart.SECOND_HALF ->
                        "La pausa è terminata. Riprendete la visione: al termine dei ${session.runtimeMinutes} minuti complessivi, più la pausa, si aprirà la sala di discussione."
                    else -> ""
                },
                AlfredPalette.AntiqueGold
            )
            Card(colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                border = BorderStroke(1.dp, AlfredPalette.Divider), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("OROLOGIO CONDIVISO", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                    Text(timeline.milestoneTime, color = AlfredPalette.Ivory, style = MaterialTheme.typography.headlineMedium)
                    Text("La visione viene riprodotta da ciascun partecipante sulla propria piattaforma. Alfred sincronizza il punto della pausa e l'apertura del dibattito, non trasmette il film.",
                        color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (session.status != "waiting" && timeline.part != WatchTimelinePart.DISCUSSION && session.status != "completed") {
            Text("Quando tutti hanno finito, Alfred apre automaticamente il percorso di confronto su questa stessa stanza.",
                color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private enum class WatchTimelinePart { FIRST_HALF, BREAK, SECOND_HALF, DISCUSSION }

private data class WatchTimeline(
    val part: WatchTimelinePart,
    val halfMinutes: Int,
    val milestoneTime: String
)

private fun watchTimeline(session: WatchTogetherSessionRecord): WatchTimeline {
    val started = session.startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
        ?: return WatchTimeline(WatchTimelinePart.FIRST_HALF, (session.runtimeMinutes + 1) / 2, "—")
    val zone = ZoneId.systemDefault()
    val half = (session.runtimeMinutes + 1) / 2
    val breakAt = started.plusSeconds(half * 60L)
    val breakEnds = breakAt.plusSeconds(session.breakMinutes * 60L)
    val filmEnds = breakEnds.plusSeconds((session.runtimeMinutes - half) * 60L)
    val now = Instant.now()
    val formatter = DateTimeFormatter.ofPattern("HH:mm").withZone(zone)
    val part = when {
        now.isBefore(breakAt) -> WatchTimelinePart.FIRST_HALF
        now.isBefore(breakEnds) -> WatchTimelinePart.BREAK
        now.isBefore(filmEnds) -> WatchTimelinePart.SECOND_HALF
        else -> WatchTimelinePart.DISCUSSION
    }
    val milestone = when (part) {
        WatchTimelinePart.FIRST_HALF -> formatter.format(breakAt)
        WatchTimelinePart.BREAK -> formatter.format(breakEnds)
        WatchTimelinePart.SECOND_HALF -> formatter.format(filmEnds)
        WatchTimelinePart.DISCUSSION -> formatter.format(filmEnds)
    }
    return WatchTimeline(part, half, milestone)
}

@Composable
private fun watchPanel(title: String, body: String, accent: androidx.compose.ui.graphics.Color) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = accent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(body, color = AlfredPalette.Ivory, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun watchMessage(message: String, isError: Boolean) {
    Surface(
        color = AlfredPalette.Surface,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (isError) AlfredPalette.MutedText else AlfredPalette.AntiqueGold.copy(alpha = 0.4f))
    ) {
        Text(message, modifier = Modifier.fillMaxWidth().padding(9.dp),
            color = if (isError) AlfredPalette.Ivory else AlfredPalette.AntiqueGold,
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun watchFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AlfredPalette.Ivory,
    unfocusedTextColor = AlfredPalette.Ivory,
    focusedBorderColor = AlfredPalette.AntiqueGold,
    unfocusedBorderColor = AlfredPalette.Divider,
    focusedLabelColor = AlfredPalette.AntiqueGold,
    unfocusedLabelColor = AlfredPalette.MutedText,
    cursorColor = AlfredPalette.AntiqueGold
)
