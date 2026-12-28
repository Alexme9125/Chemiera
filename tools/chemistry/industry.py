"""Production routes. Counts in the slot columns are game units, not molar coefficients."""
from model import add

add("biomass", """
plant_pyrolysis pyro 160 24 00 - v.wheat:4 - plant_ash:2,v.charcoal - | | 植物隔绝空气受热，产生炭。游戏把无机残留物简化为草木灰，可直接与骨粉配肥。
""")

add("nitrogen", """
ammonia_synthesis cat 240 240 23 iron_catalyst - nitrogen:400,m.hydrogen:1200 - ammonia:600,nitrogen:100,m.hydrogen:300 | N2 + 3H2 ⇌ 2NH3 | 加压有利于合成氨。铁催化剂加快达到平衡的过程。两个余气罐分别回收氮气和氢气。
""")

add("biomass", """
cane_pyrolysis pyro 160 24 00 - v.sugar_cane:5 - plant_ash:2,v.charcoal wood_vinegar:120 | | 甘蔗受热分出炭和木醋液，后者可精制成乙酸。无机残留物计为草木灰。
kelp_pyrolysis pyro 180 28 00 - v.dried_kelp:6 - plant_ash:3,char_dust wood_vinegar:80 | | 干海带的无机盐含量较高，热解残留物可供钾盐生产。
biomass_pyrolysis pyro 200 32 00 - m.plant_ball - plant_ash:3,v.charcoal wood_vinegar:250 | | 植物球中的有机成分炭化。收集冷凝液，剩余无机物计为草木灰。
wood_pyrolysis pyro 180 32 00 - v.oak_log - plant_ash,v.charcoal wood_vinegar:150,coal_tar:60 | | 木焦油按可分馏的焦油合并收集，木醋液单独回收。残留的矿物质计为草木灰。
charcoal_milling mill 80 16 00 - v.charcoal - char_dust - | | 粉碎木炭，便于压制电极或送入气化工序。
sugar_carbonization pyro 140 32 00 - v.sugar:6 - char_dust:2 v.water:180 | C12H22O11 → 12C + 11H2O | 蔗糖受热炭化。方程式只表示完全脱水的极限情形，实际还会形成多种有机物。
char_activation pyro 200 64 00 - char_residue:2 m.steam:400 activated_carbon carbon_monoxide:100,m.hydrogen:100 | C + H2O → CO + H2 | 水蒸气在高温下消耗部分炭，留下多孔骨架。活性炭可作催化剂载体。
carbon_gasification pyro 160 80 00 - char_dust carbon_dioxide:400 - carbon_monoxide:650 | C + CO2 ⇌ 2CO | 高温有利于吸热的正反应。将回收的二氧化碳转成合成气原料。
carbon_combustion pyro 80 16 00 - char_dust m.oxygen:200 - carbon_dioxide:200 | C + O2 → CO2 | 供氧充足时，炭完全氧化。收集的二氧化碳可用于制碱。
oxide_reduction pyro 160 80 00 - iron_oxide carbon_monoxide:300 v.iron_ingot:2 carbon_dioxide:300 | Fe2O3 + 3CO → 2Fe + 3CO2 | 一氧化碳夺取氧化铁中的氧。回收的二氧化碳可再用于炭气化。
pyroligneous_distillation still 140 96 00 - - wood_vinegar:500 - acetic_acid:120,v.water:320 | | 木醋液含水和多种有机酸。把减压分离得到的酸性馏分按乙酸计，少量杂质留在釜底。
""")

add("salts", """
ash_leaching mix 90 24 00 - plant_ash:2 v.water:500 - ash_slurry:500 | | 水浸出草木灰中的可溶钾盐，细炭和泥沙仍悬浮在浆液中。
ash_filtration filter 80 16 00 - - ash_slurry:500 char_residue potash_liquor:450 | | 滤渣可制活性炭。钾盐随滤液进入结晶工序。
potash_crystallization evap 120 32 00 - - potash_liquor:450 potash:2 v.water:350 | | 蒸去水分，得到以碳酸钾为主的钾盐。冷凝水可送回浸取。
limestone_calcination pyro 160 36 00 - limestone - quicklime carbon_dioxide:200 | CaCO3 → CaO + CO2↑ | 石灰石受热分解。生石灰可制石灰乳，二氧化碳可送去制碱。
lime_slaking mix 80 16 00 - quicklime v.water:500 - calcium_hydroxide:500 | CaO + H2O → Ca(OH)2 | 生石灰与水放热反应。氢氧化钙微溶，过量固体分散在水中形成石灰乳。
potash_causticization mix 120 32 00 - potash calcium_hydroxide:500 chalk potassium_hydroxide:400 | K2CO3 + Ca(OH)2 → 2KOH + CaCO3↓ | 碳酸钙沉淀促使苛化反应继续进行，搅拌溶解仓分出沉淀，保留氢氧化钾溶液。
potassium_chloride_solution mix 100 36 00 - potash m.hydrochloric_acid:300 - potassium_brine:400 | K2CO3 + 2HCl → 2KCl + H2O + CO2↑ | 酸与碳酸盐反应生成盐、水和二氧化碳。气体在仓内处理，保留氯化钾溶液。
potassium_chloride_crystals evap 120 32 00 - - potassium_brine:400 potassium_chloride:2 v.water:180 | | 蒸发浓缩，回收可用于钾肥的氯化钾晶体。
sulfate_of_potash cat 100 48 00 - - potassium_hydroxide:400,m.sulfuric_acid:200 potassium_sulfate v.water:200 | 2KOH + H2SO4 → K2SO4 + 2H2O | 完全中和后浓缩取盐。硫酸钾可配肥，也可提供制取明矾所需的钾离子。
soda_carbonation cat 120 56 00 - - m.sodium_hydroxide:400,carbon_dioxide:200 - soda_solution:400 | 2NaOH + CO2 → Na2CO3 + H2O | 碱过量时优先生成碳酸钠。继续通入二氧化碳，产物组成会改变。
bicarbonate_precipitation cat 120 56 01 - - soda_solution:400,carbon_dioxide:200 baking_soda:2 v.water:150 | Na2CO3 + CO2 + H2O → 2NaHCO3↓ | 浓碳酸钠溶液吸收二氧化碳。碳酸氢钠溶解度较低，冷却可析出晶体。
bicarbonate_decomposition pyro 100 32 00 - baking_soda:2 - soda_ash carbon_dioxide:150,v.water:80 | 2NaHCO3 → Na2CO3 + CO2↑ + H2O | 碳酸氢钠受热分解，可回收部分气体。碳酸钠受热更稳定。
soda_recovery evap 130 40 00 - - soda_solution:400 soda_ash v.water:300 | | 蒸发碳酸钠溶液并脱水，得到可用于配料的纯碱。
mirabilite_dehydration pyro 100 32 00 - mirabilite - m.sodium_sulfate_dust v.water:250 | Na2SO4·10H2O → Na2SO4 + 10H2O | 芒硝失去结晶水，得到无水硫酸钠。可送入机电纪元的制玻璃工序。
chalk_dissolution mix 80 24 00 - chalk m.hydrochloric_acid:200 - calcium_brine:300 | CaCO3 + 2HCl → CaCl2 + H2O + CO2↑ | 回收苛化沉淀中的钙。气体在仓内处理，氯化钙溶液可用于除杂。
brine_drying evap 120 48 00 - - calcium_brine:300 calcium_chloride v.water:160 | | 回收氯化钙，供复合干燥剂和熔盐配料使用。
carbonate_softening mix 80 24 00 - soda_ash calcium_brine:300 chalk m.sodium_chloride_solution:180 | CaCl2 + Na2CO3 → CaCO3↓ + 2NaCl | 让钙离子以碳酸钙析出。余下的氯化钠溶液能送入机电纪元电解机。
potash_recovery cat 100 48 00 - - potassium_hydroxide:400,carbon_dioxide:200 potash v.water:150 | 2KOH + CO2 → K2CO3 + H2O | 让剩余氢氧化钾溶液吸收少量二氧化碳，浓缩后取回碳酸钾。
""")

