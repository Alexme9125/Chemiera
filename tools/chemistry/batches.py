"""Integer batch accounting for new deposits, cathodes, etchant and energy routes."""
from collections import defaultdict

from interop import host_routes, quantities
from model import PROC, CRAFT, WORKSHOP, full, require


def audit_batches(process, workbench):
    lithium = """spodumene_milling spodumene_activation lithium_leaching
        lithium_filtration lithium_precipitation""".split()
    metal = """lithium_chlorination lithium_crystallization lithium_drying lithium_electrolysis""".split()
    zinc = """sphalerite_milling sphalerite_roasting zinc_leaching zinc_filtration
        zinc_crystallization zinc_drying zinc_electrolysis""".split()
    nickel = """nickel_copper_milling nickel_copper_roasting nickel_copper_leaching
        mixed_copper_recovery nickel_cobalt_separation nickel_reduction
        cobalt_precipitation pgm_recovery""".split()

    def run(keys, stock, expected, fe, times=1, extra=False):
        inventory = quantities(stock)
        total = 0
        for step in keys:
            path, count = step if isinstance(step, tuple) else (step, times)
            p = PROC[path]
            start, end = process(p, guaranteed=not extra)
            for material, n in start.items():
                require(inventory[material] >= n*count,
                        ("Missing input", path, material, n*count, inventory))
                inventory[material] -= n*count
            inventory.update({k: n*count for k, n in end.items()})
            total += count*p[7]*p[8]
        require(total == fe, ("Energy drift", keys[0], total, fe))
        require(+inventory == +quantities(expected), ("Batch drift", keys[0], +inventory, expected))

    run(lithium, "spodumene,m.sulfuric_acid:300,soda_ash",
        "lithium_carbonate,aluminosilicate_slag,spent_tailings,sodium_sulfate_liquor:300",
        54960)
    run(lithium + metal, "spodumene,m.sulfuric_acid:300,soda_ash,m.hydrochloric_acid:300,molten_flux:500",
        "m.lithium_dust,m.chlorine:100,molten_flux:400,aluminosilicate_slag,spent_tailings,"
        "sodium_sulfate_liquor:300,carbon_dioxide:100,v.water:250", 156400)
    run(zinc, "sphalerite,m.oxygen:300,m.hydrochloric_acid:600,molten_flux:500",
        "zinc_ingot:4,m.chlorine:200,molten_flux:400,m.sulfur_dioxide:200,spent_tailings:2,v.water:400",
        120240)
    require(PROC["cobalt_precipitation"][4] == "chera:cobalt_precipitate@1@10000@1@1250",
            "Cobalt must supply a base lot and one extra at 1250 in 10000")
    require(PROC["pgm_recovery"][4] == "chera:pgm_residue@1@10000@1@625,chera:spent_tailings@1",
            "PGM must supply a base lot and one extra at 625 in 10000")
    require(PROC["gallium_separation"][4] == "chera:gallium_ingot@1@1250",
            "Gallium must retain its original optional yield")
    for n in (1, 7, 8, 31, 32, 33, 64):
        for extra in (False, True):
            lots = n * (2 if extra else 1)
            co, spare_co = divmod(lots, 8)
            ir, spare_ir = divmod(lots, 32)
            initial = (f"nickel_copper_sulfide:{n},m.oxygen:{600*n},m.sulfuric_acid:{700*n},"
                       f"m.hydrogen:{800*n},industrial_solvent:{100*n+200*ir},"
                       f"m.sodium_hydroxide:{100*n},v.water:{200*n},molten_flux:{500*ir}")
            final = (f"nickel_ingot:{4*n},v.copper_ingot:{n},m.sulfur_dioxide:{400*n},"
                     f"m.sulfuric_acid:{200*n},sodium_sulfate_liquor:{100*n},spent_tailings:{n+ir},"
                     f"cobalt_oxide:{co},m.iridium_shard:{ir},v.water:{100*co},molten_flux:{400*ir},"
                     f"cobalt_precipitate:{spare_co},pgm_residue:{spare_ir}")
            run(nickel + [("cobalt_calcination", co), ("iridium_concentration", ir),
                          ("iridium_refining", ir)], initial, final,
                156080*n + 25920*co + (38720+66560)*ir, times=n, extra=extra)
            require(4*n + n + lots/8 + lots/32 <= 6*n, ("Mixed metal cap", n, extra))
    # Fixed and optional portions refer to one physical item, and can be earned only once.
    channels = defaultdict(set)
    for p in PROC.values():
        for k in process(p)[1]:
            channels[k].add(p[0])
    for row in CRAFT.values():
        channels[row[1]].add("craft/" + row[0])
    for machine, _, _, dst, _ in WORKSHOP:
        channels[dst].add("host/" + machine)
    host = {}
    for key, start, end, _, _ in host_routes(True):
        host[key] = start, end
        for k in end:
            channels[k].add(key)
    for ore in ("spodumene", "sphalerite", "nickel_copper_sulfide"):
        require(not channels[full(ore)], ("Ore re-entry", ore))
    for step in lithium + metal + zinc + nickel + [
            "cobalt_calcination", "iridium_concentration", "iridium_refining"]:
        for target in process(PROC[step])[1]:
            if target in set(map(full, ("spent_tailings", "sodium_sulfate_liquor", "molten_flux",
                                        "carbon_dioxide", "v.copper_ingot"))):
                continue
            if target.startswith("chera:") or target in {"mhera:lithium_dust", "mhera:iridium_shard"}:
                allowed = {step}
                if step == "zinc_leaching" and target == full("zinc_leachate"):
                    allowed.add("recover_germanium")
                    normal, extra = process(PROC[step]), process(PROC["recover_germanium"])
                    require(not (normal[0] - extra[0]) and extra[1] == normal[1] + quantities("pure_germanium"), extra)
                byproducts = {
                    "nickel_rich_liquor": {"lean_nickel_leaching"},
                    "cobalt_precipitate": {"lean_nickel_recovery"},
                    "pgm_residue": {"lean_nickel_recovery"},
                    "iridium_charge": {"pgm_first_iridium", "split_platinum_iridium", "split_palladium_iridium"},
                }
                allowed.update(byproducts.get(target.split(":")[1], set()))
                require(channels[target] == allowed, ("Repeated recovery", target, channels[target]))
    # Discrete precursor and kit allocation for one, two or four finished batteries.
    for n, carbonate, kits in ((1, 2, 3), (2, 3, 2), (4, 5, 0)):
        start = (f"m.iron_dust:{n*2},lithium_carbonate:{carbonate},phosphoric_acid:{250*n},"
                 "battery_separator:4,industrial_solvent:200")
        run([("lfp_precursor", n), ("lfp_sintering", n), "lithium_cell_kit"],
            start, f"lfp_cathode:{2*n},lithium_cell_kit:{kits+n},carbon_dioxide:{100*n}",
            (15680+25920)*n+15680)
        materials = host["linked/lfp"][0]
        require(materials[full("lfp_cathode")] == 2 and materials[full("lithium_cell_kit")] == 1,
                "Battery assembly does not consume its two cathodes and kit")
    run(["nmc_precursor", "nmc_sintering"],
        "nickel_ingot,manganese_ingot,cobalt_oxide,lithium_carbonate,m.oxygen:400",
        "nmc_cathode:2,carbon_dioxide:100", 81280)
    dry, packed = workbench(CRAFT["manganese_cell"])
    require(dry[full("zinc_ingot")] == 1 and packed == quantities("dry_manganese_pack"), dry)
    run(["manganese_cell_filling"], "dry_manganese_pack:4,potassium_hydroxide:400",
        "manganese_cell:8", 10240, times=4)
    run([("biogas_purification", 5), ("methane_reforming", 5),
         ("syngas_separation", 4), ("shift_conversion", 4)],
        "m.biogas:1250,m.steam:1800", "m.hydrogen:3020,carbon_dioxide:1150", 254400)
    run(["syngas_blending", "syngas_separation"], "carbon_monoxide:200,m.hydrogen:200",
        "carbon_monoxide:200,m.hydrogen:200", 11360)
    # The copper in each waste bath is exhausted and only 300 of 400 mB is recovered.
    run(["etchant_copper_recovery", "etchant_regeneration"],
        "spent_etchant:400,m.iron_dust,m.chlorine:100",
        "m.small_copper_dust:2,ferric_etchant:300,saline_wastewater:100", 27200)
    print("  Mineral ledgers: 54960 FE carbonate, 156400 FE lithium, 120240 FE zinc, "
          "156080 FE nickel/copper through byproduct separation")
    print("  14 mixed-ore runs: 32 batches yield 128 Ni, 32 Cu, 4–8 Co and 1–2 iridium shards")
    print("  1/2/4 LFP batteries need 2/3/5 lithium carbonate, including kits")
    print("  Gas balance: 1250 mB biogas + 1800 mB steam -> 3020 mB H2 + 1150 mB CO2, 254400 FE")
