# Design

## Context

See proposal.md for the problem. Two places decide whom a Herdr app terminal belongs to:

- `DetectRunningAgentsUseCase.attributedWorktree`: the deepest known worktree that contains the folder, unless a folder between it and the worktree's root has a `.git` entry.
- `HerdrAppAgentLauncher.matches`: any folder inside the checkout's, or exactly the checkout's when `exact` is set. `OpenWorktreeInHerdrAppUseCase` sets `exact` for the main checkout so the agents of worktrees nested inside it are ignored, which also drops the terminals in its plain subfolders.

The launcher doesn't know the project's worktrees, only the folder it opens.

## Goals / Non-Goals

**Goals:**

- The terminal a row shows is the one the click finds, for the main checkout and for any worktree.
- One function holds the rule about nested checkouts, used by detection and by the launcher.
- Opening the main checkout keeps ignoring the agents of worktrees nested inside it.

**Non-Goals:**

- Herdr and Orca: they match by workspace or worktree, not by this rule.
- The multirepo folder, which keeps its exact match in detection and in opening.
- Moving `DetectRunningAgentsUseCase`'s own `.git` check behind the file port.

## Decisions

- **A shared function for "a checkout lies between".** `hasCheckoutBetween(directory, isRoot, hasGitEntry)` in `domain/model` walks up from the folder until `isRoot` says the checkout's root is reached and tells whether any folder on the way has a `.git` entry. Detection calls it with its length comparison on canonical paths, as today; the launcher calls it with its own `inside` comparison, so it works on the paths the app reports without assuming they are canonical. Alternative discarded: letting the launcher receive the list of worktrees and call `owningWorktree`. It would thread the worktree list through the runner port and every caller for a result the `.git` walk already gives, since every worktree has a `.git` entry.
- **The main checkout stops being exact.** `OpenWorktreeInHerdrAppUseCase` asks for the terminals inside the folder for every checkout, and the launcher leaves out the ones under a nested checkout. Alternative discarded: keeping the exact match and only looking for the asked-for terminal outside it. The click would work, but "Open in Herdr app" without a terminal, and the command line, would still start a second agent next to the one the row shows.
- **The launcher takes `hasGitEntry` as a required parameter.** `AgentRunnerFactory` passes `ports.fileManager.exists` on the folder's `.git`. No default, so the cap of defaults of `HerdrAppAgentLauncher` stays at 3 and the launcher touches no file API.
- **The existing test of nested worktrees states its `.git` entry.** `opening the main checkout ignores agents of worktrees nested inside it` passed because of the exact match; it now says the nested folder has a `.git` entry, which is what makes it a worktree. Its assertions don't change.

- **The launcher walks the canonical path.** Detection resolves a terminal's folder before looking for a nested checkout, so the launcher does too, with a required `canonical` parameter the engine passes. A terminal reached through a link into a nested worktree is then left out by both.
- **The checkout's own folder goes first.** Now that subfolders count for the main checkout, an agent or a space in exactly the checkout's folder is chosen before one in a subfolder, so "Open in Herdr app" without a terminal and `--new` keep going where they went before.
- **The session reported is the one in the focused terminal's folder.** A Claude session is looked up in the terminal's folder, not the checkout's, so focusing an agent in a subfolder doesn't report the session of another agent at the root.

## Risks / Trade-offs

- [A main checkout that is also a multirepo folder (its workspace repository) is exact for the desktop app's detection, because the multirepo's search shares its path, but not when opening] → Left out: the use case doesn't know about multirepos, and telling it means passing the membership through the runner port. Only plain subfolders of such a folder are affected, since its member repositories have their own `.git`. A follow-up.

- [A terminal in a folder nested under a checkout whose `.git` entry can't be seen (deleted worktree folder) counts as the outer checkout's] → Same as detection today, so the row and the click still agree.
- [A repository nested in a worktree no longer counts as the worktree's when opening] → Detection already excluded it, so no row offered it; opening the worktree now starts its own agent instead of focusing the nested repository's.
- [One file check per folder level and terminal on each open] → A handful of `exists` calls, only for terminals inside the checkout.
