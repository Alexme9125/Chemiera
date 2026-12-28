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


for key, (zh, en, src, dst) in BOARDS.items():
    for machine, method, label, time, fe in [
        ("electronic_workbench", "手焊", "Hand solder", 40, 8),
        ("soldering_machine", "自动焊接", "Solder", 60, 32),
        ("smart_assembler", "智能装配", "Assemble", 24, 96),
    ]:
        row(f"{machine}_{key}", machine, time, fe, src, dst, method+zh, label+" "+en,
            "装入元件后用电烙铁逐点焊接。留样后用纸导出图纸。" if fe == 8 else "手持对应图纸右击机器后供料。焊接机只记住最后一张图纸，智能装配机可选用整套图纸。",
            "Load the parts and use the iron on each joint. Use paper to copy the saved drawing." if fe == 8 else
            "Use the drawing on the machine before supplying parts. Only a smart assembler retains multiple drawings.")

row("zone_silicon", "cat", 280, 180, "m.silicon_dioxide_dust:4,char_dust:8", "pure_silicon:2",
    "硅还原与区熔", "Silicon reduction and refining", "二氧化硅经碳热还原，再通过区熔法分离杂质，精炼步骤合并在同一工序中。",
    "Reduce silica with carbon and refine the silicon by zone melting.", waste="carbon_monoxide:800", equation="SiO2 + 2C → Si + 2CO")
row("recover_germanium", "cat", 200, 100, "zinc_calcine,activated_carbon", "pure_germanium,spent_tailings",
    "锌焙砂伴生锗回收", "Germanium from zinc calcine", "锌浸出时额外分离含锗残留物，合并还原提纯，锌浸出液继续送过滤机。",
    "Separate and refine trace germanium while leaching zinc. Filter the remaining zinc liquor.", "m.hydrochloric_acid:600", "zinc_leachate:700")
row("purify_cleaner", "cat", 120, 96, "activated_carbon", "-", "精滤电子级清洗液", "Electronic cleaner filtration",
    "活性炭吸附杂质，精滤后的溶剂能提高分立器件的合格率。", "Adsorb impurities before fine filtration to increase discrete device yield.",
    "m.distilled_water:800,m.ethanol:200", "electronic_cleaner:900")
row("mix_resist", "cat", 160, 120, "phenolic", "-", "配制光刻胶", "Photoresist preparation",
    "酚醛树脂溶于溶剂，配成可在硅片表面成膜的光刻胶。", "Dissolve phenolic resin to form a coating for silicon wafers.",
    "ethanoate:250,electronic_cleaner:150", "photoresist:400")
for mat, zh, n in (("silicon", "硅", 4), ("germanium", "锗", 2)):
    row("grow_"+mat, "crystal_slicer", 160, 96, "pure_"+mat, f"{mat}_wafer:{n}", zh+"单晶切片", mat.title()+" crystal slicing",
        "提拉单晶，再切成均匀的薄片。蒸馏水带走切屑。", "Grow a single crystal and rinse the sliced wafers.", "m.distilled_water:200")
    for improved in (False, True):
        amount = (6 if improved else 4) if n == 4 else (3 if improved else 2)
        part = "transistor" if n == 4 else "germanium_transistor"
        row("devices_"+mat+("_clean" if improved else ""), "discrete_fabricator", 120, 72, mat+"_wafer,m.copper_plate",
            f"{part}:{amount},diode:{amount}", zh+"器件"+("精制" if improved else "制造"),
            ("Precision " if improved else "")+mat+" devices", "封闭机台内完成掺杂和接线。改用电子级清洗液可以多回收一半器件。",
            "Dope and bond devices in a sealed chamber. Cleaner yields 50% more devices.",
            "electronic_cleaner:100" if improved else "m.distilled_water:250")

