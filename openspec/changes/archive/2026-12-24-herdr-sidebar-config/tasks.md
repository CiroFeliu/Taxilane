# Tasks

## 1. Write through links

- [x] 1.1 Add the contract scenarios for writing through a link, a broken link and a plain file, and see the first one fail against both implementations
- [x] 1.2 Add `writeTextThroughLink` to the file managers, keeping the target's permissions, and verify the battery passes for both

## 2. Sidebar colours

- [x] 2.1 Add regression tests for `XDG_CONFIG_HOME`, a linked config and a reload that fails once, and see them fail
- [x] 2.2 Add `configPath()` to `HerdrConfigSource` and use it in `HerdrSidebarColors` and its wiring; verify the path and link tests pass
- [x] 2.3 Retry failed reloads, and leave unreadable, broken-link and unwritable configs alone; verify with one test for each

## 3. Barrier

- [x] 3.1 Add the architecture rule for Herdr's config path with its own tests, and verify it reports the old code and passes on the repository

## 4. Documentation

- [x] 4.1 Update `agents`, `guide/configuration`, `architecture/infrastructure` and `architecture/overview` in both languages

## 5. Integration checks

- [x] 5.1 Verify `./gradlew test koverVerify`, `./gradlew detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
