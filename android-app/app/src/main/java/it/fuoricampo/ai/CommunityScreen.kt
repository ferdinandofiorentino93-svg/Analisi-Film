package it.fuoricampo.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fuoricampo.ai.community.data.CommunityBackend
import it.fuoricampo.ai.community.data.CommunityDiscussionRecord
import it.fuoricampo.ai.community.data.CommunityInterestRecord
import it.fuoricampo.ai.community.data.CommunityNotificationPreferenceRecord
import it.fuoricampo.ai.community.data.CommunityNotificationRecord
import it.fuoricampo.ai.community.data.CommunityProfileRecord
import it.fuoricampo.ai.community.data.CommunityUserSession
import it.fuoricampo.ai.community.data.WatchTogetherMessageRecord
import it.fuoricampo.ai.community.data.WatchTogetherSessionRecord
import it.fuoricampo.ai.community.data.DiscussionRoomMessageRecord
import it.fuoricampo.ai.community.data.DiscussionRoomRecord
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class CommunityInterestOption(
    val type: String,
    val key: String,
    val label: String
)

private val communityInterestOptions = listOf(
    CommunityInterestOption("genre", "drama", "Drammatico"),
    CommunityInterestOption("genre", "comedy", "Commedia"),
    CommunityInterestOption("genre", "thriller", "Thriller"),
    CommunityInterestOption("genre", "horror", "Horror"),
    CommunityInterestOption("genre", "science_fiction", "Fantascienza"),
    CommunityInterestOption("genre", "animation", "Animazione"),
    CommunityInterestOption("genre", "fantasy", "Fantasy"),
    CommunityInterestOption("genre", "western", "Western"),
    CommunityInterestOption("cinematography", "italian", "Cinema italiano"),
    CommunityInterestOption("cinematography", "american", "Cinema americano"),
    CommunityInterestOption("cinematography", "japanese", "Cinema giapponese"),
    CommunityInterestOption("cinematography", "korean", "Cinema coreano"),
    CommunityInterestOption("cinematography", "french", "Cinema francese"),
    CommunityInterestOption("period", "silent", "Cinema muto"),
    CommunityInterestOption("period", "classic", "Cinema classico"),
    CommunityInterestOption("period", "modern", "Cinema moderno"),
    CommunityInterestOption("period", "contemporary", "Cinema contemporaneo"),
    CommunityInterestOption("movement", "neorealism", "Neorealismo"),
    CommunityInterestOption("movement", "nouvelle_vague", "Nouvelle Vague"),
    CommunityInterestOption("movement", "expressionism", "Espressionismo"),
    CommunityInterestOption("director", "alfred_hitchcock", "Alfred Hitchcock"),
    CommunityInterestOption("director", "akira_kurosawa", "Akira Kurosawa"),
    CommunityInterestOption("director", "ingmar_bergman", "Ingmar Bergman"),
    CommunityInterestOption("director", "federico_fellini", "Federico Fellini")
)

private data class CommunityTopicOption(val key: String, val label: String)

private val communityTopics = listOf(
    CommunityTopicOption("cinema", "Cinema"),
    CommunityTopicOption("drama", "Drammatico"),
    CommunityTopicOption("comedy", "Commedia"),
    CommunityTopicOption("thriller", "Thriller"),
    CommunityTopicOption("horror", "Horror"),
    CommunityTopicOption("science_fiction", "Fantascienza"),
    CommunityTopicOption("italian", "Cinema italiano"),
    CommunityTopicOption("japanese", "Cinema giapponese"),
    CommunityTopicOption("korean", "Cinema coreano"),
    CommunityTopicOption("regia", "Regia"),
    CommunityTopicOption("fotografia", "Fotografia"),
    CommunityTopicOption("storia_cinema", "Storia del cinema")
)

private val communityNotificationLabels = mapOf(
    "account_security" to "Account e sicurezza",
    "replies_and_interactions" to "Risposte e interazioni",
    "invitations_and_activities" to "Inviti e attività",
    "scheduled_events" to "Eventi in programma",
    "alfred_updates" to "Aggiornamenti Alfred"
)

