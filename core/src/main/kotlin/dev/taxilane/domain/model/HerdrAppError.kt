package dev.taxilane.domain.model

sealed class HerdrAppError(message: String) : WorktreeError(message) {

    object NotInstalled : HerdrAppError(
        "The Herdr app isn't installed: the herdr-app and hc commands weren't found. Install it from https://herdr.dev",
    )

    object NotStarted : HerdrAppError(
        "The Herdr app didn't start: it wasn't accepting commands $HERDR_APP_START_SECONDS seconds after being opened",
    )

    class CommandFailed(val command: List<String>, val detail: String) :
        HerdrAppError("The Herdr app couldn't open the worktree: $detail")

    class AgentNotStarted(val terminal: String, val command: String) :
        HerdrAppError("The agent `$command` didn't start in Herdr app terminal $terminal within $AGENT_START_SECONDS seconds; the terminal is left open")
}
