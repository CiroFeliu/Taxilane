# Design

## Context

Two use cases write these files: `ClaudeCodeHooks` (`settings.json`) and `AgentInstructionsBlock` (instructions). `MachineUninstall`, the legacy migration, the `hooks` and `guide` commands and the app's Settings go through them. Both call `FileManager.writeText`, which replaces a link with a file. `writeTextThroughLink`, `canWriteThroughLink` and `isInside` already exist, from Herdr's `config.toml` and local file provisioning.

Read in the current code:

- `writeText` only replaces a link in the last component. With a linked `.claude` folder, the write already lands outside the repository.
- `readText` answers null for a missing file, a broken link, a file without permission and one that isn't UTF-8 alike. Both use cases take null as empty text, so installing replaces the file.
- `writeTextThroughLink` replaces a broken link with a file. `HerdrSidebarColors` avoids it by not calling it.
- `NioFileManager.isInside` answers no for a broken link, and `InMemoryFileManager` answers yes when the link itself is inside the root.
- The migration writes the settings of every registered repository, not only the current one.

## Goals / Non-Goals

**Goals:**

- One place decides whether an agent's file can be changed and writes it.
- A caller can't change a repository's file without saying which working tree it belongs to.

**Non-Goals:**

- Status and preview keep reading through links, as the agents themselves do.
- Other files written in a repository: `.taxilane.json`, the environment file (which has its own check) and the sample of the tour.
- New fields in the `--json` documents.
- Reporting a broken or read-only link in `taxilane doctor` or `hooks status`.

## Decisions

**The scope is a type, not a guess.** A sealed `AgentFile` in `domain/model` is either `UserFile(path)` or `RepositoryFile(path, workingTree)`. Every function that previews a change or writes takes one, so forgetting the working tree doesn't compile. `status` and `hasLegacyHooks` only read and keep taking a path. Discarded: an optional parameter, which leaves the unsafe case as the default; and deducing the scope from the nearest `.git`, which would refuse the links of someone who versions `~/.claude` or their home folder.

**`guide --file` is the exception that does look for `.git`.** The path says nothing about who owns the file, so the nearest ancestor with a `.git` entry makes it a repository file, and without one it is a user file. The real folders are looked at as well as the typed ones, because a shortcut can hide the repository that holds the file; when both give a working tree, the file has to stay inside the two. Discarded: trusting it because the user typed it, since they may not know the file is a link.

**A link that leads outside is refused, not replaced.** Replacing it, as today, copies the content of a file outside into the repository, where it can be committed. Discarded for that reason, and because it breaks the link without saying so.

**The limit is the working tree, not the repository.** Taxilane itself can link a worktree's local files to the main checkout. Following that link would change the main checkout from a worktree, which the `--project` specs exclude. The error names the target, so the user can run the command there. Discarded: allowing the main checkout.

**`.git` counts as outside.** Git lets a repository contain a link to a path in its own `.git`. The check looks at the real path from the working tree down: no segment is `.git`, and no folder on the way has a `.git` entry, since that would be a nested worktree or repository.

**`AgentFileEditor` checks and writes.** An internal class in `domain/usecase` with `check(file)` and `write(file, text)`, where `write` checks again just before `writeTextThroughLink`. The order gives each case its own reason: broken link, outside the working tree, unreadable, read-only. The previews of a non-empty change call `check`, so the command line and the app fail before asking. An empty change never checks.

**The uninstall lists the problem next to its item.** Its preview runs the same check, so the command line and the app say before asking what will stay. Discarded: refusing the whole uninstall, which would leave no way to remove the rest.

**One typed error with a sealed problem.** `AgentFileFailure(problem)` in its own file, like `CustomPoolFailure`, because `WorktreeError.kt` is at its cap. `AgentInstructionsBlock.install` and `uninstall` start returning `Result`.

**`FileManager.realPath(path)` answers where a file ends,** or null when it doesn't exist. It names the target in the confirmation, the error and the files to commit. For the last one the path is rebuilt from the working tree's own path, so a root that is itself under a link doesn't show another prefix. Discarded: the existing `canonicalPath`, which touches the disk behind the port and can't be tested with the in-memory fake.

**`InMemoryFileManager.isInside` is corrected** to answer no for a broken link or a loop, with contract scenarios for it.

**The barrier is the type and the contract battery.** The compiler asks for the scope, and the scenarios run on real files and in memory. An architecture rule on `writeText` would add nothing: these two classes stop calling it.

**`TaxilaneCli.kt` gives up the guide block commands.** It has 3088 lines of a 3090 cap. They move to `GuideBlockCommands.kt` with their behaviour unchanged, and the cap goes down to the new length.

## Risks / Trade-offs

- [A regular read-only `settings.json` was replaced and is now refused] → It is what a read-only file asks for. The error says which file.
- [A worktree whose `AGENTS.md` links to the main checkout had its link replaced and now gets an error] → The error names the file to change in the main checkout.
- [At startup, the app can't rename ShogunAi hooks in a read-only linked settings file] → It is reported like any other failed step, and the file is no longer replaced.
- [Someone could change a link between the check and the write] → The write checks right before. Closing the gap completely needs system calls Java doesn't offer, and whoever can do it can already write in the repository.
- [An atomic replacement changes the target's inode, which breaks hard links] → As today, and as with Herdr's `config.toml`.
- [Another change in progress edits the hooks list in `ClaudeCodeHooks`] → This one only touches the functions that preview and write.
- [Creating links needs privileges on Windows, and an administrator can write read-only files] → Those tests on real files are skipped there; the in-memory ones always run.
