# Spec Delta

## MODIFIED Requirements

### Requirement: Rehearsal on a clean macOS account
The repository SHALL keep, in `docs/process/` in English and Spanish, a script to rehearse before a demo on a macOS user account with no Taxilane settings, no Claude Code settings and none of the developer's instructions: installing the `.dmg`, opening the app from the Dock and going through the guided tour to its end, with what to check at each step and what to do with a failure. The release process SHALL NOT require it.

#### Scenario: Before a demo
- **WHEN** a demo is being prepared
- **THEN** the script says how to create the clean account, what to check at each step of the tour and how to remove the account afterwards

#### Scenario: Before a release
- **WHEN** `Tests` and `Release candidate` are green on the last commit of a release branch
- **THEN** the release process lets its pull request be merged without a manual rehearsal

## ADDED Requirements

### Requirement: Failures in the installed app leave a smoke check
The fix of a failure that shows only in the installed app SHALL add to the packaged smoke test a check that fails without the fix, on every operating system the failure affects. When the check can't be automated, the change's design SHALL say why.

#### Scenario: A bug the smoke test missed
- **WHEN** a bug found in the installed app is fixed and the smoke test had passed with it
- **THEN** the same change adds a check to `.github/smoke/` that fails on an app packaged without the fix and passes with it
