"""Generate Chemiera's item and fluid tags from registered content, without altering recipes."""

import legacy


# Keep processing intermediates specific. An ore, a fine and a residue can contain the same
# metal without being interchangeable in crushing, smelting or by-product recovery.
ITEM_FAMILIES = [
    ("ingots", "金属锭", "Metal ingots",
     "gallium_ingot aluminium_ingot titanium_ingot manganese_ingot nickel_ingot zinc_ingot "
     "manganese_steel vanadium_steel platinum_ingot palladium_ingot"),
    ("passives", "无源元件", "Passive components", "carbon_resistor paper_capacitor"),
    ("discrete_devices", "分立器件", "Discrete devices", "germanium_transistor transistor diode"),
    ("semiconductors", "半导体材料", "Semiconductor materials", "pure_silicon pure_germanium silicon_wafer germanium_wafer"),
    ("board_stock", "制板材料", "Board stock", "pending_board resin_board solder silver_palladium_paste"),
    ("controllers", "控制板和模组", "Control boards and modules", "integrated_board transistor_board powered_plate replication_module"),
    ("control_cards", "控制卡", "Control cards", "dispatch_card mine_logic_card mine_supply_card mine_dispatch_card"),
    ("consumer_electronics", "消费电子产品", "Consumer electronics", "mobile_phone laptop graphics_card"),
    ("survey_supplies", "选矿与试生产材料", "Beneficiation and commissioning supplies",
     "flotation_agent gallium_tailings lean_nickel_tailings pgm_concentrate pgm_tailings platinum_charge palladium_charge trial_log"),
    ("alloys", "合金", "Alloys", "manganese_steel vanadium_steel rare_earth_alloy"),
    ("metal_products", "冶炼金属", "Refined metals", "gold_grains reduced_iron calcium_granules"),
    ("plates", "工业板材", "Industrial plates", "aluminium_plate clean_steel_plate composite_plate"),
    ("carbon_materials", "炭材料", "Carbon materials", "activated_carbon char_dust carbon_support"),
    ("plant_residues", "植物加工残余物", "Plant residues",
     "plant_ash char_residue press_cake wood_residue"),
    ("plant_products", "植物加工原料", "Plant products", "starch glucose cellulose washed_fiber"),
    ("oilfield_supplies", "油田耗材", "Oilfield supplies", "drilling_mud gas_injector displacement_agent"),
    ("plant_parts", "化工设备部件", "Plant components",
     "filter_mesh carbon_electrode refractory_brick steel_mold"),
    ("drive_parts", "工程机械动力部件", "Vehicle power components",
     "drive_conversion_kit hydraulic_cylinder chassis diesel_engine drive_battery bearing"),
    ("protective_parts", "防护和密封件", "Protective and sealing parts", "seal insulator visor lining"),
    ("electronics", "电子器件", "Electronic components",
     "magnet sensor conductive_paste optical_crystal detector copper_clad_board etched_board"),
    ("paving_materials", "铺路材料", "Paving materials", "asphalt_mix pitch asphalt"),
    ("fertilizers", "肥料", "Fertilizers",
     "nitrogen_fertilizer phosphate_fertilizer potash_fertilizer compound_fertilizer"),
    ("fertilizer_ingredients", "肥料原料", "Fertilizer ingredients",
     "ammonium_sulfate ammonium_phosphate ammonium_bicarbonate urea calcium_nitrate "
     "superphosphate potassium_sulfate potassium_chloride potash"),
    ("carbonates", "碳酸盐", "Carbonates",
     "potash chalk soda_ash barium_carbonate lead_carbonate lithium_carbonate"),
    ("hydrogen_carbonates", "碳酸氢盐", "Hydrogen carbonates", "baking_soda ammonium_bicarbonate"),
    ("chlorides", "氯化物", "Chlorides",
     "potassium_chloride calcium_chloride aluminium_chloride hydrated_lithium_chloride"),
    ("sulfates", "硫酸盐", "Sulfates", "potassium_sulfate barium_sulfate ammonium_sulfate alum "
     "#gypsum_dusts #sodium_sulfate_dusts"),
    ("calcium_compounds", "钙化合物", "Calcium compounds",
     "quicklime chalk calcium_chloride calcium_sulfite calcium_nitrate #gypsum_dusts"),
    ("oxides", "金属氧化物", "Metal oxides",
     "quicklime barium_oxide alumina iron_oxide tin_oxide manganese_oxide titanium_dioxide "
     "vanadium_oxide rare_earth_oxide cobalt_oxide"),
    ("metal_hydroxides", "金属氢氧化物", "Metal hydroxides", "aluminium_hydroxide iron_hydroxide"),
    ("silica_products", "二氧化硅制品", "Silica products", "silica_gel #precipitated_silica"),
    ("mineral_powders", "矿物粉料", "Mineral powders",
     "apatite_powder barite_powder pyrolusite_powder #gypsum_dusts"),
    ("concentrates", "精矿", "Ore concentrates",
     "fluorspar phosphate_rock barite rare_earth_concentrate silver_concentrate "
     "spodumene_concentrate sphalerite_concentrate nickel_copper_concentrate"),
    ("roasted_minerals", "焙烧矿料", "Roasted minerals",
     "activated_spodumene zinc_calcine nickel_copper_calcine"),
    ("fine_ores", "细磨矿", "Milled ores", "fine_copper_ore fine_iron_ore fine_gold_ore fine_tin_ore fine_lead_ore"),
    ("metal_tailings", "含金属尾矿", "Metal-bearing tailings",
     "copper_tailings iron_tailings gold_tailings tin_tailings lead_tailings"),
    ("mineral_residues", "矿物处理残渣", "Mineral residues", "spent_tailings red_mud aluminosilicate_slag"),
    ("trace_recovery", "伴生金属回收料", "By-product recovery materials",
     "pgm_filter_cake cobalt_precipitate pgm_residue iridium_charge"),
    ("electrolysis_charges", "熔融电解炉料", "Molten electrolysis charges",
     "alumina_charge dry_lithium_charge dry_zinc_charge iridium_charge"),
    ("hydrated_salts", "水合盐", "Hydrated salts", "hydrated_lithium_chloride hydrated_zinc_salt alum"),
    ("iron_charges", "含碳铁炉料", "Carbon-bearing iron charges",
     "carbon_iron_charge carbon_dust_charge carbon_crushed_charge"),
    ("resins", "树脂", "Resins", "polyethylene polypropylene polyester acrylic phenolic urea_resin polystyrene"),
    ("rubber_materials", "橡胶材料", "Rubber materials",
     "rubber_compound elastomer polybutadiene vulcanized_blank #reinforced_rubber"),
    ("fiber_products", "纤维和层压材料", "Fibers and laminates",
     "acetate_film woven_fiber resin_prepreg resin_fabric phenolic_sheet pitch_fiber"),
    ("polymer_ingredients", "聚合物原料", "Polymer ingredients",
     "terephthalic_acid spinning_pitch urea cellulose"),
    ("process_aids", "生产助剂", "Process aids", "soap synthetic_wax solid_lubricant #boiler_descalers"),
    ("filter_cakes", "滤饼", "Filter cakes", "sulfur_cake pgm_filter_cake"),
    ("battery_parts", "电池部件", "Battery components",
     "lead_positive_mix dry_battery_pack battery_separator dry_manganese_pack "
     "lfp_precursor lfp_cathode nmc_precursor nmc_cathode lithium_cell_kit manganese_cell"),
    ("batteries", "蓄电池", "Rechargeable batteries", "drive_battery #lead_acid_cells #lfp_cells #nmc_cells"),
]

