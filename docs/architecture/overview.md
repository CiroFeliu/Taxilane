# Overview

Taxilane is a **Kotlin/JVM desktop** application built with **Compose Multiplatform** (Compose Desktop), plus the `taxilane` command-line tool.

## Modules

There are three Gradle modules:

| Module | What it holds | Depends on |
|---|---|---|
| **`core`** | The domain (models, ports, use cases) and the infrastructure that implements its ports: processes, files, the JSON catalog and settings. Plain Kotlin/JVM, without Compose or AWT. | Coroutines, `kotlinx.serialization` |
| **`desktopApp`** | The desktop application: Compose UI (screens and ViewModels), `AppContainer`, the entry point and `AwtClipboardWriter`, the only port implementation that needs the desktop toolkit. | `core`, `cli`, Compose Desktop |
| **`cli`** | The `taxilane` command: argument parsing and its commands (worktrees, environment, providers and agent hooks; see the [command-line reference](../guide/cli.md)) on top of `core`. The desktop app's launcher runs it when it receives arguments. | `core` |

`core` exists so that a second front end — the `taxilane` command-line tool — can run the same use cases without pulling in the desktop UI. Packages didn't change when it was extracted (`dev.taxilane.domain…`, `dev.taxilane.infrastructure…`); the module boundary is what keeps the UI out of `core`. The test doubles live in `core`'s test fixtures, shared by every module's tests.

The root `build.gradle.kts` sets the compiler policy for every Kotlin module, including modules added later: any compiler warning fails the build, in production, test and test fixture sources alike, so a warning is fixed in the change that introduces it. Test and test fixture sources opt in to `kotlinx.coroutines.ExperimentalCoroutinesApi`, because they use virtual-time APIs on purpose; production code still needs an explicit opt-in.

!!! note "Why a `core` module now"
    The project template's empty `shared` module was removed in the first iteration because nothing but the desktop app would use it (see [design decisions](../decisions/index.md)). That changed with the `taxilane` CLI, a second real target, and `core` was extracted in the `extract-core-module` change (`openspec/changes/archive/`).

## Layers

```
core/src/main/kotlin/dev/taxilane/
├── domain/           # models, ports, and use cases — no infrastructure dependencies
│   ├── model/        # ProjectConfig, Worktree, WorktreeStatus, RepositoryProvisioning, WorktreeEnvironment, providers' models, WorktreeError…
│   ├── executor/     # ShellCommandExecutor and ClipboardWriter ports + CommandResult
│   ├── io/           # ports: FileManager, ProjectRepository, preferences, RepositoryProvisioningSource,
│   │                 #   EnvironmentStateStore, PortProbe, AndroidSdk, AppleSimulators, KmpTestWiring,
│   │                 #   HerdrClient, HerdrConfigSource, OrcaClient, OrcaWorkspaceStore, HerdrAppClient, GitHubClient,
│   │                 #   GradleDaemonSource, DerivedDataSource
│   └── usecase/      # worktrees (create, list, provision, remove, repair, clean up, status, overview),
│                     #   environment and ports, providers (Gradle, emulator, simulator, Xcode), Herdr, Orca
├── engine/           # TaxilaneEngine: the one wiring of the use cases, shared by the app and the CLI
└── infrastructure/   # concrete implementations of the domain ports, and hostEnginePorts
core/build/generated/buildInfo/  # BuildInfo.VERSION, shared by the app and the CLI

desktopApp/src/main/kotlin/dev/taxilane/
├── infrastructure/   # AwtClipboardWriter
├── ui/               # Compose screens, ViewModels, and navigation
├── AppContainer.kt   # builds the engine for the UI and holds the UI's states, no DI framework
└── main.kt           # entry point: runs the CLI with arguments, opens the window without

cli/src/main/kotlin/dev/taxilane/cli/
├── CliCommand.kt     # the sealed CliCommand
├── CliArguments.kt   # parseArguments: dispatches each command to its parser (*Arguments.kt, *Command.kt)
├── TaxilaneCli.kt      # runs each command on top of the engine's use cases
└── Main.kt           # standalone entry point (runTaxilane)
```

### One composition graph

`TaxilaneEngine` (`core`, package `engine`) is the only place where use cases are wired to each other. It receives `EnginePorts`, a data class with every port the shared use cases need and no defaults, so a forgotten port is a compile error rather than a silently disabled feature, and `EngineOptions` (clock, pauses, the optional `WorktreeEnvironmentCache`, and where to report a diagnostic: the desktop app's log or the command line's standard error). It exposes the machine-wide use cases already wired (environment resolution, resource pools, devices, simulators, emulators, the headless app, the desktop turn, physical devices, Gradle, Maven, Compose, DerivedData, multirepos, agent detection) and, through `project(config)`, a `ProjectEngine` with the use cases that take a `ProjectConfig` (list, create, provision, remove, clean up, branches); the ones that ask for a repository approval take it per call.

