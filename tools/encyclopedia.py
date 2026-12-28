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
        summaries["quantum_engineering_" + slot] = summaries["engineering_" + slot]
        articles["quantum_engineering_" + slot] = (
            "用同一部位的量子装备和工程装备，配合绝缘件、纤维增强复合板和高级合金合成。" + article[0],
            "Combine the matching quantum and engineering pieces with insulators, composite panels and advanced alloy. " + article[1])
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
           tr("用小麦制肥，再从草木灰中回收钾盐。", "Make fertilizer from wheat and recover potash from surplus ash."),
           "pyrolyzer", [
               section("overview", tr("第一批肥料", "Your first fertilizer"),
                       paragraph(tr("将§<item;chera:pyrolyzer>接到机电纪元的火力发电机上。放入 4 份小麦，流体入口留空。按默认配方，热解炉以 24 FE/t 工作 160 刻（8 秒），产出 2 份草木灰和 1 块木炭。",
                                    "Connect a §<item;chera:pyrolyzer> to a Machinera generator. Insert four wheat and leave the fluid inlet empty. The default batch takes 160 ticks (8 seconds) at 24 FE/t and yields two plant ash and one charcoal.")),
                       paragraph(tr("在工作台上将 1 份草木灰与 1 份骨粉混合，得到 3 份机电纪元肥料。多余的草木灰加水浸取，过滤后将浸出液送去结晶，即可得到碳酸钾。",
                                    "Craft one plant ash with one bone meal for three Machinera fertilizer. Leach surplus ash with water, filter the slurry, then crystallize the liquor for potassium carbonate.")),
                       show(tr("从热解到结晶", "From wheat to potash"), ["pyrolyzer", "dissolver", "filter", "crystallizer"])),
               section("lookup", tr("配方与反应原理", "Recipes and chemistry"),
                       bullets([index, link("electronics",tr("从第一块电路板到智能工厂","From the first board to smart production")), machines, changes, gear]),
                       note(tr("查询物品", "Item lookup"),
                            tr("在背包或机器界面将鼠标停在物品上，按 §<key;key.wikiera.open_wiki> 可打开对应词条。配方卡右上角可切换合成与用途。",
                               "Hover over an item in an inventory or machine and press §<key;key.wikiera.open_wiki> to open its article. The buttons on each recipe card switch between recipes and uses."))),
               section("routes", tr("按目标选择生产路线", "Production routes"),
                       paragraph(tr("先用盐水制碱，再浸出铝土矿。铝板可用于制造减压蒸馏器和催化反应池。只要备齐设备、原料和升级件，便可投产，无须先取得进度。",
                                    "Use brine to make alkali for bauxite leaching. Aluminium plates go into vacuum stills and catalytic pools. Production needs equipment, materials and upgrades. Advancements only record milestones.")),
                       bullets(route_link(key) for key in ROUTE_GROUPS))],
           tags=("化工纪元", "Chemiera", "肥料", "fertilizer"))

    create("electronics", "routes", 6, tr("电子工业与智能工厂", "Electronics and smart production"),
           tr("用红石工艺生产第一批高级电路板，在 MFE 阶段建成洁净室。", "Solder your first advanced circuits and build a cleanroom at the MFE stage."),
           "electronic_workbench", [
               section("overview", tr("手焊与留样", "Soldering and drawings"),
                       paragraph(tr("按原有摆法制作待焊板。接上电源，给电子工作台装入一块待焊板、两个碳膜电阻、两个纸介电容和四份焊锡丝。手持电烙铁右击四次。完成后取出高级电路板。用纸右击导出图纸，在另一台工作台或自动焊接机上右击即可导入。",
                                    "Craft an unfinished board using the familiar layout. Supply the bench with power, one board, two resistors, two capacitors and four solder wires. Use the iron four times. Take the advanced circuit and copy its design with paper. Use the drawing on another bench or a soldering machine.")),
                       show(tr("制板工具", "Workbench supplies"), ["pending_board","electronic_workbench","soldering_iron","drawing_redstone"])),
               section("parts", tr("两条分立元件产线", "Two discrete device routes"),
                       paragraph(tr("炼锌时可从焙砂回收锗。也可以直接用二氧化硅粉和炭粉制取高纯硅。长晶切片后，两种晶片均能用蒸馏水生产晶体管和二极管。改用电子级清洗液，合格数量增加一半。用任意一种晶体管都能造出自动焊接机。",
                                    "Recover germanium while refining zinc or reduce silica with charcoal. Grow and slice either material. Distilled water is sufficient for transistors and diodes. Electronic cleaner yields 50% more. Either type of transistor can power your first soldering machine.")),
                       show(tr("共用设备", "Shared equipment"), ["crystal_slicer","discrete_fabricator","transistor_board","soldering_machine"])),
               section("prototypes", tr("验证原型板", "Commissioning a design"),
                       paragraph(tr("手焊原型板，手持原型板右击下表对应的运行中设备。用验证样板、掩模基片和清洗液在长晶切片机制版。样板和掩模都能重复使用。四类基础芯片可以按任意顺序研发，专用处理器原型需要全部四类。",
                                    "Hand-solder a prototype and use it on the matching machine while it runs. Combine the validated design, a mask blank and cleaner in the crystal slicer. Reuse designs and masks. Research the first four in any order, then use all four to prototype a dedicated processor.")),
                       table([tr("原型板", "Prototype"), tr("验证设备", "Running machine"),tr("用途","Applications")],[
                           [link("power_prototype",tr("电源管理","Power")),tr("长晶切片机","Crystal slicer"),tr("MFSU、量子护甲","MFSU and quantum armor")],
                           [link("logic_prototype",tr("逻辑","Logic")),tr("分立器件制造机","Discrete fabricator"),tr("复制机、显卡","Replicator and graphics card")],
                           [link("memory_prototype",tr("存储","Memory")),tr("自动焊接机","Soldering machine"),tr("复制机、手提电脑","Replicator and laptop")],
                           [link("signal_prototype",tr("信号处理","Signal")),tr("过滤机","Filter"),tr("量子头盔、手机","Quantum helmet and phone")],
                           [link("processor_prototype",tr("专用处理器","Processor")),tr("晶圆加工机","Wafer processor"),tr("智能装配、矿场调度","Smart assembly and mine dispatch")]])),
               section("cleanroom", tr("建造洁净室", "Building a cleanroom"),
                       paragraph(tr("先试建外尺寸 5 × 5 × 4 的厂房。控制器放在西北底角，向东、南、上三条棱都用壁板。屋顶中央装过滤单元，侧墙装铁门，剩余表面用壁板或玻璃封闭。给控制器和两台室内设备分别供电。开门会暂时降低洁净度。封装机可放在室外。",
                                    "Start with a 5 × 5 × 4 outer shell. From the northwest floor corner controller, run panel edges east, south and up. Install a roof filter and an iron door. Seal all other faces with panels or glass. Power the controller and both indoor machines separately. Opening the door briefly lowers purity. Package the dies outside.")),
                       show(tr("晶圆线", "Wafer line"), ["cleanroom_controller","lithographer","wafer_processor","chip_packager"]),
                       note(tr("良率", "Yield"),tr("交付优先达到 60 即可开工，合格两枚。达到 80 时合格三枚。节料优先等到 95，合格四枚。开工后洁净度不足，整批暂停，物料与进度保留。","Fast mode starts at 60 for two dies. At 80 you get three. Yield mode waits for 95 and delivers four. A drop below the reserved grade pauses production with progress and supplies intact."))),
               section("supply", tr("扩建工厂", "Expanding the factory"),
                       paragraph(tr("先给 MFSU 焊好集成主控板，再选择矿场、消费电子或车间联产。工厂间要接通实际物流。无线通信终端传递订单，装卸货仍由运输设备完成。",
                                    "Solder an integrated controller for the MFSU, then expand into mining, consumer products or workshop orders. Connect actual transport links between plants. Radio carries orders while logistics devices carry cargo.")),
                       bullets([group_link("electronics"),link("workshop_controller",tr("车间订单","Workshop orders")),link("smart_miner",tr("矿场","Mining")),link("service_station",tr("公共水电","Utilities")),link("plant_blueprint",tr("异地施工","Remote construction"))]))])

    create("process_index", "routes", 2, tr("工艺总目", "Process index"),
           tr("按原料或生产目的查找当前世界的工艺。", "Find processes available in this world by material or purpose."),
           "catalytic_pool", [
               section("overview", tr("工艺分类", "Process groups"),
                       bullets(group_link(group) for group in GROUPS)),
               section("reading", tr("批次用量与反应原理", "Quantities and chemistry"),
                       paragraph(tr("每道工艺列出设备、每批投料与产物、耗电和反应原理。温度或压力为 0 档时采用常规条件。数量旁的百分数表示获得该产物的概率，带加号时只对额外部分判定。",
                                    "Each process lists equipment, batch quantities, energy and the underlying chemistry. A setting of 0 denotes standard conditions. A percentage is the chance of receiving that product. After a plus sign it applies only to the bonus.")),
                       note(tr("投料单位", "Batch units"),
                            tr("方程式说明化学反应。矿浆、馏分和溶液按游戏批次计量，实际投料以物品数量和流体毫桶数为准。",
                               "Equations describe reactions. For each batch use the item counts and fluid volumes in mB shown in the table. A millibucket does not represent a mole."), "info"),
                       paragraph(machines + "  " + changes))],
           tags=("反应原理", "批次配方", "反应方程式", "chemistry", "reactions"))

    create("machine_operation", "routes", 3, tr("机器操作与扩建", "Operating machines"),
           tr("自动匹配工艺、调整温度和压力、安装升级件与扩建设备。", "Select batches, set operating conditions and expand equipment."),
           "assembler", [
               section("overview", tr("选择工艺与停机", "Selecting a process"),
                       paragraph(tr("机器会自动匹配原料，也可在界面中选定工艺。开机前为每种产物预留出口，包括可能出现的副产物。取消正在加工的批次须先暂停，已用的电量不退还。",
                                    "Machines match the feed automatically. You can also select a process on the machine screen. Leave room for all products, including chance outputs. Pause before cancelling a batch. Energy already spent is lost.")),
                       paragraph(tr("催化反应池的温度和压力设为自动档（A）时采用配方推荐档位。手动调整从下一批生效，可能影响功率、用时和产物。以合成氨为例，温度和压力会改变氨气产量以及需要回流的余气量。",
                                    "Set heat and pressure to A (automatic) on a catalytic pool to use the recommended settings. Manual changes apply to the next batch and can affect power, duration and yield. In ammonia synthesis they also change how much gas returns to the inlets."))),
               section("upgrades", tr("催化反应池", "Catalytic reaction pool"),
                       table(tr(["部位", "配置与用途"], ["Part", "Configuration"]),
                             tr([["物品槽", "每侧 4 格，装入物体托盘升级后增至 6 格。"],
                                 ["流体槽", "每侧 2 罐，装入流体罐扩展升级后增至 3 罐。每罐可存 8,000 mB。"],
                                 ["催化剂", "单独放置。普通催化剂可反复使用，失活的催化剂须从原槽取出。"]],
                                [["Items", "Four slots per side, or six with an item tray."],
                                 ["Fluids", "Two tanks per side, or three with a tank expansion. Each holds 8,000 mB."],
                                 ["Catalyst", "Use the separate slot. Ordinary catalysts are reusable. Remove spent catalysts from this slot."]])),
                       paragraph(tr("分子筛、负载型金属和聚合三类催化剂默认可用 128 批，活性降低后加工时间会延长。具体寿命和再生方法见相应工艺。",
                                    "Zeolite, supported metal and polymerization catalysts last 128 batches by default. Processing slows as activity falls. See the individual process for catalyst life and regeneration."))),
               section("structure", tr("多方块结构", "Multiblock structures"),
                       paragraph(tr("将部件带在身上，对控制器使用§<item;chera:assembler>即可搭建。潜行使用可检查缺件。下列三种设备单机也能工作，扩建后加工速度提高，消耗的材料和每批总用电量不变。",
                                    "Carry the parts and use a §<item;chera:assembler> on the controller. Sneak while using it to find missing parts. These three machines also work alone. Expanding them speeds up processing without changing the materials or energy per batch.")),
                       table(tr(["设备", "扩建方法"], ["Machine", "Expansion"]),
                             tr([["催化反应池", "控制器左右及正上方各放 1 个工业耐压外壳，左右外壳上各放 1 个并联反应室。"],
                                 ["熔融电解池", "外壳位置与催化反应池相同，将两侧的并联反应室换成电极组。"],
                                 ["减压蒸馏器", "上方依次叠放 2 节精馏塔节和 1 个冷凝器。"]],
                                [["Catalytic pool", "Fit casings above the controller and on either side. Place a reaction chamber above each side casing."],
                                 ["Molten salt cell", "Use the same three casings but put electrode banks on the side casings."],
                                 ["Vacuum still", "Stack two column sections and a condenser above the controller."]])),
                       paragraph(route_link("oil") + "  " + index))])

    create("field_equipment", "routes", 6, tr("现场工具与工程套装", "Field equipment"),
           tr("定量移液器、多方块装配器与工程装备的使用方法。", "Transfer fluids, assemble structures and use powered armor."),
           "pipette", [
               section("overview", tr("移液与装配", "Transferring fluids and assembling machines"),
                       paragraph(tr("手持§<item;chera:pipette>对空使用可切换移液量。潜行对空使用可选择储罐。空管从输出罐抽取产物，装液后可向输入罐注料。机器空闲时，潜行使用空管可以回收输入罐里的原料。",
                                    "Use the §<item;chera:pipette> in the air to change the dose. Sneak while doing so to choose a tank. An empty pipette draws from an outlet and a filled one feeds an inlet. Sneak with an empty pipette to recover unused inputs from an idle machine.")),
                       paragraph(tr("潜行对控制器使用多方块装配器可检查缺件，备齐材料后直接使用即可搭建。",
                                    "Sneak and use the assembler on a controller to check missing parts. Carry the parts and use it normally to assemble the structure.")),
                       paragraph(machines)),
               section("suit", tr("供电与穿戴", "Powered armor"),
                       bullets(tr(["工程头盔可查看设备状态。潜行时探矿，驾车时预警前方的水与熔岩。",
                                   "下落时潜行并抬头可借助胸甲悬停。胸甲也会给主手工具充电。",
                                   "护腿辅助疾跑。磁力工程靴可减轻跌落伤害，下落时靠近金属表面潜行可停住。"],
                                  ["The helmet reports machine status, scans for ore while sneaking and warns of water and lava while driving.",
                                   "Sneak and look up while falling to hover. The chestplate also recharges the tool in your main hand.",
                                   "Leggings assist sprinting. The boots reduce fall damage and let you stop a fall by sneaking next to metal."])),
                       paragraph(tr("每个部位都可单独与对应的量子装备融合。", "Each piece can be fused separately with its quantum counterpart.")),
                       show(tr("工程装备", "Engineering armor"), ["engineering_" + slot for slot in ("helmet", "chestplate", "leggings", "boots")]))])


