package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.RunnerClosed
import dev.taxilane.domain.model.RunnerId

internal fun englishRunnerClosedTexts(error: RunnerClosed): ErrorTexts {
    val name = if (error.runner == RunnerId.HERDR_APP) "The Herdr app" else error.runner.displayName
    return ErrorTexts("$name is closed, and opening it would take the focus.", "Open it and try again.")
}

internal fun spanishRunnerClosedTexts(error: RunnerClosed): ErrorTexts {
    val name = if (error.runner == RunnerId.HERDR_APP) "La app de Herdr" else error.runner.displayName
    return ErrorTexts("$name no está en marcha, y abrirla quitaría el foco.", "Ábrela y vuelve a intentarlo.")
}
