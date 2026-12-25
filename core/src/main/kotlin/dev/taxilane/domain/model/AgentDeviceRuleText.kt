package dev.taxilane.domain.model

internal fun agentDeviceSelectors(android: Boolean, ios: Boolean): String = when {
    android && ios -> "`--platform android --serial \"\$ANDROID_SERIAL\"` or `--platform ios --udid \"\$IOS_SIMULATOR_UDID\"`"
    android -> "`--serial \"\$ANDROID_SERIAL\"`"
    else -> "`--udid \"\$IOS_SIMULATOR_UDID\"`"
}

internal fun agentDeviceRuleText(android: Boolean, ios: Boolean): String {
    val starts = listOfNotNull("`taxilane emulator start`".takeIf { android }, "`taxilane simulator start`".takeIf { ios }).joinToString(" or ")
    val fields = listOfNotNull("`serial`".takeIf { android }, "`udid`".takeIf { ios }).joinToString(" or ")
    val physical = listOfNotNull(
        "`\$TAXILANE_ANDROID_DEVICE_SERIAL`".takeIf { android },
        "`\$TAXILANE_IOS_DEVICE_UDID`".takeIf { ios },
    ).joinToString(" or ")
    return listOfNotNull(
        "`agent-device` is installed. Start the worktree's device first with $starts, and pass ${agentDeviceSelectors(android, ios)} " +
            "to `agent-device open` and to every `agent-device` command run without an open session: " +
            "with no selector, or an empty one, it can pick another worktree's device.",
        "The variable can still be empty in the command that starts the device or in a shell opened before it: `taxilane env` prints its value.",
        "Keep `--platform` in later commands and in `agent-device close`, since each platform has its own session.".takeIf { android && ios },
        "In its MCP tools, pass the variable's value, not its name, in $fields.",
        "On a physical device taken with `taxilane device acquire`, pass $physical instead.",
        "Never run `agent-device boot`, `agent-device shutdown` or `agent-device close --shutdown`, which act outside Taxilane's pools; " +
            "a plain `agent-device close` leaves running a device that was already on.",
        "For devices these rules take precedence over agent-device's own skills.",
    ).joinToString(" ")
}
