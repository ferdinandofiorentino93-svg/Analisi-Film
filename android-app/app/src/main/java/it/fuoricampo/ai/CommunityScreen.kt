package it.fuoricampo.ai

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val communityInterestOptions = listOf(
    "Dramma", "Commedia", "Thriller", "Crime", "Fantascienza", "Horror",
    "Romantico", "Avventura", "Azione", "Animazione", "Documentario",
    "Storico", "Fantasy", "Western", "Cinema italiano", "Cinema giapponese",
    "Cinema coreano", "Cinema francese", "Regia", "Fotografia", "Montaggio",
    "Sceneggiatura", "Suono e musica", "Storia del cinema"
)

@Composable
fun CommunityScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("alfred_community_draft", Context.MODE_PRIVATE)
    }
    var displayName by remember { mutableStateOf(prefs.getString("display_name", "").orEmpty()) }
    var username by remember { mutableStateOf(prefs.getString("username", "").orEmpty()) }
    var bio by remember { mutableStateOf(prefs.getString("bio", "").orEmpty()) }
    var selectedInterests by remember {
        mutableStateOf(prefs.getStringSet("interests", emptySet())?.toSet() ?: emptySet())
    }
    var saved by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Indietro", tint = AlfredPalette.Ivory)
            }
            Column(Modifier.weight(1f)) {
                Text("ALFRED · INSIEME", color = AlfredPalette.AntiqueGold,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp))
                Text("Community", color = AlfredPalette.Ivory, style = MaterialTheme.typography.headlineSmall)
                Text("Una comunità per chi ama discutere il cinema.", color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.Groups, contentDescription = null, tint = AlfredPalette.AntiqueGold,
                modifier = Modifier.size(27.dp))
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.6f))
        ) {
            Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ANTEPRIMA DELLA COMMUNITY", color = AlfredPalette.AntiqueGold,
                    style = MaterialTheme.typography.labelSmall)
                Text(
                    "Il profilo e gli interessi che imposti qui vengono salvati soltanto sul telefono. Non sono ancora pubblicati e non sono visibili ad altri utenti.",
                    color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Per attivare registrazione, accesso e feed condiviso serve collegare il progetto Supabase dedicato ad Alfred, separato da NostraTopus.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Person, contentDescription = null, tint = AlfredPalette.AntiqueGold)
            Text("Il tuo profilo", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
        }
        OutlinedTextField(
            value = displayName, onValueChange = { displayName = it.take(50); saved = false },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Nome visualizzato") },
            placeholder = { Text("Come vuoi apparire nella Community?") },
            colors = communityFieldColors()
        )
        OutlinedTextField(
            value = username, onValueChange = { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(24); saved = false },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Nome utente") }, placeholder = { Text("es. cinefilo_23") },
            colors = communityFieldColors()
        )
        OutlinedTextField(
            value = bio, onValueChange = { bio = it.take(180); saved = false },
            modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4,
            label = { Text("Breve presentazione") },
            placeholder = { Text("Che cosa ti interessa del cinema?") },
            colors = communityFieldColors()
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Interests, contentDescription = null, tint = AlfredPalette.AntiqueGold)
            Column(Modifier.weight(1f)) {
                Text("I tuoi interessi cinematografici", color = AlfredPalette.Ivory,
                    style = MaterialTheme.typography.titleLarge)
                Text("Scegli gli argomenti che vorresti trovare nel feed.", color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface.copy(alpha = 0.82f)),
            shape = RoundedCornerShape(13.dp), border = BorderStroke(1.dp, AlfredPalette.Divider)) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    communityInterestOptions.forEach { interest ->
                        FilterChip(
                            selected = interest in selectedInterests,
                            onClick = {
                                selectedInterests = if (interest in selectedInterests) selectedInterests - interest
                                    else selectedInterests + interest
                                saved = false
                            },
                            label = { Text(interest) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AlfredPalette.AntiqueGold.copy(alpha = 0.2f),
                                selectedLabelColor = AlfredPalette.AntiqueGold,
                                labelColor = AlfredPalette.Ivory
                            )
                        )
                    }
                }
                Text(selectedInterests.size.toString() + " interessi selezionati",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall)
            }
        }

        Button(
            onClick = {
                prefs.edit()
                    .putString("display_name", displayName.trim())
                    .putString("username", username.trim())
                    .putString("bio", bio.trim())
                    .putStringSet("interests", selectedInterests)
                    .apply()
                saved = true
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = AlfredPalette.AntiqueGold, contentColor = AlfredPalette.Charcoal
            )
        ) {
            Text("Salva la bozza del profilo")
        }
        if (saved) {
            Text("Profilo e interessi salvati sul dispositivo.", color = AlfredPalette.AntiqueGold,
                style = MaterialTheme.typography.bodySmall)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.RssFeed, contentDescription = null, tint = AlfredPalette.AntiqueGold)
            Text("Feed Community", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
            shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, AlfredPalette.Divider)
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Nessuna attività condivisa ancora", color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                Text(
                    "Quando il backend sarà collegato, qui compariranno discussioni, selezioni e attività cinematografiche coerenti con i tuoi interessi. Non mostro post fittizi o conversazioni di esempio come se fossero contenuti reali.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Text(
            "Alfred personale resta indipendente: Archivio, opinioni e Taccuino non vengono caricati automaticamente.",
            color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall
        )
        Spacer(Modifier.height(8.dp))
    }
}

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
