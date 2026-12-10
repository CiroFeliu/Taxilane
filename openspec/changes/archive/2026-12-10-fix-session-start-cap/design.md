# Design

## Context

`WorkflowRules.sessionStartLines` prints the precedence line, then every applicable rule with `inSessionStart` (its `sessionStartText` when it has one), then the guide pointer. The device and dependency rules have no short text, so each is a long line of its own. `taxilane guide resources` prints the same rules in full from `rulesFor`.

## Goals / Non-Goals

**Goals:**
- At most twelve lines in any context; eleven with every provider, the `android` CLI and custom pools.
- The device and dependency lines name only what applies to the repository's providers.
- The guide keeps every rule unchanged.

**Non-Goals:**
- Moving the cleanup or messaging rules out of the session start: they prevent mistakes on the first action (rejected in the issue).
- Shortening the custom pools, desktop app or build turn lines: they are already one short line each.

## Decisions

- **Two digest lines built from the context, not two new catalog rules.** `SessionStartDigest.kt` builds the devices line and the dependencies line as `WorkflowRule`s (`resources.devices`, `resources.dependencies`) that only `sessionStartRules` returns, placed where the resource rules start. The emulator, `android` CLI, simulator, Flutter, node and python rules lose `inSessionStart` and stay in the catalog for the guide. Alternative discarded: adding the digests to `WorkflowRules.all` with a flag to hide them from the guide, which would add a second visibility flag to every rule and to the "every rule appears where its condition holds" check.
- **Flutter is split between the two lines.** `flutter pub get` after `pubspec.yaml` or `pubspec.lock` change is a dependency step, so it goes in the dependencies line; passing the device with `-d` and never using `flutter emulators --launch` go in the devices line. Deviation from the issue, which put all of Flutter in the devices line: `pub get` there would mix dependencies into a device rule.
- **`--no-metrics` stays in the session start.** The agent needs it on its first `android` command, so the devices line names it, as a part of its own, while metrics are off.
- **The devices line names the variables to pass (found by the code review).** `--device "$ANDROID_SERIAL"` to `android`, `-destination "id=$IOS_SIMULATOR_UDID"` to xcodebuild, and `-d` with the declared devices' variables to `flutter`, plus not passing `-s`, `-e` or `-d` to `adb`: without them an agent picks a device from a list that shows other worktrees' devices too, the collision the long rules prevented.
- **The digests go before the first rule of the resources topic or a later one**, so they stay before the cleanup rule even in a context with no other resource rule.
- **Node and python share their clauses with the guide.** `nodeInstallClause` and `pythonSyncClause` are extracted from the rule texts, so the manager or tool named in the session start and in the guide can't drift.

## Risks / Trade-offs

- An agent that needs the serial's variable name, the physical device rule or the list of `android` subcommands reads `taxilane guide resources`, one command more. The devices line points to it, as the desktop app line already does.
- The devices line with every provider is about 600 characters, shorter than the emulator and simulator lines it replaces together (about 980).
- The cap covers the workflow rules block. The hook also prints the environment line and, when they apply, the approval, shared-variable, multirepo and legacy lines; those are outside this cap.
