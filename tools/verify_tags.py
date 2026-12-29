"""Audit item and fluid tags in all five built JARs or generated resource trees.

Run python3 -B tools/verify_tags.py after building, or pass --generated after
generateChemieraResources. --dist and --baseline take directories of release JARs.
The inventory and invariants are derived independently of the tag generator.
"""

import argparse
import csv
import json
import re
from collections import defaultdict
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
TARGETS = {"forge": ("1.19.2", "1.20.1"), "neoforge": ("1.21.1", "26.1.2", "26.2")}
TAG = re.compile(r"data/([^/]+)/tags/(items?|fluids?)/(.+)\.json")
ID = re.compile(r"#?[a-z0-9_.-]+:[a-z0-9_./-]+")


def check(ok, message):
    if not ok:
        raise ValueError(message)


def inventory():
    """Count real item registrations separately from both forms of each fluid."""
    rows = []
    for stem, prefix in (("entries", ""), ("legacy", "legacy_")):
        with (ROOT / "spec" / (stem + ".tsv")).open(encoding="utf8") as src:
            rows.extend((prefix + r["id"], r["kind"]) for r in csv.DictReader(src, delimiter="\t"))
    items = {k for k, kind in rows if kind != "fluid"}
    fluids = {k for k, kind in rows if kind == "fluid"}
    items.update("spent_" + k for k, kind in rows if kind == "catalyst" and k.startswith("advanced_"))
    items.update(k + suffix for k in fluids for suffix in ("_bucket", "_cell"))
    expected = {
        "item": {"chera:" + k for k in items},
        "fluid": {"chera:" + p + k for k in fluids for p in ("", "flowing_")},
    }
    return expected, fluids


def read(path):
    """Use exactly the delivered files, never previously extracted resources."""
    if path.is_dir():
        files = {f.relative_to(path).as_posix() for f in path.rglob("*.json")}
        return files, {k: json.loads((path / k).read_bytes()) for k in files
                       if TAG.fullmatch(k) or k.startswith("assets/chera/lang/")}
    with ZipFile(path) as jar:
        files = set(jar.namelist())
        check(len(jar.namelist()) == len(files), f"{path}: duplicate ZIP entry")
        for table in ("entries.tsv", "legacy.tsv"):
            check(jar.read("chera/" + table) == (ROOT / "spec" / table).read_bytes(),
                  f"{path}: packaged {table} differs from the source inventory")
        return files, {k: json.loads(jar.read(k)) for k in files
                       if TAG.fullmatch(k) or k.startswith("assets/chera/lang/") and k.endswith(".json")}


