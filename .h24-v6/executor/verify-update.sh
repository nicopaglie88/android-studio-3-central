#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sha256sum --strict -c SHA256SUMS
d="$(mktemp -d)"
trap 'rm -rf -- "$d"' EXIT
javac --release 17 -d "$d" Evo2UpdateRules.java UpdatePipelineFixture.java
java -cp "$d" it.evoluzione.app.UpdatePipelineFixture
