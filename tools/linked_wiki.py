"""Wikiera pages distributed only with Chemiera, using the selected Machinera book."""
import csv
import json
import os
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
BOOK = 'assets/mhera/era_wiki/entries/'
# Each retired or replaced industrial route has an explanation, separate from its live recipe.
TOPICS = {
    'steel': ('steel reduction', '高炉炼钢与钢板酸洗', 'Steel and pickling', 'mhera:steel_ingot'),
    'ores': ('lithium copper gold iridium tailings quartz sulfur', '选矿与伴生回收', 'Ore processing and byproducts', 'chera:lithium_carbonate'),
    'cells': ('battery', '一次性电池与充电电池', 'Batteries', 'mhera:advanced_re_battery'),
    'materials': ('fiber rubber etching', '碳板、橡胶与电路板', 'Carbon, rubber and circuits', 'chera:etched_board'),
    'electronics': ('', '从焊接到集成电路', 'From soldering to integrated circuits', 'chera:pending_board'),
    'farm': ('phosphate ferment sugar char pulp', '肥料、发酵与造纸', 'Fertilizer, fermentation and paper', 'chera:paper_pulp_bucket'),
    'chemistry': ('building gypsum glass crystal iodine cooling isotope', '建材、盐类与重水', 'Construction materials, salts and heavy water', 'chera:gypsum_slurry_bucket'),
    'gas': ('biogas methane syngas coke', '煤与燃气', 'Coal and fuel gases', 'chera:syngas_bucket'),
}


def recipe(item, title):
    # A recipe block queries the active host and process registries in both directions.
    # Static machine_recipe examples would also enter the global reverse index.
    return dict(type='recipe', item=item, title=title)


def paragraph(text):
    return dict(type='paragraph', text=text)


def link(anchor, title):
    return f'§<link;chera:machinera_changes#{anchor};{title}>'


def topics():
    with (ROOT/'spec/industrial-overrides.tsv').open(encoding='utf8') as stream:
        routes = {r['route'] for r in csv.DictReader(stream, delimiter='\t') if r['route'] != '-'}
    assigned = {route for group, *_ in TOPICS.values() for route in group.split()}
    if routes - assigned:
        raise ValueError('Missing Wikiera route: ' + str(routes - assigned))
    text = {key: [] for key in TOPICS}
    for line in (ROOT/'tools/chemistry/linked_wiki.txt').read_text(encoding='utf8').splitlines():
        if line and not line.startswith('#'):
            key, zh, en = line.split('|')
            text[key].append((zh, en))
    return text


def guide(i, text):
    def t(zh, en):
        return (zh, en)[i]
    title = t('机电纪元的配方变化', 'Machinera recipe changes')
    summary = t('查找停用工艺的替代设备和原料，或按产物查看当前配方。',
                'Find replacement processes or look up the current recipe by product.')
    overview = [
        paragraph(t('安装化工纪元后，基础充电电池仍可在工作台合成。第一台热解炉接上火力发电机，就能制取炼钢用的木炭。各节的配方卡会显示当前世界可用的做法。',
                    'The basic rechargeable battery still uses a crafting table. Power a pyrolysis furnace with a generator to make charcoal for steel. The cards below show recipes available in this world.')),
        paragraph(t('§<link;chera:ambient_reactions#overview;常温反应表>　§<link;chera:heated_reactions#overview;加热反应表>',
                    '§<link;chera:ambient_reactions#overview;Ambient reactions>  §<link;chera:heated_reactions#overview;Heated reactions>')),
        dict(type='bullets', items=[link(key, row[1+i]) for key, row in TOPICS.items()]),
        dict(type='callout', style='tip', title=t('旧工厂停机时', 'Restarting an existing line'),
             text=t('先查看机器提示。原料适用时，机器会按新配方重新开始加工。需要更换设备时，先取回储罐和物品槽里的原料，再调整产线。高炉已消耗的气体不会退回。',
                    'Check the machine message. A compatible batch restarts with the new recipe. If the process moved, retrieve the contents of the tanks and slots before rerouting. Gas already consumed by a blast furnace is spent.'))]
    sections = [dict(id='overview', title=t('按产线查找', 'Production lines'), blocks=overview)]
    for key, (_, zh, en, item) in TOPICS.items():
        blocks = [paragraph(pair[i]) for pair in text[key]]
        blocks.append(recipe(item, t('当前配方', 'Current recipes')))
        sections.append(dict(id=key, title=t(zh, en), blocks=blocks))
    return dict(id='machinera_changes', category='routes', order=5, title=title, summary=summary,
                icon='mhera:chemical_reaction_pool', tags=[title, 'mhera', 'Machinera',
                t('旧工厂', 'Existing factories'), t('配方替换', 'Replacements')],
                item_bindings=[], sections=sections)


