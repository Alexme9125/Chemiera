"""Bilingual Wikiera resources. ChemieraWiki adds live indexes, batches and oil recovery."""
import csv
from pathlib import Path


DATA = Path(__file__).resolve().parent / "chemistry"

# These keys are ChemieraApi.GROUPS. Resource labels are shared with the client-side provider.
GROUPS = {
    "biomass": ("草木与炭", "Biomass and charcoal", "plant_ash"),
    "salts": ("盐与碱", "Salts and alkalis", "potash"),
    "inorganic": ("无机化学", "Inorganic chemistry", "phosphate_rock"),
    "nitrogen": ("合成氨与肥料", "Ammonia and fertilizers", "compound_fertilizer"),
    "aluminium": ("铝与镓", "Aluminium and gallium", "aluminium_ingot"),
    "mineral": ("选矿与增产", "Ore recovery", "fine_copper_ore"),
    "specialty": ("特种冶金", "Specialty metallurgy", "manganese_steel"),
    "coal": ("煤化工", "Coal processing", "coal_tar"),
    "oils": ("油脂与生物质", "Oils and biofuels", "vegetable_oil"),
    "petroleum": ("石油炼制", "Oil refining", "crude_oil"),
    "organic": ("有机合成", "Organic synthesis", "ethylene"),
    "electronics": ("电子工业", "Electronics", "electronic_workbench"),
    "polymer": ("高分子材料", "Polymers", "composite_plate"),
}

ROUTE_GROUPS = {
    "food": ("biomass", "salts", "nitrogen"),
    "gas": ("nitrogen", "inorganic"),
    "alkali": ("salts", "inorganic"),
    "copper": ("mineral",),
    "aluminium": ("aluminium", "inorganic"),
    "fuels": ("oils", "coal"),
    "materials": ("organic", "polymer"),
    "oil": ("petroleum",),
    "construction": ("petroleum", "polymer", "specialty"),
    "steel": ("coal", "biomass", "specialty"),
    "cells": ("specialty", "mineral"),
    "byproducts": ("specialty", "mineral"),
}


EXTRA_RELATED = {
    "casing": ("machine_operation", "route_oil"),
    "tower_segment": ("machine_operation", "route_oil"),
    "condenser": ("machine_operation", "route_oil"),
    "reaction_chamber": ("machine_operation",),
    "electrode_block": ("machine_operation", "route_aluminium"),
    "refractory_brick": ("machine_operation", "route_aluminium"),
    "filter_mesh": ("route_food", "machine_operation"),
    "steel_mold": ("route_materials",),
    "asphalt": ("route_construction",),
    "drilling_mud": ("route_oil",),
    "displacement_agent": ("route_oil", "oil_recovery"),
    "nitrogen_fertilizer": ("route_food",),
    "phosphate_fertilizer": ("route_food",),
    "potash_fertilizer": ("route_food",),
    "carbon_support": ("machine_operation", "process_index"),
    "copper_catalyst": ("machine_operation", "process_index"),
    "acid_catalyst": ("machine_operation", "process_index"),
    "oxide_catalyst": ("machine_operation", "process_index"),
    "vanadium_catalyst": ("machine_operation", "process_index"),
    "advanced_zeolite_catalyst": ("machine_operation", "process_index"),
    "advanced_metal_catalyst": ("machine_operation", "process_index"),
    "advanced_polymer_catalyst": ("machine_operation", "process_index"),
    "detector": ("route_construction", "route_oil"),
    "optical_crystal": ("route_construction", "route_oil"),
    "sensor": ("route_construction", "route_oil", "field_equipment"),
    "magnet": ("route_construction", "field_equipment"),
    "hydraulic_cylinder": ("route_construction", "route_oil"),
    "bearing": ("route_construction", "route_oil"),
    "chassis": ("route_construction",),
    "diesel_engine": ("route_construction",),
    "resin_fabric": ("route_materials",),
    "phenolic_sheet": ("route_materials",),
    "carbon_dust_charge": ("route_steel", "machinera_changes"),
    "carbon_crushed_charge": ("route_steel", "machinera_changes"),
    "copper_clad_board": ("machinera_changes",),
    "battery_separator": ("route_cells", "machinera_changes"),
    "dry_battery_pack": ("route_cells", "machinera_changes"),
    "dry_manganese_pack": ("route_cells", "machinera_changes"),
}


def lines(name):
    return [line.split("|") for line in (DATA / name).read_text(encoding="utf8").splitlines() if line.strip()]


def extension_rows(kind):
    with (DATA.parents[1] / "spec/extensions.tsv").open(encoding="utf8") as stream:
        yield from (row for row in csv.DictReader(stream, delimiter="\t") if row["type"] == kind)


def localize(zh, en):
    for row in extension_rows("text"):
        zh[row["id"]], en[row["id"]] = row["zh"], row["en"]
    zh["wiki.chera.language"], en["wiki.chera.language"] = "zh_cn", "en_us"
    for path, (a, b, _) in GROUPS.items():
        key = "wiki.chera.group." + path
        zh[key], en[key] = a, b
    titles = {path: (a, b) for path, a, b in lines("process_titles.txt")}
    titles.update({r["id"]: (r["zh"], r["en"]) for r in extension_rows("process")})
    for metal, name in (("copper", "铜"), ("iron", "铁"), ("gold", "金"), ("tin", "锡"), ("lead", "铅")):
        titles[metal + "_fine_milling"] = ("粗" + name + "研磨", f"Raw {metal} milling")
        titles[metal + "_crushed_milling"] = ("粉碎" + name + "矿石研磨", f"Crushed {metal} milling")
    with (DATA.parents[1] / "spec/processes.tsv").open(encoding="utf8") as stream:
        rows = list(csv.DictReader(stream, delimiter="\t"))
    if {r["group"] for r in rows} != set(GROUPS):
        raise ValueError("Check Wikiera process categories")
    mismatch = {r["id"] for r in rows} ^ set(titles)
    if mismatch:
        raise ValueError("Unmatched Wikiera titles: " + str(sorted(mismatch)))
    for path, (a, b) in titles.items():
        key = "wiki.chera.process." + path
        zh[key], en[key] = a, b


def link(destination, title):
    return f"§<link;chera:{destination}#overview;{title}>"


def section(path, title, *blocks):
    return {"id": path, "title": title, "blocks": list(blocks)}


