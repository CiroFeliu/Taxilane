# Tasks

## 1. Show the held device in a group

- [x] 1.1 Add a test to `AgentRunnerFactoryTest` that opens a group whose member holds a phone through the factory's Orca runner, the path both surfaces use, and see it fail because nothing is attached
- [x] 1.2 Group the three lookups in `OrcaDeviceLookups`, built by `AgentRunnerFactory` and taken whole by `OrcaAgentRunner` and both use cases, and remove the two entries this empties from the detekt baseline; the test of 1.1 passes
- [x] 1.3 Cover in `OpenGroupInOrcaUseCaseTest` that only the holder's worktree shows the phone, that it replaces the running emulator, and that neither is shown with the simulator booted; the tests pass
- [x] 1.4 Update `OpenGroupInOrcaUseCase` in `docs/architecture/domain.md` and its Spanish translation; `mkdocs build --strict` passes

## 2. Barrier

- [x] 2.1 Remove the entries of `OpenGroupInOrcaUseCase` and `OpenWorktreeInOrcaUseCase` from `USE_CASE_DEFAULT_EXCEPTIONS`, and see `RepositoryArchitectureTest` fail naming their defaults
- [x] 2.2 Remove every constructor default of both use cases and pass the values from their tests; `RepositoryArchitectureTest` and `core`'s tests pass
- [x] 2.3 Check `OrcaDeviceLookups` by name in the rule for the engine's classes, and see it fail with a default added to it; update the rule in `docs/architecture/overview.md` and its Spanish translation

## 3. Report it in the group's JSON

- [x] 3.1 Add a test to `MultirepoCommandsTest` that opens a group with `--orca --json` and expects the holder's serial in `physicalDevice` and `null` for the other member, and see it fail
- [x] 3.2 Add `physicalDevice` to `groupOpenJson` for Orca, and cover a failed member in `CommandJsonTest`; the tests pass
- [x] 3.3 Document the field in the `open` row of `docs/guide/cli.md` and its Spanish translation, also for one worktree, where it is missing; `mkdocs build --strict` passes

## 4. Verification

- [x] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive, checking whether the roadmap needs an update.
- Implementation commit and push, update with `develop`, and pull request to `develop` with `Closes #543`.
- Manual check by the maintainer in the real Orca: with a phone held by one member, open the group from the app and from the command line, and see the phone in that member's emulator view with the agent's terminal in front.