class Articles:
    """Edit only affected sections. Preserve the host's item bindings, anchors and other uses."""
    def __init__(self, host, language, index):
        self.host = host
        self.paths = set(host.namelist())
        self.lang = language
        self.index = index
        self.entries = {}

    def t(self, zh, en):
        return (zh, en)[self.index]

    def has(self, name):
        return BOOK + self.lang + '/' + name + '.json' in self.paths

    def page(self, name, topic, summary=None):
        path = BOOK + self.lang + '/' + name
        doc = json.loads(self.host.read(path + '.json'))
        if doc['id'] != name:
            raise ValueError('Unexpected host entry: ' + path)
        if summary:
            doc['summary'] = summary
        self.entries[path] = (doc, topic)
        return {s['id']: s['blocks'] for s in doc['sections']}

    def output(self, write):
        def straighten(obj):
            if isinstance(obj, str):
                return obj.replace('’', "'").replace('‘', "'").replace('“', '"').replace('”', '"')
            if isinstance(obj, list):
                return [straighten(x) for x in obj]
            if isinstance(obj, dict):
                return {k: straighten(v) for k, v in obj.items()}
            return obj

        for path, (doc, topic) in self.entries.items():
            overview = next(s for s in doc['sections'] if s['id'] == 'overview')
            title = TOPICS[topic][1+self.index]
            overview['blocks'].append(paragraph(self.t('化工纪元联动 · ', 'Chemiera · ') + link(topic, title)))
            if self.lang == 'en_us':
                doc = straighten(doc)
            # Never compete with the host for the same resource location. Forge 1.19.2
            # and NeoForge pick different winners in their combined mod resource packs.
            write(path.replace(BOOK, 'assets/chera/era_wiki/linked/mhera/'), doc)


def furnaces(book):
    t = book.t
    steel = t('把一份铁锭、铁粉或还原铁与一份炭粉混合。高炉预热到 50,000 HU 后，通入 4,000 mB 压缩空气或 800 mB 氧气，每炉得到一枚钢锭和一份矿渣。',
              'Combine one iron ingot, iron dust or reduced iron with one charcoal powder. At 50,000 HU, feed the blast furnace 4,000 mB of compressed air or 800 mB of oxygen for one steel ingot and one slag.')
    reduction = t('用氢气处理铁矿石、粗铁或粉碎铁矿石，每炉消耗 200 mB。纯净的粉碎铁矿石只需 150 mB。产物是还原铁和贫化尾渣，还原铁配炭后可再入炉炼钢。',
                  'Hydrogen reduction takes 200 mB for iron ore, raw iron or crushed iron ore, and 150 mB for purified crushed ore. It yields reduced iron and spent tailings. Mix the iron with charcoal powder before smelting it into steel.')
    page = book.page('blast_furnace', 'steel', t('高炉用空气或氧气冶炼含碳炉料，用氢气将铁矿还原成铁。', 'Smelt carbon-bearing charges with air or oxygen, or reduce iron ore with hydrogen.'))
    overview = page['overview']
    overview[0] = paragraph(t('高炉正面的热接口要贴合热源。炉温达到 50,000 HU 后，按每刻 1 mB 的速率消耗气体。', 'Place the front heat port against a heat source. At 50,000 HU the furnace consumes 1 mB of gas per tick.'))
    rows = overview[1]['rows']
    rows[3][1] = t('含碳铁料或含碳铁粉炉料，每炉 4,000 mB，耗时 4,000 刻', 'Carbon-bearing iron or iron powder charge, 4,000 mB over 4,000 ticks')
    rows[4][1] = t('同样的含碳炉料，每炉 800 mB，耗时 800 刻', 'Same carbon-bearing charges, 800 mB over 800 ticks')
    rows[5][1] = reduction
    tips = page['operation'][-1]['items']
    page['operation'][:] = [
        paragraph(steel), recipe('chera:carbon_iron_charge', t('含碳铁料', 'Carbon-bearing iron charge')),
        recipe('mhera:steel_ingot', t('炼钢与钢材回收', 'Steel production and recycling')),
        paragraph(reduction), recipe('chera:reduced_iron', t('氢气还原', 'Hydrogen reduction')),
        dict(type='bullets', items=[tips[2],
             t('气体可用管道、流体单元或桶送入。容器排空后会移到返还槽。高炉不能安装超频升级。', 'Supply gas through pipes, cells or buckets. Empty containers move to the return slot. The furnace does not accept overclockers.'),
             t('安装环保纪元后，含碳炉料还可配水煤气或天然气，粉碎铁矿石也可配炭制成专用炉料。', 'With Ecolera, carbon-bearing charges also work with water gas or natural gas. Crushed iron ore can be mixed with charcoal powder for these gases.')])]
    b = book.page('steel_ingot', 'steel', t('高炉冶炼含碳炉料得到钢锭。钢锭可轧成钢板或用于制造钢质部件。', 'Smelt carbon-bearing charges in a blast furnace for steel ingots, then roll plates or craft steel parts.'))['overview']
    b[0] = paragraph(steel + t('部分合成配方也接受精炼铁。', ' Some recipes also accept refined iron.'))
    b[1]['rows'][0][1] = t('§<link;mhera:blast_furnace#operation;含碳炉料与气体用量>', '§<link;mhera:blast_furnace#operation;Charges and gas consumption>')
    b.append(recipe('mhera:steel_ingot', t('钢锭配方与用途', 'Steel ingot recipes and uses')))
    b.append(recipe('mhera:steel_block', t('钢块合成配方', 'Steel block recipe')))
    b = book.page('iron_plate', 'steel')['overview']
    b[0] = paragraph(t('一份铁矿石或粗铁可粉碎成两份粉碎铁矿石，再经水洗和热能离心回收铁粉与小撮金粉。铁锭可轧成板，也可配炭炼钢。', 'Macerate one iron ore or raw iron into two crushed ores. Washing and centrifuging recover iron dust and tiny piles of gold dust. Roll ingots into plates or add charcoal powder for steel.'))
    b[1]['rows'][4] = [t('高炉炼钢', 'Steelmaking'), t('含碳铁料或含碳铁粉炉料，加压缩空气或氧气', 'Carbon-bearing iron or iron powder charge with compressed air or oxygen'), t('钢锭和矿渣各 1 份', '1 steel ingot and 1 slag')]
    b.append(recipe('mhera:iron_plate', t('铁板配方与用途', 'Iron plate recipes and uses')))
    b.append(recipe('mhera:iron_casing', t('铁质外壳配方与用途', 'Iron casing recipes and uses')))
    b = book.page('air_cell', 'steel', t('通用流体单元经压缩机充气后可为高炉供气。', 'Compress air into a universal fluid cell to supply a blast furnace.'))['overview']
    b[0] = paragraph(t('将空通用流体单元放入压缩机即可得到压缩空气单元。高炉处理一份含碳铁料或含碳铁粉炉料需要 4 枚压缩空气单元，耗时 4,000 刻，空单元会退回。', 'Fill empty universal cells in the compressor. One carbon-bearing iron or iron powder charge needs four compressed air cells and 4,000 ticks in the blast furnace. Empty cells are returned.'))
    next(x for x in b if x['type'] == 'table')['rows'][2][1] = t('供高炉冶炼含碳炉料，或为压缩气体喷气背包充气', 'Steelmaking from carbon-bearing charges or filling a compressed gas jetpack')
    b = book.page('hydrogen', 'steel')['overview']
    last = max(i for i, block in enumerate(b) if block['type'] == 'paragraph')
    b[last] = paragraph(reduction + t('氢气也可与氧气合成蒸馏水或蒸汽，或用作高压火焰喷射器的燃料。', ' Hydrogen also reacts with oxygen to make distilled water or steam and fuels the high-pressure flamethrower.'))
    book.page('oxygen', 'steel')['overview'][1]['rows'][0][1] = t('高炉冶炼含碳炉料每炉用 800 mB 氧气，耗时 800 刻。氧气还能与氢气合成蒸馏水或蒸汽。', 'One carbon-bearing charge uses 800 mB of oxygen over 800 ticks. Oxygen also reacts with hydrogen to make distilled water or steam.')


