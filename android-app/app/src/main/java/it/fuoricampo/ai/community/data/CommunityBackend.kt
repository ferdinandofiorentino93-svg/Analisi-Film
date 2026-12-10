package it.fuoricampo.ai.community.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import it.fuoricampo.ai.community.config.CommunityConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.KeyStore
import java.time.Instant
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class CommunityUserSession(
    val userId: String,
    val email: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long
)

data class CommunityProfileRecord(
    val userId: String,
    val username: String,
    val displayName: String,
    val bio: String,
    val visibility: String
)

data class CommunityInterestRecord(
    val type: String,
    val key: String,
    val priority: Int = 1
)

data class CommunityDiscussionRecord(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorUsername: String,
    val body: String,
    val topic: String,
    val createdAt: String,
    val likesCount: Int,
    val likedByMe: Boolean
)

data class CommunityNotificationRecord(
    val id: String,
    val category: String,
    val title: String,
    val body: String,
    val createdAt: String,
    val readAt: String?
)

data class CommunityNotificationPreferenceRecord(
    val category: String,
    val enabled: Boolean
)

data class WatchTogetherSessionRecord(
    val id: String,
    val hostId: String,
    val hostName: String,
    val hostUsername: String,
    val filmTitle: String,
    val filmYear: Int?,
    val synopsis: String,
    val runtimeMinutes: Int,
    val breakMinutes: Int,
    val status: String,
    val startedAt: String?,
    val discussionStage: Int,
    val createdAt: String,
    val participantCount: Int,
    val joinedByMe: Boolean
)

data class WatchTogetherMessageRecord(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorUsername: String,
    val authorType: String,
    val stage: Int,
    val body: String,
    val createdAt: String
)

data class DiscussionRoomRecord(
    val id: String,
    val hostId: String,
    val hostName: String,
    val hostUsername: String,
    val filmTitle: String,
    val filmYear: Int?,
    val director: String,
    val synopsis: String,
    val posterUrl: String,
    val hostAnalysis: String,
    val openingQuestion: String,
    val status: String,
    val discussionStage: Int,
    val createdAt: String,
    val participantCount: Int,
    val joinedByMe: Boolean
)

data class DiscussionRoomMessageRecord(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorUsername: String,
    val authorType: String,
    val stage: Int,
    val body: String,
    val createdAt: String
)

class CommunityApiException(
    val apiCode: String,
    val httpCode: Int,
    override val message: String
) : IOException(message)

/**
 * The Community backend uses Supabase's documented Auth and PostgREST HTTP APIs.
 * No service-role key or private credential is stored in this Android client.
 */
object CommunityBackend {
    private const val JSON_TYPE = "application/json; charset=utf-8"
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    private val sessionState = MutableStateFlow<CommunityUserSession?>(null)
    private var storage: EncryptedCommunitySessionStore? = null
    private val jsonType = JSON_TYPE.toMediaType()

    fun observeSession(): StateFlow<CommunityUserSession?> = sessionState

    fun currentSession(): CommunityUserSession? = sessionState.value

    suspend fun initialize(context: Context) {
        withContext(Dispatchers.IO) {
            if (storage == null) storage = EncryptedCommunitySessionStore(context.applicationContext)
            val restored = storage?.read()
            if (restored != null) {
                val parsed = runCatching { sessionFromJson(JSONObject(restored)) }.getOrNull()
                if (parsed != null) {
                    sessionState.value = parsed
                    if (parsed.expiresAt <= System.currentTimeMillis() / 1000 + 60) {
                        runCatching { refreshSession() }.onFailure {
                            sessionState.value = null
                            storage?.clear()
                        }
                    }
                } else {
                    storage?.clear()
                }
            }
        }
    }

    suspend fun register(email: String, password: String) {
        val body = JSONObject().put("email", email.trim()).put("password", password)
        val raw = request("/auth/v1/signup", "POST", body, authenticated = false)
        val response = JSONObject(raw)
        val user = response.optJSONObject("user") ?: response
        val id = user.optString("id")
        if (id.isBlank()) throw IOException("Registrazione non completata: risposta del servizio incompleta.")
    }

    suspend fun signIn(email: String, password: String): CommunityUserSession {
        val body = JSONObject().put("email", email.trim()).put("password", password)
        val response = JSONObject(request("/auth/v1/token?grant_type=password", "POST", body, authenticated = false))
        val session = sessionFromJson(response)
        if (session.userId.isBlank() || session.accessToken.isBlank() || session.refreshToken.isBlank()) {
            throw IOException("Risposta di accesso non valida.")
        }
        sessionState.value = session
        storage?.write(sessionToJson(session).toString())
        return session
    }

    suspend fun signOut() {
        val session = currentSession()
        if (session != null) {
            runCatching {
                request("/auth/v1/logout", "POST", JSONObject(), token = session.accessToken)
            }
        }
        sessionState.value = null
        storage?.clear()
    }

    suspend fun resendVerification(email: String) {
        val body = JSONObject().put("type", "signup").put("email", email.trim())
        request("/auth/v1/resend", "POST", body, authenticated = false)
    }

    suspend fun requestPasswordReset(email: String) {
        val body = JSONObject().put("email", email.trim())
        request("/auth/v1/recover", "POST", body, authenticated = false)
    }

    suspend fun refreshSession(): CommunityUserSession {
        val current = currentSession() ?: throw IOException("Sessione non disponibile.")
        val body = JSONObject().put("refresh_token", current.refreshToken)
        val response = JSONObject(request("/auth/v1/token?grant_type=refresh_token", "POST", body, authenticated = false))
        val refreshed = sessionFromJson(response)
        if (refreshed.accessToken.isBlank() || refreshed.refreshToken.isBlank()) {
            throw IOException("Non è stato possibile rinnovare la sessione.")
        }
        sessionState.value = refreshed
        storage?.write(sessionToJson(refreshed).toString())
        return refreshed
    }

