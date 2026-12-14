## ADDED Requirements

### Requirement: The build-turn denial quotes a command that runs as written
`taxilane hook build-turn` SHALL quote each flagged build in a form that `taxilane build run`, which runs its arguments without a shell, runs as written: shell keywords and grouping before the build are left out, environment assignments before it go before `taxilane`, and a substitution used as a redirection target or a process substitution stays whole. Commands inside substitutions SHALL still be checked for builds.

#### Scenario: Build in a group
- **WHEN** the agent runs `{ ./gradlew test; } > log`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew test` instead

#### Scenario: Build as a condition
- **WHEN** the agent runs `if ./gradlew test; then echo ok; fi`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew test` instead

#### Scenario: Build with an environment assignment
- **WHEN** the agent runs `JAVA_HOME=/opt/jdk ./gradlew test`
- **THEN** the command doesn't run and the agent is told to run `JAVA_HOME=/opt/jdk taxilane build run -- ./gradlew test` instead

#### Scenario: Error output to a process substitution
- **WHEN** the agent runs `./gradlew test 2> >(tee err.log)`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew test 2> >(tee err.log)` instead

#### Scenario: Output to a command substitution
- **WHEN** the agent runs `./gradlew test > $(mktemp)`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew test > $(mktemp)` instead

#### Scenario: Build inside a process substitution
- **WHEN** the agent runs `diff <(./gradlew -q dependencies) deps.txt`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew -q dependencies` instead
