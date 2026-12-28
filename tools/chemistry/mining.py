"""Mine engineering, lean concentrates, platinum-group separation and trial acceptance."""

# Produced directly by the deep head in a surveyed field, not by a synthetic milling recipe.
MINE_OUTPUTS = {"pgm_pulp", "lean_pgm_pulp", "lean_nickel_pulp", "lean_bauxite_pulp"}


def materials(register):
    register("machine", """
smart_miner 智能采矿机 Smart Miner
trial_station 工业试验台 Industrial Test Station
""")
    register("block", """
survey_array 勘探阵列 Survey Array
excavation_unit 采掘单元 Excavation Unit
deep_drill 深钻机头 Deep Drilling Head
""")
    register("item", """
mine_logic_card 选矿控制卡 Ore Selection Card
mine_supply_card 库存控制卡 Stock Control Card
mine_dispatch_card 矿场调度卡 Mine Dispatch Card
trial_log 试生产记录册 Trial Production Log
flotation_agent 浮选药剂 Flotation Reagent
pgm_concentrate 铂族混合精矿 Mixed Platinum-Group Concentrate
pgm_tailings 含铂族尾矿 Platinum-Group Tailings
lean_nickel_tailings 含钴镍矿尾渣 Cobalt-Bearing Nickel Tailings
gallium_tailings 含镓碱浸渣 Gallium-Bearing Leach Residue
platinum_charge 含铂炉料 Platinum Charge
palladium_charge 含钯炉料 Palladium Charge
platinum_ingot 铂锭 Platinum Ingot
palladium_ingot 钯锭 Palladium Ingot
silver_palladium_paste 银钯浆 Silver-Palladium Paste
""")
    register("tool", """
mine_probe 岩芯分析仪 Core Analyzer
plant_blueprint 车间工程图 Workshop Blueprint
""")
    register("fluid", """
pgm_pulp 铂族矿浆 Platinum-Group Pulp
lean_pgm_pulp 铂族贫矿浆 Lean Platinum-Group Pulp
lean_nickel_pulp 镍铜贫矿浆 Lean Nickel-Copper Pulp
lean_bauxite_pulp 铝土贫矿浆 Lean Bauxite Pulp
platinum_palladium_liquor 铂钯母液 Platinum-Palladium Liquor
platinum_iridium_liquor 铂铱母液 Platinum-Iridium Liquor
palladium_iridium_liquor 钯铱母液 Palladium-Iridium Liquor
""")
    register("catalyst", "advanced_platinum_catalyst 负载型铂催化剂 Supported Platinum Catalyst")


TITLES = {}
NOTES = {}


