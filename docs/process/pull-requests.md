# Pull requests

How the description of a pull request is written, for features, fixes and releases.

## Rules for every pull request

- The description tells what the pull request does and how it was checked, in the third person.
- It is not a list of tasks for the reviewer: no "before merging, do…", no checkboxes for the person who merges.
- The title is a sentence in the imperative, in English, like a commit message: `Show the agent's state under its icon in compact rows`.
- The first line is `Closes #<n>` when the pull request comes from an issue and its base is `develop`.
- When its base is an epic or a `release/X.X.X` branch, the first line is `Part of #<n>`: GitHub only closes issues from pull requests merged into `develop`, so the issue is closed by hand once the epic or the release's back-merge reaches it.
- Sections go in the order below and use `##` headings. A section with nothing to say is left out, not written empty.
- One sentence per line in lists, and the reason next to anything left out.

## Feature

```markdown
Closes #<n>

<One or two sentences: what the person using Taxilane can do now that they couldn't before.>

## What changes

- <Each visible behaviour, one bullet each.>
- <Internal moves worth knowing: files split, caps lowered, new ports.>

Plan and decisions: `openspec/changes/archive/<date>-<name>/`.

## Deviations

- <Where the pull request differs from the issue or the plan, and why.>

## Review

- <What `code-review` found and how each finding was fixed.>
- Left out: <the finding> — <why>.

## Checks

- <The commands run: `./gradlew test koverVerify detekt detektBaselineCheck`, the ratchet against the base, `mkdocs build --strict`.>
- <What was checked by hand, and what wasn't and why.>

## Follow-ups

- <What the change leaves for later, and where it is written down (the roadmap, an issue).>
```

## Fix

```markdown
Closes #<n>

<What went wrong, as the person using Taxilane saw it, and its cause, in two or three sentences.>

## What changes

- <The fix, one bullet per behaviour.>

## Barrier

- <The regression test, seen failing before the fix.>
- <What stops the problem coming back: an architecture test, a detekt rule, a contract test, a cap. If there is none, why.>

## Review

- <As in a feature.>

## Checks

- <As in a feature.>
```

A one-line fix may leave out the headings: the opening paragraph, the barrier and the checks in three short paragraphs.

## Release

```markdown
Release X.Y.Z, titled **vX.Y.Z — <headline>**.

<One paragraph with the highlights, in the words of the release notes.>

## On top of develop

- <What the release branch adds to `develop`: the title and notes, fixes made on the branch (with their pull requests), a merge of `main` if there is one.>

## Checks

- <The `Tests` and `Release candidate` runs, the clean account rehearsal and the design review, once done; what wasn't done and why.>

## Known and left out

- <Anything the release ships knowingly unfinished, or a step that will fail and why.>

Merging publishes the release: tag, notarized installers, Homebrew, Scoop and winget.
```

The back-merge of a release branch into `develop` follows the feature format, and says it must be merged with a merge commit (see [Branches](branching.md#release-branches)).
