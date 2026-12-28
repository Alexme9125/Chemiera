"""Native crafting changes for Machinera. A world datapack wins over the built-in pack."""
import legacy

# Keys are also consumed by the migration panel in paired Machinera builds.
ROUTES = {
    'rubber': ('先将橡胶与硫粉制成硫化胶坯，再用白炭黑补强。','Vulcanize rubber, then reinforce the blanks with silica.'),
    'building': ('泡沫副产贫化尾渣，可制作沥青混合料或盾构管片。','Use the spent tailings for asphalt or tunnel linings.'),
    'isotope': ('改用机电纪元的专用反应堆面板。','Use the dedicated Machinera reactor panel.'),
    'cooling': ('冷却绳状熔岩不再回收硫粉。','Cooling lava no longer yields sulfur.'),
    'biogas': ('发酵机处理生物质，煤炭改用热解炉。','Ferment biomass or send coal to a pyrolysis furnace.'),
    'tailings': ('金属从对应原矿回收。安装环保纪元后，矿渣可用培养液处理成贫化尾渣。','Recover metals from their ores. With Ecolera, treat slag with culture medium to obtain spent tailings.'),
    'lithium': ('研磨锂辉石，浸取后制成碳酸锂。','Mill and leach spodumene for lithium carbonate.'),
    'pulp': ('纸浆送过滤机，洗净纸纤维送压缩机。','Filter the pulp and compress the washed fibers.'),
    'quartz': ('回收的碱液需要空罐。石英不再出锂。','Reserve a tank for returned alkali. Quartz no longer yields lithium.'),
    'gold': ('慢速研磨两份粉碎金矿，再用水洗选。','Mill two crushed gold ores, then wash the concentrate.'),
    'syngas': ('煤粉送热解炉，杂酚油送减压蒸馏器。','Gasify coal dust and fractionate creosote separately.'),
    'coke': ('热解煤炭制焦炭，脱硫滤饼另行洗涤。','Pyrolyze coal. Wash desulfurization cake separately.'),
    'fiber': ('煤焦油制可纺沥青，挤压原丝后再炭化。','Make spinnable pitch, extrude and carbonize the fiber.'),
    'methane': ('沼气先送减压蒸馏器，再用甲烷重整。','Separate biogas in the vacuum still before reforming methane.'),
    'iridium': ('镍铜矿分离铂族残渣，集中精炼铱。','Concentrate platinum-group residues from nickel-copper ore for iridium.'),
    'ferment': ('发酵需为二氧化碳留出独立出口。','Reserve a second tank for carbon dioxide.'),
    'copper': ('慢速研磨两份粉碎铜矿，再用硫酸浸取。','Mill two crushed copper ores, then leach with sulfuric acid.'),
    'etching': ('覆铜基板与三氯化铁蚀刻液配合使用，废液可回收铜。','Etch copper-clad boards with ferric etchant. Recover copper from spent liquor.'),
    'battery': ('先装配未注液电池组，再到普通化学反应池注液。','Assemble a dry pack and fill it in the standard pool.'),
    'phosphate': ('过磷酸钙用于配肥，石膏浆送过滤机。','Blend superphosphate into fertilizer and filter the gypsum slurry.'),
    'gypsum': ('过滤石膏悬浊液，并回收二氧化碳。','Filter gypsum slurry and collect carbon dioxide.'),
    'crystal': ('硫酸钠母液送蒸发结晶炉。','Crystallize the sodium sulfate liquor.'),
    'steel': ('钢锭先轧成钢板，酸洗只处理钢板。高炉铁料先配炭。','Roll steel before pickling. Mix iron with carbon before smelting.'),
    'reduction': ('氢气还原出铁，配炭后再制钢。','Hydrogen produces reduced iron. Add carbon to make steel.'),
    'glass': ('玻璃配料需加入纯碱和石灰石。','Add soda ash and limestone to the glass batch.'),
    'sugar': ('糠先提取纤维素，再水解成糖液。','Separate cellulose from chaff before hydrolysis.'),
    'char': ('糖送热解炉制炭粉。','Pyrolyze sugar for carbon powder.'),
    'iodine': ('含盐废水送催化反应池碱洗回用。','Treat saline wastewater in a catalytic pool.'),
    'sulfur': ('洗涤粉碎铅矿石或提取下界岩，再压成硫粉。','Wash crushed lead ore or extract netherrack, then compress sulfur dust.'),
}


