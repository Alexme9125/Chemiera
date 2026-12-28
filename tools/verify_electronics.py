"""Compare the five released Machinera recipe sets before and after loading Chemiera.

This inspects packaged resources only. Use tools/validation/host_controls.py and
the addon's game tests to verify live recipe resolution and player interaction.
"""
import argparse
from collections import Counter
import csv
from io import StringIO
import json
from pathlib import Path
import re
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
TARGETS = (("forge", "1.19.2"), ("forge", "1.20.1"), ("neoforge", "1.21.1"),
           ("neoforge", "26.1.2"), ("neoforge", "26.2"))
SHAPED = "mhera:industry/shaped/"
BOARDS = {"mhera:observed/advanced_circuit", "mhera:observed/advanced_circuit_vertical",
          "mhera:uu/advanced_circuit"}
SAME = {"mhera:circuit", "mhera:uu/circuit", SHAPED + "advanced_miner", SHAPED + "teleporter",
        SHAPED + "mfe"}
GATED = {
    "mfsu": ("integrated_board", 1),
    "replicator": ("replication_module", 2),
    "quantum_helmet": ("signal_chip", 2),
    "quantum_chestplate": ("powered_plate", 2),
    "quantum_leggings": ("logic_chip", 1),
    "quantum_boots": ("power_chip", 1),
}
CHIPS = ("logic", "memory", "power", "signal", "processor")
UU = "com/machinera/mhera/content/uu-values.tsv"


def check(ok, message):
    if not ok:
        raise ValueError(message)


def table(jar, path):
    return list(csv.DictReader(StringIO(jar.read(path).decode("utf8")), delimiter="\t"))


def recipes(jar, loader):
    folder = "recipes" if loader == "forge" else "recipe"
    result = {}
    for name in jar.namelist():
        match = re.fullmatch(r"data/([^/]+)/" + folder + r"/(.+)\.json", name)
        if match:
            key = match[1] + ":" + match[2]
            check(key not in result, "Duplicate recipe " + key)
            result[key] = json.loads(jar.read(name))
    return result


def item(value):
    if isinstance(value, str):
        return value
    if isinstance(value, list):
        return "|".join(sorted(item(v) for v in value))
    if isinstance(value, dict):
        if "tag" in value:
            return "#" + value["tag"]
        return value.get("item", value.get("id", ""))
    return ""


def materials(recipe):
    if "pattern" in recipe:
        return Counter(item(recipe["key"][c]) for row in recipe["pattern"] for c in row if c != " ")
    if "ingredient" in recipe:
        return Counter([item(recipe["ingredient"])])
    return Counter(map(item, recipe.get("ingredients", [])))


def output(recipe):
    return item(recipe.get("result"))


def amount(recipe):
    value = recipe["result"]
    return value.get("count", 1) if isinstance(value, dict) else 1


def produced(recipes, target):
    return {key for key, recipe in recipes.items() if output(recipe) == target}


def stackset(lane):
    return Counter({s.split("@")[0]: int(s.split("@")[1]) for s in lane.split(",") if s})


def bootstrap(host, combined, redstone):
    # Prove first soldering without treating the machine, passive parts, plates, cables,
    # generator, or either circuit as free seeds. Only vanilla supplies and mined/tapped
    # host resources enter this closure. Use the host's actual item tag memberships.
    reached = {"mhera:raw_tin", "mhera:resin"}
    tags = {}
    for path in host.namelist():
        m = re.fullmatch(r"data/(c|forge)/tags/items?/(.+)\.json", path)
        if m:
            tags["#" + m[1] + ":" + m[2]] = set(map(item, json.loads(host.read(path))["values"]))
    for tag in ("ingots/iron", "ingots/copper", "rods/wooden", "player_workstations/furnaces",
                "dusts/redstone", "gems/lapis", "dusts/glowstone"):
        reached.update({"#c:" + tag, "#forge:" + tag})
    rows = [(output(r), set(materials(r))) for r in combined.values()
            if r.get("type") in ("minecraft:crafting_shaped", "minecraft:crafting_shapeless",
                                 "minecraft:smelting", "minecraft:blasting")
            and "conditions" not in r and "neoforge:conditions" not in r]
    while True:
        previous = len(reached)
        reached.update(tag for tag, items in tags.items() if items & reached)
        for result, needs in rows:
            if not result or not needs or result == "mhera:advanced_circuit":
                continue
            if all(i.startswith(("minecraft:", "#minecraft:")) or i in reached for i in needs):
                reached.add(result)
        if len(reached) == previous:
            break
    required = {"mhera:generator", "mhera:circuit", "chera:electronic_workbench",
                "chera:soldering_iron", "chera:pending_board"} | set(stackset(redstone["itemsIn"]))
    check(required <= reached, "First board blocked before advanced circuits: " + str(sorted(required - reached)))


