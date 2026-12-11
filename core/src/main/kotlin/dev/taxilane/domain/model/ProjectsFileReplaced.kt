package dev.taxilane.domain.model

class ProjectsFileReplaced(val path: String, val reason: String?) :
    WorktreeError("$path couldn't be read, so it was replaced; the unreadable file is kept next to it")
