#!/usr/bin/env bash
# Prints the release body: feat/fix/perf/refactor commits since the previous v* tag.
set -euo pipefail

rev="${1:-HEAD}"
# A truncated history would silently lose commits from the range.
if [[ "$(git rev-parse --is-shallow-repository)" == true ]]; then
  echo 'release notes need the full history: git fetch --unshallow' >&2
  exit 1
fi
range="$rev"
# A root commit has no parent, so there is no previous tag to describe from.
if git rev-parse --verify --quiet "${rev}^" >/dev/null; then
  merged="$(git tag --list 'v*' --merged "${rev}^")"
  if [[ -n "$merged" ]]; then
    range="$(git describe --tags --abbrev=0 --match 'v*' "${rev}^")..${rev}"
  fi
fi

section() {
  local types="$1" heading="$2" body
  body="$(git log --no-merges --reverse --abbrev=7 --format='%h %s' "$range" |
    sed -nE \
      -e "s/^([0-9a-f]+) (${types})\\(([^)]*)\\)!?: (.*)$/- \\3: \\4 (\\1)/p" \
      -e "s/^([0-9a-f]+) (${types})!?: (.*)$/- \\3 (\\1)/p")"
  [[ -n "$body" ]] && printf '%s\n%s\n' "$heading" "$body"
  return 0
}

feat="$(section feat '## Features')"
fix="$(section fix '## Fixes')"
improvements="$(section 'perf|refactor' '## Improvements')"
parts=()
[[ -n "$feat" ]] && parts+=("$feat")
[[ -n "$fix" ]] && parts+=("$fix")
[[ -n "$improvements" ]] && parts+=("$improvements")
first=1
for part in "${parts[@]}"; do
  if ((first)); then
    printf '%s\n' "$part"
    first=0
  else
    printf '\n%s\n' "$part"
  fi
done
