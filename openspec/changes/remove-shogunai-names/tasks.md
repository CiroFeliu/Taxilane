# Tasks

Not before 2027-01-11 (design, decision 1). Groups 2, 3 and 4 are one pull request each, in this order.

## 1. Before starting

- [ ] 1.1 Merge `origin/develop`, repeat the inventory (`grep -rniE 'shogun|LegacyNames'` over the modules, `.github/`, `docs/` and `openspec/specs/`) and update design.md and the deltas with anything new; `openspec validate remove-shogunai-names --strict` passes
- [ ] 1.2 Check the state of #351, #380, #468 and the Scoop fix (`fix/scoop-shogunai-uninstall`) and write the last migrating release's number in design.md; the states and the number are in the handoff section

## 2. Pull request 1: readers

- [ ] 2.1 Turn the tests of the old state files into tests that they are ignored and left on disk (`NioEnvironmentStateStoreTest`, `NioProvisioningRecordStoreTest`, `FileAgentSessionStoreTest`), see them fail, and remove the readers; the three pass
- [ ] 2.2 Do the same for `.shogunai.json` and `.shogunai-multirepo.json` (`RepositoryProvisioningFiles`, `JsonMultirepoSource`), removing `readsLegacyName` from both ports and their fakes; their tests and the contract batteries pass
- [ ] 2.3 Remove the old script names from `FileKmpTestWiring`, `GradleHeadlessAppLauncher` and `MacAppWindowService`; their tests show that only Taxilane's scripts are written, detected and deleted
- [ ] 2.4 Remove the old prefixes from `IosSimulator`, `OrcaWorktreeSync`, `TourLocation`, `AgentInstructionsBlock` and the reserved variables; tests show that `ShogunAi · x` isn't an own simulator, a `ShogunAi: ` comment isn't overwritten and `SHOGUNAI_X` is accepted in `env`
- [ ] 2.5 Make `ReleaseNotes` strip any comment inside Taxilane's block and stop reading ShogunAi's; a test with a real 1.x body (nested markers) shows no marker
- [ ] 2.6 Delete the constants of `LegacyNames` nobody uses any more; `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet against `origin/develop` pass, and the diff doesn't include `TaxilaneCli.kt` or `AppContainer.kt`

## 3. Pull request 2: command and packages

- [ ] 3.1 Remove the transition command from `CommandLineTool`: migrating an old launcher deletes it instead of replacing it, on every system; `CommandLineToolTest` covers macOS, Linux and Windows
- [ ] 3.2 Delete `cli/src/launchers`, its copy into the zip and into the app's resources, the execute-bit rule for `shogun`, `TAXILANE_INVOKED_AS` and `TransitionEndToEndTest`; `./gradlew :cli:installDist :cli:e2eTest` passes and the distribution's `bin` has only `taxilane` scripts
- [ ] 3.3 Remove `shogun` from `.github/homebrew/taxilane.rb` and `.github/scoop/taxilane.json`; both render scripts produce a valid cask and valid JSON without the name
- [ ] 3.4 Make the smoke tests check that no `shogun` command is installed instead of running it; the `Release candidate` workflow, run by hand on the branch, passes its Homebrew and Scoop jobs
- [ ] 3.5 Stop generating and committing `bucket/shogunai.json` in `release.yml`, delete `render-legacy-manifest.sh` and its cases in the Scoop manifest test, keeping `cask_renames.json` and the note markers; `actionlint` passes and the job's script, run against a local copy of the bucket, changes only `taxilane.json`
- [ ] 3.6 Update `docs/architecture/notifications.md` and the packaging parts of `docs/process/release.md`, with their Spanish pages; `mkdocs build --strict` passes
- [ ] 3.7 `./gradlew test koverVerify detekt detektBaselineCheck` and the ratchet pass, and the diff doesn't include `TaxilaneCli.kt` or `AppContainer.kt`

## 4. Pull request 3: migration

- [ ] 4.1 Remove `migrate`, `LegacyCli` and `LegacyText` from the CLI (parser, JSON commands, help, dispatcher, `Main`); tests show that `taxilane migrate` is an unknown command and that a repository with `.shogunai.json` prints no notice
- [ ] 4.2 Remove the folder move and the leftovers from the desktop app: `Startup`, `main.kt`, `AppContainer`, `AppShell`, the notice and its state, and the `LegacyMigrationStrings` tables; the app opens headless with an empty home that has a `.shogunai` folder and leaves that folder untouched
- [ ] 4.3 Delete from `core` the leftovers model and engine, the detect, migrate and folder use cases, `UserFolderStore`, `NioTrash`, `LauncherFiles.makeExecutable`, `AppPackage.resources` and the old launcher and plugin parts of `CommandLineTool` and `HerdrPluginHealth`, with their tests and fakes; every module compiles without warnings
- [ ] 4.4 Remove the old hook prefix from `ClaudeCodeHooks` and `MachineUninstall`; tests show that `shogun hook` entries are kept by `install` and `uninstall`
- [ ] 4.5 Remove the old install channels and their commands; `DetectInstallChannelUseCaseTest` and `UpdateTest` cover every channel left
- [ ] 4.6 Delete `LegacyNames` (or leave the device variables, if #351 isn't merged) and add the architecture rule of decision 5, seen failing first with a planted name; it passes on the clean tree
- [ ] 4.7 Lower the length cap of `AppContainer.kt` and any other the tests name, and the old file manager fake's cap; the architecture tests and the ratchet pass
- [ ] 4.8 Rewrite "Moving from ShogunAi" in the installation guide with decision 2 (table, recovery steps, warning about `migrate` with both folders, last migrating release), remove `migrate` from the CLI guide, the 1.0.0 runbook from the release guide and "ShogunAi is now Taxilane" from the index and READMEs, in both languages; `mkdocs build --strict` passes and no page links to `#migrate`
- [ ] 4.9 Rehearse the archive on a scratch copy; it deletes `openspec/specs/legacy-name-migration/` and `openspec validate --specs --strict` passes there
- [ ] 4.10 `./gradlew test koverVerify detekt detektBaselineCheck` passes, and `grep -rni shogun` over production sources, build scripts and package templates finds nothing

## Workflow follow-up

- Each pull request: `code-review high` on the uncommitted change, then the commit, the push, the update with `develop` and the pull request to `develop`. The first two are opened without archiving (design, decision 3).
- Before the third is opened: archive the change and update both roadmaps. Remove the bullets this change completes, and leave the clean-up of the tap, the bucket and the workflow with its date, 2027-04-10.
- Release notes of that version, in both languages: start with what stops working and link the recovery steps.
- Before publishing: check that the bucket's pinned `shogunai.json` has no `pre_uninstall` (design, decision 4).
