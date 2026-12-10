package it.fuoricampo.ai

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.time.LocalDate

data class WebSource(val title: String, val url: String, val extract: String)

class FilmResearch {
    private val client = OkHttpClient.Builder()
        .callTimeout(30, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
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

        val collected = mutableListOf<FilmSearchResult>()
        var workingSources = 0

        if (tmdbToken.isNotBlank()) {
            runCatching { searchTmdbFilms(clean, tmdbToken) }
                .onSuccess { collected.addAll(it); workingSources++ }
        }

        // Wikidata provides a no-key catalogue fallback with release year, director,
        // genres and production country when those fields are present.
        runCatching { searchWikidataFilms(clean) }
            .onSuccess { collected.addAll(it); workingSources++ }

        // Wikipedia is queried in both languages: titles and summaries often differ
        // between the Italian and original-language editions.
        runCatching { searchWikipediaFilms(clean, "it") }
            .onSuccess { collected.addAll(it); workingSources++ }
        runCatching { searchWikipediaFilms(clean, "en") }
            .onSuccess { collected.addAll(it); workingSources++ }

        if (workingSources == 0) {
            throw IllegalStateException(
                "Non riesco a raggiungere i cataloghi online. Controlla la connessione e riprova."
            )
        }

        return collected
            .filter { it.title.isNotBlank() }
            .distinctBy { normalizeTitle(it.title) + "|" + it.year }
            .take(16)
    }

    private fun normalizeTitle(value: String): String =
        value.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

