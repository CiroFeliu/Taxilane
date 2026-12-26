# Spec Delta

## ADDED Requirements

### Requirement: The engine is assembled without defaults
No constructor parameter of the engine, its ports, its options, an agent launcher or an agent runner SHALL have a default value, except for the classes on an exception list, each listed with how many of its parameters have one. The check SHALL fail when a listed count doesn't match the code, and when the engine, its ports or its options are no longer found.

#### Scenario: New optional port
- **WHEN** a change adds a port to the engine's ports with a default that does nothing
- **THEN** the tests fail naming the class and the parameter

#### Scenario: New launcher option
- **WHEN** a change adds a parameter with a default value to an agent launcher that isn't listed
- **THEN** the tests fail naming the launcher and the parameter

#### Scenario: Listed class gains a default
- **WHEN** a change adds a defaulted parameter to a listed class
- **THEN** the tests fail naming the class, its count of defaulted parameters and the listed one

#### Scenario: Defaults removed
- **WHEN** a listed class ends up with fewer defaulted parameters than listed
- **THEN** the tests fail asking to lower or remove its entry

#### Scenario: Checked class renamed
- **WHEN** a change renames the class that holds the engine's ports without updating the rule
- **THEN** the tests fail naming the class that is no longer found

### Requirement: Engine default counts are never raised against the base branch
On a pull request, the check SHALL also compare with the merge-base, and fail when a listed count of defaulted parameters of the classes the engine is assembled from is raised, or a class is added to that list, naming the entry and its values.

#### Scenario: Count raised
- **WHEN** a pull request adds a default to a listed launcher and raises its count
- **THEN** the check fails naming the launcher and both counts

#### Scenario: Class added to the list
- **WHEN** a pull request adds a runner that wasn't listed in the merge-base to the list
- **THEN** the check fails naming the runner

#### Scenario: List missing in the base
- **WHEN** the merge-base has no such list yet
- **THEN** the check reports nothing for its entries
