# agent-workflow-guide Specification

## Purpose
Gives agents Taxilane's workflow rules, versioned with the binary and adapted to where the agent runs, so people don't each keep their own copy of them and agents without hooks learn them too.

## Requirements

### Requirement: A catalog of workflow rules by topic
Taxilane SHALL keep one catalog of workflow rules, grouped into the topics `worktrees`, `parallel`, `resources` and `cleanup`. Every rule SHALL have a fixed text, except that the rules naming a runner name the runner in use, and a condition: always, the session being in the main checkout, the session being in a worktree, the runner in use being available, or the repository declaring a provider.

#### Scenario: Topics
- **WHEN** the user runs `taxilane guide --plain`
- **THEN** the output has the four topics, each with its rules

#### Scenario: No personal preferences
- **WHEN** the catalog's rules are listed
- **THEN** none of them is about commit messages, pull request format, code style or tickets

#### Scenario: Plain guide with Orca in use
- **WHEN** the runner in use is Orca and the user runs `taxilane guide --plain`
- **THEN** the parallel rules say `taxilane open <id> --orca` and none says `--herdr`

### Requirement: Print the rules that apply
`taxilane guide [<topic>]` SHALL print the rules of the topic, or of every topic when none is given, whose condition holds in the current directory: whether it is the main checkout or a worktree, whether the runner in use is available, and which providers the repository declares. A rule whose condition doesn't hold SHALL be printed after the applicable ones, marked with the condition it needs, so an agent can still learn it.

#### Scenario: In a worktree
- **WHEN** the user runs `taxilane guide worktrees` in a linked worktree
- **THEN** the output includes that the worktree's branch must not be changed with `git switch` or `git checkout -b`, and not the main-checkout rule

#### Scenario: In the main checkout
- **WHEN** the user runs `taxilane guide worktrees` in the main checkout
- **THEN** the output says to create a worktree with `taxilane new` and not to change the checkout's branch

#### Scenario: Provider not declared
- **WHEN** the repository doesn't declare the emulator provider and the user runs `taxilane guide resources`
- **THEN** the emulator rules are printed after the others, marked as applying when the repository declares the emulator provider

#### Scenario: Orca in use and installed
- **WHEN** the runner in use is Orca, Orca is installed but not running, and the user runs `taxilane guide parallel`
- **THEN** the rule to open another session with `taxilane open <id> --orca` is printed among the applicable ones

#### Scenario: Unknown topic
- **WHEN** the user runs `taxilane guide parties`
- **THEN** a usage error listing the topics is printed on standard error and the command exits with code 2

### Requirement: Print every rule without context
`taxilane guide --plain` SHALL print every rule of the requested topics with its condition, without looking at the current directory, so it works outside a repository.

#### Scenario: Outside a repository
- **WHEN** the user runs `taxilane guide --plain` in a directory that isn't a Git repository
- **THEN** every rule is printed and the command exits with code 0

### Requirement: The guide is a default
Every output of the guide, and the context injected at session start, SHALL state that the rules are Taxilane's defaults and that the project's `AGENTS.md` and the person's instructions take precedence over them.

#### Scenario: Precedence stated
- **WHEN** the user runs `taxilane guide`
- **THEN** the first line says the project's `AGENTS.md` and the person's instructions take precedence

### Requirement: Rules for creating and keeping worktrees
The `worktrees` topic SHALL tell agents that every change goes in its own worktree created with `taxilane new`, with `--fix`, `--from <ref>`, `--fetch` and `--branch`; that the base is the current worktree's HEAD unless `--from` is given; to check the new worktree's `git log -1`; that the worktree where a session starts never changes branch; to give the person the new worktree's path; and to consult `taxilane status` before saying what worktrees exist.

#### Scenario: Branching from an epic
- **WHEN** the user runs `taxilane guide worktrees`
- **THEN** the output says to use `taxilane new <id> --from <ref>` to branch from something other than the current worktree's HEAD, such as an epic's branch

#### Scenario: Base of a pull request
- **WHEN** the user runs `taxilane guide worktrees`
- **THEN** the output says to open a pull request against the branch `taxilane base` prints, passing it with `--base`, and what to do when `taxilane base` has none recorded

### Requirement: Rules for parallel sessions
The `parallel` topic SHALL tell agents to open another session with `taxilane open <id> --<runner> --no-focus`, naming the runner in use (`--herdr`, `--orca` or `--herdr-app`), when that runner is available, or in the path `taxilane new` prints otherwise, and to talk to an open session with messages, never by typing into its terminal. The context injected at session start SHALL name the same runner.

