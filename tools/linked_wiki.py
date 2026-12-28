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
    summary = t('对照查看化工纪元对机电纪元各条产线的配方替换、停用条目与新制法。',
                'Check every replaced or retired Machinera recipe and its active Chemiera workflow.')
    overview = [
        paragraph(t('安装化工纪元后，机电纪元的基础充电电池与普通电路板工作台配方保持不变，但炼钢、选矿、高级电池和碳板会接入化工流程，电路蚀刻、部分化学反应池工艺以及高级电路板与芯片产线也会随之调整。建造第一台热解炉接上火力发电机，即可先生产草木灰肥料与炼钢所需的木炭。下文各节的配方卡会实时展示当前世界的有效配方。',
                    'With Chemiera installed, crafting basic rechargeable batteries and basic circuits stays unchanged, while steelmaking, ore recovery, higher-tier batteries, carbon plates, circuit etching, several chemical reaction pool recipes and advanced electronics move onto chemical routes. Power a Pyrolysis Furnace from a generator first to produce plant ash fertilizer and charcoal for steel. The recipe cards in each section display the active recipes in your world.')),
        paragraph(t('§<link;chera:ambient_reactions#overview;常温反应表>　§<link;chera:heated_reactions#overview;加热反应表>',
                    '§<link;chera:ambient_reactions#overview;Ambient reactions>  §<link;chera:heated_reactions#overview;Heated reactions>')),
        dict(type='bullets', items=[link(key, row[1+i]) for key, row in TOPICS.items()]),
        dict(type='callout', style='tip', title=t('老存档产线停机处理', 'Updating existing factories'),
             text=t('若在已有存档中加入化工纪元后发现旧机器停机，先查看机器面板的提示信息。原料仍符合新配方时，机器会自动按新配方重新开工；若工艺已迁移到化工设备，请先取回旧机器储罐与物品槽中的残留物料再重新配管。高炉已经消耗的气体不会退回。',
                    'If an existing machine stops after adding Chemiera to a save, check its panel message first. Compatible inputs restart automatically on the new recipe. If a recipe moved to a Chemiera machine, empty the old tanks and slots before rerouting. Gas already consumed by a blast furnace is not refunded.'))]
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
    steel = t('先在慢速研磨机磨出炭粉，按 1 比 1 与铁锭、铁粉或还原铁在工作台混合成含碳炉料。高炉预热到 50,000 HU 后，投入含碳炉料并通入 4,000 mB 压缩空气或 800 mB 氧气，每炉产出 1 枚钢锭和 1 份矿渣。',
              'Mill charcoal into charcoal powder and mix it 1:1 with an iron ingot, iron dust or reduced iron on a crafting table. Once the blast furnace reaches 50,000 HU, load the carbon-bearing charge with 4,000 mB of compressed air or 800 mB of oxygen to produce 1 steel ingot and 1 slag.')
    reduction = t('向预热后的高炉投入铁矿石、粗铁或粉碎铁矿石并通入 200 mB 氢气（纯净粉碎铁矿石仅需 150 mB），每炉产出 1 份还原铁和 1 份贫化尾渣。还原铁本身不是钢锭，在工作台配 1 份炭粉制成含碳铁料后即可重新入炉炼钢。',
                  'Hydrogen reduction in a preheated blast furnace takes 200 mB for iron ore, raw iron or crushed iron ore, and 150 mB for purified crushed iron ore, to produce 1 reduced iron and 1 depleted gangue. Mix reduced iron with 1 charcoal powder into a carbon-bearing iron charge before smelting it into steel.')
    page = book.page('blast_furnace', 'steel', t('高炉用空气或氧气冶炼含碳炉料制钢，用氢气将铁矿还原为还原铁。', 'Smelts carbon-bearing charges with air or oxygen into steel, or reduces iron ore with hydrogen into reduced iron.'))
    overview = page['overview']
    overview[0] = paragraph(t('将高炉正面的热接口紧贴热源进行预热。炉温达到 50,000 HU 后，高炉按每刻 1 mB 的恒定速率消耗气体。', 'Place the blast furnace heat port against a heat source. Once preheated to 50,000 HU, the furnace consumes gas at 1 mB per tick.'))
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
             t('气体可通过管道、流体单元或桶输入，排空后的容器会自动移至返还槽。高炉不能安装超频升级。', 'Supply gas via pipes, fluid cells or buckets; emptied containers move to the return slot. The blast furnace does not accept overclocker upgrades.'),
             t('安装环保纪元后，含碳炉料也可搭配水煤气（1,200 mB）或天然气（300 mB）炼钢，粉碎铁矿石也可配炭粉制成含碳碎铁矿炉料入炉。', 'With Ecolera installed, carbon-bearing charges also work with water gas (1,200 mB) or natural gas (300 mB), and crushed iron ore can be mixed with charcoal powder into a dedicated charge for these gases.')])]
    b = book.page('steel_ingot', 'steel', t('高炉冶炼含碳炉料制得钢锭，可用于轧制钢板或制造钢质部件。', 'Smelted from carbon-bearing charges in a blast furnace, then rolled into steel plates or crafted into steel parts.'))['overview']
    b[0] = paragraph(steel + t('部分合成配方也兼容精炼铁。', ' Some crafting recipes also accept refined iron.'))
    b[1]['rows'][0][1] = t('§<link;mhera:blast_furnace#operation;含碳炉料与气体用量>', '§<link;mhera:blast_furnace#operation;Charges and gas consumption>')
    b.append(recipe('mhera:steel_ingot', t('钢锭配方与用途', 'Steel ingot recipes and uses')))
    b.append(recipe('mhera:steel_block', t('钢块合成配方', 'Steel block recipe')))
    b = book.page('iron_plate', 'steel')['overview']
    b[0] = paragraph(t('每份铁矿石或粗铁可粉碎为 2 份粉碎铁矿石，再经洗矿和热能离心回收铁粉与小撮金粉。铁锭可在金属成型机轧成铁板，也可与炭粉混合送入高炉炼钢。', 'Macerate 1 iron ore or raw iron into 2 crushed iron ores, then wash and centrifuge for iron dust and tiny piles of gold dust. Roll iron ingots into plates in a metal former, or mix them with charcoal powder for blast furnace steelmaking.'))
    b[1]['rows'][4] = [t('高炉炼钢', 'Steelmaking'), t('含碳铁料或含碳铁粉炉料，配压缩空气或氧气', 'Carbon-bearing iron or iron powder charge with compressed air or oxygen'), t('钢锭和矿渣各 1 份', '1 steel ingot and 1 slag')]
    b.append(recipe('mhera:iron_plate', t('铁板配方与用途', 'Iron plate recipes and uses')))
    b.append(recipe('mhera:iron_casing', t('铁质外壳配方与用途', 'Iron casing recipes and uses')))
    b = book.page('air_cell', 'steel', t('空通用流体单元经压缩机充气后，可为高炉供气或送冷藏冷冻机液化制氮氧。', 'Fill empty universal fluid cells in a compressor to supply a blast furnace or liquefy air in a Refrigeration Unit.'))['overview']
    b[0] = paragraph(t('将空通用流体单元放入机电纪元压缩机即可充入压缩空气。高炉冶炼 1 份含碳铁料或含碳铁粉炉料需要 4 枚压缩空气单元，耗时 4,000 刻，排空的通用流体单元会自动退回。', 'Compress empty universal fluid cells in a Machinera compressor to collect compressed air. Smelting 1 carbon-bearing iron or iron powder charge takes 4 compressed air cells over 4,000 ticks and returns the empty cells.'))
    next(x for x in b if x['type'] == 'table')['rows'][2][1] = t('供高炉冶炼含碳炉料、送冷藏冷冻机液化制氮氧，或为压缩气体喷气背包充气', 'Smelts carbon-bearing charges in a blast furnace, feeds a Refrigeration Unit for liquid air, or fills a compressed gas jetpack')
    b = book.page('hydrogen', 'steel')['overview']
    last = max(i for i, block in enumerate(b) if block['type'] == 'paragraph')
    b[last] = paragraph(reduction + t('氢气还可与氧气合成蒸馏水或蒸汽、作为高压火焰喷射器燃料，也用于化工纪元的合成氨、矿液还原和加氢精制。', ' Hydrogen also reacts with oxygen for distilled water or steam, fuels the high-pressure flamethrower and drives ammonia synthesis, metal reduction and hydrotreating in Chemiera.'))
    book.page('oxygen', 'steel')['overview'][1]['rows'][0][1] = t('高炉冶炼含碳炉料每炉消耗 800 mB 氧气，耗时 800 刻。氧气也可与氢气合成蒸馏水或蒸汽，或用于化工纪元的矿石焙烧与氧化工艺。', 'Smelting 1 carbon-bearing charge uses 800 mB of oxygen over 800 ticks. Oxygen also reacts with hydrogen for distilled water or steam and supports roasting and oxidation in Chemiera.')


