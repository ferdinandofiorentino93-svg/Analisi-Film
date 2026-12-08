package it.fuoricampo.ai

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WebSource(val title: String, val url: String, val extract: String)

class FilmResearch {
    private val client = OkHttpClient.Builder().callTimeout(18, TimeUnit.SECONDS).build()
    fun search(query: String, tmdbToken: String = ""): List<WebSource> {
        val sources = mutableListOf<WebSource>()
        val encoded = URLEncoder.encode(query, "UTF-8")
        try {
            val url = "https://it.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&utf8=1&srlimit=4"
            val request = Request.Builder().url(url).header("User-Agent", "FuoriCampoAI/0.1 Android").build()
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
                    if (rows != null) for (i in 0 until minOf(rows.length(), 4)) {
                        val row = rows.getJSONObject(i)
                        sources += WebSource(row.optString("title"), "https://www.themoviedb.org/movie/" + row.optInt("id"), row.optString("overview"))
                    }
                }
            }
        } catch (_: Exception) {}
        return sources.distinctBy { it.url }.take(8)
    }
}