def recipes():
    from model import SPECS, crafts, add

    SPECS["trial"] = ("trial_station", 3, 1, 3, 1)
    crafts("""
smart_miner smart_miner ASA/CMC/PGP vanadium_steel sensor integrated_board m.advanced_miner power_chip signal_chip
survey_array survey_array SSS/ACA/MPM sensor aluminium_plate signal_chip memory_chip casing
excavation_unit excavation_unit TDT/ECE/TPT titanium_ingot m.diamond_drill m.electric_motor casing power_chip
deep_drill deep_drill TDT/SCS/PHP titanium_ingot m.diamond_drill vanadium_steel drilling_rig m.mining_pipe hydraulic_cylinder
mine_probe mine_probe _S_/BCB/_H_ sensor aluminium_plate signal_chip m.advanced_scanner
mine_logic_card mine_logic_card * logic_chip memory_chip resin_board
mine_supply_card mine_supply_card * mine_logic_card signal_chip integrated_board
mine_dispatch_card mine_dispatch_card * mine_supply_card dedicated_processor memory_chip
trial_station trial_station GSG/BCB/PDP m.reinforced_glass sensor integrated_board m.advanced_machine m.steel_tank dedicated_processor
trial_log trial_log * v.book memory_chip conductive_paste
flotation_agent flotation_agent:8 * soap char_dust m.sulfur_dust
advanced_platinum_catalyst advanced_platinum_catalyst * platinum_ingot alumina char_dust
silver_palladium_paste silver_palladium_paste:16 * palladium_ingot conductive_paste conductive_paste conductive_paste conductive_paste
""")

    def row(data, zh, en, note, explanation):
        key = data.split()[0]
        TITLES[key] = (zh, en)
        NOTES[key] = explanation
        add("specialty", f"{data} | | {note}")

    row("pgm_flotation cat 240 224 11 - flotation_agent pgm_pulp:1000 pgm_concentrate -",
        "铂族矿浆浮选", "Platinum-group flotation",
        "浮选药剂使含铂族金属的矿粒随气泡上浮，收集的精矿含铂、钯和铱。",
        "The reagent lets bubbles lift mineral grains carrying platinum, palladium and iridium.")
    row("lean_pgm_flotation cat 240 224 11 - flotation_agent lean_pgm_pulp:1000 pgm_tailings -",
        "铂族贫矿浮选", "Lean platinum-group flotation",
        "贫矿的有用组分分散在细粒尾矿中。先收集四份尾矿，再集中处理。",
        "The useful minerals remain in fine tailings. Collect four batches before reprocessing.")
    row("pgm_retreatment cat 320 256 22 - pgm_tailings:4,flotation_agent:2 industrial_solvent:240 pgm_concentrate,spent_tailings -",
        "铂族尾矿再选", "Platinum-group tailings recovery",
        "将四批细粒尾矿再选，回收一份混合精矿。贫化尾渣不再含有可回收金属。",
        "Reprocessing four lots yields one mixed concentrate. The spent residue has no more recoverable metals.")
    row("lean_nickel_leaching cat 240 192 22 - flotation_agent lean_nickel_pulp:1000,m.sulfuric_acid:500 lean_nickel_tailings nickel_rich_liquor:600",
        "镍铜贫矿浸取", "Lean nickel leaching",
        "主线只分出镍富液。铜、钴与铂族组分均留在待再选的尾渣里。",
        "Only nickel enters the main liquor. Copper, cobalt and platinum-group minerals remain in the tailings.")
    row("lean_nickel_recovery cat 360 224 22 - lean_nickel_tailings:4,flotation_agent:2 industrial_solvent:240,m.hydrogen:400 v.copper_ingot:4,cobalt_precipitate:2,pgm_residue:2,spent_tailings -",
        "镍矿尾渣再选", "Nickel tailings recovery",
        "四批尾渣一起分离还原，铜直接成锭。含钴沉淀和铂族残渣分别送入原有精炼线。",
        "Four lots supply copper ingots, cobalt precipitate and platinum-group residue for existing refineries.")
    row("lean_bauxite_leaching cat 200 160 21 - - lean_bauxite_pulp:1000,m.sodium_hydroxide:500 gallium_tailings sodium_aluminate:500",
        "铝土贫矿浸取", "Lean bauxite leaching",
        "碱液浸出铝。铝酸钠溶液直接冷却析晶，只有浸渣能继续提镓。",
        "The alkaline leach feeds sodium aluminate straight to cooling. Only the residue supplies gallium.")
    row("gallium_retreatment cat 360 224 22 - gallium_tailings:12,flotation_agent:2 industrial_solvent:300 gallium_ingot,spent_tailings -",
        "含镓浸渣富集", "Gallium residue recovery",
        "积攒十二份浸渣，合并萃取和精炼，回收一锭镓。",
        "Extraction and refining recover one gallium ingot from twelve lots of residue.")

    # Each first pass removes exactly one metal. Each liquor has one terminal split.
    names = {"platinum": "铂", "palladium": "钯", "iridium": "铱"}
    for first, reagent in zip(names, ("m.hydrochloric_acid", "industrial_solvent", "m.chlorine")):
        pair = [metal for metal in names if metal != first]
        liquor = "_".join(pair) + "_liquor"
        zh = names[first]
        rest = "".join(names[i] for i in pair)
        row(f"pgm_first_{first} cat 300 224 22 - pgm_concentrate {reagent}:240 {first}_charge {liquor}:600",
            "优先提" + zh, "Recover " + first + " first",
            f"将浸出和选择性分离合为一批。先取含{zh}炉料，{rest}留在母液里供下一单使用。",
            f"Leaching and separation deliver the {first} charge first. Store the other two metals in the liquor.")
        row(f"split_{pair[0]}_{pair[1]} cat 280 208 21 - - {liquor}:600,m.hydrogen:180 {pair[0]}_charge,{pair[1]}_charge -",
            rest + "母液分离", f"Separate {pair[0]} and {pair[1]}",
            f"回收母液中余下的两种金属，分别得到含{rest[0]}炉料和含{rest[1]}炉料。",
            f"Finish the liquor by separating the remaining {pair[0]} and {pair[1]} charges.")
        if first != "iridium":
            row(f"{first}_refining melt 260 256 00 - {first}_charge molten_flux:500 {first}_ingot molten_flux:400",
                zh + "精炼", first.capitalize() + " refining",
                f"精炼一份含{zh}炉料得到一锭{zh}，回收 400 mB 熔盐。",
                f"Refine a charge into one {first} ingot and reclaim 400 mB of molten flux.")
    row("platinum_regeneration pyro 260 144 00 - spent_advanced_platinum_catalyst m.hydrogen:240 advanced_platinum_catalyst v.water:80",
        "铂催化剂再生", "Platinum catalyst regeneration",
        "用氢气还原失活催化剂表面的氧化物，恢复金属活性。",
        "Hydrogen reduces surface oxides and restores catalytic activity.")
    row("premium_platinum cat 120 144 22 advanced_platinum_catalyst - diesel:500,fuel_additive:60 - premium_fuel:520",
        "铂催化柴油改质", "Platinum-catalyzed diesel upgrading",
        "铂催化剂加快柴油改质，常规工况下每支可用 512 批。燃油收率不变。",
        "At normal settings the catalyst lasts 512 batches. It shortens the run without altering fuel yield.")
    for i, (mud, fuel) in enumerate(((32, 360), (16, 720)), start=1):
        row(f"trial_balance_{i} trial 400 192 00 - trial_log,drilling_mud:{mud},conductive_paste:16 biodiesel:{fuel} plant_blueprint,drilling_mud:{mud},conductive_paste:16 biodiesel:{fuel}",
            f"油料联产验收（{fuel} mB）", f"Oil line acceptance ({fuel} mB)",
            f"核验 {mud} 份钻井泥浆、16 份银浆与 {fuel} mB 生物柴油。回收全部样品，记录册转为可重复使用的工程图。",
            f"Verify {mud} mud, 16 paste and {fuel} mB of biodiesel. Return the samples and turn the log into a reusable blueprint.")


