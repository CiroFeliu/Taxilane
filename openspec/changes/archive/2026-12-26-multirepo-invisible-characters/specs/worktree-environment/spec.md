## MODIFIED Requirements

### Requirement: Declare the worktree environment
The system SHALL read the optional `env` field of `.taxilane.json` as an object whose keys are environment variable names and whose values are string templates. A repository without the field declares an empty environment. A non-object `env`, a non-string value, a key that isn't a valid variable name (letters, digits and `_`, not starting with a digit), or a template containing a line break, another control character or an invisible character SHALL make the file invalid.

#### Scenario: Variables declared
- **WHEN** `.taxilane.json` contains `{ "env": { "PORT": "${port}", "APP_SUFFIX": "-${worktree}" } }`
- **THEN** the repository's environment declares `PORT` and `APP_SUFFIX` with those templates

#### Scenario: No environment
- **WHEN** `.taxilane.json` has no `env` field, or the repository has no `.taxilane.json`
- **THEN** every worktree's environment is empty and nothing is reserved or written

#### Scenario: Invalid declaration
- **WHEN** `env` is `{ "PORT": 3000 }` or `{ "1PORT": "x" }`
- **THEN** the file is reported as invalid with an error that names `.taxilane.json`

#### Scenario: Reserved name
- **WHEN** `env` declares `PATH`, `BASH_ENV`, `NODE_OPTIONS`, `LD_PRELOAD`, `DYLD_INSERT_LIBRARIES` or `GIT_SSH_COMMAND`
- **THEN** the file is reported as invalid with an error that names the variable, and no session or environment file receives it

#### Scenario: Names that change other tools
- **WHEN** `env` declares `XDG_CONFIG_HOME`, `PAGER`, `EDITOR`, `LESSOPEN`, `SSH_ASKPASS`, `HTTPS_PROXY`, `NODE_TLS_REJECT_UNAUTHORIZED`, `npm_config_registry`, `PIP_INDEX_URL`, `GOFLAGS`, `RUSTC_WRAPPER`, `JAVA_OPTS`, `CC`, `DOCKER_HOST`, `KUBECONFIG`, `ANTHROPIC_BASE_URL` or `CLAUDE_CONFIG_DIR`
- **THEN** the file is reported as invalid with an error that names the variable as reserved, whether or not the repository was approved

#### Scenario: Reserved name in another case
- **WHEN** `env` declares `https_proxy` or `Path`
- **THEN** the file is reported as invalid with an error that names the variable as reserved

#### Scenario: Ordinary application names
- **WHEN** `env` declares `PORT`, `DATABASE_URL`, `NODE_ENV`, `VITE_API_URL` and `ANDROID_SERIAL`
- **THEN** the declaration is valid

#### Scenario: Line break in a value
- **WHEN** `env` declares `{ "APP_NAME": "demo\nexport OTHER=1" }`
- **THEN** the file is reported as invalid with an error that names `APP_NAME`

#### Scenario: Invisible characters in a value
- **WHEN** a template contains an escape character, a carriage return a bidirectional override such as U+202E or a blank letter such as U+3164
- **THEN** the file is reported as invalid with an error that names the variable

### Requirement: Where the environment file is never written
The system SHALL NOT write the environment file while the repository isn't approved, over a file tracked by Git, nor to a path whose real location, following symbolic links, is outside the worktree. A non-string or absolute `envFile`, or one containing a control or invisible character, SHALL make `.taxilane.json` invalid.

#### Scenario: Unapproved repository
- **WHEN** `envFile` is `.env.taxilane` and the repository isn't approved
- **THEN** no environment file is written

#### Scenario: File tracked by Git
- **WHEN** `envFile` names a file that Git tracks in the worktree
- **THEN** it isn't written and the operation fails with an error naming the file

#### Scenario: Path leaving the worktree
- **WHEN** `envFile` is `../shared.env` or an absolute path
- **THEN** the file is reported as invalid and nothing is written

#### Scenario: Symlinked folder outside the worktree
- **WHEN** `envFile` is `cfg/.zshenv` and the worktree tracks `cfg` as a symbolic link to a folder outside it
- **THEN** nothing is written outside the worktree and the operation fails with an error naming the file

#### Scenario: Control character in the path
- **WHEN** `envFile` contains a line break or a bidirectional override such as U+202E
- **THEN** the file is reported as invalid and nothing is written
