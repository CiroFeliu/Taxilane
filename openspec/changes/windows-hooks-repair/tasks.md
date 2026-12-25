# Tasks

## 1. State of the command

- [ ] 1.1 Tell an incomplete command apart from one whose app is gone, tests first
- [ ] 1.2 Say so in `taxilane doctor`, the installation check window and Preferences, in English and Spanish, text tests first

## 2. Notice

- [ ] 2.1 Suggest the repair with no agents, with an agent whose state is known, with the installation notice dismissed and with outdated hooks, tests seen failing first
- [ ] 2.2 Give it its own text and a dismissal that ends when the command works again

## 3. Smoke test

- [ ] 3.1 Report whether the repair was suggested, tests first
- [ ] 3.2 Recreate the files of 1.4.1 on Windows, start the app, expect the suggestion, repair and run the hooks

## 4. Docs and integration

- [ ] 4.1 Update the architecture, release process and guide pages in both languages
- [ ] 4.2 Run `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop`
- [ ] 4.3 Run `Release candidate` on the branch and verify every job passes
