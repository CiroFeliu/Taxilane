#!/usr/bin/env bash
set -euo pipefail

version="$1"
commit="$2"
tag="v${version}"
ref="refs/tags/${tag}"

if ! remote_refs="$(git ls-remote origin "$ref" "${ref}^{}")"; then
  echo "::error::The tags of ${GITHUB_REPOSITORY} can't be read, so ${tag} wasn't created."
  exit 1
fi

tagged_commit="$(awk -v ref="$ref" '
  $2 == ref { direct = $1 }
  $2 == ref "^{}" { peeled = $1 }
  END { print (peeled != "" ? peeled : direct) }
' <<<"$remote_refs")"

if [ -z "$tagged_commit" ]; then
  gh api "repos/${GITHUB_REPOSITORY}/git/refs" -f ref="$ref" -f sha="$commit"
elif [ "$tagged_commit" = "$commit" ]; then
  echo "${tag} already points to the release commit ${commit}, so it is kept."
else
  echo "::error::${tag} already points to ${tagged_commit}, not to the release commit ${commit}."
  exit 1
fi
