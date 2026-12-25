## ADDED Requirements

### Requirement: Herdr's config path is resolved in one place
No production source SHALL build the path of Herdr's `config.toml` or name the variable that overrides it, except the file that resolves it for every feature. The rule SHALL have no exception list.

#### Scenario: Path built in a use case
- **WHEN** a use case joins `herdr` and `config.toml` into a path, on one line or on neighbouring ones
- **THEN** the tests fail naming the file and the line, and asking to take the path from the shared source

#### Scenario: Override variable read elsewhere
- **WHEN** another production file names `HERDR_CONFIG_PATH`
- **THEN** the tests fail naming the file and the line

#### Scenario: Another tool's config
- **WHEN** a production file names a `config.toml` that isn't Herdr's
- **THEN** the rule reports nothing for it
