package org.penakelex.obscura.data.remote.http

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import org.penakelex.obscura.contract.rest.responses.common.ErrorResponse
import org.penakelex.obscura.data.remote.config.NetworkConfig

abstract class BaseApiClient(
    protected val client: HttpClient,
    private val baseUrl: String,
    protected val json: Json = Json { ignoreUnknownKeys = true },
) {
    protected val paths = NetworkConfig.Rest.Paths

    protected fun endpoint(path: String): String = "$baseUrl$path"

    protected fun HttpRequestBuilder.jsonBody(value: Any) {
        contentType(ContentType.Application.Json)
        setBody(value)
    }

    protected fun HttpRequestBuilder.bearerAuth(token: String) {
        header(HttpHeaders.Authorization, "Bearer $token")
    }

    protected suspend inline fun <reified T> execute(
        crossinline block: suspend () -> HttpResponse,
    ): T {
        val response =
            try {
                block()
            } catch (e: Exception) {
                throw ApiException.Network(e)
            }

        if (response.status.isSuccess()) {
            return response.body()
        }

        val error = parseError(response)

        when (response.status) {
            HttpStatusCode.Unauthorized -> throw ApiException.Unauthorized(error)
            HttpStatusCode.Conflict -> throw ApiException.Conflict(error)
            HttpStatusCode.NotFound -> throw ApiException.NotFound(error)
            HttpStatusCode.BadRequest -> throw ApiException.BadRequest(error)
            else -> throw ApiException.Server(response.status.value, error)
        }
    }

    protected suspend fun parseError(response: HttpResponse): ErrorResponse =
        try {
            json.decodeFromString(ErrorResponse.serializer(), response.bodyAsText())
        } catch (_: Exception) {
            ErrorResponse(error = response.bodyAsText())
        }
}
