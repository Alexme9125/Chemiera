"""Production routes. Counts in the slot columns are game units, not molar coefficients."""
from model import add

add("biomass", """
plant_pyrolysis pyro 160 24 00 - v.wheat:4 - plant_ash:2,v.charcoal - | | 小麦在无氧条件下受热炭化，产出木炭和草木灰。草木灰可直接与骨粉合成肥料，也能送入搅拌溶解仓浸取碳酸钾。
""")

add("nitrogen", """
ammonia_synthesis cat 240 240 23 iron_catalyst - nitrogen:400,m.hydrogen:1200 - ammonia:600,nitrogen:100,m.hydrogen:300 | N2 + 3H2 ⇌ 2NH3 | 加压合成氨气，需要安装流体罐扩展升级以容纳三路气体输出，铁基催化剂不损耗。提高压力可提升单次转化率，升高温度会加快反应但降低平衡产率，请用两条管道把未反应的氮气和氢气分别接回输入端。
""")

add("biomass", """
cane_pyrolysis pyro 160 24 00 - v.sugar_cane:5 - plant_ash:2,v.charcoal wood_vinegar:120 | | 甘蔗无氧热解产出木炭、草木灰和木醋液。木醋液可送入减压蒸馏器精制成乙酸，草木灰用于配肥或提取钾盐。
kelp_pyrolysis pyro 180 28 00 - v.dried_kelp:6 - plant_ash:3,char_dust wood_vinegar:80 | | 干海带灰分较高，单批可产出 3 份草木灰，适合批量提取碳酸钾。同时副产炭粉和少量木醋液。
biomass_pyrolysis pyro 200 32 00 - m.plant_ball - plant_ash:3,v.charcoal wood_vinegar:250 | | 植物球无氧热解同时产出较多草木灰和木醋液，适合同时补充钾盐与乙酸原料，副产的木炭可磨粉或作燃料。
wood_pyrolysis pyro 180 32 00 - v.oak_log - plant_ash,v.charcoal wood_vinegar:150,coal_tar:60 | | 橡木原木干馏产出木炭、草木灰、木醋液和煤焦油。煤焦油可并入减压蒸馏器分馏，没有煤炭时也能靠这条路线起步。
charcoal_milling mill 80 16 00 - v.charcoal - char_dust - | | 把木炭磨成炭粉。炭粉可在机电纪元压缩机压成炭电极，也可用于配制高炉含碳铁料、铝电解炉料或送入热解炉气化。
sugar_carbonization pyro 140 32 00 - v.sugar:6 - char_dust:2 v.water:180 | C12H22O11 → 12C + 11H2O | 蔗糖受热脱水炭化，产出炭粉和冷凝水。不需要消耗木材或煤炭，就能从农业产线补充电极和冶金用炭。
char_activation pyro 200 64 00 - char_residue:2 m.steam:400 activated_carbon carbon_monoxide:100,m.hydrogen:100 | C + H2O → CO + H2 | 高温水蒸气蚀刻浸取炭渣，制出多孔活性炭，用于制作铜基催化剂、载体炭块与生物润滑油，也可用于含金尾矿回收。副产的一氧化碳和氢气可送去调配合成气。
carbon_gasification pyro 160 80 00 - char_dust carbon_dioxide:400 - carbon_monoxide:650 | C + CO2 ⇌ 2CO | 高温下炭粉与二氧化碳反应生成一氧化碳，可以把石灰石煅烧或冶炼回收的二氧化碳重新转化为还原气和合成气原料。
carbon_combustion pyro 80 16 00 - char_dust m.oxygen:200 - carbon_dioxide:200 | C + O2 → CO2 | 炭粉在充足氧气中完全燃烧，稳定提供二氧化碳。产出的二氧化碳可用于碳酸钠制碱、碳酸氢铵合成或炭粉气化。
oxide_reduction pyro 160 80 00 - iron_oxide carbon_monoxide:300 v.iron_ingot:2 carbon_dioxide:300 | Fe2O3 + 3CO → 2Fe + 3CO2 | 用一氧化碳还原氧化铁，每批产出 2 锭铁。适合处理赤泥洗选或钒钛磁铁矿焙烧回收的氧化铁，副产二氧化碳可接回炭粉气化。
pyroligneous_distillation still 140 96 00 - - wood_vinegar:500 - acetic_acid:120,v.water:320 | | 减压蒸馏木醋液，分离出乙酸和可循环使用的清水。乙酸用于合成乙酸乙酯溶剂和醋酸纤维薄膜。
""")

add("salts", """
ash_leaching mix 90 24 00 - plant_ash:2 v.water:500 - ash_slurry:500 | | 用清水把草木灰中的可溶性钾盐浸出到液相中，形成草木灰浸出浆。下一步送入过滤机分离滤渣和碳酸钾浸出液。
ash_filtration filter 80 16 00 - - ash_slurry:500 char_residue potash_liquor:450 | | 过滤草木灰浸出浆，把不溶细炭截留为浸取炭渣，含钾滤液送入蒸发结晶炉。浸取炭渣可继续活化制成活性炭。
potash_crystallization evap 120 32 00 - - potash_liquor:450 potash:2 v.water:350 | | 蒸发碳酸钾浸出液得到固态碳酸钾，同时回收冷凝水供上游浸取循环。碳酸钾可合成钾肥，也可苛化制氢氧化钾或制氯化钾。
limestone_calcination pyro 160 36 00 - limestone - quicklime carbon_dioxide:200 | CaCO3 → CaO + CO2↑ | 高温煅烧石灰石，分解为生石灰和二氧化碳。生石灰送入搅拌溶解仓制石灰乳或硝酸钙，二氧化碳可用于纯碱生产。
lime_slaking mix 80 16 00 - quicklime v.water:500 - calcium_hydroxide:500 | CaO + H2O → Ca(OH)2 | 生石灰加水放热消化，形成氢氧化钙悬浊液（石灰乳）。石灰乳用于碳酸钾苛化制氢氧化钾，也可用于吸收二氧化硫脱硫。
potash_causticization mix 120 32 00 - potash calcium_hydroxide:500 chalk potassium_hydroxide:400 | K2CO3 + Ca(OH)2 → 2KOH + CaCO3↓ | 碳酸钾与石灰乳发生复分解，钙离子以沉淀碳酸钙析出，得到氢氧化钾溶液。氢氧化钾用于锰碱电芯、硫酸钾和生物柴油，沉淀碳酸钙可酸溶回收钙盐或用于复合肥造粒。
potassium_chloride_solution mix 100 36 00 - potash m.hydrochloric_acid:300 - potassium_brine:400 | K2CO3 + 2HCl → 2KCl + H2O + CO2↑ | 盐酸与碳酸钾中和生成氯化钾溶液，反应放出的二氧化碳会直接排散。下一步将溶液送入蒸发结晶炉析出氯化钾。
potassium_chloride_crystals evap 120 32 00 - - potassium_brine:400 potassium_chloride:2 v.water:180 | | 蒸发氯化钾溶液得到氯化钾晶体并回收冷凝水。每 2 份氯化钾配 1 份骨粉可合成 3 份钾肥，钾肥转化效率高于直接用碳酸钾。
sulfate_of_potash cat 100 48 00 - - potassium_hydroxide:400,m.sulfuric_acid:200 potassium_sulfate v.water:200 | 2KOH + H2SO4 → K2SO4 + 2H2O | 氢氧化钾溶液与硫酸完全中和并结晶，产出硫酸钾和清水。硫酸钾既可配制钾肥，也是合成明矾的钾源。
soda_carbonation cat 120 56 00 - - m.sodium_hydroxide:400,carbon_dioxide:200 - soda_solution:400 | 2NaOH + CO2 → Na2CO3 + H2O | 氢氧化钠溶液吸收二氧化碳生成碳酸钠溶液。产物可直接送入蒸发结晶炉制纯碱、送入热解炉熔制玻璃，或继续通入二氧化碳析出碳酸氢钠。
bicarbonate_precipitation cat 120 56 01 - - soda_solution:400,carbon_dioxide:200 baking_soda:2 v.water:150 | Na2CO3 + CO2 + H2O → 2NaHCO3↓ | 向碳酸钠溶液继续通入二氧化碳，利用碳酸氢钠溶解度较低的特点在加压下析出晶体。随后把碳酸氢钠送入热解炉分解即可得到纯碱。
bicarbonate_decomposition pyro 100 32 00 - baking_soda:2 - soda_ash carbon_dioxide:150,v.water:80 | 2NaHCO3 → Na2CO3 + CO2↑ + H2O | 碳酸氢钠受热分解为纯碱、二氧化碳和水。回收的二氧化碳可接回碳化吸收工序，纯碱用于铅矿精炼和提锂，也用于除钙与制玻璃。
soda_recovery evap 130 40 00 - - soda_solution:400 soda_ash v.water:300 | | 直接蒸发脱水碳酸钠溶液得到固态纯碱并回收冷凝水，省去中间析出碳酸氢钠的步骤。纯碱用于重晶石转化与碳酸锂沉淀，也用于铅矿精炼和机电纪元制玻璃。
mirabilite_dehydration pyro 100 32 00 - mirabilite - m.sodium_sulfate_dust v.water:250 | Na2SO4·10H2O → Na2SO4 + 10H2O | 河床或湖床采集的芒硝受热脱去结晶水，得到无水硫酸钠粉并回收清水。硫酸钠粉可用于机电纪元制玻璃和复分解制石膏，也能配合氢氧化钡再生碱液或配制化学驱油剂。
chalk_dissolution mix 80 24 00 - chalk m.hydrochloric_acid:200 - calcium_brine:300 | CaCO3 + 2HCl → CaCl2 + H2O + CO2↑ | 用盐酸溶解苛化或除钙副产的沉淀碳酸钙，制得氯化钙溶液，二氧化碳直接排散。氯化钙溶液可蒸发制氯化钙，也可用于复分解制石膏或含金尾矿回收。
brine_drying evap 120 48 00 - - calcium_brine:300 calcium_chloride v.water:160 | | 蒸发氯化钙溶液制得干燥的氯化钙晶体，并回收冷凝水。无水氯化钙是熔融电解池电解制取金属钙颗粒的原料。
carbonate_softening mix 80 24 00 - soda_ash calcium_brine:300 chalk m.sodium_chloride_solution:180 | CaCl2 + Na2CO3 → CaCO3↓ + 2NaCl | 纯碱与氯化钙溶液反应，使钙离子以沉淀碳酸钙析出，留下氯化钠溶液。氯化钠溶液可送回机电纪元电解机再生氢气、氯气和氢氧化钠。
potash_recovery cat 100 48 00 - - potassium_hydroxide:400,carbon_dioxide:200 potash v.water:150 | 2KOH + CO2 → K2CO3 + H2O | 向富余的氢氧化钾溶液通入二氧化碳并浓缩，重新回收固态碳酸钾和清水，方便把多余碱液转回钾盐产线或用于铅矿母液回收。
""")

