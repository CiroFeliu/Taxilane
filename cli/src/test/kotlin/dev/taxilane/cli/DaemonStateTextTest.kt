package dev.taxilane.cli

import dev.taxilane.domain.model.DaemonKeptReason
import dev.taxilane.domain.model.DaemonKind
import dev.taxilane.domain.model.DaemonState
import dev.taxilane.domain.model.DaemonStopReport
import dev.taxilane.domain.model.KeptDaemon
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class DaemonStateTextTest {

    @Test
    fun `a held daemon says whether its session ended`() {
        assertEquals("state=held", daemonStateDetail(DaemonState.Held(sessionEnded = false), Instant.EPOCH))
        assertEquals("state=held  session=ended", daemonStateDetail(DaemonState.Held(sessionEnded = true), Instant.EPOCH))
    }

    @Test
    fun `a daemon kept because it is held says why in text and JSON`() {
        assertEquals("held by a task that never ends", DaemonKeptReason.HELD.label)

        val report = DaemonStopReport(stopped = emptyList(), kept = listOf(KeptDaemon(1, DaemonKind.GRADLE, DaemonKeptReason.HELD)))
        val kept = gradleStopJson(report).getValue("kept").jsonArray.single().jsonObject

        assertEquals("held", kept.getValue("reason").jsonPrimitive.content)
    }
}