for k, (zh, en, device, target) in CHIPS.items():
    parts = {"logic": "transistor_board:2,diode:2", "power": "transistor_board,m.coil:2",
             "signal": "transistor_board,sensor", "memory": "transistor_board,paper_capacitor:4",
             "processor": "logic_chip,memory_chip,power_chip,signal_chip"}[k]
    row("prototype_"+k, "electronic_workbench", 80, 24, parts+",resin_board,solder:4", k+"_prototype",
        "试制"+zh+"原型板", en+" prototype", "手焊后，持原型板右击正在工作的"+device+"进行验证。",
        "After soldering, use the prototype on a running "+target+" to validate it.")
    row("mask_"+k, "crystal_slicer", 100, 80, k+"_design,mask_blank", k+"_mask,"+k+"_design",
        zh+"制版", en+" mask making", "验证样板可以反复制版。", "The design can be reused to make additional masks.", "electronic_cleaner:50")
    row("expose_"+k, "lithographer", 200, 160, "silicon_wafer,"+k+"_mask", k+"_pattern,"+k+"_mask",
        zh+"光刻", en+" exposure", "洁净室内涂胶、曝光和显影，掩模可回收。", "Coat, expose and develop in the cleanroom. Recover the mask.",
        "photoresist:100,electronic_cleaner:100")
    row("dice_"+k, "wafer_processor", 240, 192, k+"_pattern", k+"_die:4", zh+"晶圆加工", en+" wafer processing",
        "开工前可查看本批合格裸片数。洁净度过低时暂停，恢复后继续原批次。",
        "Check the projected die count before starting. A loss of cleanliness pauses this batch until recovery.",
        "electronic_cleaner:150,ferric_etchant:100", "spent_etchant:100")
    for fast in (False, True):
        paste = "silver_palladium_paste" if fast else "conductive_paste:2"
        row("package_"+k+("_fast" if fast else ""), "chip_packager", 36 if fast else 90, 96,
            f"{k}_die,{paste},polyethylene", "dedicated_processor" if k == "processor" else k+"_chip",
            zh+("银钯封装" if fast else "封装"), en+(" fast packaging" if fast else " packaging"),
            "封装保护裸片，银钯浆可加快引线接合。封装机无需洁净室。", "Package dies outside the cleanroom. Silver-palladium paste speeds up bonding.")
for part, zh, en, src in [
    ("mobile_phone", "手机", "Mobile phone", "integrated_board,signal_chip,memory_chip,optical_crystal,manganese_cell,polyethylene"),
    ("laptop", "手提电脑", "Laptop", "integrated_board,dedicated_processor,memory_chip:2,aluminium_plate:2,optical_crystal:2,m.lithium_iron_phosphate_battery"),
    ("graphics_card", "显卡", "Graphics card", "resin_board,logic_chip:2,memory_chip:2,signal_chip,m.copper_plate:2,m.electric_motor"),
]:
    row("assemble_"+part, "consumer_assembler", 240, 160, src, part, zh+"总装", en+" assembly",
        "将封装后的芯片装入整机。成品可交给签约村庄的电子店。", "Install packaged chips in the finished product for village electronics orders.")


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
    "electronic_workbench": ("原有两种高级电路板摆法现在产出待焊板。接通电源，放入待焊板，再配 2 个碳膜电阻、2 个纸介电容与 4 份焊锡丝。手持电烙铁右击工作台，每种材料焊一次。成品可取走，同台再做这款板只需右击一次。选中已保存的配方，手持纸右击导出图纸。","Both advanced circuit layouts give an unfinished board. Supply power, a board, two resistors, two capacitors and four solder wires. Use the iron once per ingredient group. Take the finished board. Future copies take one click. Select a saved recipe and use paper to export its drawing."),
    "soldering_machine": ("用锗或硅晶体管制成控制板。持图纸右击焊接机，机器连续消耗元件与焊锡。换图纸时只保留新款式。","Build a controller with either germanium or silicon transistors. Use a drawing on the machine to run that board continuously. A new drawing replaces the old one."),
    "smart_assembler": ("依次导入多张图纸，车间控制器可在允许的款式中换产。使用调度卡时先手选配方。","Import multiple drawings. Select a recipe before registering it on a dispatch card. The controller may switch between permitted recipes."),
    "crystal_slicer": ("锌焙砂可伴生回收锗。另一条路线从二氧化硅粉制取高纯硅。提纯后的两种材料都可在此长晶切片，验证过的电路设计也在这里制成掩模。","Recover germanium from zinc calcine or refine silicon from silica dust. Grow and slice either crystal here. This machine also makes photomasks from validated designs."),
    "discrete_fabricator": ("晶片配铜板和蒸馏水即可开工，无需洁净室。改用电子级清洗液后，每片硅晶圆产六对器件，每片锗晶片产三对。","Supply a wafer, copper plate and distilled water. No cleanroom is needed. Cleaner yields six pairs from silicon or three from germanium."),
    "cleanroom_controller": ("将控制器置于厂房西北底角，沿东、南和上方三条棱用洁净室壁板标出外尺寸。长宽各 5 至 17 格，高 4 至 10 格。其余表面用壁板或玻璃封闭，在侧墙装铁门，屋顶内侧至少装一个层流过滤单元。可用计量阀、信号线和配电柜穿墙。过滤单元越多，净化越快。洁净度达到 60、80 和 95 后，每片分别产 2、3 和 4 枚裸片。单门开启会降低洁净度。沿出门方向隔一格再设一道铁门，封好通道两侧，轮流开门即可维持气闸。","Put the controller at the northwest floor corner. Run panel edges east, south and up. Outside dimensions are 5 to 17 blocks per side and 4 to 10 high. Seal with panels or glass. Install an iron door and at least one filter inside the roof perimeter. Cables, valves and switchboards can cross the wall. Add filters for faster cleaning. Purity 60, 80 and 95 yield two, three and four dies. For an airlock place another iron door two blocks outside, seal both sides and open one door at a time."),
    "lithographer": ("将光刻机和晶圆加工机放在洁净室内部。供给硅晶圆和对应掩模，并通入光刻胶与清洗液。掩模随图形晶圆输出，可以循环使用。","Install this machine and a wafer processor inside a cleanroom. Supply a silicon wafer, matching mask, resist and cleaner. Send the returned mask back to the input."),
    "wafer_processor": ("供给图形晶圆、电子级清洗液和三氯化铁蚀刻液。开工时锁定本批合格裸片数。净化不足时生产暂停，恢复后接着加工。废蚀刻液可回收铜。","Feed a patterned wafer, cleaner and ferric etchant. The machine reserves its advertised die count at startup and pauses if purity drops. Recover copper from spent etchant."),
    "chip_packager": ("封装机可放在洁净室外。用聚乙烯和导电银浆封装裸片。改用银钯浆，每枚只需一份，封装用时缩短至 36 刻。","Place the packager outside the cleanroom. Bond each die with polyethylene and silver paste. One silver-palladium paste reduces bonding time to 36 ticks."),
    "consumer_assembler": ("手机、手提电脑和显卡分别需要不同的芯片组合。安装经贸纪元后，可向已签约村庄的电子店供应订单商品。","Assemble phones, laptops and graphics cards with different chip sets. With Monetera, supply these goods to electronics stores in contracted villages."),
    "integrated_board": ("首批电源管理芯片可与晶体管控制板、树脂基板和焊锡丝装成主控板。用它升级 MFE 至 MFSU。","Solder the first power chip to a resin substrate with a transistor board. Use the controller to upgrade an MFE to an MFSU."),
    "resin_board": ("用酚醛层材、蚀刻板和铜板制作。集成电路必须使用树脂基板，分立元件也能用它批量装配控制板。","Combine phenolic layup, etched board and copper plate. This substrate is required for integrated boards and improves the yield of transistor control boards."),
    "pending_board": ("两种红石摆法和固态 UU 配方都需要最后焊接。液态 UU 物质仍可按已有图样复制普通和高级电路板。","Both redstone layouts and the solid UU recipe require soldering. Existing templates still allow liquid UU replication of basic and advanced circuits."),
    "replication_module": ("在加固石材上安装逻辑芯片与存储芯片。每台复制机使用两块运算模块。","Mount logic and memory chips on reinforced stone. Each replicator uses two modules."),
    "powered_plate": ("电源管理芯片控制高级合金板供电，用于制作量子胸甲。","A power management chip regulates this alloy plate for a Quantum Chestplate."),
})
for key in ("carbon_resistor","paper_capacitor","solder","soldering_iron","transistor_board"):
    WIKI[key] = WIKI["electronic_workbench"]