add("inorganic", """
apatite_milling mill 120 24 00 - apatite_ore - apatite_powder:3 - | | 细磨解离磷灰石与伴生矿物，细料才能送入选矿工序。
apatite_washing mix 100 32 00 - apatite_powder:3 v.water:600 fluorspar phosphate_slurry:600 | | 回收伴生萤石，用于首批熔盐。磷矿浆留给过滤机。
phosphate_filtration filter 80 24 00 - - phosphate_slurry:600 phosphate_rock:2 v.water:500 | | 固相富集的磷精矿可直接制磷肥，也可深加工为磷酸。
single_superphosphate mix 140 40 00 - phosphate_rock m.sulfuric_acid:200 superphosphate:2 gypsum_slurry:300 | Ca3(PO4)2 + 2H2SO4 → Ca(H2PO4)2 + 2CaSO4 | 用磷酸钙代表精矿中的含磷成分。控制酸量可得到更易溶的磷酸二氢钙，部分石膏单独回收。
phosphoric_acid cat 180 96 10 - phosphate_rock m.sulfuric_acid:300 - phosphoric_acid:250,gypsum_slurry:450 | Ca3(PO4)2 + 3H2SO4 → 2H3PO4 + 3CaSO4↓ | 与直接制过磷酸钙相比，用酸量提高，可分离出磷酸，再制磷铵。
gypsum_filtration filter 70 24 00 - - gypsum_slurry:150 m.gypsum_dust v.water:100 | | 回收细石膏，供预制构件和建筑泡沫生产。
calcium_desulfurization cat 100 64 00 - - calcium_hydroxide:500,m.sulfur_dioxide:200 calcium_sulfite v.water:250 | Ca(OH)2 + SO2 → CaSO3↓ + H2O | 石灰乳吸收少量二氧化硫，得到亚硫酸钙，可继续氧化。
sulfite_oxidation cat 120 64 00 - calcium_sulfite:2 m.oxygen:200,v.water:400 - gypsum_slurry:300 | 2CaSO3 + O2 → 2CaSO4 | 亚硫酸根中的硫从正四价升至正六价。生成的石膏随水送去过滤。
gypsum_exchange mix 100 32 00 - m.sodium_sulfate_dust calcium_brine:300 m.gypsum_dust m.sodium_chloride_solution:200 | Na2SO4 + CaCl2 → CaSO4↓ + 2NaCl | 在浓溶液中，微溶的硫酸钙可以析出。滤液仍可供电解。
barite_conversion cat 220 160 30 - barite_powder,soda_ash - barium_carbonate,m.sodium_sulfate_dust - | BaSO4 + Na2CO3 → BaCO3 + Na2SO4 | 以高温熔融转化和后续水洗为一批，分出碳酸钡和可溶的硫酸钠。
barium_calcination pyro 240 200 00 - barium_carbonate - barium_oxide carbon_dioxide:200 | BaCO3 → BaO + CO2↑ | 高温分解碳酸钡，分离气体。封闭槽内的氧化钡用于制碱。
barium_hydration mix 100 48 00 - barium_oxide v.water:500 - barium_hydroxide:500 | BaO + H2O → Ba(OH)2 | 碱性氧化物与水化合，制得可溶的氢氧化钡溶液。
barium_sulfate_precipitation mix 120 56 00 - m.sodium_sulfate_dust barium_hydroxide:500 barium_sulfate m.sodium_hydroxide:300 | Na2SO4 + Ba(OH)2 → BaSO4↓ + 2NaOH | 钡离子与硫酸根结合生成难溶沉淀。回收沉淀供钻井用，碱液回到铝土矿线。
barium_neutralization cat 90 48 00 - - barium_hydroxide:500,m.sulfuric_acid:200 barium_sulfate v.water:300 | Ba(OH)2 + H2SO4 → BaSO4↓ + 2H2O | 中和与沉淀同时发生，将过量氢氧化钡溶液以稳定的硫酸钡形式回收。
silicate_gelation cat 120 64 00 - - m.sodium_silicate_solution:500,m.hydrochloric_acid:200 silica_gel:2 m.sodium_chloride_solution:200 | Na2SiO3 + 2HCl → H2SiO3↓ + 2NaCl | 酸化硅酸钠，以硅酸简式表示水合凝胶。干燥所得多孔材料可作催化剂载体。
soda_glass pyro 160 96 00 - v.sand:3 soda_solution:400 v.glass:5 carbon_dioxide:200 | Na2CO3 + SiO2 → Na2SiO3 + CO2↑ | 式中只列纯碱与二氧化硅的反应。过量石英和其他组分形成玻璃。
""")

add("nitrogen", """
air_liquefaction cold 160 96 00 - - m.air:1000 - liquid_air:850 | | 冷却压缩空气，将可凝结的主要组分转为液态，再送去分馏。
air_separation still 140 96 00 - - liquid_air:850 - nitrogen:600,m.oxygen:160 | | 利用氮和氧沸点不同进行低温分馏。少量其他气体省略。
ammonia_absorption cat 80 32 00 - - ammonia:200,v.water:400 - aqueous_ammonia:500 | NH3 + H2O ⇌ NH4⁺ + OH⁻ | 氨溶于水后只有一部分与水反应生成铵根和氢氧根。氨水用于吸收酸性组分。
ammonia_oxidation cat 200 192 30 oxide_catalyst - ammonia:400,m.oxygen:500 - nitric_oxide:400,v.water:300 | 4NH3 + 5O2 → 4NO + 6H2O | 催化氧化使氮由负三价升至正二价。将冷凝水分离，气体留在密闭管路。
nitric_oxide_oxidation cat 80 48 00 - - nitric_oxide:400,m.oxygen:200 - nitrogen_dioxide:400 | 2NO + O2 → 2NO2 | 一氧化氮继续被氧化。分步吸收时可将返气接回这里。
nitrogen_absorption cat 140 80 01 - - nitrogen_dioxide:300,v.water:300 - nitric_acid:200,nitric_oxide:100 | 3NO2 + H2O → 2HNO3 + NO | 氮同时升价与降价。剩余的一氧化氮能氧化后再吸收。
oxygen_absorption cat 120 112 02 - - nitrogen_dioxide:400,v.water:300,m.oxygen:100 - nitric_acid:400 | 4NO2 + O2 + 2H2O → 4HNO3 | 三路进料完成氧化吸收。增加供氧可省下单独的返气回路。
ammonium_sulfate cat 100 64 00 - - ammonia:400,m.sulfuric_acid:200 ammonium_sulfate:2 - | 2NH3 + H2SO4 → (NH4)2SO4 | 氨接受质子生成铵盐，结晶制取氮肥原料。
diammonium_phosphate cat 100 64 00 - - ammonia:400,phosphoric_acid:250 ammonium_phosphate:2 - | 2NH3 + H3PO4 → (NH4)2HPO4 | 每摩尔磷酸接受两摩尔氨，得到同时含氮和磷的肥料。
ammonium_bicarbonate cat 120 48 00 - - aqueous_ammonia:500,carbon_dioxide:200 ammonium_bicarbonate v.water:150 | NH3 + CO2 + H2O → NH4HCO3 | 氨水吸收二氧化碳，低温结晶得到碳酸氢铵。
urea_synthesis cat 200 192 23 - - ammonia:400,carbon_dioxide:200 urea:3 v.water:100 | 2NH3 + CO2 ⇌ CO(NH2)2 + H2O | 加压合成并脱水，总式略去氨基甲酸铵中间体。尿素可制氮肥和树脂。
calcium_nitrate mix 100 48 00 - quicklime nitric_acid:200 calcium_nitrate:2 v.water:100 | CaO + 2HNO3 → Ca(NO3)2 + H2O | 碱性氧化物与酸反应。经浓缩取得可用于补钙的氮肥。
ammonia_stripping still 140 96 00 - - aqueous_ammonia:500 - ammonia:160,v.water:300 | | 减压使氨从溶液逸出，送回氨气总管。每次回收都有损失。
""")