WIKI = {}
LANG = {}

WIKI.update({
    "smart_miner": (
        "放在矿区上方，接通电源并打开面板登记操作员。平时勘探所在区块，按矿图开采下方的真实矿石。作业前复核矿位、权限和出料空间。操作员离开维度时暂停实矿开采，未加载的区块留待补扫。手持岩芯分析仪右击可重新登记。深钻模式只需要加载矿场。",
        "Place above the ore and open the powered miner to register its operator. It surveys blocks below it in its chunk and checks each ore, permission and output before digging. It revisits unloaded chunks. Local mining pauses when the operator leaves the dimension. Use the core analyzer to reassign the operator. A loaded deep mine can continue unattended."),
    "survey_array": (
        "贴在智能采矿机任一面，将勘探范围扩到本区块和四周八个区块，共 48×48 格。扩建时保留已探明的矿位，换矿物样品也无需重扫。",
        "Attach to any face of the smart miner to survey the surrounding eight chunks as well, covering 48 by 48 blocks. Expansion and sample changes preserve the survey map."),
    "excavation_unit": (
        "每个紧邻主机的单元增加一路采掘，含主机最多四路。提速按比例增加功率。调度卡在储能不足 100,000 FE 时只开一路，贫矿的开采限额由整座矿床共享。",
        "Each adjacent unit adds one lane, up to four including the host. Power scales with speed. The dispatch card keeps one lane active below 100,000 FE. All lanes share the lean field quota."),
    "mine_probe": (
        "在主世界手持使用，查看所在 128×128 格矿区的主矿物、每批产量与剩余富矿。右击智能采矿机，将机位的岩芯报告登记在本机，再装深钻机头并切到深钻。拆机、重装和重新加载都不会恢复矿床储量。",
        "Use in the Overworld to read the resource, batch yield and remaining rich reserve in this 128 by 128 sector. Use on the miner to register its core. Fit the deep head and switch to deep mode. Moving or reloading the machine cannot reset reserves."),
    "deep_drill": (
        "贴在主机任一面。每批消耗一份加重钻井泥浆和 92,160 FE，单路耗时 960 刻。富矿耗尽后整片矿区每 1,000 刻最多出一批。贫煤矿仍产 12 份净煤，直接燃烧共得 192,000 FE。铂族矿浆和贫矿浆需从出液口接入选矿线。",
        "Attach beside the miner. Each run costs one weighted drilling mud and 92,160 FE over 960 ticks on one lane. Depleted fields share one run per 1,000 ticks. A lean coal field still yields 12 coal worth 192,000 FE when burned directly. Pipe platinum-group and lean pulps to processing."),
    "mine_logic_card": (
        "插入上排中槽。下排左、中和上排右槽依次放三种目标样品，留空则采全部。下排右槽始终保留同类矿石。样品不会消耗，粗矿、对应矿石和部分精炼成品均可作样品。",
        "Insert in the upper middle slot. Set targets in order at lower left, lower middle and upper right. Leave all three empty for all ores. The lower right sample always protects its ore family. Samples are retained. Raw ores and selected refined products also work."),
    "mine_supply_card": (
        "继承筛选功能，低于库存下限时开始补货，补到上限后换下一项。可选 8 到 32、16 到 64 或 32 到 128。机顶箱子、木桶或漏斗存目标成品，下方存待处理矿石。机内与下方的原矿达到上限也会停采，避免精炼线堵塞。",
        "Keeps ore selection and restocks below the low mark until the high mark is reached. Select 8 to 32, 16 to 64 or 32 to 128. Use a chest, barrel or hopper above for finished stock and below for pending ore. Ore inside the miner and below it also has a high limit."),
    "mine_dispatch_card": (
        "用钴氧化物样品可优先找镍铜硫化矿。可选有信号暂停、有信号启动和忽略信号，或切为木桶控制。木桶控制时，机顶木桶前四格只放一张调度卡。按从零计数，前 3 格（0 至 2 格）依次对应三个样品，第 3 格为待机。手动移卡或用计算纪元脚本移卡均可，例如 devices.barrel_1.move(3, 0, 1)。红石仍可急停。",
        "A cobalt oxide sample requests nickel-copper sulfide. Select stop high, run high, ignore signal or barrel control. In barrel mode put one Dispatch Card in the first four slots of a barrel on top. Slots 0, 1 and 2 select samples in order. Slot 3 holds the mine. Move the card by hand or with Computera, e.g. devices.barrel_1.move(3, 0, 1). Redstone can still stop work."),
    "trial_station": (
        "把试生产记录册与一组实物送入试验台。每组都要 16 份导电银浆，另交 32 份钻井泥浆和 360 mB 生物柴油，或 16 份泥浆和 720 mB 生物柴油。验收后全部样品可继续供给下游，记录册制成工程图。",
        "Submit a trial log and 16 conductive paste with either 32 drilling mud and 360 mB of biodiesel or 16 mud and 720 mB. The station returns all samples for downstream use and converts the log into a workshop blueprint."),
    "trial_log": (
        "用 900 mB 植物油试排三批生产。制皂两批、乙醇法制油一批，再蒸馏全部甘油溶液。用肥皂制成钻井泥浆，用甘油和银粉制导电银浆。若车队要更多柴油，改为两批制油、一批制皂。",
        "Plan three batches from 900 mB of vegetable oil. Run two soap batches and one ethanol biodiesel batch, then distill all the glycerol solution. Convert soap to mud and use glycerol with silver dust for paste. Reverse the split to supply more biodiesel."),
    "plant_blueprint": (
        "依次右击长方体对角的两台化工设备，登记最多 8×8×8 格内的 192 个方块，包括设备、结构块和信号线，以及机电管道与绝缘线缆。手持使用查材料，在新址放好同型首台设备，带齐背包材料，右击施工，每格耗 400 FE。配方与工况可复用，需另接水电和供货关系。潜行对空使用两次清空图纸。",
        "Use on two Chemiera machines at opposite corners to record up to 192 machines, structural blocks, signal lines, Machinera pipes and insulated cables within 8 by 8 by 8. Use in air for the bill. Place a matching first machine elsewhere and use the plan on it with materials in your inventory. Each new block costs 400 FE. Recipes and settings transfer. Reconnect utilities and supply links. Sneak-use in air twice to clear."),
    "pgm_concentrate": (
        "富矿浮选直接取得，贫矿要先攒四份尾矿再选。按订单优先分离铂、钯或铱，暂存含另两种金属的母液。第二步处理母液，三种炉料各得一份。铱炉料送入熔融电解池制铱碎片。",
        "Float rich ore directly or retreat four lean tailings. Separate platinum, palladium or iridium first and save the other two in liquor. Finishing the liquor gives exactly one charge of each metal overall. Electrolyze the iridium charge into a shard."),
    "advanced_platinum_catalyst": (
        "用铂、氧化铝和炭粉制成。常规档可连续改质柴油 512 批，每批耗时 120 刻。失活后用热解炉和氢气再生。",
        "Made with platinum, alumina and charcoal dust. At standard settings it upgrades 512 diesel batches at 120 ticks each. Regenerate it with hydrogen in the pyrolysis furnace."),
    "silver_palladium_paste": (
        "将钯与导电银浆混合，可加快合格裸片的封装。芯片产量仍由晶圆工序决定。",
        "Blend palladium into conductive silver paste for faster packaging. Wafer processing still determines how many dies qualify."),
})
LANG.update({
    "gui.chera.smart_miner_help": ("用岩芯分析仪右击主机，装上深钻机头可开采矿床", "Use the core analyzer on this miner and fit a deep head"),
    "info.chera.mine.none": ("仅主世界有深层矿床", "Deep deposits occur only in the Overworld"),
    "info.chera.mine.report": ("矿区 (%s, %s)　%s ×%s／批　%s　富矿剩余 %s／%s 批", "Sector (%s, %s)  %s ×%s per batch  %s  Rich batches left %s/%s"),
})
LANG.update({"gui.chera.mine." + k: v for k, v in {
    "survey": ("分区勘探", "Surveying"), "dig": ("开采矿石", "Extracting"),
    "offline": ("等待操作员", "Operator away"), "power": ("电量不足", "Low power"),
    "full": ("出料受阻", "Output full"), "unloaded": ("等待区块加载", "Chunk unloaded"),
    "finished": ("暂无目标矿石", "No targets"), "mud": ("缺钻井泥浆", "Needs mud"),
    "head": ("缺深钻机头", "Needs head"), "sample": ("请先取岩芯", "Analyze core"),
    "waiting": ("等待矿床恢复", "Field cooldown"), "signal": ("等待信号", "Signal hold"),
    "stocked": ("库存充足", "Stock full"), "drill": ("深钻作业", "Drilling"),
    "denied": ("矿位不可采", "Ore protected"), "array": ("缺勘探阵列", "Needs array"),
    "rich": ("富矿", "Rich"), "poor": ("贫矿", "Lean"), "units": ("采掘单元 ×%s", "Lanes ×%s"),
    "deep": ("深钻", "Deep"), "local": ("实矿", "Local"), "rescan": ("重新勘探", "Rescan"),
    "marked": ("矿位", "Ores"), "reserve": ("富矿", "Rich"),
    "deposit": ("%s ×%s　%s　富矿余 %s 批　间隔 %s 刻", "%s ×%s  %s  Rich %s  Wait %s t"),
    "threshold": ("补货 %s～%s", "Stock %s–%s"), "gate_0": ("信号暂停", "Stop high"),
    "gate_1": ("信号启动", "Run high"), "gate_2": ("忽略信号", "Ignore"), "gate_3": ("木桶控制", "Barrel"),
    "slot_0": ("加重钻井泥浆，深钻每批消耗一份", "Weighted drilling mud, one per deep cycle"),
    "slot_1": ("选矿、库存或矿场调度卡", "Selection, stock or dispatch card"),
    "slot_2": ("首选样品，装控制卡后生效", "First target, requires a card"),
    "slot_3": ("第二样品，装控制卡后生效", "Second target, requires a card"),
    "slot_4": ("第三样品，装控制卡后生效", "Third target, requires a card"),
    "slot_5": ("保留样品，同类矿石始终不采", "Protected sample, always skip this ore"),
    "mode_help": ("切换真实矿石与深层矿床", "Switch between real ores and deep deposits"),
    "zone_help": ("调度卡选择区块，勘探阵列扩至周围八区", "Dispatch card selects a chunk. An array adds eight chunks."),
    "gate_help": ("矿场调度卡切换红石档或木桶档。机顶木桶 0～2 格放调度卡选样，3 格待机", "Dispatch card selects redstone or barrel mode. Top barrel slots 0–2 select targets, 3 holds."),
    "stock_help": ("库存卡设补货下限和上限，机顶放成品箱，机底放待处理矿箱", "Stock card thresholds. Product chest above and ore queue below."),
    "reset_help": ("清空本机矿图并重扫，矿床储量保持不变", "Clear this map and resurvey. Field reserves stay unchanged."),
}.items()})
for n, pair in enumerate(zip(("全区", "西北", "北", "东北", "西", "中心", "东", "西南", "南", "东南"),
                             ("All", "NW", "N", "NE", "W", "Mid", "E", "SW", "S", "SE"))):
    LANG["gui.chera.mine.zone_" + str(n)] = pair
