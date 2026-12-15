package dev.taxilane.domain.model

data class LiveEnvironmentFile(val path: String, val worktree: String, val command: String) {

    internal val refresh: String
        get() = "${ShellQuoting.posix(command)} hook session-env ${ShellQuoting.posix(worktree)} >/dev/null 2>&1"
}

object SessionEnvironment {

    const val FILE_NAME = "taxilane-session.sh"
    private const val GUARD = "__taxilane_session_refresh"
    private const val SECOND_MILLIS = 1000L

    private val physicalDeviceNames: Set<String> =
        LegacyNames.DEVICE_VARIABLES.keys + LegacyNames.DEVICE_VARIABLES.values

    fun acquisitionNames(provisioning: RepositoryProvisioning, simulatorsSupported: Boolean): Set<String> {
        val providers = provisioning.providers
        val fromProviders = setOfNotNull(
            ANDROID_SERIAL.takeIf { providers.emulator != null },
            IOS_SIMULATOR_UDID.takeIf { providers.iosSimulator != null && simulatorsSupported },
        )
        val fromPools = provisioning.pools.flatMap { pool -> pool.variables.map { it.name } }.toSet()
        val names = fromProviders + fromPools
        return if (names.isEmpty()) emptySet() else names + physicalDeviceNames
    }

    fun liveFile(
        file: LiveEnvironmentFile,
        watched: Map<String, Boolean>,
        names: Set<String>,
        variables: List<Pair<String, String>>,
    ): String {
        val live = ShellQuoting.posix(file.path)
        val stale = watched.map { (path, existed) ->
            val quoted = ShellQuoting.posix(path)
            if (existed) "[ ! -e $quoted ] || [ $quoted -nt $live ]" else "[ -e $quoted ]"
        }
        val exports = variables.filter { it.first in names }.joinToString("") { (name, value) -> "export $name=${ShellQuoting.posix(value)}\n" }
        val values = "unset ${names.sorted().joinToString(" ")}\n$exports"
        if (stale.isEmpty()) return values
        return "if [ -z \"\${$GUARD-}\" ] && { ${stale.joinToString(" || ")}; }; then\n" +
            "$GUARD=1\n${file.refresh}\n. $live\nunset $GUARD\nelse\n$values" + "fi\n"
    }

    fun refreshLine(file: LiveEnvironmentFile): String {
        val live = ShellQuoting.posix(file.path)
        return "if [ -r $live ]; then . $live; else ${file.refresh}; if [ -r $live ]; then . $live; fi; fi\n"
    }

    fun stampBefore(startedAtMillis: Long): Long = (startedAtMillis / SECOND_MILLIS - 1) * SECOND_MILLIS
}