def paragraph(text):
    return {"type": "paragraph", "text": text}


def bullets(items):
    return {"type": "bullets", "items": list(items)}


def note(title, text, style="tip"):
    return {"type": "callout", "style": style, "title": title, "text": text}


def table(headers, rows):
    return {"type": "table", "headers": headers, "rows": rows}


def generate(out, names, zh, en, write):
    localize(zh, en)
    base = "assets/chera/era_wiki/"

    def book(path, obj):
        write(out, base + path, obj)

    def local(a, b):
        return {"zh_cn": a, "en_us": b}

    def icon(path):
        return "chera:" + path + ("_bucket" if names[path]["kind"] == "fluid" else "")

    book("book", {"id": "chera", "required_mod": "chera", "order": 25,
        "icon": icon("catalytic_pool"), "accent_color": "#188682",
        "title": local("化工纪元", "Chemiera"),
        "subtitle": local("化工设备、生产路线与反应原理", "Machines, production routes and chemistry"),
        "landing_entry": "chera:getting_started"})
    categories = [
        ("routes", "入门与生产路线", "Getting started", "plant_ash"),
        ("processes", "分类工艺", "Processes", "catalytic_pool"),
        ("machine_index", "按设备查工艺", "By machine", "filter"),
        ("machines", "化工设备", "Machines", "pyrolyzer"),
        ("ore", "矿物与伴生资源", "Deposits", "bauxite"),
        ("gear", "装备与工具", "Equipment", "engineering_helmet"),
        ("vehicles", "工程机械", "Vehicles", "excavator"),
        ("materials", "原料与制品", "Materials", "ammonia")]
    for n, (category, a, b, item) in enumerate(categories, start=1):
        book("categories/" + category, {"id": category, "parent": "", "order": 10*n,
             "title": local(a, b), "icon": icon(item)})
    for n, (group, (a, b, item)) in enumerate(GROUPS.items(), start=1):
        category = "batches_" + group
        book("categories/" + category, {"id": category, "parent": "processes", "order": 10*n,
             "title": local(a, b), "icon": icon(item)})

    articles = {k: (a, b) for k, a, b in lines("guide.txt")}
    summaries = {k: (a, b) for k, a, b in lines("wiki_summaries.txt")}
    for row in extension_rows("guide"):
        key = row["id"]
        articles[key] = row["zh"], row["en"]
        summaries[key] = row["zh"].split("。")[0] + "。", row["en"].split(". ")[0].rstrip(".") + "."
    routes = {k: (items.split(","), (a, b), (text_a, text_b))
              for k, items, a, b, text_a, text_b in lines("route_guide.txt")}
    if set(routes) != set(ROUTE_GROUPS):
        raise ValueError("Check route links to Wikiera process categories")
    for slot in ("helmet", "chestplate", "leggings", "boots"):
        article = articles["engineering_" + slot]
        summaries["quantum_engineering_" + slot] = (
            "融合对应部位量子护甲与工程护甲的防护和作业功能，保留附魔、命名与合计电量。",
            "Fuses matching quantum and engineering armor with both feature sets, keeping name, enchantments and combined FE.")
        articles["quantum_engineering_" + slot] = (
            "在工作台将同一部位的机电纪元量子装备与工程装备，配合 4 个绝缘件、2 块纤维增强复合板和 1 块高级合金融合。成品同时保留量子护甲和工程护甲的全部功能，沿用量子护甲的储能上限，并继承原量子护甲的自定义名称、附魔以及两件原装备的合计电量。" + article[0],
            "Fuse matching Machinera quantum and Chemiera engineering pieces on a crafting table with 4 electrical insulators, 2 fiber-reinforced panels and 1 advanced alloy. The fused piece keeps both quantum and engineering functions at quantum FE capacity. It carries over the quantum piece's custom name, enchantments and the combined stored FE of both pieces. " + article[1])
    by_part = {}
    for route, (items, _, _) in routes.items():
        for item in items:
            by_part.setdefault(item, []).append(route)

    mismatch = set(summaries) ^ (set(articles) | set(by_part))
    if mismatch:
        raise ValueError("Check Wikiera summaries: " + str(sorted(mismatch)))

    with (DATA.parents[1]/"spec/processes.tsv").open(encoding="utf8") as stream:
        with_recipes = {row["machine"] for row in csv.DictReader(stream, delimiter="\t")}
    for i, (lang, label) in enumerate((("zh_cn", "zh"), ("en_us", "en"))):
        def tr(a, b):
            return (a, b)[i]

        def create(path, category, n, title, summary, image, sections, bindings=(), tags=()):
            book(f"entries/{lang}/{path}", {
                "id": path, "category": category, "order": n, "title": title,
                "summary": summary, "icon": icon(image), "tags": [path, title, *tags],
                "item_bindings": list(bindings), "sections": sections})

        def show(title, items):
            cards = []
            for item in items:
                card = {"item": icon(item), "label": names[item][label]}
                if item in articles or item in by_part:
                    card["target"] = f"chera:{item}#overview"
                cards.append(card)
            return {"type": "item_showcase", "title": title, "items": cards}

        def route_link(key):
            return link("route_" + key, routes[key][1][i])

        def group_link(group):
            return link("processes_" + group, GROUPS[group][i])

        intro(create, tr, show, route_link, group_link)
        for n, (key, (items, title, body)) in enumerate(routes.items(), start=10):
            sections = [section("overview", tr("生产流程", "Production steps"),
                                paragraph(body[i]), show(tr("设备与物料", "Equipment and materials"), items))]
            related = [group_link(group) for group in ROUTE_GROUPS[key]]
            if key == "oil":
                sections.extend(oil_field(tr))
                related.insert(0, link("oil_recovery", tr("驱油措施", "Oil recovery")))
            if key == "construction":
                sections.extend(driving(tr))
            if key in ("steel", "cells", "byproducts", "gas", "copper"):
                related.append(link("machinera_changes", tr("机电纪元配方变动", "Machinera changes")))
            sections.append(section("processes", tr("相关工艺", "Related processes"), bullets(related)))
            create("route_" + key, "routes", 100+n, title[i], first(body[i], i), items[0], sections)

        # Give every material on a route a real destination. The recipe widget queries the
        # current server instead of embedding a second copy of a process or crafting pattern.
        for n, path in enumerate(dict.fromkeys([*articles, *by_part]), start=10):
            row = names[path]
            kind = row["kind"]
            category = {"machine": "machines", "ore": "ore", "tool": "gear", "vehicle": "vehicles",
                        "armor": "gear"}.get(kind, "materials")
            bindings = [icon(path)]
            if kind == "ore" and "deepslate_" + path in names:
                bindings.append(icon("deepslate_" + path))
            if kind == "fluid":
                bindings.extend(["chera:" + path + "_cell", "chera:" + path])
            related = [route_link(k) for k in by_part.get(path, [])]
            extra_labels = {
                "machine_operation": tr("机器操作与扩建", "Operating machines"),
                "process_index": tr("工艺总目", "Process index"),
                "machinera_changes": tr("机电纪元配方变动", "Machinera changes"),
                "field_equipment": tr("现场工具与工程套装", "Field equipment"),
                "oil_recovery": tr("驱油措施", "Oil recovery"),
            }
            for target in EXTRA_RELATED.get(path, ()):
                entry_link = (route_link(target[6:]) if target.startswith("route_")
                              else link(target, extra_labels[target]))
                if entry_link not in related:
                    related.append(entry_link)
            blocks = []
            summary = summaries[path][i]
            if path in articles:
                blocks.append(paragraph(articles[path][i]))
            if kind == "machine":
                if path in with_recipes:
                    blocks.append(paragraph(link("by_machine_" + path, tr("查看本机工艺", "Machine processes"))))
                    related.append(link("machine_operation", tr("机器操作与扩建", "Operating machines")))
                if path == "pumpjack":
                    blocks.append(paragraph(link("oil_recovery", tr("驱油材料与恢复比例", "Oil recovery"))))
            if kind == "ore" and "deepslate_" + path in names:
                blocks.append(paragraph(tr(
                    "深板岩中的矿石用精准采集开采时保留深层外观。普通开采得到的矿石可以和浅层矿石堆叠，两种矿石的用途相同。",
                    "Silk Touch preserves the deepslate variant. Regular mining yields the same stackable ore as in stone. Both variants have the same uses.")))
            if kind != "ore":
                blocks.append({"type": "recipe", "item": icon(path),
                               "title": tr("配方与用途", "Recipes and uses")})
            if kind in ("tool", "armor"):
                related.append(link("field_equipment", tr("现场工具与工程套装", "Field equipment")))
            sections = [section("overview", tr("用途与操作", "Usage") if path in articles
                                else tr("制取与用途", "Production and uses"), *blocks)]
            if related:
                sections.append(section("related", tr("相关词条", "See also"), bullets(related)))
            create(path, category, n, row[label], summary, path, sections, bindings)


