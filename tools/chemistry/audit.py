"""Audit the expanded definitions used by the game. No game install required."""
from collections import Counter
from fractions import Fraction
from itertools import product
from math import ceil
import re

from catalogue import ROOT, ENTRIES, METALS
from batches import audit_batches
from interop import host_routes
from model import PROC, CRAFT, WORKSHOP, ADVANCED, require, full, FORMULAS

# Explicit frontier, rather than assuming every unrecognized item is obtainable.
EXTERNAL = {
    "minecraft": """bone_meal book brick charcoal clay_ball coal copper_ingot dirt dried_kelp furnace
         glass gold_ingot gravel iron_bars iron_ingot oak_log piston potato pumpkin_seeds raw_copper
         raw_gold raw_iron redstone sand stone string sugar sugar_cane sunflower water wheat
         lapis_lazuli glowstone_dust calcite cobblestone exposed_copper flint iron_ore oxidized_copper rotten_flesh weathered_copper paper""",
    "mhera": """advanced_miner tin_plate advanced_scanner alloy bio_chaff coal_dust coil copper_plate
         crushed_copper crushed_gold crushed_iron crushed_lead crushed_tin diamond_drill electric_jetpack
         electric_motor energy_crystal iron_casing iron_plate iron_shaft iron_tank lead_ingot machine
         mining_pipe oil_berry plant_ball pump quantum_boots quantum_chestplate quantum_helmet
         quantum_leggings raw_lead raw_tin reinforced_glass silver_dust silver_ingot steam
         tin_casing tin_ingot item_tray_upgrade fluid_tank_expansion_upgrade blast_furnace bronze_casing
         canner clay_dust coke_kiln copper_cable distilled_water double_insulated_gold_cable empty_cell
         fermenter fluid_cell gold_plate heat_conductor iron_furnace lapis_dust
         lead_dust lead_plate metal_former mineral_salt pahoehoe_lava purified_iron resin stone_dust
         tank tin_cable treetap sulfur_dust""",
    "ecera": "culture_medium natural_gas water_gas",
}
ROOTS = {f"{ns}:{path}" for ns, paths in EXTERNAL.items() for path in paths.split()}
# Final materials from the linked machines are deliberately absent from ROOTS.
DERIVED = set(map(full, """
    m.lapotron_crystal m.mfe m.mfsu m.advanced_circuit m.advanced_re_battery m.boiler_descaler m.carbon_mesh m.carbon_plate m.construction_foam
    m.coolant m.electric_heat_generator m.electrolyzer m.generator m.heated_chemical_reaction_pool
    m.hydrolysate m.insulated_tin_cable m.iodine m.iridium_ore m.iridium_shard m.kelp_extract
    m.lead_acid_battery m.lithium_dust m.precipitated_silica m.re_battery m.single_use_battery
    m.slag m.small_copper_dust m.steel_ingot m.sulfur_trioxide m.superheated_steam
    m.ternary_lithium_battery m.white_wall v.copper_block v.obsidian v.quartz
    m.advanced_machine m.air m.biogas m.biomass m.brine m.carbon_fibre m.chemical_reaction_pool
    m.chlorine m.circuit m.coke m.compressor m.coolant_cell m.copper_dust m.creosote m.ethanol
    m.extractor m.fertilizer m.gypsum_dust m.hydrochloric_acid m.hydrogen m.insulated_copper_cable
    m.iron_dust m.lithium_iron_phosphate_battery m.macerator m.oxygen m.reinforced_rubber
    m.rubber m.silicon_dioxide_dust m.sodium_chloride_solution m.sodium_hydroxide
    m.sodium_silicate_solution m.sodium_sulfate_dust m.steel_casing m.steel_plate m.steel_shaft
    m.steel_tank m.sulfur_dioxide m.sulfuric_acid
""".split()))
require(not ROOTS & DERIVED, "Derived materials cannot be external seeds")
LOCAL_ORES = {full(path) for path, kind, *_ in ENTRIES.values() if kind == "ore"}
OIL_ONLY = {"crude_oil", "naphtha", "heavy_oil", "vacuum_gas_oil", "residue",
            "diesel_cut", "diesel", "sulfur_cake", "sulfur_suspension", "refinery_gas"}
