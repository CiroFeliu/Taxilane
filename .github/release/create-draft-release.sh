#!/usr/bin/env bash
set -euo pipefail

version="$1"
title="$2"
tag="v${version}"

if ! listed="$(gh api --paginate "repos/${GITHUB_REPOSITORY}/releases?per_page=100" \
  --jq '.[] | {tag_name, draft, html_url}')"; then
  echo "::error::The releases of ${GITHUB_REPOSITORY} can't be read, so ${tag} wasn't created."
  exit 1
fi
existing="$(jq -s --arg tag "$tag" '[.[] | select(.tag_name == $tag)]' <<<"$listed")"
count="$(jq 'length' <<<"$existing")"

if [ "$count" -gt 1 ]; then
  echo "::error::${tag} has ${count} releases. Delete the ones that aren't wanted and run the job again."
  exit 1
fi
if [ "$count" -eq 1 ]; then
  url="$(jq -r '.[0].html_url' <<<"$existing")"
  if [ "$(jq '.[0].draft' <<<"$existing")" != "true" ]; then
    echo "::error::${tag} is already published: ${url}"
    exit 1
  fi
  echo "::notice::${tag} already has a draft release, which is kept with its title and notes: ${url}"
  exit 0
fi

english_notes=".github/release-notes/${version}.md"
spanish_notes=".github/release-notes/${version}.es.md"
body_file="${RUNNER_TEMP}/release-notes.md"
if [ -f "$english_notes" ]; then
  {
    printf '<!-- taxilane:notes:en -->\n<!-- shogunai:notes:en -->\n\n%s\n\n<!-- /shogunai:notes:en -->\n<!-- /taxilane:notes:en -->\n' "$(cat "$english_notes")"
    if [ -f "$spanish_notes" ]; then
      printf '\n<details>\n<summary>Español</summary>\n\n<!-- taxilane:notes:es -->\n<!-- shogunai:notes:es -->\n\n%s\n\n<!-- /shogunai:notes:es -->\n<!-- /taxilane:notes:es -->\n\n</details>\n' "$(cat "$spanish_notes")"
    fi
  } > "$body_file"
  if [ ! -f "$spanish_notes" ]; then
    echo "::warning::${spanish_notes} is missing; the release notes will only be in English."
  fi
  notes_args=(--notes-file "$body_file")
else
  missing="${english_notes} is"
  if [ ! -f "$spanish_notes" ]; then
    missing="${english_notes} and ${spanish_notes} are"
  fi
  echo "::warning::${missing} missing; the release will use GitHub's generated notes."
  notes_args=(--generate-notes)
fi

gh release create "$tag" \
  --repo "$GITHUB_REPOSITORY" \
  --title "$title" \
  --verify-tag \
  --draft \
  "${notes_args[@]}"
