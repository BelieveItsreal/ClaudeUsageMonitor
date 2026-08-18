package com.claudeusagemonitor.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.OffsetDateTime

@Serializable
data class CredentialsFile(
    val claudeAiOauth: ClaudeAiOauth
)

@Serializable
data class ClaudeAiOauth(
    val accessToken: String,
    val expiresAt: Long? = null,
    val subscriptionType: String? = null,
    val rateLimitTier: String? = null
)

@Serializable
data class UsageResponse(
    @SerialName("five_hour") val fiveHour: UsageWindow,
    @SerialName("seven_day") val sevenDay: UsageWindow
)

@Serializable
data class UsageWindow(
    val utilization: Double,
    @SerialName("resets_at") val resetsAt: String? = null
)

data class UsageSnapshot(
    val subscriptionType: String?,
    val fiveHourUtilization: Double,
    val fiveHourResetsAt: OffsetDateTime?,
    val sevenDayUtilization: Double,
    val sevenDayResetsAt: OffsetDateTime?
)

sealed interface UsageUiState {
    data object Loading : UsageUiState
    data class Success(val snapshot: UsageSnapshot, val lastUpdated: OffsetDateTime) : UsageUiState
    data class Error(
        val message: String,
        val staleSnapshot: UsageSnapshot? = null,
        val isAuthError: Boolean = false
    ) : UsageUiState
}
