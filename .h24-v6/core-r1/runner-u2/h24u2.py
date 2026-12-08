#!/usr/bin/env python3
"""H24-U2 · second cloud process, isolated candidate.

CORE owns project policy, quota, claim, fencing, schedule and readback. This
process receives one authorized envelope in a private attempt directory. It
has no cloud credentials, no network code, no scheduler and no shell inputs.
It only materializes a declared, digest-pinned subset of a private ZIP into
a reproducible candidate package. It does not declare or verify live starts.
"""
from __future__ import annotations

import hashlib
import io
import json
import os
from pathlib import Path, PurePosixPath
import re
import stat
import sys
import zipfile

LANE = "H24-U2-CLOUD"
OPERATION = "pack_declared_source"
MAX_BUNDLE = 8 * 1024 * 1024
MAX_OUTPUT = 4 * 1024 * 1024
MAX_MEMBERS = 512
MAX_SELECTED = 40
HEX = re.compile(r"[0-9a-f]{64}")
TOKEN = re.compile(r"[A-Za-z0-9][A-Za-z0-9_.:-]{0,159}")
KEYS = frozenset(("schema", "lane", "mode", "operation", "project", "task",
                  "revision", "decision_id", "claim_ref", "base_sha256", "files"))

def require(ok: bool, message: str) -> None:
    if not ok:
        raise ValueError(message)

def sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()

def read_regular(path: Path, limit: int) -> bytes:
    fd = os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    with os.fdopen(fd, "rb") as f:
        info = os.fstat(f.fileno())
        require(stat.S_ISREG(info.st_mode) and info.st_size <= limit, "invalid input size/type")
        b = f.read(limit + 1)
        require(len(b) <= limit, "input exceeds limit")
        return b

def is_safe_member(s: str) -> bool:
    p = PurePosixPath(s)
    forbidden = {".git", ".env", ".aws", ".ssh", "credentials", "secrets"}
    return (len(s) <= 200 and not p.is_absolute() and p.as_posix() == s
            and all(part not in forbidden and part != ".." for part in p.parts)
            and not s.lower().endswith((".jks", ".keystore", ".p12", ".pem", ".key"))
            and re.fullmatch(r"[A-Za-z0-9_][A-Za-z0-9_./-]*", s) is not None)

def produce(root: Path) -> None:
    require(root.is_dir() and not root.is_symlink() and root.stat().st_uid == os.getuid()
            and root.stat().st_mode & 0o077 == 0, "private owned attempt directory required")
    e = json.loads(read_regular(root / "claim.json", 16384))
    require(isinstance(e, dict) and set(e) == KEYS, "invalid envelope")
    require((e["schema"], e["lane"], e["mode"], e["operation"])
            == (1, LANE, "isolated_candidate", OPERATION), "lane not authorized for this mode")
    require(all(isinstance(e[k], str) and TOKEN.fullmatch(e[k])
                for k in ("project", "task", "claim_ref")), "invalid identity")
    require(all(type(e[k]) is int and e[k] > 0 for k in ("revision", "decision_id")),
            "invalid revision or decision")
    require(isinstance(e["base_sha256"], str) and HEX.fullmatch(e["base_sha256"]), "missing base pin")
    selection = e["files"]
    require(isinstance(selection, dict) and 0 < len(selection) <= MAX_SELECTED, "invalid allowlist")
    require(all(is_safe_member(name) and isinstance(digest, str) and HEX.fullmatch(digest)
                for name, digest in selection.items()), "invalid file allowlist")
    b = read_regular(root / "source.zip", MAX_BUNDLE)
    require(sha(b) == e["base_sha256"], "base differs from approved hash")
    out = io.BytesIO()
    size = 0
    with zipfile.ZipFile(io.BytesIO(b)) as archive, zipfile.ZipFile(out, "w") as packaged:
        index = archive.infolist()
        require(len(index) <= MAX_MEMBERS, "too many archive entries")
        require(len({x.filename for x in index}) == len(index), "ambiguous archive names")
        for name, digest in sorted(selection.items()):
            item = archive.getinfo(name)
            file_type = stat.S_IFMT(item.external_attr >> 16)
            require(not item.is_dir() and file_type in (0, stat.S_IFREG)
                    and size + item.file_size <= MAX_OUTPUT, "invalid member or output too large")
            data = archive.read(item)
            require(sha(data) == digest, "member differs from approved hash")
            size += len(data)
            packaged.writestr(zipfile.ZipInfo(name), data)
    result = out.getvalue()
    # Reserve the attempt output first. After interruption CORE reconciles it
    # instead of replaying the same attempt. Proof is emitted last.
    output = root / "out"
    output.mkdir(mode=0o700, exist_ok=False)
    with (output / "source-selection.zip").open("xb") as file:
        file.write(result)
        file.flush()
        os.fsync(file.fileno())
    proof = {**e, "result_sha256": sha(result), "result_bytes": len(result),
             "status": "produced", "scope": "isolated_source_packaging_not_live_dispatch"}
    pending = output / "proof.pending"
    with pending.open("x", encoding="utf-8") as file:
        json.dump(proof, file, sort_keys=True, indent=2)
        file.write("\n")
        file.flush()
        os.fsync(file.fileno())
    os.replace(pending, output / "proof.json")

if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: h24u2.py PRIVATE_ATTEMPT_DIRECTORY")
    try:
        produce(Path(sys.argv[1]))
    except (OSError, ValueError, KeyError, TypeError, zipfile.BadZipFile):
        raise SystemExit("H24-U2 refused or failed; reconcile attempt before any retry.") from None