def first(text, lang):
    return text.split("。")[0] + "。" if lang == 0 else text.split(". ")[0].rstrip(".") + "."


def intro(create, tr, show, route_link, group_link):
    index = link("process_index", tr("工艺总目", "Process index"))
    changes = link("machinera_changes", tr("机电纪元配方变动", "Machinera changes"))
    machines = link("machine_operation", tr("机器操作与扩建", "Operating machines"))
    gear = link("field_equipment", tr("现场工具与工程套装", "Field equipment"))
    create("getting_started", "routes", 1, tr("化工纪元入门", "Getting started with Chemiera"),
           tr("从第一台热解炉起步，制取肥料、碱液与基础金属，并逐步展开后续产线。", "Start with a Pyrolysis Furnace to make fertilizer, alkalis and base metals, then branch into later chains."),
           "pyrolyzer", [
               section("overview", tr("第一批肥料与钾盐", "Your first fertilizer and potash"),
                       paragraph(tr("先制作一台§<item;chera:pyrolyzer>，用机电纪元的导线接到火力发电机，或在机器内置电池槽放入充电电池供电。投入 4 份小麦并保持流体输入槽为空，机器会以 24 FE/t 运行 160 刻（8 秒），产出 2 份草木灰和 1 块木炭。木炭磨粉后即可用于高炉炼钢。",
                                    "Build a §<item;chera:pyrolyzer> and power it from a Machinera generator or its internal battery slot. Insert 4 wheat with the fluid inlet empty. It runs at 24 FE/t for 160 ticks (8 seconds) and produces 2 plant ash and 1 charcoal. Mill charcoal into powder when you are ready for steel.")),
                       paragraph(tr("在工作台将 1 份草木灰与 1 份骨粉混合，可得 3 份机电纪元肥料。草木灰富余后，将其送入搅拌溶解仓加 500 mB 水浸取，经过滤机分离出浸取炭渣与 450 mB 碳酸钾浸出液，再送蒸发结晶炉析出 2 份碳酸钾并回收 350 mB 水。碳酸钾既可配钾肥，也能苛化为氢氧化钾溶液。",
                                    "Mix 1 plant ash with 1 bone meal on a crafting table for 3 Machinera fertilizer. Once ash builds up, leach 2 ash with 500 mB of water in an Agitated Dissolver, separate leached char and 450 mB of potash liquor in a Filter, and evaporate the liquor in an Evaporative Crystallizer for 2 potassium carbonate plus 350 mB of returned water.")),
                       show(tr("起步四机", "Starter machines"), ["pyrolyzer", "dissolver", "filter", "crystallizer"])),
               section("lookup", tr("查表与机制指引", "Guides and reference"),
                       bullets([index, link("electronics", tr("电子工业与智能工厂", "Electronics and smart production")), machines, changes, gear]),
                       note(tr("快速查词条", "Quick item lookup"),
                            tr("在背包、箱子或机器界面将鼠标停在任意物品或流体上，按 §<key;key.wikiera.open_wiki> 即可直达对应词条。配方卡右上角按钮可切换查看制法与用途。",
                               "Hover over any item or fluid in an inventory or machine screen and press §<key;key.wikiera.open_wiki> to open its article. Use the buttons on each recipe card to switch between recipes and uses."))),
               section("routes", tr("按目标选择生产路线", "Production routes"),
                       paragraph(tr("完成起步四机后，下一步通常用机电纪元盐水电解制取氢氧化钠溶液，碱浸铝土矿并建起熔融电解池冶炼首批铝锭；铝板用于制造减压蒸馏器、催化反应池和工业耐压外壳。化工纪元所有工艺均不锁进度，备齐设备、原料与所需升级即可直接投产。",
                                    "After the starter four machines, the usual next step is electrolyzing Machinera brine for sodium hydroxide, leaching bauxite and building a Molten Salt Electrolyzer for aluminium ingots. Aluminium plates unlock Vacuum Stills, Catalytic Reaction Pools and Pressure Casings. No process is locked behind advancements: once you have the machines, materials and upgrades, you can start immediately.")),
                       bullets(route_link(key) for key in ROUTE_GROUPS))],
           tags=("化工纪元", "Chemiera", "肥料", "fertilizer"))

    create("electronics", "routes", 6, tr("电子工业与智能工厂", "Electronics and smart production"),
           tr("从电子工作台手焊第一块高级电路板，到搭建洁净室量产芯片并扩建自动化车间。", "Hand-solder your first advanced circuit, build a cleanroom for chips and expand into automated workshops."),
           "electronic_workbench", [
               section("overview", tr("手焊与导出图纸", "Hand-soldering and drawings"),
                       paragraph(tr("安装化工纪元后，原红石高级电路板的两种摆法以及固态 UU 配方会先产出待焊高级电路板。给电子工作台接上电源，放入 1 块待焊高级电路板、2 个碳膜电阻、2 个纸介电容和 4 份焊锡丝，手持电烙铁右击工作台四次（首次制作每种原料焊一次），完成后即可取出高级电路板。同一台工作台学会该款式后，再做同款只需右击一次。",
                                    "With Chemiera installed, both redstone advanced circuit layouts and the solid UU shortcut produce an Unfinished Advanced Circuit. Power an Electronics Workbench, load 1 unfinished board, 2 carbon resistors, 2 paper capacitors and 4 solder wires, and right-click with a Soldering Iron four times (once per ingredient group on the first craft). Take the finished advanced circuit. After the bench learns a design, repeat copies need only one click.")),
                       paragraph(tr("焊好后在工作台选中该配方，手持普通纸右击即可导出对应图纸。将图纸右击另一台电子工作台、自动焊接机或智能装配机即可导入该款式：自动焊接机只保留最后导入的一张图纸并连续自动焊接，智能装配机则可同时记住多张图纸供车间控制器切换生产。",
                                    "Select a learned recipe on the bench and right-click with plain paper to export a drawing. Right-click another workbench, an Automatic Soldering Machine or a Smart Assembler with the drawing to load it. An Automatic Soldering Machine remembers one active drawing and runs continuously, while a Smart Assembler stores multiple drawings for a Workshop Controller to switch between.")),
                       show(tr("手焊起步设备与零件", "Soldering starter kit"), ["pending_board", "electronic_workbench", "soldering_iron", "drawing_redstone"])),
               section("parts", tr("锗与硅两条分立器件产线", "Germanium and silicon discrete routes"),
                       paragraph(tr("获取半导体晶片有两条并行路线：在催化反应池用盐酸和活性炭浸取闪锌矿焙砂可伴生回收高纯锗，或者用二氧化硅粉和炭粉碳热还原制取高纯硅。将高纯锗或高纯硅配蒸馏水送入长晶切片机切出晶片，再与铜板送入分立器件制造机即可生产晶体管和二极管，这一阶段无需洁净室。",
                                    "You have two routes to semiconductor wafers: recover high-purity germanium when leaching zinc calcine with hydrochloric acid and activated carbon in a Catalytic Reaction Pool, or reduce silicon dioxide dust with charcoal powder for high-purity silicon. Slice either material with distilled water in a Crystal Slicer, then pair the wafer with a copper plate in a Discrete Device Fabricator to make transistors and diodes without a cleanroom.")),
                       paragraph(tr("分立器件制造机使用蒸馏水即可开工（每片硅晶圆产 4 对、每片锗晶片产 2 对）；改用活性炭精滤乙醇和蒸馏水配制的电子级清洗液后，合格产出提高一半（硅产 6 对、锗产 3 对）。用锗晶体管或硅晶体管焊出晶体管控制板，就能制造自动焊接机，摆脱手动点焊。",
                                    "The Discrete Device Fabricator runs on distilled water (4 pairs per silicon wafer or 2 pairs per germanium wafer). Switching to Electronic Grade Cleaner boosts yield by 50% (6 pairs from silicon or 3 from germanium). Either transistor type builds the Transistor Control Board needed to craft an Automatic Soldering Machine.")),
                       show(tr("分立器件设备", "Discrete device equipment"), ["crystal_slicer", "discrete_fabricator", "transistor_board", "soldering_machine"])),
               section("prototypes", tr("原型验证与制版", "Prototyping and photomasks"),
                       paragraph(tr("进入芯片生产前，需先在电子工作台手焊原型板，再对照下表手持原型板右击运行中的对应设备完成现场验证，得到验证样板。将验证样板、掩模基片和 50 mB 电子级清洗液送入长晶切片机即可制成光刻掩模。验证样板和光刻掩模都会在产出时退回，均可循环复用。前四类基础芯片可按任意顺序研发，专用处理器原型板需要集齐全部四类基础芯片。",
                                    "Before producing chips, hand-solder a prototype board on the Electronics Workbench and right-click the matching running machine listed below to obtain a validated design. Combine the validated design, a photomask blank and 50 mB of electronic grade cleaner in a Crystal Slicer to produce a photomask. Both validated designs and photomasks are returned after each batch and can be reused indefinitely. Research the four basic chip types in any order; the dedicated processor prototype requires all four.")),
                       table([tr("原型板", "Prototype"), tr("验证设备（须处于运行中）", "Running machine to click"), tr("主要用途", "Main applications")], [
                           [link("power_prototype", tr("电源管理", "Power")), tr("长晶切片机", "Crystal Slicer"), tr("MFSU、量子胸甲与量子靴", "MFSU, Quantum Chestplate and Boots")],
                           [link("logic_prototype", tr("逻辑", "Logic")), tr("分立器件制造机", "Discrete Device Fabricator"), tr("复制机、量子护腿与显卡", "Replicator, Quantum Leggings and Graphics Card")],
                           [link("memory_prototype", tr("存储", "Memory")), tr("自动焊接机", "Automatic Soldering Machine"), tr("复制机、手提电脑与手机", "Replicator, Laptop and Mobile Phone")],
                           [link("signal_prototype", tr("信号处理", "Signal")), tr("过滤机", "Filter"), tr("量子头盔、手机与无线通信终端", "Quantum Helmet, Mobile Phone and Radio Terminal")],
                           [link("processor_prototype", tr("专用处理器", "Processor")), tr("晶圆加工机", "Wafer Processor"), tr("智能装配机、矿场调度卡与工业试验台", "Smart Assembler, Mine Dispatch Card and Industrial Test Station")]])),
               section("cleanroom", tr("建造与维护洁净室", "Building and running a cleanroom"),
                       paragraph(tr("洁净室是一个封闭长方体厂房，外部尺寸长宽为 5 至 17 格、高为 4 至 10 格（入门建议先建 5×5×4）。将洁净室控制器放在西北底角，沿东、南、上三条棱连续铺设洁净室壁板以标定尺寸；屋顶内侧至少放 1 个层流过滤单元，侧墙装 1 扇铁门，其余墙面、地板与屋顶用洁净室壁板、玻璃或强化玻璃封闭。工业信号线、电动计量阀和智能配电柜可直接穿墙且不破坏密闭。",
                                    "A cleanroom is a sealed cuboid measuring 5 to 17 blocks wide and deep and 4 to 10 blocks tall on the outside (5x5x4 is a good starter room). Place the Cleanroom Controller at the northwest floor corner and run Cleanroom Panels along the east, south and upward edges to define the dimensions. Fit at least 1 Laminar Filter inside the roof perimeter, install an Iron Door in a side wall and seal all remaining surfaces with Cleanroom Panels, Glass or Reinforced Glass. Industrial Signal Cables, Motorized Metering Valves and Smart Switchboards can pass through walls without breaking the seal.")),
                       paragraph(tr("将光刻机与晶圆加工机摆在洁净室内部，并分别向控制器和室内机器供电；芯片封装机不要求洁净环境，可放在室外。增加层流过滤单元可加快净化并提高洁净度上限。单扇铁门打开会瞬间拉低洁净度，沿出门方向隔 1 格再装第二扇铁门并封好中间通道两侧，轮流开关门即可构成气闸。封装裸片时可用银钯浆替代导电银浆，将每枚封装耗时从 90 刻缩短到 36 刻。",
                                    "Place the Lithography Machine and Wafer Processor inside the room and supply power separately to them and the controller; the Chip Packager can sit outside. Adding Laminar Filters speeds up cleaning and raises the purity cap. Opening a single iron door drops purity sharply; build an airlock by placing a second iron door 2 blocks outside along the exit, sealing both sides of the vestibule and opening one door at a time. Using silver-palladium paste in the packager cuts die bonding time from 90 to 36 ticks.")),
                       show(tr("晶圆与封装产线", "Wafer and packaging line"), ["cleanroom_controller", "lithographer", "wafer_processor", "chip_packager"]),
                       note(tr("洁净度与裸片良率", "Purity and die yield"),
                            tr("晶圆加工机提供两种模式：交付优先在洁净度达到 60 时即可开工（产 2 枚裸片），达到 80 产 3 枚，达到 95 产 4 枚；节料优先则一直等到 95 才开工，确保每片满产 4 枚。开工后本批产出数即锁定，若中途洁净度跌破对应阈值，机器会暂停并保留进度与原料，待洁净度恢复后自动续跑。",
                               "The Wafer Processor offers two modes: Fast mode starts at purity 60 for 2 dies, 80 for 3 dies or 95 for 4 dies; Yield mode waits for purity 95 to guarantee 4 dies per wafer. The promised die count locks at startup. If purity drops below that threshold mid-batch, the machine pauses with progress and supplies intact and resumes once purity recovers."))),
               section("supply", tr("扩建自动化车间与矿场", "Expanding into workshops and mining"),
                       paragraph(tr("用首批电源管理芯片焊出集成主控板，即可把 MFE 升级为 MFSU，随后按需求展开智能采矿机、消费电子装配或车间订单联产。无线通信终端只负责远程传递上下游订单，实际物料仍需靠管道、物流设备或运输线完成装卸。",
                                    "Solder an Integrated Controller Board with your first power management chips to upgrade an MFE into an MFSU, then branch into smart mining, consumer electronics or workshop order networks. Radio Terminals carry production orders only; physical pipes or transport networks still move the cargo.")),
                       bullets([group_link("electronics"), link("workshop_controller", tr("车间控制器与订单", "Workshop orders")), link("smart_miner", tr("智能采矿机", "Smart mining")), link("service_station", tr("公共水电站", "Public utilities")), link("plant_blueprint", tr("车间工程图与异地施工", "Remote construction"))]))])

    create("process_index", "routes", 2, tr("工艺总目", "Process index"),
           tr("按原料类别查阅当前世界的全部化工工艺，并了解批次表格的读法。", "Browse all active chemical processes by category and learn how to read batch tables."),
           "catalytic_pool", [
               section("overview", tr("按工艺分类查阅", "Process groups"),
                       bullets(group_link(group) for group in GROUPS)),
               section("reading", tr("批次表格与符号说明", "How to read batch tables"),
                       paragraph(tr("每道工艺词条都列出对应设备、每批精确投料与产物、耗电功率与耗时，以及简化的化学反应说明。催化反应池的推荐档位中，0 档代表常温或常压标准条件，1 至 3 档代表不同加热或加压等级。",
                                    "Each process entry lists its machine, exact per-batch inputs and outputs, power draw, duration and reaction notes. On a Catalytic Reaction Pool, setting 0 denotes standard ambient temperature or pressure, while tiers 1 to 3 are higher heat or pressure levels.")),
                       paragraph(tr("产物数量后面的百分数表示这项产出的获得概率（例如 12.5%）。若百分数前带有加号（例如 +12.5%），表示基础数量必然产出，概率仅判定能否额外多得一份。催化剂寿命栏会同时标明推荐档位下的可用批次数与再生工艺链接。",
                                    "A plain percentage beside a product (such as 12.5%) is the chance of receiving that output at all. A percentage after a plus sign (such as +12.5%) means the base amount is guaranteed and the roll only decides the bonus quantity. Processes using wearable catalysts also list their batch life at recommended settings and link to the regeneration process.")),
                       note(tr("投料计量与反应方程式", "Batch units and equations"),
                            tr("化学方程式仅用来说明主反应原理，游戏内矿浆、馏分与溶液均按批次配比计量，实际投料请严格以表格中的物品数量和毫桶数（mB）为准。",
                               "Chemical equations illustrate the main reaction only. Slurries, distillates and solutions follow game batch ratios, so always measure inputs by the item counts and millibuckets (mB) shown in the table."), "info"),
                       paragraph(machines + "  " + changes))],
           tags=("反应原理", "批次配方", "反应方程式", "chemistry", "reactions"))

    create("machine_operation", "routes", 3, tr("机器操作与扩建", "Operating machines"),
           tr("介绍机器储能与储罐容量、工艺选择、催化反应池调档，以及催化剂再生和 3 倍速多方块扩建。", "Power buffers, tank capacities, process selection, Catalytic Reaction Pool tuning, catalyst regeneration and 3x multiblock expansions."),
           "assembler", [
               section("overview", tr("基础操作、储能与停机", "Basic operation, power and pausing"),
                       paragraph(tr("化工纪元的所有加工设备均内置 2,000,000 FE 储能槽（单刻最高受电 65,536 FE/t）与 1 个电池放电槽，各面均可接入导线、物品管道或流体管道；每个内置流体罐容量固定为 8,000 mB。机器默认根据输入槽与输入罐内容自动匹配工艺，也可在界面点击翻页按钮锁定为指定工艺。",
                                    "Every Chemiera processing machine holds a 2,000,000 FE internal buffer (up to 65,536 FE/t input), a battery discharge slot and 8,000 mB fluid tanks, accepting cables and pipes on all faces. Machines match recipes automatically from their inputs, or you can lock a specific process on the machine screen.")),
                       paragraph(tr("开工前机器会为所有可能产物（含概率副产的最大数量）检查输出空间，避免消耗一半原料后卡料。若要取消正在运行的批次，必须先点击暂停按钮再执行取消，已经消耗的电量不会退还。",
                                    "Before starting a batch, a machine checks output room for every possible product, including maximum chance outputs, so partial inputs are never consumed. To cancel an active batch, pause the machine first; FE already spent is not refunded.")),
                       paragraph(tr("催化反应池的温度与压力默认为自动档（A），会自动采用当前工艺的推荐档位。手动切换 1 至 3 档会从下一批开始生效：提高温度或压力会加快加工但也增加功耗，还可能影响概率副产的几率；在合成氨工艺中，手动调温调压会同时改变单批氨气产量与需要回流的氮气和氢气余量。",
                                    "Heat and pressure on a Catalytic Reaction Pool default to Automatic (A), which uses each recipe's recommended tier. Manual settings (tiers 1 to 3) take effect on the next batch, changing speed, power draw and variable byproduct odds. In ammonia synthesis, manual settings also change ammonia yield and the amount of unreacted nitrogen and hydrogen returned to the outlets."))),
               section("upgrades", tr("催化反应池升级与催化剂", "Catalytic pool upgrades and catalysts"),
                       table(tr(["位置", "容量、升级与规则"], ["Slot", "Capacity, upgrades and rules"]),
                             tr([["物品槽", "默认每侧 4 格，安装 1 枚机电纪元物体托盘升级后扩至每侧 6 格。取下升级前须停机并清空第 5、6 格。"],
                                 ["流体罐", "默认每侧 2 罐，安装 1 枚机电纪元流体罐扩展升级后扩至每侧 3 罐，每罐 8,000 mB。取下升级前须停机并排空第 3 罐。"],
                                 ["催化剂槽", "独立 1 格。普通催化剂（铁基、铜基、固体酸、复合氧化物和钒系催化剂）无损耗；高级催化剂失活后留在原槽，管道也可直接抽走再生。"]],
                                [["Item slots", "4 per side by default, or 6 per side with 1 Machinera Item Tray Upgrade. Stop the batch and empty slots 5 and 6 before removing the upgrade."],
                                 ["Fluid tanks", "2 per side by default, or 3 per side with 1 Machinera Fluid Tank Expansion Upgrade (8,000 mB each). Stop the batch and drain tank 3 before removing."],
                                 ["Catalyst slot", "1 dedicated slot. Ordinary catalysts (iron, copper, acid, oxide, vanadium) never wear out. Spent advanced catalysts stay in this slot and can be extracted by pipes for regeneration."]])),
                       paragraph(tr("分子筛、负载型金属和聚合三类高级催化剂在推荐档位下默认可用 128 批（负载型铂催化剂可用 512 批）。剩余活性跌破一半后，加工时间会逐步延长（最低降至原速的 75%，不减少产物收率）。失活后请取出按对应工艺再生：分子筛在热解炉通氧气，负载型金属和铂在热解炉通氢气，聚合催化剂在搅拌溶解仓用乙酸乙酯清洗。",
                                    "Zeolite, supported metal and polymerization catalysts last 128 batches at recommended settings (supported platinum lasts 512). Once remaining activity falls below half, batch time increases down to a 75% efficiency floor without lowering product yield. Regenerate spent zeolite with oxygen in a Pyrolysis Furnace, spent metal or platinum with hydrogen in a Pyrolysis Furnace, and spent polymerization catalyst with ethyl acetate in an Agitated Dissolver."))),
               section("structure", tr("多方块扩建（3 倍速）", "Multiblock expansions (3x speed)"),
                       paragraph(tr("在背包备齐结构方块后，手持§<item;chera:assembler>右击控制器即可自动搭建；潜行右击可提示首个缺件与坐标。下表三台设备单机就能正常运行，完成扩建后加工速度提升至 3 倍，每批消耗的原料和总电量保持不变（工作期间瞬时功耗同步变为 3 倍）。",
                                    "Carry the structural blocks and right-click a controller with a §<item;chera:assembler> to place them automatically, or sneak-right-click to locate missing parts. The three machines below run standalone at 1x speed; expanding them triples processing speed while keeping batch materials and total FE identical (tripling FE/t draw while active).")),
                       table(tr(["设备", "扩建结构（控制器正面保持留空）"], ["Machine", "Expansion layout (front stays open)"]),
                             tr([["催化反应池", "控制器左侧、右侧与正上方各放 1 个工业耐压外壳（共 3 个），左右两侧外壳正上方各放 1 个并联反应室（共 2 个）。"],
                                 ["熔融电解池", "3 个工业耐压外壳位置与催化反应池相同，左右外壳正上方改放各 1 个电极组（共 2 个）。"],
                                 ["减压蒸馏器", "控制器正上方依次叠放 2 节精馏塔节，最顶部放置 1 个冷凝器。"]],
                                [["Catalytic Reaction Pool", "Place 1 Pressure Casing on the left, right and top of the controller (3 total), plus 1 Parallel Reaction Chamber above each side casing (2 total)."],
                                 ["Molten Salt Electrolyzer", "Place the same 3 Pressure Casings, with 1 Electrode Bank above each side casing (2 total)."],
                                 ["Vacuum Still", "Stack 2 Distillation Column Sections directly above the controller, topped by 1 Condenser."]])),
                       paragraph(tr("石油钻井架与原油初馏塔属于必建多方块，未搭齐结构前无法启动，详见油田路线说明。",
                                    "The Oil Drilling Rig and Crude Distillation Tower require their full multiblock before they can start; see the oil production guide for details.")),
                       paragraph(route_link("oil") + "  " + index))])

    create("field_equipment", "routes", 6, tr("现场工具与工程套装", "Field equipment"),
           tr("定量移液器、多方块装配器、工程护甲与量子融合护甲的操作方法与耗电说明。", "How to operate the Metering Pipette, Multiblock Assembler, Engineering Armor and Quantum Fusion pieces."),
           "pipette", [
               section("overview", tr("定量移液器与多方块装配器", "Metering Pipette and Multiblock Assembler"),
                       paragraph(tr("§<item;chera:pipette>最大容量 1,000 mB。对空右击切换单次移液量（25、50、100、250、500 或 1,000 mB），潜行对空右击切换 1 至 4 号储罐槽位。空管右击化工控制器会从所选输出槽吸液，装液后右击会向所选输入槽注液。设备未运行批次时，潜行右击控制器可从所选输入槽抽回残留原料液。",
                                    "The §<item;chera:pipette> holds up to 1,000 mB. Right-click in the air to cycle dose size (25, 50, 100, 250, 500 or 1,000 mB) and sneak-right-click in the air to select tank lane 1 to 4. Right-click a controller with an empty pipette to draw from the selected outlet, or with a filled pipette to feed the selected inlet. When the machine is idle, sneak-right-click to pull leftover fluid back out of the selected inlet.")),
                       paragraph(tr("手持§<item;chera:assembler>潜行右击任意多方块控制器可查首个缺件及坐标；背包带齐所需结构方块后直接右击控制器，工具会自动把部件摆放到位。",
                                    "Sneak-right-click any multiblock controller with a §<item;chera:assembler> to find the first missing or blocked block and its coordinates. Carry the parts and right-click normally to build the structure automatically.")),
                       paragraph(machines)),
               section("suit", tr("工程护甲与量子融合", "Engineering armor and quantum fusion"),
                       paragraph(tr("四件工程护甲均与机电纪元纳米护甲同级储能，不消耗耐久，通过充电台或蓄电设备补电即可持续使用。",
                                    "All four engineering armor pieces match Machinera nano armor power capacity, take no durability damage and recharge in standard energy storage blocks.")),
                       bullets(tr(["智能工程头盔：瞄准 8 格内的化工设备时在操作栏显示名称、电量和状态（8 FE）；潜行瞄准方块可沿朝向探测前方 5 格内的矿石并报坐标（32 FE）；驾车时自动监测前方 2 至 10 格的水与熔岩（40 FE）。",
                                   "复合材料动力胸甲：空中下落时按住潜行并抬头仰视（仰角超过 15°）即可原地悬停并清除摔落距离（60 FE/t）；每 5 刻自动为主手的可充电工具充入最多 1,000 FE。",
                                   "动力外骨骼护腿：疾跑时每 12 刻消耗 48 FE，持续提供速度 I 和跳跃提升 I 效果。",
                                   "磁力工程靴：下落时贴近金属音效方块按住潜行即可悬停制动（10 FE/t）；摔落高度超过 3 格时自动按向上取整格数乘 32 FE 抵消跌落伤害。"],
                                  ["Smart Engineering Helmet: shows name, FE and status of Chemiera machines within 8 blocks (8 FE); sneak while looking at a block to scan up to 5 blocks ahead for ores (32 FE); warns drivers of water or lava 2 to 10 blocks ahead (40 FE).",
                                   "Powered Composite Chestplate: sneak and look up (more than 15 degrees above horizontal) while falling to hover and reset fall distance (60 FE/t); recharges a compatible FE tool in your main hand at up to 1,000 FE every 5 ticks.",
                                   "Powered Exoskeleton Leggings: spend 48 FE every 12 ticks while sprinting for Speed I and Jump Boost I.",
                                   "Magnetic Work Boots: sneak beside any metal-sounding block while falling to brake to a stop (10 FE/t); automatically spend 32 FE per block (rounded up) to cancel fall damage beyond 3 blocks."])),
                       paragraph(tr("四个部位均可单独在工作台与对应的机电纪元量子护甲融合（需配 4 个绝缘件、2 块纤维增强复合板和 1 块高级合金）。融合件保留双方全部功能，升级至量子级储能上限，并继承原量子件的自定义名称、附魔及两件护甲的合计电量。",
                                    "Each piece can be fused separately with its matching Machinera quantum armor piece using 4 electrical insulators, 2 fiber-reinforced panels and 1 advanced alloy. The fused piece keeps both feature sets at quantum capacity and transfers the quantum piece's custom name, enchantments and combined stored FE.")),
                       show(tr("工程护甲四件套", "Engineering armor set"), ["engineering_" + slot for slot in ("helmet", "chestplate", "leggings", "boots")]))])


