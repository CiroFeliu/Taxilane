# Tasks

## 1. The cap with every provider

- [ ] 1.1 Change the cap's test in `core/src/test/kotlin/dev/taxilane/domain/model/WorkflowRulesTest.kt` (and the one in `AndroidCliRuleTest`) to a context that declares every provider, the `android` CLI and custom pools, expecting at most eleven lines. Verify: it fails with 15 lines on the current code.
- [ ] 1.2 Add `core/src/test/kotlin/dev/taxilane/domain/model/SessionStartDigestTest.kt` with the scenarios of the new `agent-workflow-guide` requirement and of the modified emulator, simulator, `android` CLI and Flutter requirements: only the applicable parts, `--no-metrics` only while metrics are off, `fvm flutter`, the manager and tool named, and no digest line without the providers. Verify: it fails.

## 2. The digest lines

- [ ] 2.1 Extract `nodeInstallClause` and `pythonSyncClause` from `nodeRuleText` and `pythonRuleText` without changing the guide's text.
- [ ] 2.2 Add `core/src/main/kotlin/dev/taxilane/domain/model/SessionStartDigest.kt` with the devices and dependencies lines, drop `inSessionStart` from the emulator, `android` CLI, simulator, Flutter, node and python rules, and insert the digests in `WorkflowRules.sessionStartRules` before the first resource rule. Verify: `./gradlew :core:test --tests 'dev.taxilane.domain.model.*'` passes.
- [ ] 2.3 Update the tests that read the old rules from the session start (`NodeWorkflowRuleTest`, `PythonWorkflowRuleTest`, `AndroidCliRuleTest`, the Flutter tests in `WorkflowRulesTest`) so they read the guide's rule or the digest line.

## 3. Docs and validation

- [ ] 3.1 Update the session-start description in `docs/agents.md` and `docs/agents.es.md`.
- [ ] 3.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` through `taxilane build run --` and the ratchet against `origin/develop`. Verify: all pass.