add("inorganic", """
apatite_milling mill 120 24 00 - apatite_ore - apatite_powder:3 - | | 把磷灰石矿石磨成 3 份磷灰石粉，使磷矿物与伴生萤石充分解离。下一步送入搅拌溶解仓水洗分选。
apatite_washing mix 100 32 00 - apatite_powder:3 v.water:600 fluorspar phosphate_slurry:600 | | 水洗磷灰石粉，分出固态萤石精矿和液态磷矿浆。萤石精矿用于配制第一批熔盐介质，磷矿浆送入过滤机收集磷精矿。
phosphate_filtration filter 80 24 00 - - phosphate_slurry:600 phosphate_rock:2 v.water:500 | | 过滤磷矿浆得到 2 份磷精矿并回收大部分循环水。磷精矿可在搅拌溶解仓制过磷酸钙，或在催化反应池加更多硫酸制磷酸。
single_superphosphate mix 140 40 00 - phosphate_rock m.sulfuric_acid:200 superphosphate:2 gypsum_slurry:300 | Ca3(PO4)2 + 2H2SO4 → Ca(H2PO4)2 + 2CaSO4 | 用适量硫酸处理磷精矿，将难溶磷酸盐转化为易溶的过磷酸钙，可直接与泥土合成磷肥。副产的石膏悬浊液送入过滤机可回收石膏粉。
phosphoric_acid cat 180 96 10 - phosphate_rock m.sulfuric_acid:300 - phosphoric_acid:250,gypsum_slurry:450 | Ca3(PO4)2 + 3H2SO4 → 2H3PO4 + 3CaSO4↓ | 提高硫酸用量并在 1 档温度下反应，从磷精矿制取 250 mB 液态磷酸，同时副产 450 mB 石膏悬浊液。磷酸用于合成磷酸氢二铵和磷酸铁锂前驱体。
gypsum_filtration filter 70 24 00 - - gypsum_slurry:150 m.gypsum_dust v.water:100 | | 过滤石膏悬浊液回收机电纪元石膏粉和清水。石膏粉用于制作盾构管片、复合肥造粒，以及机电纪元的建筑泡沫和预制白墙。
calcium_desulfurization cat 100 64 00 - - calcium_hydroxide:500,m.sulfur_dioxide:200 calcium_sulfite v.water:250 | Ca(OH)2 + SO2 → CaSO3↓ + H2O | 用石灰乳吸收焙烧烟气中的二氧化硫，生成固态亚硫酸钙和清水。若暂不送去制硫酸，可将亚硫酸钙进一步氧化为石膏。
sulfite_oxidation cat 120 64 00 - calcium_sulfite:2 m.oxygen:200,v.water:400 - gypsum_slurry:300 | 2CaSO3 + O2 → 2CaSO4 | 通入氧气和水，将亚硫酸钙氧化成石膏悬浊液，把硫从四价升至稳定的六价。下一步送入过滤机即可得到石膏粉。
gypsum_exchange mix 100 32 00 - m.sodium_sulfate_dust calcium_brine:300 m.gypsum_dust m.sodium_chloride_solution:200 | Na2SO4 + CaCl2 → CaSO4↓ + 2NaCl | 硫酸钠粉与氯化钙溶液发生复分解，析出机电纪元石膏粉，同时产出氯化钠溶液。氯化钠溶液可送入机电纪元电解机再生氯碱。
barite_conversion cat 220 160 30 - barite_powder,soda_ash - barium_carbonate,m.sodium_sulfate_dust - | BaSO4 + Na2CO3 → BaCO3 + Na2SO4 | 在 3 档高温下用纯碱转化重晶石粉，一次完成熔融转化与水洗分离，得到碳酸钡和硫酸钠粉。碳酸钡送入热解炉煅烧以制取氢氧化钡。
barium_calcination pyro 240 200 00 - barium_carbonate - barium_oxide carbon_dioxide:200 | BaCO3 → BaO + CO2↑ | 高温煅烧碳酸钡，分解得到氧化钡和可回收的二氧化碳。下一步把氧化钡送入搅拌溶解仓加水化合制氢氧化钡溶液。
barium_hydration mix 100 48 00 - barium_oxide v.water:500 - barium_hydroxide:500 | BaO + H2O → Ba(OH)2 | 氧化钡与水化合生成可溶的氢氧化钡溶液。该碱液可用于硫酸钠除硫酸根以再生氢氧化钠，或用硫酸中和回收沉淀硫酸钡。
barium_sulfate_precipitation mix 120 56 00 - m.sodium_sulfate_dust barium_hydroxide:500 barium_sulfate m.sodium_hydroxide:300 | Na2SO4 + Ba(OH)2 → BaSO4↓ + 2NaOH | 用氢氧化钡溶液沉淀硫酸钠中的硫酸根，生成难溶的沉淀硫酸钡和 300 mB 氢氧化钠溶液。沉淀硫酸钡可合成加重钻井泥浆，碱液可回流铝土矿浸出线。
barium_neutralization cat 90 48 00 - - barium_hydroxide:500,m.sulfuric_acid:200 barium_sulfate v.water:300 | Ba(OH)2 + H2SO4 → BaSO4↓ + 2H2O | 用硫酸中和多余的氢氧化钡溶液，生成稳定的沉淀硫酸钡和清水。沉淀硫酸钡与重晶石粉一样，可用于合成加重钻井泥浆。
silicate_gelation cat 120 64 00 - - m.sodium_silicate_solution:500,m.hydrochloric_acid:200 silica_gel:2 m.sodium_chloride_solution:200 | Na2SiO3 + 2HCl → H2SiO3↓ + 2NaCl | 用盐酸酸化硅酸钠溶液，析出多孔硅胶干燥剂并副产氯化钠溶液。硅胶用于制作固体酸催化剂和载体炭块，盐水可回机电纪元电解机。
soda_glass pyro 160 96 00 - v.sand:3 soda_solution:400 v.glass:5 carbon_dioxide:200 | Na2CO3 + SiO2 → Na2SiO3 + CO2↑ | 用碳酸钠溶液与沙子在热解炉中熔制原版玻璃，同时回收二氧化碳。不需要先把纯碱结晶干燥，即可批量生产设备外壳和管道所需玻璃。
""")

add("nitrogen", """
air_liquefaction cold 160 96 00 - - m.air:1000 - liquid_air:850 | | 在冷藏冷冻机中冷却机电纪元压缩空气，将其冷凝为液态空气。下一步送入减压蒸馏器分馏提取氮气和氧气。
air_separation still 140 96 00 - - liquid_air:850 - nitrogen:600,m.oxygen:160 | | 利用氮气和氧气沸点不同，在减压蒸馏器中将液态空气分馏为 600 mB 氮气和 160 mB 氧气。氮气用于合成氨和注气筒，氧气用于焙烧与氧化。
ammonia_absorption cat 80 32 00 - - ammonia:200,v.water:400 - aqueous_ammonia:500 | NH3 + H2O ⇌ NH4⁺ + OH⁻ | 将氨气通入水中吸收制成氨水，氨在水中部分电离呈弱碱性。氨水用于碳酸氢铵合成与氨水沉铝，也用于铁矿母液回收和稀土沉淀。
ammonia_oxidation cat 200 192 30 oxide_catalyst - ammonia:400,m.oxygen:500 - nitric_oxide:400,v.water:300 | 4NH3 + 5O2 → 4NO + 6H2O | 在 3 档高温下用复合氧化物催化剂（不损耗）催化氧化氨气，得到一氧化氮和冷凝水。这是制硝酸的第一步，一氧化氮需继续氧化成二氧化氮。
nitric_oxide_oxidation cat 80 48 00 - - nitric_oxide:400,m.oxygen:200 - nitrogen_dioxide:400 | 2NO + O2 → 2NO2 | 用氧气将一氧化氮继续氧化为二氧化氮。采用分步水吸收制硝酸时，可以把吸收副产的一氧化氮返气接回此处循环利用。
nitrogen_absorption cat 140 80 01 - - nitrogen_dioxide:300,v.water:300 - nitric_acid:200,nitric_oxide:100 | 3NO2 + H2O → 2HNO3 + NO | 在 1 档压力下用水吸收二氧化氮，制得硝酸并副产一氧化氮，无需安装流体罐扩展升级。副产的一氧化氮可接回一氧化氮氧化工序循环。
oxygen_absorption cat 120 112 02 - - nitrogen_dioxide:400,v.water:300,m.oxygen:100 - nitric_acid:400 | 4NO2 + O2 + 2H2O → 4HNO3 | 在 2 档压力下同时通入二氧化氮、水和氧气，直接完成氧化吸收，单批产出 400 mB 硝酸且无尾气回流。需要安装流体罐扩展升级以提供三路输入。
ammonium_sulfate cat 100 64 00 - - ammonia:400,m.sulfuric_acid:200 ammonium_sulfate:2 - | 2NH3 + H2SO4 → (NH4)2SO4 | 氨气与硫酸直接中和生成固态硫酸铵。每份硫酸铵与泥土可合成 3 份氮肥，是氮肥路线中稳定易得的中间体。
diammonium_phosphate cat 100 64 00 - - ammonia:400,phosphoric_acid:250 ammonium_phosphate:2 - | 2NH3 + H3PO4 → (NH4)2HPO4 | 氨气与磷酸中和制得磷酸氢二铵。每份磷酸氢二铵与泥土可合成 4 份磷肥，产量是过磷酸钙路线的两倍。
ammonium_bicarbonate cat 120 48 00 - - aqueous_ammonia:500,carbon_dioxide:200 ammonium_bicarbonate v.water:150 | NH3 + CO2 + H2O → NH4HCO3 | 氨水吸收二氧化碳析出碳酸氢铵并回收部分水。碳酸氢铵可用于合成氮肥，工艺常温常压运行且耗电较低。
urea_synthesis cat 200 192 23 - - ammonia:400,carbon_dioxide:200 urea:3 v.water:100 | 2NH3 + CO2 ⇌ CO(NH2)2 + H2O | 在 2 档温度与 3 档压力下由氨气和二氧化碳合成尿素并副产水。尿素既可合成高产氮肥（每份得 4 份），也能与甲醛缩聚制脲醛树脂。
calcium_nitrate mix 100 48 00 - quicklime nitric_acid:200 calcium_nitrate:2 v.water:100 | CaO + 2HNO3 → Ca(NO3)2 + H2O | 生石灰与硝酸中和生成硝酸钙和清水。每份硝酸钙与泥土可合成 3 份氮肥，适合在硝酸产线建成后补充氮肥供应。
ammonia_stripping still 140 96 00 - - aqueous_ammonia:500 - ammonia:160,v.water:300 | | 在减压蒸馏器中对氨水减压解吸，回收氨气和清水。解吸过程存在一定氨损，适合将富余氨水转回氨气总管时使用。
""")

