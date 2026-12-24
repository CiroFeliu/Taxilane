## ADDED Requirements

### Requirement: A project's worktrees are never another repository's
Listing a project's worktrees SHALL fail, naming the project's folder, when that folder isn't a Git repository but is inside another one, instead of returning the worktrees of the repository around it. It applies to the desktop app, to `taxilane` and to the repositories of a multirepo.

#### Scenario: Folder without its own repository
- **WHEN** the worktrees of `~/projects/product/app` are listed, its `.git` was deleted and `~/projects/product` is a Git repository
- **THEN** the listing fails saying that no Git repository was found at `~/projects/product/app`

#### Scenario: Submodules and symbolic links
- **WHEN** the project's folder is a submodule's working tree, or a symbolic link to a repository
- **THEN** its own worktrees are listed as before
