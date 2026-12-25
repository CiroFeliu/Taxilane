# Design

## Context

- `AcquireBuildSlotUseCase` compares `running.size` with the limit and refuses a build when a ticket of another worktree is ahead (`othersAheadOf`). `WaitInLine` keeps the tickets.
- The capacity profile gives whole slots: 1 with Light, 2 with Balanced, and one per 16 GB and at most one per 4 cores with Automatic. Many machines have one slot, so a weight only helps there if a small build takes less than a slot.
- `HeavyBuildCommand` already reads a Gradle command's tasks for the hook. `taxilane build run` receives its command as argv, which is the same list of words.
- `build-turns.json` and `device-queue.json` are read with `ignoreUnknownKeys`. A decoding error reads as no running builds, which would let every build in.
- `WaitTicket.request` is an optional text already stored in the queue file, unused by the build queue.

### Measurements

One run each on a 24 GB, 12-core Mac, on this repository, without the build cache. Only the Gradle, Kotlin and test worker JVMs were sampled, once a second, so processes the tests start (such as `git`) aren't counted and the figures are lower bounds. Wall time includes any wait in the turn.

| Command | Wall time | Peak resident memory |
|---|---|---|
| `:core:compileKotlin` | 12 s | 2.6 GB |
| `:core:compileKotlin --rerun-tasks` | 9 s | 2.1 GB |
| `:core:test --tests 'dev.taxilane.architecture.*'` | 15 s | 3.0 GB |
| `:core:test --rerun` | 73 s | 1.2 GB |
| `test koverVerify` | 281 s | 4.0 GB |

The three narrow builds averaged about 2 cores. They fit in half of what Automatic reserves per slot (8 GB, 2 cores), and what sets them apart most is how long they last. They are a sanity check, not a calibration.

## Goals / Non-Goals

**Goals:**

- Full builds behave exactly as today, so no profile changes meaning.
- When in doubt, a build is full: a wrong guess costs waiting, not memory.
- No new setting, option, file or hook.

**Non-Goals:**

- Sizes for Maven, `xcodebuild` and Swift. Maven's `-pl` doesn't show up in the commands agents run, and an Xcode or Swift target builds its dependencies.
- More than two sizes.
- Reading the size of builds that don't go through the turn.
- Telling agents about sizes in `taxilane guide` or the session start. The denial already quotes the command to run.

## Decisions

### The size comes from the command

`BuildSize { SMALL, FULL }` lives in a new `BuildSize.kt`, with `halves` 1 and 2. `HeavyBuildCommand.sizeOf(words)` answers `SMALL` only for the shapes in the spec and `FULL` for everything else, including commands of other tools and scripts.

The rule needs an explicit module path. `./gradlew compileKotlin` compiles every module, and `./gradlew test --tests X` starts the tests of all of them. A test task counts as filtered only when a `--tests` (or `--tests=`) comes after it and before the next task, as Gradle reads it.

The task names are a short list rather than any `compile…` or `…Test`: `compileReleaseArtProfile` needs the optimised app, `compileProductionExecutableKotlinWasmJs` links it, and `iosSimulatorArm64Test` links a native test binary, all as heavy as a full build. A test task with another name, such as `integrationTest`, is full.

A long-running task (`run`, `hotRun`) wrapped by hand is full, although the hook lets it through: it isn't light because it is cheap. So the light check splits in two, invocations that only read the build and invocations that keep running, and only the first counts as small.

Alternatives discarded:

- **Declared in `.taxilane.json`**: every repository would need a list of commands and sizes to keep up to date, and the profile's rule is that a repository never sets the machine's limits.
- **Measured from earlier runs**: the memory belongs to daemons shared between builds, which aren't children of the command, so it can't be attributed to one. It would also need a history file, and the first run would still have no size.
- **A `--size` option**: the agent that wants to skip the wait would be the one that sets it.

### Half a slot, not more slots

The room is `limit × 2` halves. A build fits when the halves in use plus its own don't exceed it. With only full builds this is the same comparison as today.

Alternative discarded: a full build takes two slots and a small one takes one. It would halve the full builds of every profile, or force changing the numbers users already chose in Custom.

### Strict order, also within a worktree

Nobody starts while an earlier ticket waits, so a full build only waits for builds that were already running. That is the whole protection against starvation, and it is today's rule. Its cost is that half a slot can stay empty while a full build is first in line.

`othersAheadOf` ignores tickets of the same worktree. With equal builds that was harmless. With sizes, a worktree's small builds could keep taking the half its own full build needs, and everyone behind it would wait too. The build queue uses its own check that counts every ticket ahead. The devices and the desktop turn keep `othersAheadOf`.

