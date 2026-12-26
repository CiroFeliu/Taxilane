#!/usr/bin/env bash
set -uo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
docs_only="$here/docs-only.sh"
repository="$(cd "$here/../.." && pwd)"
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

check_workflow_command() {
  local name="$1" expected="$2" files="$3" command output status
  command="$(grep -F '.github/tests/docs-only.sh' "$repository/.github/workflows/tests.yml" | grep -F 'docs_only=')"
  if [ "$(printf '%s' "$command" | grep -c '')" -ne 1 ]; then
    echo "FAIL $name: expected one line of tests.yml to call docs-only.sh, found '$command'"
    failures=$((failures + 1))
    return
  fi
  output="$(cd "$repository" && bash --noprofile --norc -eo pipefail -c "files=\"\$(cat)\"
$command
echo \"\$docs_only\"" <<< "$files" 2>&1)"
  status=$?
  if [ "$status" -ne 0 ] || [ "$output" != "$expected" ]; then
    echo "FAIL $name: printed '$output' and exited $status, expected '$expected' and 0"
    failures=$((failures + 1))
    return
  fi
  echo "ok   $name"
}

long_list() {
  local suffix="$1" i
  for ((i = 0; i < 3000; i++)); do
    echo "core/src/main/kotlin/dev/taxilane/domain/usecase/generated/GeneratedUseCase$i$suffix"
  done
}

check "docs pages" true $'docs/process/branching.md\ndocs/assets/logo.png\n'
check "openspec change" true $'openspec/changes/a/proposal.md\nopenspec/changes/a/.openspec.yaml\n'
check "mkdocs configuration" true $'mkdocs.yml\nrequirements-docs.txt\n'
check "docs dependencies" true $'requirements-docs.in\nrequirements-docs.txt\n'
check "nested docs dependencies" false $'sub/requirements-docs.in\n'
check "mkdocs scripts" true $'scripts/mkdocs/changelog_hook.py\n'
check "release notes" true $'.github/release-notes/1.5.0.json\n'
check "markdown anywhere" true $'AGENTS.md\ncore/README.md\n'
check "page a test reads" false $'docs/guide/cli.md\n'
check "translated page a test reads" false $'docs/guide/cli.es.md\n'
check "page a test reads and other docs" false $'docs/guide/cli.md\ndocs/roadmap.md\n'
check "other docs and a page a test reads" false $'docs/roadmap.md\ndocs/guide/cli.md\n'
check "other guide page" true $'docs/guide/index.md\n'
check "code before docs" false $'core/build.gradle.kts\ndocs/roadmap.md\n'
check "docs and code" false $'docs/roadmap.md\ncli/src/main/kotlin/dev/taxilane/cli/Main.kt\n'
check "only code" false $'core/build.gradle.kts\n'
check "workflow" false $'.github/workflows/tests.yml\n'
check "no files" false ''
check "kotlin file named docs" false $'core/src/main/kotlin/docs.kt\n'
check "nested mkdocs file" false $'sub/mkdocs.yml\n'
check "nested requirements file" false $'sub/requirements-docs.txt\n'
check "docs folder elsewhere" false $'core/docs/notes.txt\n'
check "other scripts" false $'scripts/release.sh\n'
check "quoted name" false $'"docs/caf\\303\\251.kt"\n'
check_workflow_command "workflow command with a long list of code" false "$(long_list .kt)"
check_workflow_command "workflow command with a long list of docs" true "$(long_list .md)"

if [ "$failures" -gt 0 ]; then
  echo "$failures docs-only case(s) failed"
  exit 1
fi
