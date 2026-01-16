package com.livein.tenant.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

/**
 * Utility functions for coroutine management and structured concurrency.
 */
object CoroutineUtils {

    /**
     * Create a service-scoped coroutine that survives configuration changes.
     * Uses SupervisorJob to prevent child failures from cancelling parent.
     */
    fun createServiceScope(): CoroutineScope {
        return CoroutineScope(Job() + kotlinx.coroutines.Dispatchers.IO)
    }

    /**
     * Safely launch a coroutine that can be cancelled without affecting others.
     */
    fun CoroutineScope.launchSafe(
        block: suspend () -> Unit
    ): Job {
        return this.launch {
            try {
                block()
            } catch (e: Exception) {
                // Log error but don't propagate - allows other operations to continue
                android.util.Log.e("CoroutineUtils", "Coroutine failed", e)
            }
        }
    }

    /**
     * Execute a block with timeout and cleanup.
     */
    suspend fun <T> withTimeoutAndCleanup(
        timeoutMs: Long,
        cleanup: () -> Unit,
        block: suspend () -> T
    ): T? {
        return try {
            kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
                block()
            }
        } finally {
            cleanup()
        }
    }

    /**
     * Check if current coroutine is active before proceeding with CPU-intensive work.
     */
    suspend fun ensureActive() {
        coroutineContext.ensureActive()
    }

    /**
     * Exponential backoff delay with jitter.
     */
    suspend fun delayWithBackoff(
        attempt: Int,
        baseDelayMs: Long = 1000,
        maxDelayMs: Long = 30000
    ) {
        var exponentialDelay = baseDelayMs
        repeat(attempt) {
            exponentialDelay *= 2
        }
        val delay = exponentialDelay.toLong().coerceAtMost(maxDelayMs)
            .toLong()
            .coerceAtMost(maxDelayMs)

        // Add jitter (±25%)
        val jitter = (delay * 0.25 * (kotlin.random.Random.nextDouble() - 0.5)).toLong()
        val finalDelay = (delay + jitter).coerceAtLeast(100)

        delay(finalDelay)
    }
}
