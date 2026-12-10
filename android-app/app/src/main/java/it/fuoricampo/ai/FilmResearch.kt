package it.fuoricampo.ai

import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.json.JSONArray
import java.net.URLEncoder
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.time.LocalDate

data class WebSource(val title: String, val url: String, val extract: String)

class FilmResearch(cacheDirectory: File? = null) {
    private val diskCacheDirectory = cacheDirectory?.let { File(it, "film-research").apply { mkdirs() } }
    private val posterCache = java.util.concurrent.ConcurrentHashMap<String, PosterAsset>()
    private data class CachedPayload(val savedAt: Long, val body: String)

    /**
     * Cache for public catalogue responses. It never contains personal archive data
     * and is stored in Android's disposable app cache directory.
     */
    private fun cacheFile(key: String): File? {
        val directory = diskCacheDirectory ?: return null
        if (!directory.exists() && !directory.mkdirs()) return null
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
        return File(directory, digest + ".cache")
    }

    private fun readCachedPayload(key: String): CachedPayload? {
        val file = cacheFile(key) ?: return null
        if (!file.isFile || file.length() > 2_500_000L) return null
        return try {
            file.bufferedReader(Charsets.UTF_8).use { reader ->
                val savedAt = reader.readLine()?.toLongOrNull() ?: return null
                val body = reader.readText()
                if (body.length > 2_000_000) null else CachedPayload(savedAt, body)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun writeCachedPayload(key: String, body: String) {
        if (body.isBlank() || body.length > 2_000_000) return
        val file = cacheFile(key) ?: return
        runCatching {
            file.writeText(System.currentTimeMillis().toString() + "\n" + body, Charsets.UTF_8)
            val directory = file.parentFile ?: return@runCatching
            var cachedFiles = directory.listFiles()?.filter { it.isFile }?.sortedBy { it.lastModified() }
                ?: return@runCatching
            var totalBytes = cachedFiles.sumOf { it.length() }
            while (cachedFiles.isNotEmpty() &&
                (cachedFiles.size > 60 || totalBytes > 8L * 1024L * 1024L)
            ) {
                val oldest = cachedFiles.first()
                totalBytes -= oldest.length()
                oldest.delete()
                cachedFiles = cachedFiles.drop(1)
            }
        }
    }

    private fun cachedText(
        key: String,
        freshForMillis: Long,
        allowStaleForMillis: Long,
        loader: () -> String
    ): String {
        val cached = readCachedPayload(key)
        val now = System.currentTimeMillis()
        if (cached != null && now >= cached.savedAt && now - cached.savedAt <= freshForMillis) {
            return cached.body
        }
        return try {
            loader().also { writeCachedPayload(key, it) }
        } catch (error: Exception) {
            if (cached != null && now >= cached.savedAt && now - cached.savedAt <= allowStaleForMillis) {
                cached.body
            } else {
                throw error
            }
        }
    }
    private val posterClient = OkHttpClient.Builder()
        .callTimeout(7, TimeUnit.SECONDS)
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()
    private val client = OkHttpClient.Builder()
        .callTimeout(30, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun search(query: String): List<WebSource> {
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
        return sources.distinctBy { it.url }.take(5)
    }

    fun searchFilms(query: String): List<FilmSearchResult> {
        val clean = query.trim()
        if (clean.isBlank()) return emptyList()

        val collected = mutableListOf<FilmSearchResult>()
        var workingSources = 0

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

    fun posterForFilm(title: String, year: String = ""): PosterAsset? {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return null
        val cacheKey = normalizeTitle(cleanTitle) + "|" + year.take(4)
        val cached = posterCache[cacheKey]
        if (cached != null) return cached.takeIf { it.imageUrl.isNotBlank() }

        val found = searchOpenversePoster(cleanTitle, year) ?: EMPTY_POSTER
        posterCache[cacheKey] = found
        return found.takeIf { it.imageUrl.isNotBlank() }
    }

    private fun searchOpenversePoster(title: String, year: String): PosterAsset? {
        val query = URLEncoder.encode(
            listOf(title, year.takeIf { it.isNotBlank() }, "film").filterNotNull().joinToString(" "),
            "UTF-8"
        )
        val url = "https://api.openverse.org/v1/images/?q=" + query + "&license_type=commercial&filter_dead=true&mature=false&page_size=8"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Alfred-Android/0.13.6 (openly licensed film artwork)")
            .header("Accept", "application/json")
            .build()

        val payload = cachedText(
            key = "openverse-poster:" + normalizeTitle(title) + ":" + year.take(4),
            freshForMillis = TimeUnit.DAYS.toMillis(30),
            allowStaleForMillis = TimeUnit.DAYS.toMillis(90)
        ) {
            posterClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw java.io.IOException("Ricerca immagini con licenza aperta non riuscita (codice " + response.code + ").")
                }
                response.body?.string().orEmpty()
            }
        }
        val rows = JSONObject(payload).optJSONArray("results") ?: return null
        val wantedTokens = title.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 }
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index) ?: continue
            val license = row.optString("license").lowercase()
            // Explicit allow-list: exclude non-commercial and no-derivatives works.
            if (license !in setOf("cc0", "pdm", "by", "by-sa")) continue

            val tags = row.optJSONArray("tags")
            val searchable = buildString {
                append(row.optString("title")).append(' ')
                if (tags != null) for (tagIndex in 0 until tags.length()) {
                    append(tags.optJSONObject(tagIndex)?.optString("name").orEmpty()).append(' ')
                }
            }.let(::normalizeTitle)
            val matchedTokens = wantedTokens.count { searchable.contains(it) }
            val minimumMatches = when {
                wantedTokens.isEmpty() -> 1
                wantedTokens.size == 1 -> 1
                else -> maxOf(2, kotlin.math.ceil(wantedTokens.size * 0.6).toInt())
            }
            if (matchedTokens < minimumMatches) continue

            val imageUrl = row.optString("thumbnail").ifBlank { row.optString("url") }
            val sourceUrl = row.optString("foreign_landing_url")
            val licenseUrl = row.optString("license_url")
            if (imageUrl.isBlank() || sourceUrl.isBlank() || licenseUrl.isBlank()) continue

            val creator = row.optString("creator").ifBlank { "Autore non indicato" }
            val artworkTitle = row.optString("title").ifBlank { title }
            val attribution = row.optString("attribution").ifBlank {
                artworkTitle + " · " + creator + " · " + license.uppercase()
            }
            return PosterAsset(
                imageUrl = imageUrl,
                attribution = attribution,
                license = license,
                licenseUrl = licenseUrl,
                sourceUrl = sourceUrl
            )
        }
        return null
    }
    fun enrichFilm(result: FilmSearchResult): FilmSearchResult {
        val poster = posterForFilm(result.title, result.year) ?: return result
        return result.copy(
            posterUrl = poster.imageUrl,
            posterAttribution = poster.attribution,
            posterLicense = poster.license,
            posterLicenseUrl = poster.licenseUrl,
            posterSourceUrl = poster.sourceUrl
        )
    }

