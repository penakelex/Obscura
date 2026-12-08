package org.penakelex.obscura.plugins

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.plugins.callid.callId
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import io.ktor.util.AttributeKey
import org.koin.core.qualifier.named
import org.koin.ktor.ext.inject
import org.penakelex.obscura.contract.ErrorCodes
import org.penakelex.obscura.contract.rest.responses.common.ErrorResponse
import org.penakelex.obscura.security.ratelimit.InMemoryRateLimiter
import org.penakelex.obscura.security.ratelimit.defaultKeyExtractor
import kotlin.time.Clock

private const val HEADER_RATE_LIMIT = "X-RateLimit-Limit"
private const val HEADER_RATE_REMAINING = "X-RateLimit-Remaining"
private const val HEADER_RETRY_AFTER = "Retry-After"

private val AuthRateLimiterKey = AttributeKey<InMemoryRateLimiter>("AuthRateLimiter")
private val SyncRateLimiterKey = AttributeKey<InMemoryRateLimiter>("SyncRateLimiter")

fun Application.configureRateLimiting() {
    val authRateLimiter by inject<InMemoryRateLimiter>(qualifier = named("authRateLimiter"))
    val syncRateLimiter by inject<InMemoryRateLimiter>(qualifier = named("syncRateLimiter"))
    attributes.put(AuthRateLimiterKey, authRateLimiter)
    attributes.put(SyncRateLimiterKey, syncRateLimiter)
}

private fun createRateLimitPlugin(attributeKey: AttributeKey<InMemoryRateLimiter>) =
    createRouteScopedPlugin("RateLimit-${attributeKey.name}") {
        onCall { call ->
            val rateLimiter = call.application.attributes[attributeKey]
            handleRateLimit(call, rateLimiter)
        }
    }

private val AuthRateLimitPlugin = createRateLimitPlugin(AuthRateLimiterKey)
private val SyncRateLimitPlugin = createRateLimitPlugin(SyncRateLimiterKey)

fun Route.rateLimited(build: Route.() -> Unit) {
    route("") {
        install(AuthRateLimitPlugin)
        build()
    }
}

fun Route.syncRateLimited(build: Route.() -> Unit) {
    route("") {
        install(SyncRateLimitPlugin)
        build()
    }
}

private suspend fun handleRateLimit(
    call: ApplicationCall,
    rateLimiter: InMemoryRateLimiter,
) {
    val key = defaultKeyExtractor(call)
    val result = rateLimiter.tryAcquire(key)
    call.response.header(HEADER_RATE_LIMIT, result.limit.toString())
    call.response.header(HEADER_RATE_REMAINING, result.remaining.toString())

    if (!result.allowed) {
        result.retryAfter?.let { retryAfter ->
            call.response.header(
                HEADER_RETRY_AFTER,
                retryAfter.inWholeSeconds.coerceAtLeast(1).toString(),
            )
        }
        call.respond(
            HttpStatusCode.TooManyRequests,
            ErrorResponse(
                error = "Too many requests. Please try again later.",
                code = ErrorCodes.System.RATE_LIMIT_EXCEEDED,
                traceId = call.callId,
                timestamp = Clock.System.now(),
                retryAfterSeconds = result.retryAfter?.inWholeSeconds,
            ),
        )
    }
}
