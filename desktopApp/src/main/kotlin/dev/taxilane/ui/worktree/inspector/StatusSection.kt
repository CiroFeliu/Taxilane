package dev.taxilane.ui.worktree.inspector

import androidx.compose.runtime.Composable
import dev.taxilane.domain.model.SharedWithWorktree
import dev.taxilane.ui.components.InspectorSection
import dev.taxilane.ui.components.PropertyList
import dev.taxilane.ui.i18n.LocalStrings
import dev.taxilane.ui.worktree.WorktreeStatusState
import java.time.Instant

@Composable
fun StatusSection(status: WorktreeStatusState?, mainBranchName: String?, shared: List<SharedWithWorktree> = emptyList(), overlapNotice: String? = null) {
    val strings = LocalStrings.current
    val loaded = (status as? WorktreeStatusState.Loaded)?.status
    val properties = loaded?.let { statusProperties(it, mainBranchName, Instant.now(), strings) }.orEmpty()
    InspectorSection(
        id = InspectorSectionId.STATUS,
        title = strings.statusTitle,
        state = statusSectionState(status, strings),
        summary = loaded?.let { statusSummary(it, strings, sharedFileCount(shared)) },
    ) {
        PropertyList(properties)
        SharedFiles(shared, overlapNotice)
    }
}
