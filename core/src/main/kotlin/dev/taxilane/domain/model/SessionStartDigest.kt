package dev.taxilane.domain.model

internal object SessionStartDigest {

    private const val GUIDE = "see `taxilane guide resources`."

    fun rules(context: WorkflowContext): List<WorkflowRule> = listOfNotNull(
        devicesText(context)?.let { digest("resources.devices", it) },
        dependenciesText(context)?.let { digest("resources.dependencies", it) },
    )

    private fun digest(id: String, text: String) = WorkflowRule(id, WorkflowTopic.RESOURCES, text, inSessionStart = true)

    private fun flutter(context: WorkflowContext): String = if (context.flutterUsesFvm) "fvm flutter" else "flutter"

    private fun devicesText(context: WorkflowContext): String? {
        val androidCli = context.holds(WorkflowCondition.ANDROID_CLI)
        val agentDevice = context.holds(WorkflowCondition.AGENT_DEVICE)
        val flutter = flutter(context).takeIf { context.flutterProvider }
        val starts = listOfNotNull(
            "`taxilane emulator start` before every use of the Android emulator, since it may have been released".takeIf { context.emulatorProvider },
            "`taxilane simulator start` for the iOS simulator".takeIf { context.simulatorProvider },
        )
        val flutterDevices = listOfNotNull(
            "`-d \"\$ANDROID_SERIAL\"`".takeIf { context.emulatorProvider },
            "`-d \"\$IOS_SIMULATOR_UDID\"`".takeIf { context.simulatorProvider },
        )
        val explicit = listOfNotNull(
            "`--device \"\$ANDROID_SERIAL\"` to `android`".takeIf { androidCli },
            "`-destination \"id=\$IOS_SIMULATOR_UDID\"` to xcodebuild".takeIf { context.simulatorProvider },
            "${agentDeviceSelectors(context.emulatorProvider, context.simulatorProvider)} to `agent-device open`, never empty (`taxilane env` prints it)".takeIf { agentDevice },
            flutter?.takeIf { flutterDevices.isNotEmpty() }?.let { "${flutterDevices.joinToString(" or ")} to `$it`" },
        )
        val outsidePool = listOfNotNull("`android emulator`".takeIf { androidCli }, flutter?.let { "`$it emulators --launch`" })
        val parts = listOfNotNull(
            starts.takeIf { it.isNotEmpty() }?.let { "Run ${it.joinToString(", and ")}, with `--wait` in the background when the pool is full" },
            explicit.takeIf { it.isNotEmpty() }?.let { "pass the device explicitly: ${it.joinToString(", ")}" },
            "pass `--no-metrics` to every `android` command".takeIf { androidCli && !context.androidCliMetrics },
            outsidePool.takeIf { it.isNotEmpty() }?.let { "never start emulators with ${it.joinToString(" or ")}" },
            "never run `agent-device boot`, `agent-device shutdown` or `agent-device close --shutdown`".takeIf { agentDevice },
            "never run `adb kill-server` or `adb start-server`, and don't pass -s, -e or -d to adb".takeIf { context.emulatorProvider },
        )
        return parts.takeIf { it.isNotEmpty() }?.let { capitalized((it + GUIDE).joinToString("; ")) }
    }

    private fun capitalized(line: String): String = line.substring(0, 1).uppercase() + line.substring(1)

    private fun dependenciesText(context: WorkflowContext): String? {
        val runs = listOfNotNull(
            nodeInstallClause(context.nodeProject).takeIf { context.nodeProvider },
            pythonSyncClause(context.pythonProject).takeIf { context.pythonProvider },
            "`${flutter(context)} pub get` after `pubspec.yaml` or `pubspec.lock` change".takeIf { context.flutterProvider },
        )
        val folders = listOfNotNull("node_modules".takeIf { context.nodeProvider }, VIRTUAL_ENVIRONMENT.takeIf { context.pythonProvider })
        val isolation = folders.takeIf { it.isNotEmpty() }?.let {
            "; never link or copy ${it.joinToString(" or ")} from another worktree, " +
                "and give dev servers the port of a `\${port}` variable from .taxilane.json instead of a fixed port"
        }
        return runs.takeIf { it.isNotEmpty() }?.let { "This worktree has its own dependencies: run ${it.joinToString(", ")}${isolation.orEmpty()}." }
    }
}
