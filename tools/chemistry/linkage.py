"""New mineral and materials routes. Host machine recipes live in the host overlay."""
from model import add


add("specialty", """
spodumene_milling mill 180 28 00 - spodumene - spodumene_concentrate - | | 在慢速研磨机中将 1 块锂辉石矿磨成 1 份锂辉石精矿。后续制碳酸锂电池正极和电解金属锂都从这批精矿起步。
spodumene_activation pyro 180 112 00 - spodumene_concentrate - activated_spodumene - | | 在热解炉中高温焙烧锂辉石精矿，转变其晶体结构得到活化锂辉石，使其能在下一步顺利被硫酸浸出。
lithium_leaching mix 180 96 00 - activated_spodumene m.sulfuric_acid:300 aluminosilicate_slag lithium_leachate:500 | | 用硫酸浸取活化锂辉石，把锂溶入 500 mB 含锂浸出液，剩余固相分出为铝硅渣。浸出液下一步送过滤机，铝硅渣可磨成贫化尾渣作建材。
lithium_filtration filter 100 48 00 - - lithium_leachate:500 spent_tailings purified_lithium_liquor:400 | | 过滤含锂浸出液去除悬浮脉石，得到 400 mB 净锂液和 1 份贫化尾渣。净锂液送搅拌溶解仓加纯碱沉淀碳酸锂。
lithium_precipitation mix 120 64 00 - soda_ash purified_lithium_liquor:400 lithium_carbonate sodium_sulfate_liquor:300 | Li2SO4 + Na2CO3 → Li2CO3↓ + Na2SO4 | 用纯碱从净锂液中沉淀出 1 份碳酸锂，并产出 300 mB 硫酸钠母液。碳酸锂优先供应磷酸铁锂和三元正极以及锂电芯辅料包，硫酸钠母液送蒸发结晶炉回收硫酸钠粉。
aluminosilicate_milling mill 80 16 00 - aluminosilicate_slag - spent_tailings - | | 将提锂剩下的铝硅渣磨成贫化尾渣，可用于合成沥青混合料和盾构管片。渣中已无剩余锂可提取。
lithium_chlorination cat 140 112 11 - lithium_carbonate m.hydrochloric_acid:300 - lithium_chloride_solution:400,carbon_dioxide:100 | Li2CO3 + 2HCl → 2LiCl + H2O + CO2↑ | 在 1 档温度与 1 档压力下用盐酸将碳酸锂转化为氯化锂溶液并副产二氧化碳。只在需要机电纪元锂粉时才走此支线，转化的碳酸锂不能再用于电池正极。
lithium_crystallization evap 120 64 00 - - lithium_chloride_solution:400 hydrated_lithium_chloride v.water:200 | | 蒸发氯化锂溶液得到水合氯化锂并回收 200 mB 冷凝水。水合盐仍含结晶水，必须先送热解炉脱水才能入熔融电解池。
lithium_drying pyro 120 96 00 - hydrated_lithium_chloride - dry_lithium_charge v.water:50 | | 在热解炉中脱去水合氯化锂的结晶水，得到无水锂盐炉料和 50 mB 冷凝水。熔融电解池只接受干燥后的无水炉料。
lithium_electrolysis melt 260 256 00 - dry_lithium_charge molten_flux:500 m.lithium_dust m.chlorine:100,molten_flux:400 | 2LiCl → 2Li + Cl2↑ | 在熔融电解池中电解无水锂盐炉料，产出 1 份机电纪元锂粉、100 mB 氯气，并回收 400 mB 熔盐介质（每批需补 100 mB）。氯气可用于蚀刻液再生或制碘。
sphalerite_milling mill 180 28 00 - sphalerite - sphalerite_concentrate - | | 将 1 块闪锌矿磨成 1 份闪锌精矿，作为锌冶炼的起点，为锰碱电芯提供锌锭。
sphalerite_roasting pyro 180 112 00 - sphalerite_concentrate m.oxygen:300 zinc_calcine m.sulfur_dioxide:200 | 2ZnS + 3O2 → 2ZnO + 2SO2↑ | 在热解炉中通氧焙烧闪锌精矿，把硫化锌转化为含锌焙砂（氧化锌）并放出 200 mB 二氧化硫。焙砂下一步酸浸，二氧化硫送去制硫酸。
zinc_leaching mix 180 96 00 - zinc_calcine m.hydrochloric_acid:600 spent_tailings zinc_leachate:700 | ZnO + 2HCl → ZnCl2 + H2O | 用盐酸浸取含锌焙砂，得到 700 mB 含锌浸出液和 1 份贫化尾渣。浸出液送过滤机除杂，尾渣可留作建材。
zinc_filtration filter 100 48 00 - - zinc_leachate:700 spent_tailings purified_zinc_liquor:600 | | 过滤含锌浸出液除去细渣，得到 600 mB 净锌液和 1 份贫化尾渣。净锌液下一步送入蒸发结晶炉。
zinc_crystallization evap 120 64 00 - - purified_zinc_liquor:600 hydrated_zinc_salt v.water:350 | | 蒸发净锌液回收 350 mB 冷凝水，得到水合锌盐。水合盐需再经热解炉脱水后才能进入熔融电解池。
zinc_drying pyro 120 96 00 - hydrated_zinc_salt - dry_zinc_charge v.water:50 | | 在热解炉中脱去水合锌盐的结晶水，制成无水锌盐炉料并回收 50 mB 冷凝水，避免含水氯化锌进入熔融电解池。
zinc_electrolysis melt 240 224 00 - dry_zinc_charge molten_flux:500 zinc_ingot:4 m.chlorine:200,molten_flux:400 | ZnCl2 → Zn + Cl2↑ | 在熔融电解池中电解无水锌盐炉料，每批产出 4 锭锌、200 mB 氯气并回收 400 mB 熔盐介质。锌锭与二氧化锰精粉、炭粉合成未注液锰碱电芯组。
manganese_cell_filling mix 80 32 00 - dry_manganese_pack potassium_hydroxide:100 manganese_cell:2 - | | 在搅拌溶解仓中向未注液锰碱电芯组注入 100 mB 氢氧化钾溶液，每批封装 2 枚锰碱电芯。锰碱电芯用于制造石油勘探仪、多方块装配器和机电纪元一次性电池。
""")