def pools(book):
    t = book.t
    ambient = book.page('chemical_reaction_pool', 'chemistry')
    heated = book.page('heated_chemical_reaction_pool', 'materials')
    ambient['overview'][1]['rows'][1][1] = t('按所选配方计，详见常温反应表', 'See the ambient reaction list for each batch')
    tips = ambient['upgrades_routing'][0]['items']
    tips[:2] = [
        t('§<link;mhera:fluid_tank_expansion_upgrade#overview;流体罐扩展升级>解锁第三组流体槽。取下前先排空这组储罐。', 'The §<link;mhera:fluid_tank_expansion_upgrade#overview;tank expansion> opens a third pair of tanks. Empty both before removing it.'),
        t('§<link;mhera:item_tray_upgrade#overview;物体托盘升级>将固体输入和输出各扩充到六格。', 'The §<link;mhera:item_tray_upgrade#overview;item tray upgrade> expands both sides to six solid slots.')]
    ambient['recipes'][:] = [
        paragraph(t('§<link;chera:ambient_reactions#overview;常温反应表>列出当前可用的原料与产物。制取高级充电电池时，把未注液电池组放入物品槽，注入 100 mB 硫酸。', 'See §<link;chera:ambient_reactions#overview;ambient reactions> for current batches. Fill a dry assembly with 100 mB of sulfuric acid to make an advanced rechargeable battery.')),
        recipe('mhera:advanced_re_battery', t('电池注液', 'Battery filling')),
        recipe('chera:clean_steel_plate', t('钢板酸洗', 'Pickling steel plates')),
        recipe('chera:gypsum_slurry_bucket', t('石膏悬浊液', 'Gypsum slurry'))]
    heated['recipes'][:] = [
        paragraph(t('§<link;chera:heated_reactions#overview;加热反应表>按热档列出当前配方。反应池会自动切换热档。蚀刻覆铜基板时，记得为废蚀刻液预留出口。', 'See §<link;chera:heated_reactions#overview;heated reactions> for current recipes by heat tier. The pool selects the tier automatically. Reserve an outlet for spent etchant when etching boards.')),
        recipe('chera:etched_board', t('电路板蚀刻', 'Etching boards')),
        recipe('chera:vulcanized_blank', t('硫化胶坯', 'Vulcanized rubber blanks')),
        recipe('chera:paper_pulp_bucket', t('原木制浆', 'Pulping logs'))]
    for page in (ambient, heated):
        page['overview'].insert(1, page['recipes'][0])
        del page['recipes'][0]
    if 'ecosystem_synergies' in ambient:
        for block in ambient['ecosystem_synergies']:
            if block.get('type') == 'table':
                for row in block['rows']:
                    row[:] = [cell.replace('加热池', '加热化学反应池') for cell in row]
            elif block.get('type') == 'paragraph':
                block['text'] = block['text'].replace('加热池', '加热化学反应池')
    b = book.page('item_tray_upgrade', 'materials')['overview']
    b[0] = paragraph(t('在反应池的专属升级槽装入 1 枚物体托盘升级，物品输入和输出就会各从 4 格扩展到 6 格。制作时需要 1 个铁质储物箱、5 块铁板，另加 2 个活塞和 1 块电路板。', 'One item tray upgrade expands the input and output inventories from four to six slots each. Craft it with an iron storage box, five iron plates, two pistons and a circuit.'))
    b[1]['rows'][2] = [t('用途', 'Use'), t('多种固体同时投料或分装多种产物', 'Multiple solid ingredients or products')]
    b = book.page('fluid_tank_expansion_upgrade', 'chemistry')['overview']
    b[0] = paragraph(t('反应池安装 1 枚流体罐扩展升级后，输入罐和输出罐各增加一个，每罐容纳 8,000 mB。取下升级前，先排空第三组储罐。', 'One tank expansion adds one input and one output tank to a reaction pool. Each holds 8,000 mB. Empty the third pair before removing the upgrade.'))


