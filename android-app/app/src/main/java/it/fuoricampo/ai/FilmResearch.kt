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

    fun searchFilms(query: String, tmdbToken: String = ""): List<FilmSearchResult> {
        val clean = query.trim()
        if (clean.isBlank()) return emptyList()
        if (tmdbToken.isNotBlank()) {
            val fromTmdb = searchTmdbFilms(clean, tmdbToken)
            if (fromTmdb.isNotEmpty()) return fromTmdb
        }
        return searchWikipediaFilms(clean)
    }

    private fun searchTmdbFilms(query: String, token: String): List<FilmSearchResult> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://api.themoviedb.org/3/search/movie?query=$encoded&language=it-IT&include_adult=false"
            val request = Request.Builder().url(url).header("Authorization", "Bearer $token").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList<FilmSearchResult>()
                val rows = JSONObject(response.body?.string().orEmpty()).optJSONArray("results")
                    ?: return@use emptyList<FilmSearchResult>()
                (0 until minOf(rows.length(), 8)).mapNotNull { i ->
                    val row = rows.optJSONObject(i) ?: return@mapNotNull null
                    val id = row.optInt("id")
                    val title = row.optString("title").trim()
                    if (id <= 0 || title.isBlank()) return@mapNotNull null
                    val release = row.optString("release_date")
                    FilmSearchResult(
                        id = "tmdb:$id",
                        title = title,
                        originalTitle = row.optString("original_title"),
                        year = release.take(4),
                        overview = row.optString("overview"),
                        posterUrl = row.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
                            ?.let { "https://image.tmdb.org/t/p/w500$it" }.orEmpty(),
                        sourceUrl = "https://www.themoviedb.org/movie/$id"
                    )
                }
            }
        } catch (_: Exception) { emptyList() }
    }

    fun enrichFilm(result: FilmSearchResult, tmdbToken: String = ""): FilmSearchResult {
        if (!result.id.startsWith("tmdb:") || tmdbToken.isBlank()) return result
        val id = result.id.removePrefix("tmdb:")
        return try {
            val url = "https://api.themoviedb.org/3/movie/$id?language=it-IT&append_to_response=credits"
            val request = Request.Builder().url(url).header("Authorization", "Bearer $tmdbToken").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use result
                val movie = JSONObject(response.body?.string().orEmpty())
                val crew = movie.optJSONObject("credits")?.optJSONArray("crew")
                var director = ""
                if (crew != null) {
                    for (i in 0 until crew.length()) {
                        val person = crew.optJSONObject(i) ?: continue
                        if (person.optString("job") == "Director") {
                            director = person.optString("name")
                            break
                        }
                    }
                }
                val genresArray = movie.optJSONArray("genres")
                val genres = if (genresArray == null) "" else
                    (0 until genresArray.length()).mapNotNull { genresArray.optJSONObject(it)?.optString("name") }
                        .filter { it.isNotBlank() }.joinToString(", ")
                val countriesArray = movie.optJSONArray("production_countries")
                val countries = if (countriesArray == null) "" else
                    (0 until countriesArray.length()).mapNotNull { countriesArray.optJSONObject(it)?.optString("name") }
                        .filter { it.isNotBlank() }.joinToString(", ")
                result.copy(
                    director = director,
                    genres = genres,
                    country = countries,
                    overview = movie.optString("overview").ifBlank { result.overview },
                    posterUrl = movie.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
                        ?.let { "https://image.tmdb.org/t/p/w500$it" } ?: result.posterUrl
                )
            }
        } catch (_: Exception) { result }
    }

    private fun searchWikipediaFilms(query: String): List<FilmSearchResult> {
        return try {
            val encoded = URLEncoder.encode("$query film", "UTF-8")
            val url = "https://it.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$encoded&gsrlimit=8&prop=extracts&exintro=1&explaintext=1&format=json&utf8=1"
            val request = Request.Builder().url(url).header("User-Agent", "Alfred/0.4 Android").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList<FilmSearchResult>()
                val pages = JSONObject(response.body?.string().orEmpty())
                    .optJSONObject("query")?.optJSONObject("pages") ?: return@use emptyList<FilmSearchResult>()
                val results = mutableListOf<FilmSearchResult>()
                val keys = pages.keys()
                while (keys.hasNext() && results.size < 8) {
                    val page = pages.optJSONObject(keys.next()) ?: continue
                    val title = page.optString("title").trim()
                    val extract = page.optString("extract").trim()
                    if (title.isBlank() || extract.isBlank()) continue
                    val year = Regex("\\b(?:19|20)\\d{2}\\b").find(extract)?.value.orEmpty()
                    val directorMatch = Regex("(?:diretto|diretto\\s+da|regia\\s+di)\\s+([A-ZÀ-Ú][^,.()]{2,45})", RegexOption.IGNORE_CASE)
                        .find(extract)
                    val pageId = page.optLong("pageid")
                    results += FilmSearchResult(
                        id = "wiki:$pageId",
                        title = title,
                        year = year,
                        director = directorMatch?.groupValues?.getOrNull(1)?.trim().orEmpty(),
                        overview = extract.take(1100),
                        sourceUrl = "https://it.wikipedia.org/?curid=$pageId"
                    )
                }
                results
            }
        } catch (_: Exception) { emptyList() }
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
