"""New mineral and materials routes. Host machine recipes live in the host overlay."""
from model import add


add("specialty", """
spodumene_milling mill 180 28 00 - spodumene - spodumene_concentrate - | | 一块锂辉石矿磨成一份精矿。锂盐和金属锂从同一批精矿分流。
spodumene_activation pyro 180 112 00 - spodumene_concentrate - activated_spodumene - | | 加热改变锂辉石的晶体结构，使后续浸取更容易。
lithium_leaching mix 180 96 00 - activated_spodumene m.sulfuric_acid:300 aluminosilicate_slag lithium_leachate:500 | | 将活化矿物中的锂转入硫酸盐溶液。留下的铝硅渣可磨成建材填料。
lithium_filtration filter 100 48 00 - - lithium_leachate:500 spent_tailings purified_lithium_liquor:400 | | 滤去悬浮的脉石，含锂的硫酸盐留在滤液中。
lithium_precipitation mix 120 64 00 - soda_ash purified_lithium_liquor:400 lithium_carbonate sodium_sulfate_liquor:300 | Li2SO4 + Na2CO3 → Li2CO3↓ + Na2SO4 | 纯碱使碳酸锂析出。做电池时把碳酸锂留给正极和电芯辅料，母液送去结晶。
aluminosilicate_milling mill 80 16 00 - aluminosilicate_slag - spent_tailings - | | 磨细后的铝硅渣可作沥青混合料和盾构管片填料，不能再提取锂。
lithium_chlorination cat 140 112 11 - lithium_carbonate m.hydrochloric_acid:300 - lithium_chloride_solution:400,carbon_dioxide:100 | Li2CO3 + 2HCl → 2LiCl + H2O + CO2↑ | 需要金属锂时才把碳酸锂转为氯化锂。此处消耗的锂盐不能再用于正极。
lithium_crystallization evap 120 64 00 - - lithium_chloride_solution:400 hydrated_lithium_chloride v.water:200 | | 蒸发部分水后得到仍含结晶水的锂盐。剩余水分在下一步除去。
lithium_drying pyro 120 96 00 - hydrated_lithium_chloride - dry_lithium_charge v.water:50 | | 游戏将盐的精制和脱水合为一批。熔融电解池只接收无水炉料。
lithium_electrolysis melt 260 256 00 - dry_lithium_charge molten_flux:500 m.lithium_dust m.chlorine:100,molten_flux:400 | 2LiCl → 2Li + Cl2↑ | 熔盐中的锂离子得电子，氯离子失电子。机电纪元的锂粉供原有设备使用。
sphalerite_milling mill 180 28 00 - sphalerite - sphalerite_concentrate - | | 一块闪锌矿磨成一份精矿，供锰碱电芯制锌。
sphalerite_roasting pyro 180 112 00 - sphalerite_concentrate m.oxygen:300 zinc_calcine m.sulfur_dioxide:200 | 2ZnS + 3O2 → 2ZnO + 2SO2↑ | 焙烧把硫化锌转成氧化锌。二氧化硫可供机电纪元制酸。
zinc_leaching mix 180 96 00 - zinc_calcine m.hydrochloric_acid:600 spent_tailings zinc_leachate:700 | ZnO + 2HCl → ZnCl2 + H2O | 氧化锌和盐酸反应。含锌溶液流向过滤机，粗渣留作建材。
zinc_filtration filter 100 48 00 - - zinc_leachate:700 spent_tailings purified_zinc_liquor:600 | | 进一步滤去细颗粒，锌留在氯化物溶液里。
zinc_crystallization evap 120 64 00 - - purified_zinc_liquor:600 hydrated_zinc_salt v.water:350 | | 先回收大部分水，水合锌盐还要经过脱水工序。
zinc_drying pyro 120 96 00 - hydrated_zinc_salt - dry_zinc_charge v.water:50 | | 游戏将精制和脱水合并，氯化锌溶液不能直接进入熔融电解池。
zinc_electrolysis melt 240 224 00 - dry_zinc_charge molten_flux:500 zinc_ingot:4 m.chlorine:200,molten_flux:400 | ZnCl2 → Zn + Cl2↑ | 电解熔融的锌盐，收集 4 锭锌和氯气，每批回收 400 mB 熔盐。
manganese_cell_filling mix 80 32 00 - dry_manganese_pack potassium_hydroxide:100 manganese_cell:2 - | | 锌和二氧化锰是电极活性材料。氢氧化钾溶液承担离子传导，一组可封装两枚电芯。
""")