add("aluminium", """
flux_preparation pyro 180 128 00 - fluorspar m.brine:500 - molten_flux:500,v.water:350 | | 先浓缩盐水，再配制助熔介质。游戏将盐浴制备合并处理，不把混合物写作单一化合物。
bauxite_leaching mix 180 96 00 - bauxite m.sodium_hydroxide:500 red_mud aluminate_slurry:600 | Al2O3 + 2NaOH + 3H2O → 2Na[Al(OH)4] | 以氧化铝表示矿中含铝组分。热碱溶出铝，含铁残渣分离为赤泥。
gallium_separation filter 140 80 00 - - aluminate_slurry:600 gallium_ingot:1:1250 sodium_aluminate:500 | | 每批铝土矿仅在此判定一次伴生镓。把痕量镓的富集、分离和还原合并为一次副产回收。
aluminate_precipitation cold 160 96 00 - - sodium_aluminate:500 aluminium_hydroxide:2 m.sodium_hydroxide:300 | Na[Al(OH)4] ⇌ Al(OH)3↓ + NaOH | 冷却并分出氢氧化铝晶体。回收一部分氢氧化钠，仍需补充碱液。
alumina_calcination pyro 160 96 00 - aluminium_hydroxide:2 - alumina v.water:200 | 2Al(OH)3 → Al2O3 + 3H2O | 加热脱水生成氧化铝，可与炭料预混后送入熔融电解池。
aluminium_electrolysis melt 260 256 00 - alumina_charge molten_flux:500 aluminium_ingot:4 carbon_dioxide:450,molten_flux:400 | 2Al2O3 + 3C → 4Al + 3CO2↑ | 炭阳极在电解时消耗。炉料已经包含补充炭，熔盐作为介质部分回收。
aluminium_chloride mix 120 64 00 - aluminium_hydroxide m.hydrochloric_acid:300 aluminium_chloride v.water:200 | Al(OH)3 + 3HCl → AlCl3 + 3H2O | 两性氢氧化物也能溶于酸。浓缩物按氯化铝计，供催化剂制备。
aluminium_sulfate mix 140 72 00 - aluminium_hydroxide:2 m.sulfuric_acid:300 - alum_liquor:500 | 2Al(OH)3 + 3H2SO4 → Al2(SO4)3 + 6H2O | 硫酸铝溶液可配制明矾，或用氨水回收铝。
alum_crystals cold 100 56 00 - potassium_sulfate alum_liquor:500 alum:2 - | Al2(SO4)3 + K2SO4 + 24H2O → 2KAl(SO4)2·12H2O | 含钾盐与铝盐的溶液冷却后析出复盐晶体，结晶水来自溶液。
aluminium_recovery cat 110 64 00 - - alum_liquor:500,aqueous_ammonia:1500 aluminium_hydroxide:2,ammonium_sulfate:2 - | Al2(SO4)3 + 6NH3 + 6H2O → 2Al(OH)3↓ + 3(NH4)2SO4 | 氨水足以沉淀氢氧化铝，过量氨水不能像强碱那样重新溶解沉淀。
red_mud_washing mix 100 48 00 - red_mud:4 v.water:500 iron_oxide v.water:200 | | 赤泥经洗涤和分选得到富铁部分。此步只回收伴生铁，不会再次判定伴生镓。
aluminium_redissolution mix 100 80 00 - aluminium_hydroxide:2 m.sodium_hydroxide:500 - sodium_aluminate:500 | Al(OH)3 + NaOH → Na[Al(OH)4] | 加入强碱可使氢氧化铝重新溶解。回收液中已不含镓，不能再次提取镓。
chloride_hydrolysis cat 100 64 00 - aluminium_chloride m.sodium_hydroxide:300 aluminium_hydroxide m.sodium_chloride_solution:200 | AlCl3 + 3NaOH → Al(OH)3↓ + 3NaCl | 氢氧化钠适量时铝盐沉淀，过量则会重新溶解。分离盐水后送回电解。
""")

from catalogue import METALS

# The two mill inputs represent equal quantities. No product, purified ore,
# reversible powder, block, or tag is admitted at this boundary.
for metal, (zh, ingot, raw) in METALS.items():
    add("mineral", f"""
{metal}_fine_milling mill 180 28 00 - {raw} - fine_{metal}_ore - | | 每份粗{zh}单独细磨。浸取或洗选回收四份主产物，余液和尾矿还各含一份。
{metal}_crushed_milling mill 120 24 00 - m.crushed_{metal}:2 - fine_{metal}_ore - | | 两份普通粉碎{zh}矿石等价于一份粗{zh}。纯净矿、成品金属和金属粉不再增产。
""")

