package dev.taxilane.domain.model

class RunnerClosed(val runner: RunnerId) : WorktreeError(
    "${if (runner == RunnerId.HERDR_APP) "The Herdr app" else runner.displayName} is closed, and opening it would take the focus. Open it and try again, or leave --no-focus out",
)
