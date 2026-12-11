package dev.taxilane

import dev.taxilane.domain.io.PowerSource
import dev.taxilane.domain.io.RepositoryProvisioningSource
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.RepositoryProviders

internal fun declaresSupportedProvider(
    supported: Boolean,
    provisioning: RepositoryProvisioningSource,
    repositoryPath: String,
    provider: (RepositoryProviders) -> Any?,
): Boolean = supported && runCatching { provider(provisioning.read(repositoryPath).providers) != null }.getOrDefault(false)

internal fun hostPowerSource(os: HostOs, macPowerSource: PowerSource): PowerSource =
    if (os == HostOs.MACOS) macPowerSource else PowerSource.UNKNOWN