def oil_field(tr):
    return [section("drilling", tr("勘探、完井与驱油", "Survey, drilling and recovery"),
                    paragraph(tr("地下油田仅生成在主世界，按固定的 128×128 格区域分布。手持石油勘探仪右击：若身处油田内，会显示剩余储量（mB）、共享开采速率（mB/s）及尚未使用的驱油措施；若不在油田内，会向周边最多 5 个区域搜索并报出最近油田的中心坐标。同一区域内的所有油井共享储量与速率上限，拆迁井架或抽油机不会重置油田。",
                                 "Oil fields generate only in the Overworld on a fixed 128 by 128 block grid. Right-click with an Oil Prospector: inside a field it reports remaining reserves (mB), shared production rate (mB/s) and unused recovery methods; outside a field it scans up to 5 sectors away and reports the center coordinates of a nearby field. All wells in one sector share its reserve and flow rate, and moving rigs never resets a field.")),
                    table(tr(["阶段", "结构、耗材与操作要点"], ["Stage", "Structure, supplies and steps"]),
                          tr([["搭建钻井架", "在油田内放置石油钻井架控制器，背包带齐 18 个工业耐压外壳和 3 节精馏塔节，用多方块装配器自动摆好（正面留空接电）。"],
                              ["钻井完井", "向物品槽放入 8 根机电纪元采矿管道和 1 份加重钻井泥浆，接通电源以 96 FE/t 连续运行 600 刻（30 秒）；材料仅在完井瞬间消耗。"],
                              ["换装抽油机", "拆掉钻井架控制器，在完全相同的方块坐标放上抽油机，接通电源（工作时每刻耗 64 FE）与原油输出储罐即可开始采油。"]],
                             [["Rig assembly", "Place an Oil Drilling Rig controller inside the field, carry 18 Pressure Casings and 3 Distillation Column Sections and build the frame with a Multiblock Assembler (front stays open)."],
                              ["Drilling", "Load 8 Machinera mining pipes and 1 weighted drilling mud, then power the rig at 96 FE/t for 600 ticks (30 seconds). Supplies are consumed only on completion."],
                              ["Pumpjack swap", "Remove the rig controller and place a Pumpjack at the exact same block coordinates. Connect power (64 FE per active tick) and a crude oil tank to begin pumping."]])),
                    note(tr("停产后的驱油增产", "Recovery after pumping stops"),
                         tr("当前油量抽空后，可向抽油机投入本油田尚未用过的驱油材料（每轮以 128 FE/t 运行 300 刻，同一油田同时仅限一台抽油机执行驱油）：流体罐注入 4,000 mB 水按初始储量恢复 30%，物品槽投入 1 个注气筒恢复 45%，投入 1 份化学驱油剂恢复 60%。每种措施每片油田只生效一次，全部用完并采尽后油田永久枯竭。",
                            "When reserves run dry, load an unused recovery method into one Pumpjack in the field (each runs at 128 FE/t for 300 ticks, one active treatment per field): 4,000 mB of water in the fluid inlet restores 30% of initial reserves, 1 Gas Injection Cartridge restores 45% and 1 Oil Displacement Agent restores 60%. Each method works once per field; after all methods and the final pass are spent, the field is permanently depleted.") + " "
                         + link("oil_recovery", tr("查看驱油表", "Recovery table")), "warning"))]