add("specialty", """
nickel_copper_milling mill 180 28 00 - nickel_copper_sulfide - nickel_copper_concentrate - | | 将 1 块镍铜硫化矿磨成 1 份专用镍铜精矿。后续每一块矿可稳定分离出 4 锭镍、1 锭铜，以及伴生钴和铂族原料。
nickel_copper_roasting pyro 200 128 00 - nickel_copper_concentrate m.oxygen:600 nickel_copper_calcine m.sulfur_dioxide:400 | | 在热解炉中通氧焙烧镍铜精矿，制得镍铜焙砂并放出 400 mB 二氧化硫。焙砂下一步酸浸分离金属，二氧化硫送去制硫酸。
nickel_copper_leaching mix 180 96 00 - nickel_copper_calcine m.sulfuric_acid:700 pgm_filter_cake nickel_copper_leachate:1000 | | 用硫酸浸取镍铜焙砂，镍、铜和钴进入 1000 mB 镍铜钴浸出液，不溶的铂族组分留在含铂族滤饼中。液相送催化反应池先分铜，滤饼单独送去回收铂族残渣。
mixed_copper_recovery cat 160 144 22 copper_catalyst - nickel_copper_leachate:1000,m.hydrogen:200 v.copper_ingot nickel_cobalt_liquor:800,m.sulfuric_acid:100 | CuSO4 + H2 → Cu + H2SO4 | 在 2 档温度与 2 档压力下用铜基催化剂（不损耗）加氢还原镍铜钴浸出液，先析出 1 锭铜和 100 mB 回收硫酸，留下 800 mB 镍钴液送下一步分离。
nickel_cobalt_separation cat 180 128 11 - - nickel_cobalt_liquor:800,industrial_solvent:100 - nickel_rich_liquor:600,cobalt_mother_liquor:200 | | 在 1 档温度与 1 档压力下用 100 mB 工业溶剂萃取分离镍钴液，得到 600 mB 镍富液和 200 mB 含钴母液。镍富液去氢还原制镍锭，含钴母液去加碱沉钴。
nickel_reduction cat 200 176 22 iron_catalyst - nickel_rich_liquor:600,m.hydrogen:600 nickel_ingot:4 m.sulfuric_acid:100 | NiSO4 + H2 → Ni + H2SO4 | 在 2 档温度与 2 档压力下用铁基催化剂（不损耗）加氢还原镍富液，每批产出 4 锭镍并回收 100 mB 硫酸。镍锭用于配制三元正极前驱体，硫酸接回上游浸出。
cobalt_precipitation cat 120 112 22 - - cobalt_mother_liquor:200,m.sodium_hydroxide:100 cobalt_precipitate:1:10000:1:1250 sodium_sulfate_liquor:100 | CoSO4 + 2NaOH → Co(OH)2↓ + Na2SO4 | 在 2 档温度与 2 档压力下用氢氧化钠沉淀含钴母液，每批固定产出 1 份含钴沉淀与 100 mB 硫酸钠母液，在推荐档位下另有 12.5% 概率多产 1 份沉淀（调高压力至 3 档可略微提高额外概率）。攒够 8 份沉淀送热解炉焙烧，每 3 批硫酸钠母液够结晶 1 次。
pgm_recovery cat 120 112 22 - pgm_filter_cake v.water:200 pgm_residue:1:10000:1:625,spent_tailings - | | 在 2 档温度与 2 档压力下加水洗选含铂族滤饼，每批固定产出 1 份铂族残渣和 1 份贫化尾渣，推荐档位下另有 6.25% 概率多产 1 份残渣（调高压力至 3 档可略微提高额外概率）。攒够 32 份残渣可富集为含铱炉料。
cobalt_calcination pyro 180 144 00 - cobalt_precipitate:8 - cobalt_oxide v.water:100 | Co(OH)2 → CoO + H2O | 在热解炉中把 8 份含钴沉淀脱水焙烧成 1 份钴氧化物原料，并回收 100 mB 冷凝水。钴氧化物用于合成三元正极前驱体。
iridium_concentration cat 220 176 22 advanced_metal_catalyst pgm_residue:32 industrial_solvent:200 iridium_charge,spent_tailings - | | 在 2 档温度与 2 档压力下用工业溶剂和负载型金属催化剂（每 128 批需再生）将 32 份铂族残渣富集为 1 份含铱炉料和 1 份贫化尾渣。此步为固定收料，无概率波动。
iridium_refining melt 260 256 00 - iridium_charge molten_flux:500 m.iridium_shard molten_flux:400 | | 在熔融电解池中电解 1 份含铱炉料，固定产出 1 枚机电纪元铱碎片并回收 400 mB 熔盐介质（每批需补 100 mB）。铱碎片用于合成三元锂电池或压缩为铱矿石。
lfp_precursor cat 140 112 11 - m.iron_dust:2,lithium_carbonate phosphoric_acid:250 lfp_precursor carbon_dioxide:100 | | 在 1 档温度与 1 档压力下将铁粉、碳酸锂与磷酸混合反应，产出 1 份磷酸铁锂前驱体和 100 mB 二氧化碳。前驱体下一步送热解炉烧结成正极。
lfp_sintering pyro 180 144 00 - lfp_precursor - lfp_cathode:2 - | | 在热解炉中烧结 1 份磷酸铁锂前驱体，产出 2 片磷酸铁锂正极，正好满足组装 1 块机电纪元磷酸铁锂电池的需求。
nmc_precursor cat 200 176 22 - nickel_ingot,manganese_ingot,cobalt_oxide,lithium_carbonate m.oxygen:300 nmc_precursor carbon_dioxide:100 | | 在 2 档温度与 2 档压力下通氧混合镍锭、锰锭、钴氧化物原料和碳酸锂，产出 1 份三元混合前驱体和 100 mB 二氧化碳。下一步送热解炉通氧烧结。
nmc_sintering pyro 240 192 00 - nmc_precursor m.oxygen:100 nmc_cathode:2 - | | 在热解炉中通入 100 mB 氧气烧结三元混合前驱体，得到 2 片镍锰钴正极，可将 1 块机电纪元磷酸铁锂电池升级为三元锂电池。
lithium_cell_kit cat 140 112 11 - lithium_carbonate,battery_separator:4 industrial_solvent:200 lithium_cell_kit:4 - | | 在 1 档温度与 1 档压力下用碳酸锂、4 份电池隔板和 200 mB 工业溶剂配制 4 份锂电芯辅料包。每块机电纪元磷酸铁锂电池消耗 1 份，这一批刚好够做 4 块电池。
""")

