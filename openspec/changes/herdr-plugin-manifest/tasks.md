# Tasks

## 1. Plugin manifest

- [ ] 1.1 Add a test to `HerdrPluginManifestTest` that the manifest's `version` is a plain `X.Y.Z` version (`^\d+\.\d+\.\d+$`). Verify: `./gradlew :cli:test --tests '*HerdrPluginManifestTest*'`
- [ ] 1.2 Set `version = "1.2.0"` and the new `description` from `design.md` in `integrations/herdr/herdr-plugin.toml`. Verify: the manifest test passes, and parse the file with `python3 -c 'import tomllib;tomllib.load(open("integrations/herdr/herdr-plugin.toml","rb"))'`
- [ ] 1.3 Update the "What it does" summary in `integrations/herdr/README.md` if it no longer matches the description (Compose project name and ports, capped build daemons). Verify: reading it against `design.md`

## 2. Release candidate check

- [ ] 2.1 Add a `herdr-plugin-version` job to `.github/workflows/release-candidate.yml`: runs only when `github.ref` starts with `refs/heads/release/`, read-only checkout, reads the manifest's `version` and fails with both values when it isn't the branch's version; `package` doesn't depend on it. Verify: run the job's script locally against the manifest with a matching and a non-matching version (both outcomes and messages), and `actionlint` if installed

## 3. Release process docs

- [ ] 3.1 In `docs/process/release.md` step 1, add bumping `integrations/herdr/herdr-plugin.toml`'s `version` on `develop` (a pull request) before cutting `release/X.X.X`, why (Herdr reads the default branch; release branches don't return to `develop`), and the new check in step 2's `Release candidate` bullet. Same in `release.es.md`. Verify: `mkdocs build --strict`

## 4. Validation

- [ ] 4.1 Run `./gradlew test koverVerify` and `openspec validate herdr-plugin-manifest --strict`; both pass

## Workflow follow-up

- Code review (`code-review high`), archive the change, implementation commit, push, pull request to `develop`.
