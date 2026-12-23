## Context

`ResolveRepositoryUseCase` returns a `Result`, and `ResolveMultirepoUseCase` turned every failure into `null` with `getOrNull()`. A `null` means "not a repository" when checking a declared repository and "no enclosing repository" when checking the folder, so a timeout produced a false answer in both places. The issue places the false `invalid-declaration` in `validatedListing()`; the regression tests show that listing took the timeout as valid, and that the false invalid came from `missingRepositories`, used by `validate` and `CheckMultireposUseCase`.

There were two public listings: `listing()`, which only parses, for the app, and `validatedListing()` for the CLI.

## Goals / Non-Goals

**Goals:**
- Only an answer from Git decides whether a folder is a repository.
- One public listing, so the CLI and the app can't disagree.

**Non-Goals:**
- Loading the sidebar's multirepos in the background.
- `ResolveMultirepoUseCase.invoke`, which still takes a failed read of the current directory as being outside a repository.
- Checking in the listing that the declared repositories exist: neither the CLI nor the app did, and `doctor` does.

## Decisions

**Only `RepositoryNotFound` and `BareRepositoryNotSupported` mean "no repository".** A private `repositoryAt` returns `null` for those two and throws anything else. `validate` and `at` then fail with the read's own error, already described in both languages. Discarded: matching only `TimedOut`, which leaves a Git that can't start as a false answer.

**`listing()` applies the rules and is the only public listing.** The parse-only one becomes private, for `known()`, `approved()`, `declaring()` and `unavailableAt()`: they run inside other operations, aren't `suspend`, and the operation validates what it acts on. Discarded: validating there too, which adds a Git call per known multirepo to most commands and makes a multirepo impossible to forget by its folder while Git doesn't answer.

**`MultirepoUnavailability.ReadFailed(detail)`, `read-failed` in JSON.** `InvalidMultirepo` is the only error that means an invalid declaration; everything else is a failed read. `JsonMultirepoSource` throws `LocalFileUnreadable` when the file can't be opened, so a permission problem isn't an invalid declaration either. Discarded: keeping the multirepo as available with a warning, which hides that its rules weren't checked and needs a third state in every client.

**The listing checks the multirepos at the same time, each within `CommandTimeouts.LISTING` (10 s).** The app loads the sidebar synchronously and already runs Git there for the workspace project, so `knownMultirepos` waits for the listing in `runBlocking`. With the 30 s of a Git read, one after another, a stuck Git could freeze the window for minutes. The limit is the same for the CLI, so both give the same answer. Discarded: loading it in the background, since `ShellViewModel` restores the last view from the loaded multirepos and is at its length cap; it's a change of its own.

**In the installation check a failed read is a warning.** `MultirepoProblem.ReadFailed(path, detail)` covers the declaration and the enclosing repository, and a declared repository that can't be read uses the existing `ListingFailed`, which already means that. Its groups aren't read, since listing them would wait for the same timeout again. Discarded: failing, because nothing says the multirepo is broken.

**Barrier.** The single public listing is the barrier for the disagreement: the parse-only one can't be called from outside. The regression tests cover the timeout in each place. No architecture test forbids `getOrNull()` on a `Result`, since most of its uses are right and its exceptions would outnumber what it catches.

## Risks / Trade-offs

- [On a very loaded machine the sidebar shows a healthy multirepo as unavailable until the next reload] → It says that it couldn't be read, not that it's invalid, and offers "Try again". Nothing is written: the entry, its approval and its agent stay.
- [The window can wait up to 10 seconds when Git is stuck] → Normally it's one `git rev-parse` per multirepo, at the same time. It's below the 30 s the workspace registration can already take there.
- [Without a working Git every multirepo is `read-failed`] → None of them can be used without it.
- [A client that knows only the three reasons finds a fourth] → The document keeps its shape, and the guide lists the value.