def check_processes(host, addon, combined):
    rows = {r["id"]: r for r in table(addon, "chera/processes.tsv")}
    early = rows["electronic_workbench_redstone"]
    check(stackset(early["itemsIn"]) == {"chera:pending_board": 1, "chera:carbon_resistor": 2,
                                       "chera:paper_capacitor": 2, "chera:solder": 4},
          "Redstone hand soldering materials changed unexpectedly")
    check(early["machine"] == "electronic_workbench" and int(early["fe"]) <= 40
          and stackset(early["itemsOut"]) == {"mhera:advanced_circuit": 1}, "First board output")
    bootstrap(host, combined, early)
    for material in ("germanium", "silicon"):
        for machine in ("electronic_workbench", "soldering_machine", "smart_assembler"):
            recipe = rows[machine + "_" + material]
            check(recipe["machine"] == machine and stackset(recipe["itemsOut"]) == {"mhera:advanced_circuit": 2},
                  "Missing transistor economy on " + recipe["id"])
    for key in CHIPS:
        item_id = "chera:" + ("dedicated_processor" if key == "processor" else key + "_chip")
        check(not produced(combined, item_id), "Workbench shortcut for " + item_id)
        sources = {r["id"] for r in rows.values() if item_id in stackset(r["itemsOut"])}
        check(sources == {"package_" + key, "package_" + key + "_fast"}, "Chip bypass " + str(sources))
        for name in sources:
            row = rows[name]
            check(row["machine"] == "chip_packager" and stackset(row["itemsIn"])["chera:" + key + "_die"] == 1
                  and stackset(row["itemsOut"])[item_id] == 1, "Die accounting on " + name)
        check(rows["expose_" + key]["machine"] == "lithographer"
              and rows["dice_" + key]["machine"] == "wafer_processor", "Wafer routing " + key)
    prototype = stackset(rows["prototype_processor"]["itemsIn"])
    check(all(prototype["chera:" + key + "_chip"] for key in CHIPS[:-1]), "Processor missing a basic chip")
    for name in ("electronic_workbench", "soldering_machine", "smart_assembler"):
        check("chera:power_chip" in stackset(rows[name + "_integrated"]["itemsIn"]), "MFSU board lacks power chip")
    for dep in ("integrated_board", "transistor_board", "logic_die", "memory_die", "signal_die", "power_die"):
        check(not produced(combined, "chera:" + dep), "Crafting shortcut " + dep)


def compare(host, addon, loader):
    base = recipes(host, loader)
    extra = recipes(addon, loader)
    after = {**base, **extra}
    check(SAME <= base.keys() and not SAME.intersection(extra), "Basic or midgame recipes were replaced")
    check(produced(base, "mhera:advanced_circuit") == BOARDS, "Unreviewed host circuit route")
    check(not produced(after, "mhera:advanced_circuit"), "Crafted advanced circuit bypasses soldering")
    check(produced(after, "chera:pending_board") == BOARDS, "Missing transition recipe")
    for path in sorted(BOARDS):
        check(materials(base[path]) == materials(after[path])
              and base[path].get("pattern") == after[path].get("pattern") and amount(after[path]) == 1,
              "Transition changed the legacy pattern " + path)
    for target, (part, qty) in GATED.items():
        name = "mhera:" + target
        path = SHAPED + target
        check(produced(base, name) == produced(after, name) == {path}, "Unexpected route to " + name)
        check(path in extra and materials(after[path])["chera:" + part] == qty and amount(after[path]) == 1,
              "Incorrect chip requirement on " + name)
        if target.startswith("quantum_"):
            check(materials(base[path])["mhera:iridium"] == materials(after[path])["mhera:iridium"],
                  "Iridium quantity changed on " + name)
    for target, required in {"replication_module": ("logic_chip", "memory_chip"),
                             "powered_plate": ("power_chip",)}.items():
        sources = produced(after, "chera:" + target)
        check(len(sources) == 1 and all(materials(after[next(iter(sources))])["chera:" + k] for k in required),
              "Incorrect intermediate route to " + target)
    values = {r["item"]: int(r["microliters"]) for r in table(host, UU)}
    check(values.get("mhera:circuit") == 10000 and values.get("mhera:advanced_circuit") == 22000,
          "Traditional circuit replication cost changed")
    check(UU not in addon.namelist() and not any(k.startswith("chera:") for k in values),
          "Unexpected custom UU values")
    check_processes(host, addon, after)
    return len(base), len(after)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--host-libs", type=Path, default=ROOT / ".mhera-libs")
    parser.add_argument("--addons", type=Path, help="Flat directory of release jars, otherwise use build/libs")
    args = parser.parse_args()
    version = next(x.partition("=")[2] for x in (ROOT / "gradle.properties").read_text().splitlines()
                   if x.startswith("mod_version="))
    for loader, v in TARGETS:
        folder = args.addons or ROOT / "src" / loader / v / "build/libs"
        with ZipFile(args.host_libs / f"mhera-{loader}-{v}-{version}.jar") as host, \
                ZipFile(folder / f"chera-{loader}-{v}-{version}.jar") as addon:
            before, after = compare(host, addon, loader)
        print(f"{loader} {v}  {before} -> {after} recipe IDs, 3 transition recipes, 6 equipment gates, "
              "5 retained recipes, first board, chip yields and UU values passed")


if __name__ == "__main__":
    main()