add("aluminium", """
flux_preparation pyro 180 128 00 - fluorspar m.brine:500 - molten_flux:500,v.water:350 | | 用萤石精矿与机电纪元盐水在热解炉中配制熔盐介质，同时回收冷凝水。熔融电解池电解各类金属炉料都需要用到熔盐介质，每次电解均可回收大部分。
bauxite_leaching mix 180 96 00 - bauxite m.sodium_hydroxide:500 red_mud aluminate_slurry:600 | Al2O3 + 2NaOH + 3H2O → 2Na[Al(OH)4] | 用氢氧化钠溶液在搅拌溶解仓中碱浸铝土矿，铝组分溶出形成铝土矿碱浸浆，含铁残渣分出为赤泥。碱浸浆送入过滤机，赤泥可水洗回收氧化铁。
gallium_separation filter 140 80 00 - - aluminate_slurry:600 gallium_ingot:1:1250 sodium_aluminate:500 | | 过滤铝土矿碱浸浆得到铝酸钠溶液，同时每批有 12.5% 概率副产 1 锭镓（用于合成镓基传感器）。铝酸钠溶液下一步送入冷藏冷冻机析出氢氧化铝，每批铝土矿仅在此步判定一次伴生镓。
aluminate_precipitation cold 160 96 00 - - sodium_aluminate:500 aluminium_hydroxide:2 m.sodium_hydroxide:300 | Na[Al(OH)4] ⇌ Al(OH)3↓ + NaOH | 在冷藏冷冻机中冷却铝酸钠溶液，析出 2 份氢氧化铝并回收 300 mB 氢氧化钠溶液。回收碱液可接回铝土矿碱浸循环，氢氧化铝送入热解炉煅烧制氧化铝。
alumina_calcination pyro 160 96 00 - aluminium_hydroxide:2 - alumina v.water:200 | 2Al(OH)3 → Al2O3 + 3H2O | 在热解炉中加热氢氧化铝脱水，得到氧化铝和冷凝水。2 份氧化铝配 3 份炭粉可合成铝电解炉料，氧化铝也用于制作复合氧化物与分子筛催化剂。
aluminium_electrolysis melt 260 256 00 - alumina_charge molten_flux:500 aluminium_ingot:4 carbon_dioxide:450,molten_flux:400 | 2Al2O3 + 3C → 4Al + 3CO2↑ | 在熔融电解池中电解铝电解炉料，每批产出 4 锭铝、450 mB 二氧化碳，并回收 400 mB 熔盐介质（只需补充 100 mB 损耗）。炉料已含消耗用炭，铝锭可用于压制铝板或冶炼钒钢。
aluminium_chloride mix 120 64 00 - aluminium_hydroxide m.hydrochloric_acid:300 aluminium_chloride v.water:200 | Al(OH)3 + 3HCl → AlCl3 + 3H2O | 氢氧化铝为两性氢氧化物，能与盐酸反应制得氯化铝和清水。氯化铝用于合成固体酸催化剂和聚合催化剂。
aluminium_sulfate mix 140 72 00 - aluminium_hydroxide:2 m.sulfuric_acid:300 - alum_liquor:500 | 2Al(OH)3 + 3H2SO4 → Al2(SO4)3 + 6H2O | 氢氧化铝与硫酸反应生成硫酸铝溶液。该溶液可与硫酸钾在冷藏冷冻机中结晶制明矾，也可在催化反应池中用氨水沉铝。
alum_crystals cold 100 56 00 - potassium_sulfate alum_liquor:500 alum:2 - | Al2(SO4)3 + K2SO4 + 24H2O → 2KAl(SO4)2·12H2O | 在冷藏冷冻机中冷却硫酸铝溶液与硫酸钾，析出 2 份明矾晶体。明矾作为絮凝剂，用于金矿洗选余液与含金尾矿回收。
aluminium_recovery cat 110 64 00 - - alum_liquor:500,aqueous_ammonia:1500 aluminium_hydroxide:2,ammonium_sulfate:2 - | Al2(SO4)3 + 6NH3 + 6H2O → 2Al(OH)3↓ + 3(NH4)2SO4 | 向硫酸铝溶液加入氨水，由于过量氨水不会重新溶解沉淀，可稳定收回 2 份氢氧化铝和 2 份硫酸铵。氢氧化铝回铝线，硫酸铵可制氮肥。
red_mud_washing mix 100 48 00 - red_mud:4 v.water:500 iron_oxide v.water:200 | | 用水洗选 4 份赤泥，回收 1 份氧化铁和部分循环水。氧化铁可还原制铁锭或配制三氯化铁蚀刻液，此步仅回收铁，不会再次产出镓。
aluminium_redissolution mix 100 80 00 - aluminium_hydroxide:2 m.sodium_hydroxide:500 - sodium_aluminate:500 | Al(OH)3 + NaOH → Na[Al(OH)4] | 用强碱氢氧化钠重新溶解氢氧化铝，得到不含镓的铝酸钠溶液，方便把富余或回收的氢氧化铝并回析出流程。由于不再经过过滤，无法借此重复获取镓。
chloride_hydrolysis cat 100 64 00 - aluminium_chloride m.sodium_hydroxide:300 aluminium_hydroxide m.sodium_chloride_solution:200 | AlCl3 + 3NaOH → Al(OH)3↓ + 3NaCl | 用适量氢氧化钠沉淀氯化铝，回收氢氧化铝和氯化钠溶液。氢氧化铝可回到主铝线，氯化钠溶液送回机电纪元电解机循环。
""")

from catalogue import METALS

# The two mill inputs represent equal quantities. No product, purified ore,
# reversible powder, block, or tag is admitted at this boundary.
for metal, (zh, ingot, raw) in METALS.items():
    add("mineral", f"""
{metal}_fine_milling mill 180 28 00 - {raw} - fine_{metal}_ore - | | 把一份粗{zh}磨成细磨{zh}矿，供后续浸取或洗选使用。走完主精炼、母液回收和尾矿回收，每份粗矿共可产出 6 锭{zh}。
{metal}_crushed_milling mill 120 24 00 - m.crushed_{metal}:2 - fine_{metal}_ore - | | 两份普通粉碎{zh}矿石可磨成一份细磨{zh}矿，总产量与一份粗{zh}相同，后续最多可回收 6 锭{zh}。纯净矿石、金属锭和金属粉无法进入此增产路线。
""")