VEHICLE_FUEL = {"diesel": 160, "synthetic_diesel": 128, "biodiesel": 112, "premium_fuel": 224}


def stacks(*lanes, guaranteed=False):
    result = Counter()
    for lane in lanes:
        for value in filter(bool, lane.split(",")):
            name, qty, *odds = value.split("@")
            if not guaranteed or not odds or int(odds[0]) == 10000:
                result[name] += int(qty)
            if len(odds) == 3 and (not guaranteed or int(odds[2]) == 10000):
                result[name] += int(odds[1])
    return result


def process(p, guaranteed=False):
    return stacks(p[2], p[3]), stacks(p[4], p[5], guaranteed=guaranteed)


def workbench(row):
    _, output, count, pattern, ingredients = row
    symbols = dict(s.split("=") for s in ingredients.split(","))
    order = symbols if pattern == "*" else pattern.replace("/", "").replace(" ", "")
    return Counter(symbols[s] for s in order), Counter({output: count})


def inputs(p):
    required = set(stacks(p[2], p[3]))
    required.add(full(p[1]))
    if p[6]:
        required.add(p[6])
    if p[1] == "catalytic_pool":
        if any(len(stacks(p[i])) > 2 for i in (3, 5)):
            required.add("mhera:fluid_tank_expansion_upgrade")
        if any(len(stacks(p[i])) > 4 for i in (2, 4)):
            required.add("mhera:item_tray_upgrade")
    if p[1] in ("lithographer", "wafer_processor"):
        required.update(map(full, ("cleanroom_controller", "clean_filter", "clean_panel")))
    if p[1] == "electronic_workbench":
        required.add(full("soldering_iron"))
    if p[1] in ("soldering_machine", "smart_assembler"):
        required.add(full("drawing_" + p[0][len(p[1])+1:]))
    if p[1] == "distillation_tower":
        required.update(map(full, ("tower_segment", "condenser", "casing")))
    return required


def reach(oil, eco, guaranteed=False, blocked=()):
    """Least fixed point, including machine crafting, spent catalysts and well construction."""
    reached = {name for name in ROOTS if eco or not name.startswith("ecera:")} | LOCAL_ORES
    reached.difference_update(blocked)
    rules = {name: (set(src) | equipment, set(dst))
             for name, src, dst, equipment, _ in host_routes(eco)}
    for row in CRAFT.values():
        a, b = workbench(row)
        rules["craft/" + row[0]] = set(a), set(b)
    for machine, src, _, dst, _ in WORKSHOP:
        rules["host/" + dst] = {"mhera:" + machine, src}, {dst}
    for p in PROC.values():
        if p[14] and not eco:
            continue
        result = set(process(p, guaranteed)[1])
        if p[6].startswith("chera:advanced_"):
            result.add(full("spent_" + p[6][6:]))
        rules[p[0]] = inputs(p), result
    from electronics import BOARDS, CHIPS
    from mining import MINE_OUTPUTS
    rules["replication_module"] = {full("logic_chip"), full("memory_chip")}, {full("replication_module")}
    rules["powered_plate"] = {full("power_chip"), full("m.alloy")}, {full("powered_plate")}
    rules["redstone_pending"] = set(map(full, ("m.circuit", "v.redstone", "v.lapis_lazuli", "v.glowstone_dust"))), {full("pending_board")}
    for path in BOARDS:
        needed = inputs(PROC["electronic_workbench_"+path])
        rules["draw_"+path] = needed | {full("v.paper")}, {full("drawing_"+path)}
    for path, bench in zip(CHIPS, ("crystal_slicer", "discrete_fabricator", "soldering_machine", "filter", "wafer_processor")):
        rules["validate_"+path] = {full(path+"_prototype"), full(bench)}, {full(path+"_design")}
    rules["deep_mining"] = set(map(full, ("smart_miner", "survey_array", "deep_drill", "excavation_unit"))), set(map(full, MINE_OUTPUTS))
    if oil:
        rules["pumping"] = set(map(full, ("drilling_rig", "pumpjack", "casing", "drilling_mud",
                                          "tower_segment", "m.mining_pipe", "prospector"))), {full("crude_oil")}
    ready = set()
    while True:
        delta = set()
        for key, (needed, results) in rules.items():
            if needed <= reached and key not in ready:
                ready.add(key)
                delta.update(results)
        delta.difference_update(reached, blocked)
        if not delta:
            break
        reached.update(delta)
    return reached, ready, rules


