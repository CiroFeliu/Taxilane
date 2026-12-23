# Design

## Context

`Redactor` finds a path with one regular expression that ends at the first space, quote, comma or bracket. The text it gets is free: Taxilane's own messages, Git's and the operating system's errors, exception messages, in English or in the interface's language. `DiagnosticReport` works around it for the Herdr plugin's folder by replacing it before redacting.

A path with spaces followed by prose has no certain end: in `/Users/jane/Notes for Acme`, nothing tells whether `for Acme` is the folder or the sentence.

## Goals / Non-Goals

**Goals:** no part of a path with spaces reaches the log or the report, and messages stay useful where the end of the path is clear.

**Non-Goals:** rewriting entries already in the log; relative paths and `file:` URLs, which aren't recognised as paths today either; translated sentence words, whose absence only hides more.

## Decisions

### How the end of a path is decided

In this order, from the point where a path starts:

1. **A path Taxilane knows** ends where it ends. It goes on only if what follows is still a path (`/known/more`, or `/known Stuff/more`).
2. **A quoted path** ends at its closing quote. An apostrophe inside a folder's name (`'/x/Parents' House/y'`) isn't taken as the closing one while a separator, or another closing quote after a possessive, follows.
3. **Otherwise the path reaches at least the last word with a separator** before the next path, a URL, a colon or semicolon followed by a space, the bracket that encloses it, or a system reason in brackets such as `(No such file or directory)`. This covers every folder with spaces but the last.
4. **After that, each word is hidden** until one that only makes sense in a sentence (`isn't`, `has`, `while`, `because`…). Connectives (`to`, `in`, `for`…) stay only when nothing unrecognised follows them, since `Notes for Acme` is a plausible folder and `<path> to <path>` reveals nothing.

An unrecognised word is hidden, so an omission in the lists costs text, never a leak.

Discarded: hiding to the end of the line, which is the safest but drops the reason of nearly every error, what the log is for. Discarded: asking the disk which prefix exists, because the domain has no disk access there, the path in an error is often the one that doesn't exist, and a dead network drive would block the write. Discarded: only replacing known paths, because errors name any path on the machine.

### Paths first, names afterwards

Paths are found in the original line, and the branch, project and user names are replaced only in the text between them. Replacing names first, as today, would alter a known folder before it's compared.

### Known paths

`Redactor` takes the known folders as a provider, like the project names, and `redact` takes extra ones for a single text. The report passes the paths of each installation finding, collected in a file of its own, which replaces the Herdr plugin's special case. The desktop app's redactor is built in a file of its own because `AppContainer.kt` is at its length cap. The command line knows the home folder only, as it does with project names today.

### The barrier

A table of messages with paths with spaces, on the three systems, checks that no folder name survives. An exhaustive `when` collects the finding's paths, so a new kind of finding doesn't compile until it says which it has.

## Risks / Trade-offs

- [A last folder whose name holds a sentence word, unquoted, unknown to Taxilane and with nothing after it (`/x/This is Acme`), leaves the words from there on] → It's the one doubtful case where text is kept, since otherwise no reason after a path would survive. The home and project folders, quoted paths and the report's paths don't depend on it.
- [A folder with a colon or a semicolon followed by a space leaks what follows, on Linux] → That punctuation is what separates a path from its reason in nearly every error; macOS and Windows make such names impossible or very rare.
- [Some messages lose words, such as a branch named after a path] → Accepted: hiding too much is preferred to leaking.
