## ADDED Requirements

### Requirement: Paths shown escaped are hidden too
A path that the app or the report hides SHALL also be hidden when it appears with its invisible characters escaped. The report SHALL have a placeholder instead of a multirepo's name.

#### Scenario: Multirepo folder with an invisible character
- **WHEN** the installation check reports a problem in a multirepo whose folder is `/Users/jane/Acme product`, with a U+200B in its last name, and the user copies the report
- **THEN** the report has a placeholder instead of the whole path, and neither `Acme` nor `jane` appears in it
