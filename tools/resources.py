"""Emit the five loader/MC resource layouts from the same source tables."""
import csv, json, sys, shutil
from pathlib import Path
from art import COMPONENTS, artwork, machine_faces
from linked_wiki import host_jar
import material_art
import world
import legacy
import industrial
from labels import localize

ROOT=Path(__file__).resolve().parents[1]
def rows(name):
    with (ROOT/'spec'/(name+'.tsv')).open(encoding='utf-8') as f:
        return list(csv.DictReader(f,delimiter='\t',quoting=csv.QUOTE_NONE))

def pump(stroke, active):
    def cuboid(bounds,material,angle=0):
        elem={'from':bounds[:3],'to':bounds[3:],'faces':{side:{'texture':'#'+material} for side in ['north','south','east','west','up','down']}}
        if angle:elem['rotation']={'axis':'x','angle':angle,'origin':[8,11,8]}
        return elem
    angle=[-22.5,0,22.5][stroke]
    shapes=[cuboid([0,0,0,16,4,16],'rail'),cuboid([1,4,9,15,6,15],'iron'),
        cuboid([6.5,4,6,9.5,10,10],'yellow'),cuboid([3,9.5,7,13,12.5,9],'rail'),
        cuboid([6,10,2,10,12,15],'yellow',angle),cuboid([5,8,1,11,13,3],'iron',angle),
        cuboid([7,4,1.25,9,9+2*stroke,2.75],'piston'),cuboid([7,6,12,9,13-2*stroke,14],'piston'),
        cuboid([1,4,2,4,7,7],'yellow'),cuboid([12,4,2,15,7,7],'yellow')]
    tex={key:'chera:block/pump_'+key for key in ['yellow','piston','iron','rail']}
    tex['panel']='chera:block/pump_panel'+('_active' if active else '')
    shapes[0]['faces']['north']={'texture':'#panel','uv':[0,0,16,4]}
    return {'parent':'minecraft:block/block','textures':dict(tex,particle=tex['yellow']),'elements':shapes}

def ore_model(key):
    # Two coincident, culled layers, like the sides of a grass block. Keep all six
    # faces aligned with the adjacent rock, including the ends of upright deepslate.
    ore = key.removeprefix("deepslate_")
    side = "minecraft:block/stone" if key == ore else "minecraft:block/deepslate"
    end = side if key == ore else "minecraft:block/deepslate_top"

    def layer(horizontal, vertical):
        return {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
            face: {"cullface": face, "texture": vertical if face in ("up", "down") else horizontal}
            for face in ("up", "down", "north", "south", "west", "east")}}

    return {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
            "textures": {"particle": side, "side": side, "end": end, "mineral": "chera:block/" + ore},
            "elements": [layer("#side", "#end"), layer("#mineral", "#mineral")]}


def block_loot(key, forge):
    # Let mined stacks combine in the player's inventory. Silk Touch keeps the host rock.
    entry = {"type": "minecraft:item", "name": "chera:" + key}
    if key.startswith("deepslate_"):
        silk = {"enchantment" if forge else "enchantments": "minecraft:silk_touch", "levels": {"min": 1}}
        predicate = ({"enchantments": [silk]} if forge else
                     {"predicates": {"minecraft:enchantments": [silk]}})
        entry["conditions"] = [{"condition": "minecraft:match_tool", "predicate": predicate}]
        entry = {"type": "minecraft:alternatives", "children": [
            entry, {"type": "minecraft:item", "name": "chera:" + key.removeprefix("deepslate_")}]}
    return {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [entry],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]}