add("inorganic", """
vanadium_oxidation cat 60 144 21 vanadium_catalyst - m.sulfur_dioxide:200,m.oxygen:100 - m.sulfur_trioxide:200 | 2SO2 + O2 ⇌ 2SO3 | 在 2 档温度与 1 档压力下用钒系催化剂（不损耗）催化氧化二氧化硫，快速得到 200 mB 机电纪元三氧化硫，比机电纪元加热化学反应池更省电快捷。三氧化硫送入机电纪元常温化学反应池吸收制硫酸。
sulfate_crystallization evap 120 64 00 - - sodium_sulfate_liquor:300 m.sodium_sulfate_dust v.water:200 | | 蒸发硫酸钠母液回收机电纪元硫酸钠粉和 200 mB 冷凝水。提锂、提钴以及机电纪元中和反应产生的硫酸钠母液都可合流至此，每 3 批沉钴母液刚好凑齐 1 批 300 mB 进料。
ferric_etchant cat 120 96 10 - iron_oxide m.hydrochloric_acid:600 - ferric_etchant:800 | Fe2O3 + 6HCl → 2FeCl3 + 3H2O | 在 1 档温度下用盐酸溶解氧化铁，配制 800 mB 三氯化铁蚀刻液。氧化铁可来自赤泥洗选或钒钛磁铁矿焙烧，蚀刻液送入机电纪元加热化学反应池蚀刻覆铜基板。
etchant_copper_recovery cat 120 96 10 - m.iron_dust spent_etchant:400 m.small_copper_dust:2 ferrous_liquor:400 | Fe + CuCl2 → FeCl2 + Cu | 在 1 档温度下向 400 mB 废蚀刻液投入铁粉，利用铁置换出 2 份小撮铜粉，并得到 400 mB 含亚铁离子废液。小撮铜粉 9 份可压成 1 份铜粉，废液送下一步通氯再生。
etchant_regeneration cat 140 112 11 - - ferrous_liquor:400,m.chlorine:100 - ferric_etchant:300,saline_wastewater:100 | 2FeCl2 + Cl2 → 2FeCl3 | 在 1 档温度与 1 档压力下通氯气氧化含亚铁离子废液，回收 300 mB 三氯化铁蚀刻液并排出 100 mB 含盐废水。每批净损 100 mB 蚀刻液需另行补充，废水送含盐废水处理。
wastewater_treatment cat 80 48 00 - - saline_wastewater:100,m.sodium_hydroxide:50 - v.water:50 | | 用 50 mB 氢氧化钠溶液中和处理 100 mB 含盐废水，安全处置蚀刻液再生、钢板酸洗和海带提碘产生的废液，并回收 50 mB 清水。
""")
add("biomass", """
pulp_washing filter 90 48 00 - - paper_pulp:1000 washed_fiber:4 v.water:600 | | 过滤机电纪元制浆产出的 1000 mB 纸浆，得到 4 份洗净纸纤维并回收 600 mB 循环水。把 4 份洗净纸纤维送入机电纪元压缩机即可压成 12 张纸。
pulp_char pyro 140 48 00 - wood_residue:4 - char_dust - | | 在热解炉中炭化 4 份制浆副产的木质残渣，回收 1 份炭粉，可用于配制高炉含碳铁料或压制电极。
biogas_purification still 90 64 00 - - m.biogas:250 - methane:180,carbon_dioxide:70 | | 在减压蒸馏器中提纯 250 mB 机电纪元沼气，分离出 180 mB 甲烷和 70 mB 二氧化碳。甲烷送蒸汽重整制氢和合成气，二氧化碳可送制碱线。
""")
add("coal", """
syngas_separation still 100 80 00 - - syngas:400 - carbon_monoxide:200,m.hydrogen:200 | | 在减压蒸馏器中把 400 mB 合成气等体积拆分为 200 mB 一氧化碳和 200 mB 氢气，总气量不变。需要额外氢气时，可将分出的一氧化碳送入水煤气变换工序。
crude_spinning_pitch pyro 160 64 00 - - coal_tar:600 spinning_pitch - | | 在热解炉中直接提浓 600 mB 煤焦油得到 1 份可纺沥青，适合前期未建分馏线时应急制碳纤维。下一步在机电纪元金属成型机中挤压成沥青原丝。
refined_spinning_pitch pyro 140 96 00 - - tar_pitch:120 spinning_pitch:3 - | | 在热解炉中处理煤焦油分馏得到的 120 mB 煤沥青，每批产出 3 份可纺沥青，产出高于直接提浓煤焦油。用于纺丝的煤沥青与铺路结合料共用来源，注意合理分配。
pitch_carbonization pyro 180 96 00 - pitch_fiber - m.carbon_fibre - | | 在热解炉中将沥青原丝稳定化并炭化为 1 份机电纪元粗制碳纤维。2 份粗制碳纤维可合成碳纤维网，再压缩为碳板，也可用于制作复合层材。
""")
