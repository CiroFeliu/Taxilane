package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.ClaudeSessionRegistry
import dev.taxilane.domain.io.HerdrAppClient
import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.io.OrcaClient
import dev.taxilane.domain.model.sameDirectory
import kotlin.time.Duration.Companion.seconds

private val START_TIMEOUT = 10.seconds

internal fun herdrLauncher(
    herdr: HerdrClient,
    registry: ClaudeSessionRegistry? = null,
    isClaudeProcessAlive: (Long) -> Boolean = { true },
    usesPowerShell: Boolean = false,
    takesFocus: Boolean = true,
) = HerdrAgentLauncher(herdr, START_TIMEOUT, registry, isClaudeProcessAlive, usesPowerShell, takesFocus)

internal fun herdrAppLauncher(
    app: HerdrAppClient,
    naming: ClaudeSessionNaming = ClaudeSessionNaming(),
    usesPowerShell: Boolean = false,
    takesFocus: Boolean = true,
    inside: (String, String) -> Boolean = { path, root -> path == root || path.startsWith("$root/") },
) = HerdrAppAgentLauncher(app, naming, usesPowerShell, START_TIMEOUT, takesFocus, inside)

internal fun orcaLauncher(
    orca: OrcaClient,
    naming: ClaudeSessionNaming = ClaudeSessionNaming(),
    takesFocus: Boolean = true,
    samePath: (String, String) -> Boolean = ::sameDirectory,
) = OrcaAgentLauncher(orca, naming, START_TIMEOUT, takesFocus, samePath)
