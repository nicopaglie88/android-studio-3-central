"""Package only the public Reykjavík CI preview. Does not install on a device.

The independent manifest is intended for optional DEV builds; it is not read from
the same untrusted directory as the map. This bundle never enters the ordinary APK.
"""
import hashlib
import json
import sys
import zipfile
from pathlib import Path

MAPPING = {
    "preview.mbtiles": ("reykjavik.mbtiles", 8_000_000),
    "profiles/car-fast.brf": ("profiles/car-fast.brf", 1_000_000),
    "profiles/lookups.dat": ("profiles/lookups.dat", 8_000_000),
    "segments/W25_N60.rd5": ("segments/W25_N60.rd5", 8_000_000),
}

def checksum(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()

if __name__ == "__main__":
    source, output = Path(sys.argv[1]), Path(sys.argv[2])
    if output.exists():
        raise ValueError("Bundle output already exists")
    paths = {}
    for member, (relative, cap) in MAPPING.items():
        path = source / relative
        if not path.is_file() or path.is_symlink() or not (0 < path.stat().st_size <= cap):
            raise ValueError("Absent or oversized public map component: " + member)
        paths[member] = path

    keys = {member: checksum(path) for member, path in paths.items()}
    manifest = {
        "schema": 1, "minZoom": 13, "maxZoom": 15, "catalogRevision": 1,
        "rasterSha256": keys["preview.mbtiles"],
        "profileSha256": keys["profiles/car-fast.brf"],
        "lookupsSha256": keys["profiles/lookups.dat"],
        "segments": {"W25_N60.rd5": keys["segments/W25_N60.rd5"]},
        "destination": {"id": "public-ci-destination", "label": "Reykjavík · test cartografia",
                        "latitude": 64.150562, "longitude": -21.948338},
    }
    doc = (
        "Host preparation only. This pack is for a public Reykjavík preview, not for driving.\n"
        "The original street data and routing graph: © OpenStreetMap contributors (ODbL 1.0),\n"
        "https://www.openstreetmap.org/copyright\n"
        "The renderer uses https://download.geofabrik.de/europe/iceland.html.\n"
        "Routing data are from https://brouter.de/brouter/segments4/ and profiles from BRouter v1.7.10.\n"
        "Pin the independently reviewed manifest in the DEV application at assets/road-preview-manifest.json.\n"
        "Stage only the files under verified-road-preview/ in the debug application's no_backup area.\n"
        "Do not grant device or location permissions automatically. Never use as a Play artifact.\n"
    )
    manifest_bytes = (json.dumps(manifest, sort_keys=True, ensure_ascii=False) + "\n").encode()
    with zipfile.ZipFile(output, "x", compression=zipfile.ZIP_DEFLATED) as z:
        z.writestr("road-preview-manifest.json", manifest_bytes)
        z.writestr("README.txt", doc)
        for member, file in paths.items():
            z.write(file, "verified-road-preview/" + member)

    with zipfile.ZipFile(output) as z:
        assert z.testzip() is None
        for member, digest in keys.items():
            with z.open("verified-road-preview/" + member) as stream:
                assert hashlib.file_digest(stream, "sha256").hexdigest() == digest
        assert z.read("road-preview-manifest.json") == manifest_bytes
    print("Validated isolated DEV provisioning bundle sha256:", checksum(output))
