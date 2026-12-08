package org.penakelex.obscura.data.remote.config

object NetworkConfig {
    object Rest {
        val HOST: String = PlatformConfig.apiHost
        val PORT: Int = PlatformConfig.restPort
        val BASE_URL: String = "${if (PlatformConfig.useTls) "https" else "http"}://$HOST:$PORT"
        const val TIMEOUT_MILLIS: Long = 15_000L

        object Paths {
            const val AUTH_CHALLENGE = "/api/auth/challenge"
            const val AUTH_REGISTER = "/api/auth/register"
            const val AUTH_LOGIN = "/api/auth/login"
            const val AUTH_LOGOUT = "/api/auth/logout"
            const val AUTH_LOGOUT_ALL = "/api/auth/logout/all"
            const val AUTH_ME = "/api/auth/me"
            const val AUTH_PASSWORD = "/api/auth/password"
            const val AUTH_EMAIL = "/api/auth/email"
            const val AUTH_ACCOUNT = "/api/auth/account"
            const val AUTH_SESSIONS = "/api/auth/sessions"

            const val NOTES_LIST = "/api/notes"
            const val NOTES_SYNC = "/api/notes/sync"
            const val NOTES_DELTA = "/api/notes/delta"
        }
    }

    object Grpc {
        val HOST: String = PlatformConfig.apiHost
        val PORT: Int = PlatformConfig.grpcPort
        val USE_TLS: Boolean = PlatformConfig.useTls
        const val MAX_INBOUND_MESSAGE_SIZE: Int = 4 * 1024 * 1024
    }
}
