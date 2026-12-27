# agent-file-writes Specification

## Purpose

Lets Taxilane change the settings and instructions files of agents without breaking the links people keep to their dotfiles, and without a repository's link leading a write to a file outside it.

## ADDED Requirements

### Requirement: User files keep their links
When Claude Code's user settings, or Codex's or Gemini's user instructions file, is a symbolic link, every Taxilane operation that changes it (installing, updating and removing the hooks or the guide block, the migration from ShogunAi and the machine uninstall, from the command line or the desktop app) SHALL write the file at the end of the link, wherever it is and through any number of links, and SHALL leave every link as it was. The written file SHALL keep its permissions.

#### Scenario: Settings linked to a dotfiles repository
- **WHEN** `~/.claude/settings.json` is a link to `~/dotfiles/claude/settings.json` and the user runs `taxilane hooks install --yes`
- **THEN** the file in `~/dotfiles` has the hooks and `~/.claude/settings.json` is still a link to it

#### Scenario: Instructions linked to a dotfiles repository
- **WHEN** `~/.codex/AGENTS.md` is a link to `~/dotfiles/AGENTS.md` and the user runs `taxilane guide install --agent codex --yes`, and later `taxilane guide uninstall --agent codex --yes`
- **THEN** the block is added to and removed from the file in `~/dotfiles`, and the link is still there after both

#### Scenario: Chained links
- **WHEN** `~/.claude/settings.json` links to a file that is itself a link to a third one, and the hooks are installed
- **THEN** only the third file changes, and both links stay

#### Scenario: Linked configuration folder
- **WHEN** `~/.claude` is a link to `~/dotfiles/claude` and the hooks are installed
- **THEN** `~/dotfiles/claude/settings.json` has the hooks and `~/.claude` is still a link

#### Scenario: Machine uninstall
- **WHEN** the user settings are a link to a file with Taxilane's hooks and the user runs `taxilane uninstall --yes`
- **THEN** the hooks are gone from the linked file, its other content stays and the link is still there

### Requirement: Repository files never lead outside their working tree
When Taxilane changes a `.claude/settings.json` or an `AGENTS.md` of a working tree, it SHALL follow links, in the file or in the folders above it, only when they end inside that working tree and outside its `.git`. Otherwise it SHALL write nothing, neither at the end of the link nor in its place, and SHALL fail with exit code 1 naming the file and where it leads. Another working tree or repository SHALL count as outside, also when it is nested in this one.

#### Scenario: Link inside the repository
- **WHEN** a repository's `AGENTS.md` is a link to its `CLAUDE.md` and the user runs `taxilane guide install --project --yes`
- **THEN** `CLAUDE.md` has the block and `AGENTS.md` is still a link to it

#### Scenario: Link that leads outside
- **WHEN** a repository's `.claude/settings.json` is a link to a file outside the repository and the user runs `taxilane hooks install --project --yes`
- **THEN** the command exits with 1 naming both files, the file outside is unchanged and the link is still there

#### Scenario: Linked folder that leads outside
- **WHEN** a repository's `.claude` is a link to a folder outside it, with or without a `settings.json` in it, and the user runs `taxilane hooks install --project --yes`
- **THEN** the command exits with 1 and nothing is written in that folder

#### Scenario: Chain that leaves the repository
- **WHEN** a repository's `AGENTS.md` links to another file of the repository that is a link to a file outside it
- **THEN** installing the guide block with `--project` exits with 1 and changes nothing

#### Scenario: Link into the Git folder
- **WHEN** a repository's `AGENTS.md` is a link to its `.git/config`
- **THEN** installing the guide block with `--project` exits with 1 and changes nothing

#### Scenario: Worktree file linked to the main checkout
- **WHEN** a linked worktree's `AGENTS.md` is a link to the main checkout's and the user runs `taxilane guide install --project --yes` in that worktree
- **THEN** the command exits with 1 naming the main checkout's file, and neither file changes

#### Scenario: Worktree nested in the checkout
- **WHEN** the main checkout's `AGENTS.md` is a link to the `AGENTS.md` of a worktree in its `.claude/worktrees/`
- **THEN** installing the guide block with `--project` in the main checkout exits with 1 and changes nothing