    private fun searchTmdbFilms(query: String, token: String): List<FilmSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.themoviedb.org/3/search/movie?query=$encoded&language=it-IT&include_adult=false"
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .build()

        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("TMDB ha risposto con codice ${response.code}")
            val rows = JSONObject(response.body?.string().orEmpty()).optJSONArray("results")
                ?: return@use emptyList()
            (0 until minOf(rows.length(), 12)).mapNotNull { i ->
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
                    posterUrl = row.optString("poster_path")
                        .takeIf { it.isNotBlank() && it != "null" }
                        ?.let { "https://image.tmdb.org/t/p/w500$it" }.orEmpty(),
                    sourceUrl = "https://www.themoviedb.org/movie/$id"
                )
            }
        }
    }

    fun posterForFilm(title: String, year: String, token: String): String {
        if (title.isBlank() || token.isBlank()) return ""
        val results = searchTmdbFilms(title, token).filter { it.posterUrl.isNotBlank() }
        val wanted = normalizeTitle(title)
        val exactMatches = results.filter {
            normalizeTitle(it.title) == wanted || normalizeTitle(it.originalTitle) == wanted
        }
        val selected = exactMatches.firstOrNull { it.year == year }
            ?: exactMatches.firstOrNull()
            ?: results.firstOrNull { it.year == year }
            ?: results.firstOrNull()
        return selected?.posterUrl.orEmpty()
    }

    private fun searchWikipediaFilms(query: String, language: String): List<FilmSearchResult> {
        val term = if (query.contains(Regex("\\bfilm\\b", RegexOption.IGNORE_CASE))) query else "$query film"
        val encodedTerm = URLEncoder.encode(term, "UTF-8")
        val searchUrl =
            "https://$language.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encodedTerm&srnamespace=0&srlimit=10&format=json&utf8=1"
        val searchRequest = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", "Alfred/0.5.0 (Android; film catalogue)")
            .header("Accept", "application/json")
            .build()

        val candidates = client.newCall(searchRequest).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("Wikipedia $language: codice ${response.code}")
            val rows = JSONObject(response.body?.string().orEmpty())
                .optJSONObject("query")?.optJSONArray("search") ?: return@use emptyList()
            (0 until rows.length()).mapNotNull { index ->
                val row = rows.optJSONObject(index) ?: return@mapNotNull null
                val title = row.optString("title").trim()
                if (title.isBlank()) null else title
            }
        }
        if (candidates.isEmpty()) return emptyList()

        val encodedTitles = URLEncoder.encode(candidates.joinToString("|"), "UTF-8")
        val detailUrl =
            "https://$language.wikipedia.org/w/api.php?action=query&prop=extracts&exintro=1&explaintext=1&exsentences=6&titles=$encodedTitles&format=json&utf8=1"
        val detailRequest = Request.Builder()
            .url(detailUrl)
            .header("User-Agent", "Alfred/0.5.0 (Android; film catalogue)")
            .header("Accept", "application/json")
            .build()

        val pages = client.newCall(detailRequest).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("Wikipedia extracts: codice ${response.code}")
            JSONObject(response.body?.string().orEmpty())
                .optJSONObject("query")?.optJSONObject("pages")
        } ?: return emptyList()

        val pageRows = mutableListOf<JSONObject>()
        val keys = pages.keys()
        while (keys.hasNext()) pages.optJSONObject(keys.next())?.let { pageRows.add(it) }

        return pageRows.mapNotNull { page ->
            val title = page.optString("title").trim()
            val extract = page.optString("extract").trim()
            if (title.isBlank() || extract.isBlank()) return@mapNotNull null
            val isPlausibleFilm = extract.contains("film", ignoreCase = true) ||
                title.contains(query, ignoreCase = true)
            if (!isPlausibleFilm) return@mapNotNull null

            val pageId = page.optLong("pageid")
            val year = Regex("\\b(?:18|19|20)\\d{2}\\b").find(extract)?.value.orEmpty()
            val director = Regex(
                "(?:diretto da|regia di|directed by)\\s+([A-ZÀ-Ú][^,.()]{2,55})",
                RegexOption.IGNORE_CASE
            ).find(extract)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            FilmSearchResult(
                id = "wiki:$language:$pageId",
                title = title,
                year = year,
                director = director,
                overview = extract.take(1400),
                sourceUrl = if (pageId > 0) "https://$language.wikipedia.org/?curid=$pageId"
                    else "https://$language.wikipedia.org/wiki/" + title.replace(" ", "_")
            )
        }
    }

    private fun searchWikidataFilms(query: String): List<FilmSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val searchUrl =
            "https://www.wikidata.org/w/api.php?action=wbsearchentities&search=$encoded&language=it&uselang=it&type=item&limit=12&format=json"
        val searchRequest = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", "Alfred/0.5.0 (Android; film catalogue)")
            .header("Accept", "application/json")
            .build()

        val candidates = client.newCall(searchRequest).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("Wikidata: codice ${response.code}")
            val rows = JSONObject(response.body?.string().orEmpty()).optJSONArray("search")
                ?: return@use emptyList()
            (0 until rows.length()).mapNotNull { index ->
                val row = rows.optJSONObject(index) ?: return@mapNotNull null
                val id = row.optString("id")
                val label = row.optString("label")
                val description = row.optString("description")
                val filmDescription = description.contains("film", true) ||
                    description.contains("movie", true) ||
                    description.contains("lungometraggio", true) ||
                    description.contains("cortometraggio", true)
                if (id.startsWith("Q") && label.isNotBlank() && filmDescription) Triple(id, label, description)
                else null
            }
        }
        if (candidates.isEmpty()) return emptyList()

        val ids = candidates.joinToString("|") { it.first }
        val entityUrl =
            "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=$ids&props=labels|descriptions|claims|sitelinks&languages=it|en&sitefilter=itwiki|enwiki&format=json"
        val entityRequest = Request.Builder()
            .url(entityUrl)
            .header("User-Agent", "Alfred/0.5.0 (Android; film catalogue)")
            .header("Accept", "application/json")
            .build()

        val entities = client.newCall(entityRequest).execute().use { response ->
            if (!response.isSuccessful) throw java.io.IOException("Wikidata dettagli: codice ${response.code}")
            JSONObject(response.body?.string().orEmpty()).optJSONObject("entities")
                ?: return@use JSONObject()
        }

        fun linkedIds(entity: JSONObject, property: String): List<String> {
            val claims = entity.optJSONObject("claims")?.optJSONArray(property) ?: return emptyList()
            return (0 until claims.length()).mapNotNull { i ->
                claims.optJSONObject(i)?.optJSONObject("mainsnak")
                    ?.optJSONObject("datavalue")?.optJSONObject("value")?.optString("id")
                    ?.takeIf { it.startsWith("Q") }
            }
        }

        fun releaseYear(entity: JSONObject): String {
            val claims = entity.optJSONObject("claims")?.optJSONArray("P577") ?: return ""
            for (i in 0 until claims.length()) {
                val time = claims.optJSONObject(i)?.optJSONObject("mainsnak")
                    ?.optJSONObject("datavalue")?.optJSONObject("value")?.optString("time").orEmpty()
                Regex("[+-]?(?:18|19|20)\\d{2}").find(time)?.value?.trimStart('+', '-')?.let { return it }
            }
            return ""
        }

        val relatedIds = candidates.flatMap { (id, _, _) ->
            val entity = entities.optJSONObject(id) ?: return@flatMap emptyList()
            linkedIds(entity, "P57") + linkedIds(entity, "P136") + linkedIds(entity, "P495")
        }.distinct()

        val relatedLabels = if (relatedIds.isEmpty()) emptyMap() else {
            val relatedUrl =
                "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=${relatedIds.joinToString("|")}&props=labels&languages=it|en&format=json"
            val relatedRequest = Request.Builder()
                .url(relatedUrl)
                .header("User-Agent", "Alfred/0.5.0 (Android; film catalogue)")
                .header("Accept", "application/json")
                .build()
            runCatching {
                client.newCall(relatedRequest).execute().use { response ->
                    if (!response.isSuccessful) emptyMap() else {
                        val related = JSONObject(response.body?.string().orEmpty()).optJSONObject("entities")
                            ?: JSONObject()
                        related.keys().asSequence().mapNotNull { id ->
                            val labels = related.optJSONObject(id)?.optJSONObject("labels")
                            val label = labels?.optJSONObject("it")?.optString("value")
                                ?.takeIf { it.isNotBlank() }
                                ?: labels?.optJSONObject("en")?.optString("value")
                            if (label.isNullOrBlank()) null else id to label
                        }.toMap()
                    }
                }
            }.getOrDefault(emptyMap())
        }

        return candidates.mapNotNull { (id, label, description) ->
            val entity = entities.optJSONObject(id) ?: return@mapNotNull null
            val labels = entity.optJSONObject("labels")
            val title = labels?.optJSONObject("it")?.optString("value")
                ?.takeIf { it.isNotBlank() } ?: label
            val original = labels?.optJSONObject("en")?.optString("value").orEmpty()
            val directorId = linkedIds(entity, "P57").firstOrNull()
            val genreNames = linkedIds(entity, "P136").mapNotNull { relatedLabels[it] }
            val countryNames = linkedIds(entity, "P495").mapNotNull { relatedLabels[it] }
            FilmSearchResult(
                id = "wikidata:$id",
                title = title,
                originalTitle = original,
                year = releaseYear(entity),
                director = directorId?.let { relatedLabels[it] }.orEmpty(),
                genres = genreNames.joinToString(", "),
                country = countryNames.joinToString(", "),
                overview = entity.optJSONObject("descriptions")?.optJSONObject("it")?.optString("value")
                    ?.takeIf { it.isNotBlank() } ?: description,
                sourceUrl = "https://www.wikidata.org/wiki/$id"
            )
        }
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

    /**
     * Returns upcoming theatrical releases for Italy and ranks them against the user's
     * archive. A stronger personal rating gives that film's genres more influence.
     */
    fun upcomingRecommendations(
        archive: List<FilmEntry>,
        tmdbToken: String,
        today: LocalDate = LocalDate.now(),
        daysAhead: Long = 120
    ): List<UpcomingFilmRecommendation> {
        if (tmdbToken.isBlank()) {
            throw IllegalStateException("Per consultare le uscite italiane inserisci il TMDB API Read Access Token nelle Impostazioni.")
        }

        val endDate = today.plusDays(daysAhead)
        val genreUrl = "https://api.themoviedb.org/3/genre/movie/list?language=it-IT"
        val genreRequest = Request.Builder()
            .url(genreUrl)
            .header("Authorization", "Bearer $tmdbToken")
            .header("Accept", "application/json")
            .build()
        val genreNamesById = client.newCall(genreRequest).execute().use { response ->
            if (!response.isSuccessful) {
                throw java.io.IOException("TMDB non ha restituito l'elenco dei generi (codice ${response.code}).")
            }
            val rows = JSONObject(response.body?.string().orEmpty()).optJSONArray("genres")
                ?: return@use emptyMap<Int, String>()
            buildMap {
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    val id = row.optInt("id")
                    val name = row.optString("name").trim()
                    if (id > 0 && name.isNotBlank()) put(id, name)
                }
            }
        }

        val genreWeights = linkedMapOf<String, Double>()
        archive.forEach { film ->
            val weight = when (film.rating) {
                5 -> 2.5
                4 -> 2.0
                3 -> 1.0
                2 -> 0.55
                1 -> 0.25
                else -> 0.8
            }
            film.genres.split(Regex("[,;/·]"))
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .forEach { genre ->
                    genreWeights[genre] = (genreWeights[genre] ?: 0.0) + weight
                }
        }

        val archivedTitles = archive.map { normalizeTitle(it.title) to it.year.take(4) }.toSet()
        val candidates = linkedMapOf<Int, JSONObject>()
        for (page in 1..4) {
            val url = "https://api.themoviedb.org/3/discover/movie" +
                "?include_adult=false" +
                "&language=it-IT" +
                "&page=$page" +
                "&region=IT" +
                "&release_date.gte=$today" +
                "&release_date.lte=$endDate" +
                "&sort_by=popularity.desc" +
                "&with_release_type=2%7C3"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $tmdbToken")
                .header("Accept", "application/json")
                .build()
            val pageRows: List<JSONObject> = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw java.io.IOException("TMDB non ha restituito le prossime uscite italiane (codice ${response.code}).")
                }
                val rows = JSONObject(response.body?.string().orEmpty()).optJSONArray("results")
                if (rows == null) {
                    emptyList()
                } else {
                    (0 until rows.length()).mapNotNull { index -> rows.optJSONObject(index) }
                }
            }
            if (pageRows.isEmpty()) break
            pageRows.forEach { row ->
                val id = row.optInt("id")
                val releaseDate = row.optString("release_date")
                if (id > 0 && releaseDate >= today.toString() && releaseDate <= endDate.toString()) {
                    candidates[id] = row
                }
            }
        }

        val recommendations = candidates.values.mapNotNull { row ->
            val id = row.optInt("id")
            val title = row.optString("title").trim().ifBlank { row.optString("original_title").trim() }
            val releaseDate = row.optString("release_date").trim()
            if (id <= 0 || title.isBlank() || releaseDate.isBlank()) return@mapNotNull null

            val originalTitle = row.optString("original_title").trim()
            val year = releaseDate.take(4)
            val titleMatchesArchive = archivedTitles.any { (archivedTitle, archivedYear) ->
                (archivedTitle == normalizeTitle(title) ||
                    (originalTitle.isNotBlank() && archivedTitle == normalizeTitle(originalTitle))) &&
                    (archivedYear.isBlank() || archivedYear == year)
            }
            if (titleMatchesArchive) return@mapNotNull null

            val genreIds = row.optJSONArray("genre_ids")
            val movieGenres = if (genreIds == null) emptyList() else {
                (0 until genreIds.length()).mapNotNull { index ->
                    genreNamesById[genreIds.optInt(index)]
                }.distinct()
            }
            val matchedGenres = movieGenres
                .filter { genreWeights.containsKey(it.lowercase()) }
                .distinct()
            val score = matchedGenres.sumOf { genreWeights[it.lowercase()] ?: 0.0 }
            val reason = when {
                matchedGenres.isNotEmpty() ->
                    "In linea con i tuoi gusti: ${matchedGenres.take(3).joinToString(", ")}."
                genreWeights.isEmpty() ->
                    "Alfred sta imparando i tuoi gusti: valuta i film nel tuo Archivio per affinare i consigli."
                else ->
                    "Una possibile scoperta fuori dai tuoi generi più frequenti."
            }
            val posterPath = row.optString("poster_path")
                .takeIf { it.isNotBlank() && it != "null" }
            UpcomingFilmRecommendation(
                tmdbId = id,
                title = title,
                originalTitle = originalTitle,
                releaseDate = releaseDate,
                genres = movieGenres.joinToString(", "),
                overview = row.optString("overview").trim(),
                posterUrl = posterPath?.let { "https://image.tmdb.org/t/p/w500$it" }.orEmpty(),
                sourceUrl = "https://www.themoviedb.org/movie/$id",
                voteAverage = row.optDouble("vote_average", 0.0),
                popularity = row.optDouble("popularity", 0.0),
                matchScore = score,
                matchReason = reason
            )
        }

        return recommendations
            .sortedWith(
                compareByDescending<UpcomingFilmRecommendation> { it.matchScore }
                    .thenByDescending { it.voteAverage }
                    .thenByDescending { it.popularity }
                    .thenBy { it.releaseDate }
            )
            .take(24)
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
