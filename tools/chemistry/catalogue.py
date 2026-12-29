"""Stable registry paths and display names. Buckets and spent catalysts are derived."""
import csv
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'spec'
ENTRIES = {}


def register(kind, body):
    for line in body.strip().splitlines():
        path, zh, en = line.split(maxsplit=2)
        if path in ENTRIES:
            raise ValueError("Duplicate material " + path)
        ENTRIES[path] = (path, kind, zh, en)


def write_table(name, columns, rows):
    OUT.mkdir(parents=True, exist_ok=True)
    with (OUT / (name + ".tsv")).open("w", encoding="utf-8", newline="") as fp:
        writer = csv.writer(fp, delimiter="\t", lineterminator="\n")
        writer.writerow(columns.split())
        writer.writerows(rows)


def export():
    write_table("entries", "id kind zh en", ENTRIES.values())


register('machine', """
pyrolyzer 热解炉 Pyrolysis Furnace
molten_electrolyzer 熔融电解池 Molten Salt Electrolyzer
dissolver 搅拌溶解仓 Agitated Dissolver
slow_mill 慢速研磨机 Low-Speed Mill
crystallizer 蒸发结晶炉 Evaporative Crystallizer
vacuum_still 减压蒸馏器 Vacuum Still
freezer 冷藏冷冻机 Refrigeration Unit
polymer_press 高分子材料塑形机 Polymer Molding Press
catalytic_pool 催化反应池 Catalytic Reaction Pool
filter 过滤机 Filter
drilling_rig 石油钻井架 Oil Drilling Rig
pumpjack 抽油机 Pumpjack
distillation_tower 原油初馏塔 Crude Distillation Tower
""")
register('block', """
casing 工业耐压外壳 Pressure Casing
tower_segment 精馏塔节 Distillation Column Section
condenser 冷凝器 Condenser
reaction_chamber 并联反应室 Parallel Reaction Chamber
electrode_block 电极组 Electrode Bank
asphalt 沥青路面 Asphalt Pavement
tunnel_segment 盾构管片 Tunnel Lining Segment
""")
register('ore', """
bauxite 铝土矿 Bauxite
mirabilite 芒硝 Mirabilite
apatite_ore 磷灰石矿石 Apatite Ore
cinnabar 朱砂 Cinnabar
limestone 石灰石 Limestone
perovskite 钙钛矿 Perovskite
titanomagnetite 钒钛磁铁矿 Vanadiferous Titanomagnetite
pyrolusite 软锰矿 Pyrolusite
realgar 雄黄 Realgar
argentite 辉银矿 Argentite
rare_earth_ore 稀土矿 Rare Earth Ore
""")
register('vehicle', """
tunnel_borer 盾构机 Tunnel Boring Machine
bulldozer 推土机 Bulldozer
excavator 挖掘机 Excavator
road_roller 压路机 Road Roller
""")
register('tool', """
prospector 石油勘探仪 Oil Prospector
pipette 定量移液器 Metering Pipette
assembler 多方块装配器 Multiblock Assembler
""")
register('armor', """
engineering_helmet 智能工程头盔 Smart Engineering Helmet
engineering_chestplate 复合材料动力胸甲 Powered Composite Chestplate
engineering_leggings 动力外骨骼护腿 Powered Exoskeleton Leggings
engineering_boots 磁力工程靴 Magnetic Work Boots
quantum_engineering_helmet 量子工程头盔 Quantum Engineering Helmet
quantum_engineering_chestplate 量子工程胸甲 Quantum Engineering Chestplate
quantum_engineering_leggings 量子工程护腿 Quantum Engineering Leggings
quantum_engineering_boots 量子工程靴 Quantum Engineering Boots
""")
register('catalyst', """
iron_catalyst 铁基催化剂 Iron Catalyst
copper_catalyst 铜基催化剂 Copper Catalyst
acid_catalyst 固体酸催化剂 Solid Acid Catalyst
oxide_catalyst 复合氧化物催化剂 Mixed Oxide Catalyst
advanced_zeolite_catalyst 分子筛催化剂 Zeolite Catalyst
advanced_metal_catalyst 负载型金属催化剂 Supported Metal Catalyst
advanced_polymer_catalyst 聚合催化剂 Polymerization Catalyst
""")
register('item', """
plant_ash 草木灰 Plant Ash
gallium_ingot 镓锭 Gallium Ingot
drive_conversion_kit 纯电动力改装套件 Electric Drive Conversion Kit
asphalt_mix 沥青混合料 Asphalt Mix
drilling_mud 加重钻井泥浆 Weighted Drilling Mud
gas_injector 注气筒 Gas Injection Cartridge
displacement_agent 化学驱油剂 Oil Displacement Agent
filter_mesh 复合滤网 Woven Filter Mesh
carbon_electrode 炭电极 Carbon Electrode
activated_carbon 活性炭 Activated Carbon
refractory_brick 耐火砖 Refractory Brick
steel_mold 钢制模具 Steel Mold
aluminium_ingot 铝锭 Aluminium Ingot
manganese_steel 锰钢锭 Manganese Steel Ingot
titanium_ingot 钛锭 Titanium Ingot
magnet 稀土永磁体 Rare Earth Magnet
sensor 镓基传感器 Gallium Sensor
seal 弹性密封件 Elastomer Seal
insulator 绝缘件 Electrical Insulator
visor 透明面罩 Clear Visor
composite_plate 纤维增强复合板 Fiber-Reinforced Panel
hydraulic_cylinder 液压缸 Hydraulic Cylinder
chassis 履带底盘 Crawler Chassis
diesel_engine 柴油发动机 Diesel Engine
drive_battery 动力电池组 Traction Battery
compound_fertilizer 复合肥 Compound Fertilizer
""")
register('fluid', """
crude_oil 原油 Crude Oil
diesel 柴油 Diesel
synthetic_diesel 合成柴油 Synthetic Diesel
biodiesel 生物柴油 Biodiesel
premium_fuel 高性能燃油 Premium Fuel
nitrogen 氮气 Nitrogen
ammonia 氨气 Ammonia
aqueous_ammonia 氨水 Aqueous Ammonia
nitric_acid 硝酸 Nitric Acid
potassium_hydroxide 氢氧化钾溶液 Potassium Hydroxide Solution
calcium_hydroxide 石灰乳 Milk of Lime
barium_hydroxide 氢氧化钡溶液 Barium Hydroxide Solution
carbon_dioxide 二氧化碳 Carbon Dioxide
liquid_air 液态空气 Liquid Air
lubricant 润滑油 Lubricating Oil
coal_tar 煤焦油 Coal Tar
heavy_oil 重油 Heavy Oil
vegetable_oil 植物油 Vegetable Oil
""")

