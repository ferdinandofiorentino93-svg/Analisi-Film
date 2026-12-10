package it.fuoricampo.ai.community.domain.repository

import it.fuoricampo.ai.community.domain.model.CommunityFeedPage
import it.fuoricampo.ai.community.domain.model.CommunityFeedCursor
import it.fuoricampo.ai.community.domain.model.CommunityInterest
import it.fuoricampo.ai.community.domain.model.CommunityNotification
import it.fuoricampo.ai.community.domain.model.CommunityNotificationPreference
import it.fuoricampo.ai.community.domain.model.CommunityProfile
import it.fuoricampo.ai.community.domain.model.CommunitySession
import kotlinx.coroutines.flow.Flow

/**
 * Backend-independent contracts for the optional Community feature.
 * Implementations must never read or upload Alfred's personal archive implicitly.
 */
interface AuthRepository {
    fun observeSession(): Flow<CommunitySession?>

    suspend fun register(email: String, password: String): Result<Unit>
    suspend fun signIn(email: String, password: String): Result<CommunitySession>
    suspend fun signOut(): Result<Unit>
    suspend fun requestPasswordReset(email: String): Result<Unit>
    suspend fun resendVerification(email: String): Result<Unit>
}

interface ProfileRepository {
    suspend fun getMyProfile(): Result<CommunityProfile?>
    suspend fun getPublicProfile(userId: String): Result<CommunityProfile?>
    suspend fun saveMyProfile(profile: CommunityProfile): Result<CommunityProfile>
}

interface InterestRepository {
    suspend fun getMyInterests(): Result<List<CommunityInterest>>
    suspend fun replaceMyInterests(interests: List<CommunityInterest>): Result<List<CommunityInterest>>
}

interface CommunityFeedRepository {
    suspend fun getFeed(
        limit: Int = 20,
        before: CommunityFeedCursor? = null
    ): Result<CommunityFeedPage>
}

interface NotificationRepository {
    suspend fun getNotifications(limit: Int = 30): Result<List<CommunityNotification>>
    suspend fun getPreferences(): Result<List<CommunityNotificationPreference>>
    suspend fun savePreference(preference: CommunityNotificationPreference): Result<Unit>
    suspend fun markAsRead(notificationId: String): Result<Unit>
}