@Composable
fun CommunityScreen(
    onBack: () -> Unit,
    films: List<FilmEntry>,
    modelReady: Boolean,
    onGenerateAlfredPrompt: (
        String, String, String, String, String, String,
        (String) -> Unit, (String) -> Unit
    ) -> Unit,
    onGenerateDiscussionPrompt: (
        DiscussionModeratorRequest,
        (String) -> Unit,
        (String) -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var session by remember { mutableStateOf<CommunityUserSession?>(null) }
    var profile by remember { mutableStateOf<CommunityProfileRecord?>(null) }
    var interests by remember { mutableStateOf<List<CommunityInterestRecord>>(emptyList()) }
    var feed by remember { mutableStateOf<List<CommunityDiscussionRecord>>(emptyList()) }
    var notifications by remember { mutableStateOf<List<CommunityNotificationRecord>>(emptyList()) }
    var notificationPreferences by remember { mutableStateOf<List<CommunityNotificationPreferenceRecord>>(emptyList()) }
    var watchSessions by remember { mutableStateOf<List<WatchTogetherSessionRecord>>(emptyList()) }
    var activeWatchSession by remember { mutableStateOf<WatchTogetherSessionRecord?>(null) }
    var watchMessages by remember { mutableStateOf<List<WatchTogetherMessageRecord>>(emptyList()) }
    var discussionRooms by remember { mutableStateOf<List<DiscussionRoomRecord>>(emptyList()) }
    var activeDiscussionRoom by remember { mutableStateOf<DiscussionRoomRecord?>(null) }
    var discussionRoomMessages by remember { mutableStateOf<List<DiscussionRoomMessageRecord>>(emptyList()) }

    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var infoMessage by remember { mutableStateOf("") }
    var authMode by remember { mutableStateOf("login") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var profileEditor by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var newPost by remember { mutableStateOf("") }
    var selectedTopic by remember { mutableStateOf("cinema") }

    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf("community") }
    var selectedInterestKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    suspend fun loadCommunity() {
        val activeSession = CommunityBackend.currentSession() ?: return
        session = activeSession
        profile = CommunityBackend.getMyProfile()
        interests = CommunityBackend.getMyInterests()
        selectedInterestKeys = interests.map { "${it.type}:${it.key}" }.toSet()
        profile?.let {
            displayName = it.displayName
            username = it.username
            bio = it.bio
            visibility = it.visibility
        }
        profileEditor = profile == null
        CommunityBackend.ensureDefaultNotificationPreferences()
        notificationPreferences = CommunityBackend.getNotificationPreferences()
        notifications = CommunityBackend.getNotifications()
        feed = CommunityBackend.getFeed()
        watchSessions = CommunityBackend.getWatchSessions()
        discussionRooms = CommunityBackend.getDiscussionRooms()
    }

    suspend fun refreshWatchRoom(sessionId: String) {
        activeWatchSession = CommunityBackend.getWatchSession(sessionId)
        watchMessages = CommunityBackend.getWatchMessages(sessionId)
        watchSessions = CommunityBackend.getWatchSessions()
    }

    suspend fun refreshDiscussionRoom(roomId: String) {
        activeDiscussionRoom = CommunityBackend.getDiscussionRoom(roomId)
        discussionRoomMessages = CommunityBackend.getDiscussionRoomMessages(roomId)
        discussionRooms = CommunityBackend.getDiscussionRooms()
    }

    fun perform(block: suspend () -> Unit) {
        scope.launch {
            busy = true
            errorMessage = ""
            infoMessage = ""
            try {
                block()
            } catch (failure: Throwable) {
                errorMessage = failure.message ?: "Operazione non riuscita. Controlla la connessione e riprova."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loading = true
        try {
            CommunityBackend.initialize(context)
            session = CommunityBackend.currentSession()
            if (session != null) {
                loadCommunity()
            }
        } catch (failure: Throwable) {
            errorMessage = failure.message ?: "Non riesco a collegarmi alla Community."
        } finally {
            loading = false
        }
    }

    if (showNotifications && session != null) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            title = { Text("Centro notifiche", color = AlfredPalette.Ivory) },
            text = {
                Column(
                    Modifier.fillMaxWidth().height(440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Preferenze in-app", color = AlfredPalette.AntiqueGold, fontWeight = FontWeight.SemiBold)
                    notificationPreferences.forEach { preference ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                communityNotificationLabels[preference.category] ?: preference.category,
                                modifier = Modifier.weight(1f),
                                color = AlfredPalette.Ivory,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Switch(
                                checked = preference.enabled,
                                onCheckedChange = { enabled ->
                                    perform {
                                        CommunityBackend.saveNotificationPreference(preference.category, enabled)
                                        notificationPreferences = CommunityBackend.getNotificationPreferences()
                                    }
                                }
                            )
                        }
                    }
                    Text("Attività recenti", color = AlfredPalette.AntiqueGold, fontWeight = FontWeight.SemiBold)
                    if (notifications.isEmpty()) {
                        Text(
                            "Non ci sono ancora notifiche. Le vedrai qui quando ci saranno risposte, inviti o attività a cui partecipi.",
                            color = AlfredPalette.MutedText,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        notifications.forEach { notification ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                                border = BorderStroke(1.dp, AlfredPalette.Divider)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                    Text(notification.title, color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                                    if (notification.body.isNotBlank()) {
                                        Text(notification.body, color = AlfredPalette.MutedText)
                                    }
                                    if (notification.readAt == null) {
                                        TextButton(onClick = {
                                            perform {
                                                CommunityBackend.markNotificationRead(notification.id)
                                                notifications = CommunityBackend.getNotifications()
                                            }
                                        }) {
                                            Text("Segna come letta", color = AlfredPalette.AntiqueGold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotifications = false }) {
                    Text("Chiudi", color = AlfredPalette.AntiqueGold)
                }
            },
            containerColor = AlfredPalette.Charcoal
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Indietro", tint = AlfredPalette.Ivory)
            }
            Column(Modifier.weight(1f)) {
                Text("ALFRED · INSIEME", color = AlfredPalette.AntiqueGold,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp))
                Text("Community", color = AlfredPalette.Ivory, style = MaterialTheme.typography.headlineSmall)
            }
            Icon(Icons.Default.Groups, contentDescription = null, tint = AlfredPalette.AntiqueGold,
                modifier = Modifier.size(26.dp))
        }

        if (loading) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = AlfredPalette.AntiqueGold)
                Spacer(Modifier.height(12.dp))
                Text("Connessione alla Community…", color = AlfredPalette.MutedText)
            }
        } else if (session == null) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Il cinema è più bello quando se ne parla.", color = AlfredPalette.Ivory,
                    style = MaterialTheme.typography.titleLarge)
                Text(
                    "Accedi per partecipare alle discussioni. Alfred personale, Archivio e Taccuino continuano a funzionare anche senza account.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodyMedium
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                    border = BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = authMode == "login",
                                onClick = { authMode = "login"; errorMessage = ""; infoMessage = "" },
                                label = { Text("Accedi") },
                                colors = communityChipColors()
                            )
                            FilterChip(
                                selected = authMode == "register",
                                onClick = { authMode = "register"; errorMessage = ""; infoMessage = "" },
                                label = { Text("Crea account") },
                                colors = communityChipColors()
                            )
                        }
                        OutlinedTextField(
                            value = email, onValueChange = { email = it.trim().take(254) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            label = { Text("Email") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            colors = communityFieldColors()
                        )
                        OutlinedTextField(
                            value = password, onValueChange = { password = it.take(128) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = communityFieldColors()
                        )
                        Button(
                            onClick = {
                                if (email.isBlank() || password.length < 8) {
                                    errorMessage = "Inserisci un indirizzo email valido e una password di almeno 8 caratteri."
                                } else perform {
                                    if (authMode == "register") {
                                        CommunityBackend.register(email, password)
                                        infoMessage = "Richiesta di registrazione inviata. Controlla la casella email e completa la verifica prima di accedere."
                                    } else {
                                        val signedIn = CommunityBackend.signIn(email, password)
                                        session = signedIn
                                        loadCommunity()
                                    }
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlfredPalette.AntiqueGold,
                                contentColor = AlfredPalette.Charcoal
                            )
                        ) {
                            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = AlfredPalette.Charcoal, strokeWidth = 2.dp)
                            else Text(if (authMode == "register") "Crea il mio account" else "Entra nella Community")
                        }
                        if (authMode == "register") {
                            TextButton(
                                enabled = !busy && email.isNotBlank(),
                                onClick = {
                                    perform {
                                        CommunityBackend.resendVerification(email)
                                        infoMessage = "Se l'indirizzo è autorizzato dal servizio email, riceverai un nuovo messaggio di verifica."
                                    }
                                }
                            ) { Text("Invia di nuovo l'email di verifica", color = AlfredPalette.AntiqueGold) }
                        } else {
                            Text(
                                "Il recupero password sarà attivato insieme al collegamento sicuro che riporta nell’app. Per ora usa l’indirizzo email con cui hai creato l’account.",
                                color = AlfredPalette.MutedText,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                if (errorMessage.isNotBlank()) communityMessage(errorMessage, isError = true)
                if (infoMessage.isNotBlank()) communityMessage(infoMessage, isError = false)
                Text(
                    "La verifica email protegge l'identità degli account. Non vengono sincronizzati automaticamente film, voti o appunti del tuo Archivio.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall
                )
            }
        } else if (profile == null || profileEditor) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Text(if (profile == null) "Crea il tuo profilo" else "Modifica il profilo",
                    color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
                Text("Scegli come apparire nella Community. Le preferenze cinematografiche restano private.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = displayName, onValueChange = { displayName = it.take(50) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Nome visualizzato") }, colors = communityFieldColors()
                )
                OutlinedTextField(
                    value = username, onValueChange = {
                        username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(24)
                    },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Nome utente univoco") },
                    supportingText = { Text("3–24 caratteri: lettere, numeri e underscore.", color = AlfredPalette.MutedText) },
                    colors = communityFieldColors()
                )
                OutlinedTextField(
                    value = bio, onValueChange = { bio = it.take(180) },
                    modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4,
                    label = { Text("Presentazione (facoltativa)") }, colors = communityFieldColors()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Profilo visibile a tutti", color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (visibility == "public") "Anche chi non ha un account può vedere il profilo."
                            else "Visibile soltanto agli utenti autenticati della Community.",
                            color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = visibility == "public", onCheckedChange = {
                        visibility = if (it) "public" else "community"
                    })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Interests, contentDescription = null, tint = AlfredPalette.AntiqueGold)
                    Spacer(Modifier.width(8.dp))
                    Text("Interessi cinematografici", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleMedium)
                }
                Text("Seleziona ciò che vorresti trovare nella bacheca. Puoi cambiare queste scelte quando vuoi.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                communityInterestOptions.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { option ->
                            FilterChip(
                                selected = "${option.type}:${option.key}" in selectedInterestKeys,
                                onClick = {
                                    val key = "${option.type}:${option.key}"
                                    selectedInterestKeys = if (key in selectedInterestKeys) selectedInterestKeys - key
                                    else selectedInterestKeys + key
                                },
                                label = { Text(option.label) },
                                colors = communityChipColors(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Button(
                    onClick = {
                        if (displayName.isBlank() || username.length < 3) {
                            errorMessage = "Completa almeno nome visualizzato e nome utente."
                        } else perform {
                            CommunityBackend.saveMyProfile(username, displayName, bio, visibility)
                            val chosen = communityInterestOptions
                                .filter { "${it.type}:${it.key}" in selectedInterestKeys }
                                .map { CommunityInterestRecord(it.type, it.key, 1) }
                            CommunityBackend.replaceMyInterests(chosen)
                            profile = CommunityBackend.getMyProfile()
                            interests = CommunityBackend.getMyInterests()
                            CommunityBackend.ensureDefaultNotificationPreferences()
                            notificationPreferences = CommunityBackend.getNotificationPreferences()
                            profileEditor = false
                            infoMessage = "Profilo Community salvato."
                            feed = CommunityBackend.getFeed()
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlfredPalette.AntiqueGold, contentColor = AlfredPalette.Charcoal
                    )
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = AlfredPalette.Charcoal, strokeWidth = 2.dp)
                    else Text("Salva profilo e interessi")
                }
                if (profile != null) {
                    TextButton(onClick = { profileEditor = false }) {
                        Text("Annulla", color = AlfredPalette.MutedText)
                    }
                }
                if (errorMessage.isNotBlank()) communityMessage(errorMessage, true)
                if (infoMessage.isNotBlank()) communityMessage(infoMessage, false)
            }
        } else if (activeWatchSession != null) {
            val room = activeWatchSession!!
            WatchTogetherRoomScreen(
                session = room,
                messages = watchMessages,
                currentUserId = session?.userId.orEmpty(),
                modelReady = modelReady,
                errorMessage = errorMessage,
                infoMessage = infoMessage,
                onBack = { activeWatchSession = null; watchMessages = emptyList() },
                onRefresh = {
                    scope.launch {
                        runCatching { refreshWatchRoom(room.id) }
                            .onFailure { errorMessage = it.message ?: "Impossibile aggiornare la stanza." }
                    }
                },
                onStart = {
                    perform {
                        CommunityBackend.startWatchSession(room.id)
                        refreshWatchRoom(room.id)
                        infoMessage = "Visione avviata. Il timer condiviso è partito."
                    }
                },
                onSendMessage = { message ->
                    perform {
                        CommunityBackend.sendWatchMessage(room.id, message, room.discussionStage)
                        watchMessages = CommunityBackend.getWatchMessages(room.id)
                    }
                },
                onAdvanceWithAlfred = { nextStage, phaseTitle, phaseGoal, recent, fallback, onCompleted ->
                    onGenerateAlfredPrompt(
                        room.filmTitle,
                        room.filmYear?.toString().orEmpty(),
                        room.synopsis,
                        phaseTitle,
                        phaseGoal,
                        recent,
                        { generated ->
                            scope.launch {
                                try {
                                    CommunityBackend.sendWatchMessage(room.id, generated, nextStage, fromAlfred = true)
                                    CommunityBackend.advanceWatchDiscussion(room.id, nextStage)
                                    refreshWatchRoom(room.id)
                                    onCompleted(null)
                                } catch (failure: Throwable) {
                                    onCompleted(failure.message ?: "Non è stato possibile aprire la fase successiva.")
                                }
                            }
                        },
                        { reason ->
                            scope.launch {
                                try {
                                    CommunityBackend.sendWatchMessage(room.id, fallback, nextStage, fromAlfred = true)
                                    CommunityBackend.advanceWatchDiscussion(room.id, nextStage)
                                    refreshWatchRoom(room.id)
                                    onCompleted("Il modello locale non ha prodotto uno spunto: Alfred ha usato la traccia guidata della fase. $reason")
                                } catch (failure: Throwable) {
                                    onCompleted(failure.message ?: reason)
                                }
                            }
                        }
                    )
                },
                onFinish = {
                    perform {
                        CommunityBackend.finishWatchSession(room.id)
                        refreshWatchRoom(room.id)
                        infoMessage = "Confronto concluso. La discussione resta consultabile nella stanza."
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (activeDiscussionRoom != null) {
            val room = activeDiscussionRoom!!
            DiscussionRoomScreen(
                room = room,
                messages = discussionRoomMessages,
                currentUserId = session?.userId.orEmpty(),
                errorMessage = errorMessage,
                infoMessage = infoMessage,
                onBack = {
                    activeDiscussionRoom = null
                    discussionRoomMessages = emptyList()
                    errorMessage = ""
                    infoMessage = ""
                },
                onRefresh = {
                    scope.launch {
                        runCatching { refreshDiscussionRoom(room.id) }
                            .onFailure { errorMessage = it.message ?: "Impossibile aggiornare la sala." }
                    }
                },
                onSendMessage = { message ->
                    perform {
                        CommunityBackend.sendDiscussionRoomMessage(room.id, message, room.discussionStage)
                        discussionRoomMessages = CommunityBackend.getDiscussionRoomMessages(room.id)
                    }
                },
                onAdvanceWithAlfred = { request, onCompleted ->
                    onGenerateDiscussionPrompt(
                        request,
                        { generated ->
                            scope.launch {
                                try {
                                    val nextStage = room.discussionStage + 1
                                    CommunityBackend.sendDiscussionRoomMessage(room.id, generated, nextStage, fromAlfred = true)
                                    CommunityBackend.advanceDiscussionRoom(room.id, nextStage)
                                    refreshDiscussionRoom(room.id)
                                    onCompleted(null)
                                } catch (failure: Throwable) {
                                    onCompleted(failure.message ?: "Non è stato possibile aprire la fase successiva.")
                                }
                            }
                        },
                        { reason ->
                            scope.launch {
                                try {
                                    val nextStage = room.discussionStage + 1
                                    CommunityBackend.sendDiscussionRoomMessage(room.id, request.fallback, nextStage, fromAlfred = true)
                                    CommunityBackend.advanceDiscussionRoom(room.id, nextStage)
                                    refreshDiscussionRoom(room.id)
                                    infoMessage = "Alfred ha utilizzato la traccia guidata perché il modello locale non ha prodotto uno spunto. $reason"
                                    onCompleted(null)
                                } catch (failure: Throwable) {
                                    onCompleted(failure.message ?: reason)
                                }
                            }
                        }
                    )
                },
                onFinish = {
                    perform {
                        CommunityBackend.finishDiscussionRoom(room.id)
                        refreshDiscussionRoom(room.id)
                        infoMessage = "Discussione conclusa. La sala e tutti gli interventi restano consultabili."
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val preferredTopics = interests.map { it.key.replace('_', ' ') }.toSet()
            val personalizedFeed = feed.sortedWith(
                compareByDescending<CommunityDiscussionRecord> { it.topic.lowercase() in preferredTopics }
                    .thenByDescending { it.createdAt }
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Bentornato, ${profile?.displayName ?: "cinefilo"}",
                                color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
                            Text("@${profile?.username.orEmpty()} · spazio di confronto cinematografico",
                                color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { showNotifications = true }) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notifiche", tint = AlfredPalette.AntiqueGold)
                        }
                        IconButton(onClick = { profileEditor = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Modifica profilo", tint = AlfredPalette.AntiqueGold)
                        }
                        IconButton(onClick = {
                            perform {
                                CommunityBackend.signOut()
                                session = null
                                profile = null
                                feed = emptyList()
                            }
                        }) {
                            Icon(Icons.Default.Logout, contentDescription = "Esci", tint = AlfredPalette.MutedText)
                        }
                    }
                }
                item {
                    WatchTogetherHub(
                        sessions = watchSessions,
                        films = films,
                        onRefresh = {
                            scope.launch {
                                runCatching { watchSessions = CommunityBackend.getWatchSessions() }
                                    .onFailure { errorMessage = it.message ?: "Impossibile aggiornare le sessioni." }
                            }
                        },
                        onResolveRuntime = { title, onResult, onFailure ->
                            scope.launch {
                                runCatching { CommunityBackend.findFilmRuntime(title) }
                                    .onSuccess { result ->
                                        if (result == null) onFailure("Wikidata non ha trovato una durata verificabile per questo titolo.")
                                        else onResult(result.first, result.second)
                                    }
                                    .onFailure { onFailure(it.message ?: "Ricerca della durata non riuscita.") }
                            }
                        },
                        onCreate = { title, year, synopsis, runtime, breakMinutes, onCreated, onFailure ->
                            scope.launch {
                                try {
                                    val id = CommunityBackend.createWatchSession(title, year, synopsis, runtime, breakMinutes)
                                    watchSessions = CommunityBackend.getWatchSessions()
                                    refreshWatchRoom(id)
                                    onCreated(id)
                                } catch (failure: Throwable) {
                                    onFailure(failure.message ?: "Non è stato possibile creare la stanza.")
                                }
                            }
                        },
                        onEnter = { watch ->
                            scope.launch {
                                try {
                                    if (!watch.joinedByMe) CommunityBackend.joinWatchSession(watch.id)
                                    refreshWatchRoom(watch.id)
                                } catch (failure: Throwable) {
                                    errorMessage = failure.message ?: "Non è stato possibile entrare nella stanza."
                                }
                            }
                        }
                    )
                }
                item {
                    DiscussionRoomHub(
                        rooms = discussionRooms,
                        films = films,
                        onRefresh = {
                            scope.launch {
                                runCatching { discussionRooms = CommunityBackend.getDiscussionRooms() }
                                    .onFailure { errorMessage = it.message ?: "Impossibile aggiornare le sale di discussione." }
                            }
                        },
                        onCreate = { draft, onCreated, onFailure ->
                            scope.launch {
                                try {
                                    val id = CommunityBackend.createDiscussionRoom(
                                        title = draft.title,
                                        year = draft.year,
                                        director = draft.director,
                                        synopsis = draft.synopsis,
                                        posterUrl = draft.posterUrl,
                                        hostAnalysis = draft.hostAnalysis,
                                        openingQuestion = draft.openingQuestion
                                    )
                                    refreshDiscussionRoom(id)
                                    val opening = DiscussionModeratorRequest(
                                        title = draft.title,
                                        year = draft.year?.toString().orEmpty(),
                                        director = draft.director,
                                        synopsis = draft.synopsis,
                                        hostAnalysis = draft.hostAnalysis,
                                        openingQuestion = draft.openingQuestion,
                                        phaseTitle = "Impressioni e pareri generali",
                                        phaseGoal = "Far emergere le reazioni personali e mettere in dialogo i primi punti di vista.",
                                        recent = "Presentazione dell'organizzatore: ${draft.hostAnalysis}\nDomanda iniziale: ${draft.openingQuestion}",
                                        fallback = "Benvenuti nella sala. Partiamo dalle vostre impressioni: che cosa vi è rimasto più impresso del film e quale sensazione prevale dopo la visione? La lettura proposta dall'organizzatore è un punto di partenza: sentitevi liberi di approfondirla, discuterla o proporre una prospettiva diversa."
                                    )
                                    onGenerateDiscussionPrompt(
                                        opening,
                                        { generated ->
                                            scope.launch {
                                                try {
                                                    CommunityBackend.sendDiscussionRoomMessage(id, generated, 0, fromAlfred = true)
                                                    refreshDiscussionRoom(id)
                                                    discussionRooms = CommunityBackend.getDiscussionRooms()
                                                    onCreated(id)
                                                } catch (failure: Throwable) {
                                                    onFailure(failure.message ?: "La sala è stata creata, ma Alfred non è riuscito ad aprire la discussione.")
                                                }
                                            }
                                        },
                                        { reason ->
                                            scope.launch {
                                                try {
                                                    CommunityBackend.sendDiscussionRoomMessage(id, opening.fallback, 0, fromAlfred = true)
                                                    refreshDiscussionRoom(id)
                                                    discussionRooms = CommunityBackend.getDiscussionRooms()
                                                    infoMessage = "La sala è aperta. Alfred ha utilizzato la traccia iniziale guidata perché il modello locale non era disponibile. $reason"
                                                    onCreated(id)
                                                } catch (failure: Throwable) {
                                                    onFailure(failure.message ?: reason)
                                                }
                                            }
                                        }
                                    )
                                } catch (failure: Throwable) {
                                    onFailure(failure.message ?: "Non è stato possibile creare la sala.")
                                }
                            }
                        },
                        onEnter = { discussion ->
                            scope.launch {
                                try {
                                    if (!discussion.joinedByMe) CommunityBackend.joinDiscussionRoom(discussion.id)
                                    refreshDiscussionRoom(discussion.id)
                                    errorMessage = ""
                                    infoMessage = ""
                                } catch (failure: Throwable) {
                                    errorMessage = failure.message ?: "Non è stato possibile entrare nella sala."
                                }
                            }
                        }
                    )
                }
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                        border = BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.45f))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Apri una discussione", color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = newPost, onValueChange = { newPost = it.take(2000) },
                                modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 6,
                                placeholder = { Text("Che cosa ti ha colpito di un film? Quale scena vorresti discutere?") },
                                supportingText = { Text("${newPost.length}/2000", color = AlfredPalette.MutedText) },
                                colors = communityFieldColors()
                            )
                            communityTopics.chunked(3).forEach { rowTopics ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    rowTopics.forEach { topic ->
                                        FilterChip(
                                            selected = selectedTopic == topic.key,
                                            onClick = { selectedTopic = topic.key },
                                            label = { Text(topic.label) },
                                            colors = communityChipColors(),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(3 - rowTopics.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                            Button(
                                onClick = {
                                    if (newPost.isBlank()) errorMessage = "Scrivi qualcosa prima di pubblicare."
                                    else perform {
                                        CommunityBackend.createDiscussion(newPost, selectedTopic)
                                        newPost = ""
                                        feed = CommunityBackend.getFeed()
                                        infoMessage = "Discussione pubblicata."
                                    }
                                },
                                enabled = !busy && newPost.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AlfredPalette.AntiqueGold, contentColor = AlfredPalette.Charcoal
                                )
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(7.dp))
                                Text("Pubblica")
                            }
                        }
                    }
                }
                if (errorMessage.isNotBlank()) item { communityMessage(errorMessage, true) }
                if (infoMessage.isNotBlank()) item { communityMessage(infoMessage, false) }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Bacheca", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            perform { feed = CommunityBackend.getFeed() }
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Aggiorna", tint = AlfredPalette.AntiqueGold)
                        }
                    }
                    if (interests.isNotEmpty()) {
                        Text("In evidenza secondo i tuoi interessi, poi le discussioni più recenti.",
                            color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (personalizedFeed.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                            border = BorderStroke(1.dp, AlfredPalette.Divider)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("La bacheca è ancora vuota", color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Puoi iniziare tu: condividi una riflessione su un film, una scena o un tema cinematografico. Le discussioni pubblicate saranno visibili agli altri membri.",
                                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                } else {
                    items(personalizedFeed, key = { it.id }) { post ->
                        CommunityDiscussionCard(
                            post = post,
                            isMine = post.authorId == session?.userId,
                            onLike = {
                                perform {
                                    CommunityBackend.toggleLike(post.id, post.likedByMe)
                                    feed = CommunityBackend.getFeed()
                                }
                            },
                            onDelete = {
                                perform {
                                    CommunityBackend.deleteDiscussion(post.id)
                                    feed = CommunityBackend.getFeed()
                                }
                            }
                        )
                    }
                }
                item {
                    Text(
                        "Alfred personale resta sul dispositivo: nessun film dell’Archivio, voto o appunto viene condiviso automaticamente.",
                        color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CommunityDiscussionCard(
    post: CommunityDiscussionRecord,
    isMine: Boolean,
    onLike: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
        border = BorderStroke(1.dp, AlfredPalette.Divider),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(post.authorName, color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                    Text("@${post.authorUsername} · ${communityDate(post.createdAt)}",
                        color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall)
                }
                Surface(color = AlfredPalette.AntiqueGold.copy(alpha = 0.13f), shape = RoundedCornerShape(20.dp)) {
                    Text(communityTopicLabel(post.topic), color = AlfredPalette.AntiqueGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall)
                }
            }
            Text(post.body, color = AlfredPalette.Ivory, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onLike) {
                    Icon(
                        if (post.likedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (post.likedByMe) "Rimuovi apprezzamento" else "Mi piace",
                        tint = if (post.likedByMe) AlfredPalette.AntiqueGold else AlfredPalette.MutedText
                    )
                }
                Text(post.likesCount.toString(), color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.weight(1f))
                if (isMine) {
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = AlfredPalette.MutedText,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Elimina", color = AlfredPalette.MutedText)
                    }
                }
            }
        }
    }
}

@Composable
private fun communityMessage(message: String, isError: Boolean) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isError) AlfredPalette.Surface.copy(alpha = 0.95f)
            else AlfredPalette.Surface
        ),
        border = BorderStroke(1.dp, if (isError) AlfredPalette.MutedText else AlfredPalette.AntiqueGold.copy(alpha = 0.45f))
    ) {
        Text(
            message,
            color = if (isError) AlfredPalette.Ivory else AlfredPalette.AntiqueGold,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun communityChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = AlfredPalette.AntiqueGold.copy(alpha = 0.2f),
    selectedLabelColor = AlfredPalette.AntiqueGold,
    labelColor = AlfredPalette.Ivory
)

@Composable
private fun communityFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AlfredPalette.Ivory,
    unfocusedTextColor = AlfredPalette.Ivory,
    focusedBorderColor = AlfredPalette.AntiqueGold,
    unfocusedBorderColor = AlfredPalette.Divider,
    focusedLabelColor = AlfredPalette.AntiqueGold,
    unfocusedLabelColor = AlfredPalette.MutedText,
    cursorColor = AlfredPalette.AntiqueGold
)

private fun communityDate(raw: String): String = runCatching {
    DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.parse(raw))
}.getOrDefault("ora")


private fun communityTopicLabel(key: String): String =
    communityTopics.firstOrNull { it.key == key }?.label
        ?: communityInterestOptions.firstOrNull { it.key == key }?.label
        ?: key.replace('_', ' ').replaceFirstChar { it.uppercase() }
