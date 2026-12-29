"""Read a *test* save without modifying its region files. Uses Python's standard library.

Usage: python3 tools/world_check.py /path/to/test-world [--strict]
Use a clean normally generated overworld. Partial protochunks, flat-world
fixtures and populated player builds cannot establish natural ore rates.
"""
import argparse
from collections import Counter
import gzip
import hashlib
import json
from pathlib import Path
import struct
import zlib

from world import HOSTED, VEINS


class Nbt:
    """Small big-endian NBT reader for Anvil chunks from the supported versions."""

    def __init__(self, data):
        self.data = data
        self.index = 0

    def take(self, n):
        start = self.index
        self.index += n
        if n < 0 or self.index > len(self.data):
            raise ValueError("Invalid NBT length")
        return self.data[start:self.index]

    def integer(self, n):
        return int.from_bytes(self.take(n), "big", signed=True)

    def name(self):
        size = int.from_bytes(self.take(2), "big")
        return self.take(size).decode("utf-8", errors="replace")

    def payload(self, kind):
        if 1 <= kind <= 4:
            return self.integer(1 << (kind-1))
        if kind in (5, 6):
            return self.take(4 if kind == 5 else 8)
        if kind == 7:
            return self.take(self.integer(4))
        if kind == 8:
            return self.name()
        if kind == 9:
            item = self.integer(1)
            return [self.payload(item) for _ in range(self.integer(4))]
        if kind == 10:
            obj = {}
            while True:
                tag = self.integer(1)
                if tag == 0:
                    return obj
                key = self.name()
                obj[key] = self.payload(tag)
        if kind in (11, 12):
            size = self.integer(4)
            fmt = "I" if kind == 11 else "Q"
            width = 4 if kind == 11 else 8
            return struct.unpack(">" + str(size) + fmt, self.take(size*width))
        raise ValueError(f"Unexpected NBT type {kind}")

    def root(self):
        if self.integer(1) != 10:
            raise ValueError("Expected a named root compound")
        self.name()
        return self.payload(10)


def chunks(region):
    _, rx, rz, _ = region.name.split(".")
    with region.open("rb") as src:
        offsets = struct.unpack(">1024I", src.read(4096))
        for i, stored in enumerate(offsets):
            if not stored:
                continue
            src.seek((stored >> 8) * 4096)
            n, codec = struct.unpack(">IB", src.read(5))
            if codec & 128:
                x, z = int(rx)*32 + i % 32, int(rz)*32 + i // 32
                data = (region.parent / f"c.{x}.{z}.mcc").read_bytes()
                codec &= 127
            else:
                if n < 1 or n > (stored & 255)*4096 - 4:
                    raise ValueError(f"Invalid chunk length in {region.name}, index {i}")
                data = src.read(n - 1)
            if codec == 1:
                data = gzip.decompress(data)
            elif codec == 2:
                data = zlib.decompress(data)
            elif codec != 3:
                raise ValueError(f"Unsupported region compression {codec} in {region.name}")
            yield Nbt(data).root()


