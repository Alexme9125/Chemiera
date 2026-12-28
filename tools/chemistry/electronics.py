"""Electronic assembly, semiconductor processing and paired host progression."""

CHIPS = {
    "power": ("电源管理", "Power Management", "长晶切片机", "crystal slicer"),
    "logic": ("逻辑", "Logic", "分立器件制造机", "discrete fabricator"),
    "memory": ("存储", "Memory", "自动焊接机", "soldering machine"),
    "signal": ("信号处理", "Signal Processing", "过滤机", "filter"),
    "processor": ("专用处理器", "Dedicated Processor", "晶圆加工机", "wafer processor"),
}
BOARDS = {
    "redstone": ("红石高级电路", "Redstone Circuit", "pending_board,carbon_resistor:2,paper_capacitor:2,solder:4", "m.advanced_circuit"),
    "silicon": ("硅高级电路", "Silicon Circuit", "m.circuit,transistor,diode,solder:2", "m.advanced_circuit:2"),
    "germanium": ("锗高级电路", "Germanium Circuit", "m.circuit,germanium_transistor,diode,solder:2", "m.advanced_circuit:2"),
    "si_control": ("硅控制板", "Silicon Control", "m.circuit,transistor:2,carbon_resistor,solder:2", "transistor_board"),
    "ge_control": ("锗控制板", "Germanium Control", "m.circuit,germanium_transistor:2,carbon_resistor,solder:2", "transistor_board"),
    "laminate": ("树脂控制板", "Laminated Control", "resin_board,transistor:2,diode,solder:2", "transistor_board:3"),
    "integrated": ("集成主控板", "Integrated Controller", "resin_board,power_chip,transistor_board,solder:4", "integrated_board"),
}
TITLES, NOTES, WIKI, LANG, ROWS = {}, {}, {}, {}, []
MACHINES = {
    "electronic_workbench": ("电子工作台", "Electronics Workbench", 6, 0, 1, 0),
    "soldering_machine": ("自动焊接机", "Automatic Soldering Machine", 4, 0, 1, 0),
    "smart_assembler": ("智能装配机", "Smart Assembler", 4, 0, 1, 0),
    "crystal_slicer": ("长晶切片机", "Crystal Slicer", 2, 1, 2, 0),
    "discrete_fabricator": ("分立器件制造机", "Discrete Device Fabricator", 2, 1, 2, 0),
    "cleanroom_controller": ("洁净室控制器", "Cleanroom Controller", 1, 0, 1, 0),
    "lithographer": ("光刻机", "Lithography Machine", 2, 2, 2, 0),
    "wafer_processor": ("晶圆加工机", "Wafer Processor", 1, 2, 1, 1),
    "chip_packager": ("芯片封装机", "Chip Packager", 3, 0, 1, 0),
    "consumer_assembler": ("消费电子装配机", "Consumer Electronics Assembler", 6, 0, 1, 0),
}


def materials(register):
    register("machine", "\n".join(f"{p} {v[0]} {v[1]}" for p, v in MACHINES.items()))
    register("tool", "soldering_iron 电烙铁 Soldering Iron")
    register("block", """clean_panel 洁净室壁板 Cleanroom Panel
clean_filter 层流过滤单元 Laminar Filter""")
    register("item", """pending_board 待焊高级电路板 Unfinished Advanced Circuit
carbon_resistor 碳膜电阻 Carbon Resistor
paper_capacitor 纸介电容 Paper Capacitor
solder 焊锡丝 Solder Wire
pure_silicon 高纯硅 High-Purity Silicon
pure_germanium 高纯锗 High-Purity Germanium
silicon_wafer 硅晶圆 Silicon Wafer
germanium_wafer 锗晶片 Germanium Wafer
diode 二极管 Diode
transistor 硅晶体管 Silicon Transistor
germanium_transistor 锗晶体管 Germanium Transistor
transistor_board 晶体管控制板 Transistor Control Board
resin_board 树脂基板 Resin Circuit Substrate
integrated_board 集成主控板 Integrated Controller Board
mask_blank 掩模基片 Photomask Blank
replication_module 复制机运算模块 Replication Module
powered_plate 供电合金板 Powered Alloy Plate
mobile_phone 手机 Mobile Phone
laptop 手提电脑 Laptop
graphics_card 显卡 Graphics Card""")
    register("fluid", """electronic_cleaner 电子级清洗液 Electronic Grade Cleaner
photoresist 光刻胶 Photoresist""")
    for k, (zh, en, *_rest) in BOARDS.items():
        register("item", f"drawing_{k} {zh}图纸 {en} Drawing")
    for k, (zh, en, *_rest) in CHIPS.items():
        register("item", f"""{k}_prototype {zh}原型板 {en} Prototype
{k}_design {zh}验证样板 Validated {en} Design
{k}_mask {zh}光刻掩模 {en} Photomask
{k}_pattern {zh}图形晶圆 Patterned {en} Wafer
{k}_die {zh}裸片 {en} Die""")
        register("item", "dedicated_processor 专用处理器 Dedicated Processor" if k == "processor"
                 else f"{k}_chip {zh}芯片 {en} Chip")


def row(key, machine, time, fe, src, dst, zh, en, principle, note, fluid="-", waste="-", equation=""):
    ROWS.append(f"{key} {machine} {time} {fe} 00 - {src} {fluid} {dst} {waste} | {equation} | {principle}")
    TITLES[key] = (zh, en)
    NOTES[key] = note


BOARD_NOTES = {
    "redstone": (
        "把 1 块待焊高级电路板、2 个碳膜电阻、2 个纸介电容与 4 份焊锡丝装入电子工作台。首次焊这款板需手持电烙铁右击 4 次，以后在本台再焊只需右击 1 次。完成后选中该配方，持纸右击可导出红石高级电路图纸。",
        "Load one unfinished advanced circuit, two carbon resistors, two paper capacitors and four solder wires into the electronics workbench. The first build takes four soldering iron clicks, and later copies on the same bench take one. Select this recipe and use paper on the bench to copy the redstone circuit drawing.",
        "手持红石高级电路图纸右击自动焊接机，再连续供给待焊高级电路板、碳膜电阻、纸介电容和焊锡丝即可自动产板。自动焊接机只保留最后导入的一张图纸，导入新图纸会替换原有设置。",
        "Use a redstone circuit drawing on the automatic soldering machine, then feed unfinished advanced circuits, carbon resistors, paper capacitors and solder wire for continuous production. This machine stores only its most recent drawing and replaces the previous one on import.",
        "把红石高级电路图纸导入智能装配机，设备会与已有图纸一起保存在内部图纸库中。配合车间控制器调度时，先在智能装配机上手选本工艺再刷调度卡登记，每批耗时 24 刻。",
        "Import the redstone circuit drawing into the smart assembler to store it alongside other saved drawings. When automating with a workshop controller, manually select this recipe before binding with a dispatch card; each batch finishes in 24 ticks.",
    ),
    "silicon": (
        "将 1 块普通电路板、1 枚硅晶体管、1 枚二极管与 2 份焊锡丝送入电子工作台，可焊出 2 块高级电路板。首次试焊用电烙铁右击 4 次，本台记下样板后再次制作只点 1 次，并可用纸导出硅高级电路图纸。",
        "Load one basic circuit, one silicon transistor, one diode and two solder wires into the electronics workbench to make two advanced circuits. Click four times with the soldering iron on the first run; saved copies need one click and can be exported onto paper as a silicon circuit drawing.",
        "持硅高级电路图纸右击自动焊接机后，即可用普通电路板与硅分立器件连续产板，每批产出 2 块高级电路板。自动焊接机每次只记住一张图纸，切换其他板型需重新导入对应图纸。",
        "Use a silicon circuit drawing on the automatic soldering machine to produce two advanced circuits per basic circuit continuously from silicon parts. Because the machine retains only one drawing, importing another board replaces this program.",
        "向智能装配机导入硅高级电路图纸后，可在 24 刻内完成双倍产出的高级电路板装配。本机能同时保存多份图纸，接入车间控制器前需先手选本工艺并用调度卡授权。",
        "Load the silicon circuit drawing into a smart assembler to output two advanced circuits every 24 ticks. The assembler keeps multiple drawings in memory; select this recipe manually before authorizing it with a dispatch card for a workshop controller.",
    ),
    "germanium": (
        "把 1 块普通电路板、1 枚锗晶体管、1 枚二极管与 2 份焊锡丝装入电子工作台，一次焊出 2 块高级电路板。首次焊接需持电烙铁右击 4 次，焊成后本台会保留记录，可用纸导出锗高级电路图纸。",
        "Load one basic circuit, one germanium transistor, one diode and two solder wires into the electronics workbench for two advanced circuits. The first build takes four soldering iron clicks; afterward the bench saves the design for one-click repeats and paper export as a germanium circuit drawing.",
        "将锗高级电路图纸导入自动焊接机，就能靠炼锌伴生的锗晶体管连续批量产出高级电路板，每批 2 块。机器只保存最近导入的一张图纸，改产其他电路板时会覆盖当前图纸。",
        "Load a germanium circuit drawing into the automatic soldering machine to run two-for-one advanced circuit assembly from zinc-derived germanium parts. Only the latest imported drawing stays active on this machine.",
        "将锗高级电路图纸加入智能装配机的图纸库，每 24 刻即可把普通电路板与锗器件装成 2 块高级电路板。由车间控制器统筹时，需先在机器上手选本工艺并刷调度卡加入许可单。",
        "Add the germanium circuit drawing to the smart assembler to assemble two advanced circuits in 24 ticks while keeping other drawings loaded. Select this recipe manually on the machine before registering it on a dispatch card.",
    ),
    "si_control": (
        "在电子工作台放入 1 块普通电路板、2 枚硅晶体管、1 个碳膜电阻与 2 份焊锡丝，焊出第一批晶体管控制板。首焊需用电烙铁右击 4 次，随后本台记下样板，持纸右击可导出硅控制板图纸。",
        "Place one basic circuit, two silicon transistors, one carbon resistor and two solder wires in the electronics workbench to solder a transistor control board. Four soldering iron clicks finish the first board; the bench then saves it for one-click repeats and paper export as a silicon control drawing.",
        "对自动焊接机右击硅控制板图纸后，机器会按每批 60 刻连续把普通电路板与硅晶体管焊成晶体管控制板。更换图纸会覆盖本工艺，机器不保留旧款记录。",
        "Use a silicon control drawing on the automatic soldering machine to produce transistor control boards continuously in 60-tick batches from basic circuits and silicon transistors. Loading another drawing replaces this setup.",
        "把硅控制板图纸导入智能装配机，可在 24 刻内完成晶体管控制板装配，同时保留其他板型图纸以便混产。配合车间控制器使用时，先手选本工艺再刷调度卡登记。",
        "Import the silicon control drawing into a smart assembler to build transistor control boards in 24 ticks alongside other saved designs. Manually select this recipe before binding it to a workshop controller with a dispatch card.",
    ),
    "ge_control": (
        "在电子工作台装入 1 块普通电路板、2 枚锗晶体管、1 个碳膜电阻与 2 份焊锡丝，手焊出晶体管控制板。首次制作需用电烙铁右击 4 次，完成后本台保存样板，可用纸导出锗控制板图纸。",
        "Load one basic circuit, two germanium transistors, one carbon resistor and two solder wires into the electronics workbench to build a transistor control board. Click four times with the soldering iron on the first run, then copy the saved design onto paper as a germanium control drawing.",
        "持锗控制板图纸右击自动焊接机，即可用锗晶体管持续生产晶体管控制板，支撑自动线与洁净室设备建造。本机仅记忆最后一张导入的图纸。",
        "Apply a germanium control drawing to the automatic soldering machine to mass-produce transistor control boards from germanium transistors for cleanroom and automation equipment. The machine stores only one drawing at a time.",
        "将锗控制板图纸导入智能装配机，可与其他电路板图纸共存并按 24 刻每批高速装配。接入车间控制器前需先手选本配方，再用调度卡登记进许可单。",
        "Import the germanium control drawing into a smart assembler for 24-tick production while keeping your other drawings stored. Select this recipe manually before registering it with a dispatch card.",
    ),
    "laminate": (
        "把 1 块树脂基板、2 枚硅晶体管、1 枚二极管与 2 份焊锡丝放入电子工作台，一次焊出 3 块晶体管控制板。首焊需用电烙铁右击 4 次，留样后可用纸导出树脂控制板图纸，供自动化设备复用。",
        "Load one resin circuit substrate, two silicon transistors, one diode and two solder wires into the electronics workbench to solder three transistor control boards at once. Click four times with the soldering iron on the first build, then export the laminated control drawing onto paper.",
        "将树脂控制板图纸导入自动焊接机，每批 60 刻就能产出 3 块晶体管控制板，产量是普通电路板路线的三倍。切换其他板型时，新图纸会替换当前保存的图纸。",
        "Use a laminated control drawing on the automatic soldering machine to turn each resin circuit substrate into three transistor control boards every 60 ticks. Importing a different drawing overwrites this one.",
        "把树脂控制板图纸加入智能装配机图纸库，每 24 刻可产出 3 块晶体管控制板，适合大规模车间供料。使用车间控制器前，请先在机器界面手选本配方再刷调度卡。",
        "Store the laminated control drawing in a smart assembler to output three transistor control boards every 24 ticks. Select this recipe on the machine before adding it to a workshop controller with a dispatch card.",
    ),
    "integrated": (
        "将 1 块树脂基板、1 枚电源管理芯片、1 块晶体管控制板与 4 份焊锡丝送入电子工作台，焊出集成主控板。首次焊接需持电烙铁右击 4 次，完成后本台保存样板，可用纸导出集成主控板图纸。",
        "Load one resin circuit substrate, one power management chip, one transistor control board and four solder wires into the electronics workbench to solder an integrated controller board. Four soldering iron clicks complete the first board; afterward the bench saves it for one-click repeats and paper export.",
        "持集成主控板图纸右击自动焊接机，就能用电源管理芯片连续组装集成主控板，供 MFSU 与高阶机器使用。本机只记住最新导入的一张图纸。",
        "Use an integrated controller drawing on the automatic soldering machine to build integrated controller boards continuously for MFSUs and late-game machines. Only the most recent drawing stays loaded.",
        "将集成主控板图纸导入智能装配机，24 刻即可完成一批主控板装配，且不覆盖机内其他图纸。配合车间控制器混产时，先手选本工艺再用调度卡登记许可。",
        "Load the integrated controller drawing into a smart assembler to build integrated controller boards in 24 ticks without losing other saved designs. Select this recipe manually before registering it with a dispatch card.",
    ),
}

