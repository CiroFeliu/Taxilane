# Design

## Decisions

### The repair doesn't depend on agents

The notice shows when any of Taxilane's hooks are in the user settings and the command needs repair. Whether an agent's state is known says nothing about it: Herdr reports states of its own while the hooks fail. Without hooks there is nothing to repair for, and the suggestion to install them already offers it.

Outdated hooks count too. They run the same command, and an update that changes the hooks at the same time would otherwise hide the repair from everyone who updates. The repair goes first, since updating the hooks needs a working command.

Discarded: also showing it on Windows for agents with a state. It would still miss a machine with no agent running, which is the usual case when the app opens after an update.

### Another command on the PATH

The state describes the launcher the app installed, but the hooks run the first `taxilane` their shell finds. When the app's one fails, `CommandLineTool` also looks in the other folders of the `PATH`, on Windows only for the names Git Bash runs. If there is one, the hooks are usable: the notice doesn't show and the hooks' check passes, while the command's own check still fails and Preferences still offers the repair.

### A dismissal of its own that ends with the repair

`claudeHooksRepairDismissed` is stored next to `claudeHooksNoticeDismissed`. It is forgotten as soon as the command is read without needing repair, so dismissing one failure doesn't hide the next. If the settings can't be written then, the status stays and the error shows in Preferences. Both dismissals have the same shape, `NoticeDismissal`, which `ClaudeHooksState` receives twice.

Discarded: a notice that can't be dismissed, because someone may keep a broken command on purpose. Also discarded: a permanent dismissal, which is how the installation notice hid the repair.

### Incomplete is a state, not a flag

`CommandLineToolState` gains `INCOMPLETE` and `BROKEN` keeps meaning that the app it points to is gone. The state already reaches the hooks' finding and every text, and the compiler points at each `when` that has to tell them apart. `needsRepair` covers both where the action is the same.

A launcher that doesn't name its runtime, a shell script left alone, and two scripts that run different installs are incomplete: none of them points to a missing app.

Discarded: a `reason` field next to `BROKEN`, which every text could forget to read, as happened here.

### The smoke test recreates 1.4.1's files

After the other checks of the installed app, `smoke-windows.ps1` deletes the shell script, writes the `taxilane.cmd` 1.4.1 wrote, marks the installation notice as dismissed and starts the app again in its smoke-test mode. The hooks are the same in both versions, so they stay. The report gains `hooks.repairSuggested`, read before anything is repaired, from the same property the notice uses.

Discarded: installing the published 1.4.1 and updating it. `Release candidate` packages version 0.0.0 outside a release branch, which Windows Installer refuses as a downgrade, and the check would depend on a download.

The notice itself isn't looked at on the runner, because the smoke-test mode opens no window. Interface tests cover that the property shows it with no agent detected.

## Risks

- Someone who removed the app but kept its hooks and command, and runs a development build, sees the notice with the manual steps, because that build can't repair. Dismissing it is enough.
- An older version that writes the settings keeps the new field, since unknown settings survive a change.
