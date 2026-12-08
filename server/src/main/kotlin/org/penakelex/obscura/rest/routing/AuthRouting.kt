package org.penakelex.obscura.rest.routing

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import org.penakelex.obscura.contract.rest.requests.account.ChangeEmailRequest
import org.penakelex.obscura.contract.rest.requests.account.ChangePasswordRequest
import org.penakelex.obscura.contract.rest.requests.account.DeleteAccountRequest
import org.penakelex.obscura.contract.rest.requests.auth.AuthRequest
import org.penakelex.obscura.contract.rest.requests.auth.ChallengeRequest
import org.penakelex.obscura.contract.rest.responses.auth.LogoutAllResponse
import org.penakelex.obscura.exception.resource.NotFoundException
import org.penakelex.obscura.exception.validation.ValidationException
import org.penakelex.obscura.plugins.rateLimited
import org.penakelex.obscura.rest.service.AccountService
import org.penakelex.obscura.rest.service.AuthService
import org.penakelex.obscura.rest.service.SessionService
import org.penakelex.obscura.security.authenticate
import kotlin.uuid.Uuid

fun Route.authRouting(
    authService: AuthService,
    accountService: AccountService,
    sessionService: SessionService,
) {
    rateLimited {
        route("/api/auth") {
            publicAuthRoutes(authService)
            logoutRoutes(sessionService)
            accountRoutes(accountService)
            sessionRoutes(sessionService)
        }
    }
}

private fun Route.publicAuthRoutes(authService: AuthService) {
    post("/challenge") {
        val request = call.receive<ChallengeRequest>()
        val response = authService.getChallenge(request.email)
        call.respond(HttpStatusCode.OK, response)
    }

    post("/register") {
        val request = call.receive<AuthRequest>()
        val response = authService.register(request)
        call.respond(HttpStatusCode.Created, response)
    }

    post("/login") {
        val request = call.receive<AuthRequest>()
        val response = authService.login(request)
        call.respond(HttpStatusCode.OK, response)
    }
}

private fun Route.logoutRoutes(sessionService: SessionService) {
    route("/logout") {
        post {
            val session = call.authenticate()
            val response = sessionService.logout(session.id)
            call.respond(HttpStatusCode.OK, response)
        }
        post("/all") {
            val session = call.authenticate()
            val revokedCount = sessionService.logoutAllSessions(session.userId)
            call.respond(HttpStatusCode.OK, LogoutAllResponse(revokedCount = revokedCount))
        }
    }
}

private fun Route.accountRoutes(accountService: AccountService) {
    get("/me") {
        val session = call.authenticate()
        val response = accountService.getProfile(session.userId)
        call.respond(HttpStatusCode.OK, response)
    }

    put("/password") {
        val session = call.authenticate()
        val request = call.receive<ChangePasswordRequest>()
        val response = accountService.changePassword(session.userId, request)
        call.respond(HttpStatusCode.OK, response)
    }

    put("/email") {
        val session = call.authenticate()
        val request = call.receive<ChangeEmailRequest>()
        val response = accountService.changeEmail(session.userId, request)
        call.respond(HttpStatusCode.OK, response)
    }

    delete("/account") {
        val session = call.authenticate()
        val request = call.receive<DeleteAccountRequest>()
        val response = accountService.deleteAccount(session.userId, request)
        call.respond(HttpStatusCode.OK, response)
    }
}

private fun Route.sessionRoutes(sessionService: SessionService) {
    route("/sessions") {
        get {
            val session = call.authenticate()
            val response = sessionService.listSessions(session.userId, session.id)
            call.respond(HttpStatusCode.OK, response)
        }
        delete("/{sessionId}") {
            val session = call.authenticate()
            val sessionId = parseSessionId(call)
            val response =
                sessionService.revokeSessionById(
                    session.userId,
                    sessionId,
                    session.id,
                )
            call.respond(HttpStatusCode.OK, response)
        }
    }
}

private fun parseSessionId(call: io.ktor.server.application.ApplicationCall): Uuid {
    val sessionIdString =
        call.parameters["sessionId"] ?: throw ValidationException.SessionIdRequired()
    return Uuid.parseOrNull(sessionIdString)
        ?: throw NotFoundException.SessionNotFound(sessionIdString)
}
