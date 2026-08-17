package com.claudeusagemonitor.ui

import com.claudeusagemonitor.service.UsageService
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.icons.AllIcons

class RefreshUsageAction : AnAction("Refresh", "Refresh Claude usage now", AllIcons.Actions.Refresh) {

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        UsageService.getInstance().refreshNow()
    }
}
