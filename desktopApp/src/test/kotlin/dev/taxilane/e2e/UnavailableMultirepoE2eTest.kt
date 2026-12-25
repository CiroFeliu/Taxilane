package dev.taxilane.e2e

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.taxilane.AppContainer
import dev.taxilane.domain.model.MultirepoUnavailability
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@OptIn(ExperimentalTestApi::class)
class UnavailableMultirepoE2eTest {

    @Test
    fun `opening the app with a multirepo on an unmounted volume keeps it registered until it's removed`() = runComposeUiTest {
        val environment = E2eEnvironment.prepare()
        val declaration = environment.workspace.resolve("External/main-multirepo/.taxilane-multirepo.json").absolutePath
        val declarationJson = JsonPrimitive(declaration).toString()
        val registry = environment.taxilaneFolder.resolve("multirepos.json").apply { parentFile.mkdirs() }
        val registered = """{"multirepos":[$declarationJson],"local":{$declarationJson:{"approved":"digest","agent":{"agentCommand":"claude"}}}}"""
        registry.writeText(registered)
        val appContainer = AppContainer(environment.hostEnvironment())
        val strings = setShell(appContainer)

        awaitText("main-multirepo")
        waitForIdle()
        assertEquals(registered, registry.readText())

        onNodeWithText("main-multirepo").performClick()
        awaitText(strings.tryAgain)
        onNodeWithText(strings.tryAgain).performClick()
        waitForIdle()
        assertEquals(registered, registry.readText())
        onNodeWithText(strings.remove).performClick()
        awaitText(strings.removeMultirepoTitle)
        onAllNodesWithText(strings.remove).onLast().performClick()

        awaitNoText("main-multirepo")
        awaitNoText(strings.removeMultirepoTitle)
        assertFalse(registry.readText().contains("main-multirepo"))
    }

    @Test
    fun `the app lists a declaration that breaks a rule as invalid, as the command line does`() {
        val environment = E2eEnvironment.prepare()
        val folder = environment.workspace.resolve("product").apply { mkdirs() }
        val declaration = folder.resolve(".taxilane-multirepo.json")
        declaration.writeText("""{"worktreesRoot":"../product-worktrees","repos":{},"defaultRepos":["ghost"]}""")
        environment.taxilaneFolder.resolve("multirepos.json").apply { parentFile.mkdirs() }
            .writeText("""{"multirepos":[${JsonPrimitive(declaration.absolutePath)}]}""")

        val known = AppContainer(environment.hostEnvironment()).knownMultirepos()

        assertEquals(emptyList(), known.available)
        assertEquals(MultirepoUnavailability.InvalidDeclaration("'ghost' isn't a declared repository"), known.unavailable.single().reason)
    }
}