for key, (zh, en, src, dst) in BOARDS.items():
    b_zh_w, b_en_w, b_zh_s, b_en_s, b_zh_a, b_en_a = BOARD_NOTES[key]
    for machine, method, label, time, fe, p_zh, p_en in [
        ("electronic_workbench", "手焊", "Hand solder", 40, 8, b_zh_w, b_en_w),
        ("soldering_machine", "自动焊接", "Solder", 60, 32, b_zh_s, b_en_s),
        ("smart_assembler", "智能装配", "Assemble", 24, 96, b_zh_a, b_en_a),
    ]:
        row(f"{machine}_{key}", machine, time, fe, src, dst, method + zh, label + " " + en, p_zh, p_en)

row("zone_silicon", "cat", 280, 180, "m.silicon_dioxide_dust:4,char_dust:8", "pure_silicon:2",
    "硅还原与区熔", "Silicon reduction and refining",
    "用炭粉还原二氧化硅粉，再将区熔提纯合并在同一批次中，每批产出 2 份高纯硅和 800 mB 一氧化碳。开机前请为一氧化碳预留液体出口，高纯硅随后送入长晶切片机制取硅晶圆。",
    "Charcoal powder reduces silicon dioxide dust with zone refining in the same batch to produce two high-purity silicon and 800 mB of carbon monoxide. Leave an outlet tank open for carbon monoxide and send the silicon to a crystal slicer.",
    waste="carbon_monoxide:800", equation="SiO2 + 2C → Si + 2CO")
row("recover_germanium", "cat", 200, 100, "zinc_calcine,activated_carbon", "pure_germanium,spent_tailings",
    "锌焙砂伴生锗回收", "Germanium from zinc calcine",
    "用盐酸浸取含锌焙砂并加入活性炭分离伴生锗，每批产出 1 份高纯锗、1 份贫化尾渣和 700 mB 含锌浸出液。含锌浸出液照常送往过滤机继续炼锌，不耽误原有锌产线。",
    "Leach zinc calcine with hydrochloric acid and activated carbon to recover one high-purity germanium, one depleted gangue and 700 mB of zinc leachate per batch. Route the zinc leachate to a filter to continue normal zinc refining.",
    "m.hydrochloric_acid:600", "zinc_leachate:700")
row("purify_cleaner", "cat", 120, 96, "activated_carbon", "-",
    "精滤电子级清洗液", "Electronic cleaner filtration",
    "用活性炭吸附 800 mB 蒸馏水与 200 mB 乙醇中的杂质，精滤得到 900 mB 电子级清洗液。它能把分立器件产率提高一半；配制光刻胶和制版，以及洁净室里的光刻与晶圆加工也都要用到它。",
    "Activated carbon removes impurities from 800 mB of distilled water and 200 mB of ethanol to yield 900 mB of electronic grade cleaner. Use it to boost discrete device yield by 50% and to supply photoresist mixing, mask making, lithography and wafer processing.",
    "m.distilled_water:800,m.ethanol:200", "electronic_cleaner:900")
row("mix_resist", "cat", 160, 120, "phenolic", "-",
    "配制光刻胶", "Photoresist preparation",
    "将 1 份酚醛树脂溶于 250 mB 乙酸乙酯和 150 mB 电子级清洗液，配制出 400 mB 可在硅晶圆表面均匀成膜的光刻胶。每批光刻消耗 100 mB，一批产物可供四次曝光。",
    "Dissolve one phenolic resin in 250 mB of ethyl acetate and 150 mB of electronic grade cleaner to prepare 400 mB of photoresist. Each lithography exposure consumes 100 mB, so one batch covers four wafers.",
    "ethanoate:250,electronic_cleaner:150", "photoresist:400")

row("grow_silicon", "crystal_slicer", 160, 96, "pure_silicon", "silicon_wafer:4",
    "硅单晶切片", "Silicon crystal slicing",
    "在长晶切片机中提拉单晶硅并切成 4 片硅晶圆，消耗 200 mB 蒸馏水冲洗切屑，无需洁净室。硅晶圆既可制造分立器件，也是所有芯片光刻的唯一基片。",
    "Grow and slice one high-purity silicon into four silicon wafers using 200 mB of distilled water to rinse cutting debris. No cleanroom is needed; wafers feed both discrete device fabrication and all chip lithography.",
    "m.distilled_water:200")
row("grow_germanium", "crystal_slicer", 160, 96, "pure_germanium", "germanium_wafer:2",
    "锗单晶切片", "Germanium crystal slicing",
    "将 1 份高纯锗提拉单晶并切成 2 片锗晶片，同时通入 200 mB 蒸馏水带走切屑，可在普通厂房运行。锗晶片专供分立器件制造机生产锗晶体管和二极管。",
    "Pull a germanium single crystal and slice it into two germanium wafers with 200 mB of distilled water outside any cleanroom. Send the wafers to a discrete device fabricator for germanium transistors and diodes.",
    "m.distilled_water:200")

row("devices_silicon", "discrete_fabricator", 120, 72, "silicon_wafer,m.copper_plate", "transistor:4,diode:4",
    "硅器件制造", "Silicon devices",
    "在封闭腔室内用 1 片硅晶圆、1 块铜板与 250 mB 蒸馏水完成掺杂和引线，产出 4 枚硅晶体管和 4 枚二极管。本工艺无需洁净室，改用电子级清洗液可把产量提高到各 6 枚。",
    "Dope and bond one silicon wafer with a copper plate and 250 mB of distilled water in a sealed chamber to make four silicon transistors and four diodes. No cleanroom is needed; switching to electronic grade cleaner raises output to six of each.",
    "m.distilled_water:250")
row("devices_silicon_clean", "discrete_fabricator", 120, 72, "silicon_wafer,m.copper_plate", "transistor:6,diode:6",
    "硅器件精制", "Precision silicon devices",
    "改用 100 mB 电子级清洗液替代蒸馏水，同样 1 片硅晶圆和 1 块铜板可稳定产出 6 枚硅晶体管和 6 枚二极管，比水洗路线多收一半器件，且无需洁净室。",
    "Replace distilled water with 100 mB of electronic grade cleaner to yield six silicon transistors and six diodes from one silicon wafer and one copper plate. This raises yield by 50% without requiring a cleanroom.",
    "electronic_cleaner:100")
row("devices_germanium", "discrete_fabricator", 120, 72, "germanium_wafer,m.copper_plate", "germanium_transistor:2,diode:2",
    "锗器件制造", "Germanium devices",
    "用 1 片锗晶片、1 块铜板与 250 mB 蒸馏水在封闭机台内制出 2 枚锗晶体管和 2 枚二极管，无需洁净室。改通电子级清洗液时，每片产出增至各 3 枚。",
    "Process one germanium wafer with a copper plate and 250 mB of distilled water outside the cleanroom to obtain two germanium transistors and two diodes. Switching to electronic grade cleaner increases output to three of each.",
    "m.distilled_water:250")
row("devices_germanium_clean", "discrete_fabricator", 120, 72, "germanium_wafer,m.copper_plate", "germanium_transistor:3,diode:3",
    "锗器件精制", "Precision germanium devices",
    "以 100 mB 电子级清洗液冲洗加工，1 片锗晶片配 1 块铜板可得 3 枚锗晶体管和 3 枚二极管，比水洗多出一半成品。机器可直接放在普通车间。",
    "Use 100 mB of electronic grade cleaner with one germanium wafer and one copper plate to yield three germanium transistors and three diodes, 50% more than with distilled water. No cleanroom is required.",
    "electronic_cleaner:100")

