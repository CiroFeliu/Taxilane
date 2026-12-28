# Spec Delta

## MODIFIED Requirements

### Requirement: A new session starts clean
When Claude Code's `SessionStart` hook runs inside a Herdr pane for a session that starts, Taxilane SHALL start, in the background, the clear of what it reported to that pane, so a label an earlier session left doesn't show on the new one. A `source` of `compact` continues a live session, and Taxilane SHALL leave the pane as it is. Any other `source` (`startup`, `resume`, `clear`, `fork`, an unknown one) or none SHALL count as a session that starts.

#### Scenario: Claude started again in a pane
- **WHEN** a session crashed in pane `w1:p1` leaving `claude · done`, and the user starts `claude` there again
- **THEN** Taxilane clears the pane when the new session starts

#### Scenario: Conversation cleared
- **WHEN** a session shows `claude · done` in pane `w1:p1` and the user runs `/clear`, so `SessionStart` arrives with `source` `clear`
- **THEN** Taxilane clears the pane

#### Scenario: Conversation compacted
- **WHEN** an agent works in pane `w1:p1` and its conversation is compacted, so `SessionStart` arrives with `source` `compact`
- **THEN** Taxilane starts no clear and the pane keeps what it showed

### Requirement: Stale Herdr reports are dropped
Each report and clear Taxilane sends to a Herdr pane SHALL carry a sequence Herdr uses to drop older reports from Taxilane: the time Taxilane's hook started handling the event, taken before any other work of the hook, plus one for the state a watch reports after it.

#### Scenario: A slow report arrives after the session ended
- **WHEN** the background report for a `Stop` reaches Herdr after the clear for the `SessionEnd` that followed it
- **THEN** Herdr ignores the report and the pane stays cleared

#### Scenario: A slow hook of an older event
- **WHEN** the hook of a `Stop` takes 5 seconds, and 2 seconds in a `UserPromptSubmit` arrives whose hook reports at once
- **THEN** the report of the `Stop` carries a lower sequence than the one of the `UserPromptSubmit`, and Herdr keeps the agent working

## ADDED Requirements

### Requirement: A newer report takes over the watch
When a report of a session starts a watch while an earlier report of the same session is still watching its pane, the earlier watch SHALL stop within about 5 seconds and report nothing, also when both reports show the same state and when the pane moved in between. For a session Herdr doesn't name, the pane stands for it. Only the newest watch SHALL go on listing processes and SHALL report the state that follows.

#### Scenario: A second Stop with the shell still running
- **WHEN** a `Stop` reported `claude · in background` to a pane, and another `Stop` of the same session arrives while the background shell still runs
- **THEN** the second report shows `claude · in background` with its own sequence, the first watch stops, and once the shell finishes Taxilane reports `claude · done` once, with the second report's sequence plus one

#### Scenario: The pane moved between two Stops
- **WHEN** a `Stop` reported `claude · in background` to pane `w1:p1`, the pane is moved and becomes `w2:p1`, and another `Stop` of the same session arrives while the shell still runs
- **THEN** the first watch stops and only the second one reports `claude · done` to `w2:p1`

#### Scenario: The watch file can't be read or written
- **WHEN** Taxilane can't read or write the file that names the newest watch of a session
- **THEN** each watch goes on as if no newer one existed, and the hook reports as before

### Requirement: The Claude Code process is recognised by its executable
Taxilane SHALL take a process for Claude Code when its executable is named `claude` or `claude.exe`, or when it is a file of a folder `versions` inside a folder `claude`, which is how Claude Code's native installation is reported on Linux (`~/.local/share/claude/versions/<version>`). The same rule SHALL decide which process a hook's session belongs to, whether a hook runs nested in another Claude Code session, and whether a registered Claude session is still alive.

#### Scenario: Native installation on Linux
- **WHEN** a hook runs under a Claude Code process whose executable reads `/home/dev/.local/share/claude/versions/2.1.50`
- **THEN** Taxilane finds that process as the session's, so its background shells are followed and `in background` is shown while they run

#### Scenario: Windows executable
- **WHEN** a hook runs under a process whose executable is `C:\Users\dev\.local\bin\claude.exe`
- **THEN** Taxilane finds that process as the session's

#### Scenario: Another program
- **WHEN** a hook runs under a shell started by `/usr/bin/zsh` with no Claude Code process above it
- **THEN** Taxilane finds no Claude Code process and reports without one

### Requirement: A turn whose shells can't be listed is done
When listing the processes fails as a turn ends with no subagent running, Taxilane SHALL report `done`, since nothing says a background shell runs. A listing that fails later, while a pane is watched in background, SHALL keep the label, as before.

#### Scenario: No process listing on the machine
- **WHEN** a `Stop` arrives on a machine where the processes can't be listed, such as Windows
- **THEN** Taxilane reports `claude · done` and starts no watch