def ores(book):
    t = book.t
    b = book.page('centrifuge', 'ores')['recipes']
    rows = b[0]['rows']
    rows[0] = [t('4 份黏土粉', '4 clay dust'), '250 HU', t('1 份二氧化硅粉', '1 silicon dioxide dust')]
    del rows[3]
    b.append(paragraph(t('下界石英和高炉矿渣的离心配方已停用。提锂请从§<link;chera:spodumene#overview;锂辉石>开始。', 'Nether quartz and blast furnace slag no longer have centrifuge recipes. Start lithium production with §<link;chera:spodumene#overview;spodumene>.')))
    b = book.page('lithium_dust', 'ores', t('锂粉来自锂辉石，硫粉可从铅矿或脱硫滤饼中回收。', 'Spodumene supplies lithium dust. Recover sulfur from lead ore or desulfurization cake.'))['overview']
    b[0] = paragraph(t('锂电池的正极和电芯辅料都要用碳酸锂。制作锂燃料棒时，再将碳酸锂加工成无水锂盐炉料，送入§<link;chera:process_lithium_electrolysis#overview;熔融电解池>制锂粉。', 'Reserve lithium carbonate for cathodes and cell kits. For lithium fuel rods, convert the carbonate into anhydrous lithium salt and §<link;chera:process_lithium_electrolysis#overview;electrolyze it> to obtain lithium dust.'))
    rows = b[1]['rows']
    rows[0][1:] = [t('研磨锂辉石，活化后浸取、过滤，用纯碱沉淀碳酸锂，再制盐电解', 'Mill and activate spodumene. Leach, filter and precipitate lithium carbonate with soda ash, then make and electrolyze the salt.'), t('锂燃料棒', 'Lithium fuel rods')]
    rows[1][1:] = [t('水洗粉碎铅矿石，或洗涤脱硫滤饼后过滤', 'Wash crushed lead ore or wash and filter desulfurization cake'), t('制硫酸、硫化胶坯与湿法火药', 'Sulfuric acid, vulcanized blanks and wet gunpowder')]
    b.append(recipe('mhera:lithium_dust', t('制取锂粉', 'Lithium dust')))
    b.append(recipe('mhera:sulfur_dust', t('硫粉配方与用途', 'Sulfur dust recipes and uses')))
    b = book.page('slag', 'ores', t('高炉炼钢会留下矿渣。回收金属需要分开处理各矿种的母液和尾矿。', "Steelmaking leaves slag. Recover metals separately from each ore's liquor and tailings."))['overview']
    b[0] = paragraph(t('每炼出一枚钢锭，高炉就会产出一份矿渣。安装环保纪元后，可以用培养液和氧气处理矿渣。贫化尾渣可用于沥青混合料和盾构管片。固体加热机产出的灰烬仍可制肥。', 'The blast furnace produces one slag per steel ingot. With Ecolera, treat slag with culture medium and oxygen. Spent tailings go into asphalt mix and tunnel linings. Ash from the solid heat generator still makes fertilizer.'))
    b[1]['rows'][:2] = []
    b = book.page('stone_dust', 'ores', t('石粉和黏土粉用于制取建筑泡沫，二氧化硅粉可用于制造模式存储水晶。', 'Use stone and clay dust for construction foam, and silicon dioxide dust for crystal memory.'))['overview']
    b[0] = paragraph(t('洗矿机处理粉碎矿石时副产石粉。石粉可配制建筑泡沫，也可用来制黏土。', 'Washing crushed ore produces stone dust for construction foam or clay.'))
    for row, value in zip(b[1]['rows'], [
            t('洗选一份粉碎矿石可得一份石粉。', 'Washing one crushed ore yields one stone dust.'),
            t('打粉机每个黏土块产两份黏土粉。', 'Macerate one clay block for two clay dust.'),
            t('热能离心机处理四份黏土粉可得一份二氧化硅粉。', 'Centrifuge four clay dust for one silicon dioxide dust.')]):
        row[1] = value
    b = book.page('iridium', 'ores', t('铱可在遗迹中找到，也可从镍铜矿的含铂族滤饼中回收。', 'Find iridium as loot or recover it from nickel-copper filter cake.'))['overview']
    b[0] = paragraph(t('处理镍铜矿浸出时留下的含铂族滤饼，攒够 32 份残渣可§<link;chera:process_iridium_concentration#overview;精炼含铱炉料>，再熔融电解得到一枚铱碎片。也可从战利品箱中寻找铱。压缩九枚碎片能得到一枚铱矿石。', 'Treat the filter cake left after leaching nickel-copper ore. §<link;chera:process_iridium_concentration#overview;Concentrate 32 residues> and electrolyze the charge for one iridium shard. Iridium also occurs as loot. Compress nine shards into one iridium ore.'))