#### Scenario: Talking to another session
- **WHEN** Herdr is the runner in use and available, and the user runs `taxilane guide parallel`
- **THEN** the output says to open the session with `taxilane open <id> --herdr --no-focus` and to talk to it with messages, not by typing into its terminal

#### Scenario: Session start with Orca in use
- **WHEN** the runner in use is Orca, Orca is installed, and a Claude Code session starts in a worktree
- **THEN** the context says to open another session with `taxilane open <id> --orca --no-focus`

### Requirement: Rules for shared resources and cleanup
The `resources` and `cleanup` topics SHALL tell agents that each worktree uses its own emulator and simulator and stops them when done, that a worktree's Compose services are started and built with `taxilane compose up` and `taxilane compose build` and taken down with `taxilane compose down <worktree>`, that `taxilane gradle stop` and `taxilane xcode clean` are run showing what they free and asking first, and that `taxilane clean --yes` is run only after asking.

#### Scenario: Cleaning
- **WHEN** the user runs `taxilane guide cleanup`
- **THEN** the output says to ask before running `taxilane clean --yes` and names the options that also stop emulators and Gradle daemons and delete simulators, DerivedData and branches

#### Scenario: Compose services
- **WHEN** the repository declares the docker-compose provider and the user runs `taxilane guide resources`
- **THEN** the output says to start and build the worktree's services with `taxilane compose up` and `taxilane compose build`, not with a hand-written project name, and to take them down with `taxilane compose down <worktree>`

#### Scenario: Compose rule in the session context
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the docker-compose provider
- **THEN** the context says to start the worktree's services with `taxilane compose up`

### Requirement: Install the guide for agents without hooks
`taxilane guide install` SHALL write into an instructions file a block delimited by markers that says to run `taxilane guide` for Taxilane's workflow rules and nothing else of the catalog. The file is chosen with `--agent <codex|cursor|gemini>` for that agent's user-level file, `--project` for the current worktree's `AGENTS.md`, or `--file <path>`. It SHALL create the file when missing, keep every line outside the markers, show what it will write and ask first unless `--yes` is given.

#### Scenario: Gemini's user file
- **WHEN** the user runs `taxilane guide install --agent gemini --yes`
- **THEN** Gemini's user-level instructions file contains the block once, and its other content is unchanged

#### Scenario: Project scope
- **WHEN** the user runs `taxilane guide install --project --yes` inside a repository
- **THEN** the repository's `AGENTS.md` gets the block and the user-level files are untouched

#### Scenario: Project scope from a linked worktree
- **WHEN** the user runs `taxilane guide install --project --yes` inside a linked worktree
- **THEN** the worktree's `AGENTS.md` gets the block, the main checkout's is untouched, and `taxilane guide status` there reports the worktree's file as `project`

#### Scenario: Declined
- **WHEN** the user answers no to the confirmation
- **THEN** nothing is written and the command exits with code 0

#### Scenario: No target
- **WHEN** the user runs `taxilane guide install` with none of `--agent`, `--project` or `--file`
- **THEN** a usage error listing the options is printed and nothing is written

### Requirement: Installing is idempotent and keeps the block current
Installing again SHALL NOT duplicate the block. A block written by an older version SHALL be replaced, and the text outside the markers SHALL stay byte for byte as it was.

#### Scenario: Installed twice
- **WHEN** the user runs `taxilane guide install --agent gemini --yes` twice
- **THEN** the file has one block

#### Scenario: Older block
- **WHEN** the file has a block from an older version
- **THEN** installing replaces its content and leaves the rest of the file unchanged

### Requirement: Uninstall and check the block
`taxilane guide uninstall` SHALL remove the block, and the line break it added, from the same targets, leaving everything else. `taxilane guide status` SHALL say for each known target whether the block is installed, outdated or missing; `--json` SHALL print the same as a JSON document.

#### Scenario: Uninstall
- **WHEN** a file has the block and the user's own text and the user runs `taxilane guide uninstall --file <path> --yes`
- **THEN** only the user's text remains

#### Scenario: Outdated block
- **WHEN** the block in a file comes from an older version
- **THEN** `taxilane guide status` reports it as outdated

### Requirement: Warn about duplicated workflow text
When installing, and in `status`, Taxilane SHALL warn when the target file has `taxilane new`, `taxilane open` or `taxilane clean` outside the block, saying that the file may repeat the guide and suggesting `taxilane guide --migrate`. It SHALL NOT change that text.

