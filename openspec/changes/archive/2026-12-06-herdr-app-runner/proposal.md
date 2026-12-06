# Proposal

## Why

Herdr now ships a desktop app built on herdr-core, driven by `herdr-app` (the window: spaces, tabs) and `hc` (herdr-core: terminals and agents). It runs its own server and doesn't share agents with Herdr TUI, so Taxilane, which only drives the TUI's `herdr` command, can't open worktrees in it, read its agents' states or close its spaces. People who move to the app lose the runner integration.

## What Changes

- A third runner, **Herdr app** (`RunnerId.HERDR_APP`), next to Herdr (TUI) and Orca, behind the existing `AgentRunner` port, with its own client port and argv adapter over `herdr-app` and `hc`. Herdr TUI keeps working exactly as today.
- "Open in Herdr app" in the desktop app and `taxilane open <target> --herdr-app [--agent] [--new]`: start the app when its window isn't running, focus the worktree's live agent, or open the worktree as a space (or a new tab with `--new`) running the agent with the worktree's environment.
- Agent states for "Waiting for you" read from herdr-core (`hc ls --json`, OSC 7501 statuses `working`, `blocked`, `done`, `idle`, `error`), once per check, never starting herdr-core.
- Every removal path closes the worktree's Herdr app space, as it does for Herdr's workspace and Orca's terminals, and says so before confirmation.
- The runner choice (Settings → Default runner, `taxilane open` without a flag, menus' order, workflow rules) covers three runners. `--herdr`, `--orca` and `--herdr-app` are mutually exclusive.
- Docs: `docs/agents.md` (+ `.es.md`) gets a "Herdr app" section and an updated "Choosing the runner"; the roadmap is updated.

Out of scope: a Taxilane mod for the app that provisions the worktrees its own "New worktree" creates. The app only runs mods placed in a personal layout, so it moves to the roadmap (see `design.md`).

## Capabilities

### New Capabilities
- `herdr-app-integration`: opening worktrees, groups and the multirepo agent in the Herdr desktop app, its agents' states, closing its spaces on removal and the `--herdr-app` command line.

### Modified Capabilities
- `runner-choice`: the default runner choice, the runner-in-use resolution and the menus' order cover Herdr app as a third runner.
- `default-runner`: the desktop app detects whether the Herdr app is installed, together with Herdr and Orca.

## Impact

- `core`: `RunnerId` gains `HERDR_APP` (serialized in `~/.taxilane/settings.json`; older files keep working); new `HerdrAppClient` port, `CliHerdrAppClient` adapter, `HerdrAppAgentRunner` and its open/close/state use cases; `DetectRunningAgentsUseCase` and the removal engine read a third source.
- `cli`: `open --herdr-app`, JSON output (`herdr_app`, `terminal`), availability messages. New code goes in files of their own; `TaxilaneCli.kt` and `CommandJson.kt` only get dispatch lines (their length caps stay).
- `desktopApp`: "Open in Herdr app" action, Settings runner choice, removal notices, runner badge.
- External: Herdr app ≥ 0.1.20 and herdr-core ≥ 0.1.23 (`herdr-app`, `hc` in `~/.local/bin` or on `PATH`). Test fakes and JSON fixtures; no real `hc`/`herdr-app` writes in tests.
