package it.fuoricampo.ai.community

import it.fuoricampo.ai.community.domain.repository.AuthRepository
import it.fuoricampo.ai.community.domain.repository.CommunityFeedRepository
import it.fuoricampo.ai.community.domain.repository.InterestRepository
import it.fuoricampo.ai.community.domain.repository.NotificationRepository
import it.fuoricampo.ai.community.domain.repository.ProfileRepository

/**
 * Explicit dependency container for the Community module.
 *
 * The first implementation will be supplied by the separately provisioned
 * Alfred backend. No network client or credentials are created in Alfred's
 * personal ViewModel.
 */
data class CommunityDependencies(
    val auth: AuthRepository,
    val profiles: ProfileRepository,
    val interests: InterestRepository,
    val feed: CommunityFeedRepository,
    val notifications: NotificationRepository
)