add("specialty", """
nickel_copper_milling mill 180 28 00 - nickel_copper_sulfide - nickel_copper_concentrate - | | 混合硫化矿每块只磨成一份专用精矿。铜、镍和伴生品共用这一份矿。
nickel_copper_roasting pyro 200 128 00 - nickel_copper_concentrate m.oxygen:600 nickel_copper_calcine m.sulfur_dioxide:400 | | 焙烧将精矿中的部分硫转成二氧化硫。混合精矿的成分不固定，按批次计量。
nickel_copper_leaching mix 180 96 00 - nickel_copper_calcine m.sulfuric_acid:700 pgm_filter_cake nickel_copper_leachate:1000 | | 镍、铜和钴进入浸出液，铂族成分留在滤饼，两路产物可分开处理。
mixed_copper_recovery cat 160 144 22 copper_catalyst - nickel_copper_leachate:1000,m.hydrogen:200 v.copper_ingot nickel_cobalt_liquor:800,m.sulfuric_acid:100 | CuSO4 + H2 → Cu + H2SO4 | 方程式表示铜组分的净反应。铜以成锭形式分出，镍、钴留在溶液中。
nickel_cobalt_separation cat 180 128 11 - - nickel_cobalt_liquor:800,industrial_solvent:100 - nickel_rich_liquor:600,cobalt_mother_liquor:200 | | 利用组分在两相中的分配差异分离镍和钴。每批得到一份可继续处理的含钴母液。
nickel_reduction cat 200 176 22 iron_catalyst - nickel_rich_liquor:600,m.hydrogen:600 nickel_ingot:4 m.sulfuric_acid:100 | NiSO4 + H2 → Ni + H2SO4 | 方程式表示镍组分的净反应。每批还原四锭镍，回收的酸可送回浸出仓。
cobalt_precipitation cat 120 112 22 - - cobalt_mother_liquor:200,m.sodium_hydroxide:100 cobalt_precipitate:1:10000:1:1250 sodium_sulfate_liquor:100 | CoSO4 + 2NaOH → Co(OH)2↓ + Na2SO4 | 每批至少有一份含钴沉淀，常规档有 12.5% 的概率多一份。攒够八份送入热解炉。
pgm_recovery cat 120 112 22 - pgm_filter_cake v.water:200 pgm_residue:1:10000:1:625,spent_tailings - | | 每批滤饼至少分出一份铂族残渣，常规档有 6.25% 的概率多一份。贫化尾渣可铺路。
cobalt_calcination pyro 180 144 00 - cobalt_precipitate:8 - cobalt_oxide v.water:100 | Co(OH)2 → CoO + H2O | 以氢氧化钴分解示意。八份沉淀合为一份三元正极所需的氧化物原料。
iridium_concentration cat 220 176 22 advanced_metal_catalyst pgm_residue:32 industrial_solvent:200 iridium_charge,spent_tailings - | | 三十二份铂族残渣富集成一份含铱炉料。这里按固定数量收料，余料留给下一批。
iridium_refining melt 260 256 00 - iridium_charge molten_flux:500 m.iridium_shard molten_flux:400 | | 1 份专用炉料固定回收 1 枚机电纪元铱碎片，另回收 400 mB 熔盐。通用矿渣不能代替炉料。
lfp_precursor cat 140 112 11 - m.iron_dust:2,lithium_carbonate phosphoric_acid:250 lfp_precursor carbon_dioxide:100 | | 铁粉、碳酸锂和磷酸分别提供铁、锂与磷，所得前驱体还需烧结才能制成正极。
lfp_sintering pyro 180 144 00 - lfp_precursor - lfp_cathode:2 - | | 一份前驱体烧结成两片磷酸铁锂正极，正好供一块电池使用。
nmc_precursor cat 200 176 22 - nickel_ingot,manganese_ingot,cobalt_oxide,lithium_carbonate m.oxygen:300 nmc_precursor carbon_dioxide:100 | | 镍、锰和钴构成三元材料的过渡金属部分。精制和配料合并在同一工序中，投料数量不代表实际晶体组成。
nmc_sintering pyro 240 192 00 - nmc_precursor m.oxygen:100 nmc_cathode:2 - | | 在供氧条件下烧结，一批得到两片镍锰钴正极，可用于升级磷酸铁锂电池。
lithium_cell_kit cat 140 112 11 - lithium_carbonate,battery_separator:4 industrial_solvent:200 lithium_cell_kit:4 - | | 辅料包合并表示电解质加工和隔膜组装。每批可供四块磷酸铁锂电池。
""")

