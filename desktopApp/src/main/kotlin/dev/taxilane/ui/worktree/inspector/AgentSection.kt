package dev.taxilane.ui.worktree.inspector

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import dev.taxilane.domain.model.RunningAgent
import dev.taxilane.domain.model.Worktree
import dev.taxilane.ui.components.AgentIndicator
import dev.taxilane.ui.components.AgentIndicatorSize
import dev.taxilane.ui.components.InspectorSection
import dev.taxilane.ui.components.Property
import dev.taxilane.ui.components.PropertyList
import dev.taxilane.ui.components.Spacing
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.theme.TaxilaneTheme
import dev.taxilane.ui.worktree.SessionName
import dev.taxilane.ui.worktree.agentIndicator
import dev.taxilane.ui.worktree.distinctSessionName
import java.time.Instant

@Composable
fun AgentSection(worktree: Worktree, agents: Map<String, List<RunningAgent>>?, readAt: Instant?, runsWith: String) {
    val strings = LocalStrings.current
    val present = agents?.get(worktree.path).orEmpty()
    val running = present.mapNotNull { agent -> agentIndicator(listOf(agent), readAt, Instant.now(), strings)?.let { agent to it } }
    InspectorSection(
        id = InspectorSectionId.AGENT,
        title = strings.agentSectionTitle,
        state = agentSectionState(agents, worktree, runsWith, strings),
    ) {
        running.forEach { (agent, indicator) ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                AgentIndicator(indicator, size = AgentIndicatorSize.LARGE)
                distinctSessionName(agent, present)?.let { SessionName(it, Modifier.weight(1f, fill = false)) }
            }
            agent.activity?.let { activity ->
                agentActivityLines(activity, strings).forEach { line ->
                    Text(
                        line,
                        style = TaxilaneTheme.typography.dataSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = DETAIL_TEXT_MAX_LINES,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        PropertyList(listOf(Property(strings.runsWithKey, runsWith, isData = false)))
    }
}
