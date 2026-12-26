# Release process

How a new version of the desktop installer (`.dmg`/`.msi`/`.deb`) is cut and published.

## Flow

```mermaid
graph LR
    R["Design review"] --> A
    A["Create branch release/X.X.X"] --> B["Push to release/X.X.X"]
    B --> C["Tests + Release candidate"]
    C --> D["PR release/X.X.X → main"]
    D --> E["Merge"]
    E --> F["Release: test + build + smoke test + tag + publish"]
```

Before creating the branch, review the design of everything that goes into the release since the previous tag: structure, composition, silent defaults, errors, tests and fakes, naming. Its findings become issues, possible bugs first, and each fix later leaves a barrier that stops it coming back (see the rule in `AGENTS.md`). A finding doesn't block the release unless it is a bug that should not ship.

1. **Create the branch** `release/X.X.X` (where `X.X.X` is the version to publish) from `develop`. First, open a pull request to `develop` that sets `version` in `integrations/herdr/herdr-plugin.toml` to `X.X.X`, and cut the branch once it's merged: Herdr installs and updates the plugin, and builds its card, from the default branch (`develop`), and the release branch only goes back to `develop` once its fixes are in, so a bump made only on the release branch would reach Herdr users late. Then, on the branch, write the headline feature of the release in `.github/release-title` (see [Release title](#release-title)) and its notes in `.github/release-notes/X.X.X.md` and `X.X.X.es.md` (see [Release notes](#release-notes)).
2. **Validate** — every push to `release/**` triggers two workflows, used to iterate and fix issues before opening the PR:
      - `Tests` (`.github/workflows/tests.yml`), which runs `./gradlew test` on Linux and Windows and `./gradlew test koverVerify` on macOS, in a single Gradle invocation so the task graph is calculated once. In parallel, a `Static analysis` job on Linux runs `./gradlew detektAll detektBaselineCheck` and, on pull requests, the ratchet against the merge-base with the base branch (`RatchetTest`), which is why that job checks out the full history. When `koverVerify` fails, the run uploads every module's Kover XML and HTML reports as the `kover-reports-macos-latest` artifact (kept 14 days), to find the uncovered lines. The same workflow also runs on every pull request targeting `develop`, an `epic/**` branch or a `release/**` branch, and on every push to `develop`, so regressions are caught before they reach a release branch, and a fix for a release is checked before it lands on it. Pull requests that only change documentation (`docs/`, `openspec/`, `scripts/mkdocs/`, `.github/release-notes/`, `mkdocs.yml`, `requirements-docs.in`, `requirements-docs.txt` and Markdown files anywhere) skip the test suite, since no test reads those files. The exceptions are `docs/guide/cli.md` and `docs/guide/cli.es.md`, which tests compare with the command line, so editing them runs the suite; pushes, manual runs and releases always run it. On every pull request, a last `Tests verdict` job passes when the suite passed or was skipped for that reason, and it is the check `develop` requires (see [Branches](branching.md#merging-into-develop)). Both jobs keep Gradle's configuration cache between runs, encrypted with the `GRADLE_ENCRYPTION_KEY` repository secret: pushes to `develop` save it and every other run restores it, and a run without the secret (a fork) just calculates the task graph from scratch.
      - `Release candidate` (`.github/workflows/release-candidate.yml`), which builds the installers for the version in the branch name and runs the [packaged smoke test](#packaged-smoke-test) on them. It never creates a tag, a release or a package manifest. On a `release/X.X.X` branch it also fails when the Herdr plugin manifest's `version` isn't `X.X.X`, naming both values. It can also be started by hand from the Actions tab on any branch, giving the version to package; the plugin version check only runs on `release/` branches.

      A fix the release needs is made on a branch from `release/X.X.X` and goes back to it through a pull request; once the fixes are in, the release branch goes back to `develop` with a merge (see [Release branches](branching.md#release-branches)).
3. **Open the PR** from `release/X.X.X` to `main` and review it like any other. Merge it once `Tests` and `Release candidate` are green on the branch's last commit: the [packaged smoke test](#packaged-smoke-test) is what decides whether the installed app works, with no manual rehearsal.
4. **Merge** — when a PR whose source branch matches `release/*` is merged, the `Release` workflow (`.github/workflows/release.yml`):
      1. validates the version taken from the branch name (or the tag): it must be `X.Y.Z` with digits only, otherwise the run fails before building anything,
      2. runs the full test suite on the release commit on Linux, macOS and Windows (`.github/workflows/test-suite.yml`, the same one `Tests` uses). Nothing else runs until it passes,
      3. builds the installers on macOS Apple Silicon, macOS Intel, Windows and Linux (`packageReleaseDmg`/`Msi`/`Deb`) passing that version, with a read-only token, and in parallel the standalone command-line tool once on Linux (`:cli:distZip`, see [Command-line tool](../architecture/cli.md)), all in `.github/workflows/package.yml`, the same one `Release candidate` uses. The macOS installers are built by `.github/workflows/macos-installer.yml`, which signs the app with the Developer ID certificate, renames each `.dmg` `Taxilane-X.X.X-<arch>.dmg` (`arm64`/`x64`, taken from the runner's own architecture), signs it, notarizes it with Apple, staples the ticket and checks it with Gatekeeper (see [macOS signing and notarization](#macos-signing-and-notarization)). Each installer and `taxilane-X.X.X.zip` are kept as workflow artifacts,
      4. runs the [packaged smoke test](#packaged-smoke-test) on each installer (`.github/workflows/smoke-test.yml`). Nothing public exists yet, and nothing else runs until it passes on every operating system, as judged by the `Smoke test verdict` job (see [When GitHub has no runner](#when-github-has-no-runner)),
      5. creates and pushes the `vX.X.X` tag on the merge commit (the version comes from the branch name, no need to write it twice) and creates the GitHub Release in **draft** mode with the release notes as its body (see [Release notes](#release-notes)) titled `vX.X.X — <headline>` (the headline read from `.github/release-title`, see [Release title](#release-title)), only once,
      6. a job that holds only the permissions to sign attestations (it doesn't check out the repository or run the build) generates a signed build provenance attestation for each installer and the zip (`actions/attest`). The release isn't published until every attestation exists,
      7. once every attestation exists, the only job that writes to the repository writes `SHA256SUMS` with the checksum of every asset, uploads everything to the draft and publishes the release (takes it out of draft),
      8. regenerates the Homebrew Cask from `.github/homebrew/taxilane.rb` with `.github/homebrew/render-cask.sh`, the same rendering the smoke test installed, with the new version and the `.dmg` checksums read from `SHA256SUMS`, and pushes it to the `CiroFeliu/homebrew-taxilane` tap. The Cask installs the app and links its launcher as the `taxilane` command,
      9. regenerates `bucket/taxilane.json` in the `CiroFeliu/scoop-taxilane` bucket from `.github/scoop/taxilane.json` with `.github/scoop/render-manifest.sh`, the same rendering the smoke test installed, with the new version and the `.msi` checksum read from `SHA256SUMS`, and pushes it,
      10. opens a pull request to `microsoft/winget-pkgs` updating `CiroFeliu.Taxilane` to the new `.msi` with [`komac`](https://github.com/russellbanks/Komac), in a fixed version whose checksum it verifies before running it (see [Updating komac](#updating-komac)). While the package isn't in `winget-pkgs` yet, the job logs a warning and skips it instead of failing.

Steps 8, 9 and 10 run in parallel and are independent: if one fails, the release stays published and the others still run.

The whole flow from step 4 happens in a single CI run, with no manual intervention. The release is created as a draft and only published at the end because an already-published release is immutable for GitHub (it rejects new assets), and because writing the notes only once avoids duplicates if each matrix build wrote them on its own.

## Packaged smoke test

The test suite runs the code from Gradle on a machine set up like the developer's; the smoke test checks what a user downloads instead, installed on a fresh runner and started the way the desktop starts it. Each operating system has its own job and script in `.github/smoke/`:

| Runner | Installs | Starts the app | Then checks |
|---|---|---|---|
| macOS Apple Silicon and Intel | the `.dmg` into `/Applications` | with `open`, so it gets the Dock's minimal `PATH` | `taxilane` linked into Homebrew's `bin`, the hooks installed, the tour started, then `taxilane new` from a login shell |
| Windows | the `.msi`, silently | with the `PATH` a new session reads from the registry | `taxilane.cmd` installed and its folder added to the user's `PATH`, the hooks installed, then `taxilane new` through `taxilane.cmd` from a new session |
| Linux | the `.deb`, on a runner without the system menus folder `/etc/xdg/menus`, as on a server | as a new user without `~/.local/bin`, twice | the package fully installed; first `taxilane` installed into `~/.local/bin` but not on the `PATH`; after the restart, available and the hooks installed; then `taxilane new` from a login shell; then the package removed, and installed and removed again with the menus folders a desktop has, adding and removing its applications menu entry |

The app does the work in its smoke-test mode: started with `TAXILANE_SMOKE_TEST_REPORT=<file>`, it opens no window and, with the same objects its buttons use, installs the command and Claude Code's hooks, goes through the start of the guided tour and ends it, adds the sample repository (`TAXILANE_SMOKE_TEST_REPOSITORY`) as a project with its local files (`TAXILANE_SMOKE_TEST_LOCAL_FILES`), creates a worktree and checks the copied files. It writes a JSON report of every step and exits with a non-zero status when a step failed. Each script then compares the report with what its machine should show, and checks the files `taxilane new` copied (a `.env.local` listed in the project and a `config/local.json` declared in the repository's `.taxilane.json`).

Each script then checks what the test suite can't see because it runs on a JDK:

- **The window** (`check-window.sh`). The app is started as a user does, with `TAXILANE_SMOKE_TEST_WINDOW=<file>` added. Once its window is showing and drawn, it writes its version to the file and quits. The job fails when that takes more than three minutes, the version isn't the installer's or the diagnostics log has an unhandled error. On Linux the app runs under `xvfb-run`.
- **The installation** (`check-doctor.sh`). `taxilane doctor` must have no failed check. Tools the runner doesn't have, such as Claude Code, don't count.
- **The hooks** (`check-hooks.sh`). The commands of `SessionStart`, `Notification` and `Stop` are read from Claude Code's settings and run with the shell Claude Code uses (`sh`, or Git Bash on Windows) as inside a Herdr pane. A stand-in `herdr` records that the session's start, "needs you" and "done" arrive, which also checks that the installed app can start its [background commands](../architecture/notifications.md#background-commands). The workflow rules must be on the hook's standard output, the only one Claude Code reads, and the diagnostics log can't have a background command that failed to start. On Windows the stand-in is a small `herdr.exe` the script compiles.
- **Uninstalling** (`check-items.sh`), last. `taxilane uninstall --yes` must leave no hooks, agents' guides, Gradle init script, `taxilane` command or `~/.taxilane`, nor its folder on Windows' `PATH`, and running it again must find nothing. Every item must be there before uninstalling, so its removal is really checked.

Every operating system runs the same `check-*.sh`, Windows with Git Bash, so a check added to one of them reaches all.
Only what drives the installed app is written per system: `open-window.sh` and `run-uninstall.sh` on macOS and Linux, and `smoke-windows.ps1` on Windows, which starts the app and `taxilane.cmd` with the `PATH` in the registry.
`.github/tests/smoke-checks-test.sh` runs those checks with a stand-in `taxilane` in the `Tests` jobs of the three systems, and fails when one of them stops running a check. It never touches the `taxilane` or the settings of the machine it runs on.

`smoke-windows.ps1` has one more check before uninstalling: an install updated from 1.4.1.
It puts back the `taxilane.cmd` that version wrote, without the shell script Git Bash needs, and marks the notice that suggests installing the hooks as dismissed.
`taxilane doctor` must then say that the command is incomplete, and the app, started again in its smoke-test mode, must suggest the repair (`hooks.repairSuggested` in its report) and do it, after which the hooks must run in Git Bash.

Two more jobs install the package manager manifests the release will push, rendered by the same scripts from the installers just built, before anything is published:

| Runner | Installs | Then checks |
|---|---|---|
| macOS Apple Silicon and Intel | the Homebrew Cask, from a local tap, with `brew install --cask` | the Cask downloads the `.dmg` the release publishes for that architecture, with its checksum; the app in `/Applications`; `taxilane --version` from a login shell; `brew uninstall --cask` removes the app and the `taxilane` link and keeps the hooks, the Gradle init script and `~/.taxilane` that `taxilane` installed; after reinstalling, `brew uninstall --zap --cask` removes all of them too |
| Windows | the Scoop manifest, with `scoop install` from the local file, after installing Scoop | the manifest downloads the `.msi` the release publishes, with its checksum; the Start menu shortcut; `taxilane --version` from a new session with no Java on the `PATH`, in `cmd` and in Git Bash; `scoop uninstall` removes the app, the command, the shortcut, and the hooks, the Gradle init script and `~/.taxilane` that `taxilane` installed (the manifest's `pre_uninstall` runs `taxilane uninstall --yes` only on `scoop uninstall`, never on `scoop update`) |

The release's download URLs don't exist yet, so each script copies the built installer into the package manager's download cache, where it looks for that URL (`brew --cache --cask`, Scoop's `cache_path`), and the package manager checks its checksum as it would a download. winget isn't smoke tested: its manifest is generated from the published release, and it installs the same `.msi`.

A failure fails its job with the step or file that went wrong. Every job uploads a `smoke-test-<runner>` artifact (`smoke-test-homebrew-<runner>` and `smoke-test-scoop` for the manifests) with the report, the app's log and the installer's or package manager's log, to diagnose it. In the `Release` workflow a failure means no tag, no release, no attestation and no updated manifest: fix it on a new `release/` branch (or the same one, before merging) and release again.

### Failures that escape to the installed app

The smoke test replaces a manual rehearsal, so it has to grow with every failure it missed.
When a bug shows only in the installed app, its fix adds the check that would have caught it to `.github/smoke/`, on every operating system it affects, and the check is seen failing on an app packaged without the fix.
A tool the runner doesn't have is replaced by a stand-in, as `prepare-herdr.sh` does with `herdr`.
When the check can't be automated, the change's `design.md` says why.

### When GitHub has no runner

GitHub sometimes runs short of hosted macOS Apple Silicon runners and cancels a job it never managed to start ("The job was not acquired by Runner of type hosted even after multiple attempts").
In the `Release` workflow the `Smoke test verdict` job (`.github/smoke/smoke-verdict.sh`) reads the run's jobs and lets the release go on in one case only: the Homebrew Cask job on macOS Apple Silicon was cancelled without ever getting a runner, and every other smoke job passed.
The run then shows a warning that the Cask wasn't smoke tested on Apple Silicon. The Intel Cask job and the app's smoke test on Apple Silicon still ran, so only the Cask's arm64 download goes unchecked.
Anything else blocks the release: a job that failed, a job cancelled after it started on a runner, or any other job left without a runner.
`.github/smoke/smoke-verdict-test.sh` checks those cases with the fixtures in `.github/smoke/fixtures/verdict/`, in the `Static analysis` job.

Because a smoke job can be accepted without passing, every job after the verdict states its own condition (`!cancelled()` and `result == 'success'` on each job it needs) instead of GitHub's default, which would skip it. A new job added after the verdict needs the same.
`Release candidate` has no verdict: its smoke job stays red when GitHub had no runner, since it gates nothing.

To try the smoke-test mode locally without touching your own settings, build the app (`./gradlew :desktopApp:createReleaseDistributable -PappVersion=1.0.0`), prepare a repository with `.github/smoke/prepare-repository.sh <folder>`, and run the launcher with an isolated home: `JAVA_TOOL_OPTIONS=-Duser.home=<empty folder>`, plus the three variables above.

## Release title

Every release reads its title from `.github/release-title`: the first line of that file is the headline feature, and the workflow titles the release `vX.X.X — <headline>`. For example, 0.9.0 shipping multi-repo support is released as `v0.9.0 — Multi-repo support`.

Write it when creating the release branch, in the same commit that bumps the version. If the file is empty or missing, the workflow falls back to the plain `vX.X.X` title and logs a warning, so a forgotten title never blocks a release — it is still worth an entry in the release notes. The back-merge of a release branch into `develop` empties the file, so the next release never inherits the previous headline.

## Release notes

Every release has notes written by hand for its users, in English and Spanish, in two files named after the version: `.github/release-notes/X.X.X.md` and `.github/release-notes/X.X.X.es.md`. Write them on the release branch, in the same commit as `.github/release-title`, and review them in the release pull request. Naming them after the version means a forgotten update can't republish the previous release's notes, and the folder keeps the history of every release.

The same files build the documentation site's [Changelog](../changelog.md), newest release first, in each reader's language (English when a release has no Spanish file). It is regenerated on every `mkdocs build` and `mkdocs serve` by the hook in `scripts/mkdocs/changelog_hook.py`, so there is no page to update by hand: `docs/changelog.md` and `docs/changelog.es.md` are generated and ignored by Git. Its tests run with `python3 -m unittest discover -s scripts/mkdocs`.

The `Docs` workflow (`.github/workflows/docs.yml`) runs those tests and `mkdocs build --strict` on every pull request that touches `docs/`, `mkdocs.yml`, `requirements-docs.in`, `requirements-docs.txt`, `scripts/mkdocs/` or `.github/release-notes/`, release pull requests included, so a broken hook or a broken link fails the check.

How to write them:

- Describe what changes for the person using Taxilane, in plain language: what they can do now, what works better, what was fixed.
- No pull request numbers, authors, branch names, internal class names or OpenSpec change names.
- Short: a heading per group (for example "What's new" and "Fixes"), one bullet per change, the feature in bold followed by a sentence or two.
- The Spanish file says the same as the English one; it isn't a summary.
- Only headings (`#` to `###`), bullets (one level of nesting), paragraphs, `**bold**`, `` `code` ``, links and bare `https://` URLs: the app renders that much and shows anything else as plain text.

For example:

```markdown
## What's new

- **Release notes inside the app.** Click the ⓘ icon on the update notice to read what a new version brings, in your language.

## Fixes

- Removing a worktree on Windows no longer fails on very long paths.
```

### Release body format

The workflow builds the GitHub release body from both files: the English notes visible and the Spanish ones in a collapsed "Español" section. Each language is enclosed in HTML comments, which GitHub doesn't render:

```markdown
<!-- taxilane:notes:en -->

…contents of X.X.X.md…

<!-- /taxilane:notes:en -->

<details>
<summary>Español</summary>

<!-- taxilane:notes:es -->

…contents of X.X.X.es.md…

<!-- /taxilane:notes:es -->

</details>
```

The desktop app reads each language between its markers to show the notes in the update notice (see [Desktop app](../guide/desktop-app.md)), so don't change the markers without changing the app. Releases published before this format only have GitHub's generated notes; the app shows them without authors, pull request links or the "Full Changelog" line.

If `X.X.X.md` is missing, the workflow publishes the release with GitHub's generated notes and logs a warning naming the missing files, so forgotten notes never block a release. If only `X.X.X.es.md` is missing, the body has only the English section and the workflow logs a warning; the app then shows the English notes to Spanish users.

## macOS signing and notarization

Every macOS `.dmg` is signed with the project's Developer ID Application certificate under the hardened runtime (entitlements in `desktopApp/macos/entitlements.plist`), notarized with `notarytool` using an App Store Connect API key, and stapled, so Gatekeeper opens it without warnings. A missing secret or a rejected notarization fails the macOS build before any tag or release is created: an unsigned installer is never published. The `Release candidate` run of a release branch builds them the same way, so a signing problem shows up before the merge. The notary log is printed in the job when Apple rejects a submission.

The build only signs when it's given an identity (`-PmacSigningIdentity=<name without the "Developer ID Application: " prefix>`, plus `-PmacSigningKeychain=<path>` if the certificate isn't in the default keychain). Local builds and tests stay unsigned and need nothing.

The workflow reads five Actions secrets:

- `MACOS_CERTIFICATE_P12`: the certificate with its private key, exported from Keychain Access as `.p12` and base64-encoded (`base64 -i <file>.p12 | gh secret set MACOS_CERTIFICATE_P12 -R CiroFeliu/Taxilane`).
- `MACOS_CERTIFICATE_PASSWORD`: the password chosen when exporting the `.p12`.
- `MACOS_NOTARY_KEY`: the content of the App Store Connect team API key's `.p8` file, created with the Developer role (`gh secret set MACOS_NOTARY_KEY -R CiroFeliu/Taxilane < AuthKey_<id>.p8`).
- `MACOS_NOTARY_KEY_ID` and `MACOS_NOTARY_ISSUER_ID`: the key's ID and the issuer ID shown on App Store Connect's API keys page.

The signing identity is read from the certificate, so no name or team ID is stored in the repository. Delete the local `.p12` and `.p8` once the secrets are set.

To check the setup without releasing, run the `macOS installer` workflow by hand (`gh workflow run macos-installer.yml -R CiroFeliu/Taxilane -f version=X.Y.Z`): it uploads both signed and notarized `.dmg` files as workflow artifacts and touches no release, tag or package manager.

- **Renewing the certificate**: Developer ID certificates last five years. Before it expires, create a new one from a CSR in Keychain Access at developer.apple.com, export it as `.p12` and replace `MACOS_CERTIFICATE_P12` and `MACOS_CERTIFICATE_PASSWORD`. Installers already published keep opening, because their signatures are timestamped.
- **Rotating the API key**: create a new team key in App Store Connect, replace `MACOS_NOTARY_KEY` and `MACOS_NOTARY_KEY_ID`, check with a manual run, then revoke the old key.

## Windows package managers

One-time setup by the maintainer, before the first release that runs steps 8 and 9 (until it's done, those jobs fail without affecting the release):

1. Create the public repository `CiroFeliu/scoop-taxilane` with a `bucket/` folder and a README with the install commands.
2. Create a fine-grained token with `Contents: read and write` on that repository only and store it as the `SCOOP_BUCKET_TOKEN` secret.
3. Submit the first winget version by hand with `wingetcreate new https://github.com/CiroFeliu/Taxilane/releases/download/v<version>/Taxilane-<version>.msi`, using the identifier `CiroFeliu.Taxilane` and `https://taxilane.dev/` as its package URL, and wait for it to be merged (`komac update` can only update an existing package; until then the release job skips winget with a warning).
4. Create a classic token with `public_repo` on the `CiroFeliu` account, which owns the `winget-pkgs` fork `komac` pushes to, and store it as the `WINGET_TOKEN` secret.

The `.msi` declares a fixed upgrade code (`upgradeUuid` in `desktopApp/build.gradle.kts`), so a newer `.msi` replaces the installed version; don't change it. jpackage strips `java.exe` from the bundled runtime, so `desktopApp/build.gradle.kts` copies it back from the build JDK after `createRuntimeImage`: the Scoop `taxilane` command runs it.

The Scoop job of the [packaged smoke test](#packaged-smoke-test) checks that the `.msi` layout still matches the manifest on every release candidate, so a Compose Desktop or jpackage upgrade that changes it fails there.

### Updating komac

`.github/winget/komac.sha256` holds the version of `komac` the release uses, in the name of its archive, and the archive's checksum. `.github/winget/install-komac.sh` refuses any other file, and only the step that opens the pull request receives `WINGET_TOKEN`, once the archive has been verified.

Dependabot doesn't update it. To move to another version, read its [release notes and open issues](https://github.com/russellbanks/Komac/releases), replace the line with the one its `SHA256SUMS` gives for `komac-X.Y.Z-x86_64-unknown-linux-gnu.tar.gz` (without the `*` before the name) and open a pull request. The `winget tool` job of `Release candidate` downloads it and starts it before the next release.

## Linux package

jpackage's `.deb` maintainer scripts add and remove the applications menu entry with `xdg-desktop-menu`, which fails on a machine without a writable `/etc/xdg/menus` (servers, minimal containers). Compose doesn't let the build give jpackage its own scripts, so the Debian packaging tasks in `desktopApp/build.gradle.kts` rewrite the built `.deb`: each `xdg-desktop-menu` line in `postinst` and `prerm` prints a warning instead of failing the install or the removal. The build fails if jpackage's scripts stop having those lines, so a jpackage upgrade that changes them is noticed. The rewrite needs `dpkg-deb`, which Debian and Ubuntu have.

## Release checksums

Every release includes a `SHA256SUMS` file. To verify a download: `shasum -a 256 -c SHA256SUMS --ignore-missing`.

## Build provenance

Every installer and the CLI zip have a signed build provenance attestation that ties them to the release workflow run and the commit they were built from. To verify a download: `gh attestation verify Taxilane-X.X.X-arm64.dmg --repo CiroFeliu/Taxilane`. Releases published before the `release-provenance-strict-warnings` change have no attestation.

## Pinned actions

Every action in the workflows, GitHub's own included, is referenced by its full commit SHA with its version in a comment on the same line (`uses: actions/checkout@<sha> # v7.0.1`), because a tag can be moved to other code. Every `curl` only accepts HTTPS, redirects included (`--proto '=https'`).

Workflows only use actions from `actions/*` and `gradle/*`. Pinning an action to a commit doesn't pin what it downloads or the other actions it runs, so a tool from anyone else is downloaded in a fixed version and verified against a checksum kept in the repository, as the winget job does with `komac`.

- `.github/tests/workflow-supply-chain.sh` checks the commits and the HTTPS downloads on every pull request, in the `Scope` job of the `Tests` workflow, and names the file and the line that fail. It also runs locally, from the root of the repository.
- `.github/tests/action-publishers.sh` checks who publishes the actions, in the same job. Accepting another publisher means adding it there, with the reason in the change's design.
- A local action must live under `.github/`, where its own actions are checked too.
- To add an action, read the commit of its version from its official repository with `git ls-remote --tags https://github.com/<owner>/<repo>`. When the version has a second line ending in `^{}`, the commit is that one.
- Dependabot (`.github/dependabot.yml`) proposes the updates of all the actions in one weekly pull request, and changes the commit and the comment together.
- Dependabot raises no vulnerability alerts for actions pinned by commit, so don't leave that pull request waiting.

## Installer version

`compose.desktop.application.nativeDistributions.packageVersion` (in `desktopApp/build.gradle.kts`) reads the Gradle property `appVersion`:

```kotlin
packageVersion = (findProperty("appVersion") as String?) ?: "0.0.0"
```

- In CI, `-PappVersion=X.X.X` (extracted from the tag or the `release/X.X.X` branch name) is always passed, so the published installer always matches the tag.
- In local builds (without that property) it falls back to the default `0.0.0`, which is also the version shown in the app (`BuildInfo.VERSION`, generated by the `generateBuildInfo` task, which reruns whenever `appVersion` changes).
- The macOS bundle version is derived from it by one rule, `macBundleVersion` in `desktopApp/build.gradle.kts`: major + 1 (`0.9.0` → `1.9.0`, `1.4.0` → `2.4.0`). It is always valid for macOS, increases with the release version and never collides. The `.dmg` files are named after the release version, never the bundle version.
- jpackage requires strictly numeric versions (`MAJOR.MINOR.PATCH`), it doesn't accept suffixes like `-dev`. On macOS the first number must also be greater than zero, so packaging locally (`packageDmg`, `createDistributable`) needs an explicit version, e.g. `./gradlew :desktopApp:packageDmg -PappVersion=1.0.0`; `./gradlew :desktopApp:run` works with the default.

## Release-day runbook for 1.0.0 (ShogunAi becomes Taxilane)

The code of 1.0.0 already points to the new repository names, so they must exist before the release workflow runs:

1. Merge the change into `develop` and cut `release/1.0.0` as usual.
2. Before merging the release pull request, rename on GitHub `CiroFeliu/ShogunAi` to `CiroFeliu/Taxilane`, `CiroFeliu/homebrew-shogunai` to `CiroFeliu/homebrew-taxilane` and `CiroFeliu/scoop-shogunai` to `CiroFeliu/scoop-taxilane`. Check that `HOMEBREW_TAP_TOKEN` and `SCOOP_BUCKET_TOKEN` still list the renamed repositories.
3. Update local clones' remotes (`git remote set-url`) and the GitHub Pages settings if needed.
4. Merge the release pull request. Afterwards, check that the tap has `Casks/taxilane.rb` and `cask_renames.json` and no `Casks/shogunai.rb`, and that the bucket has `taxilane.json` and `shogunai.json`.
5. Rehearse an upgrade from the previous ShogunAi on a clean account with Homebrew, the `.dmg`, Scoop and the `.msi`: the folder moves, the `shogun` command warns and runs `taxilane`, and `taxilane migrate` leaves nothing behind.
6. Once the pending `CiroFeliu.ShogunAi` winget submission is resolved, submit `CiroFeliu.Taxilane`.

Rollback: the previous ShogunAi release keeps working on its own, since its data is untouched until Taxilane first runs. A user who goes back after the move renames `~/.taxilane` to `~/.shogunai`.

## Continuing a release that failed halfway

When the `Release` workflow fails after creating the tag, run it again with "Re-run failed jobs". There is no need to delete the tag or the draft:

- A `vX.X.X` tag that already points to the release commit is accepted. If it points to another commit, the job fails and leaves it where it is: find out which of the two is right before moving or deleting anything.
- A draft release that already exists for the version is kept, with its title and notes. If you don't want it, delete it and re-run the `create-release` job itself, which also runs the ones after it: once that job has passed, "Re-run failed jobs" doesn't run it again, so nothing would create the draft.
- If you move or delete the tag to release another commit, delete the draft too. A draft isn't tied to a commit, so the new run would keep the old title and notes.
- If the version is already published or has several releases, the job fails without changing any of them.

`.github/release/tag-release-commit.sh` and `.github/release/create-draft-release.sh` do this, and their tests in `.github/tests/` run on every pull request, in the `Scope` job of the `Tests` workflow.

## Manual path (escape hatch)

The `Release` workflow is also triggered by a direct tag push (`git tag vX.X.X && git push origin vX.X.X`), without going through a `release/` branch. Useful for one-off hotfixes, but the normal flow is the `release/*` branch flow described above.

## Why the tag doesn't trigger the workflow on its own in the merge case

If the merge job pushed the tag using the default `GITHUB_TOKEN`, GitHub would **not** trigger the same workflow's `on: push: tags` (a restriction to prevent loops). That's why the build and publish don't depend on that re-trigger: they run in the same run that creates the tag, using `needs` between jobs.