def driving(tr):
    return [section("controls", tr("部署、加油、操控与拆收", "Deployment, fueling, controls and pickup"),
                    paragraph(tr("在空旷平坦的 3×3 区域右击放置工程机械。每台机械配备 16,000 mB 油箱和 27 格车载货仓：手持生物柴油（144 FE/mB）、合成柴油（168 FE/mB）、柴油（192 FE/mB）或高性能燃油（256 FE/mB，最高速度提升 15% 且作业间隔更短）的桶或通用流体单元右击即可加油；油箱内有余油时不能混加不同燃料。空手右击上车，潜行离座；车外潜行右击或车内按货仓键打开 27 格货仓。",
                                 "Deploy a construction vehicle on a clear, level 3 by 3 area. Each vehicle has a 16,000 mB fuel tank and a 27-slot cargo hold. Right-click with buckets or universal fluid cells of biodiesel (144 FE/mB), synthetic diesel (168 FE/mB), diesel (192 FE/mB) or premium fuel (256 FE/mB, plus 15% top speed and faster work strokes) to refuel; you cannot mix fuel types until the tank is empty. Right-click empty-handed to board, sneak to dismount, and sneak-right-click outside (or press the hold key inside) to open the 27-slot hold.")),
                    table(tr(["按键", "操作说明"], ["Key", "Action"]),
                          [["§<key;key.chera.vehicle." + key + ">", tr(a, b)] for key, a, b in (
                              ("work", "按住持续作业，松开立即停止", "Hold to work and release to stop"),
                              ("assist", "切换作业辅助（对齐正方向，锁定推土机高程，盾构机自动推进，挖掘机按 15° 对齐并向下寻找可挖方块）", "Toggle assist (cardinal alignment, grade lock on Bulldozer, auto-advance on Tunnel Boring Machine, 15-degree snap and downward search on Excavator)"),
                              ("raise", "升铲或伸长挖臂（−2 至 +2 档）", "Raise blade or extend boom (-2 to +2)"),
                              ("lower", "降铲或收回挖臂（−2 至 +2 档）", "Lower blade or retract boom (-2 to +2)"),
                              ("mode", "切换主模式与辅助模式（挖掘机倾倒方块、推土机填平凹坑、盾构机铺设管片、压路机压实土径）", "Switch primary and auxiliary mode (Excavator dump, Bulldozer fill, Tunnel Boring Machine lining, Road Roller dirt path)"),
                              ("hold", "停车并打开 27 格车载货仓", "Stop and open the 27-slot cargo hold"))]),
                    paragraph(tr("使用压路机铺沥青前在货仓放好沥青混合料，使用盾构机铺衬砌前放好盾构管片，使用推土机填洼前备好泥土、沙砾、圆石、沙子或深板岩圆石。若要改为纯电驱动，先用空桶或空通用流体单元完全排空油箱，再用纯电动力改装套件右击车辆；改装后内置 4,000,000 FE 储能槽，可手持电池右击充电，或将充好电的动力电池组放入货仓自动补电。",
                                 "Load Asphalt Mix for paving, Tunnel Lining Segments for tunnel lining, and dirt, gravel, cobblestone, sand or cobbled deepslate for bulldozer filling. To switch to electric drive, drain the tank completely with empty buckets or empty universal cells and right-click with an Electric Drive Conversion Kit. Electric vehicles hold 4,000,000 FE internally and recharge from batteries used on the vehicle or stored in the cargo hold.")),
                    paragraph(tr("收回工程机械时，先清空全部 27 格货仓并排空燃油油箱（纯电车辆无需放空电量），然后空手潜行左击车身即可拆回物品；纯电车辆还会同步退还纯电动力改装套件。",
                                 "To pick up a parked vehicle, empty all 27 cargo slots and drain any remaining liquid fuel (electric vehicles keep their kit without draining FE), then sneak-attack the vehicle to drop it as an item. Electric vehicles also return their Electric Drive Conversion Kit.")))]