def resources(version, write, zh, en):
    import linked_wiki
    linked_wiki.generate(version, write)
    forge = version.startswith('1.19') or version.startswith('1.20')
    modern = version.startswith('26.')
    folder = '/recipes/' if forge else '/recipe/'
    ns = 'forge' if forge else 'neoforge'
    for route, (a, b) in ROUTES.items():
        zh['guide.chera.route.' + route] = a
        en['guide.chera.route.' + route] = b

    def part(name):
        return name if modern else ({'tag': name[1:]} if name.startswith('#') else {'item': name})

    def create(path, output, n, pattern='', requires=None, **parts):
        recipe = {'result': {'item' if forge else 'id': output, 'count': n}}
        if pattern:
            assert set(pattern.replace(' ', '').replace('/', '')) == set(parts)
            recipe.update(type='minecraft:crafting_shaped', pattern=pattern.split('/'),
                          key={k: part(v) for k, v in parts.items()})
        else:
            recipe.update(type='minecraft:crafting_shapeless', ingredients=[part(v) for v in parts.values()])
        if requires in ('retired', 'ecera'):
            gate = {'type': ns + ':mod_loaded', 'modid': 'ecera' if requires == 'ecera' else 'chera'}
            if requires == 'retired':
                gate = {'type': ns + ':not', 'value': gate}
            recipe['conditions' if forge else 'neoforge:conditions'] = [gate]
        elif requires:
            recipe.update(legacy.condition(version, requires))
        owner, key = path.split(':')
        write('data/' + owner + folder + key, recipe)

    # Overlay the host IDs only in games with Chemiera. The two orientations remain valid.
    tag = '#forge:' if forge else '#c:'
    glow, lapis = tag + 'dusts/glowstone', tag + 'gems/lapis'
    for suffix, top, side in (('', glow, lapis), ('_vertical', lapis, glow)):
        create('mhera:observed/advanced_circuit' + suffix, 'chera:pending_board', 1, 'ABA/CDC/ABA',
               A=tag+'dusts/redstone', B=top, C=side, D=tag+'circuits/basic')
    create('mhera:uu/advanced_circuit', 'chera:pending_board', 1, U='mhera:uu_matter',
           B=tag+'circuits/basic', G=glow, H=glow)
    shaped = 'mhera:industry/shaped/'
    create(shaped+'mfsu', 'mhera:mfsu', 1, 'ABA/ACA/ADA', A='mhera:lapotron_crystal',
           B='chera:integrated_board', C='mhera:mfe', D='mhera:advanced_machine')
    create(shaped+'replicator', 'mhera:replicator', 1, 'ABA/CCC/DED', A='chera:replication_module',
           B='mhera:reinforced_glass', C='mhera:teleporter', D='mhera:hv_transformer', E='mhera:mfe')
    create('chera:replication_module', 'chera:replication_module', 1, S='mhera:reinforced_stone',
           L='chera:logic_chip', M='chera:memory_chip')
    for armor, layout, extra in (
        ('helmet', 'ABA/CDC/EFE', dict(A='mhera:reinforced_glass',B='mhera:nano_helmet',E='chera:signal_chip',F='mhera:hazmat_helmet')),
        ('chestplate', 'ABA/CDC/CEC', dict(A='chera:powered_plate',B='mhera:nano_chestplate',E='mhera:energy_pack')),
        ('leggings', 'ABA/CDC/ELE', dict(A='mhera:machine',B='mhera:lapotron_crystal',D='mhera:nano_leggings',E=glow,L='chera:logic_chip')),
        ('boots', 'ABA/CDC/ P ', dict(A='mhera:iridium',B='mhera:nano_boots',C='mhera:rubber_boots',P='chera:power_chip'))):
        keys = dict(C='mhera:iridium', D='mhera:lapotron_crystal')
        keys.update(extra)
        create(shaped+'quantum_'+armor, 'mhera:quantum_'+armor, 1, layout, **keys)
    create('chera:powered_plate', 'chera:powered_plate', 1, A=tag+'plates/advanced_alloy', P='chera:power_chip')
    create('mhera:industry/shapeless/fertilizer', 'mhera:fertilizer', 2, O='chera:press_cake', B='minecraft:bone_meal')
    # Use a false load condition on the old ID so the underlying recipe cannot reappear.
    create('mhera:industry/shapeless/fertilizer_2', 'mhera:fertilizer', 1,
           requires='retired', O='chera:press_cake', B='minecraft:bone_meal')
    create('mhera:observed/carbon_fibre', 'mhera:carbon_fibre', 1, requires='retired', A='chera:pitch_fiber')
    create('chera:crushed_charge', 'chera:carbon_crushed_charge', 1, requires='ecera',
           I='mhera:crushed_iron', C='chera:char_dust')
    create('chera:etched_circuits', 'mhera:circuit', 2, 'RBR/I I/RBR',
           B='chera:etched_board', I='mhera:rubber', R='minecraft:redstone')
    for suffix, pattern in [('', 'A/B/C'), ('_2', 'A/C/B')]:
        create('mhera:industry/shaped/single_use_battery' + suffix, 'mhera:single_use_battery', 5,
               pattern, A='mhera:insulated_copper_cable', B='minecraft:redstone', C='chera:manganese_cell')
    create('mhera:industry/shaped/advanced_re_battery', 'chera:dry_battery_pack', 1, 'A A/BCB/BDB',
           A='mhera:insulated_copper_cable',B='mhera:bronze_casing',C='chera:lead_positive_mix',D='mhera:lead_plate')
    create('mhera:lead_acid_battery', 'mhera:lead_acid_battery', 1, 'PCP/BSB/PRP',
           requires='mhera:lead_acid_battery',P='mhera:lead_plate',C='mhera:double_insulated_gold_cable',
           B='mhera:advanced_re_battery',S='chera:battery_separator',R='mhera:rubber')
    create('mhera:lithium_iron_phosphate_battery', 'mhera:lithium_iron_phosphate_battery', 1,
           'GCG/ILI/PDP',requires='mhera:lithium_iron_phosphate_battery',G='mhera:carbon_plate',
           C='mhera:advanced_circuit',I='mhera:iron_plate',L='mhera:lapotron_crystal',P='chera:lfp_cathode',D='chera:lithium_cell_kit')
    create('mhera:ternary_lithium_battery', 'mhera:ternary_lithium_battery', 1,
           'GCG/DLD/PIP',requires='mhera:ternary_lithium_battery',G='mhera:carbon_plate',C='mhera:advanced_circuit',
           D='chera:nmc_cathode',L='#chera:lfp_cells',P='mhera:gold_plate',I='mhera:iridium_shard')
    write('data/chera'+folder+'reduced_iron', dict(type='minecraft:smelting',ingredient=part('chera:reduced_iron'),
          result='minecraft:iron_ingot' if forge else {'id':'minecraft:iron_ingot'},experience=0.0,cookingtime=200))
