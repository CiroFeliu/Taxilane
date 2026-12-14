package dev.taxilane

import dev.taxilane.ui.multirepo.MultirepoCatalog
import dev.taxilane.ui.shell.ShellViewModel

internal fun shellViewModelOf(appContainer: AppContainer) = ShellViewModel(
    appContainer.projectRepository,
    appContainer.shellPreferenceRepository,
    appContainer::settingsProblem,
    { shown ->
        appContainer.acknowledgeSettingsProblem()
        appContainer.projectRepository.acknowledge(shown)
    },
    MultirepoCatalog(appContainer::knownMultirepos),
    appContainer::registerWorkspaceProject,
    appContainer::forgetMultirepo,
    appContainer::projectCatalogModifiedAt,
    appContainer.projectRepository::replaced,
)