def equipment(book):
    t = book.t
    b = book.page('advanced_re_battery', 'cells')['overview']
    b[0] = paragraph(t('一份铅粉配 100 mB 氧气制成铅正极预制料。在工作台装好未注液电池组，再送入普通化学反应池，注入 100 mB 硫酸即得高级充电电池。', 'React one lead dust with 100 mB of oxygen for the positive plate precursor. Craft the dry assembly and fill it with 100 mB of sulfuric acid in the standard reaction pool.'))
    b[2:] = [recipe('chera:dry_battery_pack', t('组装未注液电池组', 'Dry assembly')), recipe('mhera:advanced_re_battery', t('注入电解液', 'Filling the battery'))]
    if book.has('lead_acid_battery'):
        book.page('lead_acid_battery', 'cells')['overview'][0] = paragraph(t('把电池隔板放在工作台中央，左右各放一枚高级充电电池，四角放铅板。上方放双层绝缘金质导线，下方放橡胶。成品初始电量为零，建议先用完原电池的电量。', 'Place a separator between two advanced rechargeable batteries, with lead plates in the four corners. Put a double-insulated gold cable above the separator and rubber below it. Use up the batteries first as the finished pack starts empty.'))
    for name, zh, en in [
        ('single_use_battery', '在搅拌溶解仓用 100 mB 氢氧化钾溶液灌注 1 个未注液锰碱电芯组，得到 2 枚锰碱电芯。每枚配红石和绝缘铜质导线可做 5 枚一次性电池。', 'Fill a dry alkaline assembly with 100 mB of potassium hydroxide in the agitated dissolver for two cells. One cell, redstone and an insulated copper cable make five single-use batteries.'),
        ('lithium_iron_phosphate_battery', '每枚电池需要 2 片磷酸铁锂正极和 1 套锂电芯辅料包。碳酸锂分两批加工，一批制正极前驱体，另一批制 4 套辅料包。', 'Each battery needs two lithium iron phosphate cathodes and one cell kit. Reserve one batch of lithium carbonate for the cathode precursor and another for four kits.'),
        ('ternary_lithium_battery', '将三元混合前驱体送入热解炉，通氧烧结成两片镍锰钴正极。组装时，两片正极分别放在磷酸铁锂电池两侧。', 'Fire the mixed precursor with oxygen in the pyrolysis furnace for two nickel manganese cobalt cathodes. Place one on either side of a lithium iron phosphate battery.')]:
        if book.has(name):
            book.page(name, 'cells')['overview'].insert(0, paragraph(t(zh, en)))
    b = book.page('rubber', 'materials', t('橡胶可直接包覆导线，也可先硫化再用白炭黑补强。', 'Use rubber to insulate cables, or vulcanize and reinforce it with precipitated silica.'))['overview']
    b[0] = paragraph(t('黏性树脂来自橡胶树的树脂孔或黏性芦苇。每份树脂烧炼后得到一份橡胶，放入提取机可得到三份。需要强化橡胶时再把橡胶和硫粉送入加热化学反应池。', 'Collect sticky resin from rubber trees or sticky reeds. Smelting gives one rubber per resin and extraction gives three. For reinforced rubber, feed rubber and sulfur dust into a heated reaction pool.'))
    b[1]['rows'][2] = [t('低热硫化', 'Low heat'), t('橡胶 ×4 和硫粉 ×1', '4 rubber and 1 sulfur dust'), t('硫化胶坯 ×4', '4 vulcanized blanks')]
    b = book.page('carbon_plate', 'materials', t('把两份粗制碳纤维织成网，再压成一块碳板。', 'Weave two raw carbon fibres into mesh, then compress it into one plate.'))['overview']
    b[0] = paragraph(t('热解 600 mB 煤焦油得到一份可纺沥青，也可以热解 120 mB 煤沥青得到三份。用金属成型机挤出沥青原丝，再送回热解炉§<link;chera:process_pitch_carbonization#overview;炭化>。碳板可用于高级机械外壳、纳米护甲和碳转子。', 'Pyrolyze 600 mB of coal tar for one spinnable pitch or 120 mB of tar pitch for three. Extrude the pitch in a metal former, then §<link;chera:process_pitch_carbonization#overview;carbonize the fibre>. Use plates for advanced casings, nano armor and carbon rotors.'))
    b[1] = recipe('mhera:carbon_fibre', t('原丝炭化', 'Carbonization'))
    b = book.page('macerator', 'materials')['recipes']
    b[1]['items'][1] = t('煤粉可用于制煤球、湿法火药和合成气。圆石可磨成沙子，沙砾可磨成燧石。金属锭与致密板也能磨回金属粉。', 'Use coal dust for coal balls, wet gunpowder and synthesis gas. Grind cobblestone into sand, gravel into flint or metal ingots and dense plates back into dust.')


