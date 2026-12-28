package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.AgentFileProblem
import dev.taxilane.domain.model.printable

internal fun spanishAgentFileTexts(problem: AgentFileProblem): ErrorTexts = when (problem) {
    is AgentFileProblem.BrokenLink -> ErrorTexts(
        "${printable(problem.link)} es un enlace a ${printable(problem.target)}, que no existe, así que no se ha modificado.",
        "Corrige el enlace o bórralo e inténtalo de nuevo.",
    )
    is AgentFileProblem.LeadsOutside -> ErrorTexts(
        "${printable(problem.path)} es un enlace a ${printable(problem.target)}, fuera de los archivos de ${printable(problem.workingTree)}, así que no se ha escrito nada.",
        "Cambia ese archivo en su sitio o sustituye el enlace e inténtalo de nuevo.",
    )
    is AgentFileProblem.Unreadable -> ErrorTexts(
        "${printable(problem.path)} existe pero no se puede leer como texto, así que no se ha modificado.",
        "Comprueba sus permisos y que esté guardado en UTF-8 e inténtalo de nuevo.",
    )
    is AgentFileProblem.NotWritable -> ErrorTexts(
        "No se puede escribir en ${printable(problem.path)}, así que no se ha modificado.",
        "Comprueba sus permisos o cámbialo con la herramienta que lo gestiona.",
    )
}
