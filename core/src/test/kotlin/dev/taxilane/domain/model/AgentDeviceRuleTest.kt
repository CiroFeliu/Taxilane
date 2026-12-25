package dev.taxilane.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AgentDeviceRuleTest {

    private val ruleId = "resources.agent-device"
    private val bothPlatforms =
        WorkflowContext(inMainCheckout = false, runnerAvailable = true, emulatorProvider = true, simulatorProvider = true, agentDeviceInstalled = true)

    private fun rule(context: WorkflowContext): WorkflowRule? = WorkflowRules.rulesFor(context).applicable.firstOrNull { it.id == ruleId }

    private fun text(context: WorkflowContext): String = checkNotNull(rule(context)).text

    @Test
    fun `with both providers it names both devices, started first`() {
        val text = text(bothPlatforms)

        assertTrue("first with `taxilane emulator start` or `taxilane simulator start`" in text, text)
        assertTrue("`--platform android --serial \"\$ANDROID_SERIAL\"` or `--platform ios --udid \"\$IOS_SIMULATOR_UDID\"` to `agent-device open`" in text, text)
        assertTrue("with no selector, or an empty one" in text, text)
        assertTrue("`taxilane env` prints its value" in text, text)
        assertTrue("Keep `--platform` in later commands and in `agent-device close`" in text, text)
        assertTrue("not its name, in `serial` or `udid`" in text, text)
    }

    @Test
    fun `with only the emulator provider it names nothing of iOS`() {
        val text = text(bothPlatforms.copy(simulatorProvider = false))

        assertTrue("`--serial \"\$ANDROID_SERIAL\"`" in text && "pass `\$TAXILANE_ANDROID_DEVICE_SERIAL` instead" in text, text)
        listOf("--platform", "udid", "UDID", "taxilane simulator").forEach { assertFalse(it in text, text) }
    }

    @Test
    fun `with only the simulator provider it names nothing of Android`() {
        val text = text(bothPlatforms.copy(emulatorProvider = false))

        assertTrue("`--udid \"\$IOS_SIMULATOR_UDID\"`" in text && "pass `\$TAXILANE_IOS_DEVICE_UDID` instead" in text, text)
        listOf("--platform", "serial", "SERIAL", "taxilane emulator").forEach { assertFalse(it in text, text) }
    }

    @Test
    fun `a physical device is passed with its own variables`() {
        val text = text(bothPlatforms)

        assertTrue("`taxilane device acquire`" in text, text)
        assertTrue("`\$TAXILANE_ANDROID_DEVICE_SERIAL` or `\$TAXILANE_IOS_DEVICE_UDID` instead" in text, text)
    }

    @Test
    fun `it forbids starting and stopping devices, allows a plain close and wins over the skills`() {
        val text = text(bothPlatforms)

        assertTrue("Never run `agent-device boot`, `agent-device shutdown` or `agent-device close --shutdown`" in text, text)
        assertTrue("a plain `agent-device close` leaves running a device that was already on" in text, text)
        assertTrue("take precedence over agent-device's own skills" in text, text)
    }

    @Test
    fun `without agent-device or a device provider the rule isn't listed at all`() {
        listOf(bothPlatforms.copy(agentDeviceInstalled = false), bothPlatforms.copy(emulatorProvider = false, simulatorProvider = false)).forEach { context ->
            val selection = WorkflowRules.rulesFor(context)

            assertFalse((selection.applicable + selection.inapplicable).any { it.id == ruleId }, context.toString())
        }
    }

    @Test
    fun `the catalog keeps the rule with its condition`() {
        assertEquals(WorkflowCondition.AGENT_DEVICE, WorkflowRules.all.single { it.id == ruleId }.condition)
    }
}
