"""Build local playtest ZIPs from matched, already-built sibling projects.

No publishing, game-profile edits, or writes to the input jar directories.
"""
import argparse
import hashlib
from io import BytesIO
import json
from pathlib import Path
from zipfile import ZIP_STORED, ZipFile, ZipInfo

import verify_electronics

ROOT = Path(__file__).resolve().parents[1]
COMPANIONS = {
    "mhera": "Machinera", "chera": "Chemiera", "ecera": "Ecolera",
    "trera": "Transitera", "cvera": "Cultivera", "mnera": "Monetera", "wikiera": "WikiEra",
}
VERSION = "4.1.0"
MARKERS = {
    "mhera": "/FieldAccess$Handler.class",
    "chera": "/machine/FabRoom.class",
    "ecera": "/ecera_gas_fuels/chera_syngas.json",
    "mnera": "/village/TradeDistrict.class",
    "cvera": "/bottle/wine/aromatic_beer/reserve.json",
    "wikiera": "/WikiJsonLoader.class",
}


def sha(data):
    return hashlib.sha256(data).hexdigest()


def check(ok, message):
    if not ok:
        raise ValueError(message)


def read_mod(project, mod, loader, game, host):
    name = f"{mod}-{loader}-{game}-{VERSION}.jar"
    folder = ROOT.parent / project / "src" / loader / game / "build/libs"
    if mod == "mhera" and host:
        folder = host
    data = (folder / name).read_bytes()
    with ZipFile(BytesIO(data)) as jar:
        contents = jar.namelist()
        check(jar.testzip() is None, f"Bad CRC in {name}")
        check(len(contents) == len(set(contents)), f"Duplicate entry in {name}")
        kind = "mods" if loader == "forge" else "neoforge.mods"
        meta = jar.read(f"META-INF/{kind}.toml").decode()
        check('"' + mod + '"' in meta, f"{name} mod id")
        if mod in MARKERS:
            check(any(path.endswith(MARKERS[mod]) for path in contents), f"Incompatible {name}")
        check(not any("/qa/CommerceTrial" in path or "/qa/FabricationChecks" in path
                      or "/clientqa/ClientTour" in path for path in contents), f"Leaked test: {name}")
        if mod == "mnera":
            for lang in ("zh_cn","en_us"):
                check(f"assets/mnera/era_wiki/entries/{lang}/bank_blank.json" in contents, "Missing bank guide")
    return name, data


def build(args, loader, game):
    artifacts = {}
    for mod, project in COMPANIONS.items():
        name, data = read_mod(project, mod, loader, game, args.host)
        artifacts[mod] = (name, data)
    with ZipFile(BytesIO(artifacts["mhera"][1])) as base, ZipFile(BytesIO(artifacts["chera"][1])) as addon:
        before, after = verify_electronics.compare(base, addon, loader)
    report = {"loader": loader, "minecraft": game, "host_recipe_ids": before,
              "paired_recipe_ids": after, "sha256": {name: sha(b) for name, b in artifacts.values()}}
    archive = args.output / f"Era-Survival-{loader}-{game}-{VERSION}.zip"
    included = {"mods/" + name: b for name, b in artifacts.values()}
    included["生存指南.md"] = (ROOT / "docs/SURVIVAL.md").read_bytes()
    included["SHA256SUMS"] = "".join(sha(b)+"  "+name+"\n" for name, b in included.items()).encode()
    with ZipFile(archive, "w", compression=ZIP_STORED) as z:
        for name, data in sorted(included.items()):
            info = ZipInfo(name)
            info.external_attr = 0o100644 << 16
            z.writestr(info, data)
    with ZipFile(archive) as z:
        check(z.testzip() is None and len(z.namelist()) == len(included), archive)
        for name, data in included.items():
            check(z.read(name) == data, f"{archive}/{name} changed")
    report["archive"] = archive.name
    report["archive_sha256"] = sha(archive.read_bytes())
    print(archive.name, len(artifacts), "mods", before, "->", after, "recipe ids")
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=ROOT / "dist/survival-4.1.0")
    parser.add_argument("--host", type=Path, help="Flat directory of the exact Machinera jars used for testing")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    rows = [build(args, loader, mc) for loader, mc in verify_electronics.TARGETS]
    (args.output/"manifest.json").write_text(json.dumps(rows, indent=2)+"\n",encoding="utf8")
    (args.output/"SHA256SUMS").write_text("".join(
        r["archive_sha256"]+"  "+r["archive"]+"\n" for r in rows), encoding="utf8")
    (args.output/"生存指南.md").write_bytes((ROOT/"docs/SURVIVAL.md").read_bytes())


if __name__ == "__main__":
    main()
