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
- **A compose file inside the removed worktree settles it, and elsewhere only files that exist count.** A project with a file in the removed worktree and an override in the main checkout is the removed worktree's and is taken down; that file isn't asked to exist, because the teardown runs after the folder was deleted. Anywhere else a file that no longer exists says nothing: with worktrees inside the main checkout, the file of a worktree removed earlier would look like the main checkout's and keep the project forever, and a value such as `-` would resolve against the current folder. The checks that ask the file system (`pathExists`, `folderIsGone`, `canonicalFileKey`) live in `domain/model/FileEvidence.kt`, next to `SameDirectory.kt`, which already reads the file system to resolve real paths and has no room for more functions. That file is listed in `DOMAIN_SYSTEM_ACCESS_EXCEPTIONS` for `java.nio.file`: the questions are the same kind `SameDirectory.kt` asks, and a port for them would have to reach every caller of the teardown.
- **A project kept this way is recorded for the worktree that owns the file, and the removed worktree's entry is forgotten.** Otherwise the entry of the removed worktree stays, `leftoverProjects` lists the project as left behind and `taxilane compose down` stops the other worktree's containers. Alternative: only forget the entry. The project would then be unknown to the registry and stay up after its real user is removed.
- **When the worktrees can't be listed, a project with an existing compose file outside the removed worktrees is kept**, in line with counting every other recorded worktree as existing. No owner is known, so nothing is recorded for it and the removed worktree's entry stays: the project is listed later as left behind, where taking it down is a step the user asks for. Alternative: forget the entry. Nothing would know the project any more.
- **A compose file's owner is found from the real path of its folder, not of the file.** A file Taxilane linked into a worktree from the main checkout would otherwise resolve to the main checkout, and the project would be recorded for it and kept forever.
- **A worktree Git lists as prunable isn't one of the worktrees left when its folder is gone and the folder that held it is still there** (`folderIsGone`, the same evidence asked of a repository). Git also marks as prunable a worktree on a volume that isn't mounted, and that one may still use the project.
- **The listing of what removed worktrees left behind goes by the same worktrees**: a prunable worktree whose folder is gone doesn't own a project there either, or the volumes of a project the teardown just took down would stay hidden until Git prunes the worktree.
- **A file that can't be reached counts as existing** (`notExists`, as for folders): permissions that hide the compose file of another worktree must not take its project down.
- **Only the removed worktree's own entries are forgotten after a clean teardown**, not every entry of the project, so a worktree that records the name while Docker is being asked keeps its entry.
- **A project taken down with no resource left is dropped from the registry.** Before, only a removed resource dropped its entry, so a project that left nothing kept one, and another repository using the same name later would keep its own project because of it.
- **When `release` fails, the teardown falls back to reading what other repositories record.** A registry that can be read but not locked or written must not turn into "recorded nowhere else", which would take another repository's project down.
- **Paths are compared by their real path** (`canonicalKey`), because the registry holds the path under the configured worktrees folder and Git lists real paths; through a linked folder the two differ.
- **A repository whose folder is gone doesn't count as another repository**: the JSON registry leaves its names out of the ones recorded elsewhere. A repository that was moved would otherwise collide with its own old entries and keep every project forever. It is gone only on evidence: the folder is known not to exist (`notExists`, which is false when permissions hide the answer) and the folder that held it is still there. A repository on a volume that isn't mounted, or behind a folder that can't be read, still counts, since taking its project down could delete its volumes.
- **Forgetting the removed worktree's entry and reading what other repositories record is one step under the registry's lock** (`ComposeProjectRegistry.release`). It forgets the given entries whose project another repository records and returns the names recorded elsewhere. As two separate steps, two repositories removing the last worktree of a shared name at once would each see the other's entry, keep the project and forget their own, leaving it running with no record. With `release` the second one finds the name recorded nowhere else, keeps its entry and takes the project down.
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
- The contract battery also runs `release` on both: it forgets only what another repository records, and of two repositories releasing the same name the second keeps its entry.

## Left out after review

- A repository deleted or moved together with the folder that held it still counts as another repository, since nothing tells it apart from one on a volume that isn't mounted. Its entries keep a project of the same name until they are removed by hand; keeping by mistake costs a `taxilane compose down`.

- `canonicalKey` lowercases paths on every Mac, so on a case-sensitive APFS volume two worktrees whose paths differ only in case are taken for the same one. It is the criterion of `SameDirectory.kt` for the whole project, not of this change, and changing it means asking the volume instead of the operating system's name.
