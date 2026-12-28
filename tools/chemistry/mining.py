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
        "将深钻得到的铂族矿浆与浮选药剂投入催化反应池。药剂使含铂、钯、铱的矿粒随气泡上浮并收集为铂族混合精矿，后续可按顺序逐一分离三种金属。",
        "Feed platinum-group pulp from rich deep drilling and flotation reagent into a catalytic reaction pool. The reagent lifts grains carrying platinum, palladium and iridium into mixed platinum-group concentrate for stepwise separation.")
    row("lean_pgm_flotation cat 240 224 11 - flotation_agent lean_pgm_pulp:1000 pgm_tailings -",
        "铂族贫矿浮选", "Lean platinum-group flotation",
        "将铂族贫矿浆与浮选药剂投入催化反应池。低品位矿浆中的铂族组分留在含铂族尾矿里，攒够四份后再做尾矿再选。",
        "Feed lean platinum-group pulp and flotation reagent into a catalytic reaction pool. The low-grade metals stay in platinum-group tailings until four lots are collected for retreatment.")
    row("pgm_retreatment cat 320 256 22 - pgm_tailings:4,flotation_agent:2 industrial_solvent:240 pgm_concentrate,spent_tailings -",
        "铂族尾矿再选", "Platinum-group tailings recovery",
        "用浮选药剂和工业溶剂集中再选四份含铂族尾矿，回收一份铂族混合精矿并产出贫化尾渣。贫化尾渣不再含可回收金属。",
        "Reprocess four lots of platinum-group tailings with two flotation reagent and 240 mB of industrial solvent to recover one mixed platinum-group concentrate and one depleted gangue. Depleted gangue contains no further recoverable metals.")
    row("lean_nickel_leaching cat 240 192 22 - flotation_agent lean_nickel_pulp:1000,m.sulfuric_acid:500 lean_nickel_tailings nickel_rich_liquor:600",
        "镍铜贫矿浸取", "Lean nickel leaching",
        "用硫酸和浮选药剂浸取 1,000 mB 镍铜贫矿浆，产出 600 mB 镍富液和一份含钴镍矿尾渣。镍富液可直接送去还原炼镍，铜、钴和铂族组分留在尾渣里待集中再选。",
        "Leach 1,000 mB of lean nickel-copper pulp with 500 mB of sulfuric acid and one flotation reagent to obtain 600 mB of nickel-rich liquor and cobalt-bearing nickel tailings. Send the liquor to nickel reduction and save the tailings for copper, cobalt and platinum-group recovery.")
    row("lean_nickel_recovery cat 360 224 22 - lean_nickel_tailings:4,flotation_agent:2 industrial_solvent:240,m.hydrogen:400 v.copper_ingot:4,cobalt_precipitate:2,pgm_residue:2,spent_tailings -",
        "镍矿尾渣再选", "Nickel tailings recovery",
        "将四份含钴镍矿尾渣与浮选药剂、工业溶剂和氢气一起分离还原，产出 4 块铜锭、2 份含钴沉淀、2 份铂族残渣和 1 份贫化尾渣。含钴沉淀和铂族残渣分别送入原有钴、铱精炼线。",
        "Treat four lots of cobalt-bearing nickel tailings with two flotation reagent, 240 mB of industrial solvent and 400 mB of hydrogen to recover four copper ingots, two cobalt precipitate, two platinum-group residue and one depleted gangue. Feed the cobalt precipitate and platinum-group residue into their regular refining lines.")
    row("lean_bauxite_leaching cat 200 160 21 - - lean_bauxite_pulp:1000,m.sodium_hydroxide:500 gallium_tailings sodium_aluminate:500",
        "铝土贫矿浸取", "Lean bauxite leaching",
        "用 500 mB 氢氧化钠溶液浸取 1,000 mB 铝土贫矿浆，得到 500 mB 铝酸钠溶液和一份含镓碱浸渣。铝酸钠溶液直接送去冷却析出氢氧化铝，浸渣攒够十二份后提镓。",
        "Leach 1,000 mB of lean bauxite pulp with 500 mB of sodium hydroxide to produce 500 mB of sodium aluminate solution and one gallium-bearing leach residue. Send the solution straight to cooling for aluminium hydroxide and collect twelve residues for gallium extraction.")
    row("gallium_retreatment cat 360 224 22 - gallium_tailings:12,flotation_agent:2 industrial_solvent:300 gallium_ingot,spent_tailings -",
        "含镓浸渣富集", "Gallium residue recovery",
        "将十二份含镓碱浸渣与浮选药剂、工业溶剂集中萃取并精炼，稳定回收一锭镓并产出贫化尾渣。",
        "Reprocess twelve lots of gallium-bearing leach residue with two flotation reagent and 300 mB of industrial solvent to recover one gallium ingot and one depleted gangue.")

    # Each first pass removes exactly one metal. Each liquor has one terminal split.
    names = {"platinum": "铂", "palladium": "钯", "iridium": "铱"}
    reagent_names = {
        "m.hydrochloric_acid": ("盐酸", "hydrochloric acid"),
        "industrial_solvent": ("工业溶剂", "industrial solvent"),
        "m.chlorine": ("氯气", "chlorine"),
    }
    for first, reagent in zip(names, ("m.hydrochloric_acid", "industrial_solvent", "m.chlorine")):
        pair = [metal for metal in names if metal != first]
        liquor = "_".join(pair) + "_liquor"
        zh = names[first]
        rest = "".join(names[i] for i in pair)
        reagent_zh, reagent_en = reagent_names[reagent]
        row(f"pgm_first_{first} cat 300 224 22 - pgm_concentrate {reagent}:240 {first}_charge {liquor}:600",
            "优先提" + zh, "Recover " + first + " first",
            f"用 240 mB {reagent_zh}浸出并分离一份铂族混合精矿，先取出含{zh}炉料，{names[pair[0]]}和{names[pair[1]]}留在 600 mB {rest}母液中供下一步分离。",
            f"Treat one mixed platinum-group concentrate with 240 mB of {reagent_en} to take the {first} charge first while keeping {pair[0]} and {pair[1]} in 600 mB of {pair[0]}-{pair[1]} liquor.")
        row(f"split_{pair[0]}_{pair[1]} cat 280 208 21 - - {liquor}:600,m.hydrogen:180 {pair[0]}_charge,{pair[1]}_charge -",
            rest + "母液分离", f"Separate {pair[0]} and {pair[1]}",
            f"用 180 mB 氢气处理 600 mB {rest}母液，回收其中余下的两种金属，得到含{names[pair[0]]}炉料和含{names[pair[1]]}炉料各一份。",
            f"Treat 600 mB of {pair[0]}-{pair[1]} liquor with 180 mB of hydrogen to recover one {pair[0]} charge and one {pair[1]} charge.")
        if first != "iridium":
            row(f"{first}_refining melt 260 256 00 - {first}_charge molten_flux:500 {first}_ingot molten_flux:400",
                zh + "精炼", first.capitalize() + " refining",
                f"在熔融电解池中用 500 mB 熔盐介质精炼一份含{zh}炉料，得到一锭{zh}并回收 400 mB 熔盐介质。",
                f"Electrolyze one {first} charge with 500 mB of molten flux to produce one {first} ingot and reclaim 400 mB of molten flux.")
    row("platinum_regeneration pyro 260 144 00 - spent_advanced_platinum_catalyst m.hydrogen:240 advanced_platinum_catalyst v.water:80",
        "铂催化剂再生", "Platinum catalyst regeneration",
        "在热解炉中用 240 mB 氢气还原失活的负载型铂催化剂，清除表面氧化物恢复活性，副产 80 mB 水。",
        "Reduce a spent supported platinum catalyst with 240 mB of hydrogen in a pyrolysis furnace to remove surface oxides, restore activity and release 80 mB of water.")
    row("premium_platinum cat 120 144 22 advanced_platinum_catalyst - diesel:500,fuel_additive:60 - premium_fuel:520",
        "铂催化柴油改质", "Platinum-catalyzed diesel upgrading",
        "使用负载型铂催化剂加快柴油改质，每批用 500 mB 柴油和 60 mB 燃油添加剂在 120 刻内产出 520 mB 高性能燃油。常规工况下每支催化剂可用 512 批。",
        "Upgrade 500 mB of diesel and 60 mB of fuel additive into 520 mB of premium fuel in 120 ticks with a supported platinum catalyst. At standard settings each catalyst lasts 512 batches.")
    for i, (mud, fuel) in enumerate(((32, 360), (16, 720)), start=1):
        row(f"trial_balance_{i} trial 400 192 00 - trial_log,drilling_mud:{mud},conductive_paste:16 biodiesel:{fuel} plant_blueprint,drilling_mud:{mud},conductive_paste:16 biodiesel:{fuel}",
            f"油料联产验收（{fuel} mB）", f"Oil line acceptance ({fuel} mB)",
            f"在工业试验台提交试生产记录册、{mud} 份加重钻井泥浆、16 份导电银浆和 {fuel} mB 生物柴油进行联产验收。验收完成后退回全部物料和柴油，并将记录册转为可重复使用的车间工程图。",
            f"Submit a trial production log, {mud} weighted drilling mud, 16 conductive silver paste and {fuel} mB of biodiesel at the industrial test station. All submitted materials and biodiesel are returned on completion, and the log turns into a reusable workshop blueprint.")


