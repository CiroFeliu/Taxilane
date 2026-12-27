# Tasks

## 1. File manager

- [ ] 1.1 Add to `FileManagerContract` the scenarios for a broken link, a loop and a chain in `isInside`, and for writing through a chain; see the in-memory ones for the broken link and the loop fail, then fix `InMemoryFileManager` until both contract tests pass
- [ ] 1.2 Add `realPath` to `FileManager`, `NioFileManager`, `InMemoryFileManager` and `FakeFileManager`, verified by contract scenarios for a chain, a linked folder, a broken link, a loop and a missing file

## 2. Checking and writing an agent's file

- [ ] 2.1 Write regression tests with `InMemoryFileManager` and see them fail: installing the hooks and the block over a link replaces it, a linked `.claude` folder takes the write outside, a broken link is replaced, and a read-only or unreadable file is overwritten
- [ ] 2.2 Add `AgentFile`, `AgentFileFailure` and `AgentFileEditor`, verified by unit tests for each reason, their order, `.git` as a folder and as a file, and the target's name
- [ ] 2.3 Make `ClaudeCodeHooks` preview and write with `AgentFile` through the editor, checking only when there is something to change; the regression tests of the hooks pass
- [ ] 2.4 Make `AgentInstructionsBlock` do the same and return `Result`; the regression tests of the block pass
- [ ] 2.5 Test both use cases on real files in a temporary folder: link, chain, linked folder, read-only target and kept permissions

## 3. Uninstall and migration

- [ ] 3.1 Pass user files from `MachineUninstall`, verified by a test with linked settings and instructions and another with a read-only target reported as failed
- [ ] 3.2 Carry the working tree in `LegacyLeftover.Hooks`, keeping the identifiers of the `--json` output, verified by the existing tests and one where a repository's link leads outside and the other items are migrated
- [ ] 3.3 Name the linked file among the files to commit, verified by a test with `config/claude.json`

## 4. Command line

- [ ] 4.1 Move the guide block commands to `GuideBlockCommands.kt` and lower the cap of `TaxilaneCli.kt`; `GuideCommandsTest` passes unchanged
- [ ] 4.2 Build the `AgentFile` of each target, with the nearest `.git` for `--file`, verified by tests for `--agent`, `--project`, `--file` in and out of a repository, and a worktree linked to its main checkout
- [ ] 4.3 Fail before asking and name the target in the list of changes, verified by tests of the output and the exit code of `hooks` and `guide`, with the texts of files without links unchanged
- [ ] 4.4 Add an end-to-end test that installs and uninstalls the hooks and the block over links in its sandbox home, and checks that the links stay

## 5. Desktop app

- [ ] 5.1 Pass a user file from `ClaudeHooksState` and show the target in the confirmation, verified by a state test and a UI test with linked settings
- [ ] 5.2 Add the error texts in English and Spanish, verified by a UI test where "Install" on a broken link shows the reason and opens no confirmation

## 6. Docs and integration checks

- [ ] 6.1 Explain links, their limit in a repository and the refused cases in `docs/agents.md` and `docs/agents.es.md`; `mkdocs build --strict` passes
- [ ] 6.2 Run `./gradlew test koverVerify`, `./gradlew detekt detektBaselineCheck` and `RatchetTest` against `origin/develop` through `taxilane build run`, all passing
- [ ] 6.3 Run `code-review high` on the uncommitted change and fix what holds up, with the tests passing again

## Workflow follow-up

- Archive the change in this branch and remove its bullet from "Robustness" in `docs/roadmap.md` and `docs/roadmap.es.md`.
- Commit, push and open the pull request against `develop`.
