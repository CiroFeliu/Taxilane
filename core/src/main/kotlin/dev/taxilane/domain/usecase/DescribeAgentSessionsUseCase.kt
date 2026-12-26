package dev.taxilane.domain.usecase

import dev.taxilane.domain.io.HerdrClient
import dev.taxilane.domain.io.OrcaClient
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DescribeAgentSessionsUseCase(herdr: HerdrClient, orca: OrcaClient, now: () -> Long) {

    private val titles = SessionTitles(herdr, orca, now)
    private val times = SessionTimes(now)
    private val turn = Mutex()

    suspend operator fun invoke(detection: AgentDetection): AgentDetection = turn.withLock {
        detection.copy(agents = titles.fill(times.complete(detection.agents)))
    }
}
