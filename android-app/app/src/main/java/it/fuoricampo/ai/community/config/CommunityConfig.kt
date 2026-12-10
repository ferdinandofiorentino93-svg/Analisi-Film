package it.fuoricampo.ai.community.config

/**
 * Supabase publishable key is intentionally public and is safe to ship in an Android client.
 * Authorization is enforced by Supabase Auth and Postgres RLS; never put a service-role key here.
 */
internal object CommunityConfig {
    const val SUPABASE_URL = "https://etsckijkovwwygjqbeeg.supabase.co"
    const val PUBLISHABLE_KEY = "sb_publishable_mjY2RKBNdfOr0UXgEBlNKQ_PF_HkaoN"
}
