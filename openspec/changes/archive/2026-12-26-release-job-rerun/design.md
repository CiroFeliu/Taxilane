# Design

## Context

See proposal.md for the motivation. `create-release` checks out the release commit without persisting credentials, and holds a token with `contents: write`.

Two facts about the second step shape the design, both read in the source of the GitHub CLI and not tried against GitHub:

- `gh release create --draft` without assets doesn't look for an existing release. GitHub is expected to accept several drafts for one tag, so running it again wouldn't fail: it would leave a duplicate.
- A draft stores a tag name, not a commit. Its commit is the one its tag points to.

## Goals / Non-Goals

**Goals:**
- "Re-run failed jobs" finishes a release that failed after creating the tag, with nothing deleted by hand.
- The logic is tested without reaching GitHub.

**Non-Goals:**
- Repairing anything automatically: the scripts never move, delete or edit a tag or a release that exists.
- The jobs after `create-release`. `publish-release` already overwrites the assets of a draft.
- Checking the tag when the workflow is started by a tag push, where the tag is the origin of the release.

## Decisions

### Two scripts in `.github/release/`

`tag-release-commit.sh <version> <commit>` and `create-draft-release.sh <version> <title>`, one per step. The second takes the whole step, notes included, so the workflow only passes data. The folder follows the one-per-topic layout of `.github/homebrew`, `.github/scoop` and `.github/winget`. The title keeps its own step.

Discarded: one script for both, because the tag step doesn't run when a tag push starts the workflow. Also discarded: only guarding the steps in the YAML, which leaves nothing to test.

### The tag is read with `git ls-remote` and created with the API

`git ls-remote origin refs/tags/vX.Y.Z 'refs/tags/vX.Y.Z^{}'` succeeds with no output when the tag doesn't exist, fails when the remote can't be read, and gives the commit behind an annotated tag. Matching the full reference names in its output leaves out other tags whose name ends the same way. The repository is public, so it needs no credentials. The tag is still created with `gh api`, since the checkout can't push.

Discarded: creating the tag and interpreting the error, because GitHub answers 422 for several reasons. Also discarded: reading it with `gh api`, where a missing tag is a 404 to tell apart from other failures, and annotated tags need a second request.

### Releases are listed, not looked up by tag

`gh api --paginate repos/<repository>/releases`, filtered by the exact tag name, returns drafts too with this token. No match, one draft, a published release and several matches are told apart, and a failed request is never read as "there is no release".

Discarded: `gh release view`, which returns a single release, so it hides duplicates, and whose "not found" only differs from other errors in its text.

### An existing draft isn't rewritten

The same commit gives the same title and notes, so there is nothing to refresh, and a correction made by hand on the draft survives. The job log says the draft was kept.

Discarded: deleting it and creating it again, which can lose that correction. Also discarded: failing when its title or notes differ from the commit's, which would reject the same correction.

### The barrier

`.github/tests/tag-release-commit-test.sh` uses a temporary Git repository as `origin` and a fake `gh` that creates the reference in it. `.github/tests/create-draft-release-test.sh` uses a fake `gh` that answers with a prepared list of releases and records what it is asked to create. Neither reaches the network. Both run in the `Scope` job, with the other script tests, and are written first and seen failing against the current steps moved as they are.

## Risks / Trade-offs

- [The fake `gh` can differ from the real one] → It covers two calls, and the fixture has the fields GitHub documents. The first real run is the next release: a failure there creates nothing wrong, and today's manual way out still works.
- [A draft created by hand for the version is adopted with its own notes] → The log says a draft was kept, and the documentation says to delete it first when it isn't wanted.
- [A tag moved or deleted by hand to release another commit leaves the old draft, which the new run keeps with its old title and notes, because nothing ties a draft to a commit] → The documentation says to delete the draft whenever the tag is moved or deleted, and the log names the kept draft.
- [A release that fails before this change reaches `main` can't use it, since a run uses the workflow of its own commit] → It only applies from the next release.
