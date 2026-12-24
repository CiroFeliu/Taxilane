## ADDED Requirements

### Requirement: The sidebar colours never damage Herdr's config
When adding the sidebar layout, Taxilane SHALL keep a linked config a link, SHALL leave alone a config it can't read or write, and SHALL try again at a later report, without leaving the layout in the config, when Herdr doesn't answer the reload.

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
- **WHEN** Herdr's `config.toml` can be read but not written
- **THEN** Taxilane leaves it as it is and tries again at the next report

## MODIFIED Requirements

### Requirement: Herdr's sidebar colours Taxilane's states
The first time the background report runs, Taxilane SHALL add to the `config.toml` Herdr reads (`HERDR_CONFIG_PATH`, else `$XDG_CONFIG_HOME/herdr/`, else `%APPDATA%\herdr\` on Windows, else `~/.config/herdr/`) a sidebar layout that shows the `state_text` token coloured by Taxilane's labels in every language, and reload Herdr's config. It SHALL do it once per user, SHALL NOT touch a config that already lays out the sidebar, and SHALL restore the file when Herdr doesn't apply the layout cleanly.

#### Scenario: Update without configuring anything
- **WHEN** a user whose Herdr config doesn't mention the sidebar updates Taxilane and a Claude session reports its first state
- **THEN** Herdr's config gains the coloured layout, Herdr reloads it, and the sidebar shows `te necesita` in amber, `terminado` in green and `en segundo plano` in blue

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
- **WHEN** Herdr answers the reload after Taxilane added the layout with diagnostics or without applying it
- **THEN** Taxilane restores the config as it was and doesn't try again