# Every fluid has a leaf tag containing its still and flowing forms. Families refer to those
# leaves, so a pack adding an equivalent fluid to a leaf also updates the relevant family.
FLUID_FAMILIES = [
    ("wafer_reagents", "晶圆工艺用液", "Wafer reagents", "electronic_cleaner photoresist"),
    ("ore_pulps", "深层矿浆", "Deep ore pulps", "pgm_pulp lean_pgm_pulp lean_bauxite_pulp lean_nickel_pulp"),
    ("platinum_group_liquors", "铂族分离母液", "Platinum-group liquors",
     "platinum_palladium_liquor platinum_iridium_liquor palladium_iridium_liquor"),
    ("fuels", "发动机燃料", "Engine fuels", "diesel synthetic_diesel biodiesel premium_fuel"),
    ("acids", "酸", "Acids", "nitric_acid sulfuric_acid hydrochloric_acid phosphoric_acid acetic_acid "
     "fatty_acid acrylic_acid"),
    ("mineral_acids", "无机酸", "Mineral acids", "nitric_acid sulfuric_acid hydrochloric_acid phosphoric_acid"),
    ("alkalis", "碱液和石灰乳", "Alkali solutions and milk of lime",
     "potassium_hydroxide calcium_hydroxide barium_hydroxide aqueous_ammonia"),
    ("inorganic_gases", "无机气体", "Inorganic gases", "nitrogen ammonia carbon_dioxide carbon_monoxide "
     "nitric_oxide nitrogen_dioxide sulfur_dioxide sulfur_trioxide"),
    ("air_products", "空气分离原料和产物", "Air separation materials", "liquid_air nitrogen"),
    ("brines", "无机盐溶液", "Salt solutions",
     "potash_liquor potassium_brine soda_solution calcium_brine sodium_aluminate alum_liquor "
     "sodium_sulfate_liquor sodium_silicate_solution lithium_chloride_solution"),
    ("slurries", "矿浆和悬浊液", "Slurries and suspensions", "ash_slurry phosphate_slurry gypsum_slurry "
     "aluminate_slurry rare_earth_slurry silver_slurry sulfur_suspension titanium_slurry gold_leachate"),
    ("ore_liquors", "选矿和浸出液", "Ore processing liquors",
     "copper_leachate iron_leachate gold_leachate tin_leachate lead_leachate rare_earth_solution "
     "lithium_leachate zinc_leachate nickel_copper_leachate"),
    ("mother_liquors", "分离母液", "Mother liquors",
     "copper_mother_liquor iron_mother_liquor gold_mother_liquor tin_mother_liquor lead_mother_liquor "
     "cobalt_mother_liquor sodium_sulfate_liquor"),
    ("refined_liquors", "提纯液和分离液", "Purification and separation liquors",
     "purified_lithium_liquor purified_zinc_liquor nickel_cobalt_liquor nickel_rich_liquor"),
    ("electrolytes", "电解质", "Electrolytes", "molten_flux potassium_hydroxide sulfuric_acid"),
    ("etchants", "蚀刻用液", "Etching liquids", "ferric_etchant spent_etchant"),
    ("wastewater", "工业废液", "Industrial effluents", "saline_wastewater ferrous_liquor spent_etchant"),
    ("biomass_liquids", "生物质加工液", "Biomass processing liquids",
     "vegetable_oil wood_vinegar sugar_solution paper_pulp hydrolysate"),
    ("alcohols", "醇", "Alcohols", "methanol ethanol isopropanol glycerol ethylene_glycol"),
    ("aldehydes", "醛及其溶液", "Aldehydes and solutions", "formaldehyde acetaldehyde"),
    ("organic_solvents", "有机溶剂", "Organic solvents",
     "industrial_solvent acetone ethanoate isopropanol ethanol benzene"),
    ("esters", "酯", "Esters", "ethanoate ester_oil acrylate"),
    ("olefins", "烯烃", "Olefins", "ethylene propylene butadiene isobutene mixed_olefins"),
    ("light_alkanes", "轻质烷烃", "Light alkanes", "methane ethane propane"),
    ("aromatics", "芳香族原料", "Aromatic feedstocks", "phenol benzene ethylbenzene styrene para_xylene"),
    ("polymer_feedstocks", "聚合物原料液", "Polymer feedstocks",
     "ethyl_chloride acrylate acrylic_acid styrene phenol formaldehyde ethylene_glycol"),
    ("process_gases", "工艺混合气", "Process gas mixtures", "syngas refinery_gas mixed_olefins"),
    ("oils", "原料油", "Feedstock oils", "crude_oil heavy_oil vegetable_oil"),
    ("distillates", "石油馏分", "Petroleum fractions",
     "naphtha diesel_cut vacuum_gas_oil lube_cut residue cracked_naphtha heavy_oil"),
    ("coal_products", "煤焦油加工液", "Coal tar products", "coal_tar coal_light_oil tar_oil tar_pitch"),
    ("lubricants", "润滑材料", "Lubricants", "lubricant ester_oil lube_cut"),
    ("fuel_blending", "燃油调和原料", "Fuel blending materials",
     "fuel_additive diesel biodiesel synthetic_diesel"),
    ("glycerol_products", "甘油和粗甘油", "Glycerol products", "glycerol glycerol_solution"),
]

