# Proposal

## Why

The job that creates a release creates the tag first and the draft release after it. If the second step fails, running the job again tries to create the same tag, which GitHub should reject, so someone has to delete a public tag by hand to finish the release (issue #520). It was found by reading the code, not reproduced.

## What Changes

- Running the release job again accepts a tag that already points to the release commit, and fails, without touching the tag, when it points to any other commit.
- It keeps a draft release that already exists for the version instead of creating a second one. It fails when the release is already published or when there are several drafts for the same version.
- Both steps move from the workflow to scripts with their own tests, which run on every pull request.
- The release documentation says how to continue a release that failed halfway.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `release-integrity`: adds what the release job does with a tag, a draft or a published release that already exists for the version.

## Impact

- `.github/workflows/release.yml`: the "Tag merge commit" and "Create draft release" steps of `create-release` call the scripts.
- `.github/release/`: new folder with the two scripts.
- `.github/tests/` and the `Scope` job of `.github/workflows/tests.yml`: a new test for each script.
- `docs/process/release.md` and `docs/process/release.es.md`: a new section.
- No change to the app, the command-line tool, permissions or secrets.