add("mineral", """
copper_leaching mix 180 96 00 - fine_copper_ore m.sulfuric_acid:600 copper_tailings copper_leachate:1000 | CuO + H2SO4 → CuSO4 + H2O | 用氧化铜代表可溶铜矿物。浸出液含五份铜，另有一份留在难浸尾矿中。
copper_refining cat 200 176 22 copper_catalyst - copper_leachate:1000,m.hydrogen:800 v.copper_ingot:4 copper_mother_liquor:200,m.sulfuric_acid:300 | CuSO4 + H2 → Cu + H2SO4 | 加压氢还原析出四份铜，成锭并回收稀酸。母液保留剩余的铜。
copper_liquor_recovery cat 120 112 11 iron_catalyst - copper_mother_liquor:200,m.hydrogen:200 v.copper_ingot m.sulfuric_acid:80 | | 稀母液单独精炼至回收终点，补得第五锭，分离的酸液可返回浸取。
copper_tail_recovery cat 160 176 20 advanced_metal_catalyst copper_tailings m.hydrogen:250 v.copper_ingot,spent_tailings v.water:100 | CuO + H2 → Cu + H2O | 高温还原残余氧化铜，补得第六锭。尾渣只供建材。
iron_leaching mix 180 88 00 - fine_iron_ore m.hydrochloric_acid:600 iron_tailings iron_leachate:1000 | Fe2O3 + 6HCl → 2FeCl3 + 3H2O | 以赤铁矿为例，铁以三价离子进入浸出液。硅质尾矿单独处理。
iron_refining cat 140 96 00 - - iron_leachate:1000,m.sodium_hydroxide:600 iron_hydroxide:4 iron_mother_liquor:200,m.sodium_chloride_solution:300 | FeCl3 + 3NaOH → Fe(OH)3↓ + 3NaCl | 分批加碱沉淀四份铁。母液仍含铁离子，分出的盐水可电解。
iron_liquor_recovery cat 100 96 00 - - iron_mother_liquor:200,aqueous_ammonia:300 iron_hydroxide v.water:100 | FeCl3 + 3NH3 + 3H2O → Fe(OH)3↓ + 3NH4Cl | 氨水沉淀余下的铁。铵盐留在处理过的废液中，只回收少量冷凝水。
iron_reduction pyro 120 96 00 - iron_hydroxide m.hydrogen:150 v.iron_ingot v.water:100 | 2Fe(OH)3 + 3H2 → 2Fe + 6H2O | 先脱水再用氢还原，冷凝水返回电解机。这是两步的总反应。
iron_tail_recovery cat 160 176 20 advanced_metal_catalyst iron_tailings m.hydrogen:250 v.iron_ingot,spent_tailings v.water:100 | Fe2O3 + 3H2 → 2Fe + 3H2O | 尾矿还原回收最后一份铁，同时分离出贫化尾渣。
gold_leaching mix 180 96 00 - fine_gold_ore v.water:1000 gold_tailings gold_leachate:1000 | | 金以微细颗粒分散在矿浆中。重选先分出易富集部分，难选矿物留在尾矿中。
gold_refining filter 180 96 00 - - gold_leachate:1000 gold_grains:4 gold_mother_liquor:600 | | 细筛截留较粗的金粒，细小金粒仍留在洗选余液中。
gold_liquor_recovery mix 120 64 00 - alum gold_mother_liquor:600 gold_grains v.water:400 | | 明矾水解形成胶体，使细小颗粒聚集。沉降后收回余液中的金。
gold_smelting pyro 140 96 00 - gold_grains - v.gold_ingot - | | 熔化金粒并浇铸成锭，金的化合价保持不变。
gold_tail_recovery cat 200 160 10 - gold_tailings,activated_carbon,alum calcium_brine:300 v.gold_ingot,spent_tailings v.water:100 | | 联合重选、絮凝和熔炼回收夹杂的细金。高密度液相和吸附剂用于分离杂质。
tin_leaching mix 180 112 00 - fine_tin_ore m.sodium_hydroxide:600 tin_tailings tin_leachate:1000 | SnO2 + 2NaOH → Na2SnO3 + H2O | 锡石经热碱处理进入锡酸盐液，方程式用无水盐简式表示。
tin_refining cat 170 112 10 - - tin_leachate:1000,m.hydrochloric_acid:400 tin_oxide:4 tin_mother_liquor:200,m.sodium_chloride_solution:250 | Na2SnO3 + 2HCl → SnO2↓ + 2NaCl + H2O | 酸化后沉淀水合氧化锡，再脱水。一次分出四份氧化物。
tin_liquor_recovery cat 120 112 10 - - tin_mother_liquor:200,carbon_dioxide:200 tin_oxide soda_solution:60 | Na2SnO3 + CO2 → SnO2↓ + Na2CO3 | 利用二氧化碳降低余液碱度，回收水合沉淀，按干氧化物计量。
tin_reduction pyro 140 128 00 - tin_oxide carbon_monoxide:200 m.tin_ingot carbon_dioxide:200 | SnO2 + 2CO → Sn + 2CO2 | 高温用一氧化碳还原二氧化锡。二氧化碳可返回气化炉。
tin_tail_recovery cat 180 176 30 advanced_metal_catalyst tin_tailings,char_dust - m.tin_ingot,spent_tailings carbon_monoxide:140 | SnO2 + 2C → Sn + 2CO↑ | 炭在高温下还原难浸锡石，收回最后一锭锡和少量气体。
lead_leaching mix 180 96 00 - fine_lead_ore nitric_acid:500 lead_tailings lead_leachate:1000 | PbO + 2HNO3 → Pb(NO3)2 + H2O | 以氧化铅代表预处理后的含铅成分。酸溶物和未反应的尾矿分流。
lead_refining mix 160 80 00 - soda_ash:2 lead_leachate:1000 lead_carbonate:4 lead_mother_liquor:200 | Pb(NO3)2 + Na2CO3 → PbCO3↓ + 2NaNO3 | 碳酸根使铅离子沉淀。分离四份沉淀，母液继续精炼。
lead_liquor_recovery mix 100 64 00 - potash lead_mother_liquor:200 lead_carbonate v.water:50 | Pb(NO3)2 + K2CO3 → PbCO3↓ + 2KNO3 | 用钾盐沉淀残余的铅。含杂质的盐液由设备内部处理，只收冷凝水。
lead_reduction pyro 140 96 00 - lead_carbonate m.hydrogen:150 m.lead_ingot carbon_dioxide:100,v.water:80 | PbCO3 + H2 → Pb + CO2 + H2O | 碳酸铅先受热分解，氧化物再被氢还原。式中合并这两步。
lead_tail_recovery cat 160 176 20 advanced_metal_catalyst lead_tailings carbon_monoxide:200 m.lead_ingot,spent_tailings carbon_dioxide:150 | PbO + CO → Pb + CO2 | 还原尾矿中残留的氧化铅，剩余贫化尾渣可用于制作建筑材料。
copper_culture_leaching cat 120 80 00 - fine_copper_ore m.sulfuric_acid:400,e.culture_medium:100 copper_tailings copper_leachate:1000 | | 环保纪元的培养液辅助浸取，节省三分之一硫酸。铜总量和后续回收路线不变。
iron_gas_reduction cat 90 80 20 - iron_hydroxide e.water_gas:150 v.iron_ingot carbon_dioxide:60,v.water:60 | | 环保纪元的水煤气同时提供一氧化碳和氢。减少单独制氢的耗电，铁产量不变。
""")