register("item", """
char_dust 炭粉 Charcoal Powder
char_residue 浸取炭渣 Leached Char
potash 碳酸钾 Potassium Carbonate
quicklime 生石灰 Quicklime
chalk 沉淀碳酸钙 Precipitated Calcium Carbonate
potassium_sulfate 硫酸钾 Potassium Sulfate
potassium_chloride 氯化钾 Potassium Chloride
soda_ash 纯碱 Soda Ash
baking_soda 碳酸氢钠 Sodium Bicarbonate
calcium_chloride 氯化钙 Calcium Chloride
calcium_sulfite 亚硫酸钙 Calcium Sulfite
apatite_powder 磷灰石粉 Apatite Powder
fluorspar 萤石精矿 Fluorspar Concentrate
phosphate_rock 磷精矿 Phosphate Concentrate
superphosphate 过磷酸钙 Superphosphate
barite 重晶石精矿 Barite Concentrate
barite_powder 重晶石粉 Barite Powder
barium_carbonate 碳酸钡 Barium Carbonate
barium_oxide 氧化钡 Barium Oxide
barium_sulfate 沉淀硫酸钡 Precipitated Barium Sulfate
ammonium_sulfate 硫酸铵 Ammonium Sulfate
ammonium_phosphate 磷酸氢二铵 Diammonium Phosphate
ammonium_bicarbonate 碳酸氢铵 Ammonium Bicarbonate
urea 尿素 Urea
calcium_nitrate 硝酸钙 Calcium Nitrate
nitrogen_fertilizer 氮肥 Nitrogen Fertilizer
phosphate_fertilizer 磷肥 Phosphate Fertilizer
potash_fertilizer 钾肥 Potash Fertilizer
silica_gel 硅胶干燥剂 Silica Gel
aluminium_hydroxide 氢氧化铝 Aluminium Hydroxide
alumina 氧化铝 Alumina
red_mud 赤泥 Red Mud
alumina_charge 铝电解炉料 Alumina Charge
aluminium_plate 铝板 Aluminium Plate
aluminium_chloride 氯化铝 Aluminium Chloride
alum 明矾 Potassium Alum
iron_oxide 氧化铁 Iron(III) Oxide
""")
register("fluid", """
wood_vinegar 木醋液 Wood Vinegar
ash_slurry 草木灰浸出浆 Ash Suspension
potash_liquor 碳酸钾浸出液 Potash Liquor
potassium_brine 氯化钾溶液 Potassium Chloride Solution
soda_solution 碳酸钠溶液 Sodium Carbonate Solution
calcium_brine 氯化钙溶液 Calcium Chloride Solution
phosphate_slurry 磷矿浆 Phosphate Slurry
phosphoric_acid 磷酸 Phosphoric Acid
gypsum_slurry 石膏悬浊液 Gypsum Suspension
nitric_oxide 一氧化氮 Nitric Oxide
nitrogen_dioxide 二氧化氮 Nitrogen Dioxide
aluminate_slurry 铝土矿碱浸浆 Bauxite Leach Slurry
sodium_aluminate 铝酸钠溶液 Sodium Aluminate Solution
molten_flux 熔盐介质 Molten Flux
alum_liquor 硫酸铝溶液 Aluminium Sulfate Solution
carbon_monoxide 一氧化碳 Carbon Monoxide
acetic_acid 乙酸 Acetic Acid
""")