CHIP_PROCESS_NOTES = {
    "power": (
        "把 1 块晶体管控制板、2 个线圈、1 块树脂基板与 4 份焊锡丝放进电子工作台，持电烙铁右击 4 次完成手焊。原型板不存入工作台图纸库，取出后须右击正在运行的长晶切片机完成验证。",
        "Load one transistor control board, two coils, one resin circuit substrate and four solder wires into the electronics workbench, then click four times with the soldering iron. Prototypes are not saved to the bench library; use the finished board on a running crystal slicer to validate it.",
        "在长晶切片机中投入电源管理验证样板、1 片掩模基片与 50 mB 电子级清洗液，制成电源管理光刻掩模。验证样板会随成品一同退回，可无限次重复制版，且无需洁净室。",
        "Combine a validated power management design, one photomask blank and 50 mB of electronic grade cleaner in a crystal slicer to make a photomask. The validated design returns intact for unlimited reuse and no cleanroom is needed.",
        "将光刻机放在洁净室内，投入 1 片硅晶圆与电源管理光刻掩模，通入 100 mB 光刻胶和 100 mB 电子级清洗液完成曝光显影。掩模随图形晶圆退回以便循环使用；洁净度低于本批要求时机器会暂停等待恢复。",
        "Run the lithography machine inside a cleanroom with one silicon wafer, the power management photomask, 100 mB of photoresist and 100 mB of electronic grade cleaner. The mask returns with the patterned wafer for reuse, and the batch pauses if air purity drops below its active threshold.",
        "在洁净室内的晶圆加工机中，用 150 mB 电子级清洗液与 100 mB 三氯化铁蚀刻液处理电源管理图形晶圆。洁净度达到 60%、80%、95% 时分别锁定 2、3、4 枚裸片；交付优先在 60% 开工，节料优先等到 95%，中途净化不足会保进度暂停，废蚀刻液可送催化反应池回收铜。",
        "Etch and dice a patterned power management wafer inside a cleanroom using 150 mB of electronic grade cleaner and 100 mB of ferric chloride etchant. Startup locks two, three or four dies at 60%, 80% or 95% purity (Fast starts at 60%, Yield waits for 95%); purity drops pause the batch safely, and the 100 mB of spent etchant yields recoverable copper.",
        "在洁净室外的芯片封装机中，用 2 份导电银浆和 1 份聚乙烯树脂封装电源管理裸片，耗时 90 刻得到 1 枚电源管理芯片。芯片用于集成主控板与供电合金板，也用于量子靴和采矿设备；换用银钯浆可缩短封装时间。",
        "Package one power management die outside the cleanroom with two conductive silver paste and one polyethylene in 90 ticks to get one power management chip for integrated controller boards, powered alloy plates, quantum boots and mining equipment. Switch to silver-palladium paste for faster bonding.",
        "改用 1 份银钯浆与 1 份聚乙烯树脂在芯片封装机中封装电源管理裸片，耗时从 90 刻缩短至 36 刻，成品仍为 1 枚电源管理芯片。本机无需放入洁净室。",
        "Replace silver paste with one silver-palladium paste and one polyethylene in the chip packager to cut power management chip bonding time from 90 ticks to 36 ticks. No cleanroom is required.",
    ),
    "logic": (
        "在电子工作台装入 2 块晶体管控制板、2 枚二极管、1 块树脂基板与 4 份焊锡丝，持电烙铁右击 4 次焊出逻辑原型板。原型板不会记入图纸库，取出后须右击正在运行的分立器件制造机验证。",
        "Load two transistor control boards, two diodes, one resin circuit substrate and four solder wires into the electronics workbench and click four times with the soldering iron. Prototypes are never saved to the bench library; use the prototype on a running discrete device fabricator to validate it.",
        "在长晶切片机中把逻辑验证样板、1 片掩模基片与 50 mB 电子级清洗液加工成逻辑光刻掩模。工序无需洁净室，验证样板完好退回，可供后续继续制版。",
        "Place a validated logic design, one photomask blank and 50 mB of electronic grade cleaner in a crystal slicer to produce a logic photomask. No cleanroom is needed, and the validated design returns undamaged for reuse.",
        "在洁净室内的光刻机中放入 1 片硅晶圆与逻辑光刻掩模，通入光刻胶和电子级清洗液各 100 mB，产出逻辑图形晶圆并回收掩模。交付优先需洁净度 60%，节料优先需 95%，空气不达标时会暂停待恢复。",
        "Expose one silicon wafer with a logic photomask, 100 mB of photoresist and 100 mB of electronic grade cleaner inside a cleanroom lithography machine. The photomask returns for recycling; Fast mode needs 60% purity, Yield mode waits for 95%, and purity drops pause the batch.",
        "在洁净室内的晶圆加工机中，以 150 mB 电子级清洗液和 100 mB 三氯化铁蚀刻液切出逻辑裸片，同时排出 100 mB 废蚀刻液。开机时按 60%、80%、95% 洁净度锁定 2、3、4 枚良品，节料优先可保证满产 4 枚，中途洁净度滑落会暂停并保留进度。",
        "Process a patterned logic wafer inside a cleanroom with 150 mB of electronic grade cleaner and 100 mB of ferric chloride etchant, producing 100 mB of spent etchant for copper recovery. Cleanroom purity of 60%, 80% or 95% locks two, three or four dies at startup; Yield mode waits for 95%, and purity loss pauses without losing progress.",
        "在室外芯片封装机中用 2 份导电银浆和 1 份聚乙烯树脂把逻辑裸片封装为逻辑芯片，每枚用时 90 刻。逻辑芯片用于复制机运算模块、量子护腿和显卡，也用于建造智能装配机与车间控制器；改用银钯浆能加快生产。",
        "Bond one logic die with two conductive silver paste and one polyethylene outside the cleanroom in 90 ticks to make one logic chip for replication modules, quantum leggings, smart assemblers, workshop controllers and graphics cards. Silver-palladium paste speeds up this step.",
        "在芯片封装机中改用 1 份银钯浆和 1 份聚乙烯树脂封装逻辑裸片，用时由 90 刻降至 36 刻，产出 1 枚逻辑芯片。封装工序不需要洁净室环境。",
        "Use one silver-palladium paste and one polyethylene in the chip packager to cut logic chip bonding time from 90 ticks to 36 ticks. This step runs outside the cleanroom.",
    ),
    "memory": (
        "在电子工作台放入 1 块晶体管控制板、4 个纸介电容、1 块树脂基板与 4 份焊锡丝，持电烙铁右击 4 次手焊出存储原型板。完成后取出原型板，右击正在运行的自动焊接机即可通过验证。",
        "Load one transistor control board, four paper capacitors, one resin circuit substrate and four solder wires into the electronics workbench and click four times with the soldering iron. Take the finished memory prototype and use it on a running automatic soldering machine to validate it.",
        "在长晶切片机中将存储验证样板与 1 片掩模基片、50 mB 电子级清洗液配合制成存储光刻掩模。本步不要求洁净室，验证样板会完整退回以备反复制版。",
        "Feed a validated memory design, one photomask blank and 50 mB of electronic grade cleaner into a crystal slicer to fabricate a memory photomask. No cleanroom is needed and the validated design returns for reuse.",
        "在洁净室光刻机中投入 1 片硅晶圆、存储光刻掩模、100 mB 光刻胶和 100 mB 电子级清洗液，得到存储图形晶圆并回收掩模。请将退回的掩模送回输入槽循环使用，洁净度不足时批次会自动暂停。",
        "Coat, expose and develop one silicon wafer with a memory photomask, 100 mB of photoresist and 100 mB of electronic grade cleaner inside a cleanroom. Loop the returned photomask back to the input; the batch pauses if air purity drops below the mode threshold.",
        "在洁净室晶圆加工机中通入 150 mB 电子级清洗液和 100 mB 三氯化铁蚀刻液，将存储图形晶圆加工成 2 至 4 枚存储裸片并排出 100 mB 废蚀刻液。交付优先在洁净度 60% 开工，节料优先等到 95% 拿满 4 枚，掉档时暂停保进度。",
        "Etch a patterned memory wafer inside a cleanroom with 150 mB of electronic grade cleaner and 100 mB of ferric chloride etchant to cut two to four memory dies and 100 mB of spent etchant. Fast mode starts at 60% purity while Yield mode waits for 95% for all four dies, pausing safely if purity falls.",
        "在洁净室外的芯片封装机中，用 2 份导电银浆和 1 份聚乙烯树脂将存储裸片封成存储芯片，耗时 90 刻。存储芯片用于复制机运算模块、智能装配机与车间控制器，也用于各类采矿控制卡和三款消费电子产品。",
        "Encapsulate one memory die outside the cleanroom using two conductive silver paste and one polyethylene in 90 ticks to yield one memory chip for replication modules, smart assemblers, workshop controllers, mining control cards and all three consumer electronics products.",
        "在芯片封装机中用 1 份银钯浆配合 1 份聚乙烯树脂封装存储裸片，单枚封装时间缩短到 36 刻，产量仍为 1 枚存储芯片，无需洁净室。",
        "Bond one memory die with one silver-palladium paste and one polyethylene outside the cleanroom to cut memory chip packaging time from 90 ticks to 36 ticks.",
    ),
    "signal": (
        "把 1 块晶体管控制板、1 个镓基传感器、1 块树脂基板与 4 份焊锡丝放入电子工作台，持电烙铁右击 4 次完成手焊。取出信号处理原型板后，右击正在运行的过滤机即可转为验证样板。",
        "Load one transistor control board, one gallium sensor, one resin circuit substrate and four solder wires into the electronics workbench, then click four times with the soldering iron. Use the completed signal processing prototype on a running filter to turn it into a validated design.",
        "在长晶切片机中投入信号处理验证样板、1 片掩模基片与 50 mB 电子级清洗液，制得信号处理光刻掩模。无需洁净室，验证样板会原样退回供重复制版。",
        "Combine a validated signal processing design, one photomask blank and 50 mB of electronic grade cleaner in a crystal slicer to produce a photomask. The design returns intact for repeated mask making outside the cleanroom.",
        "在洁净室光刻机中用 1 片硅晶圆、信号处理光刻掩模、100 mB 光刻胶和 100 mB 电子级清洗液曝光显影，产出信号处理图形晶圆。掩模可随成品收回循环使用，洁净度跌破档位时会暂停等待净化。",
        "Expose one silicon wafer with a signal processing photomask, 100 mB of photoresist and 100 mB of electronic grade cleaner in a cleanroom lithography machine. Recycle the returned photomask; processing pauses if purity drops below its locked threshold.",
        "在洁净室晶圆加工机中通入 150 mB 电子级清洗液和 100 mB 三氯化铁蚀刻液，蚀刻切割信号处理图形晶圆。洁净度 60%、80%、95% 对应 2、3、4 枚裸片；想稳定拿到 4 枚请切到节料优先，废蚀刻液可回收铜和再生蚀刻液。",
        "Dice a patterned signal processing wafer inside a cleanroom using 150 mB of electronic grade cleaner and 100 mB of ferric chloride etchant. Purity at 60%, 80% or 95% locks two, three or four dies; switch to Yield mode for four every time and send the 100 mB of spent etchant to copper recovery.",
        "在室外芯片封装机中用 2 份导电银浆与 1 份聚乙烯树脂封装信号处理裸片，耗时 90 刻得到信号处理芯片。信号处理芯片用于量子头盔、手机和显卡，也用于智能采矿机、车间控制器与无线通信终端。",
        "Package one signal processing die outside the cleanroom with two conductive silver paste and one polyethylene in 90 ticks to get one chip for quantum helmets, smart miners, workshop controllers, radio terminals, mobile phones and graphics cards.",
        "在芯片封装机中改用 1 份银钯浆和 1 份聚乙烯树脂封装信号处理裸片，每枚仅需 36 刻即可产出 1 枚信号处理芯片，且无需洁净室。",
        "Use one silver-palladium paste and one polyethylene in the chip packager outside the cleanroom to cut signal processing chip bonding time from 90 ticks down to 36 ticks.",
    ),
    "processor": (
        "在电子工作台集齐逻辑、存储、电源管理和信号处理四类基础芯片各 1 枚，再配 1 块树脂基板与 4 份焊锡丝，持电烙铁右击 6 次焊出专用处理器原型板。随后右击正在运行的晶圆加工机完成验证。",
        "Load one logic, memory, power management and signal processing chip together with one resin circuit substrate and four solder wires into the electronics workbench, then click six times with the soldering iron. Validate the prototype by using it on a running wafer processor.",
        "在长晶切片机中把专用处理器验证样板、1 片掩模基片和 50 mB 电子级清洗液加工成专用处理器光刻掩模。本工艺无需洁净室，验证样板会完好退回以备反复制版。",
        "Load a validated dedicated processor design, one photomask blank and 50 mB of electronic grade cleaner into a crystal slicer to make a photomask. No cleanroom is required, and the validated design returns for reuse.",
        "在洁净室光刻机中以 1 片硅晶圆、专用处理器光刻掩模以及各 100 mB 光刻胶和电子级清洗液完成光刻，产出图形晶圆并退回掩模。洁净度低于设定阈值时批次暂停，恢复后接着曝光。",
        "Expose one silicon wafer with a dedicated processor photomask, 100 mB of photoresist and 100 mB of electronic grade cleaner inside a cleanroom. The mask returns for reuse, and the batch pauses safely if cleanroom purity drops below its threshold.",
        "在洁净室晶圆加工机中通入 150 mB 电子级清洗液和 100 mB 三氯化铁蚀刻液，切出 2 至 4 枚专用处理器裸片并排出 100 mB 废蚀刻液。开机时按 60%、80%、95% 洁净度锁定良品数，切换节料优先可等满 95% 再开工，中途掉档不损料。",
        "Etch and dice a patterned dedicated processor wafer in a cleanroom with 150 mB of electronic grade cleaner and 100 mB of ferric chloride etchant for two to four dies plus 100 mB of spent etchant. Startup locks yield at 60%, 80% or 95% purity; Yield mode waits for 95%, and purity drops pause the batch intact.",
        "在洁净室外的芯片封装机中，用 2 份导电银浆和 1 份聚乙烯树脂在 90 刻内将专用处理器裸片封为专用处理器。专用处理器用于制造智能装配机与工业试验台，也用于矿场调度卡和手提电脑。",
        "Package one dedicated processor die outside the cleanroom with two conductive silver paste and one polyethylene in 90 ticks to obtain a dedicated processor for smart assemblers, mine dispatch cards, industrial test stations and laptops.",
        "在芯片封装机中改用 1 份银钯浆与 1 份聚乙烯树脂封装专用处理器裸片，封装耗时从 90 刻减至 36 刻，产出 1 枚专用处理器，无需洁净室。",
        "Encapsulate one dedicated processor die outside the cleanroom with one silver-palladium paste and one polyethylene to cut bonding time from 90 ticks to 36 ticks.",
    ),
}

for k, (zh, en, device, target) in CHIPS.items():
    parts = {"logic": "transistor_board:2,diode:2", "power": "transistor_board,m.coil:2",
             "signal": "transistor_board,sensor", "memory": "transistor_board,paper_capacitor:4",
             "processor": "logic_chip,memory_chip,power_chip,signal_chip"}[k]
    (p_zh, p_en, m_zh, m_en, e_zh, e_en, d_zh, d_en, pk_zh, pk_en, pf_zh, pf_en) = CHIP_PROCESS_NOTES[k]
    row("prototype_" + k, "electronic_workbench", 80, 24, parts + ",resin_board,solder:4", k + "_prototype",
        "试制" + zh + "原型板", en + " prototype", p_zh, p_en)
    row("mask_" + k, "crystal_slicer", 100, 80, k + "_design,mask_blank", k + "_mask," + k + "_design",
        zh + "制版", en + " mask making", m_zh, m_en, "electronic_cleaner:50")
    row("expose_" + k, "lithographer", 200, 160, "silicon_wafer," + k + "_mask", k + "_pattern," + k + "_mask",
        zh + "光刻", en + " exposure", e_zh, e_en, "photoresist:100,electronic_cleaner:100")
    row("dice_" + k, "wafer_processor", 240, 192, k + "_pattern", k + "_die:4",
        zh + "晶圆加工", en + " wafer processing", d_zh, d_en, "electronic_cleaner:150,ferric_etchant:100", "spent_etchant:100")
    for fast, n_zh, n_en in ((False, pk_zh, pk_en), (True, pf_zh, pf_en)):
        paste = "silver_palladium_paste" if fast else "conductive_paste:2"
        row("package_" + k + ("_fast" if fast else ""), "chip_packager", 36 if fast else 90, 96,
            f"{k}_die,{paste},polyethylene", "dedicated_processor" if k == "processor" else k + "_chip",
            zh + ("银钯封装" if fast else "封装"), en + (" fast packaging" if fast else " packaging"), n_zh, n_en)