    suspend fun getMyProfile(): CommunityProfileRecord? {
        val session = requireSession()
        val rows = JSONArray(request(
            "/rest/v1/profiles?select=id,username,display_name,bio,profile_visibility&id=eq.${session.userId}&limit=1",
            "GET"
        ))
        if (rows.length() == 0) return null
        return profileFromJson(rows.getJSONObject(0))
    }

    suspend fun saveMyProfile(
        username: String,
        displayName: String,
        bio: String,
        visibility: String
    ): CommunityProfileRecord {
        val session = requireSession()
        val safeUsername = username.trim().lowercase()
        if (!Regex("^[a-z0-9_]{3,24}$").matches(safeUsername)) {
            throw IOException("Il nome utente deve avere 3–24 caratteri: lettere minuscole, numeri o underscore.")
        }
        if (displayName.trim().isEmpty() || displayName.trim().length > 50) {
            throw IOException("Inserisci un nome visualizzato (massimo 50 caratteri).")
        }
        if (bio.length > 180) throw IOException("La presentazione può contenere al massimo 180 caratteri.")
        val body = JSONObject()
            .put("id", session.userId)
            .put("username", safeUsername)
            .put("display_name", displayName.trim())
            .put("bio", bio.trim())
            .put("profile_visibility", if (visibility == "public") "public" else "community")
            .put("updated_at", Instant.now().toString())
        val rows = JSONArray(request(
            "/rest/v1/profiles?on_conflict=id",
            "POST",
            body,
            prefer = "resolution=merge-duplicates,return=representation"
        ))
        if (rows.length() == 0) throw IOException("Il profilo non è stato salvato.")
        return profileFromJson(rows.getJSONObject(0))
    }

    suspend fun getMyInterests(): List<CommunityInterestRecord> {
        val session = requireSession()
        val rows = JSONArray(request(
            "/rest/v1/profile_interests?select=interest_type,interest_key,priority&user_id=eq.${session.userId}&order=interest_type.asc,interest_key.asc",
            "GET"
        ))
        return (0 until rows.length()).map { index ->
            val item = rows.getJSONObject(index)
            CommunityInterestRecord(
                type = item.optString("interest_type"),
                key = item.optString("interest_key"),
                priority = item.optInt("priority", 1)
            )
        }
    }

    suspend fun replaceMyInterests(interests: List<CommunityInterestRecord>) {
        val session = requireSession()
        request("/rest/v1/profile_interests?user_id=eq.${session.userId}", "DELETE")
        if (interests.isEmpty()) return
        val rows = JSONArray()
        interests.distinctBy { "${it.type}:${it.key}" }.forEach { interest ->
            rows.put(
                JSONObject()
                    .put("user_id", session.userId)
                    .put("interest_type", interest.type)
                    .put("interest_key", interest.key)
                    .put("priority", if (interest.priority == 2) 2 else 1)
            )
        }
        request("/rest/v1/profile_interests", "POST", rows)
    }

    suspend fun ensureDefaultNotificationPreferences() {
        val session = requireSession()
        val rows = JSONArray()
        listOf(
            "account_security",
            "replies_and_interactions",
            "invitations_and_activities",
            "scheduled_events",
            "alfred_updates"
        ).forEach { category ->
            rows.put(
                JSONObject()
                    .put("user_id", session.userId)
                    .put("category", category)
                    .put("in_app_enabled", true)
            )
        }
        request(
            "/rest/v1/notification_preferences?on_conflict=user_id,category",
            "POST",
            rows,
            prefer = "resolution=ignore-duplicates,return=minimal"
        )
    }

    suspend fun getNotificationPreferences(): List<CommunityNotificationPreferenceRecord> {
        val session = requireSession()
        val rows = JSONArray(request(
            "/rest/v1/notification_preferences?select=category,in_app_enabled&user_id=eq.${session.userId}&order=category.asc",
            "GET"
        ))
        return (0 until rows.length()).map { index ->
            val item = rows.getJSONObject(index)
            CommunityNotificationPreferenceRecord(item.optString("category"), item.optBoolean("in_app_enabled", true))
        }
    }

    suspend fun saveNotificationPreference(category: String, enabled: Boolean) {
        val session = requireSession()
        val body = JSONObject()
            .put("user_id", session.userId)
            .put("category", category)
            .put("in_app_enabled", enabled)
            .put("updated_at", Instant.now().toString())
        request(
            "/rest/v1/notification_preferences?on_conflict=user_id,category",
            "POST",
            body,
            prefer = "resolution=merge-duplicates,return=minimal"
        )
    }

    suspend fun getNotifications(): List<CommunityNotificationRecord> {
        val session = requireSession()
        val rows = JSONArray(request(
            "/rest/v1/notifications?select=id,category,title,body,created_at,read_at&user_id=eq.${session.userId}&order=created_at.desc&limit=40",
            "GET"
        ))
        return (0 until rows.length()).map { index ->
            val item = rows.getJSONObject(index)
            CommunityNotificationRecord(
                id = item.optString("id"),
                category = item.optString("category"),
                title = item.optString("title"),
                body = item.optString("body"),
                createdAt = item.optString("created_at"),
                readAt = item.optString("read_at").takeUnless { it.isBlank() || it == "null" }
            )
        }
    }

    suspend fun markNotificationRead(notificationId: String) {
        val session = requireSession()
        val body = JSONObject().put("read_at", Instant.now().toString())
        request(
            "/rest/v1/notifications?id=eq.${encode(notificationId)}&user_id=eq.${session.userId}",
            "PATCH",
            body,
            prefer = "return=minimal"
        )
    }

