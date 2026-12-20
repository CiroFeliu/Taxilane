# static-analysis Specification

## Purpose

Catches design smells a reviewer misses at scale (long parameter lists, oversized classes and functions, complexity, unsafe calls) with a linter on every module, while tolerating the existing findings in a baseline that can only shrink.

## Requirements

### Requirement: Every module is analysed
The build SHALL run a static analysis of the production and test Kotlin sources of `core`, `cli` and `desktopApp`, with one shared configuration, and SHALL fail on any finding not in the module's baseline.

#### Scenario: New finding
- **WHEN** a change adds to `core` a function with more parameters than the configuration allows
- **THEN** the static analysis fails naming the file, the line and the rule

#### Scenario: Existing finding
- **WHEN** the static analysis runs on code whose finding is in the module's baseline
- **THEN** that finding doesn't fail the build

### Requirement: Baselines describe the current code exactly
Each module SHALL have a baseline of the findings it tolerates, and an entry that no longer matches a finding SHALL fail the build asking to remove it, so fixing a finding also removes its entry.

#### Scenario: Finding fixed
- **WHEN** a change splits a long function whose finding is in the baseline, without removing the entry
- **THEN** the build fails naming the stale entry and its module

#### Scenario: Baseline up to date
- **WHEN** every baseline entry matches a current finding
- **THEN** the baseline check succeeds

### Requirement: Baselines only shrink
A change SHALL NOT add an entry to a baseline: on a pull request, the build SHALL compare each baseline with the one in the merge-base of the change and its base branch, and fail naming every entry that is new.

#### Scenario: Baseline regenerated to hide a finding
- **WHEN** a pull request regenerates a module's baseline so that it gains an entry for a new long method
- **THEN** the ratchet check fails naming the module and the new entry

#### Scenario: Baseline entries removed
- **WHEN** a pull request removes entries from a baseline because their findings were fixed
- **THEN** the ratchet check reports nothing for them

#### Scenario: Entries removed in the base afterwards
- **WHEN** the base branch removes entries from a baseline and the change, which still has them, hasn't merged it
- **THEN** the ratchet check reports nothing for them

### Requirement: Formatting is not part of the analysis
The static analysis SHALL NOT check formatting, and no separate formatter check SHALL run in the build.

#### Scenario: Unusual line wrapping
- **WHEN** a change wraps a call's arguments in a way a formatter would change
- **THEN** the static analysis reports nothing for it