add("specialty", """
manganese_grinding mill 120 32 00 - pyrolusite - pyrolusite_powder:3 - | | 软锰矿细磨成富二氧化锰精粉，一部分制电芯，另一部分用于锰冶金。
manganese_roasting pyro 150 112 00 - pyrolusite_powder:2 carbon_monoxide:200 manganese_oxide:2 carbon_dioxide:200 | MnO2 + CO → MnO + CO2 | 高价锰逐步还原到二价，总式略去中间氧化物。
manganese_electrolysis melt 190 192 00 - manganese_oxide:2 molten_flux:300 manganese_ingot:2 m.oxygen:100,molten_flux:200 | 2MnO → 2Mn + O2↑ | 以惰性电极模型表示熔盐中氧化物的电解。阴极析出金属，补充损失的熔盐。
manganese_steel cat 160 128 30 - v.iron_ingot:4,manganese_ingot,char_dust - manganese_steel:4 - | | 铁、锰和少量炭熔炼成耐磨钢。合金中各组分比例可以变化。
perovskite_leaching mix 180 96 00 - perovskite m.hydrochloric_acid:400 titanium_dioxide:2 calcium_brine:300 | CaTiO3 + 2HCl → TiO2 + CaCl2 + H2O | 将含钛矿物酸处理、水解和脱水合并，钙进入滤液，固体按二氧化钛计。
calcium_electrolysis melt 160 224 00 - calcium_chloride molten_flux:250 calcium_granules m.chlorine:120,molten_flux:180 | CaCl2 → Ca + Cl2↑ | 干燥氯化钙在熔盐中电解，水溶液电解不能直接制得金属钙。
titanium_reduction cat 200 200 30 - titanium_dioxide,calcium_granules:2 - titanium_ingot,quicklime:2 - | TiO2 + 2Ca → Ti + 2CaO | 利用钙对氧的强亲和力还原氧化钛。副产氧化钙可用来制石灰乳。
magnetite_roasting pyro 200 160 00 - titanomagnetite m.oxygen:400 iron_oxide:2,vanadium_oxide,titanium_dioxide:2 - | 4Fe3O4 + O2 → 6Fe2O3 | 式中只列磁铁矿氧化。焙烧与后续分选合并，另行回收伴生钛和钒。
vanadium_alloy cat 180 200 30 - manganese_steel:5,vanadium_oxide,aluminium_ingot:2 - vanadium_steel:5,alumina - | 3V2O5 + 10Al → 6V + 5Al2O3 | 还原得到的钒加入钢液中，氧化铝从渣中回收。钒钢可替代普通耐磨部件。
rare_earth_crushing mill 140 32 00 - rare_earth_ore - rare_earth_concentrate:2 - | | 解离稀土矿，细料既可用于选矿，又可用于催化剂载体改性。
rare_earth_leaching mix 160 112 00 - rare_earth_concentrate:2 m.hydrochloric_acid:600 - rare_earth_slurry:650 | Nd2O3 + 6HCl → 2NdCl3 + 3H2O | 以钕的氧化物代表三价稀土组分，难溶的伴生物留在矿浆中。
rare_earth_filtration filter 100 48 00 - - rare_earth_slurry:650 barite rare_earth_solution:500 | | 分出难溶的重晶石精矿，给钡盐和钻井泥浆提供另一条稳定来源。
rare_earth_oxide cat 180 128 20 - - rare_earth_solution:500,aqueous_ammonia:1000 rare_earth_oxide:2 v.water:300 | 2NdCl3 + 6NH3 + 3H2O → Nd2O3 + 6NH4Cl | 先沉淀氢氧化物再煅烧，示例以钕计。铵盐在仓内分离，只回收冷凝水。
rare_earth_alloy melt 220 240 00 - rare_earth_oxide:2 molten_flux:300 rare_earth_alloy:2 m.oxygen:150,molten_flux:190 | 2Nd2O3 → 4Nd + 3O2↑ | 以钕和惰性阳极为例，多种稀土组分共同还原，产出混合稀土合金。
argentite_concentration mix 100 64 00 - argentite v.water:500 barite silver_slurry:500 | | 重选分离伴生的重晶石精矿，含银硫化物随矿浆进入过滤机。
silver_filtration filter 100 40 00 - - silver_slurry:500 silver_concentrate:2 v.water:420 | | 固体银精矿送往焙烧，循环水可回到上游选矿。
silver_roasting pyro 160 128 00 - silver_concentrate m.oxygen:200 m.silver_ingot:2 m.sulfur_dioxide:100 | Ag2S + O2 → 2Ag + SO2↑ | 硫化银氧化焙烧得到银。分离的二氧化硫送往机电纪元制酸线。
silver_paste mix 90 48 00 - m.silver_dust glycerol:60 conductive_paste:4 - | | 甘油作分散介质，形成导电银浆，供传感器与电池组使用。
zeolite_regeneration pyro 160 128 00 - spent_advanced_zeolite_catalyst m.oxygen:150 advanced_zeolite_catalyst carbon_dioxide:100 | | 氧化清除分子筛表面积炭，恢复孔道。再生催化剂由物品管送回反应池。
metal_regeneration pyro 200 128 00 - spent_advanced_metal_catalyst m.hydrogen:200 advanced_metal_catalyst v.water:80 | | 将失活金属表面的氧化层还原。再生步骤不消耗同种活性催化剂。
polymer_regeneration mix 160 112 00 - spent_advanced_polymer_catalyst ethanoate:125 advanced_polymer_catalyst - | | 用溶剂洗去催化剂孔隙内的聚合残留物。废液随内部清洗处理，载体完整保留。
""")

add("coal", """
coal_pyrolysis pyro 280 88 00 - v.coal:2 - m.coke:2 coal_tar:600,syngas:300 | | 煤隔绝空气受热得到焦炭、煤焦油和煤气。煤气经炉内净化后并入合成气。
tar_distillation still 160 96 00 - - coal_tar:600 - coal_light_oil:240,tar_oil:180,tar_pitch:160 | | 按馏程分出轻油、重油和煤沥青，分别供有机合成、润滑材料和道路施工。
light_oil_fractionation still 140 96 00 - - coal_light_oil:240 - benzene:80,phenol:60,cracked_naphtha:80 | | 把轻油的萃取和精馏合并。分别回收芳烃、酚类和可裂解轻油。
tar_oil_fractionation still 150 112 00 - - tar_oil:180 - lube_cut:80,tar_pitch:60,phenol:20 | | 重油精制后得到基础油馏分，回收残余酚类和黏结料。
creosote_refining still 180 128 00 - - m.creosote:500 - phenol:140,tar_oil:180,tar_pitch:120 | | 接入机电纪元焦炭窑的杂酚油。把混合物分为酚类、重油和铺路用残余物。
coal_water_gas pyro 180 128 00 - m.coal_dust m.steam:600 - syngas:900 | C + H2O ⇌ CO + H2 | 高温下水蒸气与炭反应生成一氧化碳和氢。这里以等体积混合气计量。
syngas_blending cat 70 48 00 - - carbon_monoxide:200,m.hydrogen:200 - syngas:400 | | 把两股纯气配成等体积的合成气，便于连续供给甲醇和合成燃料工序。
shift_conversion cat 110 80 10 iron_catalyst - carbon_monoxide:200,m.steam:200 - carbon_dioxide:200,m.hydrogen:180 | CO + H2O ⇌ CO2 + H2 | 水煤气变换可增加氢气供应。气体分离有损耗，二氧化碳可接制碱线。
methanol_synthesis cat 180 128 22 copper_catalyst - syngas:400,m.hydrogen:200 - methanol:180 | CO + 2H2 ⇌ CH3OH | 等体积合成气中氢气不足，需要额外补氢。甲醇是树脂和燃料的共同原料。
synthetic_diesel cat 240 176 22 iron_catalyst - syngas:800,m.hydrogen:450 synthetic_wax:1:1500 synthetic_diesel:600,v.water:250 | 16CO + 33H2 → C16H34 + 16H2O | 用十六烷代表合成柴油中的长链烷烃。少量长链组分分离为合成蜡。
wax_cracking cat 140 128 32 advanced_zeolite_catalyst synthetic_wax m.hydrogen:100 - synthetic_diesel:180 | C32H66 + H2 → 2C16H34 | 以单一长链烷烃示意加氢裂化。长链蜡转成可供车辆使用的较短碳链。
methanation cat 180 160 22 iron_catalyst - carbon_dioxide:200,m.hydrogen:800 - methane:180,v.water:300 | CO2 + 4H2 ⇌ CH4 + 2H2O | 氢气充足时可将二氧化碳转为甲烷，供调节合成气组成。
methane_reforming cat 180 176 31 oxide_catalyst - methane:180,m.steam:200 - syngas:320,m.hydrogen:300 | CH4 + H2O ⇌ CO + 3H2 | 高温重整产生富氢气体。等体积部分并入合成气，其余氢气单独收集。
methane_pyrolysis pyro 180 192 00 - - methane:400 char_dust m.hydrogen:700 | CH4 → C + 2H2 | 缺氧加热使甲烷分解。固体炭可用于制造电极。
methanol_oxidation cat 120 112 20 oxide_catalyst - methanol:200,m.oxygen:100 - formaldehyde:200,v.water:80 | 2CH3OH + O2 → 2HCHO + 2H2O | 控制氧化程度，将醇转成醛。含水的甲醛溶液供缩聚。
olefin_synthesis cat 180 144 21 advanced_zeolite_catalyst - methanol:400 - mixed_olefins:250,v.water:160 | 2CH3OH → C2H4 + 2H2O | 甲醇在分子筛上转化为多种低碳烯烃，方程式只列生成乙烯的支路。
ecological_syngas cat 120 112 21 iron_catalyst - e.water_gas:800,m.hydrogen:400 - synthetic_diesel:620,v.water:250 | | 直接用环保纪元水煤气代替自配合成气。省去气化和配气步骤，利用原有燃气管网。
natural_gas_feed still 100 80 00 - - e.natural_gas:1000 - methane:800,ethane:100,propane:50 | | 低温分离环保纪元天然气，主产甲烷，回收少量乙烷和丙烷供有机合成。
""")

