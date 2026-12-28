package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.AgentFileProblem
import dev.taxilane.domain.model.printable

internal fun englishAgentFileTexts(problem: AgentFileProblem): ErrorTexts = when (problem) {
    is AgentFileProblem.BrokenLink -> ErrorTexts(
        "${printable(problem.link)} is a link to ${printable(problem.target)}, which doesn't exist, so it was left unchanged.",
        "Fix the link or delete it, and try again.",
    )
    is AgentFileProblem.LeadsOutside -> ErrorTexts(
        "${printable(problem.path)} is a link to ${printable(problem.target)}, outside the files of ${printable(problem.workingTree)}, so nothing was written.",
        "Change that file where it belongs or replace the link, and try again.",
    )
    is AgentFileProblem.Unreadable -> ErrorTexts(
        "${printable(problem.path)} exists but can't be read as text, so it was left unchanged.",
        "Check its permissions and that it is saved as UTF-8, and try again.",
    )
    is AgentFileProblem.NotWritable -> ErrorTexts(
        "${printable(problem.path)} can't be written, so it was left unchanged.",
        "Check its permissions, or change it with the tool that manages it.",
    )
}
