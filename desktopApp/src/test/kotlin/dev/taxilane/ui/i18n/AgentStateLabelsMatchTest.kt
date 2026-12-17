package dev.taxilane.ui.i18n

import dev.taxilane.domain.model.AgentState
import dev.taxilane.domain.model.AgentStateLabels
import dev.taxilane.domain.model.AppLanguage
import dev.taxilane.ui.worktree.phase
import kotlin.test.Test
import kotlin.test.assertEquals

class AgentStateLabelsMatchTest {

    @Test
    fun `the labels shown in Herdr are the app's own words for every state and language`() {
        AppLanguage.entries.forEach { language ->
            AgentState.entries.forEach { state ->
                assertEquals(language.strings().agentPhaseName(state.phase()), AgentStateLabels.of(state, language), "$language $state")
            }
        }
    }
}
