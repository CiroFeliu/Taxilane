package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.AGENT_START_SECONDS
import dev.taxilane.domain.model.HERDR_APP_START_SECONDS
import dev.taxilane.domain.model.HerdrAppError
import dev.taxilane.domain.model.WorktreeError

internal fun englishHerdrAppTexts(error: HerdrAppError): ErrorTexts = when (error) {
    HerdrAppError.NotInstalled -> ErrorTexts(
        "The Herdr app isn't installed.",
        "Install it from https://herdr.dev and try again.",
    )
    HerdrAppError.NotStarted -> ErrorTexts(
        "The Herdr app didn't start within $HERDR_APP_START_SECONDS seconds.",
        "Open the Herdr app yourself and try again.",
    )
    is HerdrAppError.CommandFailed -> ErrorTexts(
        "The Herdr app couldn't do what was asked.",
        "Check the technical details.",
    )
    is HerdrAppError.AgentNotStarted -> ErrorTexts(
        "The agent didn't start in Herdr app terminal ${error.terminal} within $AGENT_START_SECONDS seconds.",
        "Its terminal is left open in the Herdr app: check it and run the agent there, or open it in the Herdr app again.",
    )
}

internal fun spanishHerdrAppTexts(error: HerdrAppError): ErrorTexts = when (error) {
    HerdrAppError.NotInstalled -> ErrorTexts(
        "La app de Herdr no está instalada.",
        "Instálala desde https://herdr.dev y vuelve a intentarlo.",
    )
    HerdrAppError.NotStarted -> ErrorTexts(
        "La app de Herdr no arrancó en $HERDR_APP_START_SECONDS segundos.",
        "Abre la app de Herdr tú mismo y vuelve a intentarlo.",
    )
    is HerdrAppError.CommandFailed -> ErrorTexts(
        "La app de Herdr no pudo hacer lo que se le pidió.",
        "Revisa los detalles técnicos.",
    )
    is HerdrAppError.AgentNotStarted -> ErrorTexts(
        "El agente no arrancó en el terminal ${error.terminal} de la app de Herdr en $AGENT_START_SECONDS segundos.",
        "Su terminal sigue abierto en la app de Herdr: revísalo y lanza allí el agente, o vuelve a abrirlo en la app de Herdr.",
    )
}

fun Strings.herdrAppDetail(error: WorktreeError): String = if (error is HerdrAppError.CommandFailed) error.detail else describe(error).summary
