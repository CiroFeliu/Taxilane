# Spec Delta

## MODIFIED Requirements

### Requirement: The engine is assembled without defaults
No constructor parameter of the engine, its ports, its options, the lookups of the devices shown in Orca, an agent launcher or an agent runner SHALL have a default value, except for the classes on an exception list, each listed with how many of its parameters have one. The check SHALL fail when a listed count doesn't match the code, and when the engine, its ports, its options or those lookups are no longer found.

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

#### Scenario: New device lookup
- **WHEN** a change adds a lookup of a device to show in Orca with a default that finds none
- **THEN** the tests fail naming the class and the lookup
