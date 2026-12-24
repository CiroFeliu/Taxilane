## MODIFIED Requirements

### Requirement: Unavailable multirepos in the sidebar
The sidebar SHALL list each known multirepo that `taxilane multirepo list` reports as unavailable, with the same rules, named after its folder, marked as unavailable with the reason (the folder can't be reached, the folder has no declaration, the declaration is invalid, or it couldn't be read) and with no projects nested under it.

#### Scenario: Folder unreachable
- **WHEN** the known multirepo `/Volumes/External/main-multirepo` can't be reached
- **THEN** the sidebar shows `main-multirepo` marked as unavailable, its tooltip says its folder can't be reached, and the projects of its repositories are listed at the top level

#### Scenario: Declaration deleted
- **WHEN** the known multirepo's folder exists but has no `.taxilane-multirepo.json`
- **THEN** the sidebar shows it as unavailable because the folder has no declaration

#### Scenario: Declaration invalid
- **WHEN** the known multirepo's declaration isn't valid JSON
- **THEN** the sidebar shows it as unavailable with the problem found in the declaration

#### Scenario: Declaration that breaks a rule
- **WHEN** the known multirepo's declaration is valid JSON but names a default repository it doesn't declare
- **THEN** the sidebar shows it as unavailable with that problem, as `taxilane multirepo list` does

#### Scenario: Read that fails
- **WHEN** the app opens and Git doesn't answer in time while a healthy multirepo is checked
- **THEN** the sidebar shows it as unavailable because it couldn't be read, with the error and without saying that its declaration is invalid, and "Try again" checks it again

#### Scenario: Later read that fails
- **WHEN** a multirepo is shown in the sidebar, the user returns to the window and Git doesn't answer in time
- **THEN** the multirepo stays as it was, its settings stay open with their unsaved edits, and reading the list doesn't block the window
