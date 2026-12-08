package org.penakelex.obscura.di

import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import org.penakelex.obscura.config.ServerConfig
import org.penakelex.obscura.db.repository.NoteRepository
import org.penakelex.obscura.db.repository.SessionRepository
import org.penakelex.obscura.db.repository.UserKeysetRepository
import org.penakelex.obscura.db.repository.UserRepository
import org.penakelex.obscura.jobs.NotesCleanupJob
import org.penakelex.obscura.jobs.SessionCleanupJob
import org.penakelex.obscura.rest.service.AccountService
import org.penakelex.obscura.rest.service.AuthInputValidator
import org.penakelex.obscura.rest.service.AuthService
import org.penakelex.obscura.rest.service.NoteService
import org.penakelex.obscura.rest.service.SessionService
import org.penakelex.obscura.security.PasswordHasher
import org.penakelex.obscura.security.ratelimit.InMemoryRateLimiter
import org.penakelex.obscura.security.ratelimit.RateLimitConfig
import kotlin.time.Duration.Companion.minutes

fun appModule(serverConfig: ServerConfig) =
    module {
        includes(
            repositoryModule(serverConfig),
            securityModule(serverConfig),
            jobsModule(serverConfig),
            serviceModule(serverConfig),
        )
    }

private fun repositoryModule(serverConfig: ServerConfig): Module =
    module {
        single { serverConfig }
        single { UserRepository() }
        single {
            SessionRepository(
                sessionConfig = serverConfig.security.session,
            )
        }
        single {
            NoteRepository(
                validationConfig = serverConfig.validation,
            )
        }
        single { UserKeysetRepository() }
    }

private fun securityModule(serverConfig: ServerConfig): Module =
    module {
        single {
            PasswordHasher(
                passwordConfig = serverConfig.security.password,
            )
        }
        single(named("authRateLimiter")) {
            InMemoryRateLimiter(
                RateLimitConfig(
                    maxRequests = serverConfig.security.rateLimit.auth.maxRequests,
                    window = serverConfig.security.rateLimit.auth.windowMinutes.minutes,
                ),
            )
        }
        single(named("syncRateLimiter")) {
            InMemoryRateLimiter(
                RateLimitConfig(
                    maxRequests = serverConfig.security.rateLimit.sync.maxRequests,
                    window = serverConfig.security.rateLimit.sync.windowMinutes.minutes,
                ),
            )
        }
    }

private fun jobsModule(serverConfig: ServerConfig): Module =
    module {
        single {
            SessionCleanupJob(
                jobsConfig = serverConfig.jobs,
                sessionRepository = get(),
            )
        }
        single {
            NotesCleanupJob(
                jobsConfig = serverConfig.jobs,
                noteRepository = get(),
            )
        }
    }

private fun serviceModule(serverConfig: ServerConfig): Module =
    module {
        single { AuthInputValidator(validationConfig = serverConfig.validation) }
        single {
            AuthService(
                userRepository = get(),
                sessionRepository = get(),
                userKeysetRepository = get(),
                passwordHasher = get(),
                inputValidator = get(),
            )
        }
        single {
            AccountService(
                userRepository = get(),
                sessionRepository = get(),
                noteRepository = get(),
                userKeysetRepository = get(),
                passwordHasher = get(),
                inputValidator = get(),
            )
        }
        single { SessionService(sessionRepository = get()) }
        single {
            NoteService(
                noteRepository = get(),
                validationConfig = serverConfig.validation,
            )
        }
    }
