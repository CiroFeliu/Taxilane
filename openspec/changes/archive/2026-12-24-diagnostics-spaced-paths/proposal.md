# Proposal

## Why

The diagnostics log and the report replace a path only up to its first space. An error about `/Volumes/Acme Work/main-repo` is written as `<path> Work/main-repo`, so the names of folders, and through them of clients or projects, reach a report the user pastes into a public issue. Only the Herdr plugin's folder is hidden whole today.

## What Changes

- A path with spaces is hidden whole in the log and in the report: macOS, Linux and Windows paths, network shares (`\\server\share`) included.
- Where free text doesn't show where a path ends, more is hidden rather than less: words after a path that Taxilane doesn't recognise as part of the sentence go with it.
- Paths Taxilane knows are hidden exactly, whatever words they hold: the home folder and the saved projects' folders everywhere, and every path of the installation check in the report.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `local-diagnostics`: absolute paths with spaces are replaced whole, and the requirement says how the end of a path is decided.

## Impact

- `core`: `Redactor`, a new path finder next to it, `DiagnosticReport` and the paths of an installation finding.
- `desktopApp`: the redactor's wiring moves out of `AppContainer`.
- Docs: the diagnostics section of `docs/guide/desktop-app.md`, and the roadmap, with their Spanish translations. The roadmap also drops the point of #443, completed by #448.
- Entries already in the log aren't rewritten, but the report redacts its installation section only, so an old entry keeps what it was written with until it rotates out.