`hostEnginePorts` (`infrastructure`) chooses the real implementation of every port for a host environment, once for both surfaces. The two choices that differ between them are its parameters: the desktop app shares emulator-state reads between its panels (`SharedDeviceStatesAndroidSdk`) and the command line doesn't, and each tells physical devices which folder to locate the Android SDK from (the CLI's working directory, the app's home). The app also passes a `WorktreeEnvironmentCache`, which the CLI, one command per process, doesn't need. Tests build the engine from `fakeEnginePorts(...)` and `fakeEngineOptions(...)` in `core`'s test fixtures.

The domain is defined in terms of **ports** (interfaces) and doesn't know about `ProcessBuilder` or `java.nio.file` directly; that lets each port be swapped for a test double (`FakeShellCommandExecutor`, `FakeFileManager`) in use case tests, without touching disk or launching real processes.

## Rules checked by the build

The tests in `core/src/test/kotlin/dev/taxilane/architecture/` read the sources of the three modules on every test run and fail, naming file and line, when one of these rules is broken:

| Package of `core` | May import from the project |
|---|---|
| `domain.model` | nothing |
| `domain.executor` | nothing |
| `domain.io` | `domain.model`, `domain.executor` |
| `domain.usecase` | `domain.model`, `domain.executor`, `domain.io` |
| `infrastructure` | `domain.model`, `domain.executor`, `domain.io` |
| `engine` | `domain.model`, `domain.executor`, `domain.io`, `domain.usecase` |