WIKI = {}
LANG = {}

WIKI.update({
    "smart_miner": (
        "智能采矿机既能按矿图开采下方的真实矿石，也能在装上深钻机头后开采主世界的深层矿床。放置并接通电源后，打开界面或手持岩芯分析仪右击可登记操作员。实矿模式下，主机默认逐层勘探所在区块下方区域，每次挖矿前都会复核矿位、建造权限和出料空间；操作员离开当前维度时会暂停作业，未加载的区块留待加载后补扫。切换到深钻模式前，先手持岩芯分析仪右击主机登记本地岩芯，再在任一面贴装深钻机头，并在左上槽投入加重钻井泥浆；深钻只需保持所在区块加载即可无人值守运行。其余输入槽分别放置控制卡、三组目标样品和一组始终保留的样品，侧面还可加装勘探阵列与采掘单元。",
        "The smart miner extracts real ore blocks below it in local mode and mines Overworld deep deposits once fitted with a deep drilling head. After placing and powering the machine, open its interface or use a core analyzer on it to register yourself as the operator. In local mode it surveys below its own chunk and checks each ore block, build permission and output space before mining; local mining pauses when the operator leaves the dimension, and unloaded chunks are revisited once loaded. For deep mode, use a core analyzer on the miner to record the local sector, attach a deep drilling head to any face and supply weighted drilling mud in the upper-left slot; a loaded deep miner runs unattended. The remaining input slots hold a control card, up to three target samples and one protected sample, while adjacent survey arrays and excavation units expand coverage and speed."),
    "survey_array": (
        "勘探阵列贴装在智能采矿机的任意一面，可将实矿勘探范围从当前区块扩大到周围共九个区块，覆盖 48×48 格。加装勘探阵列或更换目标样品时，已记录的矿位数据都会保留，无需重新扫描。装有矿场调度卡并按方位指定外围八个区块时，也必须安装勘探阵列。",
        "Attach a survey array to any face of a smart miner to expand local ore surveying from its own chunk to the surrounding eight chunks, covering a 48 by 48 block area. Adding the array or swapping target samples preserves the existing survey map without rescanning. Selecting any of the eight outer chunks with a mine dispatch card also requires an attached survey array."),
    "excavation_unit": (
        "采掘单元紧贴智能采矿机任意一面安装，每增加一台便增加一路并行采掘，连同主机最多达到四路。多路并行会按路数同步加快实矿挖掘和深钻进度，瞬时耗电按相同比例增加，单块矿石或单批深钻的总耗电量不变。装有矿场调度卡且主机储能低于 100,000 FE 时，系统会自动缩减为单路运行。深层矿床富矿采空后，整片矿区共享每 1,000 刻一次的贫矿开采间隔，增加采掘单元无法突破该限额。",
        "Place an excavation unit against any face of a smart miner to add one parallel mining lane, up to four lanes including the miner itself. Extra lanes speed up both local digging and deep drilling in direct proportion to power draw, while total energy per block or deep batch stays unchanged. With a mine dispatch card installed, the miner drops back to one lane whenever stored energy falls below 100,000 FE. After a deep deposit exhausts its rich reserve, all lanes and miners in that sector share the 1,000-tick interval between lean runs."),
    "mine_probe": (
        "岩芯分析仪用于探查主世界的深层矿床，并为智能采矿机登记岩芯数据和操作员。在主世界直接右键使用，可查看当前 128×128 格矿区的主矿物和每批产量，以及当前处于富矿还是贫矿阶段、剩余多少富矿批数。手持分析仪右击智能采矿机，可将机位所在矿区的岩芯报告写入该机器，同时把操作员更新为当前使用者；随后贴装深钻机头并切换深钻模式即可开采。矿床储量按世界坐标持久记录，拆机、移位或重载区块都不会重置储量。",
        "The core analyzer surveys Overworld deep deposits and registers core data and operator ownership on a smart miner. Use it in the Overworld to read the current 128 by 128 block sector's resource, batch yield, rich or lean state and remaining rich batches. Use it on a smart miner to record that sector's core survey on the machine and assign yourself as the operator, then attach a deep drilling head and switch to deep mode. Reserves are stored by world coordinates, so breaking, moving or reloading the miner never resets them."),
    "deep_drill": (
        "深钻机头贴装在智能采矿机的任意一面，用于开采主世界的深层矿床。完成岩芯登记并切到深钻模式后，每批开采消耗 1 份加重钻井泥浆和 92,160 FE，单路采掘耗时 960 刻，可搭配采掘单元提速。矿床富矿储量未耗尽时可连续开采；富矿耗尽后进入贫矿阶段，同一 128×128 格矿区内的全部矿机共享每 1,000 刻最多出一批的冷却间隔，同时产量下降。贫矿阶段的煤矿每批仍产出 12 份煤炭，直接燃烧可得 192,000 FE；铂族矿浆以及贫矿阶段的各类矿浆均从出液口排出，需接管送往选矿和浸取产线。",
        "Attach a deep drilling head to any face of a smart miner to extract Overworld deep deposits. After registering the core and switching to deep mode, each batch consumes one weighted drilling mud and 92,160 FE over 960 ticks on one lane, or faster with excavation units. Rich reserves can be mined continuously; once depleted, the deposit enters its lean stage where every drill in the same 128 by 128 sector shares a 1,000-tick cooldown between batches and outputs lower yields. A lean coal deposit still produces 12 coal per batch, worth 192,000 FE if burned directly. Platinum-group pulp and all lean pulps exit through the fluid output tank and should be piped to flotation or leaching lines."),
    "mine_logic_card": (
        "选矿控制卡插入智能采矿机的上排中槽后，可按样品筛选要开采和要保留的矿物。下排左、下排中和上排右三个槽位依次放入最多三种目标样品，矿机按先后顺序优先开采；三格全部留空则开采所有矿石。下排右槽为保留样品槽，同类矿石在实矿和深钻模式下都始终跳过。样品槽里的物品不会被消耗，粗矿、矿石方块以及对应的锭和部分中间产物均可作为样品识别。",
        "Insert the ore selection card into the upper-middle slot of a smart miner to filter which ores it mines and which it skips. Place up to three target samples in priority order in the lower-left, lower-middle and upper-right slots, or leave all three empty to mine every ore. The lower-right slot holds a protected sample whose ore family is always skipped in both local and deep modes. Samples are never consumed, and raw ores, ore blocks and selected refined products all match their source ore family."),
    "mine_supply_card": (
        "库存控制卡在选矿筛选的基础上增加了库存上下限控制，适合配合自动精炼线按需补货。插入上排中槽后，可在界面选择 8 至 32、16 至 64 或 32 至 128 三档补货区间。在矿机正上方放置箱子、木桶或漏斗存放目标成品，在正下方放置同类容器存放待处理的原矿。上方成品与机内加下方的待处理原矿都低于下限时，矿机开始开采该目标；任一侧达到上限即停止，转而处理下一个样品，防止原矿堆积堵塞产线。",
        "The stock control card extends ore selection with automatic restock thresholds for automated refining lines. Insert it into the upper-middle slot and choose 8 to 32, 16 to 64 or 32 to 128 in the interface. Place a chest, barrel or hopper directly above the miner for finished stock and directly below it for pending ore. Mining for a target starts when both the finished stock above and the pending ore inside and below the miner drop below the low mark, and stops once either side reaches the high mark so raw ore never clogs downstream processing."),
    "mine_dispatch_card": (
        "矿场调度卡是智能采矿机的高级控制卡，在选矿与库存控制之外增加了分区采掘和低电降速，并支持红石控制与木桶切换模式。插入上排中槽后，实矿模式可按方位指定要采的单个区块（外围八区需配勘探阵列），主机储能低于 100,000 FE 时自动缩减为单路运行；放入氧化钴等精炼样品也能自动匹配镍铜硫化矿。运行控制可在有信号暂停、有信号启动、忽略信号和木桶控制四档间切换。切到木桶控制后，在矿机正上方放一只木桶，并在前四格内只放一张调度卡。按从零计数，0 至 2 格依次对应三个目标样品槽，第 3 格令矿机待机，缺卡或多放卡片同样会待机。可手动挪动卡片，也可由计算纪元脚本调用容器接口切换（例如 devices.barrel_1.move(3, 0, 1)），红石信号仍可随时急停。",
        "The mine dispatch card is the top-tier control card for the smart miner, adding chunk selection, low-power throttling, redstone gating and barrel control on top of ore filtering and stock thresholds. Inserted in the upper-middle slot, it lets local mining target a single chunk (outer chunks require a survey array), drops to one lane below 100,000 FE and matches processed samples such as cobalt oxide to nickel-copper sulfide. Gate modes cycle between stop on redstone, run on redstone, ignore redstone and barrel control. In barrel control, place a barrel directly on top of the miner with exactly one dispatch card in its first four slots. Slots 0, 1 and 2 select the three target samples in order, while slot 3, missing cards or duplicate cards hold the miner idle. Move the card by hand or with a Computera script such as devices.barrel_1.move(3, 0, 1); a redstone signal still halts operation immediately."),
    "trial_station": (
        "工业试验台用于完成油料联产验收，将试生产记录册转为可重复使用的车间工程图。验收时在输入端放入试生产记录册和 16 份导电银浆，再按产线配比搭配 32 份加重钻井泥浆与 360 mB 生物柴油，或者 16 份加重钻井泥浆与 720 mB 生物柴油。机器运行 400 刻（192 FE/t）完成核验后，提交的泥浆、银浆和生物柴油会全部退回出料端供下游继续使用，只有记录册转为车间工程图。",
        "The industrial test station runs the oil-line acceptance test that converts a trial production log into a reusable workshop blueprint. Load a trial production log and 16 conductive silver paste together with either 32 weighted drilling mud and 360 mB of biodiesel or 16 weighted drilling mud and 720 mB of biodiesel. After running for 400 ticks at 192 FE/t, the station returns all submitted mud, silver paste and biodiesel to its outputs for downstream use and outputs a workshop blueprint in place of the log."),
    "trial_log": (
        "试生产记录册是油料联产验收的申请凭证，在工业试验台通过核验后会转为可重复使用的车间工程图，提交的其余物料与柴油会全部退回。用书、存储芯片和导电银浆合成记录册后，可用 900 mB 植物油分三批备齐验收样品。若需更多钻井泥浆，可安排两批碱法制皂和一批乙醇法制生物柴油，产出 8 份脂肪酸钠皂、360 mB 生物柴油和 450 mB 粗甘油；将皂制成 32 份加重钻井泥浆，把全部粗甘油蒸馏成 240 mB 甘油并与银粉混制 16 份导电银浆。若车队需要更多生物柴油，改为一批制皂、两批乙醇法制生物柴油，即可凑齐 16 份泥浆、16 份银浆和 720 mB 生物柴油。",
        "The trial production log is the submission item for oil-line acceptance at the industrial test station, where passing the test converts it into a reusable workshop blueprint while returning all submitted materials. Craft the log from a book, a memory chip and conductive silver paste, then prepare the test lot from 900 mB of vegetable oil across three 300 mB batches. Run two saponification batches and one ethanol biodiesel batch to obtain eight sodium soap, 360 mB of biodiesel and 450 mB of crude glycerol, then craft the soap into 32 weighted drilling mud and distill all the crude glycerol into 240 mB of glycerol to mix 16 conductive silver paste with silver dust. If you prefer more biodiesel, run one saponification batch and two ethanol biodiesel batches to get 16 drilling mud, 16 silver paste and 720 mB of biodiesel."),
    "plant_blueprint": (
        "车间工程图通过工业试验台验收获得，可测绘并异地重建化工车间，且图纸本身可重复使用。单手执图依次右击车间对角的两台化工设备，即可记录最大 8×8×8 格范围内最多 192 个方块，涵盖化工纪元机器、结构块和信号线，以及机电纪元的管道与绝缘线缆。对空右击可查看包含首台基准设备在内的完整用料清单。异地施工时，先在新址放置与首台记录同型的基准设备并使其处于空闲状态，在背包备齐材料并在基准设备内储存每新建一格 400 FE 的电量，再手持图纸右击基准设备即可自动搭建。机器朝向、所选配方以及温度、压力和仪表档位会一并复制，但水电与管道接入、调度卡绑定以及本地供货关系仍需在新址重新接好。潜行对空右击两次可清空已存图纸。",
        "The workshop blueprint is earned through industrial test station acceptance and can be reused to survey and rebuild chemical workshops at new sites. Hold a single blueprint and use it on two Chemiera machines at opposite corners to record up to 192 blocks within an 8 by 8 by 8 box, covering Chemiera machines, structural blocks and signal cables along with Machinera pipes and insulated cables. Use the blueprint in the air to view the full bill of materials including the anchor machine. To build at a new site, place a matching first machine as the idle anchor, carry the needed blocks in your inventory, store 400 FE in the anchor for each new block and use the blueprint on the anchor. Block facings, selected recipes, heat and pressure presets and local instrument settings carry over, while power feeds, pipe connections, dispatch bindings and local supply links must be set up at the destination. Sneak and use in the air twice to clear the saved plan."),
    "pgm_concentrate": (
        "铂族混合精矿含有铂、钯和铱三种金属，可由铂族矿浆直接浮选得到，也可通过四份含铂族尾矿再选回收。在催化反应池中可按需决定先提哪种金属，用 240 mB 盐酸先提含铂炉料并留下钯铱母液，用 240 mB 工业溶剂先提含钯炉料并留下铂铱母液，或者用 240 mB 氯气先提含铱炉料并留下铂钯母液。随后用 180 mB 氢气分离 600 mB 母液中的余下两种金属，最终一份精矿总能得到含铂、含钯和含铱炉料各一份，分别送入熔融电解池精炼成铂锭、钯锭和机电纪元铱碎片。",
        "Mixed platinum-group concentrate holds platinum, palladium and iridium and comes either directly from rich platinum-group pulp flotation or from retreating four lots of platinum-group tailings. In a catalytic reaction pool, pick which metal to extract first by reagent, using 240 mB of hydrochloric acid for a platinum charge and palladium-iridium liquor, 240 mB of industrial solvent for a palladium charge and platinum-iridium liquor, or 240 mB of chlorine for an iridium charge and platinum-palladium liquor. Treating 600 mB of the resulting liquor with 180 mB of hydrogen separates the remaining two metals, so every concentrate yields one charge each of platinum, palladium and iridium for molten salt electrolysis into platinum ingots, palladium ingots and Machinera iridium shards."),
    "advanced_platinum_catalyst": (
        "负载型铂催化剂由铂锭、氧化铝和炭粉合成，用于催化反应池的柴油改质工艺。放入催化剂槽后，每批可在 120 刻内将 500 mB 柴油和 60 mB 燃油添加剂转化为 520 mB 高性能燃油，常规工况下每支可用 512 批。失活后从催化剂槽取出，送入热解炉用 240 mB 氢气即可还原再生。",
        "Supported platinum catalyst is crafted from a platinum ingot, alumina and charcoal dust for catalytic diesel upgrading. Placed in a catalytic reaction pool's catalyst slot, it converts 500 mB of diesel and 60 mB of fuel additive into 520 mB of premium fuel in 120 ticks and lasts 512 batches at standard settings. When spent, remove it from the slot and regenerate it with 240 mB of hydrogen in a pyrolysis furnace."),
    "silver_palladium_paste": (
        "银钯浆由 1 块钯锭和 4 份导电银浆混合制成，一次产出 16 份，用于芯片封装机的高速引线接合。封装各类芯片裸片时，用 1 份银钯浆替代 2 份导电银浆可将单批耗时从 90 刻缩短至 36 刻，不过合格裸片数量仍由洁净室晶圆工序决定。",
        "Silver-palladium paste is crafted in batches of 16 from one palladium ingot and four conductive silver paste for fast bonding in the chip packager. Using one silver-palladium paste in place of two conductive silver paste cuts packaging time from 90 ticks to 36 ticks per die, while wafer processing in the cleanroom still determines how many dies qualify."),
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
        "浮选药剂用于深钻矿浆的浮选浸取以及各类含金属尾矿的集中再选。在工作台用脂肪酸钠皂、炭粉和硫粉可一次配出 8 份。在催化反应池处理每 1,000 mB 铂族矿浆、铂族贫矿浆或镍铜贫矿浆时各消耗 1 份，集中再选含铂族尾矿、含钴镍矿尾渣或含镓碱浸渣时每批消耗 2 份。",
        "Flotation reagent is used in catalytic reaction pools to float deep-drilled pulps and reprocess metal-bearing tailings. Craft one sodium soap, one charcoal dust and one sulfur dust into eight portions. Each 1,000 mB batch of platinum-group pulp, lean platinum-group pulp or lean nickel-copper pulp consumes one portion, and each retreatment batch of platinum-group, nickel or gallium tailings consumes two."),
    "pgm_pulp": (
        "铂族矿浆由深钻机头在富矿阶段的铂族深层矿床直接产出，每批 1,000 mB 并从采矿机出液口排出。将 1,000 mB 矿浆与 1 份浮选药剂送入催化反应池浮选，即可得到 1 份铂族混合精矿。",
        "Platinum-group pulp is extracted directly at 1,000 mB per batch by a deep drilling head on a rich platinum-group deposit and leaves through the smart miner's fluid outlet. Feed 1,000 mB of pulp with one flotation reagent into a catalytic reaction pool to obtain one mixed platinum-group concentrate."),
    "lean_pgm_pulp": (
        "铂族贫矿浆由深钻机头在铂族深层矿床富矿耗尽后产出，每批 1,000 mB 并从采矿机出液口排出。先在催化反应池加入 1 份浮选药剂浮选得到含铂族尾矿，再攒够 4 份尾矿集中再选回收 1 份铂族混合精矿。",
        "Lean platinum-group pulp is produced at 1,000 mB per batch once a platinum-group deep deposit runs out of rich reserves. Float each 1,000 mB batch with one flotation reagent in a catalytic reaction pool to obtain platinum-group tailings, then retreat four lots of tailings to recover one mixed platinum-group concentrate."),
    "lean_nickel_pulp": (
        "镍铜贫矿浆由深钻机头在镍铜深层矿床富矿耗尽后产出，每批 1,000 mB 并从采矿机出液口排出。在催化反应池中加入 500 mB 硫酸和 1 份浮选药剂浸取，可直接得到 600 mB 镍富液送去还原炼镍，同时产出含钴镍矿尾渣。铜、钴和铂族组分全部留在尾渣里，攒够四份后再集中回收。",
        "Lean nickel-copper pulp is produced at 1,000 mB per batch once a nickel deep deposit exhausts its rich reserve. Leach 1,000 mB in a catalytic reaction pool with 500 mB of sulfuric acid and one flotation reagent to send 600 mB of nickel-rich liquor straight to nickel reduction while collecting cobalt-bearing nickel tailings. Copper, cobalt and platinum-group metals remain in the tailings for four-lot recovery."),
    "lean_bauxite_pulp": (
        "铝土贫矿浆由深钻机头在铝土深层矿床富矿耗尽后产出，每批 1,000 mB 并从采矿机出液口排出。在催化反应池中加入 500 mB 氢氧化钠溶液碱浸，直接产出 500 mB 铝酸钠溶液和 1 份含镓碱浸渣。铝酸钠溶液送去冷藏冷冻机析出氢氧化铝，含镓碱浸渣攒够 12 份后集中提镓。",
        "Lean bauxite pulp is produced at 1,000 mB per batch once a bauxite deep deposit exhausts its rich reserve. Leach 1,000 mB in a catalytic reaction pool with 500 mB of sodium hydroxide to obtain 500 mB of sodium aluminate solution and one gallium-bearing leach residue. Send the solution to a refrigeration unit for aluminium hydroxide and store the residue until twelve lots are ready for gallium extraction."),
    "platinum_ingot": (
        "铂锭由含铂炉料在熔融电解池中精炼而成，是制造负载型铂催化剂的贵金属原料。在工作台将铂锭与氧化铝和炭粉合成负载型铂催化剂，可缩短柴油改质制取高性能燃油的加工时间。",
        "Platinum ingot is refined from platinum charge in a molten salt electrolyzer and is used to craft supported platinum catalysts. Combine a platinum ingot with alumina and charcoal dust on a crafting table to make a supported platinum catalyst for faster diesel upgrading."),
    "palladium_ingot": (
        "钯锭由含钯炉料在熔融电解池中精炼而成，用于配制高速封装芯片所需的银钯浆。在工作台将 1 块钯锭与 4 份导电银浆混合，可制成 16 份银钯浆。",
        "Palladium ingot is refined from palladium charge in a molten salt electrolyzer and is used to make silver-palladium paste for fast chip packaging. Craft one palladium ingot with four conductive silver paste to produce 16 silver-palladium paste."),
    "pgm_tailings": (
        "含铂族尾矿来自铂族贫矿浆的初次浮选，保留了分散在细粒中的铂、钯和铱。攒够 4 份后，加入 2 份浮选药剂和 240 mB 工业溶剂送入催化反应池再选，可回收 1 份铂族混合精矿并产出贫化尾渣。",
        "Platinum-group tailings come from floating lean platinum-group pulp and retain dispersed platinum, palladium and iridium. Combine four lots with two flotation reagent and 240 mB of industrial solvent in a catalytic reaction pool to recover one mixed platinum-group concentrate and one depleted gangue."),
    "lean_nickel_tailings": (
        "含钴镍矿尾渣来自镍铜贫矿浆的酸浸工序，富集了浸出后剩余的铜、钴和铂族组分。攒够 4 份后，配 2 份浮选药剂、240 mB 工业溶剂和 400 mB 氢气送入催化反应池再选，可回收 4 块铜锭、2 份含钴沉淀、2 份铂族残渣和 1 份贫化尾渣。含钴沉淀送入热解炉煅烧氧化钴，铂族残渣按常规路线富集含铱炉料。",
        "Cobalt-bearing nickel tailings are the solid residue left after acid leaching lean nickel-copper pulp, holding its copper, cobalt and platinum-group fractions. Reprocess four lots in a catalytic reaction pool with two flotation reagent, 240 mB of industrial solvent and 400 mB of hydrogen to obtain four copper ingots, two cobalt precipitate, two platinum-group residue and one depleted gangue. Calcine the cobalt precipitate for cobalt oxide and concentrate the platinum-group residue into iridium charge."),
    "gallium_tailings": (
        "含镓碱浸渣来自铝土贫矿浆的氢氧化钠浸取，保留了矿浆中的伴生镓。攒够 12 份后，配 2 份浮选药剂和 300 mB 工业溶剂送入催化反应池萃取精炼，可稳定回收 1 块镓锭并产出贫化尾渣。",
        "Gallium-bearing leach residue comes from alkaline leaching of lean bauxite pulp and holds its associated gallium. Reprocess twelve lots in a catalytic reaction pool with two flotation reagent and 300 mB of industrial solvent to reliably recover one gallium ingot and one depleted gangue."),
    "platinum_charge": (
        "含铂炉料来自铂族混合精矿优先提铂，或铂钯母液、铂铱母液的加氢分离。将 1 份含铂炉料与 500 mB 熔盐介质投入熔融电解池精炼，可产出 1 块铂锭并回收 400 mB 熔盐介质。",
        "Platinum charge is obtained either by extracting platinum first from mixed platinum-group concentrate with hydrochloric acid or by splitting platinum-palladium or platinum-iridium liquor with hydrogen. Feed one charge and 500 mB of molten flux into a molten salt electrolyzer to refine one platinum ingot and reclaim 400 mB of molten flux."),
    "palladium_charge": (
        "含钯炉料来自铂族混合精矿优先提钯，或铂钯母液、钯铱母液的加氢分离。将 1 份含钯炉料与 500 mB 熔盐介质投入熔融电解池精炼，可产出 1 块钯锭并回收 400 mB 熔盐介质。",
        "Palladium charge is obtained either by extracting palladium first from mixed platinum-group concentrate with industrial solvent or by splitting platinum-palladium or palladium-iridium liquor with hydrogen. Feed one charge and 500 mB of molten flux into a molten salt electrolyzer to refine one palladium ingot and reclaim 400 mB of molten flux."),
    "platinum_palladium_liquor": (
        "铂钯母液保留了铂族混合精矿中的铂和钯，在催化反应池用氯气优先分离含铱炉料时同步产出。将 600 mB 铂钯母液与 180 mB 氢气送入催化反应池，可分离出含铂炉料和含钯炉料各一份。",
        "Platinum-palladium liquor retains platinum and palladium in solution after chlorine separates the iridium charge from mixed platinum-group concentrate. Feed 600 mB of this liquor with 180 mB of hydrogen into a catalytic reaction pool to recover one platinum charge and one palladium charge."),
    "platinum_iridium_liquor": (
        "铂铱母液保留了铂族混合精矿中的铂和铱，在催化反应池用工业溶剂优先分离含钯炉料时同步产出。将 600 mB 铂铱母液与 180 mB 氢气送入催化反应池，可分离出含铂炉料和含铱炉料各一份。",
        "Platinum-iridium liquor retains platinum and iridium in solution after industrial solvent separates the palladium charge from mixed platinum-group concentrate. Feed 600 mB of this liquor with 180 mB of hydrogen into a catalytic reaction pool to recover one platinum charge and one iridium charge."),
    "palladium_iridium_liquor": (
        "钯铱母液保留了铂族混合精矿中的钯和铱，在催化反应池用盐酸优先分离含铂炉料时同步产出。将 600 mB 钯铱母液与 180 mB 氢气送入催化反应池，可分离出含钯炉料和含铱炉料各一份。",
        "Palladium-iridium liquor retains palladium and iridium in solution after hydrochloric acid separates the platinum charge from mixed platinum-group concentrate. Feed 600 mB of this liquor with 180 mB of hydrogen into a catalytic reaction pool to recover one palladium charge and one iridium charge."),
})
