"""Retained Chemiera IDs and recipe ingredients for earlier Machinera 4.x registries."""

TAGS = {
    'lithium_iron_phosphate_battery': 'lfp_cells',
    'ternary_lithium_battery': 'nmc_cells',
    'lead_acid_battery': 'lead_acid_cells',
    'gypsum_dust': 'gypsum_dusts',
    'sodium_sulfate_dust': 'sodium_sulfate_dusts',
    'reinforced_rubber': 'reinforced_rubber',
    'precipitated_silica': 'precipitated_silica',
    'kelp_extract': 'kelp_extracts',
    'boiler_descaler': 'boiler_descalers',
}


def condition(version, item, present=True):
    """Top-level loader recipe conditions. The item is a qualified registry name."""
    forge = version in ('1.19.2', '1.20.1')
    ns = 'forge' if forge else 'neoforge'
    if version.startswith('26.'):
        check = {'type': 'neoforge:registered', 'value': item}
    else:
        check = {'type': ns + ':item_exists', 'item': item}
    if not present:
        check = {'type': ns + ':not', 'value': check}
    return {'conditions' if forge else 'neoforge:conditions': [check]}


def entries(rows):
    return [dict(r, id='legacy_' + r['id'], zh=r['zh'] + '（兼容）', en=r['en'] + ' (Legacy)')
            for r in rows('legacy')]


def ingredient(name):
    if name.startswith('mhera:') and name[6:] in TAGS:
        return '#chera:' + TAGS[name[6:]]
    return name


def resources(version, tag, write):
    """Permit retained stock as inputs, with a single new battery output per native material."""
    for key, name in TAGS.items():
        tag('chera', 'item', name, ['chera:legacy_' + key, {'id': 'mhera:' + key, 'required': False}])
    forge = version in ('1.19.2', '1.20.1')
    modern = version.startswith('26.')

    if modern:
        write('chera.legacy_ore_tags', {
            'required': True,
            'minVersion': '0.8',
            'package': 'com.chemiera.chera.legacy',
            'plugin': 'com.chemiera.chera.previous.LegacyMixinPlugin',
            'compatibilityLevel': 'JAVA_25',
            'mixins': ['LegacyOreTags'],
            'injectors': {'defaultRequire': 1},
        })

    def encode(item):
        if modern:
            return item
        return {'tag': item[1:]} if item.startswith('#') else {'item': item}

    def assemble(key, pattern, **parts):
        name = 'legacy_' + key
        recipe = {
            'type': 'minecraft:crafting_shaped',
            'pattern': pattern.split('/'),
            'key': {k: encode(v) for k, v in parts.items()},
            'result': {'item' if forge else 'id': 'chera:' + name, 'count': 1},
        }
        recipe.update(condition(version, 'mhera:' + key, False))
        write('data/chera/' + ('recipes/' if forge else 'recipe/') + name, recipe)

    assemble('lead_acid_battery', 'PCP/BSB/PRP',
             P='mhera:lead_plate', C='mhera:double_insulated_gold_cable',
             B='mhera:advanced_re_battery', S='chera:battery_separator', R='mhera:rubber')
    assemble('lithium_iron_phosphate_battery', 'GCG/ILI/PDP',
             G='mhera:carbon_plate', C='mhera:advanced_circuit', I='mhera:iron_plate',
             L='mhera:lapotron_crystal', P='chera:lfp_cathode', D='chera:lithium_cell_kit')
    assemble('ternary_lithium_battery', 'GCG/DLD/PIP',
             G='mhera:carbon_plate', C='mhera:advanced_circuit', D='chera:nmc_cathode',
             L='#chera:lfp_cells', P='mhera:gold_plate', I='mhera:iridium_shard')
