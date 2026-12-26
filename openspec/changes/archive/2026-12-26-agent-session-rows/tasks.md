# Tasks

## 1. What Herdr and Orca report

- [x] 1.1 Read `tab_id` and `terminal_title_stripped` in `listAgents()` and add `HerdrClient.listTabs()`, in the client and `FakeHerdrClient`; verified in `CliHerdrClientTest` with a `tab-list.json` fixture copied from the real output with placeholder names, including a label that isn't its number.
- [x] 1.2 Read `paneKey` and `stateStartedAt` in `agentsByWorktree()`, and `tabId` and `leafId` in `terminals()`; verified in `CliOrcaClientTest`, with a test that matches the agent of `worktree-ps-folder-agent.json` to its terminal in `terminal-list-folder.json`.

## 2. Names and times in core

- [x] 2.1 Carry the tab, the pane key, the time and `guessed` in `RunningAgent` through the detection; verified by detection tests of Orca's time, the registry's time in the same phase, the registry in another phase and a guessed pair.
- [x] 2.2 Add `DescribeAgentSessionsUseCase` with the name's order of preference, the limits on reads and the changes it sees; verified by one test per scenario of "Name of a session", "Never another session's name", "Time in the state" and the Herdr and Orca read limits.
- [x] 2.3 Add `FocusOrcaTerminalUseCase` and `OrcaTerminalNotFound`; verified by tests of the second terminal, a closed terminal and a window that can't be raised.
- [x] 2.4 Update the architecture pages (domain and infrastructure), in both languages; verified with `mkdocs build --strict`.

## 3. Remember the expanded rows

- [x] 3.1 Add `expandedSessions` to `settings.json` and `ShellPreferenceRepository`, with the `ExpandedSessions` holder; verified in `JsonSettingsFileTest` (round trip, a file without the key) and by tests of the toggle and of forgetting removed worktrees.

## 4. The lines in the lists

- [x] 4.1 Move the list items out of `WorktreeListPane.kt` to `WorktreeListItems.kt` and lower the cap; verified by the existing tests and `RepositoryArchitectureTest`.
- [x] 4.2 Add `ListItem.SessionLine` after its row in every grouping and inside changes; verified by tests of `listItems`, `visibleRefs`, the view's summary and the group counts with an expanded row.
- [x] 4.3 Add the toggle to the row's name cell and the session line, wide and narrow, with the texts in both languages; verified by UI tests of the toggle with two sessions and with one, and of the line's content, order and missing time.
- [x] 4.4 Focus the clicked session, and let Enter through to a focused line; verified by UI tests with fakes for Herdr, Orca, the Herdr app, an unknown runner, a failed focus and Enter with the worktree selected.

## 5. Names in the tooltip and the detail

- [x] 5.1 Name the sessions in the indicator's tooltip when there are several; verified in `AgentIndicatorModelTest`.
- [x] 5.2 Name them in the Agent section when there are several; verified by a UI test of the section with two sessions and with one.

## 6. Docs

- [x] 6.1 Describe the lines, the names and the click in the desktop app guide and the UI architecture page, in both languages; verified with `mkdocs build --strict`.

## 7. Integration checks

- [x] 7.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`, and raise the floors the change allows.
- [x] 7.2 Open the app hidden with `taxilane headless start` on a checkout with several sessions, and check a capture of the collapsed and expanded rows, wide and narrow.
- [x] 7.3 With the maintainer's permission, run `herdr agent focus` on a pane in another tab and check that the tab comes forward; otherwise focus the tab first, with its test.

## Workflow follow-up

- Code review, then archive with the roadmap updated in both languages: remove the bullet about session names in the indicator and the inspector, and the one about the session names of a group's worktrees and of the multirepo agent, and the one about `herdr agent focus` if 7.3 settles it.
- Commit, merge `origin/develop` and open the pull request against `develop` with `Closes #493`.
