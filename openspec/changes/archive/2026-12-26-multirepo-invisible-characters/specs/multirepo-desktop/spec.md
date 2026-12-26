## ADDED Requirements

### Requirement: Names and paths with their invisible characters escaped in the app
Wherever the app shows a multirepo's name, its folder or one of its paths, it SHALL show each invisible character as its `\u` escape: the sidebar and its tooltips, the multirepo's view, its settings, its dialogs, the installation check and the errors. A field the user edits SHALL keep the exact value.

#### Scenario: Unavailable multirepo
- **WHEN** a known multirepo's folder is named `product` with a U+202E in it and can't be reached
- **THEN** the sidebar, its tooltip, the unavailable view and the dialog to remove it show the name and the folder with `\u202e`

#### Scenario: Available multirepo without a declared name
- **WHEN** an approved multirepo takes its name from a folder with a U+200B in it
- **THEN** the sidebar, the title of its view and the dialog to delete it show the name with `\u200b`

#### Scenario: Error about a multirepo
- **WHEN** an action fails because the declaration in that folder isn't valid
- **THEN** the error shows the path with `\u200b`, in English and in Spanish

#### Scenario: Error with several lines
- **WHEN** a multirepo couldn't be read because Git failed with an error of several lines
- **THEN** its line breaks are kept
