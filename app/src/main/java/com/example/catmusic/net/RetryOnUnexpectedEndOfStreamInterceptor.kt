package com.example.catmusic.net

import okhttp3.Interceptor
import okhttp3.Response
import java.io.EOFException
import java.io.IOException
import kotlin.math.min
import kotlin.random.Random

class RetryOnUnexpectedEndOfStreamInterceptor(
    private val maxRetries: Int = 2,
    private val initialBackoffMs: Long = 200L,
    private val maxBackoffMs: Long = 2_000L,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        val isIdempotent = request.method == "GET" || request.method == "HEAD"
        val isOneShotBody = request.body?.isOneShot() == true
        if (!isIdempotent || isOneShotBody) {
            return chain.proceed(request)
        }

        var attempt = 0
        var backoffMs = initialBackoffMs
        var lastError: IOException? = null

        while (attempt <= maxRetries) {
            try {
                return chain.proceed(request)
            } catch (e: IOException) {
                lastError = e

                val isUnexpectedEos =
                    e is EOFException || (e.message?.contains("unexpected end of stream", ignoreCase = true) == true)

                val isLastAttempt = attempt == maxRetries
                if (!isUnexpectedEos || isLastAttempt || chain.call().isCanceled()) {
                    throw e
                }

                val jitterMs = Random.nextLong(0, 100L)
                Thread.sleep(min(backoffMs + jitterMs, maxBackoffMs))
                backoffMs = min(backoffMs * 2, maxBackoffMs)
                attempt++
            }
        }

        throw lastError ?: IOException("unexpected end of stream")
    }
}
