# input-validation Specification

## Purpose
Reusable normalize-then-validate policy for free-text inputs that become part of a Git ref name or a filesystem path segment, so callers get consistent, actionable rejection instead of ad hoc checks or raw Git/filesystem failures.

## Requirements

### Requirement: Normalize free-text identifiers before use
Free-text inputs that become part of a Git ref name or a filesystem path segment SHALL be normalized before use: leading/trailing whitespace is trimmed, and any run of internal whitespace is replaced with a single `-`.

#### Scenario: Input contains spaces
- **WHEN** a free-text identifier input is `" TASK 123 "`
- **THEN** the normalized value used downstream is `TASK-123`

#### Scenario: Input contains multiple consecutive spaces
- **WHEN** a free-text identifier input contains multiple consecutive spaces (e.g. `"TASK   123"`)
- **THEN** the run of spaces is collapsed into a single `-` (`TASK-123`), not one `-` per space

### Requirement: Reject identifiers invalid as Git ref names
After normalization, an identifier that is empty, or that contains a character or sequence Git disallows in ref names (space, `~`, `^`, `:`, `?`, `*`, `[`, `\`, the sequence `..`, a leading or trailing `.` or `/`, or a trailing `.lock`), SHALL be rejected instead of being passed to a Git command or used to build a filesystem path.

#### Scenario: Normalized identifier is still invalid
- **WHEN** an identifier normalizes to a value containing a disallowed character (e.g. `TASK:123`) or becomes empty
- **THEN** the operation fails with a typed validation error identifying the offending input, instead of forwarding it to Git or the filesystem

#### Scenario: Normalized identifier is valid
- **WHEN** an identifier normalizes to a value containing only characters Git allows in ref names
- **THEN** the operation proceeds using the normalized value

### Requirement: Branch names and start points are never read as options
A branch name or start point that starts with `-`, whether typed by the user, given to the CLI or read from a hook's event, SHALL be rejected with a typed validation error before any Git command runs. Checking whether a branch exists SHALL match its exact name, never a pattern.

#### Scenario: Option-like branch
- **WHEN** `taxilane new --branch --upload-pack=x` or a hook event with branch `-d` is processed
- **THEN** the operation fails with a validation error naming the input and no Git command receives it

#### Scenario: Pattern-like branch
- **WHEN** `taxilane new --branch 'feature/*'` runs and no branch has that exact name
- **THEN** the command reports that the branch doesn't exist instead of failing later in Git

### Requirement: One definition of invisible character
Every value that Taxilane escapes or rejects because of its invisible characters SHALL use the same definition: control and format characters, line and paragraph separators, the characters Unicode ignores by default when drawing a text, and the blank braille pattern U+2800. Letters with accents, other scripts, emoji and spaces SHALL NOT count as invisible.

#### Scenario: Blank letter
- **WHEN** a value contains U+3164, a letter drawn as a blank
- **THEN** it's shown as `\u3164`, and a field that rejects invisible characters rejects it

#### Scenario: Variation selector
- **WHEN** a value contains U+FE00 or U+E0100
- **THEN** it's shown escaped, and a field that rejects invisible characters rejects it

#### Scenario: Visible text
- **WHEN** a value is `mañana 日本 🏴`
- **THEN** it's shown as it is and accepted

### Requirement: The emoji variation selector is allowed where an emoji needs it
U+FE0F SHALL count as visible only right after an emoji that is drawn as text without it, and between a digit, `#` or `*` and U+20E3. In any other position it SHALL count as an invisible character.

#### Scenario: Emoji in a name
- **WHEN** a multirepo is named `⚙️ tools`, `🏷️ labels` or `1️⃣ first`, each emoji written with U+FE0F
- **THEN** the name is valid and shown as it is

#### Scenario: Selector inside a word
- **WHEN** a multirepo is named `product` with a U+FE0F between two of its letters
- **THEN** the name is invalid, and it's shown with `\ufe0f` in that position

#### Scenario: Selector after a digit alone
- **WHEN** a name is `v1` followed by U+FE0F and nothing else
- **THEN** the name is invalid
