# Tasks

## 1. Show the held device in a group

- [ ] 1.1 Add a test to `AgentRunnerFactoryTest` that opens a group whose member holds a phone through the factory's Orca runner, the path both surfaces use, and see it fail because nothing is attached
- [ ] 1.2 Add `heldPhysicalDevice` to `OpenGroupInOrcaUseCase` and pass it, by name, from `OrcaAgentRunner` to each member; the test of 1.1 passes
- [ ] 1.3 Cover in `OpenGroupInOrcaUseCaseTest` that only the holder's worktree shows the phone, that it replaces the running emulator, and that neither is shown with the simulator booted; the tests pass
- [ ] 1.4 Update `OpenGroupInOrcaUseCase` in `docs/architecture/domain.md` and its Spanish translation; `mkdocs build --strict` passes

## 2. Barrier

- [ ] 2.1 Remove the entries of `OpenGroupInOrcaUseCase` and `OpenWorktreeInOrcaUseCase` from `USE_CASE_DEFAULT_EXCEPTIONS`, and see `RepositoryArchitectureTest` fail naming their defaults
- [ ] 2.2 Remove every constructor default of both use cases and pass the values from their tests; `RepositoryArchitectureTest` and `core`'s tests pass

## 3. Report it in the group's JSON

- [ ] 3.1 Add a test to `MultirepoCommandsTest` that opens a group with `--orca --json` and expects the holder's serial in `physicalDevice` and `null` for the other member, and see it fail
- [ ] 3.2 Add `physicalDevice` to `groupOpenJson` for Orca, and cover a failed member in `CommandJsonTest`; the tests pass
- [ ] 3.3 Document the field in the `open` row of `docs/guide/cli.md` and its Spanish translation, also for one worktree, where it is missing; `mkdocs build --strict` passes

## 4. Verification

- [ ] 4.1 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass

## Workflow follow-up

- `code-review high` on the uncommitted change, fixing what holds up.
- Archive, checking whether the roadmap needs an update.
- Implementation commit and push, update with `develop`, and pull request to `develop` with `Closes #543`.
- Manual check by the maintainer in the real Orca: with a phone held by one member, open the group from the app and from the command line, and see the phone in that member's emulator view with the agent's terminal in front.
