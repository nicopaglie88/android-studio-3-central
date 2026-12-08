#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C
sourceDir=$(cd "$(dirname "$0")" && pwd)
cd "$sourceDir"
sha256sum -c SHA256SUMS
sandbox=$(mktemp -d)
trap 'rm -rf -- "$sandbox"' EXIT
cp base/source-freshness.mjs "$sandbox/"
mkdir "$sandbox/tests"
cp tests/check.mjs "$sandbox/tests/"
cd "$sandbox"
git apply --check "$sourceDir/patches/104-freshness.patch"
git apply "$sourceDir/patches/104-freshness.patch"
node --check source-freshness.mjs
node tests/check.mjs
sha256sum source-freshness.mjs
