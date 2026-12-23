# Tasks

## 1. Write through links

- [ ] 1.1 Add the contract scenarios (writing over a link updates the target and keeps the link; writing over a broken link leaves a regular file) and see the first one fail against both implementations
- [ ] 1.2 Make `NioFileManager.writeText` and `InMemoryFileManager.writeText` write to the link's target, and verify the battery passes for both

## 2. Sidebar colours

- [ ] 2.1 Add regression tests for `XDG_CONFIG_HOME`, a linked config and a reload that fails once, and see them fail
- [ ] 2.2 Add `configPath()` to `HerdrConfigSource` and use it in `HerdrSidebarColors` and its wiring; verify the path and link tests pass
- [ ] 2.3 Retry failed reloads, and leave unreadable, broken-link and unwritable configs alone; verify with one test for each

## 3. Barrier

- [ ] 3.1 Add the architecture rule for Herdr's config path with its own tests, and verify it reports the old code and passes on the repository

## 4. Documentation

- [ ] 4.1 Update `agents`, `guide/configuration`, `architecture/infrastructure` and `architecture/overview` in both languages

## 5. Integration checks

- [ ] 5.1 Verify `./gradlew test koverVerify`, `./gradlew detekt detektBaselineCheck` and the ratchet against `origin/develop` pass
