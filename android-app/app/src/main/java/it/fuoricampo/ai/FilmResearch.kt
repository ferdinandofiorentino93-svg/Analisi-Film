package it.fuoricampo.ai

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WebSource(val title: String, val url: String, val extract: String)

class FilmResearch {
    private val client = OkHttpClient.Builder()
        .callTimeout(8, TimeUnit.SECONDS)
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    fun search(query: String, tmdbToken: String = ""): List<WebSource> {
        val sources = mutableListOf<WebSource>()
        val shortQuery = query.lineSequence().firstOrNull().orEmpty().take(180)
        val encoded = URLEncoder.encode(shortQuery, "UTF-8")
        try {
            val url = "https://it.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&utf8=1&srlimit=3"
            val request = Request.Builder().url(url).header("User-Agent", "Alfred/0.3 Android").build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val rows = JSONObject(response.body?.string().orEmpty()).optJSONObject("query")?.optJSONArray("search")
                    if (rows != null) for (i in 0 until rows.length()) {
                        val row = rows.getJSONObject(i)
                        val title = row.optString("title")
                        sources += WebSource(title, "https://it.wikipedia.org/wiki/" + title.replace(" ", "_"), row.optString("snippet").replace(Regex("<[^>]*>"), ""))
                    }
                }
            }
        } catch (_: Exception) {}
        if (tmdbToken.isNotBlank()) try {
            val url = "https://api.themoviedb.org/3/search/movie?query=$encoded&language=it-IT"
            val request = Request.Builder().url(url).header("Authorization", "Bearer $tmdbToken").build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val rows = JSONObject(response.body?.string().orEmpty()).optJSONArray("results")
                    if (rows != null) for (i in 0 until minOf(rows.length(), 2)) {
                        val row = rows.getJSONObject(i)
                        sources += WebSource(row.optString("title"), "https://www.themoviedb.org/movie/" + row.optInt("id"), row.optString("overview"))
                    }
                }
            }
        } catch (_: Exception) {}
        return sources.distinctBy { it.url }.take(5)
    }

    fun streaming(title: String, tmdbToken: String = ""): List<WebSource> {
        val encoded = URLEncoder.encode(title.trim(), "UTF-8")
        val justWatchUrl = "https://www.justwatch.com/it/cerca?q=$encoded"
        if (tmdbToken.isBlank()) {
            return listOf(
                WebSource(
                    "Cerca «$title» su JustWatch Italia",
                    justWatchUrl,
                    "Apri JustWatch per verificare le piattaforme che hanno attualmente il film in catalogo in Italia. Senza un token TMDB Alfred non può leggere direttamente l'elenco dei provider."
                )
            )
        }

        return try {
            val searchUrl = "https://api.themoviedb.org/3/search/movie?query=$encoded&language=it-IT"
            val searchRequest = Request.Builder().url(searchUrl).header("Authorization", "Bearer $tmdbToken").build()
            val movieId = client.newCall(searchRequest).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val rows = JSONObject(response.body?.string().orEmpty()).optJSONArray("results")
                if (rows == null || rows.length() == 0) null else rows.getJSONObject(0).optInt("id").takeIf { it > 0 }
            }
            if (movieId == null) {
                listOf(WebSource("Cerca «$title» su JustWatch Italia", justWatchUrl, "Non ho trovato una scheda TMDB corrispondente. Controlla la disponibilità aggiornata su JustWatch."))
            } else {
                val providersUrl = "https://api.themoviedb.org/3/movie/$movieId/watch/providers"
                val request = Request.Builder().url(providersUrl).header("Authorization", "Bearer $tmdbToken").build()
                val providers = client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyList<WebSource>()
                    val italia = JSONObject(response.body?.string().orEmpty())
                        .optJSONObject("results")?.optJSONObject("IT")
                    if (italia == null) return@use emptyList<WebSource>()
                    val watchLink = italia.optString("link").ifBlank { justWatchUrl }
                    val result = mutableListOf<WebSource>()
                    val categories = listOf(
                        "flatrate" to "Incluso in abbonamento",
                        "rent" to "Noleggio",
                        "buy" to "Acquisto digitale"
                    )
                    for ((key, label) in categories) {
                        val rows = italia.optJSONArray(key) ?: continue
                        for (i in 0 until rows.length()) {
                            val provider = rows.getJSONObject(i).optString("provider_name")
                            if (provider.isNotBlank()) {
                                result += WebSource(provider, watchLink, label)
                            }
                        }
                    }
                    result.distinctBy { it.title to it.extract }.take(10)
                }
                if (providers.isEmpty()) {
                    listOf(WebSource("Verifica su JustWatch Italia", justWatchUrl, "TMDB non segnala provider italiani per questa scheda. Il catalogo può cambiare: controlla la ricerca su JustWatch."))
                } else {
                    providers + WebSource("Apri la scheda streaming completa", justWatchUrl, "Verifica eventuali variazioni di catalogo, prezzi e disponibilità.")
                }
            }
        } catch (_: Exception) {
            listOf(WebSource("Verifica su JustWatch Italia", justWatchUrl, "La ricerca diretta dei provider non è riuscita. Apri JustWatch per controllare la disponibilità corrente."))
        }
    }
}
