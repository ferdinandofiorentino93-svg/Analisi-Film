package it.fuoricampo.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

@Composable
fun FilmInSalaScreen(
    city: String,
    reminders: List<CinemaReminder>,
    films: List<CinemaFilmInSala>,
    loading: Boolean,
    sources: List<String>,
    warnings: List<String>,
    onSaveCity: (String) -> Unit,
    onSearch: (String) -> Unit,
    onSaveReminder: (CinemaReminder) -> Unit,
    onDeleteReminder: (CinemaReminder) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var cityDraft by remember(city) { mutableStateOf(city) }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Indietro", tint = AlfredPalette.Ivory)
            }
            Column(Modifier.weight(1f)) {
                Text("ALFRED · FUORI CASA", color = AlfredPalette.AntiqueGold,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp))
                Text("Film della settimana", color = AlfredPalette.Ivory, style = MaterialTheme.typography.headlineSmall)
                Text("Programmazione e proiezioni nella tua città", color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.Theaters, contentDescription = null, tint = AlfredPalette.AntiqueGold,
                modifier = Modifier.size(27.dp))
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
            shape = RoundedCornerShape(15.dp),
            border = BorderStroke(1.dp, AlfredPalette.Divider)
        ) {
            Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("DOVE CERCARE", color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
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
                    onClick = { onSaveCity(cityDraft.trim()); onSearch(cityDraft.trim()) },
                    enabled = cityDraft.isNotBlank() && !loading,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlfredPalette.AntiqueGold,
                        contentColor = AlfredPalette.Charcoal
                    )
                ) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp,
                            color = AlfredPalette.Charcoal)
                        Spacer(Modifier.width(8.dp))
                        Text("Cerco gli spettacoli…")
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(7.dp))
                        Text("Cerca i film in sala")
                    }
                }
                Text(
                    "Controllo dei prossimi sette giorni. I risultati dipendono dalla copertura dei circuiti consultati.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                )
            }
        }

        if (sources.isNotEmpty()) {
            Text("FONTI: " + sources.joinToString(" · "), color = AlfredPalette.MutedText,
                style = MaterialTheme.typography.labelSmall)
        }
        warnings.forEach { warning ->
            Card(
                colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface.copy(alpha = 0.8f)),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AlfredPalette.Divider)
            ) {
                Text(warning, Modifier.fillMaxWidth().padding(12.dp), color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("La selezione di Alfred", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
                Text("Prima i titoli più vicini ai generi che hai apprezzato nella cineteca.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.Theaters, contentDescription = null, tint = AlfredPalette.AntiqueGold)
        }

        when {
            loading -> {
                Box(Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AlfredPalette.AntiqueGold)
                }
            }
            films.isEmpty() -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, AlfredPalette.Divider)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            if (city.isBlank()) "Scegli una città per iniziare"
                            else "Nessuna proiezione trovata",
                            color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (city.isBlank()) "Alfred consulterà i circuiti disponibili quando imposti la città."
                            else "Non ho trovato spettacoli futuri nelle fonti collegate. Questo non significa che nella tua città non ci siano altri cinema: la copertura iniziale non è nazionale.",
                            color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall
                        )
                        if (city.isNotBlank()) {
                            TextButton(onClick = {
                                val target = "https://www.comingsoon.it/cinema/" +
                                    city.trim().lowercase(Locale.ITALY).replace(" ", "-") + "/"
                                uriHandler.openUri(target)
                            }) { Text("Controlla anche ComingSoon", color = AlfredPalette.AntiqueGold) }
                        }
                    }
                }
            }
            else -> {
                films.forEachIndexed { index, film ->
                    CinemaFilmCard(
                        film = film,
                        onSaveReminder = onSaveReminder,
                        onOpenBooking = { url -> runCatching { uriHandler.openUri(url) } }
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("I tuoi promemoria", color = AlfredPalette.Ivory, style = MaterialTheme.typography.titleLarge)
                Text("Gli avvisi sono programmati sul telefono: non richiedono un servizio push remoto.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = AlfredPalette.AntiqueGold)
        }
        if (reminders.isEmpty()) {
            Text("Non hai ancora salvato una proiezione.", color = AlfredPalette.MutedText,
                style = MaterialTheme.typography.bodySmall)
        } else {
            reminders.sortedBy { it.startsAtMillis }.forEach { reminder ->
                CinemaReminderCard(reminder, onDelete = { onDeleteReminder(reminder) })
            }
        }

        Text(
            "Copertura iniziale: UCI Cinemas e The Space Cinema, dove i programmi pubblici sono disponibili. Le pagine dei circuiti possono cambiare e non costituiscono un catalogo nazionale completo.",
            color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun CinemaFilmCard(
    film: CinemaFilmInSala,
    onSaveReminder: (CinemaReminder) -> Unit,
    onOpenBooking: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, if (film.recommendationScore > 0) AlfredPalette.AntiqueGold.copy(alpha = 0.7f)
            else AlfredPalette.Divider)
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(film.title, color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (film.recommendationScore > 0) "IN SINTONIA CON I TUOI GUSTI" else "PROPOSTA DI SCOPERTA",
                        color = AlfredPalette.AntiqueGold,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp)
                    )
                }
                Text(film.showtimes.size.toString() + " spettacoli", color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.labelSmall)
            }
            if (film.genres.isNotEmpty()) {
                Text(film.genres.take(4).joinToString(" · "), color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall)
            }
            Text(film.recommendationReason, color = AlfredPalette.MutedText,
                style = MaterialTheme.typography.bodySmall)
            Divider(color = AlfredPalette.Divider)
            film.showtimes.take(5).forEach { show ->
                CinemaShowtimeRow(show, onSaveReminder, onOpenBooking)
            }
            if (film.showtimes.size > 5) {
                Text("Altri " + (film.showtimes.size - 5) + " spettacoli disponibili nei risultati.",
                    color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun CinemaShowtimeRow(
    show: CinemaShowtime,
    onSaveReminder: (CinemaReminder) -> Unit,
    onOpenBooking: (String) -> Unit
) {
    val dateTime = remember(show.startsAtMillis) {
        Instant.ofEpochMilli(show.startsAtMillis).atZone(ZoneId.of("Europe/Rome"))
    }
    val dateLabel = remember(show.startsAtMillis) {
        dateTime.format(DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", Locale.ITALY))
    }
    val remindLead = remember(show.startsAtMillis) {
        val remaining = ((show.startsAtMillis - System.currentTimeMillis()) / 60_000L).toInt()
        when {
            remaining >= 60 -> 60
            remaining >= 15 -> 15
            else -> 0
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(show.cinemaName, color = AlfredPalette.Ivory, fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.bodyMedium)
                Text(dateLabel, color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.bodySmall)
                val details = listOf(show.format, show.language, if (show.soldOut) "Esaurito" else "")
                    .filter { it.isNotBlank() }.joinToString(" · ")
                if (details.isNotBlank()) Text(details, color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.labelSmall)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(
                    onClick = {
                        onSaveReminder(
                            CinemaReminder(
                                id = UUID.randomUUID().toString(),
                                filmTitle = show.filmTitle,
                                cinemaName = show.cinemaName,
                                startsAtMillis = show.startsAtMillis,
                                notifyAtMillis = show.startsAtMillis - remindLead * 60_000L
                            )
                        )
                    },
                    enabled = !show.soldOut
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = AlfredPalette.AntiqueGold)
                    Text(if (remindLead == 0) "Avvisami ora" else "Avvisami", color = AlfredPalette.AntiqueGold)
                }
                if (show.bookingUrl.isNotBlank()) {
                    TextButton(onClick = { onOpenBooking(show.bookingUrl) }) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, tint = AlfredPalette.MutedText,
                            modifier = Modifier.size(15.dp))
                        Text("Biglietti", color = AlfredPalette.MutedText, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Divider(color = AlfredPalette.Divider.copy(alpha = 0.55f))
    }
}

@Composable
private fun CinemaReminderCard(reminder: CinemaReminder, onDelete: () -> Unit) {
    val formatter = remember { DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", Locale.ITALY) }
    val startText = remember(reminder.startsAtMillis) {
        Instant.ofEpochMilli(reminder.startsAtMillis).atZone(ZoneId.systemDefault()).format(formatter)
    }
    Card(colors = CardDefaults.cardColors(containerColor = AlfredPalette.Surface),
        shape = RoundedCornerShape(13.dp), border = BorderStroke(1.dp, AlfredPalette.Divider)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = AlfredPalette.AntiqueGold)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(reminder.filmTitle, color = AlfredPalette.Ivory, fontWeight = FontWeight.SemiBold)
                Text(reminder.cinemaName + " · " + startText, color = AlfredPalette.MutedText,
                    style = MaterialTheme.typography.bodySmall)
                Text("Avviso " + reminder.minutesBefore + " min prima",
                    color = AlfredPalette.AntiqueGold, style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = onDelete) { Text("Rimuovi", color = AlfredPalette.MutedText) }
        }
    }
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