LANG.update({"info.chera.plan." + k: v for k, v in {
    "confirm": ("再次潜行对空使用将清空图纸，普通使用取消。", "Sneak-use in air again to clear the plan. Normal use cancels."),
    "reset": ("已清空工程图。", "Blueprint cleared."),
    "help": ("依次右击车间对角的两台机器。范围最多 8×8×8 格。", "Use on two machines at opposite corners, up to 8 by 8 by 8."),
    "invalid": ("请检查图纸，等基准设备空闲后再施工。", "Check the plan and wait for the anchor to finish its batch."),
    "corner": ("首台设备在 %s，右击对角设备完成测绘。", "First machine at %s. Use on the opposite corner to finish."),
    "range": ("需在场地八格内，区块已加载，图纸最多记录 192 格。", "Stay within eight blocks of the loaded site. Maximum 192 blocks."),
    "blocked": ("%s 处受阻或无权限。清理后可继续施工。", "Cannot work at %s. Clear the site or check permissions, then resume."),
    "saved": ("已记录 %s 格。对空使用查材料，在新址右击同型首台设备施工。", "Recorded %s blocks. Use in air for materials. Use on a matching anchor to build."),
    "bill": ("车间用料（含首台设备）　%s", "Workshop materials including anchor  %s"),
    "anchor": ("请先放置 %s，作为新车间基准。", "Place %s as the first machine at the new site."),
    "short": ("背包还缺 %s ×%s", "Still needed in inventory  %s ×%s"),
    "energy": ("基准设备需储存 %s FE。", "Store %s FE in the anchor."),
    "done": ("本次已建 %s 格。请复核管口并登记当地供货关系。", "Built %s blocks. Check pipe ports and register local suppliers."),
    "recipe": ("%s 的工艺不可用，请手动选定。", "Recipe unavailable at %s. Select it manually."),
}.items()})