def check_graph():
    equipment = {full(k) for k, kind, *_ in ENTRIES.values()
                 if kind in {"tool", "vehicle", "armor", "machine", "block", "catalyst"}}
    targets = equipment | set(map(full, """compound_fertilizer ammonia aluminium_ingot
        potassium_hydroxide calcium_hydroxide barium_hydroxide nitric_acid synthetic_diesel biodiesel
        premium_fuel seal lubricant composite_plate asphalt_mix tunnel_segment drive_conversion_kit
        displacement_agent gas_injector drilling_mud""".split()))
    targets.update(map(full, """
        dry_manganese_pack manganese_cell zinc_ingot nickel_ingot cobalt_precipitate cobalt_oxide
        pgm_residue iridium_charge lithium_carbonate lfp_cathode nmc_cathode lithium_cell_kit
        m.re_battery m.generator m.steel_casing m.coolant_cell m.advanced_machine m.carbon_fibre
        m.advanced_re_battery m.lead_acid_battery m.single_use_battery m.lithium_dust
        m.lithium_iron_phosphate_battery m.ternary_lithium_battery m.iridium_shard
    """.split()))
    for oil, eco in product((False, True), repeat=2):
        reached, ready, rules = reach(oil, eco)
        require(targets <= reached, ("Missing gameplay target", oil, eco, targets - reached))
        missing = {k for k in ENTRIES if full(k) not in reached}
        expected = set() if oil else set(OIL_ONLY)
        if not eco:
            expected.add("carbon_crushed_charge")
        if not oil and not eco:
            expected.update(("ethane", "propane"))
        require(missing == expected, ("Unexpected material boundary", oil, eco, missing ^ expected))
        if oil and eco:
            locked = {key: sorted(need - reached) for key, (need, _) in rules.items() if key not in ready}
            require(not locked, locked)
        deterministic = reach(oil, eco, guaranteed=True)[0]
        require(targets <= deterministic, ("Chance gate", targets - deterministic))
        print(f"  oil={int(oil)} eco={int(eco)}: {len(ENTRIES) - len(missing)}/{len(ENTRIES)} entries, "
              f"{len(set(PROC) & ready)} runnable processes, {len(targets)} guaranteed goals")
    all_known = ROOTS | DERIVED | {full(path) for path in ENTRIES} | {full(path) for path in ADVANCED}
    used = set().union(*(r[0] for r in rules.values()))
    made = set().union(*(r[1] for r in rules.values()))
    require((used | made) <= all_known, ("Unknown external ID", (used | made) - all_known))
    terminal = {"drive_conversion_kit", "displacement_agent", "gas_injector", "premium_fuel"}
    terminal.update(("powered_plate", "replication_module", "graphics_card", "mobile_phone", "laptop", "mine_probe", "mine_dispatch_card", "plant_blueprint"))
    unused = {k for k, kind, *_ in ENTRIES.values()
              if kind in ("fluid", "item", "catalyst") and full(k) not in used and k not in terminal}
    require(not unused, ("No consumers", unused))
    # Neither transistor line may depend on the other one, an imported drawing, or an MFSU.
    factory = set(map(full, ("m.mfe","m.lapotron_crystal","soldering_machine","cleanroom_controller",
                             "crystal_slicer","discrete_fabricator","lithographer","wafer_processor",
                             "chip_packager","power_chip","integrated_board","drawing_integrated")))
    for material in ("germanium_transistor","transistor"):
        blocked = {full(material), full("m.mfsu")}
        state = reach(False, False, guaranteed=True, blocked=blocked)[0]
        require(factory <= state, ("MFE start blocked", material, factory-state))
        require(full("m.mfsu") in reach(False,False,True,{full(material)})[0], ("MFSU",material))
    chips = {"logic_chip","power_chip","memory_chip","signal_chip"}
    for key in chips:
        state = reach(False, False, True, set(map(full,chips-{key})))[0]
        require(full(key) in state and full("dedicated_processor") not in state, ("Independent research",key))
    for key in ("cleanroom_controller","electronic_cleaner","resin_board","soldering_iron","pending_board"):
        state = reach(True,True,blocked={full(key)})[0]
        require(full("m.mfsu") not in state, ("MFSU bypass",key))
    print("  Both transistor starts, MFE wafer line, four parallel chip designs and MFSU gates verified")
    for name in ADVANCED:
        restore = [p for p in PROC.values() if full(name) in process(p)[0]]
        require(len(restore) == 1, name)
        p = restore[0]
        require(not p[6] and stacks(p[4]) == {full(name[6:]): 1}
                and process(p)[0][full(name)] == 1, p)
    for machine, missing in (("molten_electrolyzer", "aluminium_ingot"),
                             ("polymer_press", "seal"), ("catalytic_pool", "ammonia")):
        state = reach(False, False, blocked={full(missing)})[0]
        require(full(machine) in state, ("Bootstrap cycle", machine, missing))
    state = reach(False, False, blocked={"mhera:chemical_reaction_pool", "mhera:advanced_circuit"})[0]
    for path in ("electronic_workbench", "pending_board", "soldering_iron", "carbon_resistor", "paper_capacitor", "solder", "pyrolyzer", "dissolver", "slow_mill", "filter", "crystallizer"):
        require(full(path) in state, ("First workshop gated", path))
    first = PROC["plant_pyrolysis"]
    require(first[8] <= 40 and not first[3] and full("plant_ash") in process(first)[1], first)
    feed, output = workbench(CRAFT["ash_fertilizer"])
    require(feed == {full("plant_ash"): 1, "minecraft:bone_meal": 1}, "First fertilizer")
    require(output == {"mhera:fertilizer": 3}, "First fertilizer")