def oil_field(tr):
    return [section("drilling", tr("勘探与完井", "Survey and drill"),
                    paragraph(tr("在主世界使用石油勘探仪寻找油田。同一片 128 × 128 格区域的井共享储量和开采速率。移走井架不会重置油田。",
                                 "Use an oil prospector in the Overworld. Wells in the same 128 × 128 block field share its reserve and flow limit. Moving a rig does not reset the field.")),
                    table(tr(["工序", "材料与操作"], ["Step", "Materials and operation"]),
                          tr([["搭建井架", "对控制器使用多方块装配器。井架需要 18 个工业耐压外壳和 3 节精馏塔节。"],
                              ["钻井", "投入 8 根采矿管道和 1 份加重钻井泥浆，以 96 FE/t 工作 600 刻。"],
                              ["抽油", "在井架控制器原位换装抽油机，接好电源与原油储罐。"]],
                             [["Assembly", "Use the assembler on the controller with 18 pressure casings and three column sections."],
                              ["Drilling", "Supply eight mining pipes, one weighted drilling mud and 96 FE/t for 600 ticks."],
                              ["Pumping", "Replace the rig controller with a pumpjack at the exact same position. Connect power and a crude oil tank."]])),
                    note(tr("停产后的处理", "When pumping stops"),
                         tr("默认可注入 4,000 mB 水，也可投入 1 个注气筒或 1 份化学驱油剂。每种措施对同一油田只生效一次。全部用完后再采空，油田便永久枯竭。",
                            "Default treatments take 4,000 mB of water, one gas cartridge or one displacement agent. Each can be used once per field. After the last pass the field is permanently depleted.") + " "
                         + link("oil_recovery", tr("查看可用措施", "Available methods")), "warning"))]