def chemistry(book):
    t = book.t
    if book.has('sulfuric_acid'):
        b = book.page('sulfuric_acid', 'chemistry', t('硫酸可用于细磨矿石浸取、电池注液和磷肥生产。', 'Sulfuric acid is used to leach finely ground ore, fill batteries and make fertilizer.'))['overview']
        b[3] = paragraph(t('两份粉碎铜矿石先磨成一份细磨铜矿，再送入搅拌溶解仓，加入 600 mB 硫酸§<link;chera:process_copper_leaching#overview;浸取>。每次清洗未涂蜡的氧化铜建材仍可处理八件，形状与数量不变。', 'Mill two crushed copper ores, then §<link;chera:process_copper_leaching#overview;leach the concentrate> with 600 mB of sulfuric acid. Cleaning unwaxed copper blocks still treats eight at a time and preserves their shape.'))
        b[4] = paragraph(t('未注液电池组每组需要 100 mB 硫酸。电路板蚀刻改用三氯化铁蚀刻液。制取盐酸、白炭黑和水解糖液仍需要硫酸。', 'Each dry battery assembly takes 100 mB of sulfuric acid. Use ferric chloride etchant for circuits. Hydrochloric acid, silica and hydrolysate still use sulfuric acid.'))
        b = book.page('hydrochloric_acid', 'steel')['overview']
        b[1] = paragraph(t('钢锭先轧成板。四块钢板配 100 mB 盐酸，可在普通化学反应池中洗成四块洁净钢板，另产 100 mB 含盐废水。盐酸还能中和碱液或配制锅炉除垢剂。', 'Roll steel into plates first. Pickle four plates with 100 mB of hydrochloric acid in a standard pool to get four clean plates and 100 mB of saline wastewater. The acid also neutralizes alkali and goes into boiler descaler.'))
        b[2] = paragraph(t('制玻璃时，每份硫酸钠粉配 16 份沙子、两份纯碱和一份石灰石。原木制浆用水和氢氧化钠溶液。', 'For glass, mix one sodium sulfate dust with 16 sand, two soda ash and one limestone. Pulp logs with water and sodium hydroxide solution.'))
        b = book.page('sodium_silicate_solution', 'materials')['overview']
        b[0] = paragraph(t('四份二氧化硅粉与 250 mB 氢氧化钠溶液在低热下制得 500 mB 硅酸钠溶液。每 1,000 mB 硅酸钠溶液加 200 mB 硫酸，常温下产出八份白炭黑与 300 mB 硫酸钠母液。', 'React four silicon dioxide dust with 250 mB of sodium hydroxide at low heat for 500 mB of sodium silicate. Combine 1,000 mB of silicate with 200 mB of sulfuric acid at ambient temperature for eight precipitated silica and 300 mB of sodium sulfate liquor.'))
        b[1] = paragraph(t('四份硫化胶坯加一份白炭黑，低热反应得到四份强化橡胶。母液送§<link;chera:process_sulfate_crystallization#overview;蒸发结晶炉>回收硫酸钠粉。', 'Combine four vulcanized blanks and one precipitated silica at low heat for four reinforced rubber. §<link;chera:process_sulfate_crystallization#overview;Crystallize the liquor> for sodium sulfate dust.'))
        gypsum = book.page('gypsum', 'chemistry')['overview']
        gypsum[0] = paragraph(t('制过磷酸钙时会副产石膏悬浊液。也可在普通化学反应池投入一块方解石，注入硫酸和水各 200 mB，得到 300 mB 悬浊液和 200 mB 二氧化碳。每§<link;chera:process_gypsum_filtration#overview;过滤> 150 mB 悬浊液得到一份石膏粉。', 'Superphosphate production leaves gypsum slurry. A standard pool also converts one calcite and 200 mB each of sulfuric acid and water into 300 mB of slurry and 200 mB of carbon dioxide. §<link;chera:process_gypsum_filtration#overview;Filter> each 150 mB of slurry for one gypsum dust.'))
        gypsum.append(recipe('mhera:gypsum_dust', t('石膏粉配方与用途', 'Gypsum dust recipes and uses')))
        gypsum.append(recipe('mhera:gypsum_block', t('石膏块合成配方', 'Gypsum block recipe')))
        gypsum.append(recipe('mhera:gypsum_board', t('纸面石膏板合成配方', 'Gypsum board recipe')))
    b = book.page('construction_foam', 'chemistry')['overview']
    b[2 if b[2]['type'] == 'paragraph' else 0] = paragraph(t('流体/固体装罐机用一份泡沫粉富集 1,000 mB 水，得到等量泡沫。普通化学反应池用石粉、黏土粉和沙子各两份，配 1,000 mB 水生产等量泡沫，另产一份贫化尾渣。', 'Enrich 1,000 mB of water with one foam powder in the canner. A standard pool takes two each of stone dust, clay dust and sand with the same water and produces 1,000 mB of foam and one spent tailings.'))
    b = book.page('iodine_tablet', 'chemistry')['overview']
    if b[2]['type'] != 'paragraph':
        b.insert(2, {})
    b[2] = paragraph(t('普通化学反应池每份海带浸膏消耗 100 mB 硫酸和 100 mB 氯气，得到四份碘。为每批 100 mB 含盐废水留出一个输出罐。', 'In a standard pool, one kelp extract takes 100 mB each of sulfuric acid and chlorine to yield four iodine. Reserve an outlet for 100 mB of saline wastewater.'))
    b = book.page('pahoehoe_lava', 'chemistry', t('绳状熔岩可用于供热，也可与蒸馏水反应制取过热蒸汽和黑曜石。', 'Pahoehoe lava provides heat or reacts with distilled water to make superheated steam and obsidian.'))['overview']
    next(x for x in b if x['type'] == 'table')['rows'][1][1] = t('绳状熔岩和蒸馏水各 400 mB，产出 3,600 mB 过热蒸汽和一块黑曜石。耗时 100 刻，功率 32 FE/t。', '400 mB each of lava and distilled water yield 3,600 mB of superheated steam and one obsidian in 100 ticks at 32 FE/t.')
    b = book.page('heavy_water', 'chemistry')['overview']
    if not book.has('sulfuric_acid'):
        b[0] = paragraph(t('早期版本的机电纪元没有反应堆减速剂面板。请在常温反应表中查找红石与钢质外壳参与的兼容工艺。',
                           'Early hosts lack a moderator panel. Look up the compatibility recipe using redstone and a steel casing in the ambient list.'))
        return
    b[0] = paragraph(t('向运行中的§<link;mhera:nuclear_reactor#overview;核反应堆>供应水作减速剂，收集反应堆排出的重水。加热化学反应池的硫粉富集工艺已停用。', 'Supply water as moderator to a running §<link;mhera:nuclear_reactor#overview;nuclear reactor> and collect the heavy water it produces. Sulfur enrichment in the heated pool is unavailable.'))