METALS = {
    'copper': ('铜', 'v.copper_ingot', 'v.raw_copper'),
    'iron': ('铁', 'v.iron_ingot', 'v.raw_iron'),
    'gold': ('金', 'v.gold_ingot', 'v.raw_gold'),
    'tin': ('锡', 'm.tin_ingot', 'm.raw_tin'),
    'lead': ('铅', 'm.lead_ingot', 'm.raw_lead'),
}

for ore, (zh, ingot, raw) in METALS.items():
    en = ore.title()
    register('item', f"""
fine_{ore}_ore 细磨{zh}矿 Finely Ground {en} Ore
{ore}_tailings 含{zh}尾矿 {en} Tailings
""")
    register("fluid", f"""
{ore}_leachate {zh}矿{"浆" if ore == "gold" else "浸出液"} {en} {"Slurry" if ore == "gold" else "Leachate"}
{ore}_mother_liquor {zh}矿{"洗选余液" if ore == "gold" else "母液"} {en} {"Washings" if ore == "gold" else "Mother Liquor"}
""")
register('item', """
gold_grains 金粒 Gold Grains
iron_hydroxide 氢氧化铁 Iron(III) Hydroxide
tin_oxide 二氧化锡 Tin Dioxide
lead_carbonate 碳酸铅 Lead Carbonate
spent_tailings 贫化尾渣 Depleted Gangue
pyrolusite_powder 二氧化锰精粉 Manganese Dioxide Concentrate
manganese_oxide 氧化亚锰 Manganese(II) Oxide
manganese_ingot 锰锭 Manganese Ingot
titanium_dioxide 二氧化钛 Titanium Dioxide
vanadium_oxide 五氧化二钒 Vanadium Pentoxide
vanadium_steel 钒钢锭 Vanadium Steel Ingot
rare_earth_concentrate 稀土精矿 Rare Earth Concentrate
rare_earth_oxide 混合稀土氧化物 Mixed Rare Earth Oxides
rare_earth_alloy 稀土合金 Rare Earth Alloy
silver_concentrate 银精矿 Silver Concentrate
conductive_paste 导电银浆 Conductive Silver Paste
optical_crystal 密封光学晶体 Sealed Optical Crystal
detector 密封探测元件 Sealed Detector
""")
register("fluid", """
rare_earth_solution 稀土盐溶液 Rare Earth Chloride Solution
rare_earth_slurry 稀土矿浆 Rare Earth Slurry
silver_slurry 辉银矿浆 Argentite Slurry
""")