def inspect(loader, path, baseline=False, index=None):
    common = "forge" if loader == "forge" else "c"
    plural = "s" if loader == "forge" else ""
    registered, fluids = inventory()
    files, resources = read(path)
    models = {"chera:" + Path(k).stem for k in files if k.startswith("assets/chera/models/item/") and k.endswith(".json")}
    check(models == registered["item"], f"{path}: model mismatch {models ^ registered['item']}")
    tables = {"item": {}, "fluid": {}}
    optional = defaultdict(set)
    for filename, doc in resources.items():
        match = TAG.fullmatch(filename)
        if not match:
            continue
        ns, folder, key = match.groups()
        kind = folder.rstrip("s")
        name = ns + ":" + key
        check(folder == kind + plural, filename + ": wrong registry folder")
        check(ns in ("chera", common), filename + ": wrong tag namespace")
        check(doc.get("replace") is False and isinstance(doc.get("values"), list) and doc["values"],
              filename + ": must append a non-empty list")
        values = set()
        for raw in doc["values"]:
            value = raw
            if isinstance(raw, dict):
                check(set(raw) == {"id", "required"} and raw["required"] is False, filename + ": malformed optional")
                value = raw["id"]
                optional[kind, name].add(value)
                check(value.startswith(("mhera:", "ecera:")), filename + ": unexpected optional " + value)
            elif name != "chera:pulp_logs":
                check(isinstance(raw, str) and raw.startswith(("chera:", "#chera:")),
                      filename + ": foreign members must be optional")
            check(ID.fullmatch(value) and value not in values, filename + ": invalid or duplicate ID " + value)
            if value.startswith("chera:"):
                check(value in registered[kind], filename + ": unregistered member " + value)
            values.add(value)
        if ns == "chera" and not baseline:
            for lang in ("zh_cn", "en_us"):
                translation = "tag." + kind + ".chera." + key.replace("/", ".")
                check(resources["assets/chera/lang/" + lang + ".json"].get(translation),
                      filename + ": missing " + lang + " label " + translation)
        tables[kind][name] = values

    def resolve(kind, name, path=()):
        check(name in tables[kind] and name not in path, f"Broken {kind} tag chain: {path} -> {name}")
        result = set()
        for member in tables[kind][name]:
            if member.startswith("#"):
                result.update(resolve(kind, member[1:], path + (name,)))
            else:
                result.add(member)
        return result

    summary = []
    for kind, table in tables.items():
        covered = set()
        for name in table:
            ids = resolve(kind, name)
            if baseline or name.startswith("chera:"):
                covered.update(registered[kind] & ids)
        if not baseline:
            check(covered == registered[kind], f"Untagged {kind} IDs: {sorted(registered[kind] - covered)}")
        summary.append(f"{len(table)} {kind} tags ({len(covered)}/{len(registered[kind])})")
    if baseline:
        return ", ".join(summary)

    items = tables["item"]
    liquids = tables["fluid"]
    # The shared ore families must not expose washed fines or products of high-yield recovery.
    ore_ids = items["chera:ore_samples"]
    check(items[common + ":ores"] == ore_ids - {"chera:mirabilite", "chera:limestone"}, "Changed ore eligibility")
    stone = items[common + ":ores_in_ground/stone"]
    deep = items[common + ":ores_in_ground/deepslate"]
    check(len(stone) == 12 and deep == {k.replace("chera:", "chera:deepslate_") for k in stone}
          and stone | deep == items[common + ":ores"], "Ore host tags do not match")
    for name in items:
        if name.startswith(common + ":ores/"):
            check(items[name] <= ore_ids, name + ": manufactured products in an ore tag")
    for name in ("ores/silver", "dusts/cinnabar", "ores/iron", "ores/copper", "ores/zinc", "ores/nickel"):
        check(common + ":" + name not in items, "Ore multiplier bypass: " + name)
    check(items["chera:catalysts"].isdisjoint(items["chera:spent_catalysts"]), "Spent catalysts are not active")
    check(items["chera:regenerable_catalysts"] <= items["chera:catalysts"], "Missing regenerable catalyst")
    check(items["chera:ingots"] == items[common + ":ingots"], "Inconsistent ingot groups")
    check(items["chera:engineering_armor"] == items[common + ":armors"], "Incomplete armor slots")
    buckets = {"chera:" + k + "_bucket" for k in fluids}
    cells = {"chera:" + k + "_cell" for k in fluids}
    check(items[common + ":buckets"] == buckets, "Missing or spurious shared bucket")
    for name, expected in (("chera:buckets", buckets), ("chera:fluid_cells", cells)):
        check(items[name] - optional["item", name] == expected, "Container forms mixed in " + name)
    families = {v[7:] for name, values in liquids.items() if name.startswith("chera:")
                for v in values if v.startswith("#chera:")}
    for key in sorted(fluids):
        leaf = key.removeprefix("legacy_")
        pair = {"chera:" + p + key for p in ("", "flowing_")}
        filled = {"chera:" + key + p for p in ("_bucket", "_cell")}
        if leaf != key:
            pair.update("mhera:" + p + leaf for p in ("", "flowing_"))
            filled.update("mhera:" + leaf + p for p in ("_bucket", "_cell"))
        check(leaf in families, "No process family for " + key)
        check(liquids["chera:" + leaf] == pair, "Wrong still or flowing IDs for " + key)
        check(items["chera:containers/" + leaf] == filled, "Wrong filled forms for " + key)
        if common + ":" + leaf in liquids:
            check(liquids[common + ":" + leaf] == pair, "Mixed common fluid " + leaf)
            check(items[common + ":buckets/" + leaf] == {i for i in filled if i.endswith("_bucket")},
                  "Mixed common bucket " + leaf)
    check(resolve("fluid", "chera:fuels") == {"chera:" + prefix + fuel for prefix in ("", "flowing_")
          for fuel in ("diesel", "synthetic_diesel", "biodiesel", "premium_fuel")}, "Wrong fuel grades")
    check(liquids["chera:ecolera_inputs"] == {"ecera:" + prefix + k for prefix in ("", "flowing_")
          for k in ("water_gas", "natural_gas", "culture_medium")}, "Wrong optional Ecolera inputs")
    if index is not None:
        labels = resources["assets/chera/lang/zh_cn.json"]
        for kind, table in tables.items():
            by_member = defaultdict(set)
            for name in table:
                for entry in resolve(kind, name) & registered[kind]:
                    by_member[entry].add(name)
            for entry, names in by_member.items():
                short = entry.split(":", 1)[1]
                member = short.removeprefix("flowing_") if kind == "fluid" else short
                label = labels[kind + ".chera." + member]
                if member != short:
                    label += "（流动）"
                row = index.setdefault((kind, entry), {"name": label})
                check(label == row["name"], "Name differs between versions for " + entry)
                for namespace in ("chera", common):
                    group = sorted(n for n in names if n.startswith(namespace + ":"))
                    check(row.setdefault(namespace, group) == group, "Tags differ between versions for " + entry)
    return ", ".join(summary)


def release(folder, loader, version):
    paths = sorted(folder.glob("chera-" + loader + "-" + version + "-*.jar"))
    paths = [p for p in paths if not p.name.endswith(("-sources.jar", "-javadoc.jar", "-dev.jar"))]
    check(len(paths) == 1, f"Expected a single {loader} {version} JAR in {folder}, found {paths}")
    return paths[0]


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    source = cli.add_mutually_exclusive_group()
    source.add_argument("--generated", action="store_true", help="check build/generated/chera instead of JARs")
    source.add_argument("--dist", type=Path, help="directory of five release JARs")
    cli.add_argument("--baseline", type=Path, help="compare with five unmodified JARs of the same inventory")
    cli.add_argument("--index", type=Path, help="write a per-registration TSV after cross-version validation")
    args = cli.parse_args()
    index = {} if args.index else None
    for loader, versions in TARGETS.items():
        for version in versions:
            root = ROOT / "src" / loader / version / "build"
            path = root / "generated/chera" if args.generated else release(args.dist or root / "libs", loader, version)
            result = inspect(loader, path, index=index)
            if args.baseline:
                old = inspect(loader, release(args.baseline, loader, version), True)
                result = old + " -> " + result
            print(loader, version, result)
    if index is not None:
        with args.index.open("w", encoding="utf-8", newline="") as stream:
            writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
            writer.writerow(["类型", "注册 ID", "中文名", "化工纪元标签", "Forge 共通标签", "NeoForge 共通标签"])
            for (kind, entry), values in sorted(index.items()):
                writer.writerow(["物品" if kind == "item" else "流体", entry, values["name"],
                                 *[" ".join(values[k]) for k in ("chera", "forge", "c")]])


if __name__ == "__main__":
    main()
