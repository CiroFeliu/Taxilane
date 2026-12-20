# Design

## Context

Known multirepos live in `~/.taxilane/multirepos.json` (see the `multirepo-groups` spec, "Know the multirepos of the machine"). `ResolveMultirepoUseCase.listing()` already reads it into `KnownMultirepos` (available and unavailable), and `doctor` and the desktop app use it. The CLI's `multirepo` handler resolves a multirepo from the working directory before any action except `init` and `trust`. `TaxilaneCli.kt` is at its length cap (3305 of 3307) and `CommandJson.kt` near its own (945 of 948).

## Goals / Non-Goals

**Goals:**
- A documented, read-only command that tells a client which registered projects belong to which multirepo, from any directory.

**Non-Goals:**
- Changing `project list --json`, `multirepo show` or the desktop app.
- Group state, bases, agents or shared variables in the listing: `multirepo show` and `status` in the multirepo folder already give them.

## Decisions

- **`taxilane multirepo list --json` rather than a `multirepo` field in `project list --json`.** The listing starts from the multirepos, so it also covers repositories that aren't registered as projects, unapproved multirepos and known multirepos that can't be read, none of which a per-project field can show. It sits next to `multirepo show`, whose JSON uses the same `name`, `path`, `approved` and `repos[].alias`/`path`. A client groups projects by matching `repos[].project` with `id` in `project list --json`. Discarded: the `multirepo` field in `project list --json`. It would need a lookup per project, would say nothing about repositories without a project or multirepos that can't be read, and would mix two registries in one command.
- **`project` is the project's id, `null` when none.** The id is what `project list --json` exposes as the stable key; the path match uses the same directory comparison `multirepo show` uses for its `project` flag.
- **Unapproved multirepos are listed, with `approved`.** They are known to Taxilane and the client decides what to do with them; hiding them would make a freshly cloned multirepo invisible until trusted.
- **Unreadable multirepos go to a separate `unavailable` list**, reusing the reason labels of `forgottenMultirepoJson` (`folder-unreachable`, `declaration-missing`, `invalid-declaration`), so the vocabulary matches `multirepo trust --revoke`'s JSON. The command still exits with 0: it reports, and `doctor` is the check that fails.
- **A declaration that parses but breaks the declaration rules is unavailable.** `listing()` only parses each declaration, so a new `ResolveMultirepoUseCase.validatedListing()` runs `validateDeclaration` on each readable one and moves failures to `unavailable` as `invalid-declaration`, with the rule as `detail`. Otherwise a client would group projects under a multirepo every other command refuses. It doesn't check that each repository exists, which is `doctor`'s job.
- **Text output is escaped.** Aliases, paths and details can come from a declaration nobody approved yet, so every printed line goes through the same escaping of control characters as `trust` and `init`, now a shared `printable` in `cli`.
- **Code placement.** The parser gets a `MultirepoAction.ListAll` (`List` would shadow Kotlin's `List`). The handler and its JSON and text go in a new `cli/.../MultirepoListCommand.kt`; `TaxilaneCli.multirepo` only gets one dispatch line before it resolves the working directory's multirepo, so no length cap is raised.

## Risks / Trade-offs

- [The same repository path registered by two projects] → `project` takes the first match, as `multirepo show` does; the project registry already rejects two projects for one base repository.
- [Reading every declaration on each call] → the registry holds a handful of entries and `doctor` already does the same; no cache.
