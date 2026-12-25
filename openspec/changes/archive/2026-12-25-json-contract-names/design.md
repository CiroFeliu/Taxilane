## Context

`multirepo list` (2026-12-17) and the conflict forecast of `overlap` (2026-12-24) are not in 1.4.1. `git show v1.4.1:` confirms it: `MultirepoListCommand.kt` and `OverlapMergeText.kt` don't exist there, and `overlapJson` has neither `merge` nor `pairs`. The rest of `overlap --json`, `multirepo show --json` and `multirepo trust --json` are published.

The guide promises that later versions only add fields, never rename, remove or change the type of one.

## Goals / Non-Goals

**Goals:**

- One meaning and one type for each field name across the `multirepo` commands.
- A script can branch on why `overlap` can't tell.
- Neither problem can come back unnoticed.

**Non-Goals:**

- Changing any field 1.4.1 published, even where it's inconsistent.
- Changing the text outputs, except where the sentence was wrong (see "A version that can't be read").
- `skipped[].reason` of `overlap --json`: it's also a sentence, but it's published. A label can only be added next to it, in a change of its own.

## Decisions

**`repos[].projectId` in `multirepo list`.** `show` has `repos[].project` as a boolean and can't change. The value is the `id` of `project list --json`, so the name says what it holds. Discarded: a `project` object with `id` and `name`, which still clashes with the boolean.

**`unavailableMultirepos` instead of `unavailable`.** `trust --revoke --json` publishes `unavailable` at the top level as the label of the reason, a string. In `list` the same path was a list. The new name goes with `multirepos`, the list next to it. Discarded: keeping it as an exception of the contract test, since it isn't published and costs nothing to correct now.

**Its entries keep `reason` and `detail`.** The cause means the same as `unavailable` in `trust --revoke`: both print `MultirepoUnavailability.label` and `detail`. `show` has no such field: it fails when the multirepo can't be read. The names differ because the objects do. In `trust --revoke` the object describes a forgotten multirepo, and the presence of `unavailable` is what says it couldn't be read. In `list` the entry is already in the list of unavailable ones, and `reason` with `detail` is the pair other commands use. Discarded: `unavailable` inside each entry, which would repeat the name of its list and leave `overlap` with a different word for the same idea.

**A label in `reason` and the fact in `detail` for `overlap`.**

| Forecast | `reason` | `detail` |
|---|---|---|
| `GitTooOld` | `git-too-old` | the minimum version, `2.38` |
| `MergeDriver` | `merge-driver` | the driver's name |
| `MovedOnOneSide` | `moved-or-deleted` | `null` |
| `Failed` | `check-failed` | the error, usually Git's message |

`detail` holds the value and not the sentence, so a script doesn't have to cut a version or a name out of a text. The text output keeps its sentences. `check-failed` and not `merge-failed`, which reads as a conflict, nor `git-failed`, since a time limit also ends there. Discarded: one field per reason (`minimumGit`, `driver`), which adds fields that are `null` almost always.

**A version that can't be read is `check-failed`.** The forecast took a failed `git --version`, or one with unknown text, for an old Git. As a sentence it was vague; as a label it would tell a script to ask for an update of a Git that may be recent. It's now `Failed` with the error, so in that case the text output also shows the error instead of "it needs Git 2.38 or later". It's the only text that changes.

**Barrier: a field has one type across related commands.** `JsonContractTest` builds each output with every field filled in, collects the type of each field and fails when two outputs of a family disagree. A field is compared within the object that holds it (`repos[].project`), at any depth, and each entry of `multirepos` also as the multirepo `show` prints at the top level. Comparing whole paths was discarded: `multirepos[].repos[].project` and `repos[].project` never meet, so it missed the very clash this change corrects. `null` has no type, so the test also fails when a sample leaves `null` or an empty list where another output has a value, since that would hide a clash. There are two families:

- *multirepo*: every function that builds a JSON object in the `Multirepo*.kt` files. The test looks them up in the compiled classes and fails when one has no sample, so a new command can't be left out.
- *worktrees*: `status`, `overlap` and `base`, the commands that read worktrees. Each worktree `status` and `overlap` list is also compared with the one `base` prints at the top level.

A test for every command was discarded as disproportionate: `CommandJson.kt` has some fifty builders, and a sample with every field of each needs most of the models of `core`. Unrelated commands may also use one name for different things.

**Exceptions of the barrier.** Two clashes are published in 1.4.1 and stay: `agent` is an object in `show` and a string when `open` opens the multirepo's agent, and `failures` is an object in the group `status` and a list in the group `clean`. The list must match the clashes found exactly, so one that is corrected has to be removed from it.

**Barrier: every `Unknown` has a label.** The `when` over the sealed type already stops one without a label from compiling. A test adds what the compiler can't see: the samples cover every subtype, no two share a label, labels are lowercase words with hyphens and both guides name each one.

## Risks / Trade-offs

- [Someone already reads `multirepo list` from a build of `develop`] → Nothing in this repository does, and no published version has it.
- [A pull request that only edits the guides doesn't run the tests that read them] → Known and separate from this change; the next pull request with code finds it.
- [The samples are written by hand] → The checks on empty fields and on missing builders catch a sample that falls behind.
