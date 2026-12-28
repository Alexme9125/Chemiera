"""Read the compact authoring tables and enforce the common game contracts.

Rows use the exact slot order of the machines. An omitted side is '-'.
Bare names are local, v. is vanilla, m. is Machinera, e. is Ecolera.
A stack is path[:amount[:chance[:bonus:bonusChance]]], in units of 1/10000.
Bonus material shares the guaranteed stack. Each symbol used in a
shaped recipe has one ingredient, in order of its first appearance.
"""
import re

from catalogue import ENTRIES, write_table
from formula import check

NAMES = {"v": "minecraft", "m": "mhera", "e": "ecera"}
SPECS = {
    "pyro": ("pyrolyzer", 1, 1, 4, 2),
    "melt": ("molten_electrolyzer", 1, 1, 4, 4),
    "mix": ("dissolver", 1, 1, 1, 1),
    "mill": ("slow_mill", 1, 0, 1, 0),
    "evap": ("crystallizer", 0, 1, 1, 1),
    "still": ("vacuum_still", 0, 1, 0, 3),
    "cold": ("freezer", 1, 1, 1, 1),
    "press": ("polymer_press", 1, 0, 1, 0),
    "cat": ("catalytic_pool", 6, 3, 6, 3),
    "filter": ("filter", 0, 1, 1, 1),
    "tower": ("distillation_tower", 0, 1, 0, 3),
}
ADVANCED = {"spent_" + path for path, kind, *_ in ENTRIES.values()
            if kind == "catalyst" and path.startswith("advanced_")}
UNSTACKABLE = ADVANCED | {"drive_battery"} | {
    path for path, kind, *_ in ENTRIES.values()
    if kind in {"catalyst", "vehicle", "armor", "tool"}
}
PROC = {}
CRAFT = {}
SIGS = {}
FORMULAS = {}
ID = re.compile("[a-z][a-z0-9_]*")


def require(ok, value):
    if not ok:
        raise ValueError(str(value))


def full(t):
    if t.startswith("#"):
        return t
    if "." in t:
        prefix, t = t.split(".")
        ns = NAMES[prefix]
    else:
        ns = "chera"
        require(t in ENTRIES or t in ADVANCED, "Unknown " + t)
    require(ID.fullmatch(t), t)
    return f"{ns}:{t}"


def pack(column, i, limit):
    values = []
    seen = set()
    if column != "-":
        for stack in column.split(","):
            parts = stack.split(":")
            require(len(parts) in ((1, 2, 3, 5) if i == 2 else (1, 2)), stack)
            name = full(parts[0])
            require(name not in seen and not name.startswith("#"), stack)
            seen.add(name)
            if name.startswith("chera:") and parts[0] not in ADVANCED:
                require((ENTRIES[parts[0]][1] == "fluid") == bool(i % 2), stack)
            qty = int(parts[1]) if len(parts) > 1 else 1
            capacity = 8000 if i % 2 else 1 if parts[0] in UNSTACKABLE else 64
            require(0 < qty <= capacity, stack)
            suffix = ""
            if len(parts) == 3:
                require(0 < int(parts[2]) < 10000, stack)
                suffix = "@" + parts[2]
            elif len(parts) == 5:
                chance, bonus, bonus_chance = map(int, parts[2:])
                require(chance == 10000 and 0 < bonus <= capacity - qty, stack)
                require(0 < bonus_chance < 10000, stack)
                suffix = f"@{chance}@{bonus}@{bonus_chance}"
            values.append(name + "@" + str(qty) + suffix)
    require(len(values) <= limit, (column, limit))
    return ",".join(values)


def add(group, raw):
    """Process id, machine, ticks, FE/t, heat+pressure, catalyst, four slots | equation | principle."""
    for line in raw.strip().splitlines():
        if line.startswith("#") or not line.strip():
            continue
        try:
            data, equation, note = (x.strip() for x in line.split("|"))
            key, code, ticks, fe, levels, cat, *parts = data.split()
            require(ID.fullmatch(key) and key not in PROC, key)
            require(len(parts) == 4, parts)
            machine, *limits = SPECS[code]
            lanes = [pack(s, index, limits[index]) for index, s in enumerate(parts)]
            require(any(lanes[:2]) and any(lanes[2:]), parts)
            require(int(ticks) > 0 and int(fe) > 0, data)
            require(re.fullmatch("[0-3]{2}", levels), levels)
            if code != "cat":
                require(cat == "-" and levels == "00", data)
            if cat != "-":
                require(ENTRIES[cat][1] == "catalyst", cat)
            catalyst = full(cat) if cat != "-" else ""
            sig = (machine, *[tuple(sorted(s.split(","))) for s in lanes[:2]], catalyst)
            # Only these two still programs deliberately share inputs. Their declaration
            # order gives the fast program precedence when no process is selected.
            conditioning = (SIGS.get(sig), key) == ("water_gas_quick", "water_gas_recovery")
            require(sig not in SIGS or conditioning, ("Ambiguous inputs", key, SIGS.get(sig)))
            SIGS[sig] = key
            raw_equation = equation
            equation = check(equation)
            require(note and "\t" not in note, key)
            eco = int("ecera:" in "".join(lanes))
            PROC[key] = (key, machine, *lanes, catalyst, int(ticks), int(fe), int(levels[0]),
                         int(levels[1]), group, equation, note, eco)
            if raw_equation:
                FORMULAS[key] = raw_equation
        except Exception as err:
            raise ValueError(f"{line}\n{err}") from err


def craft(key, result, pattern, *items):
    require(ID.fullmatch(key) and key not in CRAFT, key)
    path, *count = result.split(":")
    output = full(path)
    amount = int(count[0]) if count else 1
    require(1 <= amount <= (1 if path in UNSTACKABLE else 64) and 1 <= len(items) <= 9, key)
    pattern = pattern.replace("_", " ")
    if pattern == "*":
        symbols = "ABCDEFGHI"[:len(items)]
    else:
        rows = pattern.split("/")
        require(len(rows) <= 3 and len(set(map(len, rows))) == 1 and len(rows[0]) <= 3, key)
        symbols = list(dict.fromkeys(c for c in pattern if c not in "/ "))
    require(len(symbols) == len(items), (key, symbols, items))
    ingredients = ",".join(f"{k}={full(item)}" for k, item in zip(symbols, items))
    CRAFT[key] = (key, output, amount, pattern, ingredients)


def crafts(raw):
    for line in raw.strip().splitlines():
        if line.startswith("#") or not line.strip():
            continue
        key, output, layout, *items = line.split()
        craft(key, output, layout, *items)


def export_recipes():
    write_table("processes", "id machine itemsIn fluidsIn itemsOut fluidsOut catalyst ticks fe heat pressure group equation note eco", PROC.values())
    write_table("crafting", "id output count pattern ingredients", CRAFT.values())
    write_table("workshop", "machine input count output amount", WORKSHOP)

WORKSHOP = []


def workshop(machine, ingredient, count, result, amount):
    require(machine in ("compressor", "macerator", "extractor"), machine)
    require(1 <= count <= (1 if ingredient in UNSTACKABLE else 64), (ingredient, count))
    require(1 <= amount <= (1 if result in UNSTACKABLE else 64), (result, amount))
    require(not any((machine, full(ingredient)) == row[:2] for row in WORKSHOP), ingredient)
    WORKSHOP.append((machine, full(ingredient), count, full(result), amount))
