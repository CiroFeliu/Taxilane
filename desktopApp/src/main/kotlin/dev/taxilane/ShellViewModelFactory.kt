package dev.taxilane

import dev.taxilane.ui.multirepo.MultirepoCatalog
import dev.taxilane.ui.shell.ShellViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

internal fun shellViewModelOf(appContainer: AppContainer, ioDispatcher: CoroutineDispatcher = Dispatchers.IO) = ShellViewModel(
    appContainer.projectRepository,
    appContainer.shellPreferenceRepository,
    appContainer::settingsProblem,
    { shown ->
        appContainer.acknowledgeSettingsProblem()
        appContainer.projectRepository.acknowledge(shown)
    },
    MultirepoCatalog(ioDispatcher, appContainer::knownMultirepos),
    appContainer::registerWorkspaceProject,
    appContainer::forgetMultirepo,
    appContainer::projectCatalogModifiedAt,
    appContainer.projectRepository::replaced,
)
