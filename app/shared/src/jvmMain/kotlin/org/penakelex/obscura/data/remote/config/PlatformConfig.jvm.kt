package org.penakelex.obscura.data.remote.config

import co.touchlab.kermit.Logger
import java.io.File
import java.util.Properties

actual object PlatformConfig {
    private const val CONFIG_FILE_NAME = "client.properties"
    private const val DEFAULT_HOST = "localhost"
    private const val DEFAULT_REST_PORT = 8080
    private const val DEFAULT_GRPC_PORT = 50051
    private const val DEFAULT_USE_TLS = false

    private val logger = Logger.withTag("PlatformConfig")

    private val properties: Properties by lazy { loadProperties() }

    actual val apiHost: String
        get() = resolve(envKey = "OBSCURA_API_HOST", propKey = "api.host", default = DEFAULT_HOST)

    actual val restPort: Int
        get() =
            resolve(
                envKey = "OBSCURA_REST_PORT",
                propKey = "rest.port",
                default = DEFAULT_REST_PORT,
            )

    actual val grpcPort: Int
        get() =
            resolve(
                envKey = "OBSCURA_GRPC_PORT",
                propKey = "grpc.port",
                default = DEFAULT_GRPC_PORT,
            )

    actual val useTls: Boolean
        get() =
            resolve(
                envKey = "OBSCURA_USE_TLS",
                propKey = "use.tls",
                default = DEFAULT_USE_TLS,
            )

    private fun loadProperties(): Properties {
        val file = File(File(System.getProperty("user.home"), ".obscura"), CONFIG_FILE_NAME)
        return Properties().apply {
            if (file.isFile) {
                try {
                    file.inputStream().use { load(it) }
                    logger.i { "Loaded client config from ${file.path}" }
                } catch (e: Exception) {
                    logger.w(e) { "Failed to read ${file.path}" }
                }
            }
        }
    }

    private fun resolve(
        envKey: String,
        propKey: String,
        default: String,
    ): String =
        System.getenv(envKey)?.takeIf { it.isNotBlank() }
            ?: properties.getProperty(propKey)?.takeIf { it.isNotBlank() }
            ?: default

    private fun resolve(
        envKey: String,
        propKey: String,
        default: Int,
    ): Int = resolve(envKey, propKey, default.toString()).toIntOrNull() ?: default

    private fun resolve(
        envKey: String,
        propKey: String,
        default: Boolean,
    ): Boolean = resolve(envKey, propKey, default.toString()).toBooleanStrictOrNull() ?: default
}