add("inorganic", """
vanadium_oxidation cat 60 144 21 vanadium_catalyst - m.sulfur_dioxide:200,m.oxygen:100 - m.sulfur_trioxide:200 | 2SO2 + O2 ⇌ 2SO3 | 钒系催化剂加快氧化反应，不改变反应平衡。三氧化硫送入机电纪元普通化学反应池吸收。
sulfate_crystallization evap 120 64 00 - - sodium_sulfate_liquor:300 m.sodium_sulfate_dust v.water:200 | | 中和、提锂和提钴留下的母液可合并结晶。三批钴母液处理的副产物刚好够一次结晶。
ferric_etchant cat 120 96 10 - iron_oxide m.hydrochloric_acid:600 - ferric_etchant:800 | Fe2O3 + 6HCl → 2FeCl3 + 3H2O | 用赤泥或钒钛磁铁矿回收的氧化铁配制蚀刻液。三价铁离子在后续蚀刻中氧化铜。
etchant_copper_recovery cat 120 96 10 - m.iron_dust spent_etchant:400 m.small_copper_dust:2 ferrous_liquor:400 | Fe + CuCl2 → FeCl2 + Cu | 铁置换出废液中的部分铜。回收的小撮铜粉只能并入精炼材料。
etchant_regeneration cat 140 112 11 - - ferrous_liquor:400,m.chlorine:100 - ferric_etchant:300,saline_wastewater:100 | 2FeCl2 + Cl2 → 2FeCl3 | 亚铁离子被氧化。每批废液只能回收 300 mB 蚀刻液，缺额需要另补。
wastewater_treatment cat 80 48 00 - - saline_wastewater:100,m.sodium_hydroxide:50 - v.water:50 | | 将中和、分离与残盐处置合并为一步。回收少量清水，不能从废液中提锂或套取新盐。
""")
add("biomass", """
pulp_washing filter 90 48 00 - - paper_pulp:1000 washed_fiber:4 v.water:600 | | 过滤纸浆收集纤维，四份洗净纸纤维可在机电纪元压缩机压成十二张纸。
pulp_char pyro 140 48 00 - wood_residue:4 - char_dust - | | 收集制浆时分出的木质残渣，热解得到一份炭粉，可用于预混高炉炉料。
biogas_purification still 90 64 00 - - m.biogas:250 - methane:180,carbon_dioxide:70 | | 沼气是混合物。将甲烷送往重整工序，分出的二氧化碳可用于制碱。
""")
add("coal", """
syngas_separation still 100 80 00 - - syngas:400 - carbon_monoxide:200,m.hydrogen:200 | | 按游戏中的标准组成分离合成气，分离后的组分总量保持不变。再用变换反应制氢。
crude_spinning_pitch pyro 160 64 00 - - coal_tar:600 spinning_pitch - | | 初期直接提浓煤焦油，得到一份可纺沥青。挤压原丝后再炭化。
refined_spinning_pitch pyro 140 96 00 - - tar_pitch:120 spinning_pitch:3 - | | 先分馏再处理煤沥青，一批可制三份纺丝料。用于纺丝的煤沥青不能同时铺路。
pitch_carbonization pyro 180 96 00 - pitch_fiber - m.carbon_fibre - | | 沥青原丝经过稳定化和炭化制得粗制碳纤维。两份可织成碳纤维网。
""")