def driving(tr):
    return [section("controls", tr("驾驶与作业", "Driving and operation"),
                    paragraph(tr("在平地上放置机械，手持燃料容器右击加油。空手右击上车，潜行右击打开货仓。用移动键驾驶，潜行离座。",
                                 "Deploy on level ground. Use a filled container to refuel, an empty hand to board, or sneak and use to open the hold. Drive with movement keys and sneak to dismount.")),
                    table(tr(["按键", "操作"], ["Key", "Action"]),
                          [["§<key;key.chera.vehicle." + key + ">", tr(a, b)] for key, a, b in (
                              ("work", "按住作业，松开停止", "Hold to work and release to stop"),
                              ("assist", "切换作业辅助，保持作业方向", "Toggle assistance to maintain alignment"),
                              ("raise", "升铲或伸臂", "Raise blade or extend arm"),
                              ("lower", "降铲或收臂", "Lower blade or retract arm"),
                              ("mode", "切换作业模式", "Switch modes"),
                              ("hold", "打开车载货仓", "Open the cargo hold"))]),
                    paragraph(tr("铺路前在货仓备好沥青混合料，掘进并铺设隧道衬砌前需备好盾构管片。停车后用空桶或通用流体单元取回余油，油箱清空后即可使用纯电动力改装套件。改装后由货仓中的电池供电。",
                                 "Carry asphalt mix for paving and lining segments for tunnel walls. Park and drain the fuel with empty buckets or universal cells. Apply an electric drive kit to the empty vehicle and put charged batteries in the hold.")))]
