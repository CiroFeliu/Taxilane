#!/usr/bin/env bash
set -uo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
docs_only="$here/docs-only.sh"
failures=0

check() {
  local name="$1" expected="$2" files="$3" output
  output="$(printf '%s' "$files" | "$docs_only" 2>&1)"
  if [ "$output" != "$expected" ]; then
    echo "FAIL $name: printed '$output', expected '$expected'"
    failures=$((failures + 1))
    return
  fi
  echo "ok   $name"
}

check "docs pages" true $'docs/process/branching.md\ndocs/assets/logo.png\n'
check "openspec change" true $'openspec/changes/a/proposal.md\nopenspec/changes/a/.openspec.yaml\n'
check "mkdocs configuration" true $'mkdocs.yml\nrequirements-docs.txt\n'
check "docs dependencies" true $'requirements-docs.in\nrequirements-docs.txt\n'
check "nested docs dependencies" false $'sub/requirements-docs.in\n'
check "mkdocs scripts" true $'scripts/mkdocs/changelog_hook.py\n'
check "release notes" true $'.github/release-notes/1.5.0.json\n'
check "markdown anywhere" true $'AGENTS.md\ncore/README.md\n'
check "docs and code" false $'docs/guide/cli.md\ncli/src/main/kotlin/dev/taxilane/cli/Main.kt\n'
check "only code" false $'core/build.gradle.kts\n'
check "workflow" false $'.github/workflows/tests.yml\n'
check "no files" false ''
check "kotlin file named docs" false $'core/src/main/kotlin/docs.kt\n'
check "nested mkdocs file" false $'sub/mkdocs.yml\n'
check "nested requirements file" false $'sub/requirements-docs.txt\n'
check "docs folder elsewhere" false $'core/docs/notes.txt\n'
check "other scripts" false $'scripts/release.sh\n'
check "quoted name" false $'"docs/caf\\303\\251.kt"\n'

if [ "$failures" -gt 0 ]; then
  echo "$failures docs-only case(s) failed"
  exit 1
fi
