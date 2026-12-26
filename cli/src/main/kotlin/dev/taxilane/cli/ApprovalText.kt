package dev.taxilane.cli

import dev.taxilane.domain.model.RepositoryApprovalSubject
import dev.taxilane.domain.model.ShellQuoting
import dev.taxilane.domain.model.printable

internal fun approvalSubjectLines(repository: String, subject: RepositoryApprovalSubject): String = buildString {
    val shownRepository = printable(repository)
    if (subject.commands.isNotEmpty()) {
        append("Post-creation commands declared by $shownRepository:\n")
        subject.commands.forEach { append("  ${ShellQuoting.shownCommand(it)}\n") }
    }
    if (subject.variables.isNotEmpty()) {
        append("Environment variables declared by $shownRepository:\n")
        subject.variables.forEach { (name, template) -> append("  ${printable(name)} = ${printable(template)}\n") }
    }
    subject.envFile?.let { append("Environment file: ${printable(it)}\n") }
    append(poolDeclarationLines(shownRepository, subject.pools))
    if (subject.nodeInstall) append("$NODE_INSTALL_APPROVAL_LINE\n")
    if (subject.pythonInstall) append("$PYTHON_INSTALL_APPROVAL_LINE\n")
}
