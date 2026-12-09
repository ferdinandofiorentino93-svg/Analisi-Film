package it.fuoricampo.ai

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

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
            runCatching { searchTmdbFilms(clean, tmdbToken) + searchTmdbSeries(clean, tmdbToken) }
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
            .distinctBy { it.mediaType + "|" + normalizeTitle(it.title) + "|" + it.year }
            .take(16)
    }

    /**
     * Retrieves a real poster for the offline Film of the Day selection.
     * TMDB is preferred when the user has configured a token; Wikipedia's
     * page-image API is used as a no-token fallback.
     */
    fun findDailyFilmPoster(title: String, year: String, tmdbToken: String = ""): String {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return ""

        if (tmdbToken.isNotBlank()) {
            val tmdbPoster = runCatching {
                val encoded = URLEncoder.encode(cleanTitle, "UTF-8")
                val yearQuery = year.takeIf { it.length == 4 }?.let { "&year=$it" }.orEmpty()
                val url = "https://api.themoviedb.org/3/search/movie?query=$encoded$yearQuery&language=it-IT&include_adult=false"
                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $tmdbToken")
                    .header("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use ""
                    val rows = JSONObject(response.body?.string().orEmpty()).optJSONArray("results")
                        ?: return@use ""
                    val candidates = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
                    val normalized = normalizeTitle(cleanTitle)
                    val exactTitleAndYear = candidates.firstOrNull { item ->
                        val candidateTitle = normalizeTitle(item.optString("title"))
                        val originalTitle = normalizeTitle(item.optString("original_title"))
                        val sameTitle = candidateTitle == normalized || originalTitle == normalized
                        val sameYear = year.isBlank() || item.optString("release_date").startsWith(year)
                        sameTitle && sameYear
                    }
                    val exactTitle = candidates.firstOrNull { item ->
                        normalizeTitle(item.optString("title")) == normalized ||
                            normalizeTitle(item.optString("original_title")) == normalized
                    }
                    val sameYear = candidates.firstOrNull {
                        year.isNotBlank() && it.optString("release_date").startsWith(year)
                    }
                    val selected = exactTitleAndYear ?: exactTitle ?: sameYear ?: candidates.firstOrNull()
                    val posterPath = selected?.optString("poster_path").orEmpty()
                    if (posterPath.isBlank() || posterPath == "null") "" 
                    else "https://image.tmdb.org/t/p/w500$posterPath"
                }
            }.getOrDefault("")
            if (tmdbPoster.isNotBlank()) return tmdbPoster
        }

        return runCatching {
            val encoded = URLEncoder.encode("$cleanTitle film", "UTF-8")
            val url = "https://it.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$encoded&gsrlimit=6&prop=pageimages&piprop=thumbnail&pithumbsize=900&format=json&redirects=1"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Alfred Android (cinema companion)")
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use ""
                val pages = JSONObject(response.body?.string().orEmpty())
                    .optJSONObject("query")?.optJSONObject("pages")
                    ?: return@use ""
                val candidates = pages.keys().asSequence()
                    .mapNotNull { key -> pages.optJSONObject(key) }
                    .sortedBy { it.optInt("index", Int.MAX_VALUE) }
                    .toList()
                val normalized = normalizeTitle(cleanTitle)
                val selected = candidates.firstOrNull {
                    normalizeTitle(it.optString("title")) == normalized
                } ?: candidates.firstOrNull {
                    normalizeTitle(it.optString("title")).contains(normalized)
                } ?: candidates.firstOrNull {
                    it.optJSONObject("thumbnail")?.optString("source").orEmpty().isNotBlank()
                }
                selected?.optJSONObject("thumbnail")?.optString("source").orEmpty()
            }
        }.getOrDefault("")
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


    private fun searchTmdbSeries(query:String,token:String):List<FilmSearchResult>{
        val encoded=URLEncoder.encode(query,"UTF-8")
        val url="https://api.themoviedb.org/3/search/tv?query=$encoded&language=it-IT&include_adult=false"
        val request=Request.Builder()
            .url(url)
            .header("Authorization","Bearer $token")
            .header("Accept","application/json")
            .build()
        return client.newCall(request).execute().use{response->
            if(!response.isSuccessful)throw java.io.IOException("TMDB serie: codice ${response.code}")
            val rows=JSONObject(response.body?.string().orEmpty()).optJSONArray("results")
                ?: return@use emptyList()
            (0 until minOf(rows.length(),12)).mapNotNull{index->
                val row=rows.optJSONObject(index)?:return@mapNotNull null
                val id=row.optInt("id")
                val title=row.optString("name").trim()
                if(id<=0||title.isBlank())return@mapNotNull null
                val firstAirDate=row.optString("first_air_date")
                FilmSearchResult(
                    id="tmdb:tv:$id",
                    title=title,
                    mediaType="tv",
                    originalTitle=row.optString("original_name"),
                    year=firstAirDate.take(4),
                    overview=row.optString("overview"),
                    posterUrl=row.optString("poster_path")
                        .takeIf{it.isNotBlank()&&it!="null"}
                        ?.let{"https://image.tmdb.org/t/p/w500$it"}.orEmpty(),
                    sourceUrl="https://www.themoviedb.org/tv/$id"
                )
            }
        }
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

    fun enrichFilm(result:FilmSearchResult,tmdbToken:String=""):FilmSearchResult{
        if(!result.id.startsWith("tmdb:")||tmdbToken.isBlank())return result
        val isSeries=result.mediaType=="tv"
        val id=if(isSeries)result.id.removePrefix("tmdb:tv:") else result.id.removePrefix("tmdb:")
        return try{
            val path=if(isSeries)"tv" else "movie"
            val url="https://api.themoviedb.org/3/$path/$id?language=it-IT&append_to_response=credits"
            val request=Request.Builder().url(url).header("Authorization","Bearer $tmdbToken").build()
            client.newCall(request).execute().use{response->
                if(!response.isSuccessful)return@use result
                val item=JSONObject(response.body?.string().orEmpty())
                val contributors=if(isSeries){
                    val creators=item.optJSONArray("created_by")
                    if(creators==null)"" else (0 until creators.length())
                        .mapNotNull{creators.optJSONObject(it)?.optString("name")?.takeIf{n->n.isNotBlank()}}
                        .distinct().joinToString(", ")
                }else{
                    val crew=item.optJSONObject("credits")?.optJSONArray("crew")
                    var director=""
                    if(crew!=null)for(index in 0 until crew.length()){
                        val person=crew.optJSONObject(index)?:continue
                        if(person.optString("job")=="Director"){
                            director=person.optString("name")
                            break
                        }
                    }
                    director
                }
                val genresArray=item.optJSONArray("genres")
                val genres=if(genresArray==null)result.genres else
                    (0 until genresArray.length())
                        .mapNotNull{genresArray.optJSONObject(it)?.optString("name")}
                        .filter{it.isNotBlank()}.joinToString(", ")
                val country=if(isSeries){
                    val origins=item.optJSONArray("origin_country")
                    if(origins==null)result.country else
                        (0 until origins.length()).mapNotNull{index->
                            val code=origins.optString(index)
                            code.takeIf{it.isNotBlank()}?.let{Locale("",it).getDisplayCountry(Locale.ITALIAN)}
                                ?.takeIf{it.isNotBlank()}
                        }.joinToString(", ").ifBlank{result.country}
                }else{
                    val countries=item.optJSONArray("production_countries")
                    if(countries==null)result.country else
                        (0 until countries.length())
                            .mapNotNull{countries.optJSONObject(it)?.optString("name")}
                            .filter{it.isNotBlank()}.joinToString(", ")
                }
                val title=if(isSeries)item.optString("name").ifBlank{result.title}
                    else item.optString("title").ifBlank{result.title}
                val original=if(isSeries)item.optString("original_name").ifBlank{result.originalTitle}
                    else item.optString("original_title").ifBlank{result.originalTitle}
                val release=if(isSeries)item.optString("first_air_date") else item.optString("release_date")
                val runtimeLabel=if(isSeries){
                    val episodeTimes=item.optJSONArray("episode_run_time")
                    episodeTimes?.let{times->
                        (0 until times.length()).map{times.optInt(it)}.firstOrNull{it>0}
                    }?.let{"$it min per episodio"}.orEmpty()
                }else{
                    item.optInt("runtime",0).takeIf{it>0}?.let{"$it min"}.orEmpty()
                }
                val seasonCount=if(isSeries)item.optInt("number_of_seasons",0)else 0
                val episodeCount=if(isSeries)item.optInt("number_of_episodes",0)else 0
                val seriesStatus=if(isSeries)item.optString("status")else ""
                result.copy(
                    title=title,
                    originalTitle=original,
                    year=release.take(4).ifBlank{result.year},
                    director=contributors,
                    genres=genres,
                    country=country,
                    overview=item.optString("overview").ifBlank{result.overview},
                    posterUrl=item.optString("poster_path").takeIf{it.isNotBlank()&&it!="null"}
                        ?.let{"https://image.tmdb.org/t/p/w500$it"}?:result.posterUrl,
                    runtimeLabel=runtimeLabel,
                    seasonCount=seasonCount,
                    episodeCount=episodeCount,
                    seriesStatus=seriesStatus,
                    sourceUrl="https://www.themoviedb.org/$path/$id"
                )
            }
        }catch(_:Exception){result}
    }

    fun streaming(title:String,mediaType:String="movie",tmdbToken:String=""):StreamingLookup{
        val clean=title.trim()
        val type=if(mediaType=="tv")"tv" else "movie"
        val encoded=URLEncoder.encode(clean,"UTF-8")
        val justWatchUrl="https://www.justwatch.com/it/cerca?q=$encoded"
        fun fallback(message:String)=StreamingLookup(
            detail=null,
            providers=listOf(
                WebSource(
                    "Cerca «$clean» su JustWatch Italia",
                    justWatchUrl,
                    message
                )
            )
        )
        if(tmdbToken.isBlank()){
            return fallback("Apri JustWatch per verificare la disponibilità aggiornata in Italia. Per mostrare scheda, provider e categorie direttamente in Alfred, inserisci il token TMDB nelle Impostazioni.")
        }

        return try{
            val searchUrl="https://api.themoviedb.org/3/search/$type?query=$encoded&language=it-IT&include_adult=false"
            val searchRequest=Request.Builder().url(searchUrl)
                .header("Authorization","Bearer $tmdbToken").build()
            val searchRow=client.newCall(searchRequest).execute().use{response->
                if(!response.isSuccessful)throw java.io.IOException("Ricerca TMDB: codice ${response.code}")
                val rows=JSONObject(response.body?.string().orEmpty()).optJSONArray("results")
                rows?.optJSONObject(0)
            }?:return fallback("Non ho trovato una scheda TMDB corrispondente. Controlla la disponibilità su JustWatch Italia.")

            val id=searchRow.optInt("id")
            if(id<=0)return fallback("La scheda trovata non contiene un identificativo valido. Verifica su JustWatch Italia.")
            val titleValue=if(type=="tv")searchRow.optString("name") else searchRow.optString("title")
            val originalValue=if(type=="tv")searchRow.optString("original_name") else searchRow.optString("original_title")
            val dateValue=if(type=="tv")searchRow.optString("first_air_date") else searchRow.optString("release_date")
            val posterValue=searchRow.optString("poster_path")
            var detail=StreamingTitleDetail(
                id=id,
                title=titleValue.ifBlank{clean},
                originalTitle=originalValue,
                mediaType=type,
                year=dateValue.take(4),
                overview=searchRow.optString("overview"),
                posterUrl=posterValue.takeIf{it.isNotBlank()&&it!="null"}
                    ?.let{"https://image.tmdb.org/t/p/w500$it"}.orEmpty(),
                catalogId="tmdb:$type:$id",
                rating=searchRow.optDouble("vote_average",0.0)
            )

            val detailUrl="https://api.themoviedb.org/3/$type/$id?language=it-IT"
            runCatching{
                val request=Request.Builder().url(detailUrl)
                    .header("Authorization","Bearer $tmdbToken").build()
                client.newCall(request).execute().use{response->
                    if(response.isSuccessful){
                        val item=JSONObject(response.body?.string().orEmpty())
                        val genres=item.optJSONArray("genres")
                        val genreText=if(genres==null)"" else
                            (0 until genres.length()).mapNotNull{genres.optJSONObject(it)?.optString("name")}
                                .filter{it.isNotBlank()}.joinToString(", ")
                        val runtime=if(type=="tv"){
                            val episodes=item.optJSONArray("episode_run_time")
                            episodes?.let{data->
                                (0 until data.length()).map{data.optInt(it)}.firstOrNull{it>0}
                            }?.let{"$it min per episodio"}.orEmpty()
                        }else{
                            item.optInt("runtime",0).takeIf{it>0}?.let{"$it min"}.orEmpty()
                        }
                        val fullTitle=if(type=="tv")item.optString("name") else item.optString("title")
                        val fullOriginal=if(type=="tv")item.optString("original_name") else item.optString("original_title")
                        val fullDate=if(type=="tv")item.optString("first_air_date") else item.optString("release_date")
                        val creators=if(type=="tv"){
                            val rows=item.optJSONArray("created_by")
                            rows?.let{data->
                                (0 until data.length()).mapNotNull{data.optJSONObject(it)?.optString("name")?.takeIf{n->n.isNotBlank()}}
                                    .distinct().joinToString(", ")
                            }.orEmpty()
                        }else{
                            val crew=item.optJSONObject("credits")?.optJSONArray("crew")
                            crew?.let{data->
                                (0 until data.length()).mapNotNull{index->
                                    val person=data.optJSONObject(index)?:return@mapNotNull null
                                    if(person.optString("job")=="Director")person.optString("name").takeIf{it.isNotBlank()} else null
                                }.firstOrNull().orEmpty()
                            }.orEmpty()
                        }
                        val country=if(type=="tv"){
                            val origins=item.optJSONArray("origin_country")
                            origins?.let{data->
                                (0 until data.length()).mapNotNull{index->
                                    val code=data.optString(index)
                                    code.takeIf{it.isNotBlank()}?.let{Locale("",it).getDisplayCountry(Locale.ITALIAN)}
                                        ?.takeIf{it.isNotBlank()}
                                }.joinToString(", ")
                            }.orEmpty()
                        }else{
                            val countries=item.optJSONArray("production_countries")
                            countries?.let{data->
                                (0 until data.length()).mapNotNull{data.optJSONObject(it)?.optString("name")?.takeIf{n->n.isNotBlank()}}
                                    .joinToString(", ")
                            }.orEmpty()
                        }
                        val seasonCount=if(type=="tv")item.optInt("number_of_seasons",0)else 0
                        val episodeCount=if(type=="tv")item.optInt("number_of_episodes",0)else 0
                        val seriesStatus=if(type=="tv")item.optString("status")else ""
                        detail=detail.copy(
                            title=fullTitle.ifBlank{detail.title},
                            originalTitle=fullOriginal.ifBlank{detail.originalTitle},
                            year=fullDate.take(4).ifBlank{detail.year},
                            overview=item.optString("overview").ifBlank{detail.overview},
                            posterUrl=item.optString("poster_path").takeIf{it.isNotBlank()&&it!="null"}
                                ?.let{"https://image.tmdb.org/t/p/w500$it"}?:detail.posterUrl,
                            genres=genreText,
                            country=country,
                            creators=creators,
                            rating=item.optDouble("vote_average",detail.rating),
                            runtimeLabel=runtime,
                            seasonCount=seasonCount,
                            episodeCount=episodeCount,
                            seriesStatus=seriesStatus
                        )
                    }
                }
            }

            val providersUrl="https://api.themoviedb.org/3/$type/$id/watch/providers"
            val providers=runCatching{
                client.newCall(
                    Request.Builder().url(providersUrl).header("Authorization","Bearer $tmdbToken").build()
                ).execute().use{response->
                    if(!response.isSuccessful)return@use emptyList<WebSource>()
                    val italy=JSONObject(response.body?.string().orEmpty())
                        .optJSONObject("results")?.optJSONObject("IT")
                        ?:return@use emptyList<WebSource>()
                    val watchLink=italy.optString("link").ifBlank{justWatchUrl}
                    val result=mutableListOf<WebSource>()
                    val categories=listOf(
                        "free" to "Gratuito",
                        "ads" to "Gratuito con pubblicità",
                        "flatrate" to "Incluso in abbonamento",
                        "rent" to "Noleggio",
                        "buy" to "Acquisto digitale"
                    )
                    categories.forEach{(key,label)->
                        val rows=italy.optJSONArray(key)?:return@forEach
                        for(index in 0 until rows.length()){
                            val provider=rows.optJSONObject(index)?.optString("provider_name").orEmpty()
                            if(provider.isNotBlank())result+=WebSource(provider,watchLink,label)
                        }
                    }
                    result.distinctBy{it.title to it.extract}.take(15)
                }
            }.getOrDefault(emptyList())
            val providerList=if(providers.isEmpty()){
                listOf(WebSource(
                    "Verifica su JustWatch Italia",
                    justWatchUrl,
                    "TMDB non segnala provider italiani per questa scheda. Il catalogo può cambiare: controlla la ricerca su JustWatch."
                ))
            }else{
                providers+WebSource(
                    "Apri la scheda streaming completa",
                    justWatchUrl,
                    "Verifica eventuali variazioni di catalogo, prezzi e disponibilità."
                )
            }
            StreamingLookup(detail,providerList)
        }catch(_:Exception){
            fallback("La ricerca TMDB non è riuscita. Apri JustWatch per controllare la disponibilità in Italia.")
        }
    }

}
