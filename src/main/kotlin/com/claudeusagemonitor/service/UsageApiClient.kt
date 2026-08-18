package com.claudeusagemonitor.service

import com.claudeusagemonitor.model.UsageResponse
import com.intellij.util.io.HttpRequests
import kotlinx.serialization.json.Json

sealed interface UsageApiResult {
    data class Success(val response: UsageResponse) : UsageApiResult
    data class Failure(val message: String, val isAuthError: Boolean = false) : UsageApiResult
}

object UsageApiClient {

    private const val USAGE_URL = "https://api.anthropic.com/api/oauth/usage"
    private val json = Json { ignoreUnknownKeys = true }

    fun fetchUsage(accessToken: String): UsageApiResult {
        return try {
            val body = HttpRequests.request(USAGE_URL)
                .tuner { connection ->
                    connection.setRequestProperty("Authorization", "Bearer $accessToken")
                    connection.setRequestProperty("anthropic-beta", "oauth-2025-04-20")
                    connection.setRequestProperty("Content-Type", "application/json")
                }
                .readString()
            UsageApiResult.Success(json.decodeFromString(UsageResponse.serializer(), body))
        } catch (e: HttpRequests.HttpStatusException) {
            val reason = when (e.statusCode) {
                401 -> "Session expired — sign in again to continue."
                429 -> "Rate limited by Anthropic's usage endpoint — will retry in 10 minutes."
                else -> "Usage request failed (HTTP ${e.statusCode})"
            }
            UsageApiResult.Failure(reason, isAuthError = e.statusCode == 401)
        } catch (e: Exception) {
            UsageApiResult.Failure(e.message ?: "Failed to fetch usage")
        }
    }
}
