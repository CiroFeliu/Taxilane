## ADDED Requirements

### Requirement: The build-turn hook reads redirections as part of the command
`taxilane hook build-turn` SHALL read a redirection (`>`, `>>`, `<`, `>|`, `<>`, `&>`, `&>>`, `>&N`, optionally preceded by a file descriptor such as `2>` or `2>&1`) as part of the simple command it follows, not as a separator. Neither the operator nor its target SHALL count as an argument of the build, and the denial SHALL quote the build with its redirections.

#### Scenario: Build with its output redirected
- **WHEN** the agent runs `./mvnw -q test 2>&1 | tail -30`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./mvnw -q test 2>&1` instead

#### Scenario: Build writing to a log
- **WHEN** the agent runs `./gradlew test --console=plain > test.log 2>&1; echo done`
- **THEN** the command doesn't run and the agent is told to run `taxilane build run -- ./gradlew test --console=plain > test.log 2>&1` instead

#### Scenario: Light invocation with a redirection
- **WHEN** the agent runs `./gradlew tasks --all -q 2>&1 | grep sonar` or `./gradlew tasks > tasks.txt`
- **THEN** the command runs and the hook prints nothing

#### Scenario: Build after a redirected command
- **WHEN** the agent runs `docker image rm alpine >/dev/null 2>&1; ./gradlew test`
- **THEN** the command doesn't run and the agent is told to prefix `./gradlew test` with `taxilane build run --`

#### Scenario: Background job
- **WHEN** the agent runs `sleep 1 & ./gradlew test`
- **THEN** the command doesn't run and the agent is told to prefix `./gradlew test` with `taxilane build run --`
