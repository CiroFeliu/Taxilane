## MODIFIED Requirements

### Requirement: Check each multirepo
For each multirepo Taxilane knows, the check SHALL report one check that passes, naming its repositories and how many groups it has, or that fails when its declaration is missing or invalid or a declared repository isn't a Git repository, and warns when it isn't trusted on this machine or when it or a declared repository couldn't be read. Each problem SHALL be listed with its fix.

#### Scenario: Healthy multirepo
- **WHEN** a trusted multirepo declares `api` and `app`, both Git repositories, with one group
- **THEN** its check passes, naming both repositories and one group

#### Scenario: Repository moved
- **WHEN** a multirepo declares `api` at a folder that doesn't exist
- **THEN** its check fails, naming `api` and the folder, with the fix to restore it or point the alias at its new folder with `taxilane multirepo add-repo`

#### Scenario: Invalid declaration
- **WHEN** a multirepo's `.taxilane-multirepo.json` isn't valid
- **THEN** its check fails, naming the file and the problem, with the fix to correct it or, in `taxilane doctor`, to forget the multirepo with `taxilane multirepo trust <folder> --revoke`

#### Scenario: Declaration gone
- **WHEN** a known multirepo's folder no longer has `.taxilane-multirepo.json`
- **THEN** its check warns that the declaration is gone, with the fix to restore the folder or, in `taxilane doctor`, to forget the multirepo with `taxilane multirepo trust <folder> --revoke`

#### Scenario: Not trusted
- **WHEN** a multirepo's declaration changed since it was trusted on this machine
- **THEN** its check warns, with the fix `taxilane multirepo trust <folder>`

#### Scenario: No multirepos
- **WHEN** Taxilane knows no multirepo
- **THEN** no multirepo check is reported

#### Scenario: Multirepo that couldn't be read
- **WHEN** a multirepo's declaration can't be opened, or Git doesn't answer in time in its folder
- **THEN** its check warns with the error, and doesn't say that the declaration is invalid

#### Scenario: Repository that couldn't be read
- **WHEN** Git doesn't answer in time in `api`, a healthy repository of the multirepo
- **THEN** its check warns, naming `api` and the error, doesn't say that `api` isn't a Git repository, and still checks the other repositories
