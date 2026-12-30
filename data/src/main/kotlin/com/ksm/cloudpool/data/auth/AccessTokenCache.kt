package com.ksm.cloudpool.data.auth

import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory short-lived OAuth2 access token cache keyed by Google account email.
 * Tokens are refreshed on demand via Google Identity AuthorizationClient.
 */
class AccessTokenCache {
    private data class CachedToken(
        val token: String,
        val expiresAtMillis: Long,
    )

    private val cache = ConcurrentHashMap<String, CachedToken>()

    fun put(email: String, accessToken: String, ttlMillis: Long = DEFAULT_TTL_MILLIS) {
        if (email.isBlank() || accessToken.isBlank()) return
        val key = email.lowercase()
        cache[key] = CachedToken(
            token = accessToken,
            expiresAtMillis = System.currentTimeMillis() + ttlMillis,
        )
    }

    fun get(email: String): String? {
        val entry = cache[email.lowercase()] ?: return null
        return if (System.currentTimeMillis() < entry.expiresAtMillis) {
            entry.token
        } else {
            cache.remove(email.lowercase())
            null
        }
    }

    fun remove(email: String) {
        cache.remove(email.lowercase())
    }

    fun clear() {
        cache.clear()
    }

    companion object {
        // Google OAuth access tokens typically last 60 minutes; refresh slightly early.
        private const val DEFAULT_TTL_MILLIS = 50L * 60L * 1000L
    }
}
