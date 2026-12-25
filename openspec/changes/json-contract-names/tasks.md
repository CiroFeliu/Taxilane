## 1. Barriers, seen failing first

- [ ] 1.1 Add `JsonContractTest` with the multirepo and worktrees families; verified by seeing it report `repos[].project` and `unavailable` before the fix, plus the two published clashes.
- [ ] 1.2 Add the test of the labels of every `MergeForecast.Unknown`, and change the JSON tests of `overlap` and `multirepo list` to the new shapes; verified by seeing them fail.

## 2. Shapes

- [ ] 2.1 Rename `repos[].project` to `projectId` and `unavailable` to `unavailableMultirepos` in `multirepo list --json`; verified by `MultirepoCommandsTest` and `JsonContractTest`.
- [ ] 2.2 Print a label in `reason` and add `detail` in the pairs of `overlap --json`, with the text output unchanged; verified by `OverlapCommandTest`.

## 3. Docs

- [ ] 3.1 Update both sections of `docs/guide/cli.md` and `docs/guide/cli.es.md`, and the row of `multirepo list` in the JSON reference; verified by the test that reads both guides.

## 4. Validation

- [ ] 4.1 Run `./gradlew test koverVerify detekt detektBaselineCheck`, the CLI's end-to-end tests and the ratchet against `origin/develop`.
- [ ] 4.2 Run both commands with `--json` from this branch and check their output.
