# Spec Delta

## ADDED Requirements

### Requirement: Paths with spaces are hidden whole
An absolute path SHALL be replaced whole when its folders or its file name contain spaces, on macOS, Linux and Windows, network shares and paths relative to the home folder (`~/…`) included. When the text doesn't show where the path ends, the app SHALL hide the doubtful words together with the path, and SHALL keep the text from a closing quote, a colon or a word that only continues the sentence, unless a later word could still belong to the path.

#### Scenario: Folder with spaces in the middle of a path
- **WHEN** an error says `Couldn't read /Volumes/Acme Work/main-repo/.taxilane.json while loading`
- **THEN** the entry says `Couldn't read <path> while loading`

#### Scenario: Last folder with spaces
- **WHEN** an error says `/Users/jane/Acme Work isn't a Git repository`
- **THEN** the entry says `<path> isn't a Git repository`

#### Scenario: Windows paths
- **WHEN** an error mentions `C:\Users\Jane Doe\Acme Work\main-repo` or `\\server\Acme Work\main-repo`
- **THEN** the entry contains none of the folders' names

#### Scenario: Quoted path
- **WHEN** an error says `fatal: '/Users/jane/This is Acme' is already checked out`
- **THEN** the entry says `fatal: '<path>' is already checked out`

#### Scenario: Doubtful end
- **WHEN** a message has a path followed by words that could be part of its last folder, as in `Opened /Users/jane/Notes for Acme`
- **THEN** those words are hidden with the path

#### Scenario: Two paths
- **WHEN** an error says `Couldn't copy /Volumes/Acme Work/a.txt to /Volumes/Other Work/b.txt`
- **THEN** the entry says `Couldn't copy <path> to <path>`

### Requirement: Known paths are hidden exactly
The home folder and the folders of the saved projects SHALL be hidden whole wherever they appear as a path, whatever words they contain. The report SHALL also hide whole every path the installation check found, keeping the rest of its line.

#### Scenario: Project folder that reads like a sentence
- **WHEN** a saved project's folder is `/Users/jane/This is Acme` and an error says `/Users/jane/This is Acme isn't a Git repository`
- **THEN** the entry says `<path> isn't a Git repository`

#### Scenario: Paths with spaces in the installation results
- **WHEN** the hooks' settings are at `/Volumes/Acme Work/.claude/settings.json` and out of date for the `Stop` event, and the report is copied
- **THEN** the report's line has a placeholder instead of the whole path and still names the `Stop` event
