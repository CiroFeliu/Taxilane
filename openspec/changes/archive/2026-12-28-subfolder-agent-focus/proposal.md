# Proposal

## Why

In the main checkout's row, clicking an agent that runs in the Herdr app in a subfolder of the checkout starts a second agent instead of focusing the live one (#562). Agent detection gives the main checkout the terminals in its subfolders, but opening the main checkout only looks at terminals whose folder is exactly the checkout's, so the terminal the row offers to focus is discarded.

## What Changes

- Opening a checkout in the Herdr app and detecting its agents decide with one rule which terminals belong to it: a terminal belongs to the checkout its folder is in, subfolders included, unless a folder between the terminal's and the checkout's root is itself a checkout (it holds a `.git` entry).
- The main checkout is no longer matched by its exact folder. Agents of worktrees or repositories nested inside it are still ignored, now through the shared rule.
- Any other worktree follows the same rule, so a repository nested inside a worktree no longer counts as that worktree's when opening, as it already doesn't when detecting.
- The multirepo folder keeps its exact match.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-app-integration`: adds which Herdr app terminals belong to a checkout when opening it, the same ones its row shows.

## Impact

- `core`: `OpenWorktreeInHerdrAppUseCase`, `HerdrAppAgentLauncher` (a new constructor parameter, passed where the engine is assembled), `DetectRunningAgentsUseCase` (uses the shared rule), `AgentRunnerFactory`.
- Tests: `MainCheckoutSubfolderAgentTest` (regression), `OpenWorktreeInHerdrAppUseCaseTest`, `LauncherFixtures`.
- Docs: `docs/agents.md` and its Spanish translation.
- No change to the command line's options, to the JSON output or to settings.
