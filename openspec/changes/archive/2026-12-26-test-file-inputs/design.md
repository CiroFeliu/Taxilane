# Design

## Context

See `proposal.md` for the bug. `DocumentationScope` already requires that the documentation pages tests read are inputs of their module, but it ignores every other file, and it accepts a literal anywhere in the build script. The second point matters here: `desktopApp/build.gradle.kts` names `icons/icon.png` as the Linux package's icon, which isn't an input of `test`.

Files outside the source sets that tests read today:

| Task | Files | Declared |
|---|---|---|
| `core:test` | Sources, build scripts, detekt baselines, `docs-only.sh` | Yes |
| `cli:test` | `docs/guide/cli.md`, `docs/guide/cli.es.md` | Yes |
| `cli:test` | `integrations/herdr/herdr-plugin.toml` | No |
| `cli:e2eTest` | The installation and `FakeRunnerLauncher.cs` | Yes |
| `desktopApp:test` | `desktopApp/icons/icon.png`, `desktopApp/icons/icon.ico` | No |

## Goals / Non-Goals

**Goals:** a missing input fails the build when the test that needs it is written.

**Non-Goals:** following values through variables, helpers or other files.

## Decisions

### Each task declares the files its tests read

The manifest joins the guides in `cli`, and `desktopApp` declares its two icons. They are declared from the root project, with relative path sensitivity, so checkouts in different folders share the cache.

Discarded: declaring the whole repository as an input of every test task. Nothing could be missed, but any edit to the docs or the roadmap would rerun every suite and defeat the cache.

### The rule resolves the literals of the tests that open relative paths

`TestInputs` takes each test source that opens a relative path, resolves its string literals and its calls in pieces (`Path.of("..", "a", "b")`) against the module's folder, and keeps the ones that are files. Literals are also resolved against the repository's root when the source reaches it (`".."`, the parent of the working directory, `user.dir`). Without that condition, `NioFileManagerTest` would fail for naming a temporary file `gradle.properties`.

Each file has to match a file, a folder that holds it or an `include` pattern inside the block of the task named like the source set, written from the repository's root. A pattern anywhere else doesn't count, because `files(...)` doesn't expand it. Looking only inside that block is what tells an input from the package's icon.

### Shared fixtures leave the file to the test

`testFixtures` has no test task: its code runs in the tasks of the modules that use it, which the rule can't tell from the source. A fixture that names a repository file fails with a message that asks to open it in the test and pass it in. No fixture does it today.

### It lives beside the documentation rule

`DocumentationScope` keeps comparing the tests with `docs-only.sh`. A page missing from the inputs can fail both rules; both messages ask for the same fix.

Discarded: widening `DocumentationScope` to every file. Its job is the list in the script, and the manifest and the icons already run the suite in CI.

### The bug is reproduced by the rule

The rule is run before the build scripts change and has to report exactly the manifest and the two icons. The behaviour of Gradle itself is checked by hand, by breaking the manifest and an icon after a green run: a test of it would have to run Gradle inside Gradle.

## Risks / Trade-offs

- [Some reads aren't detected: folders that are listed or walked, templates, chained `resolve` calls with one piece each, the parent of the working directory taken in a later statement, and paths that come from a variable, a constant of another file or a helper] → Accepted. The rule covers the ways tests name files today.
- [In a source that opens a relative path, a sample name that matches a real file is reported as a read, since the rule doesn't follow which literal reaches which call] → Accepted. It fails instead of passing, no test does it today, and moving the sample to another file or renaming it is enough.
- [`files("integrations/…")` without `rootProject` satisfies the rule but points to a folder that doesn't exist, which Gradle ignores] → The rule can't see it; the manual check covers this change.
- [The rule finds the task's block by its opening line and its closing brace in the first column] → Another format makes the rule fail, not pass.
- [Editing the manifest, version bumps included, runs `cli`'s tests, and editing an icon runs the desktop app's] → Intended.
