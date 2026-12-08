package org.penakelex.obscura.data.remote.config

actual object PlatformConfig {
    private const val DEFAULT_HOST = "10.0.2.2"
    private const val DEFAULT_REST_PORT = 8080
    private const val DEFAULT_GRPC_PORT = 50051
    private const val DEFAULT_USE_TLS = false

    actual val apiHost: String
        get() =
            System
                .getProperty("obscura.api.host")
                ?.takeIf { it.isNotBlank() }
                ?: DEFAULT_HOST

    actual val restPort: Int
        get() =
            System
                .getProperty("obscura.rest.port")
                ?.toIntOrNull()
                ?: DEFAULT_REST_PORT

    actual val grpcPort: Int
        get() =
            System
                .getProperty("obscura.grpc.port")
                ?.toIntOrNull()
                ?: DEFAULT_GRPC_PORT

    actual val useTls: Boolean
        get() =
            System
                .getProperty("obscura.use.tls")
                ?.toBooleanStrictOrNull()
                ?: DEFAULT_USE_TLS
}