add("mineral", """
copper_leaching mix 180 96 00 - fine_copper_ore m.sulfuric_acid:600 copper_tailings copper_leachate:1000 | CuO + H2SO4 → CuSO4 + H2O | 用硫酸浸取细磨铜矿，把 5 份铜转入铜矿浸出液，剩余 1 份留在含铜尾矿中。浸出液送入催化反应池氢还原，尾矿单独回收。
copper_refining cat 200 176 22 copper_catalyst - copper_leachate:1000,m.hydrogen:800 v.copper_ingot:4 copper_mother_liquor:200,m.sulfuric_acid:300 | CuSO4 + H2 → Cu + H2SO4 | 在 2 档温度与 2 档压力下用铜基催化剂（不损耗）加压氢还原铜矿浸出液，产出 4 锭铜、200 mB 铜矿母液和 300 mB 再生硫酸。硫酸接回浸取，母液继续提第 5 锭铜。
copper_liquor_recovery cat 120 112 11 iron_catalyst - copper_mother_liquor:200,m.hydrogen:200 v.copper_ingot m.sulfuric_acid:80 | | 在 1 档温度与 1 档压力下用铁基催化剂（不损耗）继续氢还原稀铜矿母液，收回第 5 锭铜和 80 mB 硫酸。硫酸可并回上游浸取循环。
copper_tail_recovery cat 160 176 20 advanced_metal_catalyst copper_tailings m.hydrogen:250 v.copper_ingot,spent_tailings v.water:100 | CuO + H2 → Cu + H2O | 在 2 档温度下用负载型金属催化剂（每 128 批失活，需热解炉通氢再生）加氢还原含铜尾矿，补得第 6 锭铜和贫化尾渣。贫化尾渣可用于制作沥青混合料和盾构管片。
iron_leaching mix 180 88 00 - fine_iron_ore m.hydrochloric_acid:600 iron_tailings iron_leachate:1000 | Fe2O3 + 6HCl → 2FeCl3 + 3H2O | 用盐酸浸取细磨铁矿，铁以三价铁离子进入铁矿浸出液，难溶硅质部分分出为含铁尾矿。浸出液下一步加碱沉淀，尾矿可单独回收第 6 锭铁。
iron_refining cat 140 96 00 - - iron_leachate:1000,m.sodium_hydroxide:600 iron_hydroxide:4 iron_mother_liquor:200,m.sodium_chloride_solution:300 | FeCl3 + 3NaOH → Fe(OH)3↓ + 3NaCl | 向铁矿浸出液加氢氧化钠沉淀出 4 份氢氧化铁，同时分出铁矿母液和 300 mB 氯化钠溶液。氢氧化铁送去还原成锭，盐水回机电纪元电解机，母液用氨水回收第 5 份铁。
iron_liquor_recovery cat 100 96 00 - - iron_mother_liquor:200,aqueous_ammonia:300 iron_hydroxide v.water:100 | FeCl3 + 3NH3 + 3H2O → Fe(OH)3↓ + 3NH4Cl | 用氨水沉淀铁矿母液中残余的铁离子，收回第 5 份氢氧化铁和少量冷凝水，随后与主线氢氧化铁一起还原为铁锭。
iron_reduction pyro 120 96 00 - iron_hydroxide m.hydrogen:150 v.iron_ingot v.water:100 | 2Fe(OH)3 + 3H2 → 2Fe + 6H2O | 在热解炉中用氢气将氢氧化铁脱水并还原为铁锭，同时回收 100 mB 冷凝水供电解机制氢循环。若安装了环保纪元，也可用水煤气替代纯氢。
iron_tail_recovery cat 160 176 20 advanced_metal_catalyst iron_tailings m.hydrogen:250 v.iron_ingot,spent_tailings v.water:100 | Fe2O3 + 3H2 → 2Fe + 3H2O | 在 2 档温度下用负载型金属催化剂（每 128 批需再生）氢还原含铁尾矿，收回第 6 锭铁和贫化尾渣。贫化尾渣可用于沥青混合料或盾构管片。
gold_leaching mix 180 96 00 - fine_gold_ore v.water:1000 gold_tailings gold_leachate:1000 | | 用水将细磨金矿调成矿浆并重选，易富集的 5 份金随金矿浆进入过滤机，包裹在脉石里的第 6 份留在含金尾矿中。
gold_refining filter 180 96 00 - - gold_leachate:1000 gold_grains:4 gold_mother_liquor:600 | | 过滤金矿浆截留较粗的 4 份金粒，细小金粒随金矿洗选余液流出。金粒送热解炉熔铸成锭，余液加明矾絮凝回收第 5 份金。
gold_liquor_recovery mix 120 64 00 - alum gold_mother_liquor:600 gold_grains v.water:400 | | 向金矿洗选余液加入明矾，利用水解胶体聚集微细金颗粒并沉降，收回第 5 份金粒和 400 mB 循环水。
gold_smelting pyro 140 96 00 - gold_grains - v.gold_ingot - | | 在热解炉中熔化金粒并浇铸为金锭，此步仅发生物理熔融成型，不改变金的化学价态。
gold_tail_recovery cat 200 160 10 - gold_tailings,activated_carbon,alum calcium_brine:300 v.gold_ingot,spent_tailings v.water:100 | | 在 1 档温度下用氯化钙溶液、活性炭和明矾联合重选絮凝，从含金尾矿中收回第 6 锭金、贫化尾渣和少量清水。
tin_leaching mix 180 112 00 - fine_tin_ore m.sodium_hydroxide:600 tin_tailings tin_leachate:1000 | SnO2 + 2NaOH → Na2SnO3 + H2O | 用热氢氧化钠溶液浸取细磨锡矿，把 5 份锡转为可溶锡酸盐进入锡矿浸出液，难浸部分留在含锡尾矿中。下一步送催化反应池酸化沉淀。
tin_refining cat 170 112 10 - - tin_leachate:1000,m.hydrochloric_acid:400 tin_oxide:4 tin_mother_liquor:200,m.sodium_chloride_solution:250 | Na2SnO3 + 2HCl → SnO2↓ + 2NaCl + H2O | 在 1 档温度下用盐酸酸化锡矿浸出液，沉淀脱水得到 4 份二氧化锡，同时产出锡矿母液和 250 mB 氯化钠溶液。二氧化锡送热解炉还原，盐水回电解机，母液用二氧化碳回收第 5 份。
tin_liquor_recovery cat 120 112 10 - - tin_mother_liquor:200,carbon_dioxide:200 tin_oxide soda_solution:60 | Na2SnO3 + CO2 → SnO2↓ + Na2CO3 | 在 1 档温度下向锡矿母液通入二氧化碳降低碱度，收回第 5 份二氧化锡和 60 mB 碳酸钠溶液。碳酸钠溶液可送去结晶制纯碱。
tin_reduction pyro 140 128 00 - tin_oxide carbon_monoxide:200 m.tin_ingot carbon_dioxide:200 | SnO2 + 2CO → Sn + 2CO2 | 在热解炉中用一氧化碳高温还原二氧化锡，产出锡锭和二氧化碳。回收的二氧化碳可接回炭粉气化循环生成一氧化碳。
tin_tail_recovery cat 180 176 30 advanced_metal_catalyst tin_tailings,char_dust - m.tin_ingot,spent_tailings carbon_monoxide:140 | SnO2 + 2C → Sn + 2CO↑ | 在 3 档高温下用炭粉和负载型金属催化剂（每 128 批需再生）还原含锡尾矿，收回第 6 锭锡、贫化尾渣和 140 mB 一氧化碳。一氧化碳可用于还原二氧化锡。
lead_leaching mix 180 96 00 - fine_lead_ore nitric_acid:500 lead_tailings lead_leachate:1000 | PbO + 2HNO3 → Pb(NO3)2 + H2O | 用硝酸浸取细磨铅矿，把 5 份铅转为硝酸铅进入铅矿浸出液，未反应的脉石和残余铅分出为含铅尾矿。浸出液下一步用纯碱沉淀。
lead_refining mix 160 80 00 - soda_ash:2 lead_leachate:1000 lead_carbonate:4 lead_mother_liquor:200 | Pb(NO3)2 + Na2CO3 → PbCO3↓ + 2NaNO3 | 向铅矿浸出液加入纯碱，使铅离子沉淀为 4 份碳酸铅，余下铅留在铅矿母液中。碳酸铅送热解炉氢还原成铅锭，母液用碳酸钾回收第 5 份。
lead_liquor_recovery mix 100 64 00 - potash lead_mother_liquor:200 lead_carbonate v.water:50 | Pb(NO3)2 + K2CO3 → PbCO3↓ + 2KNO3 | 用碳酸钾沉淀铅矿母液中的残余铅，收回第 5 份碳酸铅和 50 mB 冷凝水，随后送入热解炉还原为铅锭。
lead_reduction pyro 140 96 00 - lead_carbonate m.hydrogen:150 m.lead_ingot carbon_dioxide:100,v.water:80 | PbCO3 + H2 → Pb + CO2 + H2O | 在热解炉中用氢气处理碳酸铅，热分解与还原连续完成，产出铅锭、二氧化碳和冷凝水。二氧化碳可接回炭粉气化，清水回电解机。
lead_tail_recovery cat 160 176 20 advanced_metal_catalyst lead_tailings carbon_monoxide:200 m.lead_ingot,spent_tailings carbon_dioxide:150 | PbO + CO → Pb + CO2 | 在 2 档温度下用一氧化碳和负载型金属催化剂（每 128 批需再生）还原含铅尾矿，补得第 6 锭铅、二氧化碳和贫化尾渣。贫化尾渣可供铺路或制盾构管片。
copper_culture_leaching cat 120 80 00 - fine_copper_ore m.sulfuric_acid:400,e.culture_medium:100 copper_tailings copper_leachate:1000 | | 装有环保纪元时可用培养液辅助浸取细磨铜矿，把每批硫酸用量从 600 mB 降至 400 mB，且运行更快。产出的浸出液、尾矿和后续 6 锭铜路线与常规酸浸一致。
iron_gas_reduction cat 90 80 20 - iron_hydroxide e.water_gas:150 v.iron_ingot carbon_dioxide:60,v.water:60 | | 装有环保纪元时可在 2 档温度下直接用水煤气还原氢氧化铁，同时利用其中的一氧化碳和氢气，省去电解制氢耗电且单批更快，铁锭产量不变。
""")

add("specialty", """
manganese_grinding mill 120 32 00 - pyrolusite - pyrolusite_powder:3 - | | 将软锰矿细磨成 3 份二氧化锰精粉。精粉既可直接用于合成锰碱电芯和复合氧化物催化剂，也能焙烧还原后电解制锰锭。
manganese_roasting pyro 150 112 00 - pyrolusite_powder:2 carbon_monoxide:200 manganese_oxide:2 carbon_dioxide:200 | MnO2 + CO → MnO + CO2 | 在热解炉中用一氧化碳将二氧化锰精粉还原为氧化亚锰，供下一步熔盐电解制锰。副产的二氧化碳可接回炭粉气化循环。
manganese_electrolysis melt 190 192 00 - manganese_oxide:2 molten_flux:300 manganese_ingot:2 m.oxygen:100,molten_flux:200 | 2MnO → 2Mn + O2↑ | 在熔融电解池中电解氧化亚锰，产出 2 锭锰、100 mB 氧气，并回收 200 mB 熔盐介质（每批需补充 100 mB）。锰锭用于冶炼锰钢和配制三元正极。
manganese_steel cat 160 128 30 - v.iron_ingot:4,manganese_ingot,char_dust - manganese_steel:4 - | | 在 3 档高温下将铁锭、锰锭和炭粉熔炼成 4 锭耐磨锰钢。锰钢用来制造石油钻井架与工程机械结构件，也可继续合金化为钒钢。
perovskite_leaching mix 180 96 00 - perovskite m.hydrochloric_acid:400 titanium_dioxide:2 calcium_brine:300 | CaTiO3 + 2HCl → TiO2 + CaCl2 + H2O | 用盐酸浸取钙钛矿并水解脱水，一次分离出 2 份二氧化钛和 300 mB 氯化钙溶液。二氧化钛用于钙还原制钛和制作聚合催化剂，氯化钙溶液可蒸发制金属钙或用于除杂。
calcium_electrolysis melt 160 224 00 - calcium_chloride molten_flux:250 calcium_granules m.chlorine:120,molten_flux:180 | CaCl2 → Ca + Cl2↑ | 金属钙过于活泼，无法从水溶液电解得到，必须在熔融电解池中电解干燥氯化钙。每批产出金属钙颗粒、120 mB 氯气并回收 180 mB 熔盐介质。
titanium_reduction cat 200 200 30 - titanium_dioxide,calcium_granules:2 - titanium_ingot,quicklime:2 - | TiO2 + 2Ca → Ti + 2CaO | 在 3 档高温下用金属钙颗粒还原二氧化钛，得到钛锭和 2 份生石灰。钛锭用于制造盾构机和复合材料动力胸甲，副产的生石灰可消化为石灰乳。
magnetite_roasting pyro 200 160 00 - titanomagnetite m.oxygen:400 iron_oxide:2,vanadium_oxide,titanium_dioxide:2 - | 4Fe3O4 + O2 → 6Fe2O3 | 在热解炉中通氧焙烧钒钛磁铁矿，一次分出 2 份氧化铁、1 份五氧化二钒和 2 份二氧化钛。五氧化二钒用于冶炼钒钢和制作钒系催化剂，氧化铁可制铁锭或蚀刻液。
vanadium_alloy cat 180 200 30 - manganese_steel:5,vanadium_oxide,aluminium_ingot:2 - vanadium_steel:5,alumina - | 3V2O5 + 10Al → 6V + 5Al2O3 | 在 3 档高温下用铝锭还原五氧化二钒，将生成的钒并入锰钢得到 5 锭钒钢，并回收 1 份氧化铝。钒钢可与钻石钻头组装强化版盾构机，氧化铝可回铝电解线。
rare_earth_crushing mill 140 32 00 - rare_earth_ore - rare_earth_concentrate:2 - | | 把稀土矿磨成 2 份稀土精矿。精矿可送入搅拌溶解仓浸取稀土合金原料，也可直接用于合成分子筛催化剂。
rare_earth_leaching mix 160 112 00 - rare_earth_concentrate:2 m.hydrochloric_acid:600 - rare_earth_slurry:650 | Nd2O3 + 6HCl → 2NdCl3 + 3H2O | 用盐酸浸出稀土精矿中的三价稀土组分，形成稀土矿浆，难溶伴生重晶石留在固相中。下一步送入过滤机分离重晶石与稀土盐溶液。
rare_earth_filtration filter 100 48 00 - - rare_earth_slurry:650 barite rare_earth_solution:500 | | 过滤稀土矿浆，回收固态重晶石精矿和液态稀土盐溶液。重晶石精矿可打粉制加重钻井泥浆或钡盐，稀土盐溶液送入催化反应池沉淀焙烧。
rare_earth_oxide cat 180 128 20 - - rare_earth_solution:500,aqueous_ammonia:1000 rare_earth_oxide:2 v.water:300 | 2NdCl3 + 6NH3 + 3H2O → Nd2O3 + 6NH4Cl | 在 2 档温度下用氨水沉淀稀土盐溶液并煅烧，制得 2 份混合稀土氧化物和 300 mB 冷凝水。下一步送入熔融电解池制取稀土合金。
rare_earth_alloy melt 220 240 00 - rare_earth_oxide:2 molten_flux:300 rare_earth_alloy:2 m.oxygen:150,molten_flux:190 | 2Nd2O3 → 4Nd + 3O2↑ | 在熔融电解池中电解混合稀土氧化物，产出 2 份稀土合金、150 mB 氧气，并回收 190 mB 熔盐介质。稀土合金与铁粉、线圈合成稀土永磁体，用于制造石油勘探仪和纯电动力改装套件，也用于磁力工程靴与动力外骨骼护腿。
argentite_concentration mix 100 64 00 - argentite v.water:500 barite silver_slurry:500 | | 用水重选辉银矿，分出伴生重晶石精矿和含硫化银的辉银矿浆。重晶石精矿可制加重钻井泥浆，矿浆下一步送入过滤机。
silver_filtration filter 100 40 00 - - silver_slurry:500 silver_concentrate:2 v.water:420 | | 过滤辉银矿浆收集 2 份银精矿，并回收 420 mB 循环水返回洗选。银精矿送入热解炉氧化焙烧即可炼出银锭。
silver_roasting pyro 160 128 00 - silver_concentrate m.oxygen:200 m.silver_ingot:2 m.sulfur_dioxide:100 | Ag2S + O2 → 2Ag + SO2↑ | 在热解炉中通氧焙烧银精矿，每批产出 2 锭机电纪元银锭和 100 mB 二氧化硫。银锭打粉后可配导电银浆，二氧化硫送去制硫酸。
silver_paste mix 90 48 00 - m.silver_dust glycerol:60 conductive_paste:4 - | | 用甘油分散机电纪元银粉，配制成 4 份导电银浆。导电银浆用于合成密封探测元件、镓基传感器和动力电池组。
zeolite_regeneration pyro 160 128 00 - spent_advanced_zeolite_catalyst m.oxygen:150 advanced_zeolite_catalyst carbon_dioxide:100 | | 在热解炉中通氧烧除失活分子筛催化剂表面的积炭，重新打开孔道恢复活性，并副产二氧化碳。催化反应池可用物品管道自动抽出失活催化剂并送回再生品。
metal_regeneration pyro 200 128 00 - spent_advanced_metal_catalyst m.hydrogen:200 advanced_metal_catalyst v.water:80 | | 在热解炉中用氢气还原失活负载型金属催化剂表面的氧化层，恢复全部活性并副产冷凝水，再生过程不消耗新的催化剂。
polymer_regeneration mix 160 112 00 - spent_advanced_polymer_catalyst ethanoate:125 advanced_polymer_catalyst - | | 在搅拌溶解仓中用乙酸乙酯洗去失活聚合催化剂孔隙内的聚合残留，完整恢复催化剂活性，再生后可直接送回聚合反应池循环使用。
""")

