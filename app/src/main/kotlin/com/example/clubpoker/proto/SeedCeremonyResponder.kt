package com.example.clubpoker.proto

import java.security.MessageDigest
import java.security.SecureRandom

sealed interface SeedCeremonyResponse {
    data class Commit(val handId: Long, val clientCommit: ByteArray) : SeedCeremonyResponse
    data class Reveal(val handId: Long, val clientSecret: ByteArray) : SeedCeremonyResponse
}

/**
 * Generates fresh 32-byte OS CSPRNG secrets (`java.security.SecureRandom`) on Commit
 * and reveals the stored secret on Reveal for matching `handId`.
 */
class SeedCeremonyResponder(
    private val secureRandom: SecureRandom = SecureRandom(),
    private val maxCachedHands: Int = 16,
) {
    private val secretsByHand = object : LinkedHashMap<Long, ByteArray>(32, 0.75f, false) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ByteArray>?): Boolean =
            size > maxCachedHands
    }

    @Synchronized
    fun onEvent(event: SeedCeremonyEvent): SeedCeremonyResponse? {
        if (event.handId <= 0L) return null
        return when (event.phase) {
            SeedCeremonyPhase.SEED_CEREMONY_COMMIT -> {
                val secret = ByteArray(32)
                secureRandom.nextBytes(secret)
                val commit = MessageDigest.getInstance("SHA-256").digest(secret)
                secretsByHand[event.handId] = secret
                SeedCeremonyResponse.Commit(handId = event.handId, clientCommit = commit)
            }

            SeedCeremonyPhase.SEED_CEREMONY_REVEAL -> {
                val secret = secretsByHand.remove(event.handId) ?: return null
                SeedCeremonyResponse.Reveal(handId = event.handId, clientSecret = secret)
            }

            SeedCeremonyPhase.SEED_CEREMONY_UNSPECIFIED -> null
        }
    }
}
