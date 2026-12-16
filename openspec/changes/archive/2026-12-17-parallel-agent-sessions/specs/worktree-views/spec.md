## MODIFIED Requirements

### Requirement: Nothing active
When no worktree is "Waiting for you", and the statuses have been read and no text filter is active, "Active" SHALL say "Nothing needs you" with the number of agents working or in background in its worktrees, counting each session of an agent, or that none is working, and offer "See all worktrees". The notice SHALL sit above the other groups, or alone when the view lists nothing. It SHALL use neutral colors, not a warning or an empty-inbox illustration.

#### Scenario: Agents working, nothing waiting
- **WHEN** two worktrees have a working agent, one is "Unfinished" and none is "Waiting for you"
- **THEN** "Active" shows "Nothing needs you" with "2 agents working" and "See all worktrees" above the "Agent working" and "Unfinished" groups

#### Scenario: Several sessions in one worktree
- **WHEN** six Claude sessions are working in the main checkout and nothing waits
- **THEN** "Active" shows "Nothing needs you" with "6 agents working"

#### Scenario: Everything finished
- **WHEN** every worktree of every project is clean and merged, inactive or the main one, with no agent
- **THEN** "Active" shows only "Nothing needs you", says no agent is working, and offers "See all worktrees"

#### Scenario: Something waits
- **WHEN** one worktree's agent is done
- **THEN** "Active" doesn't show "Nothing needs you"

#### Scenario: See all worktrees
- **WHEN** the user activates "See all worktrees" in the notice
- **THEN** the "All worktrees" view opens

#### Scenario: Agent in background counts as working
- **WHEN** one worktree's agent is working, another's runs in background and none is "Waiting for you"
- **THEN** "Active" shows "Nothing needs you" with "2 agents working"