add("coal", """
coal_pyrolysis pyro 280 88 00 - v.coal:2 - m.coke:2 coal_tar:600,syngas:300 | | 煤炭无氧干馏，产出 2 份机电纪元焦炭、600 mB 煤焦油和 300 mB 合成气。煤焦油送入减压蒸馏器分馏化工原料，合成气用于制甲醇或合成柴油。
tar_distillation still 160 96 00 - - coal_tar:600 - coal_light_oil:240,tar_oil:180,tar_pitch:160 | | 在减压蒸馏器中按沸点将煤焦油分为轻焦油、重焦油和煤沥青。三路馏分分别对应有机单体、润滑油精制以及铺路结合料或纺丝沥青。
light_oil_fractionation still 140 96 00 - - coal_light_oil:240 - benzene:80,phenol:60,cracked_naphtha:80 | | 进一步分馏轻焦油，得到苯、苯酚和裂解轻油。苯用于合成苯乙烯，苯酚用于缩聚酚醛树脂，裂解轻油继续分馏可得丁二烯、对二甲苯和混合烯烃。
tar_oil_fractionation still 150 112 00 - - tar_oil:180 - lube_cut:80,tar_pitch:60,phenol:20 | | 分馏重焦油得到润滑油馏分、煤沥青和少量苯酚。润滑油馏分加氢精制可得润滑油和合成蜡，煤沥青用于铺路或制可纺沥青。
creosote_refining still 180 128 00 - - m.creosote:500 - phenol:140,tar_oil:180,tar_pitch:120 | | 把机电纪元焦炭窑副产的杂酚油接入减压蒸馏器，分离为苯酚、重焦油和煤沥青，让前期烧焦炭的副产物直接进入化工产线。
coal_water_gas pyro 180 128 00 - m.coal_dust m.steam:600 - syngas:900 | C + H2O ⇌ CO + H2 | 煤粉与高温水蒸气在热解炉中气化，产出 900 mB 含等体积一氧化碳和氢气的合成气，适合没有油田时大规模制取甲醇与合成柴油。
syngas_blending cat 70 48 00 - - carbon_monoxide:200,m.hydrogen:200 - syngas:400 | | 把等体积的一氧化碳和氢气混合成 400 mB 标准合成气，便于把炭粉气化或炭渣活化产出的纯气接入甲醇和合成柴油产线。
shift_conversion cat 110 80 10 iron_catalyst - carbon_monoxide:200,m.steam:200 - carbon_dioxide:200,m.hydrogen:180 | CO + H2O ⇌ CO2 + H2 | 在 1 档温度下用铁基催化剂（不损耗）让一氧化碳与水蒸气变换，每批换得 180 mB 氢气和 200 mB 二氧化碳。可减少电解制氢耗电，二氧化碳接制碱线。
methanol_synthesis cat 180 128 22 copper_catalyst - syngas:400,m.hydrogen:200 - methanol:180 | CO + 2H2 ⇌ CH3OH | 在 2 档温度与 2 档压力下用铜基催化剂（不损耗）合成甲醇，需给等体积合成气额外补氢。甲醇用于合成甲醛溶液和甲基丙烯酸甲酯，也可用于甲醇制烯烃与制取生物柴油。
synthetic_diesel cat 240 176 22 iron_catalyst - syngas:800,m.hydrogen:450 synthetic_wax:1:1500 synthetic_diesel:600,v.water:250 | 16CO + 33H2 → C16H34 + 16H2O | 在 2 档温度与 2 档压力下用铁基催化剂（不损耗）将合成气与氢气费托合成为合成柴油和水，每批有 15% 概率副产 1 份合成蜡。合成柴油可直接驱动工程机械或调和为高性能燃油，合成蜡可加氢裂化增产柴油。
wax_cracking cat 140 128 32 advanced_zeolite_catalyst synthetic_wax m.hydrogen:100 - synthetic_diesel:180 | C32H66 + H2 → 2C16H34 | 在 3 档温度与 2 档压力下用分子筛催化剂（每 128 批需通氧再生）将合成蜡加氢裂化为 180 mB 合成柴油，把合成柴油和润滑油精制副产的长链蜡转化为可用燃油。
methanation cat 180 160 22 iron_catalyst - carbon_dioxide:200,m.hydrogen:800 - methane:180,v.water:300 | CO2 + 4H2 ⇌ CH4 + 2H2O | 在 2 档温度与 2 档压力下用铁基催化剂（不损耗）用氢气将二氧化碳还原为甲烷和水。甲烷可送去蒸汽重整调配富氢合成气，或在热解炉裂解制炭粉。
methane_reforming cat 180 176 31 oxide_catalyst - methane:180,m.steam:200 - syngas:320,m.hydrogen:300 | CH4 + H2O ⇌ CO + 3H2 | 在 3 档温度与 1 档压力下用复合氧化物催化剂（不损耗）将甲烷与水蒸气重整为 320 mB 合成气和 300 mB 独立氢气，适合把沼气或天然气转为富氢原料。
methane_pyrolysis pyro 180 192 00 - - methane:400 char_dust m.hydrogen:700 | CH4 → C + 2H2 | 甲烷在热解炉中缺氧受热裂解，得到 1 份炭粉和 700 mB 氢气。可在不排放二氧化碳的情况下把多余甲烷转为电极用炭和氢气。
methanol_oxidation cat 120 112 20 oxide_catalyst - methanol:200,m.oxygen:100 - formaldehyde:200,v.water:80 | 2CH3OH + O2 → 2HCHO + 2H2O | 在 2 档温度下用复合氧化物催化剂（不损耗）将甲醇部分氧化为甲醛溶液和清水。甲醛溶液是合成酚醛树脂与脲醛树脂的必需原料。
olefin_synthesis cat 180 144 21 advanced_zeolite_catalyst - methanol:400 - mixed_olefins:250,v.water:160 | 2CH3OH → C2H4 + 2H2O | 在 2 档温度与 1 档压力下用分子筛催化剂（每 128 批需再生）将甲醇转化为混合烯烃和清水。混合烯烃送入减压蒸馏器分离后，无需原油即可量产塑料和溶剂。
ecological_syngas cat 120 112 21 iron_catalyst - e.water_gas:800,m.hydrogen:400 - synthetic_diesel:620,v.water:250 | | 装有环保纪元时可在 2 档温度与 1 档压力下直接用环保纪元水煤气配氢合成 620 mB 合成柴油，铁基催化剂不损耗，省去煤粉气化和调配步骤且耗电更低。
natural_gas_feed still 100 80 00 - - e.natural_gas:1000 - methane:800,ethane:100,propane:50 | | 装有环保纪元时可在减压蒸馏器中低温分离环保纪元天然气，每批得到 800 mB 甲烷、100 mB 乙烷和 50 mB 丙烷，直接供给重整制氢和脱氢制烯烃。
""")

