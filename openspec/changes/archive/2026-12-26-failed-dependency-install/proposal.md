# Proposal

## Why

When the first install of a worktree's dependencies ends with an error and leaves part of the folder, the next provisioning takes the folder as present and never finishes the install (#516). The failure is reported once and then hidden: the worktree looks ready with half of its dependencies.

## What Changes

- A dependency folder left by a failed creation doesn't count as present, whether it was the first attempt or a later one. The next provisioning creates it again.
- A failed creation that leaves no folder records nothing, so a folder the user installs by hand afterwards is left alone.
- Interrupted installs (killed, cancelled) keep behaving as they do.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `repository-provisioning`: "An interrupted dependency install runs again" also covers an install that ends with an error.

## Impact

- `core`: `DependencyFolders` and the clone steps of `PrepareNodeDependenciesUseCase` and `PrepareCocoaPodsUseCase`. The Python provider changes through `DependencyFolders` only.
- Docs: `docs/architecture/domain.md` and `docs/guide/providers.md`, with their translations.
- No setting, command, output or file format changes.