    /**
     * Resolve genres for a short cinema programme batch using one search per title,
     * one batched entity lookup and one batched genre-label lookup. Results use
     * Wikidata's public API and are cached for seven days.
     */
    fun genresForCinemaTitles(titles: List<String>): Map<String, List<String>> {
        val cleanTitles = titles.map { it.trim() }.filter { it.isNotBlank() }.distinctBy(::normalizeTitle).take(16)
        if (cleanTitles.isEmpty()) return emptyMap()

        val titleToId = linkedMapOf<String, String>()
        cleanTitles.forEach { title ->
            runCatching {
                val encoded = URLEncoder.encode(title, "UTF-8")
                val url = "https://www.wikidata.org/w/api.php?action=wbsearchentities&search=" +
                    encoded + "&language=it&uselang=it&type=item&limit=8&format=json"
                val payload = cachedText(
                    key = "wikidata-cinema-genre-search:" + normalizeTitle(title),
                    freshForMillis = TimeUnit.DAYS.toMillis(7),
                    allowStaleForMillis = TimeUnit.DAYS.toMillis(30)
                ) {
                    client.newCall(
                        Request.Builder().url(url)
                            .header("User-Agent", "Alfred-Android/0.13.8 (cinema recommendation metadata)")
                            .header("Accept", "application/json").build()
                    ).execute().use { response ->
                        if (!response.isSuccessful) throw java.io.IOException("Wikidata HTTP " + response.code)
                        response.body?.string().orEmpty()
                    }
                }
                val results = JSONObject(payload).optJSONArray("search") ?: JSONArray()
                val target = normalizeTitle(title)
                val candidates = (0 until results.length()).mapNotNull { index ->
                    results.optJSONObject(index)?.let { row ->
                        val id = row.optString("id")
                        val label = row.optString("label")
                        val description = row.optString("description")
                        val isFilm = description.contains("film", true) ||
                            description.contains("movie", true) ||
                            description.contains("lungometraggio", true) ||
                            description.contains("cortometraggio", true)
                        if (!id.startsWith("Q") || !isFilm || label.isBlank()) null
                        else {
                            val normalized = normalizeTitle(label)
                            val score = when {
                                normalized == target -> 100
                                target.contains(normalized) || normalized.contains(target) -> 70
                                else -> 0
                            }
                            if (score == 0) null else Triple(id, label, score)
                        }
                    }
                }
                candidates.maxByOrNull { it.third }?.let { titleToId[title] = it.first }
            }
        }
        if (titleToId.isEmpty()) return emptyMap()

        val ids = URLEncoder.encode(titleToId.values.distinct().joinToString("|"), "UTF-8")
        val entityUrl = "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=" +
            ids + "&props=claims&format=json"
        val entityPayload = cachedText(
            key = "wikidata-cinema-genre-entities:" + titleToId.values.distinct().sorted().joinToString("|"),
            freshForMillis = TimeUnit.DAYS.toMillis(7),
            allowStaleForMillis = TimeUnit.DAYS.toMillis(30)
        ) {
            client.newCall(
                Request.Builder().url(entityUrl)
                    .header("User-Agent", "Alfred-Android/0.13.8 (cinema recommendation metadata)")
                    .header("Accept", "application/json").build()
            ).execute().use { response ->
                if (!response.isSuccessful) throw java.io.IOException("Wikidata HTTP " + response.code)
                response.body?.string().orEmpty()
            }
        }
        val entities = JSONObject(entityPayload).optJSONObject("entities") ?: JSONObject()
        fun genreIds(entity: JSONObject): List<String> {
            val claims = entity.optJSONObject("claims")?.optJSONArray("P136") ?: return emptyList()
            return (0 until claims.length()).mapNotNull { index ->
                claims.optJSONObject(index)?.optJSONObject("mainsnak")
                    ?.optJSONObject("datavalue")?.optJSONObject("value")?.optString("id")
                    ?.takeIf { it.startsWith("Q") }
            }
        }
        val filmGenres = titleToId.mapValues { (_, id) ->
            genreIds(entities.optJSONObject(id) ?: JSONObject()).distinct()
        }
        val relatedIds = filmGenres.values.flatten().distinct()
        if (relatedIds.isEmpty()) return emptyMap()

        val labelIds = URLEncoder.encode(relatedIds.joinToString("|"), "UTF-8")
        val labelsUrl = "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=" +
            labelIds + "&props=labels&languages=it|en&format=json"
        val labelsPayload = cachedText(
            key = "wikidata-cinema-genre-labels:" + relatedIds.sorted().joinToString("|"),
            freshForMillis = TimeUnit.DAYS.toMillis(30),
            allowStaleForMillis = TimeUnit.DAYS.toMillis(90)
        ) {
            client.newCall(
                Request.Builder().url(labelsUrl)
                    .header("User-Agent", "Alfred-Android/0.13.8 (cinema recommendation metadata)")
                    .header("Accept", "application/json").build()
            ).execute().use { response ->
                if (!response.isSuccessful) throw java.io.IOException("Wikidata HTTP " + response.code)
                response.body?.string().orEmpty()
            }
        }
        val labelEntities = JSONObject(labelsPayload).optJSONObject("entities") ?: JSONObject()
        val labels = mutableMapOf<String, String>()
        labelEntities.keys().asSequence().forEach { id ->
            val entityLabels = labelEntities.optJSONObject(id)?.optJSONObject("labels")
            val label = entityLabels?.optJSONObject("it")?.optString("value")
                ?.takeIf { it.isNotBlank() }
                ?: entityLabels?.optJSONObject("en")?.optString("value")
            if (!label.isNullOrBlank()) labels[id] = label
        }
        return filmGenres.mapValues { (_, idsForFilm) ->
            idsForFilm.mapNotNull { labels[it] }.distinct()
        }
    }

