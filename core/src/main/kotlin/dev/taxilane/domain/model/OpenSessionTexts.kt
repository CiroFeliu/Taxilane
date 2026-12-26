package dev.taxilane.domain.model

internal fun openSessionText(runner: RunnerId): String = "Open another session with `taxilane open <id> --${runner.flag} --no-focus`."

internal fun openSessionGuideText(runner: RunnerId): String =
    openSessionText(runner) + " It opens in the background; leave --no-focus out when the person asks to be taken there." +
        if (runner == RunnerId.HERDR) "" else " ${runner.displayName} has to be open already; when it's closed, ask the person to open it."

internal fun openNewSessionText(runner: RunnerId): String =
    "Open another session in a checkout that already has one (for example the main checkout, when a worktree doesn't fit) " +
        "with `taxilane open <id | path> --${runner.flag} --new --no-focus`; it reports the new pane or terminal and, for Claude, the new session's name to message it."