    suspend fun getFeed(): List<CommunityDiscussionRecord> {
        val session = requireSession()
        val rows = JSONArray(request(
            "/rest/v1/discussions?select=id,author_id,body,topic,created_at&order=created_at.desc&limit=40",
            "GET"
        ))
        if (rows.length() == 0) return emptyList()

        val discussions = (0 until rows.length()).map { index -> rows.getJSONObject(index) }
        val authorIds = discussions.map { it.optString("author_id") }.filter { it.isNotBlank() }.distinct()
        val profilesById = if (authorIds.isEmpty()) emptyMap() else {
            val filter = encode("in.(" + authorIds.joinToString(",") + ")")
            val profiles = JSONArray(request(
                "/rest/v1/profiles?select=id,username,display_name&id=$filter",
                "GET"
            ))
            (0 until profiles.length()).associate { index ->
                val item = profiles.getJSONObject(index)
                item.optString("id") to item
            }
        }
        val discussionIds = discussions.map { it.optString("id") }.filter { it.isNotBlank() }.distinct()
        val likesByDiscussion = mutableMapOf<String, Int>()
        val likedByMe = mutableSetOf<String>()
        if (discussionIds.isNotEmpty()) {
            val filter = encode("in.(" + discussionIds.joinToString(",") + ")")
            val likes = JSONArray(request(
                "/rest/v1/discussion_likes?select=discussion_id,user_id&discussion_id=$filter&limit=1500",
                "GET"
            ))
            for (index in 0 until likes.length()) {
                val like = likes.getJSONObject(index)
                val id = like.optString("discussion_id")
                likesByDiscussion[id] = (likesByDiscussion[id] ?: 0) + 1
                if (like.optString("user_id") == session.userId) likedByMe += id
            }
        }
        return discussions.map { item ->
            val id = item.optString("id")
            val authorId = item.optString("author_id")
            val author = profilesById[authorId]
            CommunityDiscussionRecord(
                id = id,
                authorId = authorId,
                authorName = author?.optString("display_name")?.ifBlank { "Cinefilo" } ?: "Cinefilo",
                authorUsername = author?.optString("username")?.ifBlank { "utente" } ?: "utente",
                body = item.optString("body"),
                topic = item.optString("topic", "cinema"),
                createdAt = item.optString("created_at"),
                likesCount = likesByDiscussion[id] ?: 0,
                likedByMe = id in likedByMe
            )
        }
    }

    suspend fun createDiscussion(body: String, topic: String = "cinema") {
        val session = requireSession()
        val text = body.trim()
        if (text.isEmpty() || text.length > 2000) throw IOException("Il messaggio deve contenere da 1 a 2.000 caratteri.")
        val payload = JSONObject()
            .put("author_id", session.userId)
            .put("body", text)
            .put("topic", topic.take(50))
        request("/rest/v1/discussions", "POST", payload, prefer = "return=minimal")
    }

    suspend fun toggleLike(discussionId: String, liked: Boolean) {
        val session = requireSession()
        if (liked) {
            request(
                "/rest/v1/discussion_likes?discussion_id=eq.${encode(discussionId)}&user_id=eq.${session.userId}",
                "DELETE"
            )
        } else {
            request(
                "/rest/v1/discussion_likes",
                "POST",
                JSONObject().put("discussion_id", discussionId).put("user_id", session.userId),
                prefer = "resolution=ignore-duplicates,return=minimal"
            )
        }
    }

    suspend fun deleteDiscussion(discussionId: String) {
        request("/rest/v1/discussions?id=eq.${encode(discussionId)}", "DELETE")
    }

