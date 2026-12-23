# Tasks

## 1. Paths in free text

- [ ] 1.1 Add regression tests for the spec's scenarios to `RedactorTest` (macOS, Linux, Windows, network shares, quotes, brackets, two paths, doubtful end, known folders); run them and see them fail
- [ ] 1.2 Add the path finder next to `Redactor` and use it; the tests of 1.1 pass
- [ ] 1.3 Give the desktop app's redactor the saved projects' folders, built outside `AppContainer.kt`, with its test

## 2. Report

- [ ] 2.1 Add a test for an installation line whose path has spaces and keeps its events, and see it fail
- [ ] 2.2 Collect the paths of every kind of finding and pass them to the redaction, removing the Herdr plugin's special case; the tests pass

## 3. Docs

- [ ] 3.1 Say in `docs/guide/desktop-app.md` and `.es.md` that a path is hidden whole and may take neighbouring words with it
- [ ] 3.2 Remove from both roadmaps the point this change completes and the point of #443, completed by #448

## 4. Verification

- [ ] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck`, the ratchet against `origin/develop` and `mkdocs build --strict` pass
