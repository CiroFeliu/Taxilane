# Spec Delta

## ADDED Requirements

### Requirement: The SessionEnd hook has time to finish
`taxilane hooks install` SHALL write Taxilane's `SessionEnd` hook with a time limit of 10 seconds, so Claude Code doesn't cancel it after its default of 1.5 seconds. A `SessionEnd` hook of Taxilane's without a time limit, or with a shorter one, SHALL read as outdated, and installing SHALL give it the 10 seconds, keeping the hook's other fields. A longer time limit SHALL be kept: the hook reads as installed, and installing keeps that limit when it rewrites the hook for another reason.

#### Scenario: Install
- **WHEN** the user runs `taxilane hooks install --yes`
- **THEN** the `SessionEnd` entry that runs `taxilane hook agent-state` has `"timeout": 10`

#### Scenario: Installed by an earlier version
- **WHEN** the settings have every Taxilane hook and the `SessionEnd` one has no time limit
- **THEN** `taxilane hooks status` says the hooks are outdated naming `SessionEnd`, and installing adds the time limit, leaving a single `SessionEnd` hook from Taxilane and the other events unchanged

#### Scenario: Hook with other fields set by hand
- **WHEN** Taxilane's `SessionEnd` hook has `"shell": "powershell"` and no time limit, and the user runs `taxilane hooks install --yes`
- **THEN** the hook keeps `"shell": "powershell"` and gains `"timeout": 10`

#### Scenario: Shorter time limit
- **WHEN** Taxilane's `SessionEnd` hook has `"timeout": 5`
- **THEN** the hooks read as outdated and installing sets it to 10

#### Scenario: Longer time limit set by hand
- **WHEN** Taxilane's `SessionEnd` hook has `"timeout": 30`
- **THEN** the hooks read as installed and installing writes nothing

#### Scenario: Longer time limit on a hook from ShogunAi
- **WHEN** the `SessionEnd` hook runs `shogun hook agent-state` with `"timeout": 30` and the user runs `taxilane hooks install --yes`
- **THEN** the hook runs `taxilane hook agent-state` and keeps `"timeout": 30`

#### Scenario: Time limit on another hook
- **WHEN** the user gave Taxilane's `Stop` hook a time limit by hand
- **THEN** the hooks read as installed and installing writes nothing