add("oils", """
oil_berry_press mix 100 48 00 - m.oil_berry:3 v.water:100 press_cake:2 vegetable_oil:500 | | 加水压榨机电纪元油浆果，每批产出 500 mB 植物油和 2 份油粕，是产油效率最高的农作物路线。植物油可制生物柴油、肥皂或润滑油，油粕可返田配肥或发酵制沼气。
seed_oil_press mix 130 56 00 - v.pumpkin_seeds:8 v.water:100 press_cake vegetable_oil:300 | | 加水压榨南瓜种子，产出 300 mB 植物油和 1 份油粕，方便尚未种植油浆果的农场直接启动油脂产线。
sunflower_oil mix 130 56 00 - v.sunflower:4 v.water:100 press_cake vegetable_oil:300 | | 加水压榨向日葵，产出 300 mB 植物油和 1 份油粕。油粕可直接与骨粉合成肥料，或送入搅拌溶解仓回收肥料与生物质。
starch_milling mill 90 24 00 - v.potato:4 - starch:2 - | | 在慢速研磨机中把马铃薯磨成淀粉。淀粉送入搅拌溶解仓酸水解制糖液，是农业制乙醇的起点。
cellulose_separation mix 140 64 00 - m.bio_chaff m.sodium_hydroxide:120 cellulose:2 m.biomass:300 | | 用氢氧化钠溶液从机电纪元生物质糠中分离出 2 份纤维素和 300 mB 生物质。纤维素可水解制糖或酯化制醋酸纤维薄膜，生物质送入机电纪元发酵机。
starch_hydrolysis mix 140 56 00 - starch m.hydrochloric_acid:60 - sugar_solution:400 | [C6H10O5]n + n H2O → n C6H12O6 | 在搅拌溶解仓中用少量盐酸将淀粉水解为 400 mB 糖液。下一步送入蒸发结晶炉浓缩得到葡萄糖晶体。
cellulose_hydrolysis mix 180 72 00 - cellulose m.sulfuric_acid:80 - sugar_solution:420 | [C6H10O5]n + n H2O → n C6H12O6 | 用少量硫酸将纤维素水解为 420 mB 糖液。纤维素结构比淀粉更稳定，因此耗时稍长，但单批糖液略多。
glucose_crystals evap 100 40 00 - - sugar_solution:400 glucose:2 v.water:200 | | 蒸发浓缩糖液得到 2 份葡萄糖晶体，同时回收 200 mB 冷凝水。葡萄糖送入催化反应池发酵制取乙醇。
ethanol_fermentation cat 160 48 00 - glucose:2 v.water:200 - m.ethanol:240,carbon_dioxide:200 | C6H12O6 → 2C2H5OH + 2CO2↑ | 葡萄糖在水中发酵生成 240 mB 机电纪元乙醇和 200 mB 二氧化碳。乙醇可直接发电，也可用于制取生物柴油和燃油添加剂，或用于合成乙酸乙酯与脱水制乙烯。
culture_ethanol cat 120 40 00 - glucose:2 e.culture_medium:80,v.water:200 - m.ethanol:300,carbon_dioxide:240 | | 装有环保纪元时加入培养液发酵葡萄糖，既缩短批次时间，又把每批乙醇产量从 240 mB 提高到 300 mB，并同步产出 240 mB 二氧化碳。
oil_hydrolysis cat 160 96 22 - - vegetable_oil:300,v.water:200 - fatty_acid:240,glycerol_solution:150 | C57H104O6 + 3H2O ⇌ 3C18H34O2 + C3H8O3 | 在 2 档温度与 2 档压力下将植物油加水分解为脂肪酸和粗甘油。脂肪酸可与甘油重新合成酯类润滑基础油，或加碱中和制皂。
saponification cat 120 80 10 - - vegetable_oil:300,m.sodium_hydroxide:200 soap:4 glycerol_solution:150 | C57H104O6 + 3NaOH → 3C18H33O2Na + C3H8O3 | 在 1 档温度下用氢氧化钠皂化植物油，产出 4 份脂肪酸钠皂和 150 mB 粗甘油。脂肪酸钠皂用于加重钻井泥浆、化学驱油剂和固体润滑块，粗甘油可蒸馏精制。
soap_recovery cat 80 48 00 - - fatty_acid:200,m.sodium_hydroxide:120 soap:3 v.water:60 | C18H34O2 + NaOH → C18H33O2Na + H2O | 用氢氧化钠中和游离脂肪酸，每批产出 3 份脂肪酸钠皂和 60 mB 清水。因原料不含甘油骨架，此步不副产粗甘油。
biodiesel_ethanol cat 160 96 11 - - vegetable_oil:300,m.ethanol:150,potassium_hydroxide:20 - biodiesel:360,glycerol_solution:150 | C57H104O6 + 3C2H5OH ⇌ 3C20H38O2 + C3H8O3 | 在 1 档温度与 1 档压力下，用乙醇和少量氢氧化钾溶液与植物油酯交换，产出 360 mB 生物柴油和 150 mB 粗甘油。三路液体输入需要安装流体罐扩展升级。
biodiesel_methanol cat 120 96 11 - - vegetable_oil:300,methanol:100,m.sodium_hydroxide:20 - biodiesel:330,glycerol_solution:150 | C57H104O6 + 3CH3OH ⇌ 3C19H36O2 + C3H8O3 | 在 1 档温度与 1 档压力下用甲醇和少量氢氧化钠溶液替代乙醇制取生物柴油，产出 330 mB 生物柴油和 150 mB 粗甘油，速度更快且同样需要流体罐扩展升级。
glycerol_distillation still 100 80 00 - - glycerol_solution:150 - glycerol:80,v.water:50 | | 在减压蒸馏器中精制粗甘油，得到 80 mB 纯甘油和 50 mB 清水。纯甘油用于配制导电银浆，或与脂肪酸合成酯类润滑基础油。
ester_lubricant cat 140 112 11 acid_catalyst - fatty_acid:240,glycerol:80 - ester_oil:260,v.water:80 | 3C18H34O2 + C3H8O3 ⇌ C57H104O6 + 3H2O | 在 1 档温度与 1 档压力下用固体酸催化剂（不损耗）将脂肪酸与甘油酯化，产出 260 mB 合成酯油和 80 mB 清水。下一步用活性炭净化即可得到不依赖石油的润滑油。
bio_lubricant cat 80 56 00 - activated_carbon ester_oil:240 - lubricant:220 | | 用活性炭吸附脱色净化合成酯油，产出 220 mB 润滑油，适合尚未开采原油时制备固体润滑块、轴承和液压缸。
oil_cake_recovery mix 80 32 00 - press_cake:2 v.water:400 m.fertilizer:2 m.biomass:250 | | 加水处理油粕，每批回收 2 份机电纪元肥料和 250 mB 生物质。生物质可送入机电纪元发酵机生产沼气和额外肥料。
grease_block mix 80 48 00 - soap lubricant:200 solid_lubricant:4 - | | 用脂肪酸钠皂稠化润滑油，制得 4 份固体润滑块。固体润滑块是制造自润滑轴承和液压缸的必需零件。
""")

add("petroleum", """
gas_cartridge mix 140 112 00 - m.steel_casing nitrogen:1000 gas_injector - | | 将 1000 mB 氮气充入机电纪元钢外壳，制成注气筒。油田减产后把注气筒投入抽油机可执行注气驱油，每片油田限用一次。
crude_distillation tower 240 192 00 - - crude_oil:3000 - naphtha:750,diesel_cut:1200,heavy_oil:950 | | 在原油初馏塔中将 3000 mB 原油常压分馏为 750 mB 石脑油、1200 mB 柴油馏分和 950 mB 重油。使用前需先搭好耐压外壳、精馏塔节与冷凝器组成的多方块塔体。
vacuum_distillation still 180 144 00 - - heavy_oil:950 - vacuum_gas_oil:450,lube_cut:250,residue:220 | | 在减压蒸馏器中降低压力分馏重油，得到 450 mB 减压瓦斯油、250 mB 润滑油馏分和 220 mB 渣油，分别用于加氢裂化、润滑油精制和铺路沥青。
diesel_hydrotreatment cat 180 160 22 advanced_metal_catalyst - diesel_cut:600,m.hydrogen:100 sulfur_cake diesel:560 | C16H32 + H2 → C16H34 | 在 2 档温度与 2 档压力下用负载型金属催化剂（每 128 批需再生）加氢精制柴油馏分，产出 560 mB 柴油和 1 份脱硫滤饼。柴油可用于车辆或继续调和高性能燃油，滤饼水洗过滤可回收硫粉。
sulfur_recycling filter 90 32 00 - - sulfur_suspension:300 m.sulfur_dust v.water:200 | | 过滤回收硫悬浊液得到机电纪元硫粉，并回收 200 mB 洗涤水返回前一步。硫粉可用于橡胶混炼或送回机电纪元制硫酸。
sulfur_wash mix 80 32 00 - sulfur_cake:2 v.water:350 - sulfur_suspension:300 | | 将 2 份柴油脱硫副产的脱硫滤饼加水打浆制成回收硫悬浊液，随后送入过滤机回收硫粉。
gas_oil_cracking cat 180 176 32 advanced_zeolite_catalyst - vacuum_gas_oil:450,m.hydrogen:100 - diesel:260,refinery_gas:100,cracked_naphtha:100 | C20H42 + H2 → C16H34 + C4H10 | 在 3 档温度与 2 档压力下用分子筛催化剂（每 128 批需再生）加氢裂化减压瓦斯油，产出 260 mB 柴油、100 mB 炼厂气和 100 mB 裂解轻油。三路流体输出需要安装流体罐扩展升级。
refinery_gas_separation still 120 112 00 - - refinery_gas:300 - methane:80,ethane:100,propane:90 | | 在减压蒸馏器中分离炼厂气，回收 80 mB 甲烷、100 mB 乙烷和 90 mB 丙烷。甲烷供蒸汽重整，乙烷和丙烷可脱氢制取乙烯与丙烯。
naphtha_cracking cat 180 144 30 advanced_zeolite_catalyst - naphtha:375,m.steam:120 - mixed_olefins:250,propane:100,refinery_gas:40 | C8H18 → C2H4 + C3H6 + C3H8 | 在 3 档温度下用分子筛催化剂（每 128 批需再生）加水蒸气裂解石脑油，产出 250 mB 混合烯烃、100 mB 丙烷和 40 mB 炼厂气。需要安装流体罐扩展升级以容纳三路流体输出。
lube_refining cat 100 112 21 advanced_metal_catalyst - lube_cut:240,m.hydrogen:80 synthetic_wax lubricant:200 | C18H36 + H2 → C18H38 | 在 2 档温度与 1 档压力下用负载型金属催化剂（每 128 批需再生）加氢精制润滑油馏分并脱蜡，产出 200 mB 润滑油和 1 份合成蜡。润滑油用于制固体润滑块，合成蜡可裂化制合成柴油。
coal_pitch_processing mix 100 64 00 - v.sand tar_pitch:120 pitch:3 - | | 把煤焦油分馏得到的煤沥青与沙子混合，产出 3 份沥青结合料，让没有油田的基地也能稳定合成沥青混合料铺路。
residue_processing mix 80 64 00 - v.sand residue:110 pitch:4 - | | 把减压蒸馏塔底的渣油与沙子混合，每批产出 4 份沥青结合料，耗时更短且产率高于煤沥青路线。
fuel_ether cat 120 96 12 acid_catalyst - isobutene:150,m.ethanol:100 - fuel_additive:200 | C4H8 + C2H5OH ⇌ C6H14O | 在 1 档温度与 2 档压力下用固体酸催化剂（不损耗）让异丁烯与乙醇加成，产出 200 mB 燃油添加剂，用于将柴油或合成柴油升级为高性能燃油。
premium_refining cat 160 144 22 advanced_metal_catalyst - diesel:500,fuel_additive:60 - premium_fuel:520 | CH3(CH2)14CH3 ⇌ CH3CH(CH3)(CH2)12CH3 | 在 2 档温度与 2 档压力下用负载型金属催化剂（每 128 批需再生）对柴油异构化并调入燃油添加剂，产出 520 mB 高性能燃油。高性能燃油发热量最高（每 mB 224 FE），适合重载工程机械和半流体发电。
premium_synthetic cat 160 144 22 advanced_metal_catalyst - synthetic_diesel:500,fuel_additive:60 - premium_fuel:500 | | 在 2 档温度与 2 档压力下用负载型金属催化剂（每 128 批需再生）将煤制合成柴油与燃油添加剂调和，产出 500 mB 高性能燃油，无油田时也能稳定供应车用高性能燃油。
renewable_diesel cat 180 168 22 advanced_metal_catalyst - biodiesel:500,m.hydrogen:200 - premium_fuel:440,methane:30,v.water:40 | C19H36O2 + 5H2 → C18H38 + CH4 + 2H2O | 在 2 档温度与 2 档压力下用负载型金属催化剂（每 128 批需再生）对生物柴油加氢脱氧，直接产出 440 mB 高性能燃油，并副产 30 mB 甲烷和 40 mB 水。需要安装流体罐扩展升级以容纳三路流体输出。
""")

