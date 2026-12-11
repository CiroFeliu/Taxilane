## ADDED Requirements

### Requirement: A failed write leaves nothing behind
Every file Taxilane writes atomically, in `~/.taxilane`, in a Git admin folder or in a repository, SHALL be written to a temporary file next to it and moved into place in one step. When writing the temporary file or moving it fails, for any reason, the temporary file SHALL be deleted before the error is reported, and the previous file SHALL be left as it was.

#### Scenario: Move into place fails
- **WHEN** a store writes its file and the move into place fails, for example because a folder already holds that name
- **THEN** the write fails and no temporary file is left in the folder

#### Scenario: Rendering an image fails
- **WHEN** the image of a notification can't be written
- **THEN** no temporary file is left in the images folder and the notification is shown without its image

#### Scenario: User's file written verbatim
- **WHEN** Taxilane replaces a file of the user's with a text that doesn't end in a newline
- **THEN** the file holds exactly that text
