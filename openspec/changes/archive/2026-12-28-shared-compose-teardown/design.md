# Design

## Context

See proposal.md for the motivation. `WorktreeComposeTeardown.projectNamesOf` collects the name derived from each removed worktree's folder plus the names the registry holds for it, and takes all of them down. `leftoverProjects`, which lists what removed worktrees left behind, already skips names owned by an existing worktree or recorded by another repository; the teardown never got that check.

The check alone isn't enough for a fixed name. `ComposeProjectRegistry.record` replaces the entry of a project, so for a project shared by several worktrees the registry only knows the last one that recorded it. Removing that worktree looks like removing the project's only user.

`compose-projects.json` already stores, per repository, a list of `{ project, worktreePath }` pairs. Nothing in the format limits a project to one pair; only `record` does.

## Goals / Non-Goals

**Goals:**
- A removal never takes down a project, or removes a resource, that another existing worktree or another repository uses, from every surface that removes worktrees.
- The user is told what was kept and why.
- A shared project is still taken down when its last user is removed.

**Non-Goals:**
- `taxilane clean` without `--yes` still lists the projects named after its candidates, including one that the removal would then keep.
- The desktop app shows nothing new: a kept project isn't a problem to report.
- `leftoverProjects` keeps treating every name recorded by another repository as in use, also when that repository's worktree is gone.

## Decisions

- **The registry keeps one entry per project and worktree.** `record` adds the pair and no longer drops the project's other worktrees; `drop` still removes every entry of a project. Files written by earlier versions are read as they are, and an earlier version reads the new ones too, since the format is the same. Alternative: a new format with a list of worktrees per project. It needs a migration and says nothing the list of pairs doesn't.
- **A project is in use here when an existing worktree other than the removed ones has it recorded, or is named after it.** The teardown asks Git for the worktrees left after the removal, as a function it receives from `RemoveWorktreeUseCase` and `CleanUpWorktreesUseCase`. A recorded worktree that no longer exists doesn't count, or a worktree deleted outside Taxilane would keep its project alive forever. When the list can't be read, every recorded worktree other than the removed ones counts as existing: keeping a project by mistake costs a `taxilane compose down`, taking one down by mistake costs someone's containers. Alternative: check that the folder exists. A folder can outlive its worktree, and Git is what the rest of the Compose listing goes by.
- **A project another repository recorded is kept**, as `leftoverProjects` does. The teardown can't list another repository's worktrees cheaply, so it doesn't check that the recording worktree still exists.
- **The removed worktree's entries for a kept project are forgotten** (`ComposeProjectRegistry.forget`). Without this, two repositories sharing a name would each see the other's entry forever and neither removal would take the project down. An entry for a project that was taken down stays until its resources are gone, as before, so its volumes are still listed as leftovers.
- **A project whose compose files are inside another existing worktree is kept too**, since Docker says where each project was last started from. It covers registries written before this change, which know only one worktree per project, whenever the project was last started from a worktree that stays. The file's owner is the innermost worktree that contains it, so a removed worktree inside the main checkout doesn't count as the main checkout's.
- **Paths are compared by their real path** (`canonicalKey`), because the registry holds the path under the configured worktrees folder and Git lists real paths; through a linked folder the two differ.
- **A repository whose folder is gone doesn't count as another repository**: the JSON registry leaves its names out of the ones recorded elsewhere. A repository that was moved would otherwise collide with its own old entries and keep every project forever.
- **The entries are forgotten before Docker is asked anything**, so a removal with Docker stopped doesn't leave an entry that keeps the project alive for the other repository.
- **Kept projects are reported only when Docker knows them**, as a running or stopped project or through a labelled resource. With a fixed name every removal would otherwise say it kept a project that was never started.
- **`ComposeDownReport` gets `kept`**, a list of name and reason (`ANOTHER_WORKTREE`, `ANOTHER_REPOSITORY`). It travels to every surface with the report they already read. The command line prints `kept Compose project <name>: another worktree still uses it` or `… another repository uses the same name`, and the JSON has `composeProjectsKept` with `{ name, reason }`, reason `another-worktree` or `another-repository`.
- **The JSON of the teardown moves out of `CommandJson.kt`**, which is at its cap, to the file that holds the teardown's text. `CleanJson` takes the down report instead of the list of names, so `TaxilaneCli.kt`, also at its cap, doesn't grow.

## Risks

- Registries written before this change know only the last worktree of a shared project. The others are recorded again the next time their environment is resolved or their services are started. Until then, removing that last worktree still takes the project down when it was also the one that started it last.
- One more `git worktree list` per removal that takes Compose down.

## Barrier

- `ComposeProjectRegistryContract` runs the same scenarios on the JSON adapter and on the fake: several worktrees per project, forgetting one of them, dropping the project, names recorded elsewhere. The fake can't go back to one worktree per project without the adapter's tests saying so.
- Tests for both cases of the issue in `WorktreeComposeTeardown`, in `taxilane remove`, in `taxilane clean` and in the `worktree-remove` hook.
