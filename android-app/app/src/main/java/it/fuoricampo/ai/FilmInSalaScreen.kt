package it.fuoricampo.ai

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

@Composable
fun FilmInSalaScreen(
    city: String,
    reminders: List<CinemaReminder>,
    onSaveCity: (String) -> Unit,
    onSaveReminder: (CinemaReminder) -> Unit,
    onDeleteReminder: (CinemaReminder) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var cityDraft by remember(city) { mutableStateOf(city) }
    var showReminderDialog by remember { mutableStateOf(false) }
    val citySlug = remember(cityDraft) { citySlug(cityDraft) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Indietro", tint = AlfredPalette.Ivory)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "ALFRED · FUORI CASA",
                    color = AlfredPalette.AntiqueGold,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp)
                )
                Text("Film della settimana", color = AlfredPalette.Ivory, style = MaterialTheme.typography.headlineSmall)
            }
            Icon(Icons.Default.Theaters, contentDescription = null, tint = AlfredPalette.AntiqueGold, modifier = Modifier.size(27.dp))
        }

        Text(
            "Consulta i film in programmazione nella tua città e salva le proiezioni che non vuoi perdere.",
            color = AlfredPalette.MutedText,
            style = MaterialTheme.typography.bodyMedium
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, AlfredPalette.Divider)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("LA TUA CITTÀ", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                OutlinedTextField(
                    value = cityDraft,
                    onValueChange = { cityDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Città") },
                    placeholder = { Text("Es. Torino") },
                    colors = cinemaFieldColors()
                )
                Button(
                    onClick = { onSaveCity(cityDraft.trim()) },
                    enabled = cityDraft.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AlfredPalette.AntiqueGold, contentColor = AlfredPalette.Charcoal)
                ) {
                    Text("Salva città")
                }
                Divider(color = AlfredPalette.Divider)
                Text("CONSULTA LA PROGRAMMAZIONE", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                OutlinedButton(
                    onClick = {
                        val target = if (citySlug.isBlank()) {
                            "https://www.comingsoon.it/cinema/filmalcinema/"
                        } else {
                            "https://www.comingsoon.it/cinema/" + citySlug + "/"
                        }
                        uriHandler.openUri(target)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, AlfredPalette.AntiqueGold.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlfredPalette.Ivory)
                ) {
                    Text(
                        if (cityDraft.isBlank()) "Apri tutti i film in sala" else "Apri i cinema di " + cityDraft,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(Icons.Default.OpenInNew, contentDescription = null, tint = AlfredPalette.AntiqueGold)
                }
                Text(
                    "La programmazione viene consultata sul sito del circuito o dell'aggregatore. Alfred non inventa orari quando non dispone di una fonte autorizzata e verificabile.",
                    color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("I tuoi promemoria", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
                Text(
                    "Le notifiche vengono programmate sul telefono e non richiedono un servizio push a pagamento.",
                    color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = AlfredPalette.AntiqueGold)
        }

        Button(
            onClick = { showReminderDialog = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = AlfredPalette.AntiqueGold, contentColor = AlfredPalette.Charcoal)
        ) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Salva una proiezione")
        }

        if (reminders.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface.copy(alpha = 0.75f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Nessuna proiezione salvata", color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Dopo aver consultato gli orari, inserisci film, cinema, giorno e ora. Alfred ti avviserà prima dell'inizio.",
                        color = AlfredPalette.MutedText,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            reminders.sortedBy { it.startsAtMillis }.forEach { reminder ->
                CinemaReminderCard(reminder, onDelete = { onDeleteReminder(reminder) })
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface.copy(alpha = 0.65f)),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AlfredPalette.Divider)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("SUL SUGGERIMENTO PERSONALIZZATO", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
                Text(
                    "La selezione automatica dei film effettivamente in programmazione, ordinata secondo i tuoi gusti, richiede un feed di orari con licenza compatibile anche con una distribuzione commerciale. Non useremo API private o piani gratuiti riservati all'uso non commerciale.",
                    color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (showReminderDialog) {
        CinemaReminderDialog(
            onDismiss = { showReminderDialog = false },
            onSave = {
                onSaveReminder(it)
                showReminderDialog = false
            }
        )
    }
}

@Composable
private fun CinemaReminderCard(
    reminder: CinemaReminder,
    onDelete: () -> Unit
) {
    val formatter = remember {
        DateTimeFormatter.ofPattern("EEEE d MMMM · HH:mm", Locale.ITALY)
    }
    val startText = remember(reminder.startsAtMillis) {
        Instant.ofEpochMilli(reminder.startsAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(formatter)
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, AlfredPalette.Divider)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Theaters, contentDescription = null, tint = AlfredPalette.AntiqueGold)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(reminder.filmTitle, color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                Text(reminder.cinemaName, color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
                Text(startText, color = AlfredPalette.Ivory, style = MaterialTheme.typography.bodySmall)
                Text(
                    "Avviso " + reminder.minutesBefore + " min prima",
                    color = AlfredPalette.AntiqueGold,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Elimina promemoria", tint = AlfredPalette.MutedText)
            }
        }
    }
}

@Composable
private fun CinemaReminderDialog(
    onDismiss: () -> Unit,
    onSave: (CinemaReminder) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var cinema by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(LocalDate.now().plusDays(1)) }
    var selectedTime by remember { mutableStateOf(LocalTime.of(20, 30)) }
    var minutesBefore by remember { mutableIntStateOf(60) }
    var reminderMenuExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val dateLabel = remember(selectedDate) {
        selectedDate.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ITALY))
    }
    val timeLabel = remember(selectedTime) {
        selectedTime.format(DateTimeFormatter.ofPattern("HH:mm", Locale.ITALY))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AlfredPalette.SurfaceRaised,
        title = { Text("Nuova proiezione", color = AlfredPalette.Ivory) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Film") },
                    colors = cinemaFieldColors()
                )
                OutlinedTextField(
                    value = cinema,
                    onValueChange = { cinema = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Cinema") },
                    colors = cinemaFieldColors()
                )
                OutlinedButton(
                    onClick = {
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                selectedDate = LocalDate.of(year, month + 1, day)
                                error = null
                            },
                            selectedDate.year,
                            selectedDate.monthValue - 1,
                            selectedDate.dayOfMonth
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlfredPalette.Ivory)
                ) {
                    Text("Data: " + dateLabel)
                }
                OutlinedButton(
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, hour, minute ->
                                selectedTime = LocalTime.of(hour, minute)
                                error = null
                            },
                            selectedTime.hour,
                            selectedTime.minute,
                            true
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlfredPalette.Ivory)
                ) {
                    Text("Ora: " + timeLabel)
                }
                Box {
                    OutlinedButton(
                        onClick = { reminderMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlfredPalette.Ivory)
                    ) {
                        Text("Avvisami " + minutesBefore + " minuti prima")
                    }
                    DropdownMenu(
                        expanded = reminderMenuExpanded,
                        onDismissRequest = { reminderMenuExpanded = false }
                    ) {
                        listOf(15, 30, 60, 120).forEach { value ->
                            DropdownMenuItem(
                                text = { Text("$value minuti prima") },
                                onClick = {
                                    minutesBefore = value
                                    reminderMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanCinema = cinema.trim()
                    if (cleanTitle.isBlank() || cleanCinema.isBlank()) {
                        error = "Inserisci il film e il cinema."
                        return@TextButton
                    }
                    val startMillis = selectedDate.atTime(selectedTime)
                        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val notificationMillis = startMillis - minutesBefore * 60_000L
                    if (startMillis <= System.currentTimeMillis() + 60_000L) {
                        error = "Scegli una proiezione futura."
                        return@TextButton
                    }
                    if (notificationMillis <= System.currentTimeMillis()) {
                        error = "Scegli una proiezione con almeno " + minutesBefore + " minuti di anticipo."
                        return@TextButton
                    }
                    onSave(
                        CinemaReminder(
                            id = UUID.randomUUID().toString(),
                            filmTitle = cleanTitle,
                            cinemaName = cleanCinema,
                            startsAtMillis = startMillis,
                            notifyAtMillis = notificationMillis
                        )
                    )
                }
            ) {
                Text("Salva promemoria", color = AlfredPalette.AntiqueGold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annulla", color = AlfredPalette.MutedText)
            }
        }
    )
}

@Composable
private fun cinemaFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AlfredPalette.Ivory,
    unfocusedTextColor = AlfredPalette.Ivory,
    focusedBorderColor = AlfredPalette.AntiqueGold,
    unfocusedBorderColor = AlfredPalette.Divider,
    focusedLabelColor = AlfredPalette.AntiqueGold,
    unfocusedLabelColor = AlfredPalette.MutedText,
    cursorColor = AlfredPalette.AntiqueGold
)

private fun citySlug(raw: String): String {
    val normalized = Normalizer.normalize(raw.trim().lowercase(Locale.ITALY), Normalizer.Form.NFD)
        .replace(Regex("\\\\p{M}+"), "")
    return normalized
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
}
