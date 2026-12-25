package dev.taxilane.domain.model

class RunningAgentsUnchecked(val detail: String) :
    WorktreeError("Couldn't check for running agents, so nothing was deleted; try again: $detail")