add("oils", """
oil_berry_press mix 100 48 00 - m.oil_berry:3 v.water:100 press_cake:2 vegetable_oil:500 | | 油浆果经破碎和水相分离得到植物油。剩下的油粕可配肥。
seed_oil_press mix 130 56 00 - v.pumpkin_seeds:8 v.water:100 press_cake vegetable_oil:300 | | 南瓜种子也能供应植物油，便于没有油浆果的农场开工。
sunflower_oil mix 130 56 00 - v.sunflower:4 v.water:100 press_cake vegetable_oil:300 | | 按向日葵花盘中的种子计油，油粕仍可返田。
starch_milling mill 90 24 00 - v.potato:4 - starch:2 - | | 马铃薯细磨后筛取淀粉，供糖化和乙醇生产。
cellulose_separation mix 140 64 00 - m.bio_chaff m.sodium_hydroxide:120 cellulose:2 m.biomass:300 | | 碱液帮助分离植物纤维。纤维素可糖化或制膜，液相并入生物质发酵线。
starch_hydrolysis mix 140 56 00 - starch m.hydrochloric_acid:60 - sugar_solution:400 | [C6H10O5]n + n H2O → n C6H12O6 | 在含水酸液中水解淀粉，得到以葡萄糖为主的糖液。
cellulose_hydrolysis mix 180 72 00 - cellulose m.sulfuric_acid:80 - sugar_solution:420 | [C6H10O5]n + n H2O → n C6H12O6 | 纤维素与淀粉的连接方式不同。纤维素水解较难，耗时较长。
glucose_crystals evap 100 40 00 - - sugar_solution:400 glucose:2 v.water:200 | | 浓缩糖液取得葡萄糖，保留冷凝水。
ethanol_fermentation cat 160 48 00 - glucose:2 v.water:200 - m.ethanol:240,carbon_dioxide:200 | C6H12O6 → 2C2H5OH + 2CO2↑ | 以酒精发酵总式表示糖的转化。乙醇可发电，也可用于制酯或烯烃。
culture_ethanol cat 120 40 00 - glucose:2 e.culture_medium:80,v.water:200 - m.ethanol:300,carbon_dioxide:240 | | 环保纪元培养液提高每批可回收的乙醇量，缩短发酵时间。
oil_hydrolysis cat 160 96 22 - - vegetable_oil:300,v.water:200 - fatty_acid:240,glycerol_solution:150 | C57H104O6 + 3H2O ⇌ 3C18H34O2 + C3H8O3 | 用三油酸甘油酯代表植物油。酯键水解生成脂肪酸与甘油，分为两相收集。
saponification cat 120 80 10 - - vegetable_oil:300,m.sodium_hydroxide:200 soap:4 glycerol_solution:150 | C57H104O6 + 3NaOH → 3C18H33O2Na + C3H8O3 | 植物油在碱性溶液中水解。脂肪酸钠可配制驱油剂，甘油分流回收。
soap_recovery cat 80 48 00 - - fatty_acid:200,m.sodium_hydroxide:120 soap:3 v.water:60 | C18H34O2 + NaOH → C18H33O2Na + H2O | 脂肪酸中和也能制皂。这里没有甘油骨架，因而不副产甘油。
biodiesel_ethanol cat 160 96 11 - - vegetable_oil:300,m.ethanol:150,potassium_hydroxide:20 - biodiesel:360,glycerol_solution:150 | C57H104O6 + 3C2H5OH ⇌ 3C20H38O2 + C3H8O3 | 乙醇与植物油发生酯交换，产物以油酸乙酯为例，另补少量氢氧化钾溶液维持碱性催化条件。
biodiesel_methanol cat 120 96 11 - - vegetable_oil:300,methanol:100,m.sodium_hydroxide:20 - biodiesel:330,glycerol_solution:150 | C57H104O6 + 3CH3OH ⇌ 3C19H36O2 + C3H8O3 | 甲醇代替乙醇，生成的甲酯与乙酯按同一种生物柴油储运。
glycerol_distillation still 100 80 00 - - glycerol_solution:150 - glycerol:80,v.water:50 | | 减压精制甘油，回收少量水。甘油可作银浆分散剂或酯类原料。
ester_lubricant cat 140 112 11 acid_catalyst - fatty_acid:240,glycerol:80 - ester_oil:260,v.water:80 | 3C18H34O2 + C3H8O3 ⇌ C57H104O6 + 3H2O | 甘油含三个羟基，可与脂肪酸形成三酯。分水后精制为润滑基础油。
bio_lubricant cat 80 56 00 - activated_carbon ester_oil:240 - lubricant:220 | | 通过多孔材料脱色净化酯油，制得不依赖石油的润滑油。
oil_cake_recovery mix 80 32 00 - press_cake:2 v.water:400 m.fertilizer:2 m.biomass:250 | | 回收油粕中的有机质，固体制肥，液相送往发酵机。
grease_block mix 80 48 00 - soap lubricant:200 solid_lubricant:4 - | | 皂基稠化剂使润滑油附着在零件表面，便于装配轴承和液压缸。
""")

add("petroleum", """
gas_cartridge mix 140 112 00 - m.steel_casing nitrogen:1000 gas_injector - | | 把分离到的氮气装入耐压注气筒，用于油田减产后的增产作业。
crude_distillation tower 240 192 00 - - crude_oil:3000 - naphtha:750,diesel_cut:1200,heavy_oil:950 | | 原油按馏程分为石脑油、柴油馏分和重油。初馏塔必须先装好塔体与冷凝器。
vacuum_distillation still 180 144 00 - - heavy_oil:950 - vacuum_gas_oil:450,lube_cut:250,residue:220 | | 降低压力使重组分在较低温度下分离，减少热裂解。渣油可配制铺路材料。
diesel_hydrotreatment cat 180 160 22 advanced_metal_catalyst - diesel_cut:600,m.hydrogen:100 sulfur_cake diesel:560 | C16H32 + H2 → C16H34 | 用烯烃加氢表示精制中的饱和反应。含硫杂质经配套净化后收作滤饼。
sulfur_recycling filter 90 32 00 - - sulfur_suspension:300 m.sulfur_dust v.water:200 | | 分离脱硫净化的回收硫，滤液返回洗涤工序。
sulfur_wash mix 80 32 00 - sulfur_cake:2 v.water:350 - sulfur_suspension:300 | | 将多批脱硫滤饼分散在洗涤液中，收集后统一过滤。
gas_oil_cracking cat 180 176 32 advanced_zeolite_catalyst - vacuum_gas_oil:450,m.hydrogen:100 - diesel:260,refinery_gas:100,cracked_naphtha:100 | C20H42 + H2 → C16H34 + C4H10 | 用长链烷烃一次断链示意加氢裂化。实际馏分还含少量轻油。
refinery_gas_separation still 120 112 00 - - refinery_gas:300 - methane:80,ethane:100,propane:90 | | 从炼厂混合气中回收轻烷烃。其他少量重组分在塔底集中处理。
naphtha_cracking cat 180 144 30 advanced_zeolite_catalyst - naphtha:375,m.steam:120 - mixed_olefins:250,propane:100,refinery_gas:40 | C8H18 → C2H4 + C3H6 + C3H8 | 以辛烷示意裂解支路。水蒸气参与稀释，烯烃进入单体分离线。
lube_refining cat 100 112 21 advanced_metal_catalyst - lube_cut:240,m.hydrogen:80 synthetic_wax lubricant:200 | C18H36 + H2 → C18H38 | 用加氢饱和示意基础油精制。降温脱蜡后将结晶蜡单独回收。
coal_pitch_processing mix 100 64 00 - v.sand tar_pitch:120 pitch:3 - | | 煤沥青加入矿粉制成道路结合料。没有油田时也能铺筑路面。
residue_processing mix 80 64 00 - v.sand residue:110 pitch:4 - | | 渣油中的重质组分与矿粉形成铺路结合料。原油初馏后可持续利用塔底物料。
fuel_ether cat 120 96 12 acid_catalyst - isobutene:150,m.ethanol:100 - fuel_additive:200 | C4H8 + C2H5OH ⇌ C6H14O | 异丁烯与乙醇加成生成醚，作为本模组的燃料调和组分。
premium_refining cat 160 144 22 advanced_metal_catalyst - diesel:500,fuel_additive:60 - premium_fuel:520 | CH3(CH2)14CH3 ⇌ CH3CH(CH3)(CH2)12CH3 | 直链烷烃转变为支链异构体，再调和添加剂。燃料等级是游戏对重载续航的抽象。
premium_synthetic cat 160 144 22 advanced_metal_catalyst - synthetic_diesel:500,fuel_additive:60 - premium_fuel:500 | | 煤制合成柴油也可进一步改质和调和，形成高性能燃油。
renewable_diesel cat 180 168 22 advanced_metal_catalyst - biodiesel:500,m.hydrogen:200 - premium_fuel:440,methane:30,v.water:40 | C19H36O2 + 5H2 → C18H38 + CH4 + 2H2O | 以油酸甲酯的加氢脱氧为例。含氧酯转为长链烷烃，再经改质得到高性能燃油。
""")