# Conservative interoperability whitelist. Process-specific liquors, grades and half-finished
# products must not acquire a tag for a usable final product merely because their names overlap.
COMMON_FLUIDS = """
crude_oil diesel biodiesel nitrogen ammonia nitric_acid sulfuric_acid hydrochloric_acid
phosphoric_acid sulfur_dioxide sulfur_trioxide carbon_monoxide carbon_dioxide nitric_oxide
nitrogen_dioxide potassium_hydroxide barium_hydroxide liquid_air lubricant coal_tar heavy_oil
vegetable_oil acetic_acid syngas methanol ethanol methane ethylene propylene ethane propane
acetaldehyde phenol benzene ethylbenzene styrene butadiene acetone isopropanol glycerol
naphtha isobutene ethylene_glycol para_xylene ethyl_chloride
""".split()

# A material family should describe routing or stock selection, never imply equal process yield.
ECO = ("natural_gas", "water_gas", "culture_medium")


def optional(identifier):
    return {"id": identifier, "required": False}


def generate(version, entries, tag, name):
    """Declare tags for every registered item and fluid, including retained old-world stock."""
    common = "forge" if version in ("1.19.2", "1.20.1") else "c"
    records = {e["id"]: e for e in entries}
    names = set()

    def write(kind, path, values, zh, en):
        values = list(values)
        if (kind, path) in names or not values:
            raise ValueError(f"Duplicate or empty {kind} tag {path}")
        names.add((kind, path))
        tag("chera", kind, path, values)
        suffix = "chera." + path.replace("/", ".")
        name("tag." + kind + "." + suffix, zh, en)
        name("tag." + suffix, zh, en)

    def group(path, zh, en, ids):
        write("item", path, ("chera:" + x for x in sorted(ids)), zh, en)

    def kind_ids(kind):
        return {k for k, v in records.items() if v["kind"] == kind}

    chips = ("logic", "power", "signal", "memory", "processor")
    group("integrated_circuits", "集成芯片", "Integrated circuits",
          [part + "_chip" for part in chips[:-1]] + ["dedicated_processor"])
    group("drawings", "电路图纸", "Circuit drawings", [key for key in kind_ids("item") if key.startswith("drawing_")])
    for ending, zh, en in (("prototype","原型板","Prototypes"), ("design","验证样板","Validated designs"),
                            ("mask","光刻掩模","Photomasks"), ("pattern","图形晶圆","Patterned wafers"), ("die","裸片","Dies")):
        group("chip_fabrication/"+ending, zh, en, [part+"_"+ending for part in chips])
    group("mask_stock","制版材料","Mask substrate",["mask_blank"])
    group("ore_samples", "矿物样本", "Mineral samples", kind_ids("ore"))
    for ore, zh, en in (("realgar", "雄黄", "Realgar"), ("cinnabar", "朱砂", "Cinnabar")):
        group("ores/" + ore, zh, en, [ore, "deepslate_" + ore])
    group("machines", "化工设备", "Chemical machinery", kind_ids("machine"))
    group("field_equipment", "油田设备", "Oilfield equipment", ["drilling_rig", "pumpjack"])
    group("structures", "多方块结构件", "Multiblock components",
          kind_ids("block") - {"asphalt", "tunnel_segment"})
    group("civil_engineering", "道路和隧道构件", "Road and tunnel blocks", ["asphalt", "tunnel_segment"])
    group("vehicles", "工程机械", "Construction vehicles", kind_ids("vehicle"))
    group("tools", "化工工具", "Process tools", kind_ids("tool"))
    group("engineering_armor", "工程套装", "Engineering armor", kind_ids("armor"))
    group("quantum_armor", "量子工程套装", "Quantum engineering armor",
          [k for k in kind_ids("armor") if k.startswith("quantum_")])
    catalysts = kind_ids("catalyst")
    advanced = {k for k in catalysts if k.startswith("advanced_")}
    group("catalysts", "可用催化剂", "Active catalysts", catalysts)
    group("regenerable_catalysts", "可再生催化剂", "Regenerable catalysts", advanced)
    group("spent_catalysts", "失活催化剂", "Spent catalysts", kind_ids("spent"))
    for path, zh, en, words in ITEM_FAMILIES:
        values = ["#chera:" + k[1:] if k.startswith("#") else "chera:" + k for k in words.split()]
        write("item", path, values, zh, en)

    # Legacy item leaves are emitted by legacy.resources and include the optional host ID.
    for prefix in ("tag.item.chera.", "tag.chera."):
        name(prefix + "pulp_logs", "制浆原木和木头", "Pulpwood")
    for key, path in legacy.TAGS.items():
        row = records["legacy_" + key]
        for prefix in ("tag.item.chera.", "tag.chera."):
            name(prefix + path, row["zh"].removesuffix("（兼容）"), row["en"].removesuffix(" (Legacy)"))

    # Both filled forms identify the same fluid, but a cell cannot take a bucket's place.
    containers = {"bucket": [], "cell": []}
    for key in sorted(kind_ids("fluid")):
        path = key.removeprefix("legacy_")
        row = records[key]
        zh = row["zh"].removesuffix("（兼容）")
        en = row["en"].removesuffix(" (Legacy)")
        pair = ["chera:" + key, "chera:flowing_" + key]
        if key != path:
            pair += [optional("mhera:" + path), optional("mhera:flowing_" + path)]
        write("fluid", path, pair, zh, en)
        filled = []
        for form in containers:
            contents = ["chera:" + key + "_" + form]
            if key != path:
                contents.append(optional("mhera:" + path + "_" + form))
            containers[form].extend(contents)
            filled.extend(contents)
            if form == "bucket" and path in COMMON_FLUIDS:
                tag(common, "item", "buckets/" + path, contents)
        write("item", "containers/" + path, filled, zh + "容器", en + " containers")
        if path in COMMON_FLUIDS:
            tag(common, "fluid", path, pair)

    write("item", "buckets", containers["bucket"], "化工流体桶", "Chemical fluid buckets")
    write("item", "fluid_cells", containers["cell"], "化工流体单元", "Chemical fluid cells")
    for path, zh, en, words in FLUID_FAMILIES:
        values = ["#chera:" + k for k in words.split()]
        if path == "alkalis":
            values.extend([optional("mhera:sodium_hydroxide"), optional("mhera:flowing_sodium_hydroxide")])
        write("fluid", path, values, zh, en)
    write("fluid", "ecolera_inputs",
          [optional("ecera:" + prefix + key) for key in ECO for prefix in ("", "flowing_")],
          "环保纪元工艺原料", "Ecolera process feedstocks")

    # Existing ore and metal leaves are emitted in world.py. Only genuine buckets, ingots and
    # plates enter the shared parents. No second path for crushed ores, tailings or compounds.
    tag(common, "item", "buckets", ["chera:" + key + "_bucket" for key in sorted(kind_ids("fluid"))])
    tag(common, "item", "ingots", ["chera:" + key for key in sorted(kind_ids("item"))
                                  if key.endswith("_ingot") or key in {"manganese_steel", "vanadium_steel"}])
    for alloy in ("manganese_steel", "vanadium_steel"):
        tag(common, "item", "ingots/" + alloy, ["chera:" + alloy])
    tag(common, "item", "plates", ["chera:aluminium_plate"])
    tag(common, "item", "plates/aluminum", ["chera:aluminium_plate"])
    armor = ["chera:" + key for key in sorted(kind_ids("armor"))]
    tag(common, "item", "armors", armor)
    if common == "forge":
        for slot, part in (("helmets", "helmet"), ("chestplates", "chestplate"),
                           ("leggings", "leggings"), ("boots", "boots")):
            tag("forge", "item", "armors/" + slot, [key for key in armor if key.endswith("_" + part)])
    tag(common, "item", "batteries", ["chera:drive_battery", "chera:legacy_lead_acid_battery",
                                      "chera:legacy_lithium_iron_phosphate_battery",
                                      "chera:legacy_ternary_lithium_battery"])
    dusts = {
        "apatite": "apatite_powder", "barite": "barite_powder",
        "gypsum": "legacy_gypsum_dust", "sodium_sulfate": "legacy_sodium_sulfate_dust",
    }
    tag(common, "item", "dusts", ["chera:" + key for key in dusts.values()])
    for path, key in dusts.items():
        tag(common, "item", "dusts/" + path, ["chera:" + key])
