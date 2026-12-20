# Design

## Decisions

- **Keep the rehearsal document, for demos.** A confusing message costs more in front of an audience than in a release, where it's fixed in the next one. Deleting the document was discarded for that reason.
- **No screenshots reviewed on each release candidate.** Driving the packaged app's interface on hosted macOS runners is fragile, and it would only catch looks and wording.
- **The rule is written, not enforced.** Whether a bug shows only in the installed app is a judgement made in its fix, so no test can check it. It goes in `AGENTS.md`, which every change reads, and in the release process.

## Risks

- A failure the smoke test doesn't look for reaches users. Its fix then adds the missing check.
