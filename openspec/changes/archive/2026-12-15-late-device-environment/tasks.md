# Tasks

## 1. Names and content of the live file (core)

- [x] 1.1 Write failing tests first: the names that depend on an acquisition for a repository with the emulator, simulator and a custom pool, minus names `env` or shared variables override; verify `./gradlew :core:test` fails for the missing code
- [x] 1.2 Compute those names next to the environment resolver (on-demand contributions, physical device variables with their `SHOGUN_*` copies, custom pool variables) and verify 1.1 passes
- [x] 1.3 Render the live file (`unset` of those names, then `export` of the environment resolved without reserving, POSIX-quoted) with tests for quoting and for a declared `ANDROID_SERIAL` that wins; verify with `:core:test`
- [x] 1.4 Render the `$CLAUDE_ENV_FILE` line (absolute quoted paths, `-nt` checks on `taxilane-env.json`, `device-leases.json`, `pool-leases.json`, fallback `touch`) and test it by running it in `sh` against fixture files: no `taxilane` run while nothing changed, one run after a change, the command still runs when `taxilane` is missing

## 2. CLI

- [x] 2.1 Regression test first: a session started in an emulator worktree with no device, then a reserved console port, sourcing `$CLAUDE_ENV_FILE` in `sh` sees `ANDROID_SERIAL`; verify it fails on today's code
- [x] 2.2 `taxilane hook session-start`: write the line when the conditions of the spec hold (also with an empty environment), leave acquisition-dependent names out of the static `export` lines; tests for every scenario of the modified and added requirements
- [x] 2.3 `taxilane hook session-env <worktree>`: resolve without reserving, write `<admin>/taxilane-session.sh` atomically with the pre-read time as its modification time, exit codes as specified; tests for refresh, release, working tree untouched and not a repository
- [x] 2.4 Add the subcommand to `CliHelp.kt` and the hook arguments parser, keeping `TaxilaneCli.kt` within its length cap by putting the new code in its own file; verify the architecture tests pass
- [x] 2.5 End-to-end test in `cli/src/e2eTest` for the waited-device scenario of `device-capacity-wait` (session started before, acquisition after, next sourced command sees the serial); verify `./gradlew :cli:e2eTest`

## 3. Docs

- [x] 3.1 Update `docs/agents.md` and `docs/agents.es.md` (SessionStart bullet: device variables stay current for the session) and the `hook` section of `docs/guide/cli.md` and `docs/guide/cli.es.md`; verify `mkdocs build --strict`

## 4. Verification

- [x] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
- [x] 4.2 End-to-end check with the installed CLI: `SessionEnvironmentEndToEndTest` sources a real `$CLAUDE_ENV_FILE` written by the hook in `sh`, records a console port and then removes it, and checks the next command's `ANDROID_SERIAL` (booting a real emulator was left out: it changes the machine's state and the serial comes from the reservation, not the boot)

## Workflow follow-up

- `code-review high` on the uncommitted change, fixes and re-run of the tests.
- Archive the change with `/openspec-archive-change`, updating the roadmap if it applies.
- Implementation commit, push, update with `origin/develop` and pull request to `develop`.
