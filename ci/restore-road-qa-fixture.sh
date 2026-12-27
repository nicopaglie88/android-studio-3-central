#!/usr/bin/env bash
# Private Android QA only. Restore an immutable Reykjavík ODbL fixture, never a user map.
set -euo pipefail
out="${1:?archive output required}"
repo="${GITHUB_REPOSITORY:?}"
fixture='road-preview-public-ci'
digest='9d272bbf526a1535e09c296b38fe9970fe7e40b0b1547597f80751e8f5dd154f'
size=3557093
[[ "$repo" = 'nicopaglie88/android-studio-3-central' ]]
[[ "$(basename "$out")" = "$fixture.zip" && ! -e "$out" ]]
work="$(mktemp -d "${RUNNER_TEMP:?}/road-qa.XXXXXXXX")"
trap 'rm -rf -- "$work"' EXIT

# Every successful compile mirrors the same verified bytes. A recent mirror
# stays usable when the original Actions artifact has reached its retention limit.
# Even with a correct name, no candidate is unpacked as a map until verified.
candidates="$(timeout 20s gh api "repos/$repo/actions/artifacts?name=$fixture&per_page=20" \
    --jq '.artifacts | map(select(.name == "road-preview-public-ci" and .expired == false and .size_in_bytes < 5000000 and .workflow_run.head_branch == "dot/android-dev-build-20261204")) | .[:3] | .[].id' || true)"
for id in $candidates 15853023309; do
    [[ "$id" =~ ^[0-9]+$ ]] || continue
    if ! (ulimit -f 5120; timeout 25s gh api "repos/$repo/actions/artifacts/$id/zip" > "$work/wrapper.zip"); then
        continue
    fi
    if ! (ulimit -f 4096; timeout 6s unzip -p "$work/wrapper.zip" "$fixture.zip" > "$work/payload.zip"); then
        continue
    fi
    [[ "$(wc -c < "$work/payload.zip")" -eq "$size" ]] || continue
    if ! printf '%s  %s\n' "$digest" "$work/payload.zip" | sha256sum --check --status; then
        continue
    fi
    mv -- "$work/payload.zip" "$out"
    printf 'Verified Road Pilot public QA fixture (artifact %s, pinned SHA-256).\n' "$id"
    exit 0
done
printf 'No verified QA map fixture available. Restore the pinned archive from the private owner backup.\n' >&2
exit 1
