package it.fuoricampo.ai.community.domain.model

import java.time.Instant

/**
 * Public identity shown inside Alfred Community. Private email and personal film
 * archive fields are deliberately excluded from this model.
 */
data class CommunityProfile(
    val userId: String,
    val username: String,
    val displayName: String,
    val bio: String = "",
    val avatarPath: String? = null,
    val visibility: ProfileVisibility = ProfileVisibility.COMMUNITY_ONLY,
    val createdAt: Instant? = null,
    val updatedAt: Instant? = null
)

enum class ProfileVisibility {
    COMMUNITY_ONLY,
    PUBLIC
}

data class CommunitySession(
    val userId: String,
    val email: String,
    val emailVerified: Boolean
)

enum class CommunityInterestType {
    GENRE,
    CINEMATOGRAPHY,
    PERIOD,
    DIRECTOR,
    MOVEMENT
}

/**
 * Stable keys are used instead of localized labels. Priority is intentionally
 * small and bounded so the feed ranking remains explainable.
 */
data class CommunityInterest(
    val type: CommunityInterestType,
    val key: String,
    val priority: InterestPriority = InterestPriority.NORMAL
)

enum class InterestPriority(val databaseValue: Int) {
    NORMAL(1),
    PRIORITY(2)
}

enum class CommunityFeedSource {
    DISCUSSION,
    WATCH_TOGETHER,
    COLLECTION,
    MEETUP,
    COMMUNITY_FILM
}

data class CommunityFeedCursor(
    val createdAt: Instant,
    val itemId: String
)

data class CommunityFeedItem(
    val id: String,
    val source: CommunityFeedSource,
    val title: String,
    val description: String = "",
    val createdAt: Instant,
    val startsAt: Instant? = null,
    val tags: List<String> = emptyList(),
    val author: CommunityProfile? = null
)

data class CommunityFeedPage(
    val items: List<CommunityFeedItem>,
    val nextCursor: CommunityFeedCursor? = null
)

enum class CommunityNotificationCategory {
    ACCOUNT_SECURITY,
    REPLIES_AND_INTERACTIONS,
    INVITATIONS_AND_ACTIVITIES,
    SCHEDULED_EVENTS,
    ALFRED_UPDATES
}

data class CommunityNotificationPreference(
    val category: CommunityNotificationCategory,
    val inAppEnabled: Boolean = true
)

data class CommunityNotification(
    val id: String,
    val category: CommunityNotificationCategory,
    val title: String,
    val body: String,
    val payloadJson: String? = null,
    val createdAt: Instant,
    val readAt: Instant? = null,
    val expiresAt: Instant? = null
)
