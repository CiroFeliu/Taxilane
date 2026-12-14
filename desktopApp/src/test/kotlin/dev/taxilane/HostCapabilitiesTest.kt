package dev.taxilane

import dev.taxilane.domain.FakeRepositoryProvisioningSource
import dev.taxilane.domain.io.PowerSource
import dev.taxilane.domain.model.DesktopAppProvider
import dev.taxilane.domain.model.HostOs
import dev.taxilane.domain.model.IosSimulatorProvider
import dev.taxilane.domain.model.RepositoryProviders
import dev.taxilane.domain.model.RepositoryProvisioning
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class HostCapabilitiesTest {

    private val provisioning = FakeRepositoryProvisioningSource(
        byRepository = mapOf(
            "~/projects/main-repo" to RepositoryProvisioning(
                providers = RepositoryProviders(iosSimulator = IosSimulatorProvider(), desktopApp = DesktopAppProvider("desktopApp")),
            ),
        ),
        unreadable = setOf("~/projects/broken-repo"),
    )

    @Test
    fun `a provider counts where the host supports it and the repository declares it`() {
        assertTrue(declaresSupportedProvider(true, provisioning, "~/projects/main-repo", RepositoryProviders::iosSimulator))
        assertTrue(declaresSupportedProvider(true, provisioning, "~/projects/main-repo", RepositoryProviders::desktopApp))
    }

    @Test
    fun `a provider doesn't count on a host without support, undeclared or with an unreadable configuration`() {
        assertFalse(declaresSupportedProvider(false, provisioning, "~/projects/main-repo", RepositoryProviders::iosSimulator))
        assertFalse(declaresSupportedProvider(true, provisioning, "~/projects/other-repo", RepositoryProviders::iosSimulator))
        assertFalse(declaresSupportedProvider(true, provisioning, "~/projects/broken-repo", RepositoryProviders::desktopApp))
    }

    @Test
    fun `only macOS reads whether it runs on battery`() {
        val mac = object : PowerSource {
            override suspend fun isOnBattery(): Boolean? = true
        }

        assertSame(mac, hostPowerSource(HostOs.MACOS, mac))
        assertSame(PowerSource.UNKNOWN, hostPowerSource(HostOs.LINUX, mac))
        assertSame(PowerSource.UNKNOWN, hostPowerSource(HostOs.WINDOWS, mac))
    }
}
