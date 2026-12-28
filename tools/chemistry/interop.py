"""Read-only balance model for the connected host machines.

The chemical pool rows are read from the actual active overlay. This file
does not register recipes. Other rows below are a snapshot of the adjoining
host conversions needed for supply, recycling and energy checks.
"""
from collections import Counter
import csv

from catalogue import ROOT
from model import full, require


TAGS = {
    "#forge:dusts/clay": "mhera:clay_dust",
    "#forge:dusts/sulfur": "mhera:sulfur_dust",
    "#forge:sand": "minecraft:sand",
}


def pool_routes(eco):
    path = ROOT / "spec/industrial-overrides.tsv"
    retired = set()
    active = set()
    with path.open(encoding="utf8", newline="") as stream:
        for row in csv.DictReader(stream, delimiter="\t"):
            if row["action"] == "expect":
                continue
            if row["action"] == "retire":
                retired.add(row["id"])
                continue
            require(row["action"] in ("add", "replace", "legacy"), row["action"])
            name = row['id']
            if not eco and ("ecera:" in name or "ecera" in row["required_mods"]):
                continue
            require(name not in active, ("Repeated pool override", name))
            active.add(name)
            duties = {"none": 0, "low": 64, "medium": 160, "high": 352}
            equipment = {"mhera:chemical_reaction_pool" if row["heat_tier"] == "none"
                         else "mhera:heated_chemical_reaction_pool"}

            def lane(kind):
                quantities = Counter()
                for prefix, max_count, upgrade in (("item", 4, "item_tray_upgrade"),
                                                    ("fluid", 2, "fluid_tank_expansion_upgrade")):
                    terms = row[prefix + "_" + kind].split(",") if row[prefix + "_" + kind] else []
                    if len(terms) > max_count:
                        equipment.add("mhera:" + upgrade)
                    require(len(terms) <= (6 if prefix == "item" else 3), (name, terms))
                    for term in terms:
                        material, count = term.split("@")
                        material = TAGS.get(material, material)
                        require(not material.startswith("#") and material not in quantities, term)
                        require(0 < int(count) <= (64 if prefix == "item" else 8000), term)
                        quantities[material] = int(count)
                return quantities

            # Optimistic lower bound for two channels sharing a magnetizer.
            cost = int(row["duration"]) * (4 + duties[row["heat_tier"]])
            yield "pool/" + name, lane("inputs"), lane("outputs"), equipment, cost
    require(not (retired & active), ("Retired pool reaction still active", retired & active))