row("assemble_mobile_phone", "consumer_assembler", 240, 160,
    "integrated_board,signal_chip,memory_chip,optical_crystal,manganese_cell,polyethylene", "mobile_phone",
    "手机总装", "Mobile phone assembly",
    "在消费电子装配机中把集成主控板、信号处理芯片、存储芯片、密封光学晶体、锰碱电芯与聚乙烯树脂装成手机，无需洁净室。安装经贸纪元后，成品可向已签约村庄的电子店交货。",
    "Assemble an integrated controller board, signal processing chip, memory chip, sealed optical crystal, alkaline manganese cell and polyethylene into a mobile phone outside the cleanroom. With Monetera, deliver mobile phones to contracted village electronics stores.")
row("assemble_laptop", "consumer_assembler", 240, 160,
    "integrated_board,dedicated_processor,memory_chip:2,aluminium_plate:2,optical_crystal:2,m.lithium_iron_phosphate_battery", "laptop",
    "手提电脑总装", "Laptop assembly",
    "在消费电子装配机中装入集成主控板、专用处理器、2 枚存储芯片、2 块铝板、2 份密封光学晶体和磷酸铁锂电池，制成手提电脑。安装经贸纪元后，手提电脑可供电子店订单，也能用于升级村庄事务所。",
    "Combine an integrated controller board, dedicated processor, two memory chips, two aluminium plates, two sealed optical crystals and a lithium iron phosphate battery into a laptop. With Monetera, laptops fulfill village electronics store orders and upgrade village offices.")
row("assemble_graphics_card", "consumer_assembler", 240, 160,
    "resin_board,logic_chip:2,memory_chip:2,signal_chip,m.copper_plate:2,m.electric_motor", "graphics_card",
    "显卡总装", "Graphics card assembly",
    "在消费电子装配机中用树脂基板、2 枚逻辑芯片、2 枚存储芯片、1 枚信号处理芯片、2 块铜板和电动马达装成显卡，无需洁净室。安装经贸纪元后，成品可交付给已签约村庄的电子店。",
    "Assemble a resin circuit substrate, two logic chips, two memory chips, one signal processing chip, two copper plates and an electric motor into a graphics card outside the cleanroom. With Monetera, supply graphics cards to village electronics stores.")


def recipes():
    from model import SPECS, crafts, add
    SPECS.update({p: (p, *m[2:]) for p, m in MACHINES.items()})
    crafts("""
electronics_bench electronic_workbench GIG/PCP/IMI v.glass m.iron_plate m.copper_plate m.circuit m.machine
iron_tip soldering_iron __C/_T_/I__ m.copper_plate m.tin_cable m.iron_casing
solder_wire solder:16 * m.tin_ingot m.copper_cable
carbon_resistor carbon_resistor:8 * v.charcoal m.copper_cable
paper_capacitor paper_capacitor:8 * v.paper m.tin_plate
soldering_machine soldering_machine GIG/BCB/PMP v.glass soldering_iron transistor_board m.electric_motor m.iron_plate m.machine
crystal_slicer crystal_slicer GOG/AMA/PBP m.reinforced_glass optical_crystal m.advanced_circuit m.electric_motor aluminium_plate m.machine
discrete_fabricator discrete_fabricator GTG/ACA/PMP m.reinforced_glass m.iron_tank m.advanced_circuit m.coil aluminium_plate m.machine
mask_blank mask_blank:2 * optical_crystal m.reinforced_glass
resin_board resin_board:2 * phenolic_sheet etched_board m.copper_plate
clean_panel clean_panel:8 GPG/PSP/GLG v.glass aluminium_plate m.steel_plate seal
clean_filter clean_filter:2 FCF/MEM/FPF filter_mesh activated_carbon magnet m.electric_motor clean_panel
cleanroom_controller cleanroom_controller FSF/TCT/PMP clean_filter sensor transistor_board m.advanced_circuit clean_panel m.advanced_machine
lithographer lithographer GOG/STS/PMP m.reinforced_glass optical_crystal sensor transistor_board clean_panel m.advanced_machine
wafer_processor wafer_processor GTG/BCB/PMP m.reinforced_glass m.iron_tank transistor_board m.coil clean_panel m.advanced_machine
chip_packager chip_packager GIG/BEB/PMP m.reinforced_glass soldering_iron transistor_board m.electric_motor aluminium_plate m.machine
smart_assembler smart_assembler LPL/BSB/AMA logic_chip dedicated_processor integrated_board soldering_machine memory_chip m.advanced_machine
consumer_assembler consumer_assembler GTG/ESE/PBP m.reinforced_glass integrated_board m.electric_motor soldering_machine aluminium_plate m.advanced_machine
""")
    add("electronics", "\n".join(ROWS))

LANG.update({"gui.chera.fab."+k:v for k,v in {
    "target":("请接入正在运行的%s。","Use this on a running %s."),
    "validated":("功能验证通过。在长晶切片机中用样板和掩模基片制版。","Validated. Pair the design with a mask blank in a crystal slicer."),
    "busy":("请先完成当前批次。","Finish the current batch first."),
    "loaded":("已导入图纸，共 %s 份。","Drawing imported. %s stored."),
    "unsaved":("还没有这款样板。先焊好一块，再用纸复制图纸。","Solder this board before copying its drawing onto paper."),
    "export":("已将样板复制到图纸。","Drawing copied."),
    "ingredients":("检查配方、元件、焊锡和暂停开关。","Check recipe, components, solder and pause switch."),
    "joint":("焊接进度 %s / %s","Solder joints %s / %s"),
    "state_14":("等待手焊","Use iron"),
    "state_15":("缺少图纸","Need drawing"),
    "state_16":("等待净化","Purifying"),
    "state_17":("层流净化","Filtering"),
    "air":("洁净度 %s%%","Purity %s%%"),
    "patterns":("样板 %s 份","Drawings %s"),
    "pads":("焊点 %s","Joints %s"),
    "dies":("良品 %s / 4","Good %s / 4"),
    "recipe":("配方","Recipe"),
    "quick":("交付","Fast"),
    "save":("节料","Yield"),
    "range":("%s ×2–4","%s ×2–4"),
    "strategy":("交付优先在洁净度达到 60 时开工，节料优先等待 95。换档只影响下一批，接管后由控制器设置。","Start at 60 for speed or 95 for yield. Changes apply to the next batch. The controller sets this on managed machines."),
    "manual":("备齐材料后用电烙铁右击，焊好后用纸复制图纸","Load parts, use the iron, then copy with paper"),
    "automatic":("手持图纸右击导入焊接样板","Use a drawing to load a design"),
    "room":("西北底角放控制器，壁板封边，顶装过滤单元，墙装铁门","NW floor corner, panel edges, roof filters, iron door"),
    "grades":("洁净度达到 60、80、95 时，每片分别合格 2、3、4 枚","Purity 60 / 80 / 95 yields 2 / 3 / 4 dies"),
}.items()})