def check_crafting():
    seen = {}
    shapeless = set()
    ingredients = {}
    for row in CRAFT.values():
        key, _, _, shape, mapping = row
        composition = tuple(sorted(workbench(row)[0].items()))
        if shape == "*":
            shapeless.add(composition)
        else:
            ids = dict(s.split("=") for s in mapping.split(","))
            layout = tuple(tuple(ids.get(c) for c in line) for line in shape.split("/"))
            mirror = tuple(tuple(reversed(line)) for line in layout)
            require(layout not in seen and mirror not in seen, ("Mirror collision", key))
            seen[layout] = key
        ingredients.setdefault(composition, []).append(key)
    for signature in shapeless:
        require(len(ingredients[signature]) == 1, ("Shapeless collision", ingredients[signature]))


def check_metals():
    """A conserved potential at each step, including unclaimed liquor and tailings."""
    for metal, (_, output, raw) in METALS.items():
        ingot = full(output)
        value = {full(raw): 6, "mhera:crushed_" + metal: 3, full(f"fine_{metal}_ore"): 6,
                 full(metal + "_leachate"): Fraction(5, 1000),
                 full(metal + "_mother_liquor"): Fraction(1, 600 if metal == "gold" else 200),
                 full(metal + "_tailings"): 1, ingot: 1}
        intermediate = {"iron": "iron_hydroxide", "gold": "gold_grains",
                        "tin": "tin_oxide", "lead": "lead_carbonate"}.get(metal)
        if intermediate:
            value[full(intermediate)] = 1
        # Byproduct iron from unrelated ores is outside the ore multiplier.
        # The only route into the multiplier is raw or ordinary crushed ore.
        for k, row in PROC.items():
            a, b = process(row)
            if row[11] != "mineral":
                require(not ((set(value) - {ingot}) & set(b)), ("New metal source", k))
                continue
            before, after = (sum(n * value.get(x, 0) for x, n in side.items()) for side in (a, b))
            require(before == after, ("Metal imbalance", metal, k, before, after))
            require(not any(x in a for x in (ingot, "mhera:purified_" + metal,
                                            "mhera:" + metal + "_dust")), k)
        for row in CRAFT.values():
            require(row[1] not in value, ("Crafting re-entry", row[0]))
        for row in WORKSHOP:
            require(row[3] not in value, ("Workshop re-entry", row))
        for form, n in (("fine", 64), ("crushed", 128)):
            for eco in (False, True):
                inventory = Counter({full(raw) if form == "fine" else "mhera:crushed_" + metal: n})

                def batch(name, times=64):
                    a, b = process(PROC[name])
                    for x, amount in a.items():
                        if x in value:
                            require(inventory[x] >= amount * times, (inventory, name, x))
                            inventory[x] -= amount * times
                    for x, amount in b.items():
                        if x in value:
                            inventory[x] += amount * times

                batch(f"{metal}_{form}_milling")
                batch("copper_culture_leaching" if eco and metal == "copper" else f"{metal}_leaching")
                batch(metal + "_refining")
                for stage, size in enumerate((256, 320, 384)):
                    if stage:
                        batch(metal + ("_liquor_recovery" if stage == 1 else "_tail_recovery"))
                    if intermediate and inventory[full(intermediate)]:
                        reduction = "gold_smelting" if metal == "gold" else metal + "_reduction"
                        if eco and metal == "iron":
                            reduction = "iron_gas_reduction"
                        batch(reduction, inventory[full(intermediate)])
                    require(inventory[ingot] == size, (metal, stage, inventory))
                require(+inventory == {ingot: 384}, inventory)
    print("  5 metals × raw/crushed × base/eco: 64 raw equivalents -> 256 -> 320 -> 384 ingots")


