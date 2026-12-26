## ADDED Requirements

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