def generate(version,out):
    if (out/'.chemiera-output').exists():
        for k in ('data','assets'):
            if (out/k).is_dir():shutil.rmtree(out/k)
    out.mkdir(parents=True,exist_ok=True)
    (out/'.chemiera-output').write_text(version)
    forge=version in ('1.19.2','1.20.1')
    modern=version.startswith('26.')
    def write(name,obj):
        p=out/(name+'.json')
        p.parent.mkdir(exist_ok=True,parents=True)
        p.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
    def asset(name,obj):write('assets/chera/'+name,obj)
    def tag(ns,kind,name,values):
        write('data/'+ns+'/tags/'+kind+('s' if forge else '')+'/'+name,dict(replace=False,values=values))
    entries=rows('entries') + legacy.entries(rows)
    textures = out / 'assets/chera/textures'
    containers = material_art.generate(textures, entries, rows('fluid-art'), host_jar(version))
    for e in list(entries):
        if e['kind']=='catalyst' and e['id'].startswith('advanced_'):
            entries.append(dict(id='spent_'+e['id'],kind='spent',zh='失活的'+e['zh'],en='Spent '+e['en']))
    blocks=[];items=[];ores=[]
    zh,en={},{}
    def name(key,a,b):zh[key]=a;en[key]=b
    def model(k,block=False):
        if k in items:raise ValueError(k)
        items.append(k)
        if block:
            data = {'parent':'chera:block/'+k}
        elif k in containers:
            data = containers[k]
        else:
            data = {'parent':'minecraft:item/generated','textures':{'layer0':'chera:item/'+k}}
        asset('models/item/'+k, data)
        if modern:asset('items/'+k,{'model':{'type':'minecraft:model','model':'chera:item/'+k}})
    for e in entries:
        k,a,b,kind=e['id'],e['zh'],e['en'],e['kind']
        if kind=='fluid':
            for prefix in ['fluid','fluid_type','block']:name(prefix+'.chera.'+k,a,b)
            name('item.chera.'+k+'_bucket',a+'桶',b+' Bucket')
            name('item.chera.'+k+'_cell',a+'单元',b+' Cell')
            model(k+'_cell');model(k+'_bucket')
        elif kind in ('ore','block','machine'):
            name('block.chera.'+k,a,b);name('item.chera.'+k,a,b)
            blocks.append('chera:'+k);model(k,True)
            if kind=='ore':ores.append('chera:'+k)
            path='chera:block/'+k;vs={}
            if k=='pumpjack':
                for active in (False,True):
                    for stroke in range(3):
                        ending=('_running' if active else '')+['_low','','_high'][stroke]
                        asset('models/block/'+k+ending,pump(stroke,active))
                        for i,face in enumerate(('north','east','south','west')):
                            vs[f'facing={face},stroke={stroke},active={str(active).lower()}']={'model':path+ending,'y':90*i}
            elif kind == 'ore' and k.removeprefix('deepslate_') in world.HOSTED:
                asset('models/block/'+k, ore_model(k))
                vs['']={'model':path}
            elif kind=='machine' or k in COMPONENTS:
                for active in ((False,True) if kind=='machine' else (False,)):
                    suffix='_running' if active else ''
                    tex={face:'chera:block/'+name for face,name in machine_faces(k,active).items()}
                    tex['particle']=tex['west']
                    asset('models/block/'+k+suffix,{'parent':'minecraft:block/cube','textures':tex})
                    if kind=='machine':
                        for i,face in enumerate(('north','east','south','west')):
                            vs[f'facing={face},active={str(active).lower()}']={'model':path+suffix,'y':90*i}
                    else:
                        vs['']={'model':path}
            else:
                asset('models/block/'+k,{'parent':'minecraft:block/cube_all','textures':{'all':path}})
                vs['']={'model':path}
            asset('blockstates/'+k,{'variants':vs})
            lt='loot_tables' if forge else 'loot_table'
            write('data/chera/'+lt+'/blocks/'+k, block_loot(k, forge))
        else:
            name('item.chera.'+k,a,b);model(k)
    ns='forge' if forge else 'c'
    tag('minecraft','block','mineable/pickaxe',blocks)
    tag('minecraft','block','needs_stone_tool',[b for b in ores if b not in ['chera:mirabilite','chera:limestone']])
    tag(ns,'item','fertilizers',['chera:compound_fertilizer'])
    species = ['acacia','birch','dark_oak','jungle','mangrove','oak','spruce','rubber']
    if version != '1.19.2':
        species.append('cherry')
    if modern:
        species.append('pale_oak')
    tag('chera','item','pulp_logs',[
        ('mhera:' if wood=='rubber' else 'minecraft:') + prefix + wood + '_' + form
        for wood in species for prefix in ('','stripped_') for form in ('log','wood')
    ])
    legacy.resources(version, tag, write)
    import material_tags
    material_tags.generate(version, entries, tag, name)
    industrial.resources(version, write, zh, en)
    name('gui.chera.unavailable','原工艺不可用，请重新选方','Process unavailable. Select a recipe.')
    for r in rows('crafting'):
        def ingredient(v):
            if v in ('chera:cinnabar', 'chera:realgar'):
                v = '#chera:ores/' + v[6:]
            v = legacy.ingredient(v)
            if modern:return v
            return {'tag':v[1:]} if v.startswith('#') else {'item':v}
        inputs={k:ingredient(v) for k,v in (x.split('=',1) for x in r['ingredients'].split(','))}
        result={'item' if forge else 'id':r['output'],'count':int(r['count'])}
        if r['pattern']=='*':
            recipe={'type':'minecraft:crafting_shapeless','ingredients':list(inputs.values()),'result':result}
        else:
            pats=r['pattern'].split('/')
            if max(map(len,pats))>3 or len(set(map(len,pats)))!=1 or set(''.join(pats)) - {' '}!=set(inputs):raise ValueError(r)
            recipe={'type':'minecraft:crafting_shaped','key':inputs,'pattern':pats,'result':result}
        write('data/chera/'+('recipes/' if forge else 'recipe/')+r['id'],recipe)
    if modern:
        for pattern in ['engineering','quantum_engineering']:
            asset('equipment/'+pattern,{'layers':{layer:[{'texture':'chera:'+pattern}] for layer in ['humanoid','humanoid_leggings']}})
    if forge:
        meta={'description':'Chemiera','pack_format':9 if version=='1.19.2' else 15}
        if version=='1.19.2':meta.update({'forge:resource_pack_format':9,'forge:data_pack_format':10})
        (out/'pack.mcmeta').write_text(json.dumps({'pack':meta}))
    for lang,labels in [('en_us',en),('zh_cn',zh)]:
        for file in sorted((ROOT/'spec').glob('*_'+lang+'.json')):
            labels.update(json.loads(file.read_text(encoding='utf8')))
    localize(zh,en)
    world.generate(version,out,entries,zh,en)
    # Both viewers use the conventional block and item tag translation keys.
    for item in entries:
        k=item['id']
        if item['kind']=='ore' and not k.startswith('deepslate_'):
            ref={'rare_earth_ore':'rare_earth','apatite_ore':'apatite'}.get(k,k)
            path='stones.limestone' if k=='limestone' else 'ores.'+ref
            for category in ('block.','item.',''):
                name('tag.'+category+ns+'.'+path,item['zh'],item['en'])
        if k in ('aluminium_ingot','aluminium_plate','manganese_ingot','gallium_ingot','titanium_ingot','zinc_ingot','nickel_ingot'):
            path,kind=k.split('_')
            for category in ('item.',''):
                name('tag.'+category+ns+'.'+kind+'s.'+path,item['zh'],item['en']+'s')
    for process in rows('processes'):
        key='guide.chera.note.'+process['id']
        zh.setdefault(key,process['note'])
        en.setdefault(key,process['id'].replace('_',' ').capitalize())
    asset('lang/zh_cn',zh);asset('lang/en_us',en)
    artwork(textures, (e for e in entries if e['kind'] != 'fluid' and e['id'] not in material_art.INGOTS))
    for k in items:
        assert (out/f'assets/chera/models/item/{k}.json').exists(),k
        if 'chera:'+k not in blocks:assert (out/f'assets/chera/textures/item/{k}.png').exists(),k

if __name__=='__main__':
    generate(sys.argv[1],Path(sys.argv[2]))