#### Scenario: Nothing to change
- **WHEN** a repository's settings are a link that leads outside and already have every current hook, and the user runs `taxilane hooks install --project`
- **THEN** the command says they are already installed and exits with 0

#### Scenario: Repository migrated from ShogunAi
- **WHEN** a registered repository's settings with ShogunAi hooks are a link that leads outside it and the user migrates
- **THEN** that item is reported as failed with the reason, nothing is written for it, and the other items are migrated

### Requirement: Files given by path follow the rule of their place
A file given with `--file` to `taxilane guide install` or `uninstall` SHALL be treated as a repository file when a folder above it has a `.git` entry, taking the nearest one as its working tree, and as a user file otherwise. When the folders as typed and the real ones give different working trees, the file SHALL stay inside both.

#### Scenario: Shortcut into a repository
- **WHEN** the home folder is versioned, `~/shortcut` is a link to a folder of another repository, and that folder's `AGENTS.md` links to a file of the home folder outside that repository
- **THEN** `taxilane guide install --file ~/shortcut/AGENTS.md --yes` exits with 1 and changes nothing

#### Scenario: File given by path
- **WHEN** the user runs `taxilane guide install --file <path> --yes` for a link that leads outside the repository it is in
- **THEN** the command exits with 1 and changes nothing

#### Scenario: File given by path outside any repository
- **WHEN** the user runs `taxilane guide install --file <path> --yes` for a link that isn't in a repository
- **THEN** the file at the end of the link has the block and the link stays

### Requirement: Broken links are left as they are
When the file to change is a link whose target is gone, a chain that ends in a missing file or a loop, Taxilane SHALL NOT replace the link nor create its target, and SHALL fail with exit code 1 naming the link and its target.

#### Scenario: Dotfiles that moved
- **WHEN** `~/.claude/settings.json` is a link to a file that no longer exists and the user runs `taxilane hooks install --yes`
- **THEN** the command exits with 1 naming the missing target, the link stays and no file is created

#### Scenario: Loop
- **WHEN** `~/.codex/AGENTS.md` is a link that ends in itself and the user runs `taxilane guide install --agent codex --yes`
- **THEN** the command exits with 1 and the link stays

### Requirement: Files that can't be written or read are left as they are
When the file to change, or the one at the end of its link, can't be written, or exists and can't be read as text, Taxilane SHALL leave it as it is and SHALL fail with exit code 1 naming it and the reason. It SHALL say so before asking for confirmation. When there is nothing to change, a file that can't be written SHALL NOT be an error.

#### Scenario: Settings managed by Nix
- **WHEN** `~/.claude/settings.json` is a link to a read-only file and the user runs `taxilane hooks install`
- **THEN** the command exits with 1 saying that file can't be written, without asking, and the link and the file stay as they were

#### Scenario: Read-only file without a link
- **WHEN** the user settings are a regular read-only file and the user runs `taxilane hooks install --yes`
- **THEN** the command exits with 1 and the file is unchanged

#### Scenario: Instructions that aren't valid text
- **WHEN** an instructions file has bytes that aren't valid UTF-8 and the user runs `taxilane guide install --file <path> --yes`
- **THEN** the command exits with 1 and the file is unchanged

#### Scenario: Read-only file already up to date
- **WHEN** the user settings are read-only and have every current hook, and the user runs `taxilane hooks install`
- **THEN** the command says they are already installed and exits with 0

#### Scenario: Machine uninstall of a read-only file
- **WHEN** the user settings have Taxilane's hooks and can't be written, and the user runs `taxilane uninstall`
- **THEN** the list says next to that item why it can't be removed, before asking

#### Scenario: Desktop app
- **WHEN** the user settings can't be changed for any of the reasons above and the user activates "Install", "Update" or "Remove" in Settings
- **THEN** the app shows the reason in the app's language, opens no confirmation and writes nothing

### Requirement: The confirmation says where a link leads
Before writing a linked file, the text that lists the changes in `taxilane hooks` and `taxilane guide`, and the desktop app's confirmation, SHALL name the file at the end of the link next to the link. For a file without links the texts SHALL stay as they are.

#### Scenario: Linked settings
- **WHEN** `~/.claude/settings.json` is a link to `~/dotfiles/claude/settings.json` and the user runs `taxilane hooks install`
- **THEN** the text before the question names both paths
