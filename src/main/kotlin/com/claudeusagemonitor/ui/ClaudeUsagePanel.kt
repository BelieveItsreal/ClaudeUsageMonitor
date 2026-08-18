package com.claudeusagemonitor.ui

import com.claudeusagemonitor.model.UsageSnapshot
import com.claudeusagemonitor.model.UsageUiState
import com.claudeusagemonitor.service.CredentialsReader
import com.claudeusagemonitor.service.CredentialsResult
import com.claudeusagemonitor.service.UsageService
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.EDT
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.panel
import com.intellij.util.ui.JBUI
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.plugins.terminal.TerminalToolWindowManager
import java.awt.Font
import java.time.Duration
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JProgressBar
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

class ClaudeUsagePanel(private val project: Project, disposable: Disposable) {

    private val planLabel = JBLabel("Plan Usage Limit").apply {
        font = font.deriveFont(Font.BOLD)
    }
    private val subscriptionLabel = JBLabel("")

    private val sessionBar = JProgressBar(0, 100)
    private val sessionPercentLabel = JBLabel()
    private val sessionCaption = JBLabel().apply { font = JBUI.Fonts.smallFont() }

    private val weeklyBar = JProgressBar(0, 100)
    private val weeklyPercentLabel = JBLabel()
    private val weeklyCaption = JBLabel().apply { font = JBUI.Fonts.smallFont() }

    private val statusLabel = JBLabel().apply { font = JBUI.Fonts.smallFont() }
    private val signInButton = JButton("Sign In").apply {
        isVisible = false
        addActionListener { openSignInTerminal() }
    }

    val component: JComponent = panel {
        row {
            cell(planLabel).resizableColumn()
            cell(subscriptionLabel).align(AlignX.RIGHT)
        }
        group("Current Session") {
            row {
                cell(sessionBar).resizableColumn().align(AlignX.FILL)
                cell(sessionPercentLabel)
            }
            row { cell(sessionCaption) }
        }
        group("Weekly Limit") {
            row {
                cell(weeklyBar).resizableColumn().align(AlignX.FILL)
                cell(weeklyPercentLabel)
            }
            row { cell(weeklyCaption) }
        }
        row { cell(statusLabel) }
        row { cell(signInButton) }
    }.apply {
        border = JBUI.Borders.empty(8, 12)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        Disposer.register(disposable) { scope.cancel() }
        val service = UsageService.getInstance()
        service.ensurePolling()
        scope.launch {
            service.state.collect { state ->
                withContext(Dispatchers.EDT) { render(state) }
            }
        }
    }

    private fun render(state: UsageUiState) {
        signInButton.isVisible = state is UsageUiState.Error && state.isAuthError
        when (state) {
            is UsageUiState.Loading -> {
                statusLabel.text = "Loading…"
                statusLabel.foreground = JBColor.GRAY
            }
            is UsageUiState.Success -> {
                applySnapshot(state.snapshot)
                statusLabel.text = "Updated ${state.lastUpdated.format(TIME_FORMAT)}"
                statusLabel.foreground = JBColor.GRAY
            }
            is UsageUiState.Error -> {
                state.staleSnapshot?.let { applySnapshot(it) }
                statusLabel.text = state.message
                statusLabel.foreground = JBColor.RED
            }
        }
    }

    private fun openSignInTerminal() {
        val previousToken = (CredentialsReader.read() as? CredentialsResult.Found)?.oauth?.accessToken

        val manager = TerminalToolWindowManager.getInstance(project)
        @Suppress("DEPRECATION")
        val widget = manager.createShellWidget(
            project.basePath,
            "Claude Sign In",
            true,
            true
        )
        widget.sendCommandToExecute("claude")

        watchForSignIn(previousToken)
    }

    private fun watchForSignIn(previousToken: String?) {
        scope.launch {
            repeat(SIGN_IN_WATCH_ATTEMPTS) {
                delay(SIGN_IN_WATCH_INTERVAL)
                val currentToken = withContext(Dispatchers.IO) {
                    (CredentialsReader.read() as? CredentialsResult.Found)?.oauth?.accessToken
                }
                if (currentToken != null && currentToken != previousToken) {
                    UsageService.getInstance().refreshNow()
                    return@launch
                }
            }
        }
    }

    private fun applySnapshot(snapshot: UsageSnapshot) {
        subscriptionLabel.text = snapshot.subscriptionType?.replaceFirstChar { it.uppercase() } ?: "Unknown plan"

        val sessionPercent = snapshot.fiveHourUtilization.roundToInt().coerceIn(0, 100)
        sessionBar.value = sessionPercent
        sessionPercentLabel.text = "$sessionPercent% used"
        sessionCaption.text = formatResetCaption(snapshot.fiveHourResetsAt, shortForm = true)

        val weeklyPercent = snapshot.sevenDayUtilization.roundToInt().coerceIn(0, 100)
        weeklyBar.value = weeklyPercent
        weeklyPercentLabel.text = "$weeklyPercent% used"
        weeklyCaption.text = formatResetCaption(snapshot.sevenDayResetsAt, shortForm = false)
    }

    private fun formatResetCaption(target: OffsetDateTime?, shortForm: Boolean): String {
        if (target == null) return "No usage yet in this window"
        return "Resets in ${formatResetIn(target, shortForm)}"
    }

    private fun formatResetIn(target: OffsetDateTime, shortForm: Boolean): String {
        val now = OffsetDateTime.now()
        if (!target.isAfter(now)) return "shortly"
        val duration = Duration.between(now, target)
        return if (shortForm) {
            val hours = duration.toHours()
            val minutes = duration.toMinutesPart()
            if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
        } else {
            val days = duration.toDays()
            val hours = duration.toHoursPart()
            if (days > 0) "$days d ${hours}h" else "${hours}h"
        }
    }

    companion object {
        private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        private val SIGN_IN_WATCH_INTERVAL = 3.seconds
        private const val SIGN_IN_WATCH_ATTEMPTS = 100 // ~5 minutes
    }
}
