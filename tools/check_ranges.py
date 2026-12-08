"""Checks which built jar accepts which Minecraft version: exactly one jar per loader and version.

usage: python tools/check_ranges.py [dist dir]     (default: dist/release-<mod_version>, else dist/)
Reads the Minecraft range each jar declares (fabric.mod.json, META-INF/neoforge.mods.toml, META-INF/mods.toml)
and fails when a version from VERSIONS has no jar or more than one.
"""
import json
import re
import sys
import zipfile
from pathlib import Path

VERSIONS = ["1.21.1", "1.21.2", "1.21.3", "1.21.4", "1.21.5", "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10",
            "1.21.11", "26.1", "26.1.1", "26.1.2", "26.2", "26.3"]
LOADERS = ["fabric", "neoforge", "forge"]
# Forge never shipped 1.21.2 (it went from 1.21.1 to 1.21.3).
NOT_RELEASED = {("forge", "1.21.2")}


def key(v):
    return tuple(int(x) for x in v.split("."))


def fabric_accepts(pred, v):
    """The subset of Fabric's version predicates the build uses: "x", "~x", ">=a <b", ">=a"."""
    for part in pred.split():
        if part.startswith(">="):
            if key(v) < key(part[2:]): return False
        elif part.startswith("<="):
            if key(v) > key(part[2:]): return False
        elif part.startswith("<"):
            if key(v) >= key(part[1:]): return False
        elif part.startswith(">"):
            if key(v) <= key(part[1:]): return False
        elif part.startswith("~"):
            base = key(part[1:])
            # ~1.21.4 = >=1.21.4 <1.22 ; ~26.1 = >=26.1 <26.2
            upper = base[:-1] + (base[-1] + 1,) if len(base) == 2 else base[:2][:1] + (base[1] + 1,)
            if not (base <= key(v) < upper): return False
        elif key(v) != key(part):
            return False
    return True


def maven_accepts(rng, v):
    m = re.fullmatch(r"([\[(])\s*([^,]*)\s*,\s*([^\])]*)\s*([\])])", rng.strip())
    if not m: return key(v) == key(rng.strip("[]"))
    lo_inc, lo, hi, hi_inc = m.group(1) == "[", m.group(2), m.group(3), m.group(4) == "]"
    if lo and (key(v) < key(lo) or (not lo_inc and key(v) == key(lo))): return False
    if hi and (key(v) > key(hi) or (not hi_inc and key(v) == key(hi))): return False
    return True


def minecraft_range(jar):
    with zipfile.ZipFile(jar) as z:
        names = z.namelist()
        if "fabric.mod.json" in names:
            return "fabric", json.loads(z.read("fabric.mod.json"))["depends"]["minecraft"]
        for toml, loader in (("META-INF/neoforge.mods.toml", "neoforge"), ("META-INF/mods.toml", "forge")):
            if toml in names:
                text = z.read(toml).decode()
                m = re.search(r'modId\s*=\s*"minecraft".*?versionRange\s*=\s*"([^"]*)"', text, re.S)
                return loader, m.group(1)
    raise ValueError(f"no metadata in {jar}")


def main():
    root = Path(__file__).resolve().parent.parent
    version = re.search(r"^mod_version=(.+)$", (root / "gradle.properties").read_text(), re.M).group(1).strip()
    dist = Path(sys.argv[1]) if len(sys.argv) > 1 else (root / "dist" / f"release-{version}")
    if not dist.is_dir(): dist = root / "dist"
    jars = [j for j in dist.rglob(f"Puberty-*-{version}.jar")]
    ranges = {}
    for jar in jars:
        loader, rng = minecraft_range(jar)
        ranges.setdefault(loader, []).append((jar.name, rng))
    problems = 0
    for loader in LOADERS:
        print(f"== {loader}")
        for v in VERSIONS:
            accept = fabric_accepts if loader == "fabric" else maven_accepts
            hits = sorted(name for name, rng in ranges.get(loader, []) if accept(rng, v))
            ok = len(hits) == 1 or (not hits and (loader, v) in NOT_RELEASED)
            problems += not ok
            print(f"  {v:8} {'ok ' if ok else 'BAD'} {', '.join(hits) or '-'}")
    print("all versions covered once" if not problems else f"{problems} problem(s)")
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
