package org.penakelex.obscura.data.remote.config

expect object PlatformConfig {
    val apiHost: String
    val restPort: Int
    val grpcPort: Int
    val useTls: Boolean
}
