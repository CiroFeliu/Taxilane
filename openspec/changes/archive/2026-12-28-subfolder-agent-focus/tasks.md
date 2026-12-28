# Tasks

## 1. Shared rule

- [x] 1.1 Add `hasCheckoutBetween` to `domain/model` with unit tests (no entry, an entry in the folder itself, an entry in a folder between, the root's own entry ignored, a path without a root) and use it from `DetectRunningAgentsUseCase.attributedWorktree`; `DetectRunningAgentsUseCaseTest` still passes

## 2. Opening in the Herdr app

- [x] 2.1 See `MainCheckoutSubfolderAgentTest` fail with `OPENED`, then give `HerdrAppAgentLauncher` the `hasGitEntry` parameter, passed from `AgentRunnerFactory`, and stop matching the main checkout by its exact folder; the test passes
- [x] 2.2 State the nested worktree's `.git` entry in `opening the main checkout ignores agents of worktrees nested inside it` and add to `MainCheckoutSubfolderAgentTest` that detection and opening agree on a nested worktree's agent and on a space in a subfolder; they pass
- [x] 2.3 Say in `docs/agents.md` and `docs/agents.es.md` that subfolders count and nested checkouts don't; `mkdocs build --strict` passes
- [x] 2.4 After the code review: tests, seen failing, for the session of a subfolder agent, the checkout's own folder going first (agent and space) and a link into a nested checkout; then fix the launcher

## 3. Verification

- [x] 3.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass, through `taxilane build run`

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive the change; check the roadmap. Then the implementation commit and push, the update with `develop` and the pull request to `develop` with `Closes #562`.