WIKI.update({
    # 10 machines
    "electronic_workbench": (
        "电子工作台用于手焊各类电路板与五种芯片原型板，并把焊好的电路板样板导出成图纸。接通电源并装齐元件和焊锡丝后，持电烙铁右击机器完成焊点。首次制作某款电路板时，每种原料需右击一次，焊成后本台会记下样板，再做同款只需右击一次。芯片原型板不存入图纸库，每次都要按原料种类逐点焊接。选中已保存的电路板配方并持纸右击可导出图纸，也能持图纸右击导入到其他工作台。电子工作台必须手焊，不能由车间控制器自动接管。",
        "The electronics workbench hand-solders circuit boards and all five chip prototypes, and exports saved board designs onto paper. Supply FE power and the required parts, then use a soldering iron on the bench to finish each joint. The first copy of a board takes one click per ingredient type, while saved boards on the same bench need only one click thereafter. Chip prototypes are not stored in the library and always require one click per ingredient type. Select a saved board recipe and use paper to copy its drawing, or use a drawing on another bench to teach it. Workshop controllers cannot automate this bench.",
    ),
    "soldering_machine": (
        "自动焊接机按导入的电路板图纸连续焊接成品，无需手拿电烙铁。持任意电路板图纸右击机器即可装入工艺，每批耗时 60 刻、耗电 32 FE/t，支持全部七款电路板配方。本机只保留最新导入的一张图纸，换图会覆盖旧款。它可以接入车间控制器进行自动化排产，也是存储原型板运行验证的目标设备。",
        "The automatic soldering machine continuously builds circuit boards from an imported drawing without a soldering iron. Use any board drawing on the machine to program it; each batch runs for 60 ticks at 32 FE/t across all seven board recipes. Only the most recent drawing stays loaded, so importing another replaces the previous one. It works with a workshop controller and also validates the memory prototype while running.",
    ),
    "smart_assembler": (
        "智能装配机可同时保存多份电路板图纸，以 24 刻每批、96 FE/t 的速度装配七款电路板。依次持多张图纸右击机器，每张图纸都会加入内部图纸库，不会覆盖旧款。搭配车间控制器混产时，先在智能装配机上手选每条允许的配方，再用调度卡分别登记，控制器就能在批次之间按订单自动切换板型。",
        "The smart assembler stores multiple board drawings at once and runs all seven board recipes in 24 ticks at 96 FE/t. Use drawings on the machine one by one to add them to its library without erasing earlier ones. Before binding it to a workshop controller with a dispatch card, manually select each permitted recipe on the machine so the controller can switch board models between batches.",
    ),
    "crystal_slicer": (
        "长晶切片机负责单晶硅和单晶锗的拉晶切片，也用于把芯片验证样板制成光刻掩模。通入 200 mB 蒸馏水，可把高纯硅切成 4 片硅晶圆或把高纯锗切成 2 片锗晶片，耗时 160 刻。投入芯片验证样板、掩模基片与 50 mB 电子级清洗液则产出对应光刻掩模，验证样板完好退回。机器无需洁净室，运行时可用来验证电源管理原型板。",
        "The crystal slicer grows and slices silicon or germanium crystals into wafers and fabricates chip photomasks from validated designs. With 200 mB of distilled water, it cuts high-purity silicon into four silicon wafers or high-purity germanium into two germanium wafers in 160 ticks. Paired with a validated design, a photomask blank and 50 mB of electronic grade cleaner, it outputs a photomask and returns the design unconsumed. It runs outside any cleanroom and validates the power management prototype while running.",
    ),
    "discrete_fabricator": (
        "分立器件制造机在封闭腔室内把硅晶圆或锗晶片制成晶体管与二极管，无需洁净室。放入晶片和 1 块铜板并通入 250 mB 蒸馏水，每片硅晶圆产 4 枚硅晶体管和 4 枚二极管，每片锗晶片产 2 枚锗晶体管和 2 枚二极管，耗时 120 刻。改用 100 mB 电子级清洗液，两类晶片的产出都增加一半，分别变为 6 对和 3 对。本机在运行时可验证逻辑原型板。",
        "The discrete device fabricator turns silicon or germanium wafers into transistors and diodes inside a sealed chamber without needing a cleanroom. With a copper plate and 250 mB of distilled water over 120 ticks, one silicon wafer yields four silicon transistors and four diodes, while one germanium wafer yields two germanium transistors and two diodes. Switching to 100 mB of electronic grade cleaner increases both yields by 50% to six pairs and three pairs. While running, this machine validates the logic prototype.",
    ),
    "cleanroom_controller": (
        "洁净室控制器维持封闭厂房内的空气洁净度，为室内的光刻机和晶圆加工机提供工作环境。将控制器放在厂房西北底角，向东、向南和向上三条棱连续铺设洁净室壁板以标定外尺寸，东西与南北各 5 至 17 格，高度 4 至 10 格。其余六面用壁板、玻璃或机电纪元强化玻璃封严，屋顶内侧至少安装一个层流过滤单元，侧墙安装铁门，且整座洁净室所占区块必须保持加载。工业信号线、电动计量阀与智能配电柜可直接穿墙，室内不能再放第二台控制器。控制器按房内体积和过滤单元数量持续耗电，断电会使洁净度归零；增多过滤单元能抬高洁净度上限并加快恢复，抵消室内运行设备的产尘。开启单道铁门会迅速拉低洁净度，在门外隔一格再设一道铁门并用壁板或玻璃封住两侧过道，轮流开关即可组成气闸。洁净度达到 60%、80%、95% 时，晶圆加工每片分别产出 2、3、4 枚裸片。",
        "The cleanroom controller controls air purity inside a sealed room for lithography machines and wafer processors. Place it at the northwest floor corner and run cleanroom panels along the east, south and upward edges to define outer dimensions of 5 to 17 blocks wide and deep and 4 to 10 blocks high. Seal all remaining faces with cleanroom panels, glass or Machinera reinforced glass, place at least one laminar filter inside the roof perimeter, fit an iron door in a side wall and keep all covered chunks loaded. Industrial signal cables, motorized metering valves and smart switchboards can pass through the wall, and no second controller may sit inside. The controller draws continuous FE based on interior volume and filter count, dropping purity to 0% if power fails; extra filters raise the purity ceiling, speed recovery and offset particles from running wafer machines. Opening a single iron door drops purity sharply, so build an airlock by placing a second iron door two blocks outside, sealing both vestibule sides with panels or glass and opening one door at a time. Purity at 60%, 80% and 95% yields two, three and four dies per wafer.",
    ),
    "lithographer": (
        "光刻机在洁净室内把光刻掩模上的电路图形转印到硅晶圆上，生成图形晶圆。将本机放入运行中的洁净室并单独供电，投入 1 片硅晶圆和任意一款芯片光刻掩模，通入 100 mB 光刻胶与 100 mB 电子级清洗液，耗时 200 刻、耗电 160 FE/t。掩模会随图形晶圆退回，可直接循环送回输入槽。界面可切换交付优先（60% 洁净度开工）或节料优先（95% 洁净度开工），加工中途洁净度跌破本批要求会暂停并保留进度。",
        "The lithography machine transfers a chip photomask pattern onto a silicon wafer inside a cleanroom to produce a patterned wafer. Place it inside an active cleanroom with its own power supply, then load one silicon wafer, a photomask, 100 mB of photoresist and 100 mB of electronic grade cleaner for a 200-tick batch at 160 FE/t. The photomask returns with the patterned wafer for continuous recycling. You can toggle Fast mode (starts at 60% purity) or Yield mode (waits for 95% purity), and the batch pauses without losing progress if purity falls below its active threshold.",
    ),
    "wafer_processor": (
        "晶圆加工机在洁净室内蚀刻并切割图形晶圆，按洁净度每片产出 2 至 4 枚芯片裸片。本机须放置在洁净室内并独立供电，每批消耗 1 片图形晶圆、150 mB 电子级清洗液和 100 mB 三氯化铁蚀刻液，耗时 240 刻、耗电 192 FE/t，同时排出 100 mB 可回收铜的废蚀刻液。开工时依据当前洁净度锁定本批合格裸片数，60%、80%、95% 分别对应 2、3、4 枚；交付优先在 60% 即开工，节料优先会等到 95% 再启动以拿满 4 枚，换档从下一批生效，接入车间控制器后由控制器按策略设定。加工期间空气不达标会暂缓并保留原料与进度，运行时还可验证专用处理器原型板。",
        "The wafer processor etches and dices patterned wafers inside a cleanroom to produce two to four chip dies per wafer depending on air purity. Install it inside a working cleanroom with its own power and supply one patterned wafer, 150 mB of electronic grade cleaner and 100 mB of ferric chloride etchant over 240 ticks at 192 FE/t, plus an outlet for 100 mB of spent etchant that can be processed for copper. Startup locks the batch yield at two, three or four dies for 60%, 80% or 95% purity; Fast mode begins at 60% while Yield mode waits for 95% to guarantee four dies, with changes applying to the next batch or managed automatically by a workshop controller. Purity drops pause the batch without losing progress, and a running wafer processor validates the dedicated processor prototype.",
    ),
    "chip_packager": (
        "芯片封装机将切割好的芯片裸片封入外壳并引出引脚，制成可用的成品芯片。本机无需洁净室，可直接摆在室外产线，每批耗电 96 FE/t。使用 1 枚裸片、2 份导电银浆和 1 份聚乙烯树脂耗时 90 刻产出 1 枚成品芯片；改用 1 份银钯浆配合 1 份聚乙烯树脂，耗时缩短至 36 刻，成品数量保持每枚裸片对应 1 枚芯片。",
        "The chip packager encapsulates bare chip dies into finished chips with external leads. It needs no cleanroom and runs at 96 FE/t outside the cleanroom. Standard packaging takes one die, two conductive silver paste and one polyethylene over 90 ticks for one finished chip; switching to one silver-palladium paste with one polyethylene cuts bonding time to 36 ticks for the same one-to-one yield.",
    ),
    "consumer_assembler": (
        "消费电子装配机把封装芯片、电路板和配套外设总装为手机、手提电脑和显卡。本机无需洁净室，三款产品均耗时 240 刻、耗电 160 FE/t，最多使用六个物品输入槽。安装经贸纪元后，成品可直接供应已签约村庄电子店的采购订单，手提电脑还能用来升级村庄事务所。",
        "The consumer electronics assembler builds mobile phones, laptops and graphics cards from packaged chips, circuit boards and housing parts. It operates outside the cleanroom with six item inputs, taking 240 ticks at 160 FE/t for each device. With Monetera installed, finished products fulfill contracted village electronics store orders, and laptops also upgrade village offices.",
    ),

    # 1 tool and 2 cleanroom blocks
    "soldering_iron": (
        "电烙铁是操作电子工作台的手持焊接工具，不可堆叠。在工作台用铜板、锡质导线和铁质外壳合成。电子工作台装满对应元件和焊锡丝并通电后，手持电烙铁右击即可逐点完成焊接；同台首焊一款板需按原料种类逐一点焊，已留样的电路板只需点一次。它也是合成自动焊接机和芯片封装机的必需部件。",
        "The soldering iron is the hand tool used to complete solder joints on an electronics workbench. Craft it from a copper plate, tin cable and iron casing. Once a powered workbench holds the required parts and solder wire, use the soldering iron on the bench to weld each joint. First builds take one click per ingredient type, while saved board recipes on that bench need one click. It is also a crafting component for the automatic soldering machine and chip packager.",
    ),
    "clean_panel": (
        "洁净室壁板是搭建洁净室框架与气密墙体的主体建材。由玻璃、铝板、钢板和弹性密封件合成，每次产出 8 块。建房时，必须从洁净室控制器向东、向南和向上三条棱连续铺设壁板来确定厂房外尺寸，其余墙面、地板、顶面及气闸过道两侧可用壁板、玻璃或强化玻璃封闭。层流过滤单元、洁净室控制器，以及光刻机和晶圆加工机都要用它来合成。",
        "The cleanroom panel is the primary structural block for framing and sealing a cleanroom. Craft eight panels at a time from glass, aluminium plates, steel plates and an elastomer seal. Run panels continuously east, south and upward from the cleanroom controller to set the outer room size, and seal remaining faces and airlock sides with panels, glass or reinforced glass. Panels are also crafting ingredients for laminar filters, cleanroom controllers, lithography machines and wafer processors.",
    ),
    "clean_filter": (
        "层流过滤单元安装在洁净室屋顶内侧，用于过滤空气尘埃并维持洁净度。由复合滤网配活性炭、稀土永磁体，再加电动马达和洁净室壁板合成，每次产出 2 块。每座洁净室屋顶内圈至少装 1 个过滤单元，不能放在外框棱边上；每多装 1 个会增加 8 FE/t 持续耗电，同时提高洁净度上限并加快净化恢复，以对冲多台运行中的晶圆设备产尘。合成洁净室控制器也需要层流过滤单元。",
        "The laminar filter mounts inside a cleanroom roof perimeter to scrub airborne particles and sustain purity. Craft two filters from woven filter mesh, activated carbon, rare earth magnets, an electric motor and a cleanroom panel. Every cleanroom needs at least one filter inside the roof boundary, never on the outer frame edges; each extra filter adds 8 FE/t to controller draw while raising the purity cap and speeding recovery against running wafer tools. It is also used to craft the cleanroom controller.",
    ),

    # 20 items
    "pending_board": (
        "待焊高级电路板是尚未焊接分立元件的高级电路板半成品。安装化工纪元后，机电纪元原有的两种红石高级电路板摆法及固态 UU 配方都会先产出待焊板；液态 UU 物质仍可按已有图样直接复制普通和高级电路板。把 1 块待焊板配 2 个碳膜电阻、2 个纸介电容与 4 份焊锡丝放进电子工作台，用电烙铁焊好即得机电纪元高级电路板，导出图纸后也能交给自动焊接机量产。",
        "The unfinished advanced circuit is an unsoldered board blank produced before final assembly. With Chemiera installed, both Machinera redstone advanced circuit crafting layouts and the solid UU shortcut output this blank, while liquid UU replication still copies finished circuits from existing templates. Load one blank with two carbon resistors, two paper capacitors and four solder wires into an electronics workbench and finish it with a soldering iron to obtain a Machinera advanced circuit, or automate it later with the redstone circuit drawing.",
    ),
    "carbon_resistor": (
        "碳膜电阻是电子装配中最基础的无源阻容元件。在工作台用 1 块木炭和 1 根机电纪元铜质导线即可无序合成 8 个。每块红石高级电路需要 2 个碳膜电阻，每块硅控制板或锗控制板需要 1 个碳膜电阻。",
        "The carbon resistor is an early passive component for circuit assembly. Craft eight at a time shapelessly from one charcoal and one Machinera copper cable. Redstone advanced circuit assembly uses two carbon resistors per board, and silicon or germanium transistor control board recipes use one each.",
    ),
    "paper_capacitor": (
        "纸介电容是用于滤波与储能的基础无源元件。在工作台用 1 张纸和 1 块机电纪元锡板即可无序合成 8 个。焊接每块红石高级电路需要 2 个纸介电容，试制存储原型板时每块需要 4 个。",
        "The paper capacitor is a passive electronic component used in early circuits and memory prototyping. Craft eight shapelessly from one paper and one Machinera tin plate. Each redstone advanced circuit takes two paper capacitors, and each memory prototype uses four.",
    ),
    "solder": (
        "焊锡丝是把电子元件固定到电路板上的耗材焊料。在工作台用 1 枚机电纪元锡锭和 1 根铜质导线可无序合成 16 份。电子工作台、自动焊接机和智能装配机的全部电路板与芯片原型板配方都要消耗焊锡丝，按板型复杂度每批用 2 份或 4 份。",
        "Solder wire is the consumable joining alloy needed for every circuit board and chip prototype build. Craft sixteen shapelessly from one Machinera tin ingot and one copper cable. Every assembly recipe on the electronics workbench, automatic soldering machine and smart assembler consumes either two or four solder wires per batch.",
    ),
    "pure_silicon": (
        "高纯硅是硅基分立器件与全部集成电路芯片的半导体原料。在催化反应池中用 4 份二氧化硅粉和 8 份炭粉还原精炼，每批产出 2 份高纯硅并副产 800 mB 一氧化碳。把高纯硅与 200 mB 蒸馏水送入长晶切片机，每份可切成 4 片硅晶圆。",
        "High-purity silicon is the semiconductor feedstock for silicon discrete parts and every cleanroom chip line. Produce two high-purity silicon and 800 mB of carbon monoxide in a catalytic reaction pool from four silicon dioxide dust and eight charcoal powder. Feed each unit into a crystal slicer with 200 mB of distilled water to cut four silicon wafers.",
    ),
    "pure_germanium": (
        "高纯锗是炼锌流程中伴生回收的半导体原料。在催化反应池中投入 1 份含锌焙砂、1 份活性炭和 600 mB 盐酸，产出 1 份高纯锗、1 份贫化尾渣和 700 mB 可继续炼锌的含锌浸出液。送入长晶切片机加 200 mB 蒸馏水可切出 2 片锗晶片，让你在建好高纯硅线前就能造出晶体管与自动焊接机。",
        "High-purity germanium is a semiconductor metal recovered alongside zinc refining. Treat one zinc calcine with one activated carbon and 600 mB of hydrochloric acid in a catalytic reaction pool to get one high-purity germanium, one depleted gangue and 700 mB of zinc leachate for normal zinc filtration. Slicing it with 200 mB of distilled water in a crystal slicer yields two germanium wafers, so you can make transistors and automatic soldering machines before building a high-purity silicon line.",
    ),
    "silicon_wafer": (
        "硅晶圆是由高纯硅拉晶切成的半导体薄片，兼顾分立器件与集成电路两条产线。在长晶切片机中每份高纯硅配 200 mB 蒸馏水可产出 4 片硅晶圆。送入分立器件制造机配铜板可得 4 对或 6 对硅晶体管与二极管；送入洁净室光刻机配合光刻掩模、光刻胶和清洗液，则能曝光出五类芯片的图形晶圆。",
        "The silicon wafer is sliced from high-purity silicon and supplies both discrete devices and integrated circuits. One high-purity silicon with 200 mB of distilled water yields four silicon wafers in a crystal slicer. Feed wafers with copper plates into a discrete device fabricator for four or six pairs of silicon transistors and diodes, or expose them in a cleanroom lithography machine with a photomask, photoresist and cleaner to pattern wafers for all five chip lines.",
    ),
    "germanium_wafer": (
        "锗晶片是由高纯锗在长晶切片机中切出的半导体晶片。每份高纯锗加 200 mB 蒸馏水可切成 2 片锗晶片，无需洁净室。将其与铜板送入分立器件制造机，用蒸馏水每片产 2 对锗晶体管与二极管，改用电子级清洗液产 3 对；洁净室芯片光刻只接受硅晶圆。",
        "The germanium wafer is sliced from high-purity germanium in a crystal slicer at two wafers per piece using 200 mB of distilled water. Send germanium wafers with copper plates to a discrete device fabricator for two pairs of germanium transistors and diodes with distilled water, or three pairs with electronic grade cleaner. Cleanroom chip lithography uses silicon wafers exclusively.",
    ),
    "diode": (
        "二极管是分立器件制造机与晶体管同步产出的基础半导体元件。加工硅晶圆或锗晶片时都会按等量副产二极管，改用电子级清洗液可把每片产量提高一半。它用于硅和锗高级电路双倍装配、树脂控制板三倍装配，以及逻辑原型板手焊。",
        "The diode is a two-terminal semiconductor produced alongside transistors in the discrete device fabricator. Both silicon and germanium wafers yield diodes in equal counts to their transistors, with a 50% boost when using electronic grade cleaner. Use diodes for two-for-one silicon or germanium advanced circuits, three-for-one laminated control boards and logic prototypes.",
    ),
    "transistor": (
        "硅晶体管是由硅晶圆制成的有源分立开关器件。在分立器件制造机中用 1 片硅晶圆和 1 块铜板加工，通蒸馏水得 4 枚，通电子级清洗液得 6 枚。硅晶体管可用于把普通电路板双倍焊成高级电路板、制作硅控制板，也是树脂基板三倍控制板配方的专用晶体管。",
        "The silicon transistor is an active discrete semiconductor made from silicon wafers. In a discrete device fabricator with one copper plate, a silicon wafer yields four transistors with distilled water or six with electronic grade cleaner. Use silicon transistors for two-for-one silicon advanced circuits, standard silicon control boards and three-for-one laminated control boards on resin circuit substrates.",
    ),
    "germanium_transistor": (
        "锗晶体管是由锗晶片制成的早期分立开关器件，适合从闪锌矿炼锌路线起步。在分立器件制造机中，1 片锗晶片配 1 块铜板用蒸馏水产 2 枚，改用电子级清洗液产 3 枚。它可与硅晶体管一样装配双倍高级电路板和晶体管控制板，用于建造首批自动焊接机与洁净室设备；三倍产量的树脂控制板则须使用硅晶体管。",
        "The germanium transistor is an early discrete semiconductor tied to zinc refining. One germanium wafer and one copper plate yield two germanium transistors with distilled water or three with electronic grade cleaner in the discrete device fabricator. It matches silicon transistors for two-for-one advanced circuits and standard transistor control boards to unlock soldering machines and cleanrooms, though three-for-one laminated control boards require silicon transistors.",
    ),
    "transistor_board": (
        "晶体管控制板是中后期自动化机器与洁净室设备的通用控制主板。可在电子工作台、自动焊接机或智能装配机上用硅控制板或锗控制板配方每次产 1 块，也能在树脂基板上用树脂控制板配方一次产 3 块。自动焊接机、芯片封装机和洁净室整套设备都要用到它，现场综合仪表、电动计量阀与智能配电柜同样用它来合成，它也用于焊制四类基础芯片原型板和集成主控板。",
        "The transistor control board is the standard control module for mid-game automation and cleanroom machinery. Assemble one per batch using the silicon or germanium control recipe, or three per batch with the laminated control recipe on a resin circuit substrate. It crafts automatic soldering machines, cleanroom equipment, chip packagers, field meters, motorized metering valves and smart switchboards, and it feeds all four basic chip prototypes and integrated controller boards.",
    ),
    "resin_board": (
        "树脂基板是面向高密度封装与集成电路的刚性多层基板。在工作台用 1 份酚醛层材、1 块蚀刻板和 1 块铜板无序合成，每次产出 2 块。全部五种芯片原型板和集成主控板都需要树脂基板，合成选矿控制卡与总装显卡也要用到它；用它装配树脂控制板还可把每批晶体管控制板产量从 1 块提升到 3 块。",
        "The resin circuit substrate is a rigid board base required for prototypes and integrated electronics. Craft two shapelessly from one phenolic layup, one etched circuit board and one copper plate. Every chip prototype, integrated controller board, ore selection card and graphics card requires it, and using it in the laminated control recipe triples transistor control board output from one to three per batch.",
    ),
    "integrated_board": (
        "集成主控板是将首枚电源管理芯片装上树脂基板后的高阶主控电路。它以树脂基板和晶体管控制板配 1 枚电源管理芯片与 4 份焊锡丝，在电子工作台、自动焊接机或智能装配机中制成。机电纪元用它把 MFE 升级为 MFSU；化工纪元则用它建造智能装配机、消费电子装配机与工业试验台，也用于智能采矿机、库存控制卡，还用于车间控制器、无线通信终端，以及手机和手提电脑。",
        "The integrated controller board combines a power management chip with a transistor control board on a resin circuit substrate. Assemble it on an electronics workbench, automatic soldering machine or smart assembler using four solder wires. It upgrades an MFE into an MFSU in Machinera and crafts smart assemblers, consumer electronics assemblers, smart miners, industrial test stations, workshop controllers, radio terminals, stock control cards, mobile phones and laptops.",
    ),
    "mask_blank": (
        "掩模基片是尚未刻写电路图形的光学玻璃基板。在工作台用 1 份密封光学晶体和 1 块机电纪元强化玻璃无序合成，每次产出 2 片。把它与任意芯片验证样板和 50 mB 电子级清洗液一起送入长晶切片机，即可制成可反复使用的光刻掩模。",
        "The photomask blank is an unpatterned optical plate used to manufacture lithography masks. Craft two shapelessly from one sealed optical crystal and one Machinera reinforced glass. Pair a blank with any validated chip design and 50 mB of electronic grade cleaner in a crystal slicer to produce a reusable photomask.",
    ),
    "replication_module": (
        "复制机运算模块是机电纪元复制机所需的专用控制组件。在工作台用 1 块机电纪元加固石材、1 枚逻辑芯片和 1 枚存储芯片无序合成。制造一台复制机需要 2 块复制机运算模块；液态 UU 物质仍能按已有图样复制基础和高级电路板，集成主控板与各类芯片则必须走产线制造。",
        "The replication module is the computing subassembly required to build a Machinera replicator. Craft one shapelessly from one Machinera reinforced stone, one logic chip and one memory chip. Each replicator requires two modules; liquid UU matter still replicates basic and advanced circuits from templates, while integrated boards and chips must be manufactured.",
    ),
    "powered_plate": (
        "供电合金板是加装电源管理芯片的防护装甲板，专供量子胸甲使用。在工作台用 1 块高级合金板和 1 枚电源管理芯片无序合成。制作一件机电纪元量子胸甲需要消耗 2 块供电合金板。",
        "The powered alloy plate is power-regulated armor plating made for Machinera's quantum chestplate. Craft one shapelessly from an advanced alloy plate and a power management chip. Each quantum chestplate recipe requires two powered alloy plates.",
    ),
    "mobile_phone": (
        "手机是由消费电子装配机总装的便携式消费电子成品。每批消耗集成主控板、信号处理芯片、存储芯片、密封光学晶体、锰碱电芯和聚乙烯树脂各 1 份，耗时 240 刻。安装经贸纪元后，手机可交付给已签约村庄的电子店换取收益。",
        "The mobile phone is a finished consumer device built in the consumer electronics assembler. Each 240-tick batch uses one integrated controller board, signal processing chip, memory chip, sealed optical crystal, alkaline manganese cell and polyethylene. With Monetera installed, mobile phones fulfill orders from contracted village electronics stores.",
    ),
    "laptop": (
        "手提电脑是搭载专用处理器与磷酸铁锂电池的高端消费电子成品。在消费电子装配机中将集成主控板和专用处理器配 2 枚存储芯片，再加 2 块铝板、2 份密封光学晶体和 1 枚磷酸铁锂电池，耗时 240 刻装成。安装经贸纪元后，它既可向签约村庄的电子店交货，也能升级村庄事务所。",
        "The laptop is a high-tier consumer device powered by a dedicated processor and a lithium iron phosphate battery. Build it in the consumer electronics assembler over 240 ticks with one integrated controller board, one dedicated processor, two memory chips, two aluminium plates, two sealed optical crystals and one lithium iron phosphate battery. With Monetera installed, laptops supply village electronics stores and upgrade village offices.",
    ),
    "graphics_card": (
        "显卡是集成多枚逻辑与存储芯片的消费级计算扩展卡。在消费电子装配机中以树脂基板、2 枚逻辑芯片、2 枚存储芯片、1 枚信号处理芯片、2 块铜板和 1 台电动马达装成，耗时 240 刻。安装经贸纪元后，显卡可供应已签约村庄电子店的采购订单。",
        "The graphics card is a consumer computing expansion board packed with logic and memory chips. Assemble it in the consumer electronics assembler in 240 ticks from a resin circuit substrate, two logic chips, two memory chips, one signal processing chip, two copper plates and an electric motor. With Monetera installed, graphics cards fulfill contracted village electronics store orders.",
    ),

    # 2 fluids
    "electronic_cleaner": (
        "电子级清洗液是贯穿整条半导体与芯片产线的高纯溶剂。在催化反应池中用 1 份活性炭精滤 800 mB 蒸馏水和 200 mB 乙醇，每批制得 900 mB。在分立器件制造机中用它替代蒸馏水可让产量增加一半；配制光刻胶和长晶切片机制版需要它，光刻机显影与晶圆加工机蚀刻清洗同样需要它。",
        "Electronic grade cleaner is the high-purity solvent used across the entire semiconductor line. Produce 900 mB in a catalytic reaction pool by filtering 800 mB of distilled water and 200 mB of ethanol through one activated carbon. Replacing distilled water with it in the discrete device fabricator raises yield by 50%, and it is also required for photoresist mixing, photomask making, wafer exposure and wafer dicing.",
    ),
    "photoresist": (
        "光刻胶是一种感光树脂溶液，涂覆在硅晶圆表面用于光学转移掩模图形。在催化反应池中把 1 份酚醛树脂溶于 250 mB 乙酸乙酯和 150 mB 电子级清洗液，每批产出 400 mB。洁净室内的光刻机每次曝光消耗 100 mB 光刻胶，一批产物可连续供应四片硅晶圆。",
        "Photoresist is the light-sensitive resin coating used to transfer photomask patterns onto silicon wafers. Mix one phenolic resin with 250 mB of ethyl acetate and 150 mB of electronic grade cleaner in a catalytic reaction pool for 400 mB of resist. Each cleanroom lithography batch consumes 100 mB, so one mixing batch supports four wafers.",
    ),

    # 7 board drawings
    "drawing_redstone": (
        "红石高级电路图纸保存了红石高级电路的焊接工艺，原料为待焊高级电路板、碳膜电阻、纸介电容和焊锡丝。在电子工作台焊好一块红石高级电路后，选中该配方并持纸右击即可导出。持这张图纸右击另一台工作台可省去首焊多点操作，右击自动焊接机或智能装配机则可直接开启自动焊接。",
        "The redstone circuit drawing stores the recipe for soldering an unfinished advanced circuit with carbon resistors, paper capacitors and solder wire into a Machinera advanced circuit. Solder one on an electronics workbench, select the recipe and use paper on the bench to export it. Use the drawing on another workbench to skip multi-joint setup, or on an automatic soldering machine or smart assembler for automated production.",
    ),
    "drawing_silicon": (
        "硅高级电路图纸保存了硅高级电路的装配工艺，用普通电路板、硅晶体管、二极管和焊锡丝一次产出 2 块高级电路板。在电子工作台手焊完成后，选中配方并持纸右击导出。导入自动焊接机或智能装配机后，每消耗 1 块普通电路板就能稳定产出 2 块高级电路板。",
        "The silicon circuit drawing stores the two-for-one advanced circuit recipe using a basic circuit, silicon transistor, diode and solder wire. Export it onto paper from an electronics workbench after soldering your first copy. Importing it into an automatic soldering machine or smart assembler doubles advanced circuit yield per basic circuit.",
    ),
    "drawing_germanium": (
        "锗高级电路图纸保存了锗高级电路的装配工艺，用普通电路板、锗晶体管、二极管和焊锡丝每批产出 2 块高级电路板。先在电子工作台焊好一块并持纸右击导出，再导入自动焊接机或智能装配机，即可靠炼锌伴生锗线批量翻倍生产高级电路板。",
        "The germanium circuit drawing records the recipe that converts one basic circuit, one germanium transistor, one diode and two solder wires into two advanced circuits. Copy it onto paper from an electronics workbench after soldering one batch, then load it into an automatic soldering machine or smart assembler to scale up from your zinc-germanium line.",
    ),
    "drawing_si_control": (
        "硅控制板图纸保存了晶体管控制板的硅器件装配工艺，原料为普通电路板、2 枚硅晶体管、1 个碳膜电阻和 2 份焊锡丝。在电子工作台焊成一块后，选中配方并持纸右击导出。把图纸导入自动焊接机或智能装配机，就能持续量产中后期设备所需的晶体管控制板。",
        "The silicon control drawing stores the recipe for assembling a transistor control board from one basic circuit, two silicon transistors, one carbon resistor and two solder wires. Export it with paper from an electronics workbench after finishing one board, then import it into an automatic soldering machine or smart assembler for continuous control board production.",
    ),
    "drawing_ge_control": (
        "锗控制板图纸保存了晶体管控制板的锗器件装配工艺，原料为普通电路板、2 枚锗晶体管、1 个碳膜电阻和 2 份焊锡丝。在电子工作台完成首焊并用纸复制后，右击自动焊接机或智能装配机即可导入，让你用锗器件自动量产洁净室和自动化设备的主板。",
        "The germanium control drawing records the transistor control board recipe built from one basic circuit, two germanium transistors, one carbon resistor and two solder wires. Copy it onto paper after your first electronics workbench build, then load it into an automatic soldering machine or smart assembler to mass-produce boards from germanium parts.",
    ),
    "drawing_laminate": (
        "树脂控制板图纸保存了高产晶体管控制板的装配工艺，在树脂基板上用 2 枚硅晶体管、1 枚二极管和 2 份焊锡丝一次产出 3 块控制板。在电子工作台手焊留样后持纸右击导出，导入自动焊接机或智能装配机后，每批就能用 1 块基板稳定产出 3 块控制板。",
        "The laminated control drawing stores the recipe that produces three transistor control boards from one resin circuit substrate, two silicon transistors, one diode and two solder wires. Export it onto paper after soldering one batch on an electronics workbench, then load it into an automatic soldering machine or smart assembler to triple control board output per batch.",
    ),
    "drawing_integrated": (
        "集成主控板图纸保存了集成主控板的装配工艺，原料为树脂基板、电源管理芯片、晶体管控制板和 4 份焊锡丝。手焊出第一块集成主控板后，在电子工作台选中该配方并持纸右击导出，再导入自动焊接机或智能装配机，即可批量供应 MFSU、智能装配机与消费电子整机产线。",
        "The integrated controller drawing records the recipe for assembling an integrated controller board from a resin circuit substrate, power management chip, transistor control board and four solder wires. Copy it onto paper from the electronics workbench after soldering your first board, then import it into an automatic soldering machine or smart assembler to supply MFSUs, smart assemblers and consumer device lines.",
    ),

    # Power Management chip chain (6 entries)
    "power_prototype": (
        "电源管理原型板是研发电源管理芯片前的手工测试电路板。在电子工作台放入 1 块晶体管控制板、2 个线圈、1 块树脂基板与 4 份焊锡丝，持电烙铁右击 4 次完成焊接。手持这张原型板右击正在运行的长晶切片机，它会消耗并转为电源管理验证样板。",
        "The power management prototype is the hand-soldered test board built before making power management chips. Load one transistor control board, two coils, one resin circuit substrate and four solder wires into an electronics workbench, then click four times with a soldering iron. Use the finished prototype on a running crystal slicer to consume it and receive a validated power management design.",
    ),
    "power_design": (
        "电源管理验证样板经运行中的长晶切片机验证通过，可作为永久设计模板使用。把它与 1 片掩模基片和 50 mB 电子级清洗液放进长晶切片机，可在 100 刻内制成电源管理光刻掩模。验证样板在制版后完好退回，只需通过一次验证即可无限次制作掩模。",
        "The validated power management design is the reusable master template obtained by validating a power management prototype on a running crystal slicer. Load it with one photomask blank and 50 mB of electronic grade cleaner into a crystal slicer to produce a photomask in 100 ticks. The design returns undamaged after every batch, so one validation covers unlimited masks.",
    ),
    "power_mask": (
        "电源管理光刻掩模是一种光学掩模板，用于在洁净室内向硅晶圆曝光电源管理电路。在长晶切片机中由电源管理验证样板、掩模基片和 50 mB 电子级清洗液制成。将其与 1 片硅晶圆、100 mB 光刻胶和 100 mB 电子级清洗液放入洁净室光刻机，可产出电源管理图形晶圆，掩模会随成品完整退回以便循环使用。",
        "The power management photomask is the optical mask used to expose power management circuitry onto silicon wafers inside a cleanroom. Fabricate it in a crystal slicer from a validated power management design, a photomask blank and 50 mB of electronic grade cleaner. Load it into a cleanroom lithography machine with one silicon wafer, 100 mB of photoresist and 100 mB of electronic grade cleaner to output a patterned wafer while returning the mask for reuse.",
    ),
    "power_pattern": (
        "电源管理图形晶圆是已完成涂胶、曝光与显影的硅晶圆，等待下一步蚀刻切割。在洁净室光刻机中由硅晶圆与电源管理光刻掩模加工而成。将其送入洁净室内的晶圆加工机，通入 150 mB 电子级清洗液和 100 mB 三氯化铁蚀刻液，按洁净度 60%、80%、95% 分别切出 2、3、4 枚电源管理裸片并排出 100 mB 废蚀刻液。",
        "The patterned power management wafer is an exposed and developed silicon wafer ready for etching and dicing. Produce it in a cleanroom lithography machine using a silicon wafer and power management photomask. Feed it into a cleanroom wafer processor with 150 mB of electronic grade cleaner and 100 mB of ferric chloride etchant to cut two, three or four power management dies at 60%, 80% or 95% purity alongside 100 mB of spent etchant.",
    ),
    "power_die": (
        "电源管理裸片是从电源管理图形晶圆上切下的未封装芯片核心。在洁净室晶圆加工机中每片晶圆产出 2 至 4 枚，具体数量取决于开工时的空气洁净度。把裸片带出洁净室送入芯片封装机，配 1 份聚乙烯树脂和 2 份导电银浆耗时 90 刻、或配 1 份银钯浆耗时 36 刻，封装成 1 枚电源管理芯片。",
        "The power management die is an unpackaged chip core diced from a patterned power management wafer. A cleanroom wafer processor yields two to four dies per wafer depending on air purity at batch startup. Take dies outside the cleanroom to a chip packager and bond each with one polyethylene and either two conductive silver paste (90 ticks) or one silver-palladium paste (36 ticks) for one power management chip.",
    ),
    "power_chip": (
        "电源管理芯片是负责配电与高负荷稳压的成品集成电路。在芯片封装机中由电源管理裸片封装而成，通常是最先量产的一类芯片。它用于装配集成主控板（升级 MFSU 的必需主板）与合成供电合金板（供量子胸甲使用），也可制造机电纪元量子靴、智能采矿机与采掘单元，并用于试制专用处理器原型板。",
        "The power management chip is a finished integrated circuit for high-load power regulation. Package it from a power management die in a chip packager; most factories produce this chip first. Use it to build integrated controller boards for MFSUs, craft powered alloy plates for quantum chestplates, assemble Machinera quantum boots, construct smart miners and excavation units, and prototype dedicated processors.",
    ),

    # Logic chip chain (6 entries)
    "logic_prototype": (
        "逻辑原型板是开发逻辑芯片前的手工验证板。在电子工作台放入 2 块晶体管控制板、2 枚二极管、1 块树脂基板与 4 份焊锡丝，持电烙铁右击 4 次焊成。取出后手持原型板右击正在运行的分立器件制造机，验证通过即转化为逻辑验证样板。",
        "The logic prototype is the hand-soldered test board required to develop logic chips. Load two transistor control boards, two diodes, one resin circuit substrate and four solder wires into an electronics workbench, then click four times with a soldering iron. Use the prototype on a running discrete device fabricator to convert it into a validated logic design.",
    ),
    "logic_design": (
        "逻辑验证样板经运行中的分立器件制造机验证通过，可作为永久设计模板使用。把样板、1 片掩模基片和 50 mB 电子级清洗液放进长晶切片机，耗时 100 刻即可制出逻辑光刻掩模。制版不会消耗样板，可长期保留重复使用。",
        "The validated logic design is the permanent master template obtained by testing a logic prototype on a running discrete device fabricator. Pair it with one photomask blank and 50 mB of electronic grade cleaner in a crystal slicer to craft a logic photomask in 100 ticks. The design returns undamaged for repeated use.",
    ),
    "logic_mask": (
        "逻辑光刻掩模用于把逻辑运算电路批量曝光到硅晶圆上。在长晶切片机中由逻辑验证样板、掩模基片和 50 mB 电子级清洗液制成。将其送入洁净室光刻机，搭配 1 片硅晶圆、100 mB 光刻胶和 100 mB 电子级清洗液产出逻辑图形晶圆，掩模随产物退回，可直接接管线回流复用。",
        "The logic photomask transfers logic circuit patterns onto silicon wafers inside a cleanroom. Make it in a crystal slicer from a validated logic design, a photomask blank and 50 mB of electronic grade cleaner. Run it in a cleanroom lithography machine with one silicon wafer, 100 mB of photoresist and 100 mB of electronic grade cleaner to create a patterned wafer while reclaiming the mask for reuse.",
    ),
    "logic_pattern": (
        "逻辑图形晶圆是已印好逻辑电路图形的待切割硅晶圆。由洁净室光刻机曝光硅晶圆与逻辑光刻掩模得到。送入洁净室晶圆加工机并通入 150 mB 电子级清洗液和 100 mB 三氯化铁蚀刻液，按 60%、80%、95% 洁净度切出 2、3、4 枚逻辑裸片，同时副产 100 mB 废蚀刻液。",
        "The patterned logic wafer is an exposed silicon wafer carrying logic circuitry ready for dicing. Produce it in a cleanroom lithography machine with a silicon wafer and logic photomask. Process it in a cleanroom wafer processor with 150 mB of electronic grade cleaner and 100 mB of ferric chloride etchant to yield two, three or four logic dies at 60%, 80% or 95% purity plus 100 mB of spent etchant.",
    ),
    "logic_die": (
        "逻辑裸片是从逻辑图形晶圆切割下来的裸芯片，每片晶圆按洁净度产出 2 至 4 枚。将裸片移至洁净室外的芯片封装机，配 1 份聚乙烯树脂和 2 份导电银浆耗时 90 刻、或配 1 份银钯浆耗时 36 刻，即可封装成 1 枚逻辑芯片。",
        "The logic die is a bare logic chip cut from a patterned logic wafer at two to four dies per wafer depending on cleanroom purity. Move dies outside the cleanroom into a chip packager with one polyethylene and either two conductive silver paste (90 ticks) or one silver-palladium paste (36 ticks) to produce one logic chip.",
    ),
    "logic_chip": (
        "逻辑芯片是承担运算、控制和调度逻辑的成品芯片，由逻辑裸片在芯片封装机中封装而成。它用于合成复制机运算模块（供机电纪元复制机使用）与制造量子护腿，也用于建造智能装配机、车间控制器和选矿控制卡，并参与专用处理器原型板试制与显卡总装。",
        "The logic chip is a finished integrated circuit for control and computation, packaged from a logic die in a chip packager. Use it to craft replication modules for Machinera replicators, build quantum leggings, assemble smart assemblers, workshop controllers and ore selection cards, prototype dedicated processors and assemble graphics cards.",
    ),

    # Memory chip chain (6 entries)
    "memory_prototype": (
        "存储原型板是研发存储芯片时的手工样机板。在电子工作台放入 1 块晶体管控制板、4 个纸介电容、1 块树脂基板与 4 份焊锡丝，持电烙铁右击 4 次完成焊接。持原型板右击正在运行的自动焊接机，通过验证后即可得到存储验证样板。",
        "The memory prototype is the hand-soldered test board built to research memory chips. Place one transistor control board, four paper capacitors, one resin circuit substrate and four solder wires in an electronics workbench, then click four times with a soldering iron. Use the prototype on a running automatic soldering machine to turn it into a validated memory design.",
    ),
    "memory_design": (
        "存储验证样板经运行中的自动焊接机验证通过，可作为永久设计模板使用。将其与 1 片掩模基片、50 mB 电子级清洗液放入长晶切片机，100 刻即可制成存储光刻掩模。每次制版后样板都会退回，可重复用于多条产线制版。",
        "The validated memory design is the reusable template obtained by validating a memory prototype on a running automatic soldering machine. Combine it with one photomask blank and 50 mB of electronic grade cleaner in a crystal slicer for 100 ticks to produce a memory photomask. The design returns intact after every batch.",
    ),
    "memory_mask": (
        "存储光刻掩模用于把存储阵列图形转印到硅晶圆上。在长晶切片机中用存储验证样板、掩模基片和 50 mB 电子级清洗液制得。送入洁净室光刻机后，配 1 片硅晶圆、100 mB 光刻胶和 100 mB 电子级清洗液产出存储图形晶圆，掩模在曝光后完好退回，可不断循环使用。",
        "The memory photomask projects memory circuit patterns onto silicon wafers inside a cleanroom. Produce it in a crystal slicer from a validated memory design, a photomask blank and 50 mB of electronic grade cleaner. Use it in a cleanroom lithography machine with one silicon wafer, 100 mB of photoresist and 100 mB of electronic grade cleaner to output a patterned memory wafer and recycle the returned mask.",
    ),
    "memory_pattern": (
        "存储图形晶圆是完成光刻显影的存储电路硅片。由洁净室光刻机处理硅晶圆与存储光刻掩模制得。把图形晶圆送入洁净室晶圆加工机，供给 150 mB 电子级清洗液和 100 mB 三氯化铁蚀刻液，洁净度达到 60%、80%、95% 时分别产出 2、3、4 枚存储裸片，并留下 100 mB 废蚀刻液。",
        "The patterned memory wafer is an exposed silicon wafer ready for etching into memory dies. Make it in a cleanroom lithography machine with a silicon wafer and memory photomask. Feed it into a cleanroom wafer processor with 150 mB of electronic grade cleaner and 100 mB of ferric chloride etchant to cut two, three or four memory dies at 60%, 80% or 95% purity alongside 100 mB of spent etchant.",
    ),
    "memory_die": (
        "存储裸片是从存储图形晶圆上蚀刻切出的未封装存储核心，每片晶圆产出 2 至 4 枚。送到洁净室外的芯片封装机，配 1 份聚乙烯树脂和 2 份导电银浆用 90 刻、或配 1 份银钯浆用 36 刻，封装成 1 枚存储芯片。",
        "The memory die is an unpackaged chip core diced from a patterned memory wafer at two to four dies per wafer. Send dies outside the cleanroom to a chip packager and bond each with one polyethylene and either two conductive silver paste (90 ticks) or one silver-palladium paste (36 ticks) for one memory chip.",
    ),
    "memory_chip": (
        "存储芯片在芯片封装机中由存储裸片封装而成，用于工厂调度、矿场记录和消费电子产品。在机电纪元与工厂自动化产线中，它用于合成复制机运算模块、智能装配机和车间控制器；矿场与试验环节用它制造勘探阵列和试生产记录册，以及选矿控制卡与矿场调度卡；它也用于试制专用处理器原型板，以及手机、手提电脑和显卡总装。",
        "The memory chip is a finished storage integrated circuit packaged from a memory die in a chip packager. It goes into replication modules, smart assemblers, workshop controllers, survey arrays, ore selection cards, mine dispatch cards, trial production logs and dedicated processor prototypes, as well as mobile phones, laptops and graphics cards.",
    ),

    # Signal Processing chip chain (6 entries)
    "signal_prototype": (
        "信号处理原型板是研发信号处理芯片前的手工试制电路。在电子工作台装入 1 块晶体管控制板、1 个镓基传感器、1 块树脂基板与 4 份焊锡丝，持电烙铁右击 4 次焊好。拿原型板右击正在运行的过滤机，通过检测后即得到信号处理验证样板。",
        "The signal processing prototype is the hand-soldered test board for researching signal processing chips. Load one transistor control board, one gallium sensor, one resin circuit substrate and four solder wires into an electronics workbench, then click four times with a soldering iron. Use the prototype on a running filter to turn it into a validated signal processing design.",
    ),
    "signal_design": (
        "信号处理验证样板经运行中的过滤机验证通过，可作为永久设计模板使用。将其与 1 片掩模基片、50 mB 电子级清洗液一起送入长晶切片机，100 刻即可制成信号处理光刻掩模。样板不会在制版中消耗，可反复拿来制版。",
        "The validated signal processing design is the reusable master template earned by validating a signal processing prototype on a running filter. Load it with one photomask blank and 50 mB of electronic grade cleaner into a crystal slicer for 100 ticks to produce a signal processing photomask. The design returns unconsumed after each batch.",
    ),
    "signal_mask": (
        "信号处理光刻掩模用于在洁净室内向硅晶圆转印传感与通信电路图形。在长晶切片机中由信号处理验证样板、掩模基片和 50 mB 电子级清洗液制得。在洁净室光刻机内配 1 片硅晶圆、100 mB 光刻胶和 100 mB 电子级清洗液运行，产出信号处理图形晶圆并完整退回掩模以供循环复用。",
        "The signal processing photomask exposes sensing and communication circuitry onto silicon wafers inside a cleanroom. Craft it in a crystal slicer from a validated signal processing design, a photomask blank and 50 mB of electronic grade cleaner. Run it in a cleanroom lithography machine with one silicon wafer, 100 mB of photoresist and 100 mB of electronic grade cleaner to output a patterned wafer and return the mask for reuse.",
    ),
    "signal_pattern": (
        "信号处理图形晶圆是已印好信号处理电路的待切割晶圆，产自洁净室光刻机。将其送入洁净室晶圆加工机，通入 150 mB 电子级清洗液与 100 mB 三氯化铁蚀刻液，按洁净度 60%、80%、95% 分别得到 2、3、4 枚信号处理裸片及 100 mB 废蚀刻液。",
        "The patterned signal processing wafer is an exposed silicon wafer from a cleanroom lithography machine ready for etching. Feed it into a cleanroom wafer processor with 150 mB of electronic grade cleaner and 100 mB of ferric chloride etchant to cut two, three or four signal processing dies at 60%, 80% or 95% purity and 100 mB of spent etchant.",
    ),
    "signal_die": (
        "信号处理裸片是从信号处理图形晶圆上切出的裸芯片，在洁净室晶圆加工机中每片产出 2 至 4 枚。取出裸片放进洁净室外的芯片封装机，配 1 份聚乙烯树脂和 2 份导电银浆耗时 90 刻、或配 1 份银钯浆耗时 36 刻，制成 1 枚信号处理芯片。",
        "The signal processing die is an unpackaged chip core diced from a patterned signal processing wafer at two to four dies per wafer. Move dies outside the cleanroom to a chip packager and bond each with one polyethylene and either two conductive silver paste (90 ticks) or one silver-palladium paste (36 ticks) for one signal processing chip.",
    ),
    "signal_chip": (
        "信号处理芯片负责传感检测、无线指令与信号解码，由信号处理裸片在芯片封装机中封装而成。机电纪元的量子头盔每顶需要 2 枚；在化工纪元中，它用于建造车间控制器与无线通信终端，还用于智能采矿机与勘探阵列，以及岩芯分析仪和库存控制卡，同时也是专用处理器原型板、手机和显卡的元件。",
        "The signal processing chip handles sensing, telemetry and radio links, packaged from a signal processing die in a chip packager. Use it to craft Machinera quantum helmets (two per helmet), smart miners, survey arrays, core analyzers, stock control cards, workshop controllers, radio terminals, dedicated processor prototypes, mobile phones and graphics cards.",
    ),

    # Dedicated Processor chip chain (6 entries)
    "processor_prototype": (
        "专用处理器原型板属于高阶测试板，必须先集齐四类基础芯片才能试制。在电子工作台装入逻辑、存储、电源管理和信号处理芯片各 1 枚，再配 1 块树脂基板与 4 份焊锡丝，持电烙铁右击 6 次焊成。持原型板右击正在运行的晶圆加工机，验证通过后转为专用处理器验证样板。",
        "The dedicated processor prototype is a high-tier test board that requires all four basic chip types first. Load one logic, memory, power management and signal processing chip with one resin circuit substrate and four solder wires into an electronics workbench, then click six times with a soldering iron. Use the prototype on a running wafer processor to turn it into a validated dedicated processor design.",
    ),
    "processor_design": (
        "专用处理器验证样板经运行中的晶圆加工机验证通过，可作为永久设计模板使用。将其与 1 片掩模基片和 50 mB 电子级清洗液放入长晶切片机，100 刻后得到专用处理器光刻掩模。制版后样板完好退回，可供重复制版，无需重新消耗四类基础芯片做原型。",
        "The validated dedicated processor design is the permanent template earned by validating a dedicated processor prototype on a running wafer processor. Combine it with one photomask blank and 50 mB of electronic grade cleaner in a crystal slicer for 100 ticks to make a dedicated processor photomask. The design returns intact after every batch, so you never need to repeat the four-chip prototype.",
    ),
    "processor_mask": (
        "专用处理器光刻掩模用于在洁净室内将处理器电路批量曝光到硅晶圆上。在长晶切片机中由专用处理器验证样板、掩模基片和 50 mB 电子级清洗液制得。将其放入洁净室光刻机，配合 1 片硅晶圆、100 mB 光刻胶和 100 mB 电子级清洗液产出专用处理器图形晶圆，掩模随成品退回并可一直循环使用。",
        "The dedicated processor photomask transfers processor circuit layouts onto silicon wafers inside a cleanroom. Produce it in a crystal slicer from a validated dedicated processor design, a photomask blank and 50 mB of electronic grade cleaner. Run it in a cleanroom lithography machine with one silicon wafer, 100 mB of photoresist and 100 mB of electronic grade cleaner to output a patterned wafer and recycle the returned mask.",
    ),
    "processor_pattern": (
        "专用处理器图形晶圆是已曝光显影的处理器硅片，由洁净室光刻机加工而成。送入洁净室内的晶圆加工机，通入 150 mB 电子级清洗液和 100 mB 三氯化铁蚀刻液，按洁净度 60%、80%、95% 切出 2、3、4 枚专用处理器裸片，并排出 100 mB 废蚀刻液。建议将机器设为节料优先，等洁净度达到 95% 再开工以拿满 4 枚裸片。",
        "The patterned dedicated processor wafer is an exposed silicon wafer from a cleanroom lithography machine ready for etching and dicing. Process it in a cleanroom wafer processor with 150 mB of electronic grade cleaner and 100 mB of ferric chloride etchant to yield two, three or four dedicated processor dies at 60%, 80% or 95% purity plus 100 mB of spent etchant. Setting the processor to Yield mode waits for 95% purity to guarantee all four dies.",
    ),
    "processor_die": (
        "专用处理器裸片是从专用处理器图形晶圆上切出的未封装处理器核心，在洁净室晶圆加工机中每片产 2 至 4 枚。送至洁净室外的芯片封装机，配 1 份聚乙烯树脂和 2 份导电银浆耗时 90 刻、或配 1 份银钯浆耗时 36 刻，封装成 1 枚专用处理器。",
        "The dedicated processor die is an unpackaged processor core cut from a patterned dedicated processor wafer at two to four dies per wafer. Bring dies outside the cleanroom to a chip packager and bond each with one polyethylene and either two conductive silver paste (90 ticks) or one silver-palladium paste (36 ticks) for one dedicated processor.",
    ),
    "dedicated_processor": (
        "专用处理器是电子工业线的最高阶集成芯片，由专用处理器裸片在芯片封装机中封装而成。它用于制造可保存多套图纸的智能装配机，以及支持红石与木桶调度的矿场调度卡和验收油料联产的工业试验台；在消费电子装配机总装手提电脑时也会用到它。",
        "The dedicated processor is the top-tier chip of the electronics line, packaged from a dedicated processor die in a chip packager. Use it to build smart assemblers for multi-drawing board lines, mine dispatch cards for automated mining, industrial test stations for plant blueprints and laptops in the consumer electronics assembler.",
    ),
})
