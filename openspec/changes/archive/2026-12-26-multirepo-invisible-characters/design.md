## Context

`printable` escapes and `hasUnsafePathCharacters` validates with two copies of the same expression (Cc, Cf, U+2028 and U+2029). `hasHiddenCharacters`, which validates `env`, `envFile` and the pools' templates, is a third copy, and the architecture test for the sources a fourth.

The declared name, aliases and paths are validated, but the multirepo's folder isn't: its name is the multirepo's when none is declared. An error or an unavailable multirepo also carries values that validation rejected, or never saw.

The places listed below were found by reading the code. Each one gets a test that fails before its fix; one that passes is dropped from the change and noted here.

`WorktreeError.kt`, `TaxilaneCli.kt` and `Sidebar.kt` are at their length cap.

## Goals / Non-Goals

**Goals:**
- One definition of invisible character for escaping, validating and checking the sources.
- No text of the CLI or the app shows a multirepo's name or path unescaped.

**Non-Goals:**
- The JSON output, which programs read and need exact.
- Editable fields, which must hold the real value to save it.
- Names and paths outside multirepos (projects, worktrees, branches), except where a multirepo's command or context prints them: the group's worktrees and branch. `doctor` still prints a project's own path as it is.
- The commands of pools and of `hooks.postCreate`, which the approval prompt prints as they are. It was so before this change and needs one of its own.
- The title given to the multirepo's workspace in Herdr, which Herdr draws. Session names already keep only letters, digits and hyphens.
- Visible look-alikes (a Cyrillic `а`) and spaces other than U+0020, such as U+00A0 or U+202F: they take up space, and macOS uses U+202F in the names of its screenshots.

## Decisions

**One function finds the invisible characters of a text, code point by code point.** `PrintableText.kt` holds `invisibleCharacters(text)`, and `printable` and `hasInvisibleCharacters` are built on it. `hasUnsafePathCharacters` and `hasHiddenCharacters` go away, and the architecture test uses it too, leaving out the control characters, since sources have tabs and line breaks. Discarded: a regular expression shared as a constant. Java has no class for Unicode's `Default_Ignorable_Code_Point`, and a lookbehind for the U+FE0F rule failed on JDK 27 with emoji outside the basic plane (U+1F3F7 followed by U+FE0F).

**The set is Cc, Cf, Zl and Zp, plus Unicode's `Default_Ignorable_Code_Point`, plus U+2800.** The property is the standard's own list of what is invisible by default: variation selectors, U+034F, U+115F, U+1160, U+3164, U+FFA0 and others. Its ranges are written in the code. U+2800 isn't in it but is drawn blank. Discarded: listing only the characters named in the issue, which leaves the next one to be found.

**U+FE0F is allowed only where an emoji needs it.** It's visible in effect after a character that is an emoji but is drawn as text by default (`❤`, `⚙`, `🏷`), and in keycaps (`1`, U+FE0F, U+20E3). There it isn't escaped or rejected; in any other position it is. `Character.isEmoji` and `isEmojiPresentation`, in JDK 21, decide it. Discarded:
- Allowing it everywhere: `pro<U+FE0F>duct` would look the same as `product`, which is what the issue reports.
- Rejecting it everywhere: a multirepo named `⚙️ tools`, valid today, would stop working in every command, and would be shown as `⚙\ufe0f tools`.

Emoji joined with U+200D (`👩‍💻`) are already rejected and escaped, since U+200D is a format character; that doesn't change.

**Values are escaped where the text is built, and models keep the real ones.** Paths are compared, opened and written to JSON. `Multirepo` and `UnavailableMultirepo` get `shownName`, a member, so `Sidebar.kt` needs no import and stays within its cap; `MultirepoMembership.name`, which only the views read, returns it. Escaping twice changes nothing, since the result has only visible characters. Discarded: a `Printable` type for every name and path, which touches every signature that handles a path.

**`WorktreeError` escapes the path and the detail inside its message.** This covers `InvalidMultirepo`, `MultirepoNotFound`, `MultirepoNeedsReview`, `LocalFileUnreadable`, `OrcaMultirepoFolderNotOpen` and the folder of `HerdrAgentNotStarted`, and through the message, every client that prints it; their fields keep the real value. The app's texts, which are built from the fields, escape them too. A detail that can come from Git keeps its line breaks: `printableLines` escapes each line. The detail of an invalid multirepo never comes from Git and can hold a path, so its line breaks are escaped too, and a folder can't forge a line of the error. The changes fit in the existing lines, so no cap is touched.

**The installation check's texts are built from an escaped copy of the finding.** `MultirepoCheck.printable()` escapes the name, the folder and the problems, and the three texts (the CLI's and the app's two languages) start from it. Discarded: escaping in `CheckMultireposUseCase`, since the finding's paths are also compared and used to hide them in the report.

**The redactor looks for each known path in both forms, and the report leaves out the multirepo's name.** The report hides the paths the check found by searching for them as they are, so an escaped one would be published. `Redactor` adds `printable(path)` to the known paths and folders. The name is the folder's when none is declared, so the report has `<multirepo>` in its place.

**A command for a folder shown escaped has `<folder>` in its place.** `doctor` and the app suggest `taxilane multirepo trust <folder>`, and an escaped path there matches no folder. The text says that `taxilane multirepo list --json` gives the exact one.

**Paths with invisible characters are never written to a declaration.** `init`, `add-repo` and `worktrees-root` fail before writing: otherwise `init` in a folder named `shop<U+3164>` would write a worktrees folder that the next command rejects. `init` says to choose another one with `--worktrees-root`.

**Agents get escaped paths too.** An agent can't open an escaped path, but only the multirepo's own folder can have such characters, since the declared paths that do are rejected. Hidden text in what an agent reads is worse than a path that fails visibly.

**Barriers.** Two architecture rules:
- Only `PrintableText.kt` decides what an invisible character is: no other production source uses the Unicode categories for it.
- In the CLI and the app, a text can't include the name, folder, declaration path or worktrees root of a value called `multirepo` without `printable` or `shownName`.

The second works on the source's text and doesn't follow a value under another name; the regression test of each place covers that. A test goes through every error that carries a multirepo's path with an invisible character in it.

## Risks / Trade-offs

- [A multirepo whose name or paths have one of the added characters stops working] → It's shown as unavailable, with the reason, and correcting the file fixes it. The release notes say so.
- [Japanese folder names can use ideographic variation selectors (U+E0100 and up), and a declared path with them becomes invalid] → They are invisible, and two names can differ only in them. Rare; the folder has to be renamed.
- [A script that reads the path from the text output of `multirepo init` gets it escaped] → Only when the folder has invisible characters, and `--json` gives the exact one.
- [Sessions in parallel edit `TaxilaneCli.kt`] → The changes stay inside existing lines and move nothing.
