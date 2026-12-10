#!/usr/bin/env bash
set -euo pipefail
test_apk="$(realpath "$1")"
destination="$(realpath -m "$2")"
stage="$(mktemp -d)"
trap 'rm -rf -- "$stage"' EXIT
mkdir -p "$stage/profiles" "$stage/segments"
cp ci/verona-qa/preview.mbtiles "$stage/preview.mbtiles"
for entry in profiles/car-fast.brf profiles/lookups.dat; do
  unzip -p "$test_apk" "assets/routing_fixture/$entry" > "$stage/$entry"
done
curl --proto '=https' --max-time 100 --max-filesize 205000000 --fail --silent --show-error \
  'https://brouter.de/brouter/segments4/E10_N45.rd5' -o "$stage/segments/E10_N45.rd5"
(
  cd "$stage"
  sha256sum --check <<'CHECKS'
75249277b373dcfe70b9b2b3d46dbc9ca4ed382f3059d4ace63d74e77279c56d  preview.mbtiles
cbcaa6e795e7f1f0b2299569169b34b7821438caa157bf4b6b44d0a8cb2f1cef  profiles/car-fast.brf
bf8fc3b2c052b7204e9c5a8d78e4d6ab6b125d3236a943f34583b838c477f419  profiles/lookups.dat
9cab526b5de9aeb87cb83d561bfb8f8f6ecb1008eee6e0b36cc3f51760e7ba68  segments/E10_N45.rd5
CHECKS
  test ! -e "$destination"
  zip -q -0 "$destination" preview.mbtiles profiles/car-fast.brf profiles/lookups.dat segments/E10_N45.rd5
)
