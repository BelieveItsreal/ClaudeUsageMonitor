# Claude Usage Monitor

An IntelliJ Platform plugin that shows your [Claude Code](https://docs.claude.com/en/docs/claude-code) plan usage — current 5-hour session limit and weekly (7-day) limit — right in your IDE, without leaving your editor.

## Features

- Plan/subscription type shown at a glance (e.g. Pro, Max)
- Current session (5-hour) usage bar with live percentage and a "resets in Xh Ym" countdown
- Weekly (7-day) usage bar with live percentage and a "resets in X days" countdown
- Auto-refreshes every 2 minutes, plus a manual refresh action in the tool window title bar
- Reads directly from Claude Code's local credentials — no separate login or API key needed

## How it works

The Claude Code CLI stores an OAuth token locally at `~/.claude/.credentials.json` once you're logged in (`claude` login flow). This plugin reads that token and calls Anthropic's usage endpoint (`GET /api/oauth/usage`) to fetch your current `five_hour` and `seven_day` utilization percentages and reset timestamps, then renders them in a dedicated tool window.

> **Note:** This relies on an undocumented Anthropic API endpoint (the same one used by community Claude Code statusline tools). It could change without notice, and there's no official usage API yet ([anthropics/claude-code#13585](https://github.com/anthropics/claude-code/issues/13585)).

## Requirements

- [Claude Code CLI](https://docs.claude.com/en/docs/claude-code) installed and logged in, so `~/.claude/.credentials.json` exists
- An IntelliJ-based IDE, version 2024.2 or newer

## Installation

### From a built zip

```bash
./gradlew buildPlugin        # macOS/Linux
gradlew.bat buildPlugin      # Windows
```

Then in your IDE: **Settings/Preferences → Plugins → ⚙ → Install Plugin from Disk...** and select `build/distributions/ClaudeUsageMonitor-<version>.zip`.
Alternate in your IDE: Download the zip attached → **Settings/Preferences → Plugins → ⚙ → Install Plugin from Disk...**.

### From JetBrains Marketplace

_Coming soon._

## Usage

Open the tool window via **View → Tool Windows → Claude Usage**.

## Development

| Command | Purpose |
|---|---|
| `./gradlew build` | Compile and run checks |
| `./gradlew runIde` | Launch a sandbox IDE with the plugin installed, for local testing |
| `./gradlew buildPlugin` | Package the plugin into a distributable zip |

Built with Kotlin, the [IntelliJ Platform Gradle Plugin](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html), `kotlinx.serialization` for JSON parsing, and Kotlin coroutines for background polling.

### Project structure

```
src/main/kotlin/com/claudeusagemonitor/
├── model/    data classes for the credentials file and usage API response
├── service/  credentials reading, API client, and the polling service
└── ui/       tool window factory and panel
```
