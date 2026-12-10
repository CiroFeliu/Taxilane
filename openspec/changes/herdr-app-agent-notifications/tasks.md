# Tasks

## 1. Runner model

- [ ] 1.1 Add `AgentRunner.HERDR_APP` and `RunnerNotifications.herdrApp`, with tracker tests for silent and notifying cases
- [ ] 1.2 Map `AgentStateSource.HERDR_APP` to the new runner in `observedAgents` (TUI pane first), with tests

## 2. Reading whether the app notifies

- [ ] 2.1 Add `HerdrAppSettingsFile` (`HERDR_APP_HOME` or `~/.config/herdr-app/settings.json`, alerts on unless `sounds.enabled` is `false`), with tests for missing file, missing key, malformed JSON and `false`
- [ ] 2.2 Give `CachedRunnerNotifications` the app's check (window running and alerts on) and wire it in `notificationPorts` with a `CliHerdrAppClient`, with tests

## 3. Command line

- [ ] 3.1 `PendingAgentNotifications` takes the app's terminals and marks matching sessions `HERDR_APP`, with tests using `FakeHerdrAppClient` and fixture output
- [ ] 3.2 Wire `HerdrAppAgentReader` into `AgentNotificationHook` from `TaxilaneCli`, with a hook test

## 4. Docs and checks

- [ ] 4.1 Roadmap (`docs/roadmap.md`, `docs/roadmap.es.md`): remove the app notifications bullet, add a check that turning the app's alerts off also hides its toast
- [ ] 4.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`