#### Scenario: Duplicates outside the block
- **WHEN** a file has the user's own paragraph about `taxilane new` and the user runs `taxilane guide install --file <path> --yes`
- **THEN** the block is added, the paragraph is untouched and a warning mentions `taxilane guide --migrate`

### Requirement: Don't inject the same rules twice
`taxilane guide status` SHALL warn when Claude Code's `SessionStart` hook is installed, in the user settings or in the current working tree's `.claude/settings.json`, and a target file read by Claude Code, or one given with `--file`, also has the block, since both would give the rules to the same session.

#### Scenario: Both present
- **WHEN** the hook is installed and the repository's `AGENTS.md`, which Claude Code reads through `CLAUDE.md`, has the block
- **THEN** the status warns that Claude Code gets the rules twice

#### Scenario: Hook in a linked worktree's settings
- **WHEN** the hook is installed only in a linked worktree's `.claude/settings.json`, that worktree's `AGENTS.md` has the block, and the user runs `taxilane guide status` inside it
- **THEN** the status warns that Claude Code gets the rules twice

### Requirement: Help migrating existing instructions
`taxilane guide --migrate [--file <path>]` SHALL print every rule with its id followed by an instruction for an agent: compare the given `AGENTS.md` with the rules, list what it repeats and propose removing those lines, show the diff and apply nothing until the person confirms. It SHALL NOT read or write the file itself.

#### Scenario: Migration prompt
- **WHEN** the user runs `taxilane guide --migrate --file ~/AGENTS.md`
- **THEN** the output lists every rule with its id and says to propose and show the removals without applying them, and the file is unchanged

### Requirement: Rules for the desktop turn
The `resources` topic SHALL tell agents, in every repository and on every platform, to take the desktop turn with `taxilane desktop acquire --wait` before driving the desktop with computer use, Orca's `orca computer` commands included, running it in the background or with a long enough shell timeout, to acquire again to renew it during long checks before it expires, and to release it with `taxilane desktop release` as soon as they are done.

#### Scenario: Guide
- **WHEN** the user runs `taxilane guide resources` in any repository
- **THEN** the output says to run `taxilane desktop acquire --wait` before computer use and `taxilane desktop release` when done

#### Scenario: Session context
- **WHEN** a Claude Code session starts in a worktree
- **THEN** the context doesn't include the rule to take the desktop turn before computer use

#### Scenario: Orca's computer use named
- **WHEN** an agent reads the desktop turn rule from `taxilane guide resources`
- **THEN** the rule names `orca computer` as computer use that needs the turn

### Requirement: The session context only carries what is needed before acting
The context injected at session start SHALL include only the rules an agent needs before its first action in that location. Rules about actions that Taxilane explains or enforces when they happen, such as choosing the base of a new worktree or taking the desktop turn, SHALL stay in `taxilane guide` and SHALL NOT be in the session context.

#### Scenario: Base of a new worktree
- **WHEN** a Claude Code session starts in the main checkout or in a worktree
- **THEN** the context has no rule about `taxilane new <id> --from <ref>` or checking `git log -1`
- **THEN** `taxilane guide worktrees` still says to use `--from <ref>` to branch from something other than the current HEAD and to check the new worktree's `git log -1`

#### Scenario: Backend session
- **WHEN** a Claude Code session starts in a worktree of a repository that declares only the docker-compose provider
- **THEN** the context has no rule about the desktop turn, computer use, emulators, simulators or the desktop app

### Requirement: Rules for physical devices
In a repository that declares the emulator or the iOS simulator provider, the `resources` topic SHALL tell agents to ask for a physical device with `taxilane device acquire` only when real hardware or a specific model is needed, to find recorded ones with `taxilane device list --all`, to wait with `--wait` in the background, to pass `TAXILANE_ANDROID_DEVICE_SERIAL` or `TAXILANE_IOS_DEVICE_UDID` explicitly, and to run `taxilane device release` when done. It SHALL NOT be in the session context.

#### Scenario: Android repository
- **WHEN** the repository declares the emulator provider and the user runs `taxilane guide resources`
- **THEN** the output says to use `taxilane device acquire` for real hardware, to pass `-s "$TAXILANE_ANDROID_DEVICE_SERIAL"` to `adb`, and to run `taxilane device release` when done

#### Scenario: Backend repository
- **WHEN** the repository declares only the docker-compose provider and the user runs `taxilane guide resources`
- **THEN** the output has no rule about physical devices

#### Scenario: Session context
- **WHEN** a Claude Code session starts in a worktree of a repository with the emulator provider
- **THEN** the context has no rule about physical devices

