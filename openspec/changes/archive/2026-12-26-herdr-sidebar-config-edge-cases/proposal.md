# Proposal

Issue: #518

## Why

Two states of Herdr's `config.toml` make the sidebar colours end badly. When the file can't be written, such as a link to a file managed by Nix or home-manager, every state report asks Herdr to reload, fails to write and tells nobody. When Herdr already rejects the config for an unrelated error, Taxilane blames its own layout and gives the colours up for good, even after the user fixes the config. Both were reproduced with tests against 1.5.0's code.

## What Changes

- A config that can't be written is detected before asking Herdr anything. It is recorded once in the diagnostics log, and later reports neither reload nor write. If it becomes writable, the next report adds the colours.
- A config Herdr rejects before Taxilane touches it is left as it is and without a mark. The colours are added at the first report after the user fixes it.
- A layout Taxilane takes back is only given up for good when Herdr doesn't reject the config without it, so an unrelated error that appears during the trial isn't blamed on the layout either.
- Barriers: a regression test for each case and a file manager contract scenario for the new check.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `herdr-integration`: what happens with a config that can't be written and with one Herdr already rejects.
- `test-double-contracts`: the file manager battery covers whether a path can be written.

## Impact

- `core`: `HerdrSidebarColors`, a new query in the `FileManager` port with its adapter and fakes, and `NotificationSetup`, which exposes the diagnostics log it already creates.
- `cli`: the wiring in `HerdrStateHook.kt`.
- `HerdrClient`, its adapter and its fake don't change.
- Docs: `agents`, in both languages.