- **The domain doesn't touch the system**: no `java.io.File`, `java.nio.file`, `kotlin.io.path`, `System.getProperty`, `ProcessBuilder` or `Runtime` in `domain/`.
- **Composition roots**: in the desktop app, only `main.kt` and `AppContainer.kt` use infrastructure, and `runTaxilane` is the only thing it uses from the CLI; in the CLI, only `Main.kt` and `TaxilaneCli.kt` use infrastructure.
- **No comments** in any Kotlin source or Gradle script.
- **No invisible characters**: no literal invisible character (bidirectional controls such as U+202E, zero-width characters, the byte order mark, variation selectors, blank letters such as U+3164, line separators) in any Kotlin source or Gradle script; tests that need one write it as an escape (`\u202E`), so a diff shows what the code says. Only `PrintableText.kt` decides which characters are invisible.
- **Multirepo names and paths are shown escaped**: in the CLI and the desktop app, no text includes the name, folder, declaration path or worktrees root of a `multirepo` without `shownName` or `printable`.
- **Declared commands are shown escaped**: in the CLI and the desktop app, no text that shows what a repository declares includes its post-creation or pool commands without `ShellQuoting.shownCommand`.
- **Commands as argv**: no `Runtime.exec`, and no shell interpreter named as a command.
- **File length**: no production file over 400 lines, except the files directly in a folder exempt as a whole because it only holds data that grows with every feature (the desktop app's translation tables in `ui/i18n`).
- **Worktree models name no runner or platform**: `Worktree`, `WorktreeRemoval`, `ProvisionedFiles` and `CleanupReport` have no property that names a runner, a provider or the platform behind one, in its name or its type. The words come from the domain's own runner, provider and stack enums, so a new runner is checked without touching the rule.
- **Runners are built in the engine**: a class that implements the `AgentRunner` port is constructed only in `core`'s `engine` package. Outside `core`, no code builds a runner's agent launcher or one of its open use cases either: it opens through a runner of `AgentRunnerFactory`, so an option added there reaches the command line and the app. The rule has no exception list.
- **The agent detector is built in the engine**: `DetectRunningAgentsUseCase` is constructed only in `core`'s `engine` package, so every command and the app know the same runners. The rule has no exception list.
- **Use case constructors have no defaults**: a forgotten dependency is a compile error, not a feature that is silently off.
- **The engine is assembled without defaults**: the same for `TaxilaneEngine`, `EnginePorts`, `EngineOptions`, `OrcaDeviceLookups` (the devices to show in Orca) and every agent launcher and runner, so a composition can't forget a port, where diagnostics go, a device or whether a runner takes the focus. The few defaults that are the right value everywhere (the clock, the pauses, polling intervals, path comparisons) are listed with their count in `ENGINE_DEFAULT_EXCEPTIONS`.
- **Use cases throw only typed errors**: a `throw` that constructs an exception constructs a member of a sealed error hierarchy of `core`, and no use case calls `error`, `check` or `require`.
- **Use cases don't discard failures**: no use case calls `runSuspendCatching` as a statement whose result nobody reads. The best-effort steps that already did are listed with their count in `DISCARDED_FAILURE_EXCEPTIONS`.
- **Code text is in English**: no Spanish text in the string literals of production code and test fixtures, outside the translation tables.
- **The old file manager fake only loses users**: the number of tests that use `FakeFileManager` has a cap that only goes down; new tests use `InMemoryFileManager`.
- **Atomic moves only in the shared helper**: no production code uses `ATOMIC_MOVE` outside `AtomicWrite.kt`, so every atomic write cleans up its temporary file after a failure in the same way. The rule has no exception list.
- **Herdr's config path in one place**: only `HerdrConfigFile.kt` builds the path of Herdr's `config.toml` or names `HERDR_CONFIG_PATH`; everything else takes it from the `HerdrConfigSource` port. The rule has no exception list.
- **No system clock in the command line**: no production code of `cli` uses `currentTimeMillis`, so elapsed time is measured with a `TimeSource`, which doesn't change when the system clock is set back. The rule has no exception list.
- **The system as a parameter**: the desktop app's production code reads `isMacOs` only as a parameter default or an argument; a function that depends on the system takes it as a parameter defaulting to `isMacOs`, so the tests cover every system's path and the coverage report is the same on macOS and on Linux. The exceptions are composables, which coverage doesn't count, listed with their count of lines in `SYSTEM_BRANCH_EXCEPTIONS`.
- **Pages tests read run the suite**: the documentation files named in tests that read the repository (from the working directory or its parent) are the ones `.github/tests/docs-only.sh` lists as running the test suite, and inputs of their module's `test` task, so a pull request that only edits one of them can't skip the test that checks it or get its cached result. Those tests name each page with its whole path.
- **Files tests read are inputs of their task**: every file of the repository that a test names and opens through a relative path is declared inside the Gradle task that runs the test, with its whole path from the repository's root, so editing it runs the test again instead of reusing a cached result. The rule doesn't see folders that are listed, templates or paths that come from a variable or a helper: declare those by hand. The rule has no exception list.

Some existing code doesn't follow the rules about the system, shells, length, worktree models, use case and engine defaults, typed throws and discarded failures yet. Each case is on an exception list in `ArchitectureExceptions.kt`, which must match the code exactly: a new case fails, and so does an entry that no longer matches anything, so the lists can only shrink.
A file over the length limit is capped at its length, and its cap is never raised: a change that needs room in it moves code to new files first.
A capped file that ends up more than 10 lines under its cap fails until the cap is lowered to its length, so the caps follow the files down.
On a pull request, a check compares the caps with those in the merge-base of the change and its base branch, and fails when one was raised or added.
What the base branch tightens afterwards doesn't count until the change merges it; from then on, keeping the old value fails.
The same check fails when a use case's or an engine class's count of defaulted parameters, a file's count of discarded failures or the old fake's cap of users grows.
An exempt folder fails once none of its files is over the limit.

## Static analysis

detekt analyses every module with type resolution in the `Static analysis` job of the Tests workflow, on Linux, with the configuration in `config/detekt/detekt.yml`.
The findings that existed when it was adopted are in one baseline per module and source set (`<module>/detekt-baseline-<sourceSet>.xml`).
A new finding fails the build, and so does a baseline entry that no finding matches any more, so the baselines describe the current code exactly.
On a pull request, the same check as the caps fails when a baseline gained an entry: baselines can only shrink.
Formatting isn't checked.

## Fakes checked against the real adapters

A fake that the domain's tests lean on runs the same contract battery as the adapter it stands for, in `core/src/test/kotlin/dev/taxilane/contract/`.
`InMemoryFileManager` and `NioFileManager` on a temporary folder pass the same file manager scenarios, and `FakeGitRepositories` and real git in a temporary repository give the same answers to the git commands the fake models.
The fake keeps one tree of folders, files and links, so a test can't build a state the disk could never have, and the git fake fails on a command it doesn't model instead of answering success.

See the detail of each layer:

- [Domain layer](domain.md)
- [Infrastructure layer](infrastructure.md)
- [UI layer](ui.md)
- [Command-line tool](cli.md)