class Palette:
    def __init__(self, section, field, minimum_bits):
        obj = section.get(field, {})
        self.palette = obj.get("palette", [])
        self.data = obj.get("data", ())
        self.width = max(minimum_bits, (len(self.palette) - 1).bit_length())
        self.pack = 64 // self.width
        self.mask = (1 << self.width) - 1

    def at(self, i):
        if len(self.palette) < 2:
            return self.palette[0] if self.palette else None
        word = self.data[i // self.pack]
        return self.palette[(word >> ((i % self.pack) * self.width)) & self.mask]

    def matches(self, keys):
        if not self.palette or not keys:
            return
        if len(self.palette) == 1:
            yield from range(4096)
            return
        for wi, word in enumerate(self.data):
            base = wi * self.pack
            for offset in range(min(self.pack, 4096 - base)):
                if (word & self.mask) in keys:
                    yield base + offset
                word >>= self.width


def biome_cell(x, y, z, seed):
    """Minecraft's zoomed biome lookup. On a boundary simply dividing by
    four reads the wrong palette cell. Distances use the seeded offsets
    for all eight candidate quart positions."""
    root = ((x-2) >> 2, (y-2) >> 2, (z-2) >> 2)
    fractions = tuple(((v-2) & 3) / 4 for v in (x, y, z))

    def step(state, value):
        return (state * (state * 6364136223846793005 + 1442695040888963407)
                + value) & ((1 << 64) - 1)

    best, smallest = None, 1e10
    for branch in range(8):
        bits = (branch >> 2, (branch >> 1) & 1, branch & 1)
        cell = tuple(v + b for v, b in zip(root, bits))
        state = seed
        for axis in cell * 2:
            state = step(state, axis)
        distance = 0
        for f, b in zip(fractions, bits):
            displacement = (((state >> 24) & 1023) / 1024 - 0.5) * 0.9
            distance += (f - b + displacement) ** 2
            state = step(state, seed)
        if distance < smallest:
            smallest, best = distance, cell
    return best


class Report:
    def __init__(self, seed=None):
        self.biomes = {}
        self.beds = []
        self.biome_seed = None if seed is None else int.from_bytes(
            hashlib.sha256(struct.pack("<q", seed)).digest()[:8], "little")
        self.complete = 0
        self.partial = 0
        self.totals = Counter(dict.fromkeys((*VEINS, "mirabilite"), 0))
        self.hosts = Counter()
        self.deep = Counter(dict.fromkeys(sorted(HOSTED), 0))
        self.columns = Counter()
        self.terrain = Counter()
        self.sites = {}
        self.errors = []

    def add(self, chunk):
        for section in chunk.get("sections", []):
            if "biomes" in section:
                self.biomes[chunk["xPos"], section["Y"], chunk["zPos"]] = Palette(section, "biomes", 1)
        status = chunk.get("Status", "")
        if status.split(":")[-1] != "full":
            self.partial += 1
            return False
        sections = {int(s["Y"]): s for s in chunk["sections"]}
        terrain = {k: Palette(v, "block_states", 4) for k, v in sections.items()}
        self.complete += 1
        for sy, blocks in terrain.items():
            keys = {}
            for key, block in enumerate(blocks.palette):
                name = block["Name"]
                if name.startswith("chera:") and name[6:].removeprefix("deepslate_") in self.totals:
                    keys[key] = name[6:]
            if not keys:
                continue
            for index in blocks.matches(keys):
                name = blocks.at(index)["Name"][6:]
                mineral = name.removeprefix("deepslate_")
                self.totals[mineral] += 1
                if mineral in HOSTED:
                    self.hosts["stone" if mineral == name else "deepslate"] += 1
                    if mineral != name:
                        self.deep[mineral] += 1
                x, y, z = index & 15, index >> 8, (index >> 4) & 15
                pos = [16*chunk["xPos"]+x, 16*sy+y, 16*chunk["zPos"]+z]
                self.sites.setdefault(name, pos)
                if name != "mirabilite":
                    continue
                covering = terrain.get(sy+1) if y == 15 else blocks
                top = (covering.at((index+256) % 4096) if covering else None) or {}
                cover = top.get("Name", "unknown")
                wet = (cover in {"minecraft:water", "minecraft:ice", "minecraft:frosted_ice",
                                 "minecraft:seagrass", "minecraft:tall_seagrass", "minecraft:kelp",
                                 "minecraft:kelp_plant"} or
                       top.get("Properties", {}).get("waterlogged") == "true")
                self.columns[cover] += 1
                self.beds.append((pos, cover, wet))
        return True

    def summary(self):
        self.errors.clear()
        self.terrain.clear()
        for pos, cover, wet in self.beds:
            biome = "unknown"
            if self.biome_seed is not None:
                x, y, z = biome_cell(*pos, self.biome_seed)
                section = self.biomes.get((x >> 2, y >> 2, z >> 2))
                if section:
                    biome = section.at((y & 3)*16 + (z & 3)*4 + (x & 3)) or "unknown"
            site = ("ocean" if "ocean" in biome else "river" if "river" in biome
                    else "unknown" if biome == "unknown" else "inland")
            self.terrain[site] += 1
            self.sites.setdefault("mirabilite_" + site, pos)
            if not wet or site in {"ocean", "unknown"}:
                self.errors.append(dict(pos=pos, biome=biome, above=cover))
        issues = []
        if not self.complete:
            issues.append("No full chunks")
        if not self.hosts["stone"]:
            issues.append("Missing stone-hosted minerals")
        if 0 in self.deep.values():
            issues.append("Missing deep ores: " + ", ".join(k for k, n in self.deep.items() if not n))
        if 0 in self.totals.values():
            issues.append("Missing minerals: " + ", ".join(k for k, n in self.totals.items() if not n))
        if self.totals["titanomagnetite"] >= self.totals["pyrolusite"]:
            issues.append("Rare vanadium-bearing ore must be less abundant than pyrolusite")
        if self.errors:
            issues.append("Mirabilite outside freshwater or with invalid cover")
        if not (self.terrain["river"] and self.terrain["inland"]):
            issues.append("Need both river and inland water samples")
        return {"full_chunks": self.complete, "ignored_partial_chunks": self.partial,
                "ore_hosts": dict(self.hosts), "deep_ores": dict(self.deep),
                "totals": dict(self.totals), "per_chunk": {
                    k: round(n/self.complete, 4) for k, n in self.totals.items()
                } if self.complete else {}, "mirabilite_biomes": dict(self.terrain),
                "cover": dict(self.columns), "first_coordinates": self.sites,
                "anomalies": len(self.errors), "examples": self.errors[:10], "issues": issues}


def inspect(folder, maximum=0, seed=None):
    candidates = [folder / "region", folder / "dimensions/minecraft/overworld/region", folder]
    files = next((sorted(source.glob("r.*.*.mca")) for source in candidates
                  if next(source.glob("r.*.*.mca"), None)), [])
    if not files:
        raise ValueError(f"No overworld region files found at {folder}")
    if seed is None:
        for f in [folder, *list(folder.parents)[:4]]:
            meta = f / "level.dat"
            if meta.is_file():
                data = Nbt(gzip.decompress(meta.read_bytes())).root()
                seed = data.get("Data", data).get("WorldGenSettings", {}).get("seed")
                break
    report = Report(seed)
    for region in files:
        for chunk in chunks(region):
            report.add(chunk)
            if maximum and report.complete >= maximum:
                return report.summary()
    return report.summary()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("--strict", action="store_true", help="require every mineral and both freshwater contexts")
    parser.add_argument("--max-chunks", type=int, default=0)
    parser.add_argument("--seed", type=int, help="world seed if level.dat is absent")
    options = parser.parse_args()
    result = inspect(options.world, options.max_chunks, options.seed)
    print(json.dumps(result, ensure_ascii=False, indent=2))
    if options.strict and result["issues"]:
        raise SystemExit(1)