add("organic", """
olefin_separation still 150 112 00 - - mixed_olefins:250 - ethylene:100,propylene:80,isobutene:50 | | 在减压蒸馏器中将混合烯烃按碳链长度分为 100 mB 乙烯、80 mB 丙烯和 50 mB 异丁烯，三路分别供应塑料聚合、异丙醇溶剂与燃油添加剂或有机玻璃。
light_oil_separation still 140 104 00 - - cracked_naphtha:200 - butadiene:60,para_xylene:60,mixed_olefins:60 | | 在减压蒸馏器中分离裂解轻油，每批产出 60 mB 丁二烯、60 mB 对二甲苯和 60 mB 混合烯烃，分别用于顺丁橡胶、聚酯树脂和烯烃单体分离。
ethanol_dehydration cat 100 80 20 acid_catalyst - m.ethanol:200 - ethylene:150,v.water:80 | C2H5OH → CH2=CH2 + H2O | 在 2 档温度下用固体酸催化剂（不损耗）使乙醇分子内脱水生成 150 mB 乙烯和 80 mB 清水，靠农业乙醇即可稳定供应聚乙烯和乙二醇产线。
ethene_hydration cat 120 96 22 acid_catalyst - ethylene:200,m.steam:200 - m.ethanol:160 | CH2=CH2 + H2O ⇌ C2H5OH | 在 2 档温度与 2 档压力下用固体酸催化剂（不损耗）让乙烯与水蒸气加成生成 160 mB 机电纪元乙醇，可用煤化工或炼油产出的乙烯反向补足乙醇。
ethane_dehydrogenation cat 140 128 30 oxide_catalyst - ethane:200 - ethylene:150,m.hydrogen:150 | C2H6 ⇌ C2H4 + H2 | 在 3 档高温下用复合氧化物催化剂（不损耗）使乙烷脱氢，产出 150 mB 乙烯和 150 mB 氢气。乙烯供聚合或烷基化，副产氢气可接回加氢精制。
propane_dehydrogenation cat 140 128 30 oxide_catalyst - propane:200 - propylene:150,m.hydrogen:150 | C3H8 ⇌ C3H6 + H2 | 在 3 档高温下用复合氧化物催化剂（不损耗）使丙烷脱氢，产出 150 mB 丙烯和 150 mB 氢气。丙烯用于聚丙烯绝缘件或水合制异丙醇。
ethyl_chloride cat 100 80 10 acid_catalyst - m.ethanol:200,m.hydrochloric_acid:200 - ethyl_chloride:150,v.water:100 | C2H5OH + HCl → C2H5Cl + H2O | 在 1 档温度下用固体酸催化剂（不损耗）让乙醇与盐酸反应生成 150 mB 氯乙烷和 100 mB 水。氯乙烷下一步经消去反应可补充乙烯并副产氯化钾。
alkene_elimination cat 120 96 10 - - ethyl_chloride:150,potassium_hydroxide:150,m.ethanol:80 potassium_chloride ethylene:120,m.ethanol:60 | C2H5Cl + KOH → C2H4 + KCl + H2O | 在 1 档温度下用氢氧化钾在乙醇介质中对氯乙烷消去氯化氢，产出 120 mB 乙烯、1 份氯化钾，并回收 60 mB 乙醇。三路液体输入需要安装流体罐扩展升级。
ethanol_oxidation cat 110 88 10 copper_catalyst - m.ethanol:200,m.oxygen:100 - acetaldehyde:170,v.water:90 | 2C2H5OH + O2 → 2CH3CHO + 2H2O | 在 1 档温度下用铜基催化剂（不损耗）将乙醇部分氧化为 170 mB 乙醛和 90 mB 水。下一步继续氧化乙醛即可合成乙酸。
aldehyde_oxidation cat 100 72 10 oxide_catalyst - acetaldehyde:170,m.oxygen:90 - acetic_acid:170 | 2CH3CHO + O2 → 2CH3COOH | 在 1 档温度下用复合氧化物催化剂（不损耗）将乙醛氧化为 170 mB 乙酸，相比木醋液精制可按需大规模量产乙酸，供制乙酸乙酯和醋酸纤维薄膜。
ethyl_acetate cat 140 96 11 acid_catalyst - acetic_acid:200,m.ethanol:200 - ethanoate:280,v.water:100 | CH3COOH + C2H5OH ⇌ CH3COOC2H5 + H2O | 在 1 档温度与 1 档压力下用固体酸催化剂（不损耗）将乙酸与乙醇酯化，产出 280 mB 乙酸乙酯和 100 mB 水。乙酸乙酯可直接清洗失活聚合催化剂，或与丙酮调配工业溶剂。
ester_hydrolysis cat 120 96 10 acid_catalyst - ethanoate:280,v.water:200 - acetic_acid:130,m.ethanol:130 | CH3COOC2H5 + H2O ⇌ CH3COOH + C2H5OH | 在 1 档温度下用固体酸催化剂（不损耗）加水逆向水解乙酸乙酯，把富余溶剂重新拆回 130 mB 乙酸和 130 mB 乙醇。
propylene_hydration cat 120 96 22 acid_catalyst - propylene:200,m.steam:160 - isopropanol:170 | CH3CH=CH2 + H2O ⇌ CH3CH(OH)CH3 | 在 2 档温度与 2 档压力下用固体酸催化剂（不损耗）让丙烯与水蒸气加成，生成 170 mB 异丙醇。下一步氧化异丙醇即可制取丙酮。
isopropanol_oxidation cat 100 96 10 copper_catalyst - isopropanol:170,m.oxygen:90 - acetone:150,v.water:80 | 2CH3CH(OH)CH3 + O2 → 2CH3COCH3 + 2H2O | 在 1 档温度下用铜基催化剂（不损耗）氧化异丙醇，得到 150 mB 丙酮和 80 mB 水。丙酮下一步与乙酸乙酯调配工业溶剂。
solvent_blend cat 60 48 00 - - acetone:150,ethanoate:100 - industrial_solvent:250 | | 按比例调和 150 mB 丙酮和 100 mB 乙酸乙酯，得到 250 mB 工业溶剂。工业溶剂用于树脂浸渍和镍钴分离，也用于铱富集与锂电芯辅料包配制。
benzene_alkylation cat 160 112 22 advanced_zeolite_catalyst - benzene:160,ethylene:100 - ethylbenzene:220 | C6H6 + CH2=CH2 → C6H5CH2CH3 | 在 2 档温度与 2 档压力下用分子筛催化剂（每 128 批需再生）让苯与乙烯烷基化，产出 220 mB 乙苯。下一步脱氢即可制得苯乙烯。
styrene_synthesis cat 180 136 30 iron_catalyst - ethylbenzene:220 - styrene:190,m.hydrogen:80 | C6H5CH2CH3 ⇌ C6H5CH=CH2 + H2 | 在 3 档高温下用铁基催化剂（不损耗）使乙苯侧链脱氢，产出 190 mB 苯乙烯和 80 mB 氢气。苯乙烯聚合后可制刚性绝缘件，氢气可回精制产线。
glycol_synthesis cat 160 128 22 advanced_metal_catalyst - ethylene:200,m.oxygen:100,v.water:200 - ethylene_glycol:300 | 2C2H4 + O2 + 2H2O → 2C2H6O2 | 在 2 档温度与 2 档压力下用负载型金属催化剂（每 128 批需再生）将乙烯氧化并水合为 300 mB 乙二醇，供下一步与对二甲苯氧化产物缩聚制聚酯树脂。三路液体输入需要安装流体罐扩展升级。
xylene_oxidation cat 180 144 22 oxide_catalyst - para_xylene:180,m.oxygen:450 terephthalic_acid:3 v.water:140 | C6H4(CH3)2 + 3O2 → C6H4(COOH)2 + 2H2O | 在 2 档温度与 2 档压力下用复合氧化物催化剂（不损耗）将对二甲苯氧化为 3 份对苯二甲酸和 140 mB 水。对苯二甲酸与乙二醇缩聚即可制取聚酯树脂。
methacrylic_synthesis cat 160 136 21 oxide_catalyst - isobutene:150,m.oxygen:225 - acrylic_acid:130,v.water:80 | 2C4H8 + 3O2 → 2C4H6O2 + 2H2O | 在 2 档温度与 1 档压力下用复合氧化物催化剂（不损耗）选择氧化异丁烯，制得 130 mB 甲基丙烯酸和 80 mB 水。下一步与甲醇酯化制透明树脂单体。
methyl_methacrylate cat 120 96 11 acid_catalyst - acrylic_acid:130,methanol:100 - acrylate:180,v.water:60 | C4H6O2 + CH3OH ⇌ C5H8O2 + H2O | 在 1 档温度与 1 档压力下用固体酸催化剂（不损耗）将甲基丙烯酸与甲醇酯化，产出 180 mB 甲基丙烯酸甲酯和 60 mB 水。该单体聚合后可制透明面罩用有机玻璃。
""")

