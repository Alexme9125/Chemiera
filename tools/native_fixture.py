"""Write only the loader-specific QA-only metadata and the stone test pad."""
from pathlib import Path
import gzip
import json
import struct
import sys

version = sys.argv[1]
out = Path(sys.argv[2])
legacy = version in ('1.19.2', '1.20.1')
mod = 'chera_qa'
meta = out / 'META-INF' / ('mods.toml' if legacy else 'neoforge.mods.toml')
meta.parent.mkdir(parents=True, exist_ok=True)
loader = '' if version.startswith('26') else 'modLoader="javafml"\nloaderVersion="[1,)"\n'
dep = 'mandatory=true' if legacy else 'type="required"'
meta.write_text(loader+f'''license="LGPL-3.0-only"

[[mods]]
modId="{mod}"
version="1.0.0"
displayName="Chemiera GameTests"
description="Isolated engineering and chemistry acceptance checks."

[[dependencies.{mod}]]
modId="chera"
{dep}
versionRange="[0,)"
ordering="AFTER"
side="BOTH"
''', encoding='utf-8')


if legacy:
    pack = {"description": "Chemiera GameTests", "pack_format": 15}
    if version == "1.19.2":
        pack.update({"pack_format": 9, "forge:resource_pack_format": 9, "forge:data_pack_format": 10})
    (out / "pack.mcmeta").write_text(json.dumps({"pack": pack}), encoding="utf-8")


def string(value):
    data=value.encode('utf-8')
    return struct.pack('>H', len(data))+data


def integer(value):
    return struct.pack('>i', value)


def tag(kind, name, data):
    return bytes([kind])+string(name)+data


def array(kind, elements):
    return bytes([kind])+integer(len(elements))+b''.join(elements)


def point(name, x, y, z):
    return tag(9, name, array(3, [integer(x),integer(y),integer(z)]))


palette = [tag(8,'Name',string('minecraft:stone'))+bytes([0])]
blocks = [point('pos',x,0,z)+tag(3,'state',integer(0))+bytes([0])
          for x in range(14) for z in range(14)]
pad=tag(10, '', tag(3,'DataVersion',integer(3120))+point('size',14,9,14)+
        tag(9,'palette',array(10,palette))+tag(9,'blocks',array(10,blocks))+
        tag(9,'entities',array(10,[]))+bytes([0]))
asset=out/'data'/mod/('structures' if legacy else 'structure')/'yard.nbt'
asset.parent.mkdir(parents=True,exist_ok=True)
asset.write_bytes(gzip.compress(pad,mtime=0))


if not legacy:
    # NeoForge normally boots a flat test pad. Sample the normal overworld
    # generator in a separate test-only dimension without altering that pad.
    geology = out / 'data' / mod / 'dimension' / 'geology.json'
    geology.parent.mkdir(parents=True, exist_ok=True)
    geology.write_text(json.dumps({
        'type': 'minecraft:overworld',
        'generator': {
            'type': 'minecraft:noise',
            'settings': 'minecraft:overworld',
            'biome_source': {'type': 'minecraft:multi_noise', 'preset': 'minecraft:overworld'}
        }
    }), encoding='utf-8')
    # The GameTest server constructs its level set directly from the flat
    # preset; unlike a normal server it can ignore loose dimension entries.
    # Keep its original spawning pad, with a second dimension for ore QA.
    if out.name == 'nativeQa':
        preset = out / 'data/minecraft/worldgen/world_preset/flat.json'
        preset.parent.mkdir(parents=True, exist_ok=True)
        preset.write_text(json.dumps({'dimensions': {
            'minecraft:overworld': {
                'type': 'minecraft:overworld',
                'generator': {'type': 'minecraft:flat', 'settings': {
                    'biome': 'minecraft:plains', 'features': False, 'lakes': False,
                    'structure_overrides': [],
                    'layers': [{'block': 'minecraft:bedrock', 'height': 1},
                               {'block': 'minecraft:dirt', 'height': 2},
                               {'block': 'minecraft:grass_block', 'height': 1}]
                }}
            },
            'minecraft:the_nether': {
                'type': 'minecraft:the_nether',
                'generator': {'type': 'minecraft:noise', 'settings': 'minecraft:nether',
                              'biome_source': {'type': 'minecraft:multi_noise', 'preset': 'minecraft:nether'}}
            },
            'minecraft:the_end': {
                'type': 'minecraft:the_end',
                'generator': {'type': 'minecraft:noise', 'settings': 'minecraft:end',
                              'biome_source': {'type': 'minecraft:the_end'}}
            },
            'chera_qa:geology': json.loads(geology.read_text(encoding='utf-8'))
        }}), encoding='utf-8')

if out.name == 'nativeQa':
    # These data definitions load through the same resource manager as external server packs.
    recipes = out / 'data' / mod / 'chera' / 'processes'
    recipes.mkdir(parents=True, exist_ok=True)
    def process(path, data):
        target = recipes / (path + '.json')
        target.parent.mkdir(exist_ok=True)
        target.write_text(json.dumps(data), encoding='utf-8')
    process('gravel', {'machine': 'slow_mill', 'items_in': [{'id':'minecraft:cobblestone','amount':1}],
                        'items_out':[{'id':'minecraft:gravel','amount':2}],
                        'ticks': 5, 'fe_per_tick': 10, 'group': 'mineral', 'note':'外部工艺'})
    process('retired', {'disabled':True})
    process('optional', {'required_mods':['absent_chemiera_fixture']})
    process('separation/rock', {'machine':'filter',
        'fluids_in':[{'id':'minecraft:water','amount':200}],
        'items_out':[{'id':'minecraft:clay_ball','amount':1,'bonus':1,'bonus_chance':1250}],
        'ticks': 40, 'fe_per_tick': 24})