for key in ("pure_silicon","pure_germanium","silicon_wafer","germanium_wafer","mask_blank"):
    WIKI[key] = WIKI["crystal_slicer"]
for key in ("diode","transistor","germanium_transistor","electronic_cleaner"):
    WIKI[key] = WIKI["discrete_fabricator"]
for key in ("clean_panel","clean_filter"):
    WIKI[key] = WIKI["cleanroom_controller"]
for key in ("mobile_phone","laptop","graphics_card"):
    WIKI[key] = WIKI["consumer_assembler"]
WIKI["photoresist"] = WIKI["lithographer"]
for key, (a,b,*_) in BOARDS.items():
    WIKI["drawing_"+key] = (f"在电子工作台焊好{a}，选择该配方并手持纸右击导出。右击另一台工作台、自动焊接机或智能装配机可导入。",
                           f"Solder the {b} design, select its recipe and use paper to copy it. Use the drawing on another bench, soldering machine or smart assembler.")
for key, (a,b,bench,target) in CHIPS.items():
    WIKI[key+"_prototype"] = WIKI[key+"_design"] = (
        f"在电子工作台手焊{a}原型板。手持原型板右击正在工作的{bench}，再把验证样板和掩模基片送入长晶切片机。验证样板可重复使用。",
        f"Hand-solder the {b.lower()} prototype. Use it on a running {target}, then load the validated design and a mask blank into the crystal slicer. The design is reusable.")
    WIKI[key+"_mask"]=WIKI[key+"_pattern"]=WIKI["lithographer"]
    WIKI[key+"_die"]=WIKI["chip_packager"]
    WIKI["dedicated_processor" if key=="processor" else key+"_chip"] = WIKI[key+"_design"]