add("organic", """
olefin_separation still 150 112 00 - - mixed_olefins:250 - ethylene:100,propylene:80,isobutene:50 | | 按碳链长度分开混合烯烃，三路出口分别接塑料、溶剂与燃料添加剂。
light_oil_separation still 140 104 00 - - cracked_naphtha:200 - butadiene:60,para_xylene:60,mixed_olefins:60 | | 裂解、萃取和分馏合并为一批。回收共轭二烯、芳烃与低碳烯烃。
ethanol_dehydration cat 100 80 20 acid_catalyst - m.ethanol:200 - ethylene:150,v.water:80 | C2H5OH → CH2=CH2 + H2O | 醇分子内脱水引入碳碳双键。乙醇产线可以单独供应聚乙烯原料。
ethene_hydration cat 120 96 22 acid_catalyst - ethylene:200,m.steam:200 - m.ethanol:160 | CH2=CH2 + H2O ⇌ C2H5OH | 水与双键发生加成。煤化工和炼油得到的乙烯也可供乙醇使用。
ethane_dehydrogenation cat 140 128 30 oxide_catalyst - ethane:200 - ethylene:150,m.hydrogen:150 | C2H6 ⇌ C2H4 + H2 | 高温使烷烃脱氢，回收的氢可以接入精制支线。
propane_dehydrogenation cat 140 128 30 oxide_catalyst - propane:200 - propylene:150,m.hydrogen:150 | C3H8 ⇌ C3H6 + H2 | 丙烷脱氢形成碳碳双键，丙烯可用于加聚或水合。
ethyl_chloride cat 100 80 10 acid_catalyst - m.ethanol:200,m.hydrochloric_acid:200 - ethyl_chloride:150,v.water:100 | C2H5OH + HCl → C2H5Cl + H2O | 乙醇分子中的羟基被氯取代。回收氯乙烷可补充乙烯生产。
alkene_elimination cat 120 96 10 - - ethyl_chloride:150,potassium_hydroxide:150,m.ethanol:80 potassium_chloride ethylene:120,m.ethanol:60 | C2H5Cl + KOH → C2H4 + KCl + H2O | 在醇性介质中受热发生消去反应。回收部分乙醇和钾盐，残水随溶剂分离。
ethanol_oxidation cat 110 88 10 copper_catalyst - m.ethanol:200,m.oxygen:100 - acetaldehyde:170,v.water:90 | 2C2H5OH + O2 → 2CH3CHO + 2H2O | 伯醇在铜催化下部分氧化为醛。分出乙醛可继续制酸。
aldehyde_oxidation cat 100 72 10 oxide_catalyst - acetaldehyde:170,m.oxygen:90 - acetic_acid:170 | 2CH3CHO + O2 → 2CH3COOH | 醛基容易继续氧化为羧基。乙酸可用于制酯。
ethyl_acetate cat 140 96 11 acid_catalyst - acetic_acid:200,m.ethanol:200 - ethanoate:280,v.water:100 | CH3COOH + C2H5OH ⇌ CH3COOC2H5 + H2O | 羧酸与醇可逆酯化。分水有利于酯的生成，回收的乙酸乙酯供清洗催化剂。
ester_hydrolysis cat 120 96 10 acid_catalyst - ethanoate:280,v.water:200 - acetic_acid:130,m.ethanol:130 | CH3COOC2H5 + H2O ⇌ CH3COOH + C2H5OH | 酸性条件下酯水解是酯化的逆过程，盈余溶剂可转回酸和醇。
propylene_hydration cat 120 96 22 acid_catalyst - propylene:200,m.steam:160 - isopropanol:170 | CH3CH=CH2 + H2O ⇌ CH3CH(OH)CH3 | 丙烯加成时羟基主要连接在中间的碳原子上，生成仲醇。
isopropanol_oxidation cat 100 96 10 copper_catalyst - isopropanol:170,m.oxygen:90 - acetone:150,v.water:80 | 2CH3CH(OH)CH3 + O2 → 2CH3COCH3 + 2H2O | 仲醇氧化得到酮。丙酮和乙酸乙酯可以调配清洗溶剂。
solvent_blend cat 60 48 00 - - acetone:150,ethanoate:100 - industrial_solvent:250 | | 调合两种溶剂，供树脂浸渍和脱脂。混合过程不改变分子结构。
benzene_alkylation cat 160 112 22 advanced_zeolite_catalyst - benzene:160,ethylene:100 - ethylbenzene:220 | C6H6 + CH2=CH2 → C6H5CH2CH3 | 苯环上的氢被乙基取代，生成乙苯，是苯乙烯的原料。
styrene_synthesis cat 180 136 30 iron_catalyst - ethylbenzene:220 - styrene:190,m.hydrogen:80 | C6H5CH2CH3 ⇌ C6H5CH=CH2 + H2 | 乙苯侧链脱氢，保留苯环并得到可加聚的双键。
glycol_synthesis cat 160 128 22 advanced_metal_catalyst - ethylene:200,m.oxygen:100,v.water:200 - ethylene_glycol:300 | 2C2H4 + O2 + 2H2O → 2C2H6O2 | 乙烯先氧化再水合，总式略去环氧中间体。二元醇提供两个缩聚位点。
xylene_oxidation cat 180 144 22 oxide_catalyst - para_xylene:180,m.oxygen:450 terephthalic_acid:3 v.water:140 | C6H4(CH3)2 + 3O2 → C6H4(COOH)2 + 2H2O | 对二甲苯的两个侧链均被氧化，得到可制聚酯的二元酸。
methacrylic_synthesis cat 160 136 21 oxide_catalyst - isobutene:150,m.oxygen:225 - acrylic_acid:130,v.water:80 | 2C4H8 + 3O2 → 2C4H6O2 + 2H2O | 异丁烯分步选择氧化为甲基丙烯酸。总式保留双键，略去醛中间体。
methyl_methacrylate cat 120 96 11 acid_catalyst - acrylic_acid:130,methanol:100 - acrylate:180,v.water:60 | C4H6O2 + CH3OH ⇌ C5H8O2 + H2O | 羧基酯化时保留可加聚的双键。所得单体用来制备透明树脂。
""")