def organics(book):
    t = book.t
    b = book.page('fertilizer', 'farm')['overview']
    b[1]['rows'][2][1] = t('一份骨粉配一份草木灰得三份肥料，配一份油粕得两份。作物架养分不高于 100 时可施用，每份补充 100 点养分。', 'Combine one bone meal with one plant ash for three fertilizer or one press cake for two. Apply at 100 nutrients or less to restore 100 points.')
    b.insert(3, recipe('mhera:plant_ball', t('植物球合成配方', 'Plantball recipe')))
    b = book.page('scrap', 'farm', t('废料可制作废料盒，也能为三种 UU 物质生成机提供增幅。', 'Craft scrap boxes or use scrap to amplify any of the three matter generators.'))['overview']
    del b[1]['rows'][2]
    if book.has('ethanol'):
        book.page('ethanol', 'farm')['overview'][0] = paragraph(t('八份糖和 1,000 mB 水在加热化学反应池低热发酵 120 刻，得到 160 mB 乙醇和 120 mB 二氧化碳。两种产物各占一个输出罐。每批耗电 11,520 FE，乙醇可发电 15,360 FE。', 'Ferment eight sugar and 1,000 mB of water at low heat for 120 ticks. Reserve separate tanks for 160 mB of ethanol and 120 mB of carbon dioxide. The batch costs 11,520 FE and the ethanol yields 15,360 FE.'))
        b = book.page('hydrolysate', 'farm')['overview']
        b[1] = paragraph(t('将 500 mB 水解糖液与等量水混合，得到 1,000 mB 生物质。也可在普通化学反应池中发酵 1,000 mB 水解糖液，得到 500 mB 乙醇和 400 mB 二氧化碳。', 'Mix 500 mB of hydrolysate with an equal amount of water for 1,000 mB of biomass. Fermenting 1,000 mB of hydrolysate in a standard pool produces 500 mB of ethanol and 400 mB of carbon dioxide.'))
        b[2] = paragraph(t('安装环保纪元后，可用水解糖液配制培养液。发酵时加入 150 mB 培养液，产量提高到 550 mB 乙醇和 440 mB 二氧化碳。', 'With Ecolera, hydrolysate can make culture medium. Adding 150 mB of medium to fermentation increases the yield to 550 mB of ethanol and 440 mB of carbon dioxide.'))
    b = book.page('coke', 'gas', t('焦炭窑和热解炉都能把煤炭制成焦炭，副产的油料不同。', 'Both coke kilns and pyrolysis furnaces produce coke from coal, with different liquid byproducts.'))['overview']
    b[0] = paragraph(t('焦炭窑每块煤炭可产一枚焦炭和 500 mB 杂酚油，耗时 1,200 刻。§<link;chera:process_coal_pyrolysis#overview;热解炉>每两块煤炭可产两枚焦炭、600 mB 煤焦油和 300 mB 合成气。', 'A coke kiln turns one coal into one coke and 500 mB of creosote in 1,200 ticks. A §<link;chera:process_coal_pyrolysis#overview;pyrolysis furnace> turns two coal into two coke, 600 mB of coal tar and 300 mB of synthesis gas.'))
    b[1]['rows'][0][1] = t('燃烧 3,200 刻，可烧炼 16 件物品。在火力发电机中发电 32,000 FE，在固体加热机中供热 16,000 HU。', 'Burns for 3,200 ticks, enough to smelt 16 items. Produces 32,000 FE in a generator or 16,000 HU in a solid heat generator.')
    b[1]['rows'][1][1] = t('一块煤炭打粉得一份煤粉，一块煤炭块得九份。可制煤球、湿法火药或合成气。', 'Macerate coal for one dust or a coal block for nine. Use the dust for coal balls, wet gunpowder or synthesis gas.')
    b = book.page('creosote', 'gas', t('焦炭窑副产的杂酚油可分馏、发电或供热。', 'Distill creosote from the coke kiln or burn it for electricity or heat.'))['overview']
    b[0] = paragraph(t('焦炭窑每块煤炭副产 500 mB 杂酚油，每个原木副产 250 mB。将 500 mB 杂酚油送入§<link;chera:process_creosote_refining#overview;减压蒸馏器>可分离出苯酚、焦油馏分和煤沥青。', 'The kiln yields 500 mB of creosote per coal or 250 mB per log. §<link;chera:process_creosote_refining#overview;Vacuum distillation> separates phenol, tar oil and pitch.'))
    b[1] = paragraph(t('每桶杂酚油在半流质发电机中能发出 32,000 FE，在流体加热机中可供热 20 HU/t。也可灌入高压火焰喷射器。', 'A bucket yields 32,000 FE in a semifluid generator. A fluid heat generator supplies 20 HU/t. Creosote also fuels the high-pressure flamethrower.'))
    book.page('biogas', 'gas', t('发酵生物质得到的沼气可作燃料，也可以分离出甲烷。', 'Ferment biomass to make biogas for fuel or methane separation.'))['overview'][0] = paragraph(t('发酵机将 20 mB 生物质转化为 400 mB 沼气。每 250 mB 沼气可在§<link;chera:process_biogas_purification#overview;减压蒸馏器>中分离出 180 mB 甲烷和 70 mB 二氧化碳。', 'A fermenter converts 20 mB of biomass to 400 mB of biogas. §<link;chera:process_biogas_purification#overview;Distill> 250 mB of biogas for 180 mB of methane and 70 mB of carbon dioxide.'))
    book.page('biomass', 'gas')['overview'][1] = paragraph(t('发酵机每消耗 20 mB 生物质与 800 HU 可产出 400 mB 沼气，每 25 批副产一份肥料。低热碱浸一个植物球也能得到 600 mB 生物质和两份纤维素。', 'The fermenter uses 20 mB of biomass and 800 HU for 400 mB of biogas, plus one fertilizer every 25 batches. Alkaline extraction of a plant ball at low heat gives 600 mB of biomass and two cellulose.'))
    book.page('hot_water', 'gas')['overview'][0] = paragraph(t('斯特林动能发生机每轮消耗 6 HU 与 1 mB 水，产出 12 KU 与 1 mB 热水。', 'Each cycle of a Stirling kinetic generator uses 6 HU and 1 mB of water to produce 12 KU and 1 mB of hot water.'))
    book.page('steam', 'gas')['overview'][1] = paragraph(t('蒸汽动能发生机装有蒸汽涡轮时，每刻消耗 100 mB 蒸汽，输出 200 KU/t，每十周期副产 1 mB 蒸馏水。冷凝机每 1,000 mB 蒸汽回收 1 mB 蒸馏水。将蒸汽与甲烷送入催化反应池可§<link;chera:process_methane_reforming#overview;制取氢气>。', 'With a turbine, the steam kinetic generator uses 100 mB of steam per tick for 200 KU/t and one mB of distilled water per ten cycles. A condenser recovers 1 mB of distilled water per 1,000 mB of steam. §<link;chera:process_methane_reforming#overview;Reform methane> with steam to produce hydrogen.'))