register("item", """
calcium_granules 金属钙颗粒 Calcium Granules
manganese_cell 锰碱电芯 Alkaline Manganese Cell
carbon_support 载体炭块 Carbon Support
pitch 沥青结合料 Paving Binder
soap 脂肪酸钠皂 Sodium Soap
press_cake 油粕 Press Cake
starch 淀粉 Starch
glucose 葡萄糖 Glucose
cellulose 纤维素 Cellulose
synthetic_wax 合成蜡 Synthetic Wax
solid_lubricant 固体润滑块 Solid Lubricant
sulfur_cake 脱硫滤饼 Sulfur Filter Cake
polyethylene 聚乙烯树脂 Polyethylene
polypropylene 聚丙烯树脂 Polypropylene
polyester 聚酯树脂 Polyester Resin
rubber_compound 混炼橡胶 Rubber Compound
acrylic 透明丙烯酸树脂 Acrylic Resin
phenolic 酚醛树脂 Phenolic Resin
urea_resin 脲醛树脂 Urea Resin
elastomer 合成弹性体 Synthetic Elastomer
acetate_film 醋酸纤维薄膜 Cellulose Acetate Film
woven_fiber 高强纤维带 Reinforcement Tape
bearing 自润滑轴承 Self-Lubricating Bearing
lining 防腐内衬 Corrosion-Resistant Lining
""")
register("fluid", """
syngas 合成气 Synthesis Gas
methanol 甲醇 Methanol
formaldehyde 甲醛溶液 Formaldehyde Solution
methane 甲烷 Methane
ethylene 乙烯 Ethylene
propylene 丙烯 Propylene
ethane 乙烷 Ethane
propane 丙烷 Propane
acetaldehyde 乙醛 Acetaldehyde
ethanoate 乙酸乙酯 Ethyl Acetate
phenol 苯酚 Phenol
benzene 苯 Benzene
ethylbenzene 乙苯 Ethylbenzene
styrene 苯乙烯 Styrene
butadiene 丁二烯 Butadiene
acetone 丙酮 Acetone
isopropanol 异丙醇 Isopropanol
glycerol 甘油 Glycerol
fatty_acid 脂肪酸 Fatty Acids
glycerol_solution 粗甘油 Crude Glycerol
sugar_solution 糖液 Sugar Solution
ester_oil 合成酯油 Synthetic Ester Oil
coal_light_oil 轻焦油 Coal Light Oil
tar_oil 重焦油 Heavy Tar Oil
tar_pitch 煤沥青 Coal Tar Pitch
naphtha 石脑油 Naphtha
diesel_cut 柴油馏分 Gas Oil Fraction
vacuum_gas_oil 减压瓦斯油 Vacuum Gas Oil
lube_cut 润滑油馏分 Lubricant Distillate
residue 渣油 Vacuum Residue
refinery_gas 炼厂气 Refinery Gas
mixed_olefins 混合烯烃 Mixed Olefins
cracked_naphtha 裂解轻油 Cracked Naphtha
isobutene 异丁烯 Isobutene
fuel_additive 燃油添加剂 Fuel Additive
acrylate 甲基丙烯酸甲酯 Methyl Methacrylate
ethylene_glycol 乙二醇 Ethylene Glycol
acrylic_acid 甲基丙烯酸 Methacrylic Acid
""")

register("item", """
polystyrene 聚苯乙烯 Polystyrene
terephthalic_acid 对苯二甲酸 Terephthalic Acid
polybutadiene 顺丁橡胶 Polybutadiene Rubber
resin_prepreg 树脂预浸料 Resin Prepreg
resin_fabric 脲醛树脂层材 Urea Resin Layup
phenolic_sheet 酚醛层材 Phenolic Layup
""")
register("fluid", """
para_xylene 对二甲苯 p-Xylene
ethyl_chloride 氯乙烷 Chloroethane
industrial_solvent 工业溶剂 Industrial Solvent
""")
register("fluid", """
sulfur_suspension 回收硫悬浊液 Recovered Sulfur Suspension
""")

register("fluid", """
titanium_slurry 含钛细粒浆 Titanium Fines Slurry
""")

# Distinct mineral identities keep mixed ores out of generic doubling tags.
register("ore", """
spodumene 锂辉石矿 Spodumene Ore
sphalerite 闪锌矿 Sphalerite Ore
nickel_copper_sulfide 镍铜硫化矿 Nickel-Copper Sulfide Ore
""")

