# Design

## Context

`Quality` runs `./gradlew koverXmlReport sonar` on `macos-latest` on every push to `develop`, alongside the macOS job of `Tests`, which runs the same suite and waits about five minutes for a macOS runner.
Moving the analysis to `ubuntu-latest` is only acceptable if the coverage it sends is the coverage Kover's rules measure on macOS.

## Goals / Non-Goals

**Goals:**

- The analysis no longer takes a macOS runner.
- The coverage on the dashboard stays the coverage the rules measure, with no floor lowered and nothing excluded.

**Non-Goals:**

- Reusing the Kover reports of the `Tests` macOS job through an artifact and `workflow_run`: it needs changes to `test-suite.yml`, which other open changes touch.
- Changing `Tests`, `test-suite.yml`, the build scripts or production code.

## Decisions

### Run the analysis on `ubuntu-latest`, under `xvfb-run`

The job's runner becomes `ubuntu-latest` and its command `xvfb-run -a ./gradlew koverXmlReport sonar koverVerify --continue`.
Without a display, AWT's `Desktop` is unsupported and the desktop app's end-to-end tests can't reach `AwtAppDesktop` or render the menu bar, so Linux misses 6 more lines than macOS and fails nothing else; with `xvfb-run` the JVM gets a display and reaches the same code as on macOS, except the handlers only macOS has.
`ubuntu-latest` ships `xvfb-run` and GTK, so the job needs no extra install step.

Alternative discarded: plain `ubuntu-latest` without a display. It meets the floors after #406, but loses `AwtAppDesktop`'s forwarding lines and a branch of `systemDesktop` on the dashboard for no gain.

### First the desktop app's macOS-only paths take the system as a parameter

The first comparison (`bf216bd9`, before #406) showed `desktopApp` losing 50 lines and 36 branches on Linux and failing `koverVerify` there (96.75% of lines against 97%, 94.76% of branches against 95%), in `AppMenuBar.kt`, `MacAppMenu.kt`, `AppDesktop.kt` and `AppContainer.kt`.
The maintainer chose to fix that in its own change, `fix/desktop-os-paths-coverage` (#406), instead of lowering a floor or accepting a lower figure on the dashboard; this change waited for it.

### Check the coverage rules on Linux after the upload

The parity measured below is a one-time check, so the job also runs `koverVerify` on its own reports.
`sonar` depends on `koverXmlReport`, not on `koverVerify`, and `--continue` lets it run when a rule fails, so the figures are still published and the run then fails.
A red `Quality` run blocks nothing (`docs/process/quality-dashboard.md`), so this is a signal on `develop`, not a gate; it is the barrier for a new macOS-only path that doesn't take the system as a parameter, the problem #406 fixed.
Found by the code review.

## Coverage comparison

Same commit (`329d36f0`, `develop` after #406), `./gradlew clean koverXmlReport koverVerify`, on macOS (local, arm64) and on Linux (container `eclipse-temurin:21-jdk`, arm64, non-root, under `xvfb-run -a`, with the X11, GL, EGL and GTK libraries an `ubuntu-latest` runner has), comparing every line of the XML reports.

| Module | Lines missed/covered macOS | Linux | Branches missed/covered macOS | Linux |
|---|---|---|---|---|
| `core` | 0 / 13628 | 0 / 13628 | 19 / 10209 | 19 / 10209 |
| `cli` | 0 / 5412 | 0 / 5412 | 0 / 4049 | 0 / 4049 |
| `desktopApp` | 399 / 13484 | 403 / 13480 | 382 / 7952 | 381 / 7953 |

`core` and `cli` are identical line by line, and `koverVerify` passes on both systems.
`desktopApp` differs in five lines:

- `ui/shell/AppDesktop.kt` lines 22–25: `AwtAppDesktop` forwarding the About, Preferences and Quit handlers and the app event listener to AWT's `Desktop`, which only macOS supports. They hold no logic.
- `AppContainer.kt` line 508 (`listDaemons`): covered on both, with one branch more on Linux. #406 measured it as timing-dependent (how long the real Gradle daemon listing takes in the end-to-end test), not a choice by system.

## Risks / Trade-offs

- The comparison ran in an arm64 container, not on an x86_64 `ubuntu-latest` runner; `Quality` only runs on `develop` with `SONAR_TOKEN`, so the first analysis after merge is the real check. Mitigation: compare the dashboard's `desktopApp` coverage with the previous analysis, which ran on macOS.
- If `ubuntu-latest` ever drops `xvfb-run` the job fails at its first command. If it keeps `xvfb-run` but loses the GTK or X11 libraries AWT's `Desktop` needs, the display-only tests are skipped and `desktopApp` loses a few lines on the dashboard without failing, unless that takes it below its rules; the post-merge comparison is what catches a small drop.
- No pull request check runs the display-only desktop tests on Linux: the `Tests` Linux job runs without a display, so they skip there. A change that breaks them only on Linux shows up as a red `Quality` run on `develop`, and that analysis isn't published. Running the `Tests` Linux job under `xvfb-run` would close the gap, but it needs `test-suite.yml`, which this change doesn't touch; it is a follow-up. Found by the code review.
- The four `AwtAppDesktop` lines count as uncovered on the dashboard (about 0.03% of `desktopApp`); the rules, checked on macOS by `Tests`, still cover them.