def settings(p):
    # The fastest setting is not always the cheapest. Relax wear and use the
    # best possible full-activity FE cost, even when a shared setting could not
    # achieve it simultaneously on other machines.
    dhs = range(1 - p[9], 4 - p[9]) if p[9] else (0,)
    dqs = range(1 - p[10], 4 - p[10]) if p[10] else (0,)
    for dh, dq in product(dhs, dqs):
        rate = max(45, 100 + dh * 18 + dq * 8)
        power = max(45, 100 + dh * 27 + dq * 16)
        yield dh, dq, ceil(p[7]*100 / rate) * ceil(p[8]*power / 100)


def ammonia_settings(p):
    # ProcessMath adjusts the equilibrium yield and returns *both* unreacted
    # gases. Model every setting explicitly, not just the headline 600 mB.
    a, b = process(p)
    n, h, nh = map(full, ("nitrogen", "m.hydrogen", "ammonia"))
    require(a == {n: 400, h: 1200} and b == {nh: 600, n: 100, h: 300}, p)
    maximum = min(a[n], a[h] // 3)
    for dh, dq, cost in settings(p):
        amount = b[nh] // 2 + int(maximum * (dq * 7 - dh * 5) / 100)
        out = {n: a[n] - amount, h: a[h] - 3*amount, nh: 2*amount}
        require(all(0 < count <= 8000 for count in out.values()), (dh, dq, out))
        yield (p[0] + f"/{dh + p[9]}/{dq + p[10]}", a, out, cost)


def exchanges(eco):
    # Positive coefficients are debits. Free water, air, oxygen, steam and
    # cooling are intentionally favorable to a player attempting a loop.
    free = set(map(full, ("v.water", "m.air", "m.oxygen", "m.steam", "m.distilled_water",
                          "m.hot_water", "m.superheated_steam")))
    rows = {}

    def record(key, costs, products, fe=0):
        debit = Counter(costs)
        debit.subtract(products)
        debit["FE"] += fe
        rows[key] = {k: v for k, v in debit.items() if v != 0 and k not in free}

    for p in PROC.values():
        if eco or not p[-1]:
            # Deliberately count every chance output, even 12.5% gallium,
            # and give all catalysts unlimited life.
            if p[0] == "ammonia_synthesis":
                for point in ammonia_settings(p):
                    record(*point)
            else:
                record(p[0], *process(p), fe=min(cost for _, _, cost in settings(p)))
    for row in CRAFT.values():
        record("craft/" + row[0], *workbench(row))
    for _, src, n, dst, m in WORKSHOP:
        record("workshop/" + dst, {src: n}, {dst: m})
    prices = {full(x): price for x, price in VEHICLE_FUEL.items()}
    prices.update({"minecraft:charcoal": 16000, "minecraft:coal": 16000,
                   "mhera:coke": 32000, "mhera:ethanol": 96, "mhera:creosote": 32,
                   "mhera:biogas": 64, "mhera:scrap": 1760, "mhera:scrap_box": 16000})
    if eco:
        prices.update({"mhera:hydrogen": 24, "ecera:natural_gas": 40, "ecera:water_gas": 40, "chera:syngas": 40, "chera:methane": 40})
    for fuel, rate in prices.items():
        record("burn/" + fuel, {fuel: 1}, {}, -rate)

    def host(key, start, end, fe=0):
        record("host/" + key, {full(k): v for k, v in start.items()},
               {full(k): v for k, v in end.items()}, fe)

    # Snapshot of interacting host conversions at the defaults. Include the
    # most favorable two-channel (4 FE/t per channel) magnetic stirring split.
    host("coal_dust", {"v.coal": 1}, {"m.coal_dust": 1})
    host("box", {"m.scrap": 9}, {"m.scrap_box": 1})
    for name, src, dst, _, cost in host_routes(eco):
        record(name, src, dst, cost)
    host("disposable", {"m.single_use_battery": 1}, {}, -4800)
    host("harvest", {"m.plant_ball": 1}, {"m.bio_chaff": 1})
    host("chaff", {"m.bio_chaff": 1}, {"m.biomass": 1000})
    host("slurry", {"m.fertilizer": 4}, {"m.fertilizer_slurry": 1000})
    host("slurry_compound", {"compound_fertilizer": 4}, {"m.fertilizer_slurry": 1000})
    if eco:
        host("water_gas", {"m.coal_dust": 1}, {"e.water_gas": 1000})
        host("sabatier", {"e.water_gas": 1000, "m.hydrogen": 500}, {"e.natural_gas": 950}, 100*68)
        host("creosote", {"e.water_gas": 1000, "m.hydrogen": 500}, {"m.creosote": 800}, 100*68)
        host("steam_reform", {"e.natural_gas": 1000}, {"e.water_gas": 750, "m.hydrogen": 1400}, 100*68)
        host("pyrolysis", {"e.natural_gas": 1000}, {"m.coal_dust": 1, "m.hydrogen": 1000}, 80*164)
        host("shift", {"e.water_gas": 400, "m.ashes": 1}, {"m.hydrogen": 500, "m.fertilizer": 1}, 120*68)
    return rows


def closed_profit(rows, target="FE"):
    """Find profitable closed combinations using a sparse exact-rational simplex.

    Each nonnegative decision variable is a batch count. For every material
    constrain total use minus production to be at most zero. Set a unit cap
    on the sum of the batch counts (scaling a loop cannot change its sign).
    We can start at the feasible origin with one slack per constraint.
    """
    live = dict(rows)
    while True:
        can_make = {k for row in live.values() for k, n in row.items() if n < 0}
        trimmed = {name: row for name, row in live.items()
                   if all(v <= 0 or k in can_make or k == target for k, v in row.items())}
        if len(trimmed) == len(live):
            break
        live = trimmed
    names = sorted(live)
    materials = sorted(can_make - {target})
    size = len(names)
    rows = [{i: Fraction(live[n][m]) for i, n in enumerate(names) if live[n].get(m)}
            for m in materials]
    gains = {i: Fraction(-live[n][target]) for i, n in enumerate(names) if live[n].get(target)}
    rows.append({i: Fraction(1) for i in range(size)})
    basis = list(range(size, size+len(rows)))
    for i, row in enumerate(rows):
        row[basis[i]] = Fraction(1)
    rows[-1][-1] = Fraction(1)
    zero = Fraction()

    def eliminate(row, col, pivot):
        factor = row.get(col)
        if factor:
            for k, v in pivot.items():
                val = row.get(k, zero) - v * factor
                if val:
                    row[k] = val
                else:
                    row.pop(k, None)

    # Bland's rule prevents cycling on zero-length pivots.
    while True:
        col = min((k for k, v in gains.items() if k != -1 and v > 0), default=None)
        if col is None:
            solution = {names[b]: r[-1] for r, b in zip(rows, basis) if b < size and r.get(-1)}
            return -gains.get(-1, zero), solution
        _, _, i = min((row.get(-1, zero) / row[col], basis[i], i)
                      for i, row in enumerate(rows) if row.get(col, 0) > 0)
        basis[i] = col
        pivot = rows[i] = {k: v / rows[i][col] for k, v in rows[i].items()}
        for j, row in enumerate(rows):
            if j != i:
                eliminate(row, col, pivot)
        eliminate(gains, col, pivot)


def check_power():
    integration = ROOT / "src/minecraft/shared/src/main/java/com/chemiera/chera/Integration.java"
    if integration.is_file():
        declared = dict((k, int(n)) for k, n in re.findall(
            r'registerSemifluidFuel\(\s*"chera:(\w+)",\s*([0-9]+),\s*1\)', integration.read_text()))
        require(VEHICLE_FUEL == declared, ("Update the fuel audit", declared))
    for eco in (False, True):
        rows = exchanges(eco)
        # With FE unconstrained, water and air can supply these substances.
        # No carbon/metal feedstock, oil or crop may then come from nowhere.
        materials = {k: {m: v for m, v in r.items() if m != "FE"} for k, r in rows.items()}
        free = set(map(full, ("liquid_air", "nitrogen", "m.hydrogen", "ammonia",
                              "aqueous_ammonia", "nitric_acid", "nitric_oxide", "nitrogen_dioxide")))
        targets = set().union(*materials.values()) - free
        for target in sorted(targets):
            gain, witness = closed_profit(materials, target)
            require(gain == 0, ("Closed matter gain", target, gain, witness))
        print(f"  eco={int(eco)}: {len(targets)} closed material balances with free power")
        # Include the normal, paid pump route. The host's free-water
        # exception is measured separately and cannot mask a second loop.
        rows["host/pumped_scrap"] = {"mhera:scrap": -1, "FE": 1440 + 360*20*8}
        gain, witness = closed_profit(rows)
        require(gain == 0, ("Closed FE gain", gain, witness))
        print(f"  eco={int(eco)}: {len(rows)} batch and fuel rules, closed gain {gain} FE")
        rows["host/free_scrap"] = {"mhera:scrap": -1, "FE": 1440}
        gain, witness = closed_profit(rows)
        # Nine recycler jobs + one boxing + one burn give 3040 FE per 11 steps.
        require(gain == Fraction(3040, 11), ("Host scrap sensitivity", gain, witness))
        print("  Host reference: free water gives +320 FE per scrap, +3040 FE per scrap box")


def check_all():
    check_crafting()
    check_graph()
    check_metals()
    audit_batches(process, workbench)
    check_power()
    print(f"{len(PROC)} processes ({len(FORMULAS)} balanced equations, "
          f"{len(PROC)-len(FORMULAS)} operations), {sum(p[-1] for p in PROC.values())} optional. "
          f"{len(CRAFT)} crafting, {len(WORKSHOP)} workshop, {len(ENTRIES)} registry rows.")