register("item", """
carbon_iron_charge 含碳铁料 Carbon-Bearing Iron Charge
carbon_dust_charge 含碳铁粉炉料 Carbon-Bearing Iron Powder Charge
carbon_crushed_charge 含碳碎铁矿炉料 Carbon-Bearing Crushed Iron Ore Charge
reduced_iron 还原铁 Reduced Iron
clean_steel_plate 洁净钢板 Pickled Steel Plate
vulcanized_blank 硫化胶坯 Vulcanized Rubber Blank
spinning_pitch 可纺沥青 Spinnable Pitch
pitch_fiber 沥青原丝 Pitch Precursor Fiber
copper_clad_board 覆铜基板 Copper-Clad Board
etched_board 蚀刻板 Etched Circuit Board
washed_fiber 洗净纸纤维 Washed Paper Fiber
wood_residue 木质残渣 Wood Pulp Residue
lead_positive_mix 铅正极预制料 Positive Lead Plate Precursor
dry_battery_pack 未注液电池组 Dry Battery Assembly
battery_separator 电池隔板 Battery Separator
dry_manganese_pack 未注液锰碱电芯组 Dry Alkaline Cell Assembly
lfp_precursor 磷酸铁锂前驱体 Lithium Iron Phosphate Precursor
lfp_cathode 磷酸铁锂正极 Lithium Iron Phosphate Cathode
nmc_precursor 三元混合前驱体 Nickel Manganese Cobalt Precursor
nmc_cathode 镍锰钴正极 Nickel Manganese Cobalt Cathode
lithium_cell_kit 锂电芯辅料包 Lithium Cell Assembly Kit
spodumene_concentrate 锂辉石精矿 Spodumene Concentrate
activated_spodumene 活化锂辉石 Activated Spodumene
aluminosilicate_slag 铝硅渣 Aluminosilicate Residue
lithium_carbonate 碳酸锂 Lithium Carbonate
hydrated_lithium_chloride 水合氯化锂 Hydrated Lithium Chloride
dry_lithium_charge 无水锂盐炉料 Anhydrous Lithium Salt Charge
sphalerite_concentrate 闪锌精矿 Sphalerite Concentrate
zinc_calcine 含锌焙砂 Zinc Calcine
hydrated_zinc_salt 水合锌盐 Hydrated Zinc Salt
dry_zinc_charge 无水锌盐炉料 Anhydrous Zinc Salt Charge
zinc_ingot 锌锭 Zinc Ingot
nickel_copper_concentrate 镍铜精矿 Nickel-Copper Concentrate
nickel_copper_calcine 镍铜焙砂 Nickel-Copper Calcine
pgm_filter_cake 含铂族滤饼 Platinum Group Filter Cake
nickel_ingot 镍锭 Nickel Ingot
cobalt_precipitate 含钴沉淀 Cobalt Precipitate
cobalt_oxide 钴氧化物原料 Cobalt Oxide Feed
pgm_residue 铂族残渣 Platinum Group Residue
iridium_charge 含铱炉料 Iridium-Bearing Charge
""")

register("catalyst", """
vanadium_catalyst 钒系催化剂 Vanadium Catalyst
""")

register("fluid", """
saline_wastewater 含盐废水 Saline Wastewater
sodium_sulfate_liquor 硫酸钠母液 Sodium Sulfate Mother Liquor
ferric_etchant 三氯化铁蚀刻液 Ferric Chloride Etchant
spent_etchant 废蚀刻液 Spent Etchant
ferrous_liquor 含亚铁离子废液 Ferrous Waste Liquor
paper_pulp 纸浆 Paper Pulp
lithium_leachate 含锂浸出液 Lithium Leachate
purified_lithium_liquor 净锂液 Purified Lithium Liquor
lithium_chloride_solution 氯化锂溶液 Lithium Chloride Solution
zinc_leachate 含锌浸出液 Zinc Leachate
purified_zinc_liquor 净锌液 Purified Zinc Liquor
nickel_copper_leachate 镍铜钴浸出液 Nickel-Copper-Cobalt Leachate
nickel_cobalt_liquor 镍钴液 Nickel-Cobalt Liquor
nickel_rich_liquor 镍富液 Nickel-Rich Liquor
cobalt_mother_liquor 含钴母液 Cobalt Mother Liquor
""")

import electronics
import mining
import dispatch
EXTENSIONS = [electronics, mining, dispatch]
for extension in EXTENSIONS:
    extension.materials(register)

# Limestone is a rock in its own right and mirabilite forms on freshwater beds.
for path, kind, zh, en in list(ENTRIES.values()):
    if kind == "ore" and path not in {"limestone", "mirabilite"}:
        register("ore", f"deepslate_{path} 深层{zh} Deepslate {en}")

if __name__ == "__main__":
    export()
