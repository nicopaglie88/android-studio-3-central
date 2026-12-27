"""Build the bounded Reykjavík street basemap used solely by Android CI.
Input: OSM highway features exported with osmium, licensed ODbL 1.0.
Map: original simple style, no tiles fetched from third-party tile servers.
"""
import io
import json
import math
import sqlite3
import sys
from pathlib import Path
from PIL import Image, ImageDraw


ATTRIBUTION = "© OpenStreetMap contributors"
LICENSE = "https://www.openstreetmap.org/copyright"
SOURCE = "https://download.geofabrik.de/europe/iceland.html"
BOUNDS = (-21.99, 64.10, -21.87, 64.19)
TILE = 256
ZOOMS = (13, 14, 15)
BACKGROUND = (39, 51, 58)

def world(lon, lat, zoom):
    scale = TILE * (1 << zoom)
    return (lon + 180) * scale / 360, (1 - math.asinh(math.tan(math.radians(lat))) / math.pi) * scale / 2

def features(path):
    selected = []
    with path.open(encoding="utf-8") as data:
        for record in data:
            obj = json.loads(record.strip("\x1e\n"))
            geometry = obj.get("geometry") or {}
            highway = (obj.get("properties") or {}).get("highway")
            if geometry.get("type") != "LineString" or not highway:
                continue
            points = [(lon, lat) for lon, lat, *_ in geometry["coordinates"]]
            if len(points) < 2:
                continue
            main = highway in {"motorway", "trunk", "primary", "secondary", "tertiary",
                               "motorway_link", "trunk_link", "primary_link"}
            selected.append((main, points))
    assert 100 <= len(selected) <= 30_000, "Unexpected number of public road features"
    return sorted(selected, key=lambda row: row[0])

def generate(source, target, digest):
    roads = features(source)
    with sqlite3.connect(target) as db:
        db.executescript(
            "CREATE TABLE metadata(name TEXT PRIMARY KEY, value TEXT NOT NULL);"
            "CREATE TABLE tiles(zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB,"
            " PRIMARY KEY(zoom_level,tile_column,tile_row));"
        )
        db.executemany("INSERT INTO metadata VALUES(?,?)", {
            "name": "Reykjavík CI streets", "format": "png", "type": "baselayer", "version": "1.3",
            "attribution": ATTRIBUTION, "description": LICENSE + " • " + SOURCE,
            "source_sha256": digest, "bounds": ",".join(map(str, BOUNDS)),
            "minzoom": str(min(ZOOMS)), "maxzoom": str(max(ZOOMS)),
        }.items())
        tiles_written = 0
        affected = 0
        for z in ZOOMS:
            left, top = world(BOUNDS[0], BOUNDS[3], z)
            right, bottom = world(BOUNDS[2], BOUNDS[1], z)
            pixel_bounds = (int(left) // TILE, int(top) // TILE, int(right) // TILE, int(bottom) // TILE)
            x0, y0, x1, y1 = pixel_bounds
            assert 0 < (x1 - x0 + 1) * (y1 - y0 + 1) <= 300
            sheet = Image.new("RGB", ((x1 - x0 + 1) * TILE, (y1 - y0 + 1) * TILE), BACKGROUND)
            draw = ImageDraw.Draw(sheet)
            for main, coords in roads:
                path = [world(lon, lat, z) for lon, lat in coords]
                line = [(round(px - x0 * TILE), round(py - y0 * TILE)) for px, py in path]
                draw.line(line, fill=(226, 198, 134) if main else (133, 151, 158),
                          width=(4 if main else 2), joint="curve")
            for x in range(x0, x1 + 1):
                for y in range(y0, y1 + 1):
                    a, b = (x - x0) * TILE, (y - y0) * TILE
                    image = sheet.crop((a, b, a + TILE, b + TILE))
                    if image.getcolors(5) != [(TILE * TILE, BACKGROUND)]:
                        affected += 1
                    with io.BytesIO() as data:
                        image.save(data, format="PNG")
                        db.execute("INSERT INTO tiles VALUES(?,?,?,?)", (z, x, (1 << z) - 1 - y, data.getvalue()))
                    tiles_written += 1
        assert affected > 10, "Street data did not appear in the subset"
        print(f"Rendered real public OSM streets: {len(roads)} features, {tiles_written} tiles, {affected} with roads")

if __name__ == "__main__":
    source, target, digest = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3]
    assert 0 < source.stat().st_size <= 16_000_000 and len(digest) == 64
    generate(source, target, digest)
    assert 0 < target.stat().st_size <= 8_000_000