WIKI.update({
    "flotation_agent": (
        "肥皂、炭粉与硫粉配成八份浮选药剂。每桶铂族矿浆或镍铜贫矿浆消耗一份，四批尾矿合并再选时再补两份。",
        "Soap, charcoal powder and sulfur make eight portions. Use one per bucket of platinum-group or lean nickel-copper pulp and two more to retreat four lots of tailings."),
    "pgm_pulp": (
        "富矿期每次深钻取得一桶铂族矿浆。送入催化反应池，加入浮选药剂得到混合精矿。",
        "A rich field yields one bucket of platinum-group pulp per deep run. Add flotation reagent in a catalytic pool for mixed concentrate."),
    "lean_pgm_pulp": (
        "贫矿期每次深钻取得一桶低品位矿浆，浮选后还需集中再选。",
        "Each deep run in a depleted field yields one bucket of lean pulp. Its flotation tailings need a second pass."),
    "lean_nickel_pulp": (
        "浸取后镍富液直接送去还原。铜、钴和铂族金属留在尾渣中，另取药剂集中回收。",
        "Reduce the nickel-rich liquor directly. Reprocess the tailings separately for copper, cobalt and platinum-group metals."),
    "lean_bauxite_pulp": (
        "贫矿碱浸直接出铝酸钠溶液。另存含镓浸渣，攒够十二份再提镓。",
        "Leaching yields sodium aluminate solution directly. Collect twelve residues to recover gallium."),
    "platinum_ingot": (
        "混合精矿先提铂或处理含铂母液都能获得炉料，电解后制成铂催化剂。",
        "Obtain a charge from mixed concentrate or a platinum-bearing liquor. Use the refined metal in fuel catalysts."),
    "palladium_ingot": (
        "钯炉料电解成锭，加入导电银浆制成封装用银钯浆。",
        "Refine the charge to an ingot and blend it with conductive silver paste for chip packaging."),
})