def electronics(book):
    t=book.t
    page=book.page('advanced_circuit','electronics',t(
        '用待焊板与分立元件焊接高级电路板，也可直接在普通电路板上装配晶体管。',
        'Solder an unfinished board with discrete parts or fit transistors to a basic circuit.'))
    page['overview'][:]=[
        paragraph(t('先在工作台合成§<item;chera:pending_board>。用§<link;chera:electronic_workbench#overview;电子工作台>装上两个电阻、两个电容与四份焊锡丝。锗或硅晶体管投产后，也可直接使用普通电路板批量装配。','Craft an §<item;chera:pending_board>. At the §<link;chera:electronic_workbench#overview;electronics workbench>, add two resistors, two capacitors and four solder wires. Germanium and silicon transistors enable batch assembly from basic circuits.')),
        recipe('chera:pending_board',t('待焊板配方','Unfinished board recipes')),
        recipe('mhera:advanced_circuit',t('装配与用途','Assembly and uses'))]
    for key,part,zh,en in (
        ('mfsu','integrated_board','准备一块集成主控板，配合六枚兰波顿水晶、MFE 与高级机械外壳升级。','Combine a controller with six Lapotron Crystals, an MFE and an advanced machine casing.'),
        ('replicator','replication_module','两块运算模块分别装有逻辑和存储芯片。液态 UU 仍可复制传统电路板，集成主控板与芯片需要自行制造。','Each module has a logic and a memory chip. Liquid UU can replicate traditional circuit boards. Integrated boards and chips require manufacturing.'),
        ('quantum_helmet','signal_chip','两枚信号处理芯片负责头盔感知。','Fit two signal processing chips for helmet sensors.'),
        ('quantum_chestplate','powered_plate','先用电源管理芯片和高级合金板制作两块供电合金板。','Prepare two powered alloy plates with power management chips.'),
        ('quantum_leggings','logic_chip','在两份荧石粉之间安装逻辑芯片。','Mount a logic chip between the glowstone dust.'),
        ('quantum_boots','power_chip','电源管理芯片安装在兰波顿水晶下方。','Fit a power management chip below the Lapotron Crystal.')):
        if book.has(key):
            book.page(key,'electronics')['overview'].append(paragraph(t(zh,en)+' §<item;chera:'+part+'>'))


def host_jar(version):
    """Use the same Machinera build for article bindings and item templates."""
    if 'CHERA_WIKI_HOST' in os.environ:
        return Path(os.environ['CHERA_WIKI_HOST'])
    loader = 'forge' if version in ('1.19.2', '1.20.1') else 'neoforge'
    release = next(line.split('=')[1] for line in (ROOT / 'gradle.properties').read_text().splitlines()
                   if line.startswith('mhera_version='))
    return ROOT / '.mhera-libs' / f'mhera-{loader}-{version}-{release}.jar'


def generate(version, write):
    text = topics()
    with ZipFile(host_jar(version)) as host:
        for i, lang in enumerate(('zh_cn', 'en_us')):
            book = Articles(host, lang, i)
            article = guide(i, text)
            if not book.has('lead_acid_battery'):
                # The early 35-reaction distribution has neither these entries nor a moderator UI.
                for section in article['sections']:
                    if section['id'] == 'chemistry':
                        section['blocks'][-2] = paragraph(book.t(
                            '冷却绳状熔岩只得到过热蒸汽和黑曜石。重水使用含红石与钢质外壳的兼容工艺。',
                            'Cooling pahoehoe lava gives steam and obsidian. The legacy heavy water process uses redstone and a steel casing.'))
                    if section['id'] == 'cells':
                        for block in section['blocks']:
                            if block.get('type') == 'paragraph':
                                block['text'] = block['text'].replace('mhera:lead_acid_battery#overview', 'chera:route_cells#overview')
            write('assets/chera/era_wiki/entries/' + lang + '/machinera_changes', article)
            for section in (furnaces, pools, ores, equipment, chemistry, organics, electronics):
                section(book)
            book.output(write)
