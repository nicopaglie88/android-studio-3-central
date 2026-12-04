"""Match a visible Android UI node without testing or touching another package."""
import re
import sys
import xml.etree.ElementTree as ET

path, package, mode, label = sys.argv[1:]
if mode not in {"visible", "tap"}:
    raise SystemExit(2)
matches = []
for node in ET.parse(path).iter('node'):
    if node.get("package") != package or (node.get("text") or "").strip().casefold() != label.strip().casefold():
        continue
    rect = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    if not rect or node.get("enabled") != "true":
        continue
    a, b, c, d = map(int, rect.groups())
    if not (a < c and b < d):
        continue
    matches.append(((a + c) // 2, (b + d) // 2))
if not matches or mode == "tap" and len(set(matches)) != 1:
    raise SystemExit(1)
if mode == "tap":
    print(*matches[0])