### Requirement: The catalog holds no personal preferences
The catalog of workflow rules SHALL NOT contain personal or team preferences such as code style, commits, pull request format or reviewers, tickets or delegation. A rule MAY point to facts Taxilane records, such as a worktree's base branch.

#### Scenario: Preferences left out
- **WHEN** the catalog's rules are listed
- **THEN** none of them is about code style, commits, pull request format or reviewers, tickets or delegation

#### Scenario: Recorded fact
- **WHEN** a rule needs a worktree's base branch
- **THEN** it points to the base Taxilane records instead of naming a branch

### Requirement: When the runner in use is available
For the rules whose condition is the runner in use being available, Herdr SHALL count as available when it answers, and Orca when it's installed, since opening in it starts it.

#### Scenario: Herdr not answering
- **WHEN** the runner in use is Herdr, Herdr doesn't answer and the user runs `taxilane guide parallel`
- **THEN** the rule to open another session with `taxilane open <id> --herdr` is printed after the applicable ones, marked with the condition it needs

#### Scenario: Orca installed but not running
- **WHEN** the runner in use is Orca, Orca is installed but not running, and the user runs `taxilane guide parallel`
- **THEN** the rule to open another session with `taxilane open <id> --orca` is printed among the applicable ones

### Requirement: Unknown guide topic
`taxilane guide <topic>` with a topic that isn't in the catalog SHALL fail with a usage error that lists the topics.

#### Scenario: Unknown topic
- **WHEN** the user runs `taxilane guide parties`
- **THEN** a usage error listing the topics is printed on standard error and the command exits with code 2

### Requirement: Rule for the base of a pull request
The `worktrees` topic SHALL tell agents to open a pull request against the branch `taxilane base` prints, passing it explicitly, and, when none is recorded, to record it with `taxilane base --set <branch>` or ask the person.

#### Scenario: Base recorded
- **WHEN** the user runs `taxilane guide worktrees`
- **THEN** the output says to open a pull request against the branch `taxilane base` prints, passing it with `--base`

#### Scenario: No base recorded
- **WHEN** the user runs `taxilane guide worktrees`
- **THEN** the output says that when `taxilane base` has none recorded, the agent records it with `taxilane base --set <branch>` or asks the person

### Requirement: The desktop-turn rule is not in the session context
The rule to take the desktop turn SHALL NOT be in the session-start context, since the desktop-turn hook tells the agent what to do when its computer use meets another holder.

#### Scenario: Session context
- **WHEN** a Claude Code session starts in a worktree
- **THEN** the context doesn't include the rule to take the desktop turn before computer use

### Requirement: Rule for overlapping changes
The `worktrees` topic SHALL tell agents to run `taxilane overlap` before opening a pull request and, when it lists files, to tell the person which files and worktrees they share and which of them would conflict. The rule SHALL NOT be in the session-start context.

#### Scenario: Guide
- **WHEN** the user runs `taxilane guide worktrees`
- **THEN** the output says to run `taxilane overlap` before opening a pull request and to tell the person about the files it lists and which would conflict

#### Scenario: Session context
- **WHEN** a Claude Code session starts in a worktree
- **THEN** the context doesn't include the rule about `taxilane overlap`

### Requirement: Rules for the build turn
The `resources` topic SHALL tell agents, in every repository and on every platform, to run heavy builds and tests (Gradle, Maven, `xcodebuild`, `swift build` and `swift test`) through `taxilane build run -- <command>`, in the background or with a long enough shell timeout since it can wait up to 30 minutes for a slot. The session-start context SHALL carry the rule as one short line, so the agent runs its first build through the build turn instead of learning about it from the hook's denial.

#### Scenario: Guide
- **WHEN** the user runs `taxilane guide resources` in any repository
- **THEN** the output says to run heavy builds through `taxilane build run --`

#### Scenario: Session context
- **WHEN** a Claude Code session starts in a worktree of a Gradle repository
- **THEN** the context has one line that says to run heavy builds and tests through `taxilane build run -- <command>`
- **THEN** the session-start context of a worktree that declares the emulator, simulator, docker-compose, desktop-app and flutter providers still fits twelve lines