    /**
     * Finds already-released films from explicit user filters, then ranks candidates
     * by tone/genre fit and by the taste profile inferred from the personal archive.
     */
    fun recommendFilms(
        filters: FilmSuggestionFilters,
        archive: List<FilmEntry>,
        today: LocalDate = LocalDate.now()
    ): List<FilmSuggestion> {
        val periodRange = when (filters.period) {
            "pre_1970" -> 1800 to 1969
            "1970s_80s" -> 1970 to 1989
            "1990s" -> 1990 to 1999
            "2000s" -> 2000 to 2009
            "2010s" -> 2010 to 2019
            "2020s" -> 2020 to today.year
            else -> null
        }

        val requestedGenres = when (filters.tone) {
            "light" -> listOf("comedy film", "family film", "adventure film")
            "intense" -> listOf("drama film", "crime film", "thriller film", "historical film")
            "dark" -> listOf("horror film", "thriller film", "mystery film", "crime film")
            "contemplative" -> listOf("drama film", "romance film", "documentary film", "historical film")
            else -> emptyList()
        }.let { mood ->
            if (filters.genre != "any") genreTerms[filters.genre].orEmpty()
            else mood
        }

        val countryIds = originCountryIds[filters.origin].orEmpty()
        val runtimeConstraint = when (filters.duration) {
            "short" -> "FILTER(?runtime <= 90)"
            "standard" -> "FILTER(?runtime >= 90 && ?runtime <= 120)"
            "long" -> "FILTER(?runtime >= 120)"
            else -> ""
        }

        val archivedTitles = archive.map { normalizeTitle(it.title) }.toSet()
        val yearBounds = periodRange ?: (1800 to today.year)
        val startDate = yearBounds.first.toString().padStart(4, '0') + "-01-01T00:00:00Z"
        val endDate = (yearBounds.second + 1).toString().padStart(4, '0') + "-01-01T00:00:00Z"

        // First fetch only Wikidata IDs and release dates. Avoid label-service calls
        // and large aggregates over every matching film; enrich only the top 40 IDs
        // with the ordinary Wikidata Entity API afterwards.
        val query = buildString {
            append("PREFIX wd: <http://www.wikidata.org/entity/>\n")
            append("PREFIX wdt: <http://www.wikidata.org/prop/direct/>\n")
            append("PREFIX xsd: <http://www.w3.org/2001/XMLSchema#>\n")
            append("PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#>\n")
            append("SELECT ?film (MIN(?releaseDate) AS ?firstReleaseDate) WHERE {\n")
            if (requestedGenres.isNotEmpty()) {
                val labels = requestedGenres.joinToString(" ") { "\""+it+"\"@en" }
                append("  VALUES ?wantedGenreLabel { " + labels + " }\n")
                append("  ?wantedGenre rdfs:label ?wantedGenreLabel.\n")
                append("  ?film wdt:P136 ?wantedGenre.\n")
            }
            if (countryIds.isNotEmpty()) {
                append("  VALUES ?wantedCountry { ")
                append(countryIds.joinToString(" ") { "wd:" + it })
                append(" }\n")
                append("  ?film wdt:P495 ?wantedCountry.\n")
            }
            append("  ?film wdt:P31 wd:Q11424; wdt:P577 ?releaseDate.\n")
            append("  FILTER(?releaseDate >= \"" + startDate + "\"^^xsd:dateTime && ?releaseDate < \"" + endDate + "\"^^xsd:dateTime)\n")
            if (runtimeConstraint.isNotBlank()) {
                append("  ?film wdt:P2047 ?runtime.\n")
                append("  " + runtimeConstraint + "\n")
            }
            append("}\nGROUP BY ?film\n")
            append("ORDER BY DESC(?firstReleaseDate)\n")
            append("LIMIT 40")
        }

        val request = Request.Builder()
            .url("https://query-next.wikidata.org/sparql?format=json")
            .post(FormBody.Builder().add("query", query).build())
            .header("User-Agent", "Alfred-Android/0.13.7 (https://github.com/ferdinandofiorentino93-svg/Analisi-Film; cinema discovery)")
            .header("Accept", "application/sparql-results+json")
            .build()

        val responseJson = cachedText(
            key = "wikidata-recommendations:" + query,
            freshForMillis = TimeUnit.HOURS.toMillis(12),
            allowStaleForMillis = TimeUnit.DAYS.toMillis(7)
        ) {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val message = when (response.code) {
                        400 -> "La ricerca del catalogo cinematografico non ha accettato i filtri. Prova a semplificare i criteri."
                        429 -> "Il catalogo è momentaneamente occupato. Riprova tra poco."
                        502, 503, 504 -> "Il catalogo cinematografico non risponde in questo momento. Riprova tra poco."
                        else -> "Ricerca cinematografica non riuscita (codice " + response.code + ")."
                    }
                    throw java.io.IOException(message)
                }
                response.body?.string().orEmpty()
            }
        }
        val rows = JSONObject(responseJson)
            .optJSONObject("results")?.optJSONArray("bindings") ?: JSONArray()

        fun linkedIds(entity: JSONObject, property: String): List<String> {
            val claims = entity.optJSONObject("claims")?.optJSONArray(property) ?: return emptyList()
            return (0 until claims.length()).mapNotNull { index ->
                claims.optJSONObject(index)?.optJSONObject("mainsnak")
                    ?.optJSONObject("datavalue")?.optJSONObject("value")?.optString("id")
                    ?.takeIf { it.startsWith("Q") }
            }
        }

        val filmIds = (0 until rows.length()).mapNotNull { index ->
            rows.optJSONObject(index)?.optJSONObject("film")?.optString("value")
                ?.substringAfterLast("/")?.takeIf { it.startsWith("Q") }
        }.distinct()

        if (filmIds.isEmpty()) return emptyList()

        val entityIds = URLEncoder.encode(filmIds.joinToString("|"), "UTF-8")
        val entityUrl = "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=" +
            entityIds + "&props=labels|descriptions|claims|sitelinks&languages=it|en&sitefilter=itwiki|enwiki&format=json"
        val entityRequest = Request.Builder()
            .url(entityUrl)
            .header("User-Agent", "Alfred-Android/0.13.7 (https://github.com/ferdinandofiorentino-svg/Analisi-Film; film metadata)")
            .header("Accept", "application/json")
            .build()
        val entitiesJson = cachedText(
            key = "wikidata-film-entities:" + filmIds.joinToString("|"),
            freshForMillis = TimeUnit.DAYS.toMillis(7),
            allowStaleForMillis = TimeUnit.DAYS.toMillis(30)
        ) {
            client.newCall(entityRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    throw java.io.IOException("Dettagli dei film non disponibili (codice " + response.code + ").")
                }
                response.body?.string().orEmpty()
            }
        }
        val entities = JSONObject(entitiesJson).optJSONObject("entities") ?: JSONObject()

        val relatedIds = filmIds.flatMap { id ->
            val entity = entities.optJSONObject(id) ?: return@flatMap emptyList()
            linkedIds(entity, "P57") + linkedIds(entity, "P136") + linkedIds(entity, "P495")
        }.distinct()
        val relatedLabels = mutableMapOf<String, String>()
        relatedIds.chunked(40).forEach { batch ->
            val encodedIds = URLEncoder.encode(batch.joinToString("|"), "UTF-8")
            val labelsUrl = "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=" +
                encodedIds + "&props=labels&languages=it|en&format=json"
            val labelsRequest = Request.Builder()
                .url(labelsUrl)
                .header("User-Agent", "Alfred-Android/0.13.7 (https://github.com/ferdinandofiorentino-svg/Analisi-Film; film labels)")
                .header("Accept", "application/json")
                .build()
            val labelsJson = cachedText(
                key = "wikidata-related-labels:" + batch.joinToString("|"),
                freshForMillis = TimeUnit.DAYS.toMillis(30),
                allowStaleForMillis = TimeUnit.DAYS.toMillis(90)
            ) {
                client.newCall(labelsRequest).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw java.io.IOException("Etichette dei metadati non disponibili (codice " + response.code + ").")
                    }
                    response.body?.string().orEmpty()
                }
            }
            val labelEntities = JSONObject(labelsJson).optJSONObject("entities") ?: JSONObject()
            val keys = labelEntities.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val labels = labelEntities.optJSONObject(id)?.optJSONObject("labels")
                val label = labels?.optJSONObject("it")?.optString("value")
                    ?.takeIf { it.isNotBlank() }
                    ?: labels?.optJSONObject("en")?.optString("value")
                if (!label.isNullOrBlank()) relatedLabels[id] = label
            }
        }

        val archiveGenreWeights = linkedMapOf<String, Double>()
        archive.forEach { film ->
            val weight = when (film.rating) {
                5 -> 2.5
                4 -> 2.0
                3 -> 1.0
                2 -> 0.5
                1 -> 0.25
                else -> 0.8
            }
            film.genres.split(Regex("[,;/·]"))
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() }
                .forEach { genre -> archiveGenreWeights[genre] = (archiveGenreWeights[genre] ?: 0.0) + weight }
        }

        val suggestions = (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val uri = row.optJSONObject("film")?.optString("value").orEmpty()
            val id = uri.substringAfterLast('/').takeIf { it.startsWith("Q") } ?: return@mapNotNull null
            val entity = entities.optJSONObject(id) ?: return@mapNotNull null
            val labels = entity.optJSONObject("labels")
            val title = labels?.optJSONObject("it")?.optString("value")
                ?.takeIf { it.isNotBlank() }
                ?: labels?.optJSONObject("en")?.optString("value").orEmpty()
            if (title.isBlank() || normalizeTitle(title) in archivedTitles) return@mapNotNull null

            val date = row.optJSONObject("firstReleaseDate")?.optString("value").orEmpty()
            val year = Regex("(?:18|19|20)\\d{2}").find(date)?.value.orEmpty()
            if (year.isBlank()) return@mapNotNull null

            val genres = linkedIds(entity, "P136").mapNotNull { relatedLabels[it] }.distinct()
            val country = linkedIds(entity, "P495").mapNotNull { relatedLabels[it] }.joinToString(", ")
            val director = linkedIds(entity, "P57").mapNotNull { relatedLabels[it] }.joinToString(", ")
            val descriptions = entity.optJSONObject("descriptions")
            val overview = descriptions?.optJSONObject("it")?.optString("value")
                ?.takeIf { it.isNotBlank() }
                ?: descriptions?.optJSONObject("en")?.optString("value").orEmpty()
            val sitelinks = entity.optJSONObject("sitelinks")?.length()?.toDouble() ?: 0.0

            val archiveMatches = genres.sumOf { archiveGenreWeights[it.lowercase()] ?: 0.0 }
            val explicitGenre = filters.genre != "any" && genres.any { genre ->
                genre.contains(filters.genre.replace('_', ' '), ignoreCase = true) ||
                    genreTerms[filters.genre].orEmpty().any { term -> genre.contains(term, ignoreCase = true) }
            }
            val score = (if (explicitGenre) 12.0 else 0.0) + archiveMatches +
                (if (requestedGenres.isNotEmpty()) requestedGenres.count { term -> genres.any { it.contains(term, true) } } * 3.0 else 0.0)

            val reason = when {
                filters.genre != "any" -> "Selezionato per il genere richiesto: " + (genreLabels[filters.genre] ?: filters.genre) + "."
                filters.tone != "any" -> "Selezionato per l'atmosfera richiesta."
                archiveMatches > 0.0 -> "In sintonia con i generi che hai apprezzato nella tua cineteca."
                else -> "Una proposta per ampliare il tuo percorso cinematografico."
            }

            Triple(
                FilmSuggestion(
                    id = id,
                    title = title,
                    year = year,
                    genres = genres.joinToString(", "),
                    overview = overview,
                    sourceUrl = "https://www.wikidata.org/wiki/" + id,
                    matchReason = reason + if (sitelinks > 0) " Scheda documentata su Wikidata." else ""
                ),
                score,
                sitelinks
            )
        }

        val ranked = suggestions
            .sortedWith(
                compareByDescending<Triple<FilmSuggestion, Double, Double>> { it.second }
                    .thenByDescending { if (filters.style == "critics") it.third else 0.0 }
                    .thenBy { if (filters.style == "discovery") it.third else 0.0 }
                    .thenByDescending { it.first.year }
            )
            .take(18)
            .map { it.first }

        // Resolve only the first two artworks here to limit external image traffic.
        // Remaining cards use Alfred's original typographic cover.
        return ranked.mapIndexed { index, film ->
            if (index >= 2) return@mapIndexed film
            val poster = runCatching { posterForFilm(film.title, film.year) }.getOrNull()
                ?: return@mapIndexed film
            film.copy(
                posterUrl = poster.imageUrl,
                posterAttribution = poster.attribution,
                posterLicense = poster.license,
                posterLicenseUrl = poster.licenseUrl,
                posterSourceUrl = poster.sourceUrl
            )
        }
    }

    private companion object {
        val EMPTY_POSTER = PosterAsset("", "", "", "", "")

        val genreLabels = mapOf(
            "drama" to "dramma", "comedy" to "commedia", "thriller" to "thriller",
            "crime" to "crime", "science_fiction" to "fantascienza", "horror" to "horror",
            "romance" to "romantico", "adventure" to "avventura", "action" to "azione",
            "animation" to "animazione", "documentary" to "documentario", "mystery" to "mistero",
            "historical" to "storico", "fantasy" to "fantasy", "western" to "western"
        )

        val genreTerms = mapOf(
            "drama" to listOf("drama film"),
            "comedy" to listOf("comedy film"),
            "thriller" to listOf("thriller film"),
            "crime" to listOf("crime film"),
            "science_fiction" to listOf("science fiction film", "science fiction"),
            "horror" to listOf("horror film"),
            "romance" to listOf("romance film"),
            "adventure" to listOf("adventure film"),
            "action" to listOf("action film"),
            "animation" to listOf("animated film", "animation film"),
            "documentary" to listOf("documentary film"),
            "mystery" to listOf("mystery film"),
            "historical" to listOf("historical film"),
            "fantasy" to listOf("fantasy film"),
            "western" to listOf("western film")
        )

        val originCountryIds = mapOf(
            "italy" to listOf("Q38"),
            "europe" to listOf(
                "Q40", "Q31", "Q219", "Q39", "Q644636", "Q213", "Q183", "Q35", "Q191",
                "Q29", "Q33", "Q142", "Q145", "Q41", "Q224", "Q28", "Q27", "Q189", "Q37",
                "Q32", "Q211", "Q233", "Q55", "Q20", "Q36", "Q45", "Q218", "Q34", "Q215", "Q214", "Q38"
            ),
            "north_america" to listOf("Q30", "Q16", "Q96"),
            "asia" to listOf("Q148", "Q8646", "Q668", "Q794", "Q17", "Q884", "Q869", "Q865", "Q902", "Q843", "Q928", "Q252", "Q833", "Q881"),
            "japan" to listOf("Q17"),
            "korea" to listOf("Q884")
        )
    }

    fun streaming(title: String): List<WebSource> {
        val cleanTitle = title.trim()
        val encoded = URLEncoder.encode(cleanTitle, "UTF-8")
        val justWatchUrl = "https://www.justwatch.com/it/cerca?q=$encoded"
        return listOf(
            WebSource(
                "Cerca «$cleanTitle» su JustWatch Italia",
                justWatchUrl,
                "Apri JustWatch Italia per verificare le piattaforme, le modalità di visione e la disponibilità aggiornata del film."
            )
        )
    }
}
