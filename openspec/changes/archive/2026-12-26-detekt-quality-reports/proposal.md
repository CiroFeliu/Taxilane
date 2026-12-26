# Proposal

## Why

detekt's findings, over a thousand of them held in baselines, are only visible as entries in XML files: nobody can see where they concentrate or how fast they go down. The quality dashboard was meant to show them once detekt reached `develop`, and it has.

## What Changes

- The `Quality` workflow runs detekt before the analysis and each module passes its reports to SonarQube Cloud.
- Those reports hold every finding, baseline included. detekt's normal reports leave the baseline out, so today they are empty; the workflow asks for full reports instead.
- A finding or a crash of detekt never stops the analysis from being published.
- The `Sonar configuration` check also fails when a module passes no detekt report.
- The dashboard's documentation and the roadmap stop listing this as pending.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `quality-dashboard`: the analysis includes detekt's findings, and the configuration check covers their reports.

## Impact

The root `build.gradle.kts`, `quality.yml`, `sonar-config.yml`, the quality dashboard page and the roadmap, in both languages. The open issues on the dashboard go from about 95 to about 1,430 with the first analysis. The detekt barrier, its configuration and its baselines don't change.

## Non-goals

- Fixing findings, regenerating baselines or changing `detekt.yml`.
- Analysing pull requests, or making the dashboard a barrier.
