package com.claudeusagemonitor.service

import com.claudeusagemonitor.model.UsageSnapshot
import com.claudeusagemonitor.model.UsageUiState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.OffsetDateTime
import kotlin.time.Duration.Companion.minutes

@Service(Service.Level.APP)
class UsageService(private val coroutineScope: CoroutineScope) {

    private val _state = MutableStateFlow<UsageUiState>(UsageUiState.Loading)
    val state: StateFlow<UsageUiState> = _state.asStateFlow()

    private var lastGoodSnapshot: UsageSnapshot? = null
    private var pollingStarted = false

    fun ensurePolling() {
        if (pollingStarted) return
        pollingStarted = true
        coroutineScope.launch {
            while (isActive) {
                refreshNow()
                kotlinx.coroutines.delay(POLL_INTERVAL)
            }
        }
    }

    fun refreshNow() {
        coroutineScope.launch {
            _state.value = fetchOnce()
        }
    }

    private suspend fun fetchOnce(): UsageUiState = withContext(Dispatchers.IO) {
        val credentials = CredentialsReader.read()
        val oauth = when (credentials) {
            is CredentialsResult.NotLoggedIn ->
                return@withContext UsageUiState.Error("Not logged in to Claude Code.", lastGoodSnapshot, isAuthError = true)
            is CredentialsResult.Invalid ->
                return@withContext UsageUiState.Error("Could not read Claude credentials: ${credentials.reason}", lastGoodSnapshot)
            is CredentialsResult.Found -> credentials.oauth
        }

        when (val result = UsageApiClient.fetchUsage(oauth.accessToken)) {
            is UsageApiResult.Failure -> UsageUiState.Error(result.message, lastGoodSnapshot, result.isAuthError)
            is UsageApiResult.Success -> {
                val snapshot = UsageSnapshot(
                    subscriptionType = oauth.subscriptionType,
                    fiveHourUtilization = result.response.fiveHour.utilization,
                    fiveHourResetsAt = result.response.fiveHour.resetsAt?.let { OffsetDateTime.parse(it) },
                    sevenDayUtilization = result.response.sevenDay.utilization,
                    sevenDayResetsAt = result.response.sevenDay.resetsAt?.let { OffsetDateTime.parse(it) }
                )
                lastGoodSnapshot = snapshot
                UsageUiState.Success(snapshot, OffsetDateTime.now())
            }
        }
    }

    companion object {
        private val POLL_INTERVAL = 2.minutes

        fun getInstance(): UsageService = service()
    }
}
