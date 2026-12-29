"""Native world features, advancement tree and bilingual Wikiera entries."""
import json
from pathlib import Path


def write(out, name, payload):
    dest = out / (name + ".json")
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_text(json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf8")


def tag(out, ns, family, path, values):
    write(out, f"data/{ns}/tags/{family}/{path}", {"replace": False, "values": values})


# vein size, attempts per chunk, minimum and maximum absolute elevations.
# A negative frequency is one attempt per abs(frequency) chunks.
VEINS = {
    "spodumene": (8, 4, -24, 72),
    "sphalerite": (9, 5, -16, 80),
    "nickel_copper_sulfide": (10, 2, -54, 12),
    "bauxite": (11, 7, 12, 126),
    "apatite_ore": (8, 6, -22, 64),
    "cinnabar": (5, 3, -43, 28),
    "limestone": (34, 9, 6, 114),
    "perovskite": (7, 4, -55, 9),
    "titanomagnetite": (6, -3, -57, -12),
    "pyrolusite": (9, 6, -18, 75),
    "realgar": (6, 3, -36, 36),
    "argentite": (7, 4, -44, 28),
    "rare_earth_ore": (6, 4, -50, 30),
}

HOSTED = set(VEINS) - {"limestone"}


def forms(ore):
    return [ore, "deepslate_" + ore] if ore in HOSTED else [ore]


# Biome tags for rivers alone would miss inland bodies of water. List the
# overworld surface biomes explicitly to avoid offshore and cave deposits.
LAKE_BIOMES = """
river frozen_river plains sunflower_plains snowy_plains ice_spikes desert swamp
mangrove_swamp forest flower_forest birch_forest dark_forest old_growth_birch_forest
old_growth_pine_taiga old_growth_spruce_taiga taiga snowy_taiga savanna savanna_plateau
windswept_hills windswept_gravelly_hills windswept_forest windswept_savanna jungle
sparse_jungle bamboo_jungle badlands eroded_badlands wooded_badlands meadow grove
snowy_slopes frozen_peaks jagged_peaks stony_peaks mushroom_fields cherry_grove pale_garden
""".split()


def feature(out, loader, name, configuration, modifiers, biomes="#minecraft:is_overworld"):
    key = "chera:" + name
    write(out, "data/chera/worldgen/configured_feature/" + name, configuration)
    write(out, "data/chera/worldgen/placed_feature/" + name,
          {"feature": key, "placement": modifiers + [{"type": "minecraft:biome"}]})
    write(out, f"data/chera/{loader}/biome_modifier/add_" + name,
          {"type": loader + ":add_features", "biomes": biomes, "features": key,
           "step": "underground_ores"})


def worldgen(out, forge, ore_names):
    loader = "forge" if forge else "neoforge"
    common = "forge" if forge else "c"
    if ore_names != {name for ore in VEINS for name in forms(ore)} | {"mirabilite"}:
        raise ValueError("Ore table and registry disagree")

    def vein(name, size, attempts, lo, hi, hosts):
        targets = [
            {"target": {"predicate_type": "minecraft:tag_match",
                        "tag": "minecraft:" + stone + "_ore_replaceables"},
             "state": {"Name": "chera:" + block}}
            for stone, block in hosts
        ]
        config = {"type": "minecraft:ore", "config": {
            "size": size, "discard_chance_on_air_exposure": 0.0, "targets": targets}}
        rate = ({"type": "minecraft:count", "count": attempts} if attempts > 0
                else {"type": "minecraft:rarity_filter", "chance": -attempts})
        mods = [rate, {"type": "minecraft:in_square"},
                {"type": "minecraft:height_range", "height": {
                    "type": "minecraft:trapezoid", "min_inclusive": {"absolute": lo},
                    "max_inclusive": {"absolute": hi}}}]
        feature(out, loader, name, config, mods)

    for ore, settings in VEINS.items():
        vein(ore, *settings, [("stone", ore), ("deepslate", forms(ore)[-1])])
    # The original seven bauxite attempts start at Y=12 and cannot reach deepslate.
    # Preserve them and allow a smaller, uncommon deposit below the transition.
    vein("deepslate_bauxite", 8, -8, -32, -8, [("deepslate", "deepslate_bauxite")])

    tag(out, "chera", "worldgen/biome", "mirabilite_beds",
        [{"id": "minecraft:" + biome, "required": False} for biome in LAKE_BIOMES])
    # The WG heightmap is the first position ABOVE solid ground. Move down
    # exactly once. A vein or disk would also replace dry bank blocks, so each
    # attempt places just one crystal and checks its own water column.
    config = {"type": "minecraft:simple_block", "config": {"to_place": {
        "type": "minecraft:simple_state_provider", "state": {"Name": "chera:mirabilite"}}}}
    placement = [
        {"type": "minecraft:count", "count": 22},
        {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"},
        {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": -1},
        {"type": "minecraft:block_predicate_filter", "predicate": {
            "type": "minecraft:all_of", "predicates": [
                {"type": "minecraft:matching_blocks", "blocks": [
                    "minecraft:" + p for p in ("gravel", "sand", "red_sand", "mud", "dirt",
                                               "clay", "stone", "andesite", "granite", "diorite")]},
                {"type": "minecraft:matching_blocks", "offset": [0, 1, 0],
                 "blocks": ["minecraft:water"]}]}}
    ]
    feature(out, loader, "mirabilite", config, placement, "#chera:mirabilite_beds")
    for family in (("blocks", "items") if forge else ("block", "item")):
        # No alias to ores/silver or dusts/cinnabar. Those tags would feed
        # Machinera's generic double-yield route before the intended separation.
        tag(out, common, family, "ores", ["chera:" + k for k in sorted(ore_names)
                                          if k not in {"limestone", "mirabilite"}])
        for stone, prefix in (("stone", ""), ("deepslate", "deepslate_")):
            tag(out, common, family, "ores_in_ground/" + stone,
                ["chera:" + prefix + k for k in sorted(HOSTED)])
        for name in sorted(set(VEINS) | {"mirabilite"}):
            suffix = {"apatite_ore": "apatite", "rare_earth_ore": "rare_earth"}.get(name, name)
            path = "stones/limestone" if name == "limestone" else "ores/" + suffix
            tag(out, common, family, path, ["chera:" + k for k in forms(name)])
    for metal in ("nickel", "zinc", "aluminium", "gallium", "titanium", "manganese", "platinum", "palladium"):
        aliases = ("aluminium", "aluminum") if metal == "aluminium" else (metal,)
        for key in aliases:
            tag(out, common, "items" if forge else "item", "ingots/" + key, ["chera:" + metal + "_ingot"])
    tag(out, common, "items" if forge else "item", "plates/aluminium", ["chera:aluminium_plate"])


def advancements(target, out, forge, names, zh, en):
    directory = "advancements" if forge else "advancement"
    old_placement = target == "1.19.2"
    background = ("minecraft:gui/advancements/backgrounds/stone" if target.startswith("26.")
                  else "minecraft:textures/gui/advancements/backgrounds/stone.png")
    done = set()

    def add(node, parent, icon, title, english, description, english_description,
            *, frame="task", placed=False, collect=()):
        if node in done or (parent and parent not in done):
            raise ValueError("Invalid advancement parent " + node)
        done.add(node)
        prefix = "advancements.chera.industry." + node
        for language, a, b in ((zh, title, description), (en, english, english_description)):
            language[prefix + ".title"] = a
            language[prefix + ".description"] = b
        display = {"icon": {"item" if forge else "id": "chera:" + icon},
                   "title": {"translate": prefix + ".title"},
                   "description": {"translate": prefix + ".description"},
                   "frame": frame, "show_toast": bool(parent),
                   "announce_to_chat": frame == "challenge", "hidden": False}
        criteria = {}
        if placed:
            conditions = ({"block": "chera:" + icon} if old_placement else
                          {"location": [{"condition": "minecraft:block_state_property",
                                         "block": "chera:" + icon}]})
            criteria["placed"] = {"trigger": "minecraft:placed_block", "conditions": conditions}
        else:
            for item in collect or (icon,):
                if item not in names and not (item.endswith("_bucket") and item[:-7] in names):
                    raise ValueError("Unregistered advancement item " + item)
                criteria["obtain_" + item] = {"trigger": "minecraft:inventory_changed",
                    "conditions": {"items": [{"items": ["chera:" + k for k in forms(item)]}]}}
        # Each part can be acquired on a different visit, including the four
        # vehicles and the four independently upgraded armor pieces.
        data = {"display": display, "criteria": criteria, "requirements": [[key] for key in criteria]}
        if parent:
            data["parent"] = "chera:industry/" + parent
            data["rewards"] = {"experience": {"task": 5, "goal": 15, "challenge": 35}[frame]}
        else:
            display["background"] = background
        write(out, f"data/chera/{directory}/industry/{node}", data)

    add("root", None, "pyrolyzer", "化工纪元", "Chemiera", "获得一台热解炉。", "Obtain a pyrolysis furnace.")
    add("ash", "root", "plant_ash", "灰里有钾", "Potash in the Ashes",
        "热解植物，收集草木灰。", "Collect plant ash from pyrolysis.")
    add("potash", "ash", "potash", "滤液里的晶体", "Crystals in the Filtrate",
        "获得从草木灰中分离的碳酸钾。", "Obtain potassium carbonate from the leaching line.", frame="goal")
    add("salt", "ash", "mirabilite", "河床寻盐", "Riverbed Crystals",
        "在河床或湖床寻找芒硝。", "Collect mirabilite from a river or lake bed.")
    add("phosphate", "ash", "phosphate_fertilizer", "磷矿进农田", "From Rock to Field",
        "制取磷肥。", "Make phosphate fertilizer.")
    add("cold", "potash", "freezer", "冷端就绪", "Ready to Cool",
        "放置一台冷藏冷冻机。", "Place a refrigeration unit.", placed=True)
    add("air", "cold", "vacuum_still", "分开空气", "Air Separation",
        "放置减压蒸馏器，准备分离液态空气。", "Place a vacuum still to separate liquid air.", placed=True)
    add("pool", "air", "catalytic_pool", "给反应加点速度", "Faster Reactions",
        "放置催化反应池。", "Place a catalytic reaction pool.", placed=True)
    add("ammonia", "pool", "ammonia_bucket", "空气里的氮", "Nitrogen from Air",
        "收集一桶氨气。两路余气都能送回反应池。", "Collect a bucket of ammonia. Both residual gases can be recycled.", frame="goal")
    add("npk", "ammonia", "compound_fertilizer", "氮磷钾齐了", "N, P and K",
        "把氮肥、磷肥与钾肥制成复合肥。", "Combine nitrogen, phosphate and potash fertilizers.", frame="goal")
    add("ore", "root", "bauxite", "浅层矿脉", "Shallow Veins", "取得铝土矿。", "Collect bauxite.")
    add("carbon_feed", "ash", "carbon_iron_charge", "第一炉钢", "Charging the Furnace",
        "用铁锭和炭粉制成含碳铁料。", "Mix an iron ingot with ground carbon.")
    add("pitch_fiber", "carbon_feed", "pitch_fiber", "从焦油抽丝", "Pitch Spinning",
        "把可纺沥青挤成原丝，再送热解炉炭化。", "Extrude spinnable pitch for carbonization.")
    add("zinc", "ore", "zinc_ingot", "一矿四锭", "Four Zinc Ingots",
        "从闪锌矿分离锌，给锰碱电芯备料。", "Recover zinc from sphalerite for alkaline cells.")
    add("lithium", "ore", "lithium_carbonate", "盐湖之外", "Hard Rock Lithium",
        "从锂辉石中分离出碳酸锂。", "Recover lithium carbonate from spodumene.")
    add("cobalt", "ore", "cobalt_oxide", "母液里还有钴", "Cobalt in the Liquor",
        "将八份含钴沉淀集中精炼。", "Refine eight cobalt precipitates together.")
    add("cathode", "lithium", "nmc_cathode", "三元正极", "Three Metals",
        "用镍、锰、钴和锂盐制造三元正极。", "Make a nickel manganese cobalt cathode.", frame="goal")
    add("residues", "cobalt", "iridium_charge", "富集铂族", "Saving Every Trace",
        "攒齐三十二份铂族残渣，制成含铱炉料。", "Concentrate 32 portions of platinum-group residue.", frame="goal")
    add("cell", "ore", "molten_electrolyzer", "熔盐开槽", "A Molten Bath",
        "放置熔融电解池。", "Place a molten salt electrolyzer.", placed=True)
    add("aluminium", "cell", "aluminium_ingot", "轻金属", "Light Metal",
        "取得首批铝锭。", "Obtain aluminium ingots.", frame="goal")
    add("gallium", "ore", "gallium_ingot", "伴生的收获", "A Trace of Gallium",
        "过滤铝土矿碱浸浆时取得镓锭。", "Recover gallium while filtering bauxite slurry.")
    add("copper", "ore", "fine_copper_ore", "比粉碎更细", "A Finer Grind",
        "在慢速研磨机中细磨粗铜或普通粉碎铜矿石。", "Mill raw or crushed copper ore.")
    add("recovery", "copper", "spent_tailings", "尾矿里还有金属", "One More Ingot",
        "完成尾矿回收，取得贫化尾渣。", "Obtain depleted gangue after the last recovery step.", frame="goal")
    add("manganese", "ore", "manganese_steel", "耐磨钢", "Wear Resistance",
        "取得用于工程机械的锰钢。", "Obtain manganese steel for construction vehicles.")
    add("coal", "root", "coal_tar_bucket", "煤里取油", "Oil from Coal",
        "收集一桶煤焦油。", "Collect a bucket of coal tar.")
    add("synthetic", "coal", "synthetic_diesel_bucket", "煤制燃料", "Coal to Fuel",
        "制取一桶合成柴油。", "Obtain a bucket of synthetic diesel.")
    add("bio", "ash", "biodiesel_bucket", "农田供油", "Fuel from the Farm",
        "收集一桶生物柴油。", "Collect a bucket of biodiesel.")
    add("press", "coal", "polymer_press", "模具就位", "Mold Ready",
        "放置高分子材料塑形机。", "Place a polymer molding press.", placed=True)
    add("panel", "press", "composite_plate", "层层加固", "Layer by Layer",
        "压制纤维增强复合板。", "Press a fiber-reinforced panel.", frame="goal")
    add("prospect", "panel", "prospector", "地下油藏", "Below the Surface",
        "制成石油勘探仪。", "Craft an oil prospector.")
    add("drilling", "prospect", "drilling_rig", "立起井架", "Raise the Rig",
        "放置石油钻井架。", "Place an oil drilling rig.", placed=True)
    add("crude", "drilling", "crude_oil_bucket", "第一桶原油", "First Oil",
        "取得一桶原油。", "Collect a bucket of crude oil.")
    add("diesel", "crude", "diesel_bucket", "炼厂投产", "The Refinery",
        "收集一桶炼制的柴油。", "Collect a bucket of refined diesel.", frame="goal")
    add("gear", "panel", "engineering_helmet", "穿上工装", "Ready for Work",
        "分别取得四件工程装备。", "Obtain all four engineering armor pieces.", frame="goal",
        collect=tuple("engineering_" + s for s in ("helmet", "chestplate", "leggings", "boots")))
    add("fusion", "gear", "quantum_engineering_chestplate", "量子工程师", "Quantum Engineer",
        "分别取得四件融合装备。", "Obtain all four pieces of quantum engineering armor.", frame="challenge",
        collect=tuple("quantum_engineering_" + s for s in ("helmet", "chestplate", "leggings", "boots")))
    for path, parent, item, title, english, note, detail in (
        ("bench","root","electronic_workbench","第一块样板","First Prototype","用电烙铁焊接待焊板，用纸导出图纸。","Solder a board with the iron and copy the design onto paper."),
        ("drawing","bench","drawing_redstone","留样","On File","导出红石高级电路图纸。","Export a redstone circuit drawing."),
        ("transistors","bench","transistor_board","分立器件","Discrete Devices","用锗或硅晶体管装配一块控制板。","Assemble a germanium or silicon control board."),
        ("soldering","transistors","soldering_machine","批量焊接","Production Run","给自动焊接机导入一张图纸。","Supply a drawing to an automatic soldering machine."),
        ("cleanroom","transistors","cleanroom_controller","无尘车间","Cleanroom","在厂房西北底角安装控制器。","Put the controller at the northwest floor corner."),
        ("power_chip","cleanroom","power_chip","稳压","Voltage Control","验证电源管理原型板，光刻、切割并封装芯片。","Validate the power prototype, then expose, dice and package a chip."),
        ("control","power_chip","integrated_board","储能升级","Power Upgrade","制作 MFSU 所需的集成主控板。","Assemble the integrated controller for an MFSU."),
        ("processor","cleanroom","dedicated_processor","四种功能，一枚芯片","Four Functions","集齐四类芯片，研制专用处理器。","Develop a dedicated processor from all four chips."),
        ("shop","control","mobile_phone","便携通信","Pocket Communications","装配第一部手机。","Assemble a phone."),
        ("miner","control","smart_miner","自动采掘","Smart Mining","制造智能采矿机。","Build a smart miner."),
        ("orders","control","workshop_controller","协作车间","Supply Lines","制造车间控制器。","Build a workshop controller."),
        ("services","transistors","service_station","水电联供","Public Utilities","制造公共水电站。","Build a utility station."),
        ("blueprint","processor","plant_blueprint","投产验收","Commissioning","在工业试验台验收样品，取得车间工程图。","Verify trial samples to obtain a workshop blueprint.")):
        add(path,parent,item,title,english,note,detail,frame="goal" if path in ("control","processor","blueprint") else "task")
    vehicles = ("excavator", "bulldozer", "tunnel_borer", "road_roller")
    for vehicle, title, english in zip(vehicles, ("起斗", "平整场地", "向山里掘进", "铺平道路"),
                                       ("First Scoop", "Level Ground", "Under the Mountain", "Pave the Road")):
        add(vehicle, "manganese", vehicle, title, english, "取得" + names[vehicle]["zh"] + "。",
            "Obtain the " + names[vehicle]["en"].lower() + ".")
    add("fleet", "excavator", "tunnel_borer", "穿山公路", "A Road through the Mountains",
        "分别取得四种工程机械。", "Obtain all four construction vehicles.", frame="challenge", collect=vehicles)
    add("electric", "manganese", "drive_conversion_kit", "接上电驱", "Electric Drive",
        "制成纯电动力改装套件。", "Craft an electric drive conversion kit.", frame="goal")


def generate(target, out, entries, zh, en):
    forge = target in ("1.19.2", "1.20.1")
    names = {entry["id"]: entry for entry in entries}
    worldgen(out, forge, {k for k, v in names.items() if v["kind"] == "ore"})
    advancements(target, out, forge, names, zh, en)
    localize_processes(zh, en)
    import encyclopedia
    encyclopedia.generate(out, names, zh, en, write)


def localize_processes(zh, en):
    import csv
    tools = Path(__file__).resolve().parent
    translated = dict(line.split(" ", 1) for line in
                      (tools / "chemistry/notes_en.txt").read_text(encoding="utf8").splitlines() if line)
    from encyclopedia import extension_rows
    translated.update({r["id"]: r["note"] for r in extension_rows("process")})
    with (tools.parent / "spec/processes.tsv").open(encoding="utf8") as stream:
        for row in csv.DictReader(stream, delimiter="\t"):
            path = row["id"]
            key = "guide.chera.note." + path
            zh[key] = row["note"]
            if path.endswith(("_fine_milling", "_crushed_milling")):
                metal = path.split("_", 1)[0]
                en[key] = (f"Mill one raw {metal} separately. Recover four units from the main stream, "
                           "then one each from the liquor and tailings."
                           if path.endswith("_fine_milling") else
                           f"Two ordinary crushed {metal} ores equal one raw unit. Purified ore, refined metal and dust cannot enter this step.")
            else:
                en[key] = translated.pop(path)
    if translated:
        raise ValueError("Unmatched English recipe notes: " + str(sorted(translated)))
