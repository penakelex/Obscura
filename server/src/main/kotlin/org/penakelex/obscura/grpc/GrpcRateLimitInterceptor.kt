package org.penakelex.obscura.grpc

import io.grpc.Grpc
import io.grpc.Metadata
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.grpc.ServerInterceptor
import io.grpc.Status
import org.penakelex.obscura.security.ratelimit.InMemoryRateLimiter
import org.slf4j.LoggerFactory

class GrpcRateLimitInterceptor(
    private val rateLimiter: InMemoryRateLimiter,
) : ServerInterceptor {
    private val logger = LoggerFactory.getLogger(GrpcRateLimitInterceptor::class.java)

    override fun <ReqT, RespT> interceptCall(
        call: ServerCall<ReqT, RespT>,
        headers: Metadata,
        next: ServerCallHandler<ReqT, RespT>,
    ): ServerCall.Listener<ReqT> {
        val peerAddress =
            call.attributes
                .get(Grpc.TRANSPORT_ATTR_REMOTE_ADDR)
                ?.toString()
                ?: "unknown"

        val result = rateLimiter.tryAcquire(peerAddress)

        if (!result.allowed) {
            logger.warn("gRPC rate limit exceeded for peer={}", peerAddress)
            call.close(
                Status.RESOURCE_EXHAUSTED.withDescription("Too many requests"),
                Metadata(),
            )
            return object : ServerCall.Listener<ReqT>() {}
        }

        return next.startCall(call, headers)
    }
}
