package dev.taxilane.domain.model

class AgentFileFailure(val problem: AgentFileProblem) : WorktreeError(problem.message)

sealed interface AgentFileProblem {
    val message: String

    data class BrokenLink(val link: String, val target: String) : AgentFileProblem {
        override val message: String
            get() = "${printable(link)} is a link to ${printable(target)}, which doesn't exist, so it was left unchanged; fix the link or delete it and try again"
    }

    data class LeadsOutside(val path: String, val target: String, val workingTree: String) : AgentFileProblem {
        override val message: String
            get() = "${printable(path)} is a link to ${printable(target)}, outside the files of ${printable(workingTree)}, so nothing was written; " +
                "change that file where it belongs or replace the link"
    }

    data class Unreadable(val path: String) : AgentFileProblem {
        override val message: String
            get() = "${printable(path)} exists but can't be read as text, so it was left unchanged"
    }

    data class NotWritable(val path: String) : AgentFileProblem {
        override val message: String
            get() = "${printable(path)} can't be written, so it was left unchanged; check its permissions or change it with the tool that manages it"
    }
}
