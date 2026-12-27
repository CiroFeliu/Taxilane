# Design

## Context

See proposal.md for the motivation. Both surfaces open groups through `OrcaAgentRunner`, which `AgentRunnerFactory` already gives the held device lookup. The runner passes it to `OpenWorktreeInOrcaUseCase` but not to `OpenGroupInOrcaUseCase`, which has no parameter for it and builds the member's use case without it.

Why no barrier caught it: #521 stopped the surfaces from assembling runners, and #522 removed the defaults of ports, launchers and runners, leaving the use cases out on purpose. `USE_CASE_DEFAULT_EXCEPTIONS` still lists `OpenGroupInOrcaUseCase` with 3 defaults and `OpenWorktreeInOrcaUseCase` with 4: the shell and the device lookups.

The command line's text already names a shown physical device for a group's member, since it shares `openingLine`. The group's JSON is built apart and has no such field.

## Goals / Non-Goals

**Goals:**
- A device lookup left out when opening in Orca is a compile error, for a worktree and for a group.

**Non-Goals:**
- The messages about skipped devices, which #542 changes. With a phone held and the simulator booted, a group's member now gives the same message a single worktree gives today.
- The defaults of `ShowEmulatorInOrcaUseCase`: a path comparison and a timeout, neither of which switches anything off.
- The arguments of the use cases' `invoke`.

## Decisions

### The group's use case takes the lookup, with the runner's signature

`OpenGroupInOrcaUseCase` gains `heldPhysicalDevice: suspend (String) -> String?`. It needs no project config, unlike the other two lookups, because leases are kept per machine and found by worktree path. The runner passes the lookups by name, since the emulator's and the simulator's have the same type and could be swapped unnoticed.

- Discarded: the runner giving the group a function that opens one member. It would leave a single place that passes the lookups, but reshapes the use case and its tests while #542 works next to it. Required parameters already prevent the mistake.

### Barrier: both use cases leave the exception list

Every constructor default of the two use cases is removed, with their entries in `USE_CASE_DEFAULT_EXCEPTIONS`. The existing rule then rejects any new default in them, and the ratchet rejects putting them back on the list. No new rule is needed.

- Discarded: removing only the lookups' defaults and lowering the counts to 1 for the shell. Forgetting the shell would write a command for the wrong one, the same kind of mistake.

### The group's JSON gets the field only for Orca

`physicalDevice` goes next to `devicesSkipped`, inside the block that is only written for Orca, with the name the JSON of one worktree uses.

## Risks / Trade-offs

- [Conflicts with #542, which works on the same area] → No text of the skipped devices is touched. Whoever merges second brings `develop` in and runs the whole suite.
- [Only tests with fakes check it; Orca isn't run] → Manual check by the maintainer, listed in tasks.md. The command sent to Orca is the one already sent for one worktree.
- [`adb` may be read once per member] → The ledger is the one a single opening uses, and members open one after another.