add("polymer", """
ethylene_polymerization cat 180 144 12 advanced_polymer_catalyst - ethylene:300 polyethylene:3 - | n CH2=CH2 → [-CH2-CH2-]n | 在 1 档温度与 2 档压力下用聚合催化剂（每 128 批需用乙酸乙酯清洗再生）将乙烯加聚为 3 份聚乙烯树脂。聚乙烯可压制防腐内衬，也用于合成化学驱油剂。
propylene_polymerization cat 180 144 12 advanced_polymer_catalyst - propylene:300 polypropylene:3 - | n CH2=CHCH3 → [-CH2-CH(CH3)-]n | 在 1 档温度与 2 档压力下用聚合催化剂（每 128 批需再生）将丙烯加聚为 3 份聚丙烯树脂。聚丙烯送入高分子材料塑形机可批量注塑绝缘件。
styrene_polymerization cat 150 112 11 advanced_polymer_catalyst - styrene:180 polystyrene:2 - | n CH2=CHC6H5 → [-CH2-CH(C6H5)-]n | 在 1 档温度与 1 档压力下用聚合催化剂（每 128 批需再生）将苯乙烯加聚为 2 份聚苯乙烯，送入高分子材料塑形机可压制刚性绝缘件。
acrylic_polymerization cat 160 128 11 advanced_polymer_catalyst - acrylate:180 acrylic:2 - | n CH2=C(CH3)COOCH3 → [-CH2-C(CH3)(COOCH3)-]n | 在 1 档温度与 1 档压力下用聚合催化剂（每 128 批需再生）将甲基丙烯酸甲酯加聚为 2 份透明丙烯酸树脂。下一步压制成工程头盔所需的透明面罩。
butadiene_polymerization cat 160 128 12 advanced_polymer_catalyst - butadiene:120 polybutadiene:2 - | n CH2=CH-CH=CH2 → [-CH2-CH=CH-CH2-]n | 在 1 档温度与 2 档压力下用聚合催化剂（每 128 批需再生）将丁二烯加聚为 2 份顺丁橡胶。主链保留的双键便于下一步加硫混炼交联。
pet_synthesis cat 200 160 20 oxide_catalyst terephthalic_acid:2 ethylene_glycol:200 polyester:4 v.water:120 | n C8H6O4 + n C2H6O2 → [C10H8O4]n + 2n H2O | 在 2 档温度下用复合氧化物催化剂（不损耗）将对苯二甲酸与乙二醇缩聚，产出 4 份聚酯树脂和 120 mB 水。聚酯树脂送入高分子材料塑形机纺丝编织成高强纤维带。
phenolic_condensation cat 170 128 11 acid_catalyst - phenol:120,formaldehyde:120 phenolic:3 v.water:80 | n C6H5OH + n HCHO → [C6H3(OH)CH2]n + n H2O | 在 1 档温度与 1 档压力下用固体酸催化剂（不损耗）将苯酚与甲醛溶液缩聚，产出 3 份酚醛树脂和 80 mB 水。酚醛树脂可与高强纤维带、碳纤维和醋酸纤维薄膜合成酚醛层材，无需溶剂即可压板。
urea_condensation cat 140 104 10 acid_catalyst urea:2 formaldehyde:150 urea_resin:3 v.water:100 | n CO(NH2)2 + n HCHO → [-NH-CO-NH-CH2-]n + n H2O | 在 1 档温度下用固体酸催化剂（不损耗）将尿素与甲醛溶液缩聚，产出 3 份脲醛树脂和 100 mB 水。脲醛树脂用于合成脲醛树脂层材，浸渍层压后可产出更多复合板。
acetate_esterification cat 140 112 10 acid_catalyst cellulose:2 acetic_acid:180 acetate_film:3 v.water:60 | [C6H10O5]n + 2n CH3COOH ⇌ [C10H14O7]n + 2n H2O | 在 1 档温度下用固体酸催化剂（不损耗）将纤维素与乙酸酯化制膜，产出 3 份醋酸纤维薄膜和 60 mB 水。薄膜用于合成脲醛树脂层材和酚醛层材。
rubber_blending cat 120 96 10 - polybutadiene,m.rubber,m.sulfur_dust - rubber_compound:4 - | | 在 1 档温度下把顺丁橡胶、机电纪元天然橡胶和硫粉混炼成 4 份混炼橡胶。下一步送入热解炉加热硫化交联。
rubber_crosslinking pyro 120 96 00 - rubber_compound - elastomer - | | 在热解炉中加热混炼橡胶，通过含硫交联键将其固化为耐磨合成弹性体。下一步送入高分子材料塑形机可压制 3 个弹性密封件。
elastomer_molding press 100 80 00 - elastomer - seal:3 - | | 在高分子材料塑形机中把合成弹性体压制成 3 个弹性密封件，用于制造液压缸与自润滑轴承，也用于定量移液器和磁力工程靴。
rubber_seal press 140 80 00 - m.reinforced_rubber:2 - seal - | | 用 2 份机电纪元强化橡胶在高分子材料塑形机中直接压制 1 个弹性密封件，适合前期尚未建立顺丁橡胶产线时应急起步。
lining_molding press 100 80 00 - polyethylene - lining:2 - | | 在高分子材料塑形机中把聚乙烯树脂成型为 2 份防腐内衬，用于制造并联反应室和定量移液器。
insulator_molding press 100 80 00 - polypropylene - insulator:3 - | | 在高分子材料塑形机中把聚丙烯树脂注塑成 3 个绝缘件，供发动机、动力电池组以及工程装甲等机电部件使用。
rigid_insulator press 90 72 00 - polystyrene - insulator:2 - | | 在高分子材料塑形机中把聚苯乙烯压制成 2 个绝缘件，让煤焦油轻油路线产出的苯乙烯也能直接供应绝缘部件。
visor_forming press 120 88 00 - acrylic - visor:2 - | | 在高分子材料塑形机中将透明丙烯酸树脂压制成 2 个透明面罩，用于合成智能工程头盔。
fiber_spinning press 120 88 00 - polyester - woven_fiber:2 - | | 在高分子材料塑形机中把聚酯树脂熔融纺丝并编织为 2 份高强纤维带，用于合成脲醛树脂层材和酚醛层材。
resin_impregnation mix 140 88 00 - resin_fabric industrial_solvent:100 resin_prepreg - | | 在搅拌溶解仓中用 100 mB 工业溶剂浸润脲醛树脂层材，制得树脂预浸料。送入高分子材料塑形机即可层压成 3 块纤维增强复合板。
lamination press 160 112 00 - resin_prepreg - composite_plate:3 - | | 在高分子材料塑形机中加压固化树脂预浸料，产出 3 块纤维增强复合板，用于制造盾构管片与动力电池组，也用于工程装甲和多方块装配器。
phenolic_lamination press 180 128 00 - phenolic_sheet - composite_plate:2 - | | 在高分子材料塑形机中直接层压酚醛层材，每批产出 2 块纤维增强复合板。产量略低于预浸料路线，但不需要消耗工业溶剂。
""")

# Multi-tray production and optional feeds. These supplement the short
# routes above. Each line changes the cost, coproduct or available operation.
add("nitrogen", """
granulated_fertilizer cat 160 112 10 - nitrogen_fertilizer,phosphate_fertilizer,potash_fertilizer,press_cake,chalk,m.gypsum_dust v.water:250 compound_fertilizer:7 v.water:80 | | 在 1 档温度下将氮肥、磷肥和钾肥与油粕、沉淀碳酸钙和石膏粉加水造粒，每批产出 7 份复合肥和 80 mB 回收水，比工作台合成的 4 份多出 3 份。六种固体输入需要安装物体托盘升级。
culture_granulation cat 120 88 10 - nitrogen_fertilizer,phosphate_fertilizer,potash_fertilizer,press_cake,chalk,m.gypsum_dust e.culture_medium:100 compound_fertilizer:8 - | | 装有环保纪元时用培养液替代清水进行六料造粒（1 档温度，需安装物体托盘升级），单批更快且复合肥产量从 7 份提高到 8 份。
""")
add("specialty", """
alloy_sorting cat 200 192 21 advanced_metal_catalyst titanomagnetite,rare_earth_ore,pyrolusite,argentite,apatite_ore,char_dust m.oxygen:400,v.water:750 iron_oxide,rare_earth_concentrate:2,pyrolusite_powder:2,silver_concentrate:2,phosphate_rock,vanadium_oxide titanium_slurry:500,gypsum_slurry:150 | | 在 2 档温度与 1 档压力下用负载型金属催化剂（每 128 批需再生）一次联选五种矿石与炭粉，六格输出槽分收六种精矿与氧化物，同时排出含钛细粒浆和石膏悬浊液。需要安装物体托盘升级，适合用一套紧凑产线替代多条单矿产线。
titanium_filtration filter 100 64 00 - - titanium_slurry:500 titanium_dioxide:2 v.water:300 | | 过滤多矿联合选别产出的含钛细粒浆，截留 2 份二氧化钛并回收 300 mB 循环水。二氧化钛用于制钛锭或聚合催化剂。
culture_rare_earth cat 120 80 00 - rare_earth_concentrate:2 m.hydrochloric_acid:400,e.culture_medium:100 - rare_earth_slurry:650 | | 装有环保纪元时用培养液辅助浸取稀土精矿，每批盐酸用量从 600 mB 降至 400 mB 且耗时更短，产出的稀土矿浆和后续重晶石回收不变。
""")
add("salts", """
culture_ash_wash mix 80 20 00 - plant_ash:2 e.culture_medium:250 - ash_slurry:600 | | 装有环保纪元时用 250 mB 培养液代替 500 mB 清水浸取草木灰，单批产出 600 mB 草木灰浸出浆（比水洗多 100 mB），连续处理可额外多收钾盐。
""")
add("oils", """
oil_cake_digestion mix 110 48 00 - press_cake:2 e.culture_medium:200 m.fertilizer:3 m.biogas:480 | | 装有环保纪元时用培养液直接厌氧消化油粕，每批产出 3 份机电纪元肥料和 480 mB 沼气，跳过生物质中间发酵步骤。沼气可送减压蒸馏器提纯为甲烷和二氧化碳。
solvent_recovery cat 80 64 00 - resin_fabric industrial_solvent:100,e.culture_medium:100 resin_prepreg industrial_solvent:40 | | 装有环保纪元时在树脂浸渍中加入培养液辅助分层，制成树脂预浸料的同时回收 40 mB 工业溶剂，降低复合板产线的溶剂净消耗。
""")
add("mineral", """
tailings_binding cat 110 64 10 - spent_tailings:3,pitch,v.gravel e.culture_medium:120 asphalt_mix:20 - | | 装有环保纪元时在 1 档温度下用培养液把 3 份贫化尾渣、1 份沥青结合料和 1 份沙砾湿法制粒，单批产出 20 份沥青混合料，比工作台配方更省结合料。
""")
add("biomass", """
waste_heat_activation pyro 130 48 00 - char_residue:2 e.water_gas:200 activated_carbon carbon_monoxide:80 | | 装有环保纪元时在热解炉中用水煤气活化浸取炭渣，无需外部水蒸气且耗电更低，产出 1 份活性炭并回收 80 mB 一氧化碳。
""")

# Preserve the existing process order and append the interop expansion.
import linkage