### Requirement: Rule for another session in the same checkout
The `parallel` topic SHALL tell agents, when the runner in use is available, that another session in a checkout that already has one (for example the main checkout, when a worktree doesn't fit) is opened with `taxilane open <id | path> --<runner> --new --no-focus`, naming the runner in use, and that it reports the new session's name to message it. The context injected at session start SHALL NOT carry this rule.

#### Scenario: Herdr in use
- **WHEN** Herdr is the runner in use and available, and the user runs `taxilane guide parallel`
- **THEN** the output says to open another session in a checkout that already has one with `taxilane open <id | path> --herdr --new --no-focus`

#### Scenario: Runner not available
- **WHEN** no runner is available and the user runs `taxilane guide parallel`
- **THEN** the rule is listed under "Not applicable here:" with its condition

#### Scenario: Session start
- **WHEN** a Claude Code session starts in a worktree and Herdr is available
- **THEN** the context doesn't mention `--new`

### Requirement: The session context fits twelve lines in any context
The workflow rules the session-start context carries SHALL fit at most twelve lines in any context, the precedence line and the guide pointer included. The emulator, `android` CLI, agent-device, iOS simulator and Flutter device rules SHALL be one devices line, and the node, python and Flutter `pub get` rules one dependencies line, each with only the parts that apply to the repository's providers. `taxilane guide resources` SHALL keep those rules in full.

#### Scenario: Every provider
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the emulator, ios-simulator, flutter, node, python, docker-compose and desktop-app providers and custom pools, and Google's `android` CLI and agent-device are installed
- **THEN** the workflow rules fit at most eleven lines, with one devices line and one dependencies line

#### Scenario: Devices line
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the emulator provider
- **THEN** one line says to run `taxilane emulator start` before every use of the emulator, with `--wait` in the background when the pool is full, never to run `adb kill-server` nor pass `-s`, `-e` or `-d` to `adb`, and to see `taxilane guide resources`

#### Scenario: Devices line with agent-device
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the emulator and ios-simulator providers, and agent-device is installed
- **THEN** the devices line says to pass `--platform android --serial "$ANDROID_SERIAL"` or `--platform ios --udid "$IOS_SIMULATOR_UDID"` to `agent-device open`, never empty

#### Scenario: Devices line with agent-device on one platform
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the ios-simulator provider and not the emulator provider, and agent-device is installed
- **THEN** the devices line says to pass `--udid "$IOS_SIMULATOR_UDID"` to `agent-device open` and doesn't mention `--serial`

#### Scenario: Only the declared devices
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the ios-simulator provider and not the emulator provider
- **THEN** the devices line names `taxilane simulator start` and `-destination "id=$IOS_SIMULATOR_UDID"`, and doesn't mention the emulator, `adb` or `android`

#### Scenario: Dependencies line
- **WHEN** a Claude Code session starts in a worktree of a repository that declares the node and python providers, with `pnpm-lock.yaml` and `uv.lock`
- **THEN** one line says to run `pnpm install` after `package.json` or `pnpm-lock.yaml` change and `uv sync` after `pyproject.toml` or `uv.lock` change, and never to link or copy `node_modules` or `.venv` from another worktree

#### Scenario: Backend without dependencies
- **WHEN** a Claude Code session starts in a worktree of a repository that declares only the docker-compose provider
- **THEN** the context has neither a devices line nor a dependencies line

#### Scenario: Guide unchanged
- **WHEN** the user runs `taxilane guide resources` in a repository that declares the emulator provider
- **THEN** the output still includes the full emulator rule, with `adb start-server` and the `-s`, `-e` and `-d` flags

### Requirement: Agents open sessions without taking the focus
Whichever the runner in use is, the `parallel` topic and the context injected at session start SHALL include `--no-focus` in the commands that open another session, and the topic SHALL say to leave it out when the person asks to be taken there. When the runner is Orca or the Herdr app, the topic SHALL also say that it has to be open already, and to ask the person to open it when it's closed.

#### Scenario: Session start with Herdr in use
- **WHEN** the runner in use is Herdr, Herdr is installed, and a Claude Code session starts in a worktree
- **THEN** the context says to open another session with `taxilane open <id> --herdr --no-focus`

#### Scenario: The person wants to go there
- **WHEN** the runner in use is available and the user runs `taxilane guide parallel`
- **THEN** the output says to leave `--no-focus` out when the person asks to be taken to the session

#### Scenario: Session start with the Herdr app in use
- **WHEN** the runner in use is the Herdr app, it's installed, and a Claude Code session starts in a worktree
- **THEN** the context says to open another session with `taxilane open <id> --herdr-app --no-focus`

#### Scenario: Guide with Orca in use
- **WHEN** Orca is the runner in use and installed, and the user runs `taxilane guide parallel`
- **THEN** the output says Orca has to be open already, and to ask the person to open it when it's closed
