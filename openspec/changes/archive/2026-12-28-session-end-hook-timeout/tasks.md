# Tasks

## 1. Time limit of the SessionEnd hook

- [x] 1.1 Write the regression tests in `ClaudeCodeHooksTest` first and see them fail: the installed `SessionEnd` hook has `"timeout": 10`, and the `SessionEnd` hook in `DESIRED` has a time limit above 1.5 and up to 60 seconds.
- [x] 1.2 Add tests, failing first, for an installation without the time limit (outdated naming `SessionEnd`, updated in place, other events untouched), a shorter one (replaced), a longer one (installed, nothing written), a longer one on a ShogunAi hook (kept when rewritten), a non-numeric one (replaced) and a time limit on another hook (ignored).
- [x] 1.3 Give `DesiredHook` an optional time limit, set it for `SessionEnd`, compare it as a minimum and write it in `ClaudeCodeHooks`; verified by the tests of 1.1 and 1.2 passing.
- [x] 1.4 Adjust the tests of `core`, `cli` and `desktopApp` that build an earlier installation by hand, if any now reads as outdated; verified by `./gradlew test`.
- [x] 1.5 Add the time limit in place when it is all a hook lacks, keeping its other fields; verified by `adding the time limit keeps the hook's other fields and its neighbours`.
- [x] 1.6 Make `taxilane guide status` look at the `SessionStart` event alone; verified by `status warns too when the hooks are outdated on another event`, seen failing first.

## 2. Documentation

- [x] 2.1 Say in `docs/agents.md` and `docs/guide/cli.md`, and in their Spanish translations, that the `SessionEnd` hook is installed with a time limit of 10 seconds and why; verified by `mkdocs build --strict`.

## 3. Validation

- [x] 3.1 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`; all pass.

## Workflow follow-up

- Review the change with `code-review`, archive it and open the pull request to `develop` with `Closes #556`.