add("polymer", """
ethylene_polymerization cat 180 144 12 advanced_polymer_catalyst - ethylene:300 polyethylene:3 - | n CH2=CH2 → [-CH2-CH2-]n | 双键打开，单体通过碳碳单键连成链。聚乙烯耐腐蚀，可成型为管道内衬。
propylene_polymerization cat 180 144 12 advanced_polymer_catalyst - propylene:300 polypropylene:3 - | n CH2=CHCH3 → [-CH2-CH(CH3)-]n | 丙烯加聚时保留甲基侧基。所得树脂适合成型为绝缘部件。
styrene_polymerization cat 150 112 11 advanced_polymer_catalyst - styrene:180 polystyrene:2 - | n CH2=CHC6H5 → [-CH2-CH(C6H5)-]n | 聚合发生在侧链双键上。苯环作为侧基保留，可加工成刚性绝缘件。
acrylic_polymerization cat 160 128 11 advanced_polymer_catalyst - acrylate:180 acrylic:2 - | n CH2=C(CH3)COOCH3 → [-CH2-C(CH3)(COOCH3)-]n | 甲基丙烯酸甲酯加聚形成透明有机玻璃。酯基在链上保留。
butadiene_polymerization cat 160 128 12 advanced_polymer_catalyst - butadiene:120 polybutadiene:2 - | n CH2=CH-CH=CH2 → [-CH2-CH=CH-CH2-]n | 共轭二烯可发生一四加聚，主链仍保留部分双键，可继续交联。
pet_synthesis cat 200 160 20 oxide_catalyst terephthalic_acid:2 ethylene_glycol:200 polyester:4 v.water:120 | n C8H6O4 + n C2H6O2 → [C10H8O4]n + 2n H2O | 二元酸和二元醇发生缩聚。按重复单元给出理想总式，忽略长链两端的端基。
phenolic_condensation cat 170 128 11 acid_catalyst - phenol:120,formaldehyde:120 phenolic:3 v.water:80 | n C6H5OH + n HCHO → [C6H3(OH)CH2]n + n H2O | 亚甲基连接酚环。用线性预聚物代表成型前的酚醛树脂，忽略端基和支化。
urea_condensation cat 140 104 10 acid_catalyst urea:2 formaldehyde:150 urea_resin:3 v.water:100 | n CO(NH2)2 + n HCHO → [-NH-CO-NH-CH2-]n + n H2O | 脲醛胶黏剂经加成、再缩聚形成。式中只列理想线性重复单元，忽略端基。
acetate_esterification cat 140 112 10 acid_catalyst cellulose:2 acetic_acid:180 acetate_film:3 v.water:60 | [C6H10O5]n + 2n CH3COOH ⇌ [C10H14O7]n + 2n H2O | 按每个纤维素单元平均两个羟基酯化计算。活化、酯化和制膜合并为游戏工序。
rubber_blending cat 120 96 10 - polybutadiene,m.rubber,m.sulfur_dust - rubber_compound:4 - | | 合成橡胶和天然橡胶混炼，加入硫粉供后续交联。
rubber_crosslinking pyro 120 96 00 - rubber_compound - elastomer - | | 加热后不同橡胶链间形成含硫交联键，减少永久变形。交联密度可变，不指定统一分子式。
elastomer_molding press 100 80 00 - elastomer - seal:3 - | | 将耐磨弹性材料模压成液压缸密封件。
rubber_seal press 140 80 00 - m.reinforced_rubber:2 - seal - | | 生产规模较小时可直接用机电纪元的强化橡胶制密封件。
lining_molding press 100 80 00 - polyethylene - lining:2 - | | 成型为耐腐蚀内衬，供反应室和移液器使用。
insulator_molding press 100 80 00 - polypropylene - insulator:3 - | | 注塑成电机和电池的绝缘部件。
rigid_insulator press 90 72 00 - polystyrene - insulator:2 - | | 聚苯乙烯也可成型为绝缘件，给煤焦油的芳烃馏分增加用途。
visor_forming press 120 88 00 - acrylic - visor:2 - | | 压制透明弧面板，供工程头盔使用。
fiber_spinning press 120 88 00 - polyester - woven_fiber:2 - | | 熔融纺丝、拉伸并编织成增强带，用于复合材料。
resin_impregnation mix 140 88 00 - resin_fabric industrial_solvent:100 resin_prepreg - | | 用溶剂稀释预混树脂，让树脂充分浸润纤维。脱除溶剂后得到预浸料。
lamination press 160 112 00 - resin_prepreg - composite_plate:3 - | | 预浸料叠层后加压固化，纤维承载，树脂传递应力。
phenolic_lamination press 180 128 00 - phenolic_sheet - composite_plate:2 - | | 酚醛树脂与增强带层压成板。此路线无需额外溶剂。
""")

# Multi-tray production and optional feeds. These supplement the short
# routes above. Each line changes the cost, coproduct or available operation.
add("nitrogen", """
granulated_fertilizer cat 160 112 10 - nitrogen_fertilizer,phosphate_fertilizer,potash_fertilizer,press_cake,chalk,m.gypsum_dust v.water:250 compound_fertilizer:7 v.water:80 | | 六格物料一起造粒，油粕和钙盐作有机质与矿物辅料。增加辅料能提高复合肥产量。
culture_granulation cat 120 88 10 - nitrogen_fertilizer,phosphate_fertilizer,potash_fertilizer,press_cake,chalk,m.gypsum_dust e.culture_medium:100 compound_fertilizer:8 - | | 环保纪元培养液帮助处理油粕。投入同样的六种固体原料，单批可多得一份复合肥。
""")
add("specialty", """
alloy_sorting cat 200 192 21 advanced_metal_catalyst titanomagnetite,rare_earth_ore,pyrolusite,argentite,apatite_ore,char_dust m.oxygen:400,v.water:750 iron_oxide,rare_earth_concentrate:2,pyrolusite_powder:2,silver_concentrate:2,phosphate_rock,vanadium_oxide titanium_slurry:500,gypsum_slurry:150 | | 多矿联合选别将焙烧、重选和水洗合并。六个托盘分收不同精矿，牺牲部分伴生物以减少分设产线。
titanium_filtration filter 100 64 00 - - titanium_slurry:500 titanium_dioxide:2 v.water:300 | | 截留混合矿选别产生的含钛细粒，固体按二氧化钛计量。
culture_rare_earth cat 120 80 00 - rare_earth_concentrate:2 m.hydrochloric_acid:400,e.culture_medium:100 - rare_earth_slurry:650 | | 环保纪元培养液辅助稀土浸取。保留含钡伴生物，减少盐酸消耗。
""")
add("salts", """
culture_ash_wash mix 80 20 00 - plant_ash:2 e.culture_medium:250 - ash_slurry:600 | | 用环保纪元的含水培养液代替清水洗涤灰料，集中处理多批灰浆可多回收钾盐。
""")
add("oils", """
oil_cake_digestion mix 110 48 00 - press_cake:2 e.culture_medium:200 m.fertilizer:3 m.biogas:480 | | 在环保纪元的培养液辅助下将剩余油粕转为肥料和沼气，省去单独处理生物质的步骤。
solvent_recovery cat 80 64 00 - resin_fabric industrial_solvent:100,e.culture_medium:100 resin_prepreg industrial_solvent:40 | | 在预浸后利用培养液中的水相辅助分层，另行回收一部分溶剂。环保纪元提供培养液。
""")
add("mineral", """
tailings_binding cat 110 64 10 - spent_tailings:3,pitch,v.gravel e.culture_medium:120 asphalt_mix:20 - | | 用培养液湿法制粒，将三份贫化尾渣制成沥青混合料。此工序只产出沥青混合料，不再回收金属。
""")
add("biomass", """
waste_heat_activation pyro 130 48 00 - char_residue:2 e.water_gas:200 activated_carbon carbon_monoxide:80 | | 环保纪元水煤气提供活化热量，减少外部用电，分离少量未耗尽的一氧化碳。
""")

# Preserve the existing process order and append the interop expansion.
import linkage
