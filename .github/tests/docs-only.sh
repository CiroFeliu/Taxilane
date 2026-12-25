#!/usr/bin/env bash
set -euo pipefail

docs_only=false
while IFS= read -r file; do
  [ -z "$file" ] && continue
  case "$file" in
    docs/* | openspec/* | scripts/mkdocs/* | .github/release-notes/* | mkdocs.yml | requirements-docs.in | requirements-docs.txt | *.md)
      docs_only=true
      ;;
    *)
      echo false
      exit 0
      ;;
  esac
done
echo "$docs_only"
