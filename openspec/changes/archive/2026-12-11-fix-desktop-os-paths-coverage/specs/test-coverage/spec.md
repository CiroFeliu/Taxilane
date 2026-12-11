## ADDED Requirements

### Requirement: Desktop coverage doesn't depend on the measuring system
The desktop app's coverage report SHALL be the same whether its tests run on macOS or on a headless Linux machine: code that depends on the operating system SHALL take it as a parameter so its tests cover every system's path on any machine. The only lines allowed to differ SHALL be those of adapters that need a display to run at all, such as the one around AWT's `Desktop`, and a headless machine SHALL still meet the desktop app's floors.

#### Scenario: Same commit on macOS and on headless Linux
- **WHEN** the desktop app's coverage report is produced on macOS and on a headless Linux machine from the same commit
- **THEN** their lines and branches differ only in adapters that need a display, or in paths the end-to-end tests reach depending on timing on any system

#### Scenario: Floors on a headless Linux machine
- **WHEN** the desktop app's coverage verification runs on a headless Linux machine
- **THEN** it meets the same floors as on macOS

#### Scenario: Code for one system
- **WHEN** a change adds a path that only one operating system takes
- **THEN** that path takes the system as a parameter and its tests run it on every machine
