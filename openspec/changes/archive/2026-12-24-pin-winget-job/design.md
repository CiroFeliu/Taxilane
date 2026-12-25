# Design

## Context

See `proposal.md` for the motivation. State on 2026-12-24, read from each repository:

- `winget-releaser` has two references, `main` and the movable tag `v2`, both on the commit we pin. It has no version that pins what it uses. The request to let users pin `komac` (its issue #356) has no answer.
- With our inputs, its script checks the package exists, then runs `komac sync-fork`, `komac update <id> --version <v> --urls <url> --submit` and `komac cleanup --only-merged`.
- `komac` 2.17.2 (2026-11-03) is the latest stable release. It publishes binaries for Linux and a `SHA256SUMS`, but no provenance attestations, and its releases aren't immutable.
- `CiroFeliu.Taxilane` isn't in `winget-pkgs` yet, so the job has never got past its first step.

## Goals / Non-Goals

**Goals:** the same result for winget with nothing unpinned in the job, and a barrier against the same problem in another action.

**Non-Goals:**

- Pinning `actions/*` and `gradle/*`, and checking `--proto` in `curl`: that is #464.
- Submitting the first version of the package, which stays manual.
- Reducing what `WINGET_TOKEN` can do: `komac` can't open the pull request with a fine-grained token.

## Decisions

### Run `komac` directly

| Option | For | Against |
|---|---|---|
| 1. `komac` with a fixed version and checksum | Same tool as today, runs on Linux, three commands; we choose when to update | We update it by hand |
| 2. `winget-releaser` with everything pinned | No change on our side | It doesn't exist. Proposing it upstream depends on its author and leaves the problem open meanwhile |
| 3a. `wingetcreate` (Microsoft) | Official tool, active | Only published for Windows, so the job needs a Windows runner, and it needs the same version and checksum pinning |
| 3b. Other `komac` actions | Less YAML | `run-komac` pins its installer and accepts a version, but verifies no checksum of ours; `install-komac` verifies none either. Both add a publisher to trust |
| 3c. Our own script | No third party | Reimplements reading the `.msi` and winget's manifest format, which changes |

Option 1. It removes a layer instead of adding one.

### `komac` 2.17.2, not 2.16.0

2.17 has open regressions (`komac` issue #1841), and `winget-releaser` users are advised to stay on 2.16.0. They concern installers `komac` can't analyse, zips and Inno Setup, not a single `.msi`. Both versions were run on the published `Taxilane-1.4.1.msi` (`komac analyse`): same architecture, scope, checksum, product code and upgrade code. 2.17.2 only adds the install location switch.

*Alternative: 2.16.0.* It reuses more of the previous manifest, but gets no fixes. It remains the way back: a change of version and checksum.

### The checksum lives in this repository

`.github/winget/komac.sha256` holds the SHA-256 and the name of the Linux archive, which carries the version, in one line, so neither can change without the other. `.github/winget/install-komac.sh <folder>` reads it, downloads the archive with `curl --proto '=https' --tlsv1.2`, checks it, and only then extracts the binary. Comparing with the `SHA256SUMS` of the same release would prove nothing: whoever replaces the archive replaces that file too.

*Alternative: write it in the workflow.* It saves a checkout, but could only be tried by releasing.

### Order of the job

1. Check the package exists, as today. The next steps only run if it does.
2. Check out `.github/winget` without credentials.
3. Install `komac`, with no token in its environment.
4. Run the same three `komac` commands as the action, with `WINGET_TOKEN` as `GITHUB_TOKEN` in that step only. The `.msi` address is built from the version, as in the Scoop job, instead of searched for by regular expression.

Re-running it is safe: with a pull request already open for that version, `komac` in CI ends without opening another.

### Two barriers

- **Who publishes the actions.** `.github/tests/action-publishers.sh` fails on any action outside `actions/*` and `gradle/*`, in the `Scope` job. A SHA doesn't fix what an action runs inside, and no other publisher is left after this change. The actions in use from both run as plain Node programs and use no other action (checked in each `action.yml`). Adding one takes a line in the script and its reason in a design.
- **The install script.** A test with a fake `curl` checks that an altered archive is refused. The release candidate installs the real one.

*Alternative: read each action's `action.yml` and follow what it uses.* It needs network and a YAML parser on every pull request, and still misses what a script inside downloads, such as `komac` here.

*Alternative: add the rule to the check of #464.* It isn't merged. Two small scripts don't depend on the order of the two changes.

## Risks / Trade-offs

- [Nobody announces a new `komac`; Dependabot doesn't read the script] → an old version keeps working until winget changes its format, and then the job fails visibly without touching the release. The docs say how to update it.
- [The first real run can't be rehearsed: it would open a pull request in `winget-pkgs`] → the installation is tried in every release candidate, and the commands are the ones the action runs today.
- [The token is a classic one and reaches all the public repositories of the account] → it is only in one step, and only a verified binary receives it.
- [#464 changes the same job line and the "Pinned actions" section, and its spec names the winget publisher as an example of a third-party action] → whichever merges second resolves it. If it is this one, the line, the example and any mention of `winget-releaser` go away.
- [A false positive if an action from another publisher is needed some day] → it is a decision worth writing down.
