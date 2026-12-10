package dev.taxilane.domain.model

class FetchChoiceNotSaved(val projectName: String, cause: Throwable) :
    WorktreeError("Couldn't save the fetch choice of $projectName: ${cause.message}", cause)
