# Spec Delta

## MODIFIED Requirements

### Requirement: Herdr's sidebar colours Taxilane's states
The first time the background report runs, Taxilane SHALL add to the `config.toml` Herdr reads a sidebar layout that shows the `state_text` token coloured by Taxilane's labels in every language, and reload Herdr's config. It SHALL do it once per user, SHALL NOT touch a config that already lays out the sidebar, and SHALL restore the file when Herdr doesn't apply the layout cleanly.

#### Scenario: Update without configuring anything
- **WHEN** a user whose Herdr config doesn't mention the sidebar updates Taxilane and a Claude session reports its first state
- **THEN** Herdr's config gains the coloured layout, Herdr reloads it, and the sidebar shows `te necesita` in amber, `terminado` in green and `en segundo plano` in blue

#### Scenario: Which config Herdr reads
- **WHEN** the first state is reported
- **THEN** the layout goes to the file in `HERDR_CONFIG_PATH`, else `$XDG_CONFIG_HOME/herdr/`, else `%APPDATA%\herdr\` on Windows, else `~/.config/herdr/`

#### Scenario: Config under XDG_CONFIG_HOME
- **WHEN** `XDG_CONFIG_HOME` is set and the first state is reported
- **THEN** the layout is added to `$XDG_CONFIG_HOME/herdr/config.toml` and no other `config.toml` is created

#### Scenario: The user removed the layout
- **WHEN** Taxilane added the layout once and the user deleted it
- **THEN** Taxilane doesn't add it again

#### Scenario: Own sidebar layout
- **WHEN** Herdr's config already has a `[ui.sidebar.agents]` section
- **THEN** Taxilane leaves the config unchanged

#### Scenario: Herdr rejects the layout
- **WHEN** Herdr applies the config as it was but answers the reload with the layout with diagnostics or without applying it
- **THEN** Taxilane restores the config as it was and doesn't try again

### Requirement: The sidebar colours never damage Herdr's config
When adding the sidebar layout, Taxilane SHALL keep a linked config a link, SHALL leave alone a config it can't read or write, SHALL detect a config it can't write before asking Herdr to reload and record it once in the diagnostics log, and SHALL try again at a later report, without leaving the layout in the config, when Herdr doesn't answer the reload.

#### Scenario: Linked config
- **WHEN** Herdr's `config.toml` is a symbolic link into a dotfiles repository
- **THEN** the layout is added to the file in that repository and `config.toml` is still a link to it

#### Scenario: Herdr doesn't answer the reload
- **WHEN** the reload command fails or times out
- **THEN** the config ends as it was, and Taxilane tries again at the next report

#### Scenario: Config edited meanwhile
- **WHEN** the user saves a change to the config while the layout waits for a reload that ends up failing
- **THEN** Taxilane removes only its layout and the user's change stays

#### Scenario: Interrupted report
- **WHEN** the config holds Taxilane's layout because an earlier report was interrupted before it finished
- **THEN** the next report keeps the layout if Herdr applies it and removes it if Herdr rejects it

#### Scenario: Another session reports meanwhile
- **WHEN** a second session reports while the layout is waiting for a reload that ends up failing
- **THEN** Taxilane still tries again at the next report

#### Scenario: Config that can't be read
- **WHEN** Herdr's `config.toml` exists but can't be read, or is a link whose target is gone
- **THEN** Taxilane leaves it as it is

#### Scenario: Config that can't be written
- **WHEN** Herdr's `config.toml` can be read but not written, such as a link to a file managed by Nix, and several states are reported
- **THEN** Taxilane leaves it as it is, records it once in the diagnostics log and doesn't ask Herdr to reload in any of the reports

#### Scenario: Config that becomes writable
- **WHEN** a config Taxilane recorded as impossible to write can be written at a later report
- **THEN** that report adds the layout

#### Scenario: Write that fails for a moment
- **WHEN** the config can be written but the write fails, such as a file held open by an editor
- **THEN** Taxilane leaves it as it is and tries again at the next report

## ADDED Requirements

### Requirement: An unrelated error doesn't cost the sidebar colours
Taxilane SHALL give its sidebar layout up for good only when Herdr doesn't reject the config without it. When Herdr rejects the config for another reason, Taxilane SHALL leave it without the layout and try again at a later report.

#### Scenario: Config Herdr already rejects
- **WHEN** Herdr rejects the config for an unrelated error before Taxilane adds the layout
- **THEN** Taxilane leaves the config as it is, and adds the layout at the first report after the user fixes the error

#### Scenario: Unrelated error during the trial
- **WHEN** Herdr rejects the config with the layout and still rejects it once Taxilane removed the layout
- **THEN** Taxilane doesn't give the colours up, and adds the layout at the first report after the user fixes the error
