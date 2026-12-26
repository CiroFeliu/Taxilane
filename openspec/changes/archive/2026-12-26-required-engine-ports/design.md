# Design

## Context

See proposal.md for the motivation. The defaults in the constructors the engine is assembled from, and what forgetting each one does:

| Class | Defaults today | If forgotten |
|---|---|---|
| `EnginePorts` | five ports with `NONE`, `hotMcpLaunchReader`'s `NONE`, `hostOs` with macOS | the feature is off, or the wrong system |
| `EngineOptions` | `reportDiagnostic` | warnings are lost |
| `EngineOptions` | clock, two pauses, optional environment cache | the real clock and pauses, or no cache: the right behaviour |
| `TaxilaneEngine` | `options` | it inherits all of the above |
| Launchers | `takesFocus` | it takes the focus |
| Launchers | session naming or its registry, process check, shell, start timeout | no session name, or it ignores the factory's value |
| Launchers | Orca's `samePath`, the Herdr app's `inside`, poll interval and app start timeout | the only value production uses |
| Runners | launcher, Orca's shell and three device lookups | a launcher with all of the above; the device isn't shown (#521) |

The two points #521 left still apply: `AgentRunnerFactory` passes Orca neither `usesPowerShell` nor the launcher's `timeout`. Both surfaces pass the factory the host system and `AGENT_START_SECONDS`, the same values as the defaults, so production behaves the same; a test that shortens the timeout doesn't reach Orca's launcher.

`docs/architecture/overview.md` already says `EnginePorts` has no defaults. This change makes it true.

## Goals / Non-Goals

**Goals:**
- A composition that forgets something that changes behaviour doesn't compile.

**Non-Goals:**
- The use cases' own defaults, Orca's two open use cases among them: they have their list, and the roadmap has an item to empty it. Only the entries this change empties are removed.
- `ClaudeSessionNaming`'s defaults: the factory is its only production caller, and passes everything but the poll interval.
- Changing a timeout or what any launch does.

## Decisions

### Remove what changes behaviour, keep what tunes it

`EnginePorts`, `TaxilaneEngine`, `HerdrAgentLauncher` and the three runners end with no defaults. The list starts with `EngineOptions` at 4, `HerdrAppAgentLauncher` at 3 (`inside`, `startTimeout`, `pollInterval`) and `OrcaAgentLauncher` at 2 (`samePath`, `pollInterval`).

- Discarded: removing only the three defaults the issue names. `takesFocus` without a default already breaks the runners' default launcher, and the shell and the session naming are the same mistake in the same constructor; they would enter the list on its first day.
- Discarded: removing them all. Passing the clock and the pauses from both compositions adds noise and prevents no mistake: their defaults are the real ones.

`OpenWorktreeInHerdrUseCase`, `OpenGroupInHerdrUseCase` and `OpenMultirepoAgentInHerdrUseCase` default to a launcher built without `takesFocus`, which no longer compiles, so they require it and leave `USE_CASE_DEFAULT_EXCEPTIONS`.

### A separate list for the rule

The check of `UseCaseDefaults` is shared by both rules, each with its classes, its list and its message. The new list is `ENGINE_DEFAULT_EXCEPTIONS`.

- Discarded: adding the classes to `USE_CASE_DEFAULT_EXCEPTIONS`. The ratchet rejects any entry added to it, correctly, while it adopts a list the base doesn't have.

The engine, its ports and its options are checked by name, so the rule fails if one is not found: renaming it would otherwise switch the barrier off. Launchers and runners are found by the `AgentLauncher` and `AgentRunner` suffixes in the use case package, so a new runner is checked without touching the rule.

The entries of `ENGINE_DEFAULT_EXCEPTIONS` are the ones kept above, for the reason given there.

### Tests keep their shortcuts in fixtures

Most tests don't care about these values. `fakeEnginePorts` takes the seven ports as parameters, with its own defaults, and a new `fakeEngineOptions` does the same for the options. Launcher tests get one helper per launcher. A default in a fixture is a choice of the tests; the rule only reads production code.

## Risks / Trade-offs

- [Many test files change, and four pull requests about to be merged touch some of them] → The edits are mechanical, and `develop` is merged before opening the pull request. #538 changes `OpenWorktreeInOrcaUseCase`, which this change leaves alone.
- [Orca's launcher starts using the factory's timeout] → Same value in production. Tests with a short timeout now apply it to Orca too, which is what they ask for.
- [A default that switches something off can still hide in a use case or in `ClaudeSessionNaming`] → The first has its own list; the second has one production caller.
- [The rule sees constructor defaults, not a composition that passes `NONE` on purpose] → That is written in the code and visible in a review.