Alternative discarded: let small builds overtake for a limited time or number of times. It fills the empty half, but needs a counter in the shared queue file that earlier versions wouldn't respect, for builds that last seconds.

### Stored state and earlier versions

- `SlotEntry` gains `size: String? = null`, written as `small` or `full`. Missing or unknown reads as full. It is a text, not a serialized enum, because an unknown enum value would fail decoding and read as no running builds.
- The waiter's size goes in `WaitTicket.request`, so the queue file doesn't change. Missing or unknown reads as full. It is only for display: each process decides with its own build's size.
- An earlier version ignores the field and counts one slot per build. It enters only when fewer builds run than there are slots, and no build weighs more than one, so it never goes over.
- When an earlier version rewrites the file (it starts or ends a build, or drops a dead one), the sizes are lost and small builds count as full until they end. The figure can then read over the limit for a while. That errs on the side of waiting, and only while two versions are in use.

Alternative discarded: working out the size from the stored command each time. It needs no field, but the command is stored joined with spaces, so a test filter with spaces would be read as more tasks, and two versions with different rules would disagree about the same build.

### More light invocations

The new list only has invocations that configure the build and print something, the same work as `tasks`, which is already light. A Gradle task is compared by the last segment of its path, so `:core:dependencies` is light too. An option that is another option's value (`--args "-m"`) doesn't count.

This reverses a line of `2026-12-08-fix-build-turn-redirections`, which kept `properties` heavy as real work: it does no more than `tasks`. `compileKotlin` and `sonar` stay heavy, as that design said. Two existing scenarios used `properties` and `dependencies` as examples of a build, so they change to a made-up `printSize` task. What they check stays the same.

Maven goals are the words that aren't options or the value of a known option. An unknown option's value reads as a goal, which makes the command heavy.

### What each surface shows

- `buildStateLines`: `build slots: 1.5 of 2 in use`, and `(small)` after a small build or waiter. Whole numbers have no decimals, so a machine with only full builds prints what it prints today.
- `buildStateJson`: `inUse` is a number of slots. `limit` keeps its meaning. A reader that compared `running.length` with `limit` has to use `inUse`, which the release notes say.
- The wait line and the errors add the amount in use when only part of the slots is taken: "All 2 build slots are taken" wouldn't be true with 1.5.
- `taxilane status` counts builds per worktree and doesn't mention slots, so it stays as it is. `StatusCommand.kt` isn't touched, which `fix/status-watch` rewrites.
- App: `MachineSummary` gains the slots in use for the build slots, since `poolInUse` is a whole number shared with the other pools. The figure and the over-the-limit warning use it. With no limit the figure is still the number of builds. The strings format the half with each language's decimal mark.

### One change, light invocations first

Both parts edit `HeavyBuildCommand` and the same spec, so two changes would conflict with each other. The tasks put the light invocations first, as a block that works and is tested on its own. If the rest is held back, that block can ship alone.

### Parallel branches

About 20 worktrees are open. None changes the build turn's code or its spec today. These do share files with this change:

- `Strings.kt`, `EnglishStrings.kt`, `SpanishStrings.kt`: `agent-scan-failures`, `multirepo-validity`, `rehearsal-only-for-demos`. Only the build slot lines change here.
- `docs/guide/cli*.md`, `docs/architecture/*`, `docs/roadmap*.md`: most of them. Edits stay on the build turn's lines.
- `CliHelp.kt` (397 of 400 lines), `WorkflowRules.kt`, `ArchitectureExceptions.kt`, `TaxilaneEngine.kt`: not touched. `MachineResources.kt` is at its cap and isn't touched either.

## Risks / Trade-offs

- [A module's compile also compiles the modules it depends on, and `--tests '*'` runs them all] → It is still one module's work, and at worst two of them share a slot meant for one build.
- [Two small builds in different worktrees use two Gradle daemons] → The daemon pool's own limit still applies. The measured pair stays under one slot's 16 GB.
- [A full build first in line leaves half a slot empty] → Accepted in exchange for no starvation.
- [`dependencies` can download artifacts' metadata] → It takes network, not the memory and cores the turn protects.
- [Build logic in `buildSrc` is compiled by light invocations too] → `tasks` and `help` already do it today.

## Migration Plan

Nothing to migrate: files without sizes read as full builds. Going back to an earlier version ignores the field. Installed hooks keep working, since only the binary they call changes.