    suspend fun findFilmRuntime(title: String): Pair<Int, String>? = withContext(Dispatchers.IO) {
        val safeTitle = title.trim()
        if (safeTitle.length < 2) throw IOException("Inserisci il titolo del film.")
        val searchUrl = "https://www.wikidata.org/w/api.php?action=wbsearchentities&search=${encode(safeTitle)}&language=it&uselang=it&format=json&limit=8"
        val searchRequest = Request.Builder()
            .url(searchUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "AlfredAndroid/0.14 (cinema community)")
            .get()
            .build()
        val searchText = http.newCall(searchRequest).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Catalogo cinematografico non disponibile (HTTP ${response.code}).")
            response.body?.string().orEmpty()
        }
        val searchResults = JSONObject(searchText).optJSONArray("search") ?: JSONArray()
        var entityId = ""
        var resultLabel = ""
        for (index in 0 until searchResults.length()) {
            val item = searchResults.getJSONObject(index)
            val label = item.optString("label")
            val description = item.optString("description")
            if (label.equals(safeTitle, ignoreCase = true) &&
                (description.contains("film", ignoreCase = true) || description.contains("movie", ignoreCase = true))) {
                entityId = item.optString("id")
                resultLabel = label
                break
            }
        }
        if (entityId.isBlank()) return@withContext null
        val entityUrl = "https://www.wikidata.org/wiki/Special:EntityData/$entityId.json"
        val entityRequest = Request.Builder()
            .url(entityUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "AlfredAndroid/0.14 (cinema community)")
            .get()
            .build()
        val entityText = http.newCall(entityRequest).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Durata del film non disponibile.")
            response.body?.string().orEmpty()
        }
        val entity = JSONObject(entityText).optJSONObject("entities")?.optJSONObject(entityId)
            ?: return@withContext null
        val claims = entity.optJSONObject("claims") ?: return@withContext null
        val runtimeClaim = claims.optJSONArray("P2047")?.optJSONObject(0)
            ?.optJSONObject("mainsnak")?.optJSONObject("datavalue")
            ?.optJSONObject("value") ?: return@withContext null
        val amount = runtimeClaim.optString("amount").removePrefix("+").toDoubleOrNull()
            ?: return@withContext null
        val unit = runtimeClaim.optString("unit")
        val minutes = when {
            unit.endsWith("Q7727") || unit.endsWith("Q11574").not() && unit.isBlank() -> amount
            unit.endsWith("Q11574") -> amount / 60.0
            else -> return@withContext null
        }
        // Do not clamp an implausible catalog value: ask the organizer for a manual duration instead.
        val rounded = minutes.toInt()
        if (rounded !in 20..360) return@withContext null
        rounded to resultLabel.ifBlank { safeTitle }
    }

    suspend fun createWatchSession(
        title: String,
        year: Int?,
        synopsis: String,
        runtimeMinutes: Int,
        breakMinutes: Int = 10
    ): String {
        val session = requireSession()
        if (!isUuid(session.userId)) throw IOException("Account Community non valido. Esci e accedi nuovamente.")
        val payload = JSONObject()
            .put("host_id", session.userId)
            .put("film_title", title.trim())
            .put("film_year", year ?: JSONObject.NULL)
            .put("film_synopsis", synopsis.trim().take(1200))
            .put("runtime_minutes", runtimeMinutes.coerceIn(20, 360))
            .put("break_minutes", breakMinutes.coerceIn(5, 20))
        val rows = JSONArray(request(
            "/rest/v1/watch_together_sessions",
            "POST",
            payload,
            prefer = "return=representation"
        ))
        if (rows.length() == 0) throw IOException("Non è stato possibile creare la stanza Watch Together.")
        val id = rows.getJSONObject(0).optString("id")
        if (!isUuid(id)) throw IOException("Il server non ha restituito un codice stanza valido.")
        joinWatchSession(id)
        return id
    }

    suspend fun joinWatchSession(sessionId: String) {
        val session = requireSession()
        if (!isUuid(sessionId)) throw IOException("Codice stanza non valido.")
        val payload = JSONObject().put("session_id", sessionId).put("user_id", session.userId)
        request(
            "/rest/v1/watch_together_participants?on_conflict=session_id,user_id",
            "POST",
            payload,
            prefer = "resolution=ignore-duplicates,return=minimal"
        )
    }

    suspend fun getWatchSessions(): List<WatchTogetherSessionRecord> {
        val session = requireSession()
        val rows = JSONArray(request(
            "/rest/v1/watch_together_sessions?select=id,host_id,film_title,film_year,film_synopsis,runtime_minutes,break_minutes,status,started_at,discussion_stage,created_at&status=in.(waiting,started)&order=created_at.desc&limit=40",
            "GET"
        ))
        if (rows.length() == 0) return emptyList()
        val raw = (0 until rows.length()).map { rows.getJSONObject(it) }
        val ids = raw.map { it.optString("id") }.filter { isUuid(it) }
        val hosts = raw.map { it.optString("host_id") }.filter { isUuid(it) }.distinct()
        val hostProfiles = if (hosts.isEmpty()) emptyMap() else {
            val profiles = JSONArray(request(
                "/rest/v1/profiles?select=id,display_name,username&id=${encode("in.(" + hosts.joinToString(",") + ")")}",
                "GET"
            ))
            (0 until profiles.length()).associate { i ->
                val item = profiles.getJSONObject(i)
                item.optString("id") to item
            }
        }
        val memberships = if (ids.isEmpty()) JSONArray() else JSONArray(request(
            "/rest/v1/watch_together_participants?select=session_id,user_id&session_id=${encode("in.(" + ids.joinToString(",") + ")")}&limit=2000",
            "GET"
        ))
        val countBySession = mutableMapOf<String, Int>()
        val joined = mutableSetOf<String>()
        for (i in 0 until memberships.length()) {
            val item = memberships.getJSONObject(i)
            val sessionId = item.optString("session_id")
            countBySession[sessionId] = (countBySession[sessionId] ?: 0) + 1
            if (item.optString("user_id") == session.userId) joined += sessionId
        }
        return raw.map { item ->
            val hostId = item.optString("host_id")
            val host = hostProfiles[hostId]
            WatchTogetherSessionRecord(
                id = item.optString("id"),
                hostId = hostId,
                hostName = host?.optString("display_name")?.ifBlank { "Cinefilo" } ?: "Cinefilo",
                hostUsername = host?.optString("username")?.ifBlank { "utente" } ?: "utente",
                filmTitle = item.optString("film_title"),
                filmYear = if (item.isNull("film_year")) null else item.optInt("film_year"),
                synopsis = item.optString("film_synopsis"),
                runtimeMinutes = item.optInt("runtime_minutes", 90),
                breakMinutes = item.optInt("break_minutes", 10),
                status = item.optString("status"),
                startedAt = item.optString("started_at").takeUnless { it.isBlank() || it == "null" },
                discussionStage = item.optInt("discussion_stage", 0).coerceIn(0, 4),
                createdAt = item.optString("created_at"),
                participantCount = countBySession[item.optString("id")] ?: 0,
                joinedByMe = item.optString("id") in joined
            )
        }
    }

    suspend fun getWatchSession(sessionId: String): WatchTogetherSessionRecord? {
        val session = requireSession()
        if (!isUuid(sessionId)) throw IOException("Codice stanza non valido.")
        val rows = JSONArray(request(
            "/rest/v1/watch_together_sessions?select=id,host_id,film_title,film_year,film_synopsis,runtime_minutes,break_minutes,status,started_at,discussion_stage,created_at&id=eq.${encode(sessionId)}&limit=1",
            "GET"
        ))
        if (rows.length() == 0) return null
        val item = rows.getJSONObject(0)
        val hostId = item.optString("host_id")
        val profileRows = JSONArray(request(
            "/rest/v1/profiles?select=id,display_name,username&id=eq.${hostId}&limit=1",
            "GET"
        ))
        val profile = profileRows.optJSONObject(0)
        val participants = JSONArray(request(
            "/rest/v1/watch_together_participants?select=user_id&session_id=eq.${encode(sessionId)}&limit=100",
            "GET"
        ))
        val joined = (0 until participants.length()).any { participants.getJSONObject(it).optString("user_id") == session.userId }
        return WatchTogetherSessionRecord(
            id = item.optString("id"),
            hostId = hostId,
            hostName = profile?.optString("display_name")?.ifBlank { "Cinefilo" } ?: "Cinefilo",
            hostUsername = profile?.optString("username")?.ifBlank { "utente" } ?: "utente",
            filmTitle = item.optString("film_title"),
            filmYear = if (item.isNull("film_year")) null else item.optInt("film_year"),
            synopsis = item.optString("film_synopsis"),
            runtimeMinutes = item.optInt("runtime_minutes", 90),
            breakMinutes = item.optInt("break_minutes", 10),
            status = item.optString("status"),
            startedAt = item.optString("started_at").takeUnless { it.isBlank() || it == "null" },
            discussionStage = item.optInt("discussion_stage", 0).coerceIn(0, 4),
            createdAt = item.optString("created_at"),
            participantCount = participants.length(),
            joinedByMe = joined
        )
    }

    suspend fun startWatchSession(sessionId: String) {
        val session = requireSession()
        request(
            "/rest/v1/watch_together_sessions?id=eq.${encode(sessionId)}&host_id=eq.${session.userId}&status=eq.waiting",
            "PATCH",
            JSONObject().put("status", "started").put("started_at", Instant.now().toString()).put("updated_at", Instant.now().toString()),
            prefer = "return=minimal"
        )
    }

    suspend fun advanceWatchDiscussion(sessionId: String, nextStage: Int) {
        if (nextStage !in 0..4) throw IOException("Fase di discussione non valida.")
        val session = requireSession()
        request(
            "/rest/v1/watch_together_sessions?id=eq.${encode(sessionId)}&host_id=eq.${session.userId}",
            "PATCH",
            JSONObject().put("discussion_stage", nextStage).put("updated_at", Instant.now().toString()),
            prefer = "return=minimal"
        )
    }

    suspend fun finishWatchSession(sessionId: String) {
        val session = requireSession()
        request(
            "/rest/v1/watch_together_sessions?id=eq.${encode(sessionId)}&host_id=eq.${session.userId}",
            "PATCH",
            JSONObject().put("status", "completed").put("updated_at", Instant.now().toString()),
            prefer = "return=minimal"
        )
    }

    suspend fun getWatchMessages(sessionId: String): List<WatchTogetherMessageRecord> {
        val session = requireSession()
        if (!isUuid(sessionId)) throw IOException("Codice stanza non valido.")
        val rows = JSONArray(request(
            "/rest/v1/watch_together_messages?select=id,author_id,author_type,stage,body,created_at&session_id=eq.${encode(sessionId)}&order=created_at.asc&limit=300",
            "GET"
        ))
        if (rows.length() == 0) return emptyList()
        val raw = (0 until rows.length()).map { rows.getJSONObject(it) }
        val authors = raw.map { it.optString("author_id") }.filter { isUuid(it) }.distinct()
        val profiles = if (authors.isEmpty()) emptyMap() else {
            val profileRows = JSONArray(request(
                "/rest/v1/profiles?select=id,display_name,username&id=${encode("in.(" + authors.joinToString(",") + ")")}",
                "GET"
            ))
            (0 until profileRows.length()).associate { i ->
                val item = profileRows.getJSONObject(i)
                item.optString("id") to item
            }
        }
        return raw.map { item ->
            val authorId = item.optString("author_id")
            val author = profiles[authorId]
            WatchTogetherMessageRecord(
                id = item.optString("id"),
                authorId = authorId,
                authorName = if (item.optString("author_type") == "alfred") "Alfred" else author?.optString("display_name") ?: "Cinefilo",
                authorUsername = author?.optString("username") ?: "",
                authorType = item.optString("author_type"),
                stage = item.optInt("stage", 0).coerceIn(0, 4),
                body = item.optString("body"),
                createdAt = item.optString("created_at")
            )
        }
    }

    suspend fun sendWatchMessage(sessionId: String, body: String, stage: Int, fromAlfred: Boolean = false) {
        val session = requireSession()
        val text = body.trim()
        if (text.isEmpty() || text.length > 2400) throw IOException("Il messaggio deve contenere da 1 a 2.400 caratteri.")
        val payload = JSONObject()
            .put("session_id", sessionId)
            .put("author_id", session.userId)
            .put("author_type", if (fromAlfred) "alfred" else "participant")
            .put("stage", stage.coerceIn(0, 4))
            .put("body", text)
        request("/rest/v1/watch_together_messages", "POST", payload, prefer = "return=minimal")
    }

    suspend fun updateInitialWatchOpinion(sessionId: String, opinion: String) {
        val session = requireSession()
        request(
            "/rest/v1/watch_together_participants?session_id=eq.${encode(sessionId)}&user_id=eq.${session.userId}",
            "PATCH",
            JSONObject().put("initial_opinion", opinion.trim().take(1200)),
            prefer = "return=minimal"
        )
    }

    suspend fun createDiscussionRoom(
        title: String,
        year: Int?,
        director: String,
        synopsis: String,
        posterUrl: String,
        hostAnalysis: String,
        openingQuestion: String
    ): String {
        val session = requireSession()
        if (!isUuid(session.userId)) throw IOException("Account Community non valido. Esci e accedi nuovamente.")
        val analysis = hostAnalysis.trim()
        if (analysis.length !in 10..2400) {
            throw IOException("La tua presentazione deve contenere da 10 a 2.400 caratteri.")
        }
        val payload = JSONObject()
            .put("host_id", session.userId)
            .put("film_title", title.trim().take(150))
            .put("film_year", year ?: JSONObject.NULL)
            .put("film_director", director.trim().take(120))
            .put("film_synopsis", synopsis.trim().take(1200))
            .put("film_poster_url", posterUrl.trim().take(500))
            .put("host_analysis", analysis)
            .put("opening_question", openingQuestion.trim().take(500))
        val rows = JSONArray(request(
            "/rest/v1/discussion_rooms",
            "POST",
            payload,
            prefer = "return=representation"
        ))
        if (rows.length() == 0) throw IOException("Non è stato possibile creare la sala di discussione.")
        val id = rows.getJSONObject(0).optString("id")
        if (!isUuid(id)) throw IOException("Il server non ha restituito un codice sala valido.")
        joinDiscussionRoom(id)
        return id
    }

    suspend fun joinDiscussionRoom(roomId: String) {
        val session = requireSession()
        if (!isUuid(roomId)) throw IOException("Codice sala non valido.")
        val payload = JSONObject().put("room_id", roomId).put("user_id", session.userId)
        request(
            "/rest/v1/discussion_room_participants?on_conflict=room_id,user_id",
            "POST",
            payload,
            prefer = "resolution=ignore-duplicates,return=minimal"
        )
    }

    suspend fun getDiscussionRooms(): List<DiscussionRoomRecord> {
        val session = requireSession()
        val columns = "id,host_id,film_title,film_year,film_director,film_synopsis,film_poster_url,host_analysis,opening_question,status,discussion_stage,created_at"
        val openRows = JSONArray(request(
            "/rest/v1/discussion_rooms?select=$columns&status=eq.open&order=created_at.desc&limit=40",
            "GET"
        ))
        val openRooms = (0 until openRows.length()).map { openRows.getJSONObject(it) }
        val ownMemberships = JSONArray(request(
            "/rest/v1/discussion_room_participants?select=room_id&user_id=eq.${session.userId}&limit=400",
            "GET"
        ))
        val ownRoomIds = (0 until ownMemberships.length())
            .map { ownMemberships.getJSONObject(it).optString("room_id") }
            .filter { isUuid(it) }
            .distinct()
        val completedRooms = if (ownRoomIds.isEmpty()) emptyList() else {
            val completedRows = JSONArray(request(
                "/rest/v1/discussion_rooms?select=$columns&status=eq.completed&id=${encode("in.(" + ownRoomIds.joinToString(",") + ")")}&order=created_at.desc&limit=100",
                "GET"
            ))
            (0 until completedRows.length()).map { completedRows.getJSONObject(it) }
        }
        val raw = (openRooms + completedRooms).distinctBy { it.optString("id") }
        if (raw.isEmpty()) return emptyList()
        val ids = raw.map { it.optString("id") }.filter { isUuid(it) }
        val hosts = raw.map { it.optString("host_id") }.filter { isUuid(it) }.distinct()
        val profiles = if (hosts.isEmpty()) emptyMap() else {
            val rowsProfiles = JSONArray(request(
                "/rest/v1/profiles?select=id,display_name,username&id=${encode("in.(" + hosts.joinToString(",") + ")")}",
                "GET"
            ))
            (0 until rowsProfiles.length()).associate { i ->
                val item = rowsProfiles.getJSONObject(i)
                item.optString("id") to item
            }
        }
        val memberships = if (ids.isEmpty()) JSONArray() else JSONArray(request(
            "/rest/v1/discussion_room_participants?select=room_id,user_id&room_id=${encode("in.(" + ids.joinToString(",") + ")")}&limit=2000",
            "GET"
        ))
        val countByRoom = mutableMapOf<String, Int>()
        val joined = mutableSetOf<String>()
        for (i in 0 until memberships.length()) {
            val member = memberships.getJSONObject(i)
            val roomId = member.optString("room_id")
            countByRoom[roomId] = (countByRoom[roomId] ?: 0) + 1
            if (member.optString("user_id") == session.userId) joined += roomId
        }
        return raw.map { item ->
            val roomId = item.optString("id")
            val hostId = item.optString("host_id")
            val host = profiles[hostId]
            DiscussionRoomRecord(
                id = roomId,
                hostId = hostId,
                hostName = host?.optString("display_name")?.ifBlank { "Cinefilo" } ?: "Cinefilo",
                hostUsername = host?.optString("username")?.ifBlank { "utente" } ?: "utente",
                filmTitle = item.optString("film_title"),
                filmYear = if (item.isNull("film_year")) null else item.optInt("film_year"),
                director = item.optString("film_director"),
                synopsis = item.optString("film_synopsis"),
                posterUrl = item.optString("film_poster_url"),
                hostAnalysis = item.optString("host_analysis"),
                openingQuestion = item.optString("opening_question"),
                status = item.optString("status"),
                discussionStage = item.optInt("discussion_stage", 0).coerceIn(0, 4),
                createdAt = item.optString("created_at"),
                participantCount = countByRoom[roomId] ?: 0,
                joinedByMe = roomId in joined
            )
        }.sortedWith(
            compareBy<DiscussionRoomRecord> { if (it.status == "open") 0 else 1 }
                .thenByDescending { it.createdAt }
        )
    }

    suspend fun getDiscussionRoom(roomId: String): DiscussionRoomRecord? {
        val session = requireSession()
        if (!isUuid(roomId)) throw IOException("Codice sala non valido.")
        val rows = JSONArray(request(
            "/rest/v1/discussion_rooms?select=id,host_id,film_title,film_year,film_director,film_synopsis,film_poster_url,host_analysis,opening_question,status,discussion_stage,created_at&id=eq.${encode(roomId)}&limit=1",
            "GET"
        ))
        if (rows.length() == 0) return null
        val item = rows.getJSONObject(0)
        val hostId = item.optString("host_id")
        val profileRows = JSONArray(request(
            "/rest/v1/profiles?select=id,display_name,username&id=eq.${hostId}&limit=1",
            "GET"
        ))
        val profile = profileRows.optJSONObject(0)
        val memberships = JSONArray(request(
            "/rest/v1/discussion_room_participants?select=user_id&room_id=eq.${encode(roomId)}&limit=100",
            "GET"
        ))
        val joined = (0 until memberships.length()).any {
            memberships.getJSONObject(it).optString("user_id") == session.userId
        }
        return DiscussionRoomRecord(
            id = item.optString("id"),
            hostId = hostId,
            hostName = profile?.optString("display_name")?.ifBlank { "Cinefilo" } ?: "Cinefilo",
            hostUsername = profile?.optString("username")?.ifBlank { "utente" } ?: "utente",
            filmTitle = item.optString("film_title"),
            filmYear = if (item.isNull("film_year")) null else item.optInt("film_year"),
            director = item.optString("film_director"),
            synopsis = item.optString("film_synopsis"),
            posterUrl = item.optString("film_poster_url"),
            hostAnalysis = item.optString("host_analysis"),
            openingQuestion = item.optString("opening_question"),
            status = item.optString("status"),
            discussionStage = item.optInt("discussion_stage", 0).coerceIn(0, 4),
            createdAt = item.optString("created_at"),
            participantCount = memberships.length(),
            joinedByMe = joined
        )
    }

    suspend fun advanceDiscussionRoom(roomId: String, nextStage: Int) {
        if (nextStage !in 0..4) throw IOException("Fase di discussione non valida.")
        val session = requireSession()
        request(
            "/rest/v1/discussion_rooms?id=eq.${encode(roomId)}&host_id=eq.${session.userId}&status=eq.open",
            "PATCH",
            JSONObject().put("discussion_stage", nextStage).put("updated_at", Instant.now().toString()),
            prefer = "return=minimal"
        )
    }

    suspend fun finishDiscussionRoom(roomId: String) {
        val session = requireSession()
        request(
            "/rest/v1/discussion_rooms?id=eq.${encode(roomId)}&host_id=eq.${session.userId}&status=eq.open",
            "PATCH",
            JSONObject().put("status", "completed").put("updated_at", Instant.now().toString()),
            prefer = "return=minimal"
        )
    }

    suspend fun getDiscussionRoomMessages(roomId: String): List<DiscussionRoomMessageRecord> {
        if (!isUuid(roomId)) throw IOException("Codice sala non valido.")
        val rows = JSONArray(request(
            "/rest/v1/discussion_room_messages?select=id,author_id,author_type,stage,body,created_at&room_id=eq.${encode(roomId)}&order=created_at.asc&limit=300",
            "GET"
        ))
        if (rows.length() == 0) return emptyList()
        val raw = (0 until rows.length()).map { rows.getJSONObject(it) }
        val authors = raw.map { it.optString("author_id") }.filter { isUuid(it) }.distinct()
        val profiles = if (authors.isEmpty()) emptyMap() else {
            val profileRows = JSONArray(request(
                "/rest/v1/profiles?select=id,display_name,username&id=${encode("in.(" + authors.joinToString(",") + ")")}",
                "GET"
            ))
            (0 until profileRows.length()).associate { i ->
                val item = profileRows.getJSONObject(i)
                item.optString("id") to item
            }
        }
        return raw.map { item ->
            val authorId = item.optString("author_id")
            val profile = profiles[authorId]
            DiscussionRoomMessageRecord(
                id = item.optString("id"),
                authorId = authorId,
                authorName = if (item.optString("author_type") == "alfred") "Alfred" else profile?.optString("display_name") ?: "Cinefilo",
                authorUsername = profile?.optString("username") ?: "",
                authorType = item.optString("author_type"),
                stage = item.optInt("stage", 0).coerceIn(0, 4),
                body = item.optString("body"),
                createdAt = item.optString("created_at")
            )
        }
    }

    suspend fun sendDiscussionRoomMessage(
        roomId: String,
        body: String,
        stage: Int,
        fromAlfred: Boolean = false
    ) {
        val session = requireSession()
        if (!isUuid(roomId)) throw IOException("Codice sala non valido.")
        val text = body.trim()
        if (text.isEmpty() || text.length > 2400) throw IOException("L'intervento deve contenere da 1 a 2.400 caratteri.")
        val payload = JSONObject()
            .put("room_id", roomId)
            .put("author_id", session.userId)
            .put("author_type", if (fromAlfred) "alfred" else "participant")
            .put("stage", stage.coerceIn(0, 4))
            .put("body", text)
        request("/rest/v1/discussion_room_messages", "POST", payload, prefer = "return=minimal")
    }

    private fun profileFromJson(item: JSONObject) = CommunityProfileRecord(
        userId = item.optString("id"),
        username = item.optString("username"),
        displayName = item.optString("display_name"),
        bio = item.optString("bio"),
        visibility = item.optString("profile_visibility", "community")
    )

    private fun sessionFromJson(item: JSONObject): CommunityUserSession {
        val user = item.optJSONObject("user") ?: item
        val accessToken = item.optString("access_token")
        // Persisted sessions use "user_id"; Supabase Auth responses use user.id.
        // Accept both, and recover the authoritative subject from the signed JWT as a final fallback.
        val userId = user.optString("id").takeIf { it.isNotBlank() }
            ?: item.optString("user_id").takeIf { it.isNotBlank() }
            ?: jwtSubject(accessToken)
            ?: ""
        val now = System.currentTimeMillis() / 1000
        val expiresAt = item.optLong("expires_at", now + item.optLong("expires_in", 3600))
        if (!isUuid(userId)) {
            throw IOException("La sessione Community non contiene un identificativo utente valido. Esci e accedi di nuovo.")
        }
        return CommunityUserSession(
            userId = userId,
            email = user.optString("email").ifBlank { item.optString("email") },
            accessToken = accessToken,
            refreshToken = item.optString("refresh_token"),
            expiresAt = expiresAt
        )
    }

    private fun jwtSubject(token: String): String? = runCatching {
        val payload = token.split('.').getOrNull(1) ?: return null
        val bytes = Base64.decode(payload, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        JSONObject(String(bytes, Charsets.UTF_8)).optString("sub").takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun isUuid(value: String): Boolean = runCatching {
        java.util.UUID.fromString(value)
        value.length == 36
    }.getOrDefault(false)

    private fun sessionToJson(session: CommunityUserSession) = JSONObject()
        .put("user_id", session.userId)
        .put("email", session.email)
        .put("access_token", session.accessToken)
        .put("refresh_token", session.refreshToken)
        .put("expires_at", session.expiresAt)

    private fun requireSession(): CommunityUserSession {
        val session = currentSession() ?: throw IOException("Accedi alla Community per continuare.")
        if (!isUuid(session.userId)) {
            sessionState.value = null
            throw IOException("La sessione Community è incompleta. Esci e accedi nuovamente.")
        }
        return session
    }

    private suspend fun request(
        path: String,
        method: String,
        payload: Any? = null,
        token: String? = null,
        authenticated: Boolean = true,
        prefer: String? = null
    ): String {
        val activeToken = token ?: if (authenticated) requireSession().accessToken else CommunityConfig.PUBLISHABLE_KEY
        val response = executeRequest(path, method, payload, activeToken, prefer)
        if (response.first == 401 && authenticated && token == null) {
            val refreshed = try {
                refreshSession()
            } catch (failure: Throwable) {
                sessionState.value = null
                storage?.clear()
                throw failure
            }
            return request(path, method, payload, token = refreshed.accessToken, authenticated = true, prefer = prefer)
        }
        if (response.first !in 200..299) throw apiException(response.first, response.second)
        return response.second
    }

    private suspend fun executeRequest(
        path: String,
        method: String,
        payload: Any?,
        bearerToken: String,
        prefer: String?
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(CommunityConfig.SUPABASE_URL.trimEnd('/') + path)
            .header("apikey", CommunityConfig.PUBLISHABLE_KEY)
            .header("Authorization", "Bearer " + bearerToken)
            .header("Accept", "application/json")
        if (payload != null) builder.header("Content-Type", JSON_TYPE)
        if (prefer != null) builder.header("Prefer", prefer)

        val requestBody = when (payload) {
            null -> null
            is JSONObject -> payload.toString().toRequestBody(jsonType)
            is JSONArray -> payload.toString().toRequestBody(jsonType)
            else -> payload.toString().toRequestBody(jsonType)
        }
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(requestBody ?: "{}".toRequestBody(jsonType))
            "PATCH" -> builder.patch(requestBody ?: "{}".toRequestBody(jsonType))
            "DELETE" -> if (requestBody == null) builder.delete() else builder.delete(requestBody)
            else -> throw IllegalArgumentException("Metodo HTTP non supportato: $method")
        }
        http.newCall(builder.build()).execute().use { response ->
            response.code to response.body?.string().orEmpty()
        }
    }

    private fun apiException(httpCode: Int, raw: String): CommunityApiException {
        val parsed = runCatching { JSONObject(raw) }.getOrNull()
        val code = parsed?.optString("code").orEmpty().ifBlank {
            parsed?.optString("error_code").orEmpty()
        }
        val message = parsed?.optString("msg").orEmpty().ifBlank {
            parsed?.optString("message").orEmpty().ifBlank {
                parsed?.optString("error_description").orEmpty().ifBlank {
                    parsed?.optString("error").orEmpty().ifBlank { "Errore del servizio (HTTP $httpCode)." }
                }
            }
        }
        val friendly = when {
            (code == "email_address_not_authorized" || message.contains("email address not authorized", ignoreCase = true)) -> "Il servizio email gratuito di Supabase invia conferme solo agli indirizzi del team del progetto. Per aprire le registrazioni a tutti serve configurare un mittente SMTP gratuito con dominio verificato."
            code == "email_not_confirmed" -> "Devi prima verificare il tuo indirizzo email. Apri il messaggio di conferma e poi torna qui."
            code == "invalid_credentials" -> "Email o password non corrette."
            code == "user_already_exists" -> "Esiste già un account con questa email. Prova ad accedere."
            code == "weak_password" -> "La password è troppo semplice. Usane una più lunga e difficile da indovinare."
            httpCode == 409 || code == "23505" -> "Questo nome utente è già occupato. Scegline un altro."
            code == "23514" -> "Uno dei valori inseriti non rispetta i requisiti richiesti."
            else -> message
        }
        return CommunityApiException(code, httpCode, friendly)
    }

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, Charsets.UTF_8.name())

    private class EncryptedCommunitySessionStore(context: Context) {
        private val prefs = context.getSharedPreferences("alfred_community_secure", Context.MODE_PRIVATE)

        fun write(plainText: String) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val packed = cipher.iv + encrypted
            prefs.edit().putString("session", Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
        }

        fun read(): String? {
            val encoded = prefs.getString("session", null) ?: return null
            return runCatching {
                val packed = Base64.decode(encoded, Base64.NO_WRAP)
                require(packed.size > 12) { "Sessione cifrata non valida." }
                val iv = packed.copyOfRange(0, 12)
                val encrypted = packed.copyOfRange(12, packed.size)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
                String(cipher.doFinal(encrypted), Charsets.UTF_8)
            }.getOrElse {
                clear()
                null
            }
        }

        fun clear() {
            prefs.edit().remove("session").apply()
        }

        private fun secretKey(): SecretKey {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
            return generator.generateKey()
        }

        companion object {
            private const val KEY_ALIAS = "alfred_community_session_key_v1"
        }
    }
}