# Connections through the host machines and the linked assembly replacements.
# The equipment column is an availability requirement, not a consumable.
ROUTES = """
smelt_resin - m.resin m.rubber
tin_wire - m.rubber,m.tin_cable m.insulated_tin_cable
copper_wire - m.rubber,m.copper_cable m.insulated_copper_cable
battery - m.insulated_tin_cable,m.tin_casing:4,v.redstone:2 m.re_battery
mfe - m.energy_crystal:4,m.machine,m.double_insulated_gold_cable:4 m.mfe
lapotron - m.energy_crystal,m.advanced_circuit:2,m.lapis_dust:6 m.lapotron_crystal
mfsu - m.mfe,m.advanced_machine,m.lapotron_crystal:6,integrated_board m.mfsu
generator - m.re_battery,m.iron_plate:3,m.iron_furnace m.generator
circuit - m.iron_plate,m.insulated_copper_cable:6,v.redstone:2 m.circuit
board - etched_board:2,v.redstone:4,m.rubber:2 m.circuit:2
compressor - v.stone:7,m.machine,m.circuit m.compressor
macerator - v.flint:3,v.cobblestone:2,m.machine,m.circuit m.macerator
extractor - m.treetap:4,m.machine,m.circuit m.extractor
pool - m.tank,m.machine,m.circuit,v.glass,m.iron_plate,m.insulated_copper_cable m.chemical_reaction_pool
heated_pool - m.chemical_reaction_pool,m.advanced_circuit,m.coil,m.copper_plate,m.electric_heat_generator m.heated_chemical_reaction_pool
heat_gen - m.heat_conductor,m.circuit,m.re_battery,m.iron_casing m.electric_heat_generator
air m.compressor m.fluid_cell m.air:1000
electrolyzer - m.empty_cell:2,m.machine,m.insulated_copper_cable:4,m.circuit m.electrolyzer
water m.electrolyzer v.water:40 m.hydrogen:40,m.oxygen:20 25600
brine m.chemical_reaction_pool v.water:250,m.mineral_salt m.brine:250 160
brine_electrolysis m.electrolyzer m.brine:200 m.hydrogen:100,m.chlorine:100,m.sodium_hydroxide:200 25600
reused_salt m.electrolyzer m.sodium_chloride_solution:200 m.hydrogen:100,m.chlorine:100,m.sodium_hydroxide:200 25600
coolant m.canner v.water:1000,m.lapis_dust:8 m.coolant:1000 400
distilled_coolant m.canner m.distilled_water:1000,m.lapis_dust m.coolant:1000 400
pack_coolant - m.coolant:1000,m.fluid_cell m.coolant_cell
press_steel m.metal_former m.steel_ingot m.steel_plate 8000
steel_casing m.metal_former m.steel_plate m.steel_casing:2 8000
steel_shaft m.metal_former m.steel_ingot:9 m.steel_shaft 8000
steel_tank - m.steel_plate,m.empty_cell m.steel_tank
reduced_iron - reduced_iron v.iron_ingot
pitch_extrusion m.metal_former spinning_pitch pitch_fiber 8000
mesh - m.carbon_fibre:2 m.carbon_mesh
carbon_plate m.compressor m.carbon_mesh m.carbon_plate 2400
advanced_frame - m.steel_plate:4,m.carbon_plate:2,m.alloy:2,m.machine m.advanced_machine
press_cake - press_cake,v.bone_meal m.fertilizer:2
paper m.compressor washed_fiber:4 v.paper:12 2400
iron_dust m.macerator v.iron_ingot m.iron_dust
copper_dust m.macerator v.copper_ingot m.copper_dust
copper_piles m.compressor m.small_copper_dust:9 m.copper_dust 2400
disposable - m.insulated_copper_cable,v.redstone,manganese_cell m.single_use_battery:5
lead_mix - m.insulated_copper_cable:2,m.bronze_casing:4,lead_positive_mix,m.lead_plate dry_battery_pack
lead_acid - m.lead_plate:4,m.double_insulated_gold_cable,m.advanced_re_battery:2,battery_separator,m.rubber m.lead_acid_battery
lfp - m.carbon_plate:2,m.advanced_circuit,m.iron_plate:2,m.lapotron_crystal,lfp_cathode:2,lithium_cell_kit m.lithium_iron_phosphate_battery
nmc - m.carbon_plate:2,m.advanced_circuit,nmc_cathode:2,m.lithium_iron_phosphate_battery,m.gold_plate:2,m.iridium_shard m.ternary_lithium_battery
iridium_ore m.compressor m.iridium_shard:9 m.iridium_ore 2400
fermentation m.fermenter m.biomass:500 m.biogas:10000,m.fertilizer
coking m.coke_kiln v.coal m.coke,m.creosote:500
"""
ECO = """
crushed_charge - m.crushed_iron,char_dust carbon_crushed_charge
"""


def quantities(text):
    result = Counter()
    for term in text.split(","):
        name, _, n = term.partition(":")
        result[full(name)] += int(n or 1)
    return result


def host_routes(eco):
    yield from pool_routes(eco)
    for line in (ROUTES + (ECO if eco else "")).strip().splitlines():
        if not line:
            continue
        name, machine, source, output, *energy = line.split()
        equipment = set() if machine == "-" else {full(machine)}
        yield "linked/" + name, quantities(source), quantities(output), equipment, int(energy[0]) if energy else 0
    for feed, amount in (("v.iron_ore", 200), ("v.raw_iron", 200),
                         ("m.crushed_iron", 200), ("m.purified_iron", 150)):
        yield ("linked/reduce/" + feed, quantities(feed + ",m.hydrogen:" + str(amount)),
               quantities("reduced_iron,spent_tailings"), {full("m.blast_furnace")}, 0)
    gases = [("m.air", 4000), ("m.oxygen", 800)]
    if eco:
        gases += [("e.water_gas", 1200), ("e.natural_gas", 300)]
    for gas, amount in gases:
        feeds = ["carbon_iron_charge", "carbon_dust_charge"]
        if gas.startswith("e."):
            feeds.append("carbon_crushed_charge")
        for feed in feeds:
            yield ("linked/smelt/" + gas + "/" + feed, quantities(feed + "," + gas + ":" + str(amount)),
                   quantities("m.steel_ingot,m.slag"), {full("m.blast_furnace")}, 0)