WIKI.update({
    "pgm_tailings": ("每四批铂族尾矿加浮选药剂与工业溶剂再选，回收一份混合精矿。", "Reprocess four lots of tailings with flotation reagent and industrial solvent for a mixed concentrate."),
    "lean_nickel_tailings": ("浸出贫矿后集中处理四份尾渣，回收铜、钴和铂族残渣。", "Collect four lots after leaching to reclaim copper, cobalt and platinum-group residue."),
    "gallium_tailings": ("集中处理十二份含镓碱浸渣，稳定回收一枚镓锭。", "Reprocess twelve residues to recover one gallium ingot."),
})
for metal,zh in (("platinum","铂"),("palladium","钯")):
    WIKI[metal+"_charge"] = (f"将含{zh}炉料与熔盐介质送入熔融电解池，出锭后回收剩余熔盐介质。",f"Feed the {metal} charge and molten flux into the molten salt electrolyzer. Collect the ingot and remaining flux.")
for pair,zh in (("platinum_palladium","铂、钯"),("platinum_iridium","铂、铱"),("palladium_iridium","钯、铱")):
    WIKI[pair+"_liquor"] = (f"先行分离一种金属后，{zh}仍留在母液中。每 600 mB 母液配 180 mB 氢气分离出两种炉料。",f"The remaining liquor contains {pair.replace('_',' and ')}. Use 180 mB of hydrogen per 600 mB to separate the two charges.")