def pools(book):
    t = book.t
    ambient = book.page('chemical_reaction_pool', 'chemistry')
    heated = book.page('heated_chemical_reaction_pool', 'materials')
    ambient['overview'][1]['rows'][1][1] = t('按具体配方计，详见常温反应表', 'Varies by recipe; see the ambient reactions table')
    tips = ambient['upgrades_routing'][0]['items']
    tips[:2] = [
        t('§<link;mhera:fluid_tank_expansion_upgrade#overview;流体罐扩展升级>解锁第三组输入和输出流体槽（每罐 8,000 mB）。取下升级前先排空第三组储罐。', 'The §<link;mhera:fluid_tank_expansion_upgrade#overview;Fluid Tank Expansion Upgrade> unlocks a third pair of 8,000 mB fluid tanks. Empty both before removing the upgrade.'),
        t('§<link;mhera:item_tray_upgrade#overview;物体托盘升级>将物品输入和输出槽各从 4 格扩充到 6 格。', 'The §<link;mhera:item_tray_upgrade#overview;Item Tray Upgrade> expands both solid input and output inventories from 4 to 6 slots.')]
    ambient['recipes'][:] = [
        paragraph(t('§<link;chera:ambient_reactions#overview;常温反应表>列出了当前世界的全部常温配方。制取高级充电电池时，先在工作台装好未注液电池组，再放入普通化学反应池注入 100 mB 硫酸。', 'See §<link;chera:ambient_reactions#overview;Ambient reactions> for all active ambient batches. To finish an advanced rechargeable battery, load a dry battery assembly and supply 100 mB of sulfuric acid.')),
        recipe('mhera:advanced_re_battery', t('电池注液', 'Battery filling')),
        recipe('chera:clean_steel_plate', t('钢板酸洗', 'Pickling steel plates')),
        recipe('chera:gypsum_slurry_bucket', t('石膏悬浊液', 'Gypsum suspension'))]
    heated['recipes'][:] = [
        paragraph(t('§<link;chera:heated_reactions#overview;加热反应表>按低热、中热、高热三档列出当前配方，机器会自动切换所需热档。中热蚀刻覆铜基板时，务必为每批 400 mB 的废蚀刻液预留输出储罐。', 'See §<link;chera:heated_reactions#overview;Heated reactions> for active low-, medium- and high-heat recipes; the machine switches tiers automatically. When etching copper-clad boards at medium heat, leave an outlet tank open for 400 mB of spent etchant.')),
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
    b[0] = paragraph(t('在普通化学反应池、加热化学反应池或催化反应池的升级槽装入 1 枚物体托盘升级，物品输入和输出就会各从 4 格扩展到 6 格。合成需要 1 个铁质储物箱、5 块铁板、2 个活塞和 1 块电路板。', 'Fitting 1 Item Tray Upgrade in a standard chemical reaction pool, heated chemical reaction pool or Catalytic Reaction Pool expands both item input and output inventories from 4 to 6 slots. Craft it from 1 iron storage box, 5 iron plates, 2 pistons and 1 circuit.'))
    b[1]['rows'][2] = [t('用途', 'Use'), t('多固体投料（如六种原料的复合肥造粒、多矿联合选别）或分别输出多种固体产物', 'Multi-solid feeds (such as 6-input fertilizer granulation or multi-ore sorting) and multi-solid outputs')]
    b = book.page('fluid_tank_expansion_upgrade', 'chemistry')['overview']
    b[0] = paragraph(t('在普通化学反应池、加热化学反应池或催化反应池装入 1 枚流体罐扩展升级后，输入和输出流体罐各增加 1 个（每罐容量 8,000 mB），用于合成氨等需要三个流体输入或输出罐的工艺。取下升级前需先排空第三组储罐。', 'Fitting 1 Fluid Tank Expansion Upgrade adds 1 input tank and 1 output tank (8,000 mB each) to a standard chemical reaction pool, heated chemical reaction pool or Catalytic Reaction Pool, required for processes needing three fluid inputs or outputs such as ammonia synthesis. Empty the third pair of tanks before removing the upgrade.'))


def ores(book):
    t = book.t
    b = book.page('centrifuge', 'ores')['recipes']
    rows = b[0]['rows']
    rows[0] = [t('4 份黏土粉', '4 clay dust'), '250 HU', t('1 份二氧化硅粉', '1 silicon dioxide dust')]
    del rows[3]
    b.append(paragraph(t('安装化工纪元后，下界石英和高炉矿渣的热能离心配方已停用。提取锂盐请开采§<link;chera:spodumene#overview;锂辉石矿>，回收金属请走各矿种的分段浸取与尾矿回收线。', 'With Chemiera installed, centrifuging nether quartz and blast furnace slag is disabled. Start lithium production with §<link;chera:spodumene#overview;spodumene ore>, and recover metals through each ore\'s dedicated leaching and tailings chain.')))
    b = book.page('lithium_dust', 'ores', t('锂粉需从锂辉石矿提取并电解，硫粉可从铅矿水洗或石油脱硫滤饼回收。', 'Lithium dust comes from spodumene refining and electrolysis; sulfur dust comes from lead ore washing or petroleum desulfurization cake.'))['overview']
    b[0] = paragraph(t('磷酸铁锂电池与三元锂电池直接使用碳酸锂。只有制作锂燃料棒需要金属锂粉时，才将碳酸锂在催化反应池氯化、结晶脱水为无水锂盐炉料，再送入§<link;chera:process_lithium_electrolysis#overview;熔融电解池>电解制取锂粉。', 'Use lithium carbonate directly for lithium batteries. Only when you need metallic lithium dust for lithium fuel rods should you chlorinate the carbonate, dry it into anhydrous lithium salt charge and §<link;chera:process_lithium_electrolysis#overview;electrolyze it> in a Molten Salt Electrolyzer.'))
    rows = b[1]['rows']
    rows[0][1:] = [t('锂辉石经磨矿、活化、硫酸浸取和过滤后用纯碱沉淀碳酸锂，再氯化脱水送熔融电解池', 'Mill and activate spodumene, leach with sulfuric acid, filter, precipitate lithium carbonate with soda ash, then chlorinate, dry and electrolyze in molten flux'), t('锂燃料棒', 'Lithium fuel rods')]
    rows[1][1:] = [t('水洗粉碎铅矿石，或水洗并过滤石油脱硫滤饼', 'Wash crushed lead ore, or wash and filter petroleum desulfurization cake'), t('制硫酸、低热硫化胶坯与湿法火药', 'Sulfuric acid, vulcanized rubber blanks and wet gunpowder')]
    b.append(recipe('mhera:lithium_dust', t('制取锂粉', 'Lithium dust')))
    b.append(recipe('mhera:sulfur_dust', t('硫粉配方与用途', 'Sulfur dust recipes and uses')))
    b = book.page('slag', 'ores', t('高炉每炼出一枚钢锭副产一份矿渣，矿渣不再直接离心或酸浸出金属。', 'Blast furnaces output 1 slag per steel ingot; slag no longer yields metals by centrifuging or acid leaching.'))['overview']
    b[0] = paragraph(t('高炉每冶炼 1 枚钢锭会副产 1 份矿渣，矿渣本身不再出金或回收多种金属。安装环保纪元后，可在普通化学反应池用培养液与氧气将矿渣、石粉和沙砾转化为 4 份贫化尾渣，用于配制沥青混合料和盾构管片。固体加热机产出的灰烬仍可继续制肥。', 'Each blast furnace steel ingot leaves 1 slag, which no longer yields gold or base metals. With Ecolera, treat slag, stone dust and gravel with culture medium and oxygen in a standard chemical reaction pool to make 4 depleted gangue for asphalt mix and tunnel lining segments. Ash from solid heat generators still makes fertilizer.'))
    b[1]['rows'][:2] = []
    b = book.page('stone_dust', 'ores', t('石粉和黏土粉可用于配制建筑泡沫，二氧化硅粉用于制高纯硅和模式存储水晶。', 'Stone and clay dust mix into construction foam; silicon dioxide dust supplies high-purity silicon and crystal memory.'))['overview']
    b[0] = paragraph(t('洗矿机洗选粉碎矿石时副产石粉。石粉可与黏土粉、沙子和水在普通化学反应池配制建筑泡沫（副产贫化尾渣），也可用于合成黏土。', 'Washing crushed ore produces stone dust, used with clay dust, sand and water for construction foam (leaving depleted gangue) or to craft clay.'))
    for row, value in zip(b[1]['rows'], [
            t('洗矿机洗选 1 份粉碎矿石副产 1 份石粉。', 'Washing 1 crushed ore yields 1 stone dust.'),
            t('打粉机处理 1 个黏土块产出 2 份黏土粉。', 'Macerating 1 clay block yields 2 clay dust.'),
            t('热能离心机处理 4 份黏土粉产出 1 份二氧化硅粉。', 'Centrifuging 4 clay dust yields 1 silicon dioxide dust.')]):
        row[1] = value
    b = book.page('iridium', 'ores', t('铱可在战利品箱中找到，也可通过镍铜硫化矿滤饼或深钻铂族矿浆稳定精炼。', 'Find iridium as loot, or refine it steadily from nickel-copper filter cake or deep-mined platinum-group pulp.'))['overview']
    b[0] = paragraph(t('除了探索战利品箱外，可水洗镍铜硫化矿的含铂族滤饼收集铂族残渣，攒齐 32 份送催化反应池§<link;chera:process_iridium_concentration#overview;富集为含铱炉料>（或从智能采矿机深钻的铂族混合精矿中直接分选），再配 500 mB 熔盐在熔融电解池电解，稳定获得 1 枚铱碎片并回收 400 mB 熔盐。压缩 9 枚铱碎片可得 1 枚铱矿石。', 'Besides dungeon loot, wash nickel-copper filter cake for platinum-group residue and §<link;chera:process_iridium_concentration#overview;concentrate 32 residues> into 1 iridium-bearing charge (or separate it from deep-mined platinum-group concentrate), then electrolyze it with 500 mB of molten flux in a Molten Salt Electrolyzer for 1 iridium shard and 400 mB of returned flux. Compress 9 shards into 1 iridium ore.'))


def equipment(book):
    t = book.t
    b = book.page('advanced_re_battery', 'cells')['overview']
    b[0] = paragraph(t('先在普通化学反应池将 1 份铅粉与 100 mB 氧气反应制得铅正极预制料，再在工作台与绝缘铜质导线、青铜外壳和铅板装配成未注液电池组，最后送回普通化学反应池注入 100 mB 硫酸即得 1 枚高级充电电池。', 'First react 1 lead dust with 100 mB of oxygen in a standard chemical reaction pool for positive lead plate precursor, assemble a dry battery pack with insulated copper cables, bronze casings and a lead plate, and fill it with 100 mB of sulfuric acid in the standard chemical reaction pool for 1 advanced rechargeable battery.'))
    b[2:] = [recipe('chera:dry_battery_pack', t('组装未注液电池组', 'Dry assembly')), recipe('mhera:advanced_re_battery', t('注入电解液', 'Filling the battery'))]
    if book.has('lead_acid_battery'):
        book.page('lead_acid_battery', 'cells')['overview'][0] = paragraph(t('在工作台中央放 1 张电池隔板，左右各放 1 枚高级充电电池，四角放铅板，上方放双层绝缘金质导线，下方放橡胶。成品初始电量为零，合成前建议先用完原有电池的电量。', 'Place 1 battery separator in the center with 2 advanced rechargeable batteries on the left and right, lead plates in the four corners, a double-insulated gold cable on top and rubber on the bottom. The finished battery starts empty, so drain the input batteries first.'))
    for name, zh, en in [
        ('single_use_battery', '先在工作台装好未注液锰碱电芯组，再送入搅拌溶解仓注入 100 mB 氢氧化钾溶液，每组可得 2 枚锰碱电芯。每枚电芯配红石和绝缘铜质导线可在工作台装配 5 枚一次性电池。', 'Assemble a dry alkaline cell pack on a crafting table and fill it with 100 mB of potassium hydroxide solution in an Agitated Dissolver for 2 alkaline manganese cells. Each cell crafts 5 single-use batteries with redstone and an insulated copper cable.'),
        ('lithium_iron_phosphate_battery', '每块磷酸铁锂电池在工作台需要 2 片烧结好的磷酸铁锂正极和 1 套锂电芯辅料包。将碳酸锂分两路加工：1 份配铁粉和磷酸制 1 份前驱体（烧结得 2 片正极），另 1 份配 4 张隔板和工业溶剂可制 4 套辅料包。', 'Each lithium iron phosphate battery takes 2 sintered lithium iron phosphate cathodes and 1 lithium cell assembly kit. Split lithium carbonate between two lines: 1 carbonate with iron dust and phosphoric acid makes 1 precursor (sintering into 2 cathodes), and 1 carbonate with 4 separators and industrial solvent makes 4 kits.'),
        ('ternary_lithium_battery', '将镍锭、锰锭、钴氧化物原料、碳酸锂和氧气在催化反应池制成三元混合前驱体，送热解炉通氧烧结得 2 片镍锰钴正极。合成时将 2 片正极放在磷酸铁锂电池两侧即可完成升级。', 'Make a mixed precursor from nickel ingots, manganese ingots, cobalt oxide feed, lithium carbonate and oxygen in a Catalytic Reaction Pool, then fire it with oxygen in a Pyrolysis Furnace for 2 nickel manganese cobalt cathodes. Place one cathode on each side of a lithium iron phosphate battery to upgrade it.')]:
        if book.has(name):
            book.page(name, 'cells')['overview'].insert(0, paragraph(t(zh, en)))
    b = book.page('rubber', 'materials', t('普通橡胶可直接包覆导线；制强化橡胶需先低热硫化为硫化胶坯，再加白炭黑补强。', 'Ordinary rubber still insulates cables; reinforced rubber requires low-heat vulcanization into blanks before silica reinforcement.'))['overview']
    b[0] = paragraph(t('黏性树脂采自橡胶树树脂孔或黏性芦苇。每份树脂熔炼得 1 份橡胶，送入提取机可得 3 份。若要制作强化橡胶，先将 4 份橡胶与 1 份硫粉送入加热化学反应池低热档硫化成 4 份硫化胶坯，再与 1 份白炭黑低热补强。', 'Collect sticky resin from rubber trees or sticky reeds. Smelting gives 1 rubber per resin and extraction gives 3. For reinforced rubber, first vulcanize 4 rubber with 1 sulfur dust at low heat in a heated chemical reaction pool into 4 vulcanized blanks, then reinforce them with 1 precipitated silica at low heat.'))
    b[1]['rows'][2] = [t('低热硫化', 'Low heat vulcanization'), t('橡胶 ×4 与硫粉 ×1', '4 rubber and 1 sulfur dust'), t('硫化胶坯 ×4', '4 vulcanized rubber blanks')]
    b = book.page('carbon_plate', 'materials', t('热解煤焦油或煤沥青制可纺沥青、挤压原丝并炭化为粗制碳纤维，织网压制即得碳板。', 'Pyrolyze coal tar or pitch into spinnable pitch, extrude and carbonize fibers, then weave and compress into carbon plates.'))['overview']
    b[0] = paragraph(t('煤粉直接合成粗制碳纤维已停用。请将 600 mB 煤焦油（产 1 份）或 120 mB 煤沥青（产 3 份）送入热解炉制成可纺沥青，经金属成型机挤压模式拉出沥青原丝，再送回热解炉§<link;chera:process_pitch_carbonization#overview;炭化>为粗制碳纤维。2 份粗制碳纤维织网压制得 1 块碳板，用于高级机械外壳、纳米护甲和碳转子。', 'Crafting raw carbon fiber from coal dust is disabled. Heat 600 mB of coal tar (1 unit) or 120 mB of coal tar pitch (3 units) in a Pyrolysis Furnace for spinnable pitch, extrude precursor fiber in a metal former and §<link;chera:process_pitch_carbonization#overview;carbonize it> back in the Pyrolysis Furnace. Weave 2 fibers and compress into 1 carbon plate for advanced casings, nano armor and carbon rotors.'))
    b[1] = recipe('mhera:carbon_fibre', t('沥青原丝炭化', 'Pitch fiber carbonization'))
    b = book.page('macerator', 'materials')['recipes']
    b[1]['items'][1] = t('煤粉可用于制煤球、湿法火药，或在热解炉配蒸汽制合成气。圆石可磨成沙子，沙砾可磨成燧石，金属锭与致密板也可磨回金属粉。', 'Use coal dust for coal balls, wet gunpowder or steam gasification into synthesis gas. Grind cobblestone into sand, gravel into flint, or metal ingots and dense plates back into dust.')


def chemistry(book):
    t = book.t
    if book.has('sulfuric_acid'):
        b = book.page('sulfuric_acid', 'chemistry', t('硫酸用于细磨矿石浸取、锂辉石浸取、电池注液和磷肥生产。', 'Used to leach finely ground ores and spodumene, fill batteries and produce phosphate fertilizers.'))['overview']
        b[3] = paragraph(t('将 1 份粗铜或 2 份普通粉碎铜矿石在慢速研磨机磨成细磨铜矿，送入搅拌溶解仓加 600 mB 硫酸§<link;chera:process_copper_leaching#overview;浸取>，再依次还原浸出液、母液和尾矿。普通化学反应池清洗未涂蜡氧化铜建材仍一次处理 8 块且保留形状。', 'Mill 1 raw copper or 2 ordinary crushed copper ores in a Low-Speed Mill, then §<link;chera:process_copper_leaching#overview;leach the fine ore> with 600 mB of sulfuric acid in an Agitated Dissolver before reducing leachate, mother liquor and tailings. Cleaning unwaxed copper building blocks still treats 8 at a time while keeping their shape.'))
        b[4] = paragraph(t('每个未注液电池组在普通化学反应池需注入 100 mB 硫酸。电路板蚀刻已改为使用三氯化铁蚀刻液；制取盐酸、白炭黑和植物球水解糖液仍消耗硫酸。', 'Each dry battery assembly takes 100 mB of sulfuric acid in a standard chemical reaction pool. Circuit etching now uses ferric chloride etchant, while hydrochloric acid, precipitated silica and plant ball hydrolysis still use sulfuric acid.'))
        b = book.page('hydrochloric_acid', 'steel')['overview']
        b[1] = paragraph(t('钢锭需先在金属成型机轧成钢板。每 4 块钢板配 100 mB 盐酸送入普通化学反应池，可酸洗成 4 块洁净钢板并产出 100 mB 含盐废水。盐酸还用于浸取钙钛矿、稀土矿和锌焙砂，以及中和碱液和配制锅炉除垢剂。', 'Roll steel ingots into plates first. Pickling 4 steel plates with 100 mB of hydrochloric acid in a standard chemical reaction pool yields 4 pickled steel plates and 100 mB of saline wastewater. Hydrochloric acid also leaches perovskite, rare earth ore and zinc calcine, neutralizes alkalis and makes boiler descaler.'))
        b[2] = paragraph(t('加热化学反应池中热档制玻璃时，每份硫酸钠粉需配 16 份沙子、2 份纯碱和 1 份石灰石，副产 400 mB 二氧化碳。原木制浆则消耗水和氢氧化钠溶液。', 'Medium-heat glassmaking takes 1 sodium sulfate dust, 16 sand, 2 soda ash and 1 limestone while releasing 400 mB of carbon dioxide. Log pulping uses water and sodium hydroxide solution.'))
        b = book.page('sodium_silicate_solution', 'materials')['overview']
        b[0] = paragraph(t('4 份二氧化硅粉与 250 mB 氢氧化钠溶液在加热化学反应池低热档产出 500 mB 硅酸钠溶液。每 1,000 mB 硅酸钠溶液加 200 mB 硫酸在普通化学反应池常温反应，可得 8 份白炭黑和 300 mB 硫酸钠母液。', 'React 4 silicon dioxide dust with 250 mB of sodium hydroxide at low heat for 500 mB of sodium silicate solution. Reacting 1,000 mB of silicate with 200 mB of sulfuric acid at ambient temperature produces 8 precipitated silica and 300 mB of sodium sulfate mother liquor.'))
        b[1] = paragraph(t('4 份硫化胶坯配 1 份白炭黑在低热档反应得 4 份强化橡胶。留下的 300 mB 硫酸钠母液送§<link;chera:process_sulfate_crystallization#overview;蒸发结晶炉>即可回收 1 份硫酸钠粉和 200 mB 水。', 'Combine 4 vulcanized blanks with 1 precipitated silica at low heat for 4 reinforced rubber. Send the 300 mB of sodium sulfate mother liquor to an §<link;chera:process_sulfate_crystallization#overview;Evaporative Crystallizer> to recover 1 sodium sulfate dust and 200 mB of water.'))
        gypsum = book.page('gypsum', 'chemistry')['overview']
        gypsum[0] = paragraph(t('硫酸处理骨粉或磷精矿都会副产石膏悬浊液。普通化学反应池也可处理 1 块方解石与各 200 mB 的硫酸和水，产出 300 mB 石膏悬浊液和 200 mB 二氧化碳。每 150 mB 石膏悬浊液经§<link;chera:process_gypsum_filtration#overview;过滤机>可得 1 份石膏粉和 100 mB 水。', 'Treating bone meal or phosphate concentrate with sulfuric acid produces gypsum suspension. A standard chemical reaction pool also reacts 1 calcite with 200 mB each of sulfuric acid and water into 300 mB of suspension and 200 mB of carbon dioxide. §<link;chera:process_gypsum_filtration#overview;Filter> each 150 mB of suspension for 1 gypsum dust and 100 mB of water.'))
        gypsum.append(recipe('mhera:gypsum_dust', t('石膏粉配方与用途', 'Gypsum dust recipes and uses')))
        gypsum.append(recipe('mhera:gypsum_block', t('石膏块合成配方', 'Gypsum block recipe')))
        gypsum.append(recipe('mhera:gypsum_board', t('纸面石膏板合成配方', 'Gypsum board recipe')))
    b = book.page('construction_foam', 'chemistry')['overview']
    b[2 if b[2]['type'] == 'paragraph' else 0] = paragraph(t('流体/固体装罐机用 1 份建筑泡沫粉富集 1,000 mB 水可得等量泡沫。普通化学反应池投入石粉、黏土粉、沙子各 2 份配 1,000 mB 水，产出 1,000 mB 建筑泡沫和 1 份贫化尾渣。', 'A fluid/solid canner enriches 1,000 mB of water with 1 construction foam powder. A standard chemical reaction pool combines 2 each of stone dust, clay dust and sand with 1,000 mB of water to yield 1,000 mB of construction foam and 1 depleted gangue.'))
    b = book.page('iodine_tablet', 'chemistry')['overview']
    if b[2]['type'] != 'paragraph':
        b.insert(2, {})
    b[2] = paragraph(t('普通化学反应池每份海带浸膏消耗 100 mB 硫酸和 100 mB 氯气，产出 4 份碘和 100 mB 含盐废水，开机前需为废水预留流体输出罐。', 'In a standard chemical reaction pool, 1 kelp extract uses 100 mB each of sulfuric acid and chlorine to produce 4 iodine and 100 mB of saline wastewater, so reserve an output tank for the wastewater.'))
    b = book.page('pahoehoe_lava', 'chemistry', t('绳状熔岩可用于供热，也可在普通化学反应池与蒸馏水反应制取过热蒸汽和黑曜石。', 'Provides heat or reacts with distilled water in a standard chemical reaction pool for superheated steam and obsidian.'))['overview']
    next(x for x in b if x['type'] == 'table')['rows'][1][1] = t('绳状熔岩和蒸馏水各 400 mB，产出 3,600 mB 过热蒸汽和 1 块黑曜石（不再副产硫粉）。耗时 100 刻，功率 32 FE/t。', '400 mB each of pahoehoe lava and distilled water produce 3,600 mB of superheated steam and 1 obsidian (no sulfur dust). Takes 100 ticks at 32 FE/t.')
    b = book.page('heavy_water', 'chemistry')['overview']
    if not book.has('sulfuric_acid'):
        b[0] = paragraph(t('早期版本的机电纪元没有反应堆减速剂面板，请在常温反应表中查找使用红石与钢质外壳的兼容工艺。',
                           'Early Machinera builds lack a reactor moderator panel; look up the compatibility recipe using redstone and a steel casing in the ambient reactions table.'))
        return
    b[0] = paragraph(t('加热化学反应池用硫粉富集重水的旧工艺已停用。请向运行中的§<link;mhera:nuclear_reactor#overview;核反应堆>供应水作减速剂，直接收集反应堆排出的重水。', 'Sulfur-based heavy water enrichment in the heated chemical reaction pool is disabled. Supply water as moderator to a running §<link;mhera:nuclear_reactor#overview;nuclear reactor> and collect the heavy water it outputs.'))


def organics(book):
    t = book.t
    b = book.page('fertilizer', 'farm')['overview']
    b[1]['rows'][2][1] = t('废料制肥已停用，改为 1 份骨粉配 1 份草木灰得 3 份肥料，或配 1 份油粕得 2 份肥料；氮肥、磷肥和钾肥各可换 2 份，复合肥可换 4 份。作物架养分不高于 100 时施用，每份补 100 点养分。', 'Scrap crafting is disabled; mix 1 bone meal with 1 plant ash for 3 fertilizer or 1 press cake for 2, convert nitrogen, phosphate or potash fertilizer for 2 each or compound fertilizer for 4. Apply at 100 nutrients or less to add 100 nutrients.')
    b.insert(3, recipe('mhera:plant_ball', t('植物球合成配方', 'Plantball recipe')))
    b = book.page('scrap', 'farm', t('废料用于合成废料盒，也可在三种 UU 物质生成机中作增幅材料，不再参与肥料合成。', 'Crafts scrap boxes or amplifies the three matter generators; no longer crafts fertilizer.'))['overview']
    del b[1]['rows'][2]
    if book.has('ethanol'):
        book.page('ethanol', 'farm')['overview'][0] = paragraph(t('8 份糖和 1,000 mB 水在加热化学反应池低热发酵 120 刻，产出 160 mB 乙醇和 120 mB 二氧化碳，需要两个独立输出罐。每批总耗电 11,520 FE，所得乙醇可发电 15,360 FE。', 'Fermenting 8 sugar and 1,000 mB of water at low heat for 120 ticks yields 160 mB of ethanol and 120 mB of carbon dioxide; this requires two separate output tanks. The batch costs 11,520 FE and the ethanol generates 15,360 FE.'))
        b = book.page('hydrolysate', 'farm')['overview']
        b[1] = paragraph(t('将 500 mB 水解糖液与 500 mB 水混合可得 1,000 mB 生物质；在普通化学反应池直接发酵 1,000 mB 水解糖液可得 500 mB 乙醇和 400 mB 二氧化碳（需预留二氧化碳输出罐）。', 'Mix 500 mB of hydrolysate with 500 mB of water for 1,000 mB of biomass, or ferment 1,000 mB of hydrolysate in a standard chemical reaction pool for 500 mB of ethanol and 400 mB of carbon dioxide (reserve an outlet tank for carbon dioxide).'))
        b[2] = paragraph(t('安装环保纪元后，可用水解糖液配制培养液。发酵 1,000 mB 水解糖液时加入 150 mB 培养液，产出提高到 550 mB 乙醇和 440 mB 二氧化碳。', 'With Ecolera installed, hydrolysate crafts culture medium. Adding 150 mB of culture medium to 1,000 mB of hydrolysate increases fermentation yield to 550 mB of ethanol and 440 mB of carbon dioxide.'))
    b = book.page('coke', 'gas', t('焦炭窑和热解炉都能把煤炭炼成焦炭，各自产出不同的液态副产物。', 'Both coke kilns and Pyrolysis Furnaces turn coal into coke with different liquid byproducts.'))['overview']
    b[0] = paragraph(t('焦炭窑每块煤炭耗时 1,200 刻产出 1 枚焦炭和 500 mB 杂酚油。§<link;chera:process_coal_pyrolysis#overview;热解炉>每 2 块煤炭产出 2 枚焦炭、600 mB 煤焦油和 300 mB 合成气，可直接衔接煤化工产线。', 'A coke kiln converts 1 coal into 1 coke and 500 mB of creosote in 1,200 ticks. A §<link;chera:process_coal_pyrolysis#overview;Pyrolysis Furnace> converts 2 coal into 2 coke, 600 mB of coal tar and 300 mB of synthesis gas for coal chemical chains.'))
    b[1]['rows'][0][1] = t('燃烧 3,200 刻，可烧炼 16 件物品；在火力发电机中发电 32,000 FE，在固体加热机中供热 16,000 HU。', 'Burns for 3,200 ticks (smelts 16 items), generates 32,000 FE in a generator or supplies 16,000 HU in a solid heat generator.')
    b[1]['rows'][1][1] = t('1 块煤炭打粉得 1 份煤粉，1 块煤炭块得 9 份，可用于制煤球、湿法火药或在热解炉配蒸汽制合成气。', 'Macerate 1 coal for 1 dust or a coal block for 9, used for coal balls, wet gunpowder or steam gasification into synthesis gas.')
    b = book.page('creosote', 'gas', t('焦炭窑副产的杂酚油可送减压蒸馏器分馏，也可直接发电或供热。', 'Vacuum-distill creosote from the coke kiln or burn it for power and heat.'))['overview']
    b[0] = paragraph(t('焦炭窑每块煤炭副产 500 mB 杂酚油，每个原木副产 250 mB。加热化学反应池中杂酚油相关旧配方已停用，请将 500 mB 杂酚油送入§<link;chera:process_creosote_refining#overview;减压蒸馏器>分馏出 140 mB 苯酚、180 mB 重焦油和 120 mB 煤沥青。', 'The coke kiln yields 500 mB of creosote per coal or 250 mB per log. Creosote recipes in the heated chemical reaction pool are disabled; send 500 mB to a §<link;chera:process_creosote_refining#overview;Vacuum Still> to recover 140 mB of phenol, 180 mB of heavy tar oil and 120 mB of coal tar pitch.'))
    b[1] = paragraph(t('每 1,000 mB 杂酚油在半流质发电机中可发电 32,000 FE，在流体加热机中供热 20 HU/t，也可充入高压火焰喷射器。', 'Each 1,000 mB yields 32,000 FE in a semifluid generator, supplies 20 HU/t in a fluid heat generator or fuels the high-pressure flamethrower.'))
    book.page('biogas', 'gas', t('发酵生物质得到的沼气可直接作燃料，也可在减压蒸馏器分离出甲烷。', 'Ferment biomass for biogas to burn as fuel or split into methane in a Vacuum Still.'))['overview'][0] = paragraph(t('发酵机将 20 mB 生物质转化为 400 mB 沼气。每 250 mB 沼气送入§<link;chera:process_biogas_purification#overview;减压蒸馏器>可分离出 180 mB 甲烷和 70 mB 二氧化碳，甲烷再经蒸汽重整制取合成气与氢气。', 'A fermenter converts 20 mB of biomass into 400 mB of biogas. §<link;chera:process_biogas_purification#overview;Distill> 250 mB of biogas in a Vacuum Still into 180 mB of methane and 70 mB of carbon dioxide, then reform the methane with steam for synthesis gas and hydrogen.'))
    book.page('biomass', 'gas')['overview'][1] = paragraph(t('发酵机每消耗 20 mB 生物质与 800 HU 产出 400 mB 沼气，每 25 批副产 1 份肥料。加热化学反应池低热碱浸 1 个植物球产出 600 mB 生物质和 2 份纤维素。', 'The fermenter uses 20 mB of biomass and 800 HU for 400 mB of biogas, plus 1 fertilizer every 25 batches. Low-heat alkaline extraction of 1 plant ball yields 600 mB of biomass and 2 cellulose.'))
    book.page('hot_water', 'gas')['overview'][0] = paragraph(t('斯特林动能发生机每轮消耗 6 HU 与 1 mB 水，产出 12 KU 与 1 mB 热水。', 'Each cycle of a Stirling kinetic generator uses 6 HU and 1 mB of water to produce 12 KU and 1 mB of hot water.'))
    book.page('steam', 'gas')['overview'][1] = paragraph(t('蒸汽动能发生机装有蒸汽涡轮时，每刻消耗 100 mB 蒸汽输出 200 KU/t，每 10 周期副产 1 mB 蒸馏水；冷凝机每 1,000 mB 蒸汽回收 1 mB 蒸馏水。蒸汽与甲烷送入催化反应池可§<link;chera:process_methane_reforming#overview;重整制合成气和氢气>。', 'With a steam turbine fitted, the steam kinetic generator consumes 100 mB of steam per tick for 200 KU/t and 1 mB of distilled water every 10 cycles; a condenser recovers 1 mB of distilled water per 1,000 mB of steam. §<link;chera:process_methane_reforming#overview;Reform methane> with steam in a Catalytic Reaction Pool for synthesis gas and hydrogen.'))


def electronics(book):
    t = book.t
    page = book.page('advanced_circuit', 'electronics', t(
        '用待焊高级电路板和分立元件在电子工作台焊接，或用晶体管直接批量装配高级电路板。',
        'Solder an Unfinished Advanced Circuit with discrete components, or batch-assemble from basic circuits and transistors.'))
    page['overview'][:] = [
        paragraph(t('原有两种红石高级电路板摆法和固态 UU 配方会先产出§<item;chera:pending_board>。在通电的§<link;chera:electronic_workbench#overview;电子工作台>装入 1 块待焊高级电路板、2 个碳膜电阻、2 个纸介电容与 4 份焊锡丝，用电烙铁逐项焊好即得高级电路板。锗或硅晶体管投产后，可直接用 1 块普通电路板、1 个晶体管、1 个二极管和 2 份焊锡丝一次装配 2 块高级电路板。',
                    'Both redstone advanced circuit layouts and the solid UU shortcut first craft an §<item;chera:pending_board>. At a powered §<link;chera:electronic_workbench#overview;Electronics Workbench>, load 1 Unfinished Advanced Circuit, 2 carbon resistors, 2 paper capacitors and 4 solder wires and solder it with a Soldering Iron. Once germanium or silicon transistors are available, assemble 2 advanced circuits per batch from 1 basic circuit, 1 transistor, 1 diode and 2 solder wires.')),
        recipe('chera:pending_board', t('待焊高级电路板配方', 'Unfinished Advanced Circuit recipes')),
        recipe('mhera:advanced_circuit', t('装配与用途', 'Assembly and uses'))]
    for key, part, zh, en in (
        ('mfsu', 'integrated_board', '将 MFE 升级为 MFSU 需要先建成洁净室生产电源管理芯片，再焊接 1 块集成主控板，配合 6 枚兰波顿水晶、MFE 与高级机械外壳合成。', 'Upgrading an MFE to an MFSU requires a cleanroom for power management chips to solder 1 Integrated Controller Board, combined with 6 Lapotron Crystals, an MFE and an advanced machine casing.'),
        ('replicator', 'replication_module', '制造复制机需要 2 块各装有 1 枚逻辑芯片和 1 枚存储芯片的复制机运算模块。液态 UU 仍可复制传统电路板，集成主控板与各类芯片需通过产线制造。', 'Building a Replicator takes 2 Replication Modules, each fitted with 1 logic chip and 1 memory chip. Liquid UU can still replicate traditional circuits, while integrated boards and chips must be manufactured.'),
        ('quantum_helmet', 'signal_chip', '合成量子头盔需要接入 2 枚信号处理芯片。', 'Crafting the Quantum Helmet requires 2 signal processing chips.'),
        ('quantum_chestplate', 'powered_plate', '合成量子胸甲前，需先用电源管理芯片与高级合金板制成 2 块供电合金板。', 'Crafting the Quantum Chestplate requires 2 powered alloy plates made with power management chips and advanced alloy plates.'),
        ('quantum_leggings', 'logic_chip', '合成量子护腿需在两份荧石粉之间装入 1 枚逻辑芯片。', 'Crafting the Quantum Leggings requires 1 logic chip mounted between the two glowstone dust.'),
        ('quantum_boots', 'power_chip', '合成量子靴需在兰波顿水晶下方装入 1 枚电源管理芯片。', 'Crafting the Quantum Boots requires 1 power management chip below the Lapotron Crystal.')):
        if book.has(key):
            book.page(key, 'electronics')['overview'].append(paragraph(t(zh, en) + ' §<item;chera:' + part + '>'))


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
                            '冷却绳状熔岩只产出过热蒸汽和黑曜石，不再副产硫粉。重水请使用含红石与钢质外壳的兼容工艺。',
                            'Cooling pahoehoe lava yields only superheated steam and obsidian. Use the compatibility heavy water recipe with redstone and a steel casing.'))
                    if section['id'] == 'cells':
                        for block in section['blocks']:
                            if block.get('type') == 'paragraph':
                                block['text'] = block['text'].replace('mhera:lead_acid_battery#overview', 'chera:route_cells#overview')
            write('assets/chera/era_wiki/entries/' + lang + '/machinera_changes', article)
            for section in (furnaces, pools, ores, equipment, chemistry, organics, electronics):
                section(book)
            book.output(write)
