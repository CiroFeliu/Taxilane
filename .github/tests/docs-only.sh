#!/usr/bin/env bash
set -euo pipefail

docs=false
suite=false
while IFS= read -r file; do
  [ -z "$file" ] && continue
  case "$file" in
    docs/guide/cli.md | docs/guide/cli.es.md)
      suite=true
      ;;
    docs/* | openspec/* | scripts/mkdocs/* | .github/release-notes/* | mkdocs.yml | requirements-docs.in | requirements-docs.txt | *.md)
      docs=true
      ;;
    *)
      suite=true
      ;;
  esac
done

if [ "$docs" = true ] && [ "$suite" = false ]; then
  echo true
else
  echo false
fi
