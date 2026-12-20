# Design

## Context

Checked on 2026-12-20: `develop` is the default branch and has neither branch protection nor rulesets, and the repository allows merge commits, squash and rebase.

`tests.yml` calls the reusable `test-suite.yml`, so a pull request shows `Tests / Linux`, `Tests / macOS`, `Tests / Windows` and `Tests / Static analysis`. Documentation-only pull requests (#445, #468) show only `Docs`, because `paths-ignore` skips the workflow.

How GitHub treats a required check:

| What was skipped | Result |
|---|---|
| The whole workflow, by a path filter | Stays pending and blocks the merge |
| A job, by its `if` | Counts as passed |
| A job that calls a reusable workflow, by its `if` | One check with the caller's name, none for the jobs inside (seen as `Smoke test` in #431) |

## Goals / Non-Goals

**Goals:** what is merged into `develop` has been tested with everything already there, and every pull request can meet that condition.

**Non-Goals:** a merge queue or leaving `develop` open (discarded in the issue); rules for `main`, `epic/**` or `release/**`; requiring `Docs`, which has its own path filter and the same problem; changing which files count as documentation.

## Decisions

### One required check, `Tests verdict`

A last job in `tests.yml` depends on the others and judges their results. The ruleset requires only that name.

Discarded: requiring the four existing checks. With the suite skipped, none of them would be reported (third row above), and the rule would have to change whenever a job is renamed or added.

### The verdict always runs

It uses `if: always()`. With `!cancelled()`, or with no condition, a cancelled or failed run would skip the verdict, and a skipped job counts as passed. It passes in two cases only: the scope job succeeded and the suite succeeded, or the scope job succeeded saying "documentation only" and the suite was skipped.

### A job decides the scope, with git

`paths-ignore` goes away. The scope job checks out the pull request's merge commit with its parents (`fetch-depth: 2`) and lists `git diff --name-only --no-renames HEAD^1 HEAD`: what the pull request changes on top of its base. `--no-renames` lists both sides of a move, so moving a source into `docs/` isn't documentation. An empty list runs the suite. Pushes and manual runs always run it, as today.

Discarded: a third-party path filter action (one more dependency with access to CI for a ten-line script), and the API's list of files (paginated, with a maximum).

### Scripts with tests, next to the workflow

`.github/tests/docs-only.sh` reads the list of files and `.github/tests/tests-verdict.sh` takes the three results. Each has its test script, as `.github/smoke/smoke-verdict.sh` does. The scope job runs both tests before using them, so a broken script fails the verdict. They don't go in `test-suite.yml`, which #469 is changing and releases use.

### A ruleset instead of classic branch protection

Both can require checks and an up-to-date branch. A ruleset can be disabled without losing its configuration, and can limit who bypasses it to pull requests.

The administrator can bypass it, only from a pull request (`bypass_mode: pull_request`), never with a direct push. It is the way out when GitHub gives no runner to a job, which has already happened with macOS on Apple Silicon. Discarded: no bypass at all, which leaves disabling the rule for everyone as the only way out. It is the maintainer's decision, to confirm when approving this plan.

It is turned on after the merge, with the maintainer's confirmation:

```bash
gh api -X POST repos/CiroFeliu/Taxilane/rulesets --input - <<'JSON'
{
  "name": "develop up to date",
  "target": "branch",
  "enforcement": "active",
  "conditions": { "ref_name": { "include": ["refs/heads/develop"], "exclude": [] } },
  "bypass_actors": [
    { "actor_id": 5, "actor_type": "RepositoryRole", "bypass_mode": "pull_request" }
  ],
  "rules": [
    {
      "type": "required_status_checks",
      "parameters": {
        "strict_required_status_checks_policy": true,
        "required_status_checks": [{ "context": "Tests verdict", "integration_id": 15368 }]
      }
    }
  ]
}
JSON
```

`15368` is GitHub Actions, so no other app can report the check. `5` is the administrator role; GitHub's reference doesn't list the role numbers, so it is checked by reading the ruleset back. To undo it, with the `id` the command returns:

```bash
gh api -X DELETE repos/CiroFeliu/Taxilane/rulesets/<id>
```

### How the existing flow fits

- **Merge commits**: the ruleset has no rule about the merge method or a linear history.
- **Updating a pull request**: the "Update branch" button or `gh pr update-branch <n>`, which merge `develop` into it.
- **Back-merge of a release**: its branch starts from `develop`, and is updated with a merge like any other.
- **Dependabot**: its pull requests run the suite without secrets, as today. They are updated with a `@dependabot rebase` comment, because Dependabot stops rebasing a branch once someone else pushes to it.
- **Epics**: steps aren't held. The epic's pull request to `develop` is, and the process already asks to merge `develop` into the epic first.

### The barrier

The rule itself is the barrier for the failure of the issue. The script tests are the one for the verdict: they cover every combination of results that must fail.

## Risks / Trade-offs

- [With several pull requests ready, each merge makes the rest update and run again, about 5 minutes each] → Accepted in the issue. A merge queue stays possible later: it would need the `merge_group` trigger.
- [A pull request whose base changes, by hand or when GitHub retargets it after deleting its base, keeps the verdict computed against the old base, since changing the base starts no run] → `branching.md` asks to run the workflow again before merging. Discarded: running on `edited`, which also fires on every title or body edit, cancels the run in progress and would replace a passing verdict with one from a run that tests nothing.
- [The suite starts some seconds later, after the scope job] → Accepted.
- [#469 edits the same paragraph of `release.md`] → Whichever is merged second resolves it; the edits are about different sentences.

## Migration Plan

1. Merge the pull request to `develop`.
2. Check on the first documentation-only pull request to `develop` that `Tests verdict` passes without running the suite. #468 no longer is one: it now carries the smoke test changes of #463.
3. Show the maintainer the command and the one that undoes it, and run it once confirmed.
4. Read the ruleset back, check that a pull request behind `develop` is reported as behind, and set #466 to Done.
