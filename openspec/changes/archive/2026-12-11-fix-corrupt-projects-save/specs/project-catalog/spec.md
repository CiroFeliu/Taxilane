## MODIFIED Requirements

### Requirement: Unreadable local files are kept and reported
When the projects file or the settings file can't be read, the system SHALL report it, naming the file, SHALL keep a copy of the unreadable file next to it before anything writes a new one, and SHALL NOT replace it silently. A save or removal of a project that replaces an unreadable projects file SHALL report the problem to its caller. The desktop app SHALL show the problem with the file's path; the CLI SHALL fail as an unexpected failure.

#### Scenario: Corrupted projects file in the desktop app
- **WHEN** the app starts and `projects.json` isn't valid JSON
- **THEN** the app shows that the projects file can't be read, with its path, and saving a project first keeps the old file as `projects.json.unreadable-<timestamp>`

#### Scenario: Projects file corrupted after the app loaded it
- **WHEN** the app has loaded several projects, `projects.json` stops being valid JSON, and the user changes "Fetch from origin first" in one project or removes a project, or saves a project's settings
- **THEN** the change is saved, the old file is kept as `projects.json.unreadable-<timestamp>`, and the app says the projects file couldn't be read and was replaced, naming the kept copy to restore

#### Scenario: Corrupted settings file
- **WHEN** `settings.json` isn't valid JSON
- **THEN** the app starts with default settings, says the settings were reset, and the old file is kept as `settings.json.unreadable-<timestamp>`
