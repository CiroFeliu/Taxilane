package dev.taxilane.ui.shell

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import dev.taxilane.ui.i18n.LocalStrings

internal const val HERDR_APP_DELETES_BRANCHES_TAG = "herdr-app-deletes-merged-branches"

@Composable
internal fun HerdrAppBranchesChoice(herdrApp: HerdrAppPreferences) {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth()
            .toggleable(value = herdrApp.deletesMergedBranches, role = Role.Checkbox, onValueChange = herdrApp::changeDeletesMergedBranches)
            .testTag(HERDR_APP_DELETES_BRANCHES_TAG),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = herdrApp.deletesMergedBranches, onCheckedChange = null)
        Text(strings.herdrAppDeletesMergedBranches, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
    Text(strings.herdrAppDeletesMergedBranchesHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
