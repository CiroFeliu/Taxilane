# Design

## Context

See proposal.md for the motivation. What shapes the approach:

- `LegacyNames` (in `core`'s domain model) holds almost every old name, so deleting it makes the compiler list what is left. Two places write the name directly: `AgentInstructionsBlock` (the `shogun:guide` block) and the packaging files. `LegacyAgentJson` is unrelated (it fills a missing Headroom setting) and stays.
- `taxilane migrate` doesn't cover everything the code reads. State files in a worktree's Git folder, simulators named `ShogunAi · …`, `shogun:guide` blocks and Orca comments starting with `ShogunAi: ` are only recognized when met.
- The release workflow writes `cask_renames.json` and `bucket/shogunai.json` on every release. Deleting either by hand is undone by the next release while the workflow still writes it.
- Many branches are open at once, and several touch `TaxilaneCli.kt` and `AppContainer.kt`. Both files have length caps, and `AppContainer.kt` is exactly at its cap (1015).

## Goals / Non-Goals

**Goals:**
- No ShogunAi name in production code, launchers or package templates, and a test that keeps it that way.
- Someone who never migrated loses no data and finds written instructions.
- Every pull request leaves `develop` releasable, and the busy files are open for as little time as possible.

**Non-Goals:**
- Planning issue #351. Only the order of both changes is set here.
- Editing the history: archived changes, `docs/decisions/` and past release notes keep the old name.
- Changing the `.msi` upgrade code, which is what makes it replace ShogunAi. It isn't a name.

## Decisions

### 1. Not before 2027-01-11, and enforced by not merging

The promise is "until January 10, 2027", that day included. No pull request of this change is merged before 2027-01-11, so no release cut earlier can contain it. A release branch cut before that date and published later still has the transition, which is harmless.

Alternative: merge earlier behind a date check. Rejected: the product would change behavior by itself on a date, which the rename's design already ruled out, and the dead code would need a second change.

### 2. No reader stays, not even to warn

The app doesn't look for `~/.shogunai` or `.shogunai.json` at all. This departs from decision 6c of the archived `rename-to-taxilane` design, which expected a leftover `.shogunai.json` to become an error. The roadmap, written later, says every reader goes. An error would keep the old names, their tests and an exception in the new architecture rule indefinitely, for people who have had the notice on every command since 1.0.0.

What each person finds after upgrading to the first release without the old names:

| Situation | What happens | What they do |
|---|---|---|
| Used a 1.x release and ran `taxilane migrate` | Nothing changes | Nothing |
| Used 1.x, but some repository still has only `.shogunai.json` | The repository looks unconfigured: no declared files, variables or providers | `git mv .shogunai.json .taxilane.json`, review and approve it again if asked |
| Used 1.x, but `shogun hook` entries remain in a repository | Claude Code reports that `shogun` isn't found; the hooks do nothing. `taxilane hooks install` adds the new ones next to them | Delete the old entries, run `taxilane hooks install --project` |
| Comes straight from ShogunAi 0.x | Taxilane starts empty and creates a new `~/.taxilane`. `~/.shogunai` is untouched | Recover it as described below |
| Still has the old Herdr plugin, init script or `ShogunAi.app` | They stay where they are. The plugin's commands fail, because they call `shogun` | Uninstall the plugin in Herdr, delete the init script and the app |
| Old worktrees never opened since ShogunAi | Their ports are reserved again, possibly with other numbers. Simulators named `ShogunAi · …` are no longer listed as Taxilane's | Delete those simulators in Xcode |
| Has a `shogun` link or script the desktop app created | On macOS and Linux the link points to nothing. On Windows the script keeps calling `taxilane` | Delete it |

Recovering from 0.x has a trap the guide must state. When both folders exist, the last migrating release treats `~/.shogunai` as stale and `taxilane migrate` **deletes** it. Someone who opened the new release first has both. So the documented order is:

1. Quit ShogunAi and Taxilane.
2. If `~/.taxilane` was just created and has nothing worth keeping, rename it to something else. Never run `migrate` with both folders in place.
3. Install the last migrating release from its GitHub page, open it once (it moves the folder) and run `taxilane migrate` in each repository.
4. Upgrade.

The guide also gives the short way for the data alone: with no `~/.taxilane`, rename `~/.shogunai` to `~/.taxilane`.

Alternatives: keep only the folder move (it is small, but keeps the lock check, its port, its errors and two startup paths), or keep `migrate` for one more release (contradicts the announced date).

### 3. Three pull requests, each one releasable

| | Pull request | Touches | If a release is cut right after it |
|---|---|---|---|
| 1 | **Readers**: state files, repository and multirepo configuration, init scripts, simulators, Orca comments, guide block, tour, note markers, reserved prefix | `core` only | Old files aren't read, and the app still warns about them and migrates them |
| 2 | **Command and packages**: `shogun` launchers, cask, Scoop template, workflow, smoke tests, transition part of `CommandLineTool` | `core`, `cli` launchers, packaging | `shogun` is gone; `migrate` still cleans hooks and links |
| 3 | **Migration**: `migrate`, notices, startup move, leftovers, old install channels, translations, `LegacyNames`, the architecture rule, archive | `core`, `cli`, `desktopApp` | Finished |

The order matters. Removing the migration first would leave readers nobody is warned about, and a `shogun` command telling people to run a command that no longer exists.

Only the third pull request touches the busy files, and only to delete: about 4 lines in `TaxilaneCli.kt`, and two blocks and three imports in `AppContainer.kt`. No reformatting or moves there. It is started from a fresh `develop`, once the second is merged, and merged the same day if possible. Whoever merges `develop` afterwards resolves by accepting the deletion.

`AppContainer.kt` ends more than 10 lines under its cap, so the rules force lowering it. A branch that adds lines to that file and merges `develop` later may have to move code out. That is announced in the pull request. `TaxilaneCli.kt` probably stays within the 10-line margin, so its cap isn't touched unless the test asks.

Known overlaps: #380 (Kotlin 2.5) edits `MigrateLegacyLeftoversUseCase` and its test, and #468 edits `CommandLineTool`. If either is still open on 2027-01-11, let it merge first. In a modify/delete conflict over a migration file, the deletion wins.

Alternatives: one pull request (a very large diff that holds the busy files during the whole review), or an epic branch (it would drift from `develop` for no gain, since every step is releasable).

The three share this OpenSpec change. It is archived in the third, so the first two are opened without archiving. That departs from the usual rule, and splitting it into three changes would triplicate the artifacts for one decision.

### 4. External repositories

Nothing external is edited by an agent. The maintainer does what the table says.

| What | When | Who |
|---|---|---|
| `scoop-taxilane`: `bucket/shogunai.json` stops being regenerated and stays at the last migrating release | From the first release that includes pull request 2, by itself | Workflow |
| `scoop-taxilane`: the pinned manifest has no `pre_uninstall` and its note asks to run `taxilane migrate` first | With the last migrating release. The fix is merged (#482). If that fix doesn't ship in time, the maintainer edits the manifest by hand | Workflow |
| `homebrew-taxilane`: `cask_renames.json` stays, and so do the ShogunAi note markers in release bodies | No change now | — |
| Remove `bucket/shogunai.json`, `cask_renames.json`, the workflow step that writes it and the note markers | From 2027-04-10, in a small change of its own. The workflow deletes both files on the next release. Releases will be published before that date, so its pull request (#486, already open as a draft) isn't merged earlier | Maintainer |
| Both READMEs still present ShogunAi and its old addresses | Any time | Maintainer |
| winget: the pending submission of `CiroFeliu.ShogunAi` 0.14.0 (microsoft/winget-pkgs#497403) | Closed on 2026-12-24 | Done |

**Why pin the Scoop manifest.** Someone on ShogunAi 0.x who runs `scoop update shogunai` gets a release that still migrates, instead of one that starts empty. Homebrew can't do the same, because a rename always leads to the latest cask. Dropping the rename would leave those people on ShogunAi with a failing upgrade command, so it stays and the guide covers them.

**Why the pinned manifest must lose `pre_uninstall`.** Since 1.2.0 the `shogunai` manifest is rendered from the same template as `taxilane`, so `scoop uninstall shogunai` runs `taxilane uninstall --yes`, which deletes `~/.taxilane`. The manifest's note, the update notice and the guide all tell people to run exactly that command to move. This was found by reading Taxilane's code, the published manifest and Scoop's `scoop-uninstall.ps1`, not by running it. It is a bug today, independent of this change, so it was fixed on its own (#482). Scoop uninstalls with the manifest saved at install time, so people already on 1.2.0 or later need `scoop update shogunai` first, and that only downloads the fix if the version goes up.

**Why three months for the rest.** The roadmap says "once few installations still use them", but nothing measures that: there is no telemetry, and download counts don't tell which manifest asked. A date is the only criterion that can be checked.

### 5. A rule instead of vigilance

An architecture test fails when a production source of any module, a build script or a package template contains `shogun`, in any letter case. It replaces what the compiler no longer catches once `LegacyNames` is gone, including names written directly. The release workflow isn't covered until the clean-up of decision 4.

### 6. Issue #351 goes first

#351 is implemented by hand by the maintainer and also waits for 2027-01-11. Both changes meet in `LegacyNames`, `SessionEnvironment`, `PhysicalDeviceUseCases` and `DeviceText`.

- **Recommended order**: #351, then the three pull requests. #351 can also land between them, as long as it is before the third.
- **Boundary**: #351 owns the `SHOGUN_*` device variables and the scenario of `command-line-tool` that names one. This change owns the reserved `SHOGUNAI_` prefix and the removal of the whole `legacy-name-migration` capability, the "Device variables under both names" requirement included. If #351 removes that requirement itself, delete it from this change's delta before archiving.
- **If #351 isn't merged when the third is ready**: don't implement it. `LegacyNames` stays with the device variables only, the architecture rule lists that file as an exception naming #351, and both the requirement and `retire_capabilities` are taken out of this change. #351 then finishes the removal.

### 7. Release bodies keep nested markers

Every 1.x release body has ShogunAi's markers nested inside Taxilane's. If the parser just stops knowing them, they would show up as text in the notes dialog. It strips any HTML comment inside the block instead of a named one. Releases before 1.0.0, which only have the old markers, are never shown: the dialog lists only versions newer than the running one.

## Risks / Trade-offs

- [Someone opens the new release with only `~/.shogunai` and thinks their data is gone] → Nothing is deleted. The release notes start with this, and the guide gives the recovery steps with the warning about `migrate`.
- [A release is needed between pull requests] → Each state in decision 3 is coherent and can ship.
- [New code uses an old name before 2027-01-11] → Task 1.1 repeats the inventory instead of trusting this one, and the architecture rule catches it at the end.
- [Deleting tests lowers coverage or leaves stale baselines] → `koverVerify`, `detektBaselineCheck` and the ratchet run in each pull request. Caps, including the old file manager fake's, are lowered when their files go.
- [Archiving refuses to leave `legacy-name-migration` without requirements] → The change declares `retire_capabilities: true`, which deletes that spec. The archive was rehearsed on a copy while planning, and task 4.9 repeats it.

## Migration Plan

1. Before 2027-01-11: publish the last migrating release, with the Scoop fix of decision 4. Its number goes into the guide.
2. From 2027-01-11: #351, then pull requests 1, 2 and 3.
3. The maintainer edits the pinned Scoop manifest if the fix didn't ship.
4. Cut the release once the three are in. It is a **2.0.0**, because it removes commands and stops reading files.
5. From 2027-04-10: the clean-up of the tap, the bucket and the workflow.

Rollback: install the last migrating release. The new one doesn't change or delete any old file.

## Handoff

- **Can be implemented from 2027-01-11.** Not before, not even merged with a pending release.
- State: planning only. Nothing is implemented and no pull request is open. This branch, `feature/remove-shogunai-names`, comes from `develop` at `577872d7` and holds only these artifacts.
- The maintainer approved the plan on 2026-12-24, including decision 2 (no warning is left) and 2.0.0 as the version.
- First steps when resuming: merge `origin/develop` into this branch, see whether #351, #380, #468 and the Scoop fix are merged, and repeat the inventory (task 1.1).
- Pull request 1 comes from this branch and carries the artifacts. Pull requests 2 and 3 get a new branch each, from `develop`, once the previous one is merged.
