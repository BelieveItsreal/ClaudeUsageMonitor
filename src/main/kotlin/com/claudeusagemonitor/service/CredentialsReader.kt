package com.claudeusagemonitor.service

import com.claudeusagemonitor.model.ClaudeAiOauth
import com.claudeusagemonitor.model.CredentialsFile
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

sealed interface CredentialsResult {
    data class Found(val oauth: ClaudeAiOauth) : CredentialsResult
    data object NotLoggedIn : CredentialsResult
    data class Invalid(val reason: String) : CredentialsResult
}

object CredentialsReader {

    private val json = Json { ignoreUnknownKeys = true }

    private fun credentialsPath(): Path =
        Path.of(System.getProperty("user.home"), ".claude", ".credentials.json")

    fun read(): CredentialsResult {
        val path = credentialsPath()
        if (!Files.isRegularFile(path)) {
            return CredentialsResult.NotLoggedIn
        }
        return try {
            val text = Files.readString(path)
            val parsed = json.decodeFromString(CredentialsFile.serializer(), text)
            CredentialsResult.Found(parsed.claudeAiOauth)
        } catch (e: Exception) {
            CredentialsResult.Invalid(e.message ?: "Could not parse credentials file")
        }
    }
}
