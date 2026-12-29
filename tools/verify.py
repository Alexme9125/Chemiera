"""Inspect the five release JARs. Do not copy any artefact until all checks pass."""
import argparse
import csv
from hashlib import sha256
from io import BytesIO
import json
import re
from pathlib import Path
import shutil
from zipfile import ZipFile
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
VERSION = next(x.split("=")[1] for x in (ROOT/"gradle.properties").read_text().splitlines()
               if x.startswith("mod_version="))
TARGETS = {"forge": ("1.19.2", "1.20.1"), "neoforge": ("1.21.1", "26.1.2", "26.2")}
MANIFEST = ROOT / "assets" / "SOURCES.md"
BRAND = ROOT / "assets" / "brand"


def check(ok, message):
    if not ok:
        raise ValueError(message)


def artwork(paths, update=False):
    lines = ["# 化工纪元素材来源", "", "路径以成品 JAR 为准。纹理由本项目的像素绘制程序生成，工程机械的模型和部件动画在 Java 中定义。", "",
             "金属锭、桶口和单元视窗沿用[机电纪元的像素图案](https://github.com/Alexme9125/Machinera/tree/v4.2.0/assets/mhera/textures/items)，由化工纪元重新配色。桶身引用原版空桶，单元外壳引用机电纪元的通用流体单元。", "",
             "矿石模型直接引用游戏资源包的石头、深板岩侧面和顶面纹理。每种矿石的两种基底共用一张原创矿物透明贴图。", "",
             "| resource_path | status | author | license | source | date |",
             "| --- | --- | --- | --- | --- | --- |"]
    from art import COMPONENTS, machine_faces
    from world import HOSTED
    from material_art import INGOTS, SURFACES
    containers = {r['id'] + suffix for r in table('fluid-art') for suffix in ('_bucket', '_cell')}
    sheets = {f'assets/chera/textures/block/{style}_{state}.png'
              for style in SURFACES for state in ('still', 'flow')}
    machines = {r["id"] for r in table("entries") if r["kind"]=="machine"} - {"pumpjack"}
    updated = {tex for key in (machines | COMPONENTS) for state in (False,True)
               for tex in machine_faces(key, state).values()}
    for path in sorted(paths | {p+'.mcmeta' for p in sheets}):
        key = Path(path).stem
        date = "2026-12-28" if "/block/" in path and (key in updated or key.startswith("pump_")) else "2026-12-27"
        tool = "vehicles" if path.endswith("entity/earthworks.png") else "art"
        author = "Chemiera contributors"
        if key in HOSTED:
            date = "2026-12-29"
        if key in containers or key in INGOTS:
            author = "Machinera & Chemiera contributors"
            tool, date = "material_art", "2026-12-29"
        elif path.removesuffix('.mcmeta') in sheets:
            tool, date = "material_art", "2026-12-29"
        lines.append(f"| {path} | new | {author} | CC BY-SA 4.0 | tools/{tool}.py | {date} |")
    lines.extend(["", "## 项目标识", "",
                  "路径以仓库根目录为准。模组列表使用 JAR 根目录下的 `logo.png`。", "",
                  "| resource_path | status | author | license | source | date |",
                  "| --- | --- | --- | --- | --- | --- |"])
    for name, size, source in (
            ("icon.png", (512, 512), "OpenAI image generation"),
            ("logo.png", (128, 128), "Chemiera icon, scaled for the mod list"),
            ("cover.jpg", (1600, 900), "OpenAI image generation")):
        with Image.open(BRAND / name) as image:
            check(image.size == size, "Unexpected brand image dimensions: " + name)
            image.load()
            if name.endswith(".png"):
                check(image.mode == "RGBA" and image.getextrema()[3] == (0, 255), name)
        lines.append(f"| assets/brand/{name} | new | Chemiera contributors | CC BY-SA 4.0 | {source} | 2026-12-28 |")
    manifest_text = "\n".join(lines) + "\n"
    if update:
        MANIFEST.parent.mkdir(exist_ok=True)
        MANIFEST.write_text(manifest_text, encoding="utf8")
    check(MANIFEST.read_text(encoding="utf8") == manifest_text, "Stale asset index. Inspect files then use --assets --update")


def table(key):
    with (ROOT/"spec"/(key+".tsv")).open(encoding="utf8") as f:
        return list(csv.DictReader(f, delimiter="\t", quoting=csv.QUOTE_NONE))


def verify_wiki(files, jar):
    """Check the built resource pack and its links to sections supplied by the two SPIs."""
    root = 'assets/chera/era_wiki/'
    check(files[root+'book.json']['landing_entry'] == 'chera:getting_started', 'Missing landing page')
    for entry in jar.namelist():
        check(not any(key in entry for key in ('GuideScreen', 'GuideMenu', 'process_guide')), entry)
        if entry.endswith(('.json', '.tsv', '.class')):
            check(b'process_guide' not in jar.read(entry), 'Removed handbook reference in '+entry)
    dynamic = {'process_'+r['id'] for r in table('processes')}
    dynamic.update('processes_'+r['group'] for r in table('processes'))
    dynamic.update('by_machine_'+r['machine'] for r in table('processes'))
    dynamic.update(('oil_recovery', 'ambient_reactions', 'heated_reactions'))
    editions = []
    for lang in ('zh_cn','en_us'):
        docs = {ns+':'+obj['id']: obj for ns, prefix in (('chera','entries'),('mhera','linked/mhera'))
                for key,obj in files.items() if key.startswith(f'{root}{prefix}/{lang}/')}
        anchors = {k:tuple(s['id'] for s in v['sections']) for k,v in docs.items()}
        editions.append(anchors)
        for key in ('getting_started','machinera_changes','process_index','machine_operation','field_equipment'):
            check('chera:'+key in docs, key)
        for entry in table('entries'):
            if entry['kind'] == 'machine':
                item = 'chera:'+entry['id']
                check(item in docs[item]['item_bindings'], 'Missing machine binding '+item)
        recipe_cards = {
            block['item']
            for doc in docs.values()
            for section in doc['sections']
            for block in section['blocks']
            if block.get('type') == 'recipe'
        }
        craft_outputs = {row['output'] for row in table('crafting') if row['output'].startswith('chera:')}
        craft_outputs.update(('chera:carbon_crushed_charge', 'chera:dry_battery_pack'))
        for item in sorted(craft_outputs):
            check(item in docs, f'{lang} missing craftable wiki entry {item}')
            check(item in docs[item]['item_bindings'], f'{lang} missing craftable binding {item}')
            check(item in recipe_cards, f'{lang} missing crafting recipe card {item}')
        check(len([k for k in docs if k.startswith('chera:route_')]) == 12, 'Incomplete route list')
        for key in ('steel_ingot','blast_furnace','chemical_reaction_pool','heated_chemical_reaction_pool',
                    'advanced_re_battery','lithium_dust','carbon_plate','fertilizer','centrifuge',
                    'advanced_circuit','mfsu','replicator','quantum_helmet','quantum_chestplate',
                    'quantum_leggings','quantum_boots'):
            check('mhera:'+key in docs, 'Missing Machinera integration '+key)
        for key, doc in docs.items():
            text = json.dumps(doc, ensure_ascii=False)
            if key.startswith('mhera:'):
                check('chera:machinera_changes#' in text, 'Missing cross-link '+key)
            else:
                check(root+'categories/'+doc['category']+'.json' in files, 'Missing category '+key)
            if key == 'mhera:advanced_circuit':
                check('chera:pending_board' in text and 'chera:electronic_workbench' in text
                      and 'machine_recipe' not in text, 'Stale soldering guidance')
            if key == 'mhera:blast_furnace':
                check('machine_recipe' not in text and 'chera:reduced_iron' in text,
                      'Embedded blast furnace examples mask the live recipes')
            for target in re.findall(r'§<link;(chera:[^;>]+);|"target": "(chera:[^"]+)"', text):
                anchor = target[0] or target[1]
                page, _, section = anchor.partition('#')
                sections = anchors.get(page)
                if sections is None and page[6:] in dynamic:
                    sections = ('overview',)
                check(sections and (not section or section in sections), f'{lang} {key} -> {anchor}')
    check(editions[0] == editions[1], 'Wikiera article or section mismatch')
    return sum(k.startswith('chera:') for k in editions[0]), sum(k.startswith('mhera:') for k in editions[0])


def verify_ores(read):
    """Require the exact game rock on each face and one transparent mineral layer per pair."""
    ores = {r["id"] for r in table("entries") if r["kind"] == "ore"}
    pairs = {k.removeprefix("deepslate_") for k in ores if k.startswith("deepslate_")}
    check(len(pairs) == 12 and pairs <= ores, "Missing paired geological blocks")
    root = "assets/chera/"
    for ore in sorted(pairs):
        with Image.open(BytesIO(read(root + "textures/block/" + ore + ".png"))) as layer:
            check(layer.size == (16, 16) and set(layer.getchannel("A").getdata()) == {0, 255},
                  "Opaque host or missing mineral pixels: " + ore)
        feature = json.loads(read("data/chera/worldgen/configured_feature/" + ore + ".json"))
        target = {t["target"]["tag"]: t["state"]["Name"] for t in feature["config"]["targets"]}
        for rock, key in (("stone", ore), ("deepslate", "deepslate_" + ore)):
            check(target["minecraft:" + rock + "_ore_replaceables"] == "chera:" + key, key)
            model = json.loads(read(root + "models/block/" + key + ".json"))
            check(model["render_type"] == "minecraft:cutout", key)
            base, mineral = model["elements"]
            for face in ("down", "up", "north", "south", "east", "west"):
                suffix = "_top" if rock == "deepslate" and face in ("down", "up") else ""
                for part, expected in ((base, "minecraft:block/" + rock + suffix),
                                       (mineral, "chera:block/" + ore)):
                    ref = part["faces"][face]
                    check(ref["cullface"] == face and model["textures"][ref["texture"][1:]] == expected
                          and "tintindex" not in ref, key + " " + face)
        for lang in ("zh_cn", "en_us"):
            doc = json.loads(read(root + "era_wiki/entries/" + lang + "/" + ore + ".json"))
            check("chera:deepslate_" + ore in doc["item_bindings"], "Unbound " + ore)


def verify_machine_art(files, jar):
    base = 'assets/chera/'
    for row in table('entries'):
        if row['kind'] != 'machine':
            continue
        key = row['id']
        variants = files[base+'blockstates/'+key+'.json']['variants']
        models = {v['model'] for v in variants.values()}
        check(len(models) == (6 if key == 'pumpjack' else 2), 'Missing state '+key)
        for model in models:
            faces = files[base+'models/block/'+model.split('/')[-1]+'.json']['textures']
            if key != 'pumpjack':
                check(faces['up'] != faces['down'] and faces['north'] != faces['south'], model)
            for tex in set(faces.values()):
                name = base+'textures/'+tex.removeprefix('chera:')+'.png'
                with Image.open(BytesIO(jar.read(name))) as img:
                    if name.endswith('_active.png') and key != 'pumpjack':
                        check(json.loads(jar.read(name+'.mcmeta'))['animation']['frametime'] > 0, name)
                        check(img.size == (16,128), name)
                        frames = {img.crop((0,y,16,y+16)).tobytes() for y in range(0,128,16)}
                        check(len(frames) > 1, 'Static working texture '+name)
                    else:
                        check(img.size == (16,16), name)


def verify_material_art(read):
    """Check the generated tree and the actual JARs, including hidden compatibility fluids."""
    from legacy import entries
    base = 'assets/chera/'
    rows = table('entries') + entries(table)
    fluids = {r['id'] for r in rows if r['kind'] == 'fluid'}
    art = {r['id']: r for r in table('fluid-art')}
    check(art.keys() == fluids, 'Fluid appearance inventory mismatch')
    for style in {r['texture'] for r in art.values()}:
        for state, width in [('still', 16), ('flow', 32)]:
            path = f'{base}textures/block/{style}_{state}.png'
            meta = json.loads(read(path + '.mcmeta'))['animation']
            check(meta['frametime'] > 0 and 'frames' not in meta, path)
            with Image.open(BytesIO(read(path))) as sheet:
                check(sheet.size == (width, width*32), path)
                frames = {sheet.crop((0, y, width, y+width)).tobytes()
                          for y in range(0, sheet.height, width)}
                check(len(frames) == 32, 'Repeated animation frame in ' + path)

    def icon(item):
        with Image.open(BytesIO(read(base + 'textures/item/' + item + '.png'))) as image:
            check(image.size == (16, 16), item)
            return image.convert('RGBA')

    # Leave all metal and glass outside the fill area to the original base model.
    mouth = {(x, y) for y, left in enumerate((4, 3, 5), 3) for x in range(left, 16-left)}
    window = {(x, y) for x in range(6, 10) for y in range(3, 13)}
    for key, row in art.items():
        for suffix, shell, mask in (('_bucket', 'minecraft:item/bucket', mouth),
                                    ('_cell', 'mhera:items/cell/fluid_cell', window)):
            item = key + suffix
            model = json.loads(read(base + 'models/item/' + item + '.json'))
            check(model['textures'] == {'layer0': shell, 'layer1': 'chera:item/' + item}, item)
            if suffix == '_bucket' and row['texture'] == 'gas':
                check(model['display']['gui']['rotation'] == [0, 0, 180], item)
            else:
                check('display' not in model, item)
            pixels = list(icon(item).getdata())
            check({(i % 16, i // 16) for i, c in enumerate(pixels) if c[3]} == mask, item)
            check(len(set(pixels)) >= 5, 'Unshaded contents: ' + item)

    ingots = {r['id'] for r in rows if r['id'].endswith('_ingot')}
    ingots.update(('manganese_steel', 'vanadium_steel', 'rare_earth_alloy'))
    patterns = set()
    for key in ingots:
        pixels = list(icon(key).getdata())
        ramp = sorted(set(pixels), key=lambda c: sum(c[:3]))
        check(len(ramp) == 8 and ramp[0][3] == 0, 'Expected seven metal tones: ' + key)
        patterns.add(tuple(ramp.index(c) for c in pixels))
    check(len(patterns) == 1, 'Inconsistent ingot shapes or shading')


def validate(loader, v):
    path = ROOT/"src"/loader/v/"build/libs"/f"chera-{loader}-{v}-{VERSION}.jar"
    a = "assets/chera/"
    s = "s" if loader == "forge" else ""
    with ZipFile(path) as jar:
        names = set(jar.namelist())
        check(len(names) == len(jar.namelist()) and jar.testzip() is None, "Bad ZIP entries")
        meta = jar.read("META-INF/" + ("mods.toml" if s else "neoforge.mods.toml")).decode()
        for k in ('modId="chera"', 'modId="mhera"', 'versionRange="[4.0.0,5.0.0)"', f'version="{VERSION}"'):
            check(k in meta, "Invalid metadata "+k)
        for n in names:
            check(not n.startswith(("com/chemiera/qa/", "com/chemiera/clientqa/", "com/chemiera/liveqa/", "data/chera_qa/", "com/machinera/",
                                    "com/ecolera/", "com/wikiera/", "mezz/jei/", "dev/emi/")), n)
            check(not n.endswith((".jar", ".chemiera-output", ".java")), n)
        for n in ("LICENSE", "COPYING", "LICENSE-ASSETS", "NOTICE.md", "com/chemiera/chera/Chemiera.class",
                  "com/chemiera/chera/api/ChemieraApi.class", "com/chemiera/chera/api/ChemieraApi$Registrar.class",
                  "com/chemiera/chera/api/Gameplay.class", "com/chemiera/chera/api/CatalystRule.class",
                  "com/chemiera/chera/api/MachineRule.class", "com/chemiera/chera/api/VehicleRule.class",
                  "com/chemiera/chera/api/RecoveryRule.class", "com/chemiera/chera/MaterialTags.class",
                  "com/chemiera/chera/GameplayData.class",
                  "com/chemiera/chera/ProcessData.class", "com/chemiera/chera/ProcessReload.class",
                  "com/chemiera/chera/sync/ProcessWire.class", "com/chemiera/chera/sync/ProcessSync.class",
                  "com/chemiera/chera/vehicle/RigEntity.class", "com/chemiera/chera/machine/ProcessNode.class",
                  "com/chemiera/chera/compat/JeiCatalog.class","com/chemiera/chera/compat/JeiLive.class",
                  "com/chemiera/chera/compat/EmiLive.class","com/chemiera/chera/compat/ViewerRefresh.class",
                  "com/chemiera/chera/compat/ChemieraJeiPlugin.class","com/chemiera/chera/compat/ChemieraEmiPlugin.class"):
            check(n in names, n)
        for service in ("com.machinera.mhera.api.MachineraExtensionProvider", "com.wikiera.core.api.EraRecipeProvider",
                        "com.wikiera.core.api.EraWikiProvider"):
            providers = jar.read("META-INF/services/"+service).decode().strip().splitlines()
            check(providers, service)
            if service.endswith("EraWikiProvider"):
                check({p.split('.')[-1] for p in providers} == {"ChemieraWiki", "ReactionWiki"}, service)
            for provider in providers:
                check(provider.replace(".", "/")+".class" in names, provider)
        for t in (ROOT/"spec").glob("*.tsv"):
            check(jar.read("chera/"+t.name)==t.read_bytes(), f"Stale table {t}")
        files = {n: json.loads(jar.read(n)) for n in names if n.endswith(".json")}
        icon_key = "iconFile" if v == "26.2" else "logoFile"
        check(f'{icon_key}="logo.png"' in meta, "Missing mod list icon declaration")
        check(jar.read("logo.png") == (BRAND / "logo.png").read_bytes(), "Stale mod list icon")
        images = {n for n in names if n.endswith(".png") and n != "logo.png"}
        artwork(images)
        for n in images:
            with Image.open(BytesIO(jar.read(n))) as img:
                img.verify()
        zh, en = (files[a+"lang/"+k+".json"] for k in ("zh_cn","en_us"))
        check(zh.keys()==en.keys(), "Localization keys differ")
        for key in zh:
            check(zh[key] and en[key] and zh[key].count("%s")==en[key].count("%s"), key)
        for name, data in files.items():
            if name.startswith(a+"models/"):
                parent = data.get("parent","")
                if parent.startswith("chera:"):
                    check(a+"models/"+parent[6:]+".json" in files,name)
                for tex in data.get("textures",{}).values():
                    if tex.startswith("chera:"):
                        check(a+"textures/"+tex[6:]+".png" in images,name+" "+tex)
            if name.startswith(a+"blockstates/"):
                for variant in data["variants"].values():
                    check(a+"models/"+variant["model"][6:]+".json" in files,name)
        models=set()
        for row in table("entries"):
            kind,key=row["kind"],row["id"]
            models.update([key+"_cell",key+"_bucket"] if kind=="fluid" else [key])
            if kind=="catalyst" and key.startswith("advanced_"):
                models.add("spent_"+key)
            if kind in ("block","ore","machine"):
                check(a+"blockstates/"+key+".json" in files,key)
                check("data/chera/loot_table"+s+"/blocks/"+key+".json" in files,key)
            if kind=="ore" and not key.startswith("deepslate_"):
                check("data/chera/worldgen/placed_feature/"+key+".json" in files,key)
        for key in models:
            check(a+"models/item/"+key+".json" in files and "item.chera."+key in zh,key)
            if v.startswith("26."):
                check(a+"items/"+key+".json" in files,key)
        for row in table("crafting"):
            check("data/chera/recipe"+s+"/"+row["id"]+".json" in files,row["id"])
        # Cover the replacements in the host namespace as well as Chemiera's own content.
        overlay = table("industrial-overrides")
        actions = {kind: {r["id"] for r in overlay if r["action"]==kind}
                   for kind in ("expect","replace","retire","add")}
        check(actions["expect"] == actions["replace"], "Unpaired host recipe")
        check(len(actions["retire"])==15 and len(actions["replace"])==19, "Incomplete industrial rules")
        check(not (actions["replace"] & actions["retire"]), "Conflicting host operations")
        for row in overlay:
            if row["route"]!="-":
                check("guide.chera.route."+row["route"] in zh, "Migration hint "+row["route"])
        folder="data/mhera/recipe"+s+"/"
        for key in ("observed/carbon_fibre","industry/shapeless/fertilizer","industry/shapeless/fertilizer_2",
                    "industry/shaped/advanced_re_battery","industry/shaped/single_use_battery",
                    "industry/shaped/single_use_battery_2","lithium_iron_phosphate_battery",
                    "ternary_lithium_battery","lead_acid_battery"):
            check(folder+key+".json" in files, "Missing replacement "+key)
        # Audit both directions. A listed class can be missing, and an unlisted @Mixin
        # can silently ship forever. Check annotations in our own compiled classes only.
        selector = "com.chemiera.chera.previous.LegacyMixinPlugin"
        check(selector.replace(".", "/")+".class" in names, "Missing compatibility selector")
        configs = {"chera.legacy_batches.json"}
        if v.startswith("26."):
            configs.add("chera.legacy_ore_tags.json")
        found = {n for n, obj in files.items()
                 if "/" not in n and isinstance(obj, dict) and "mixins" in obj}
        check(found == configs, f"Unexpected mixin configuration set {found}")
        declarations = []
        metadata = jar.read("META-INF/MANIFEST.MF").decode() if loader == "forge" else meta
        for filename in sorted(configs):
            config = files[filename]
            check(filename in metadata, "Unregistered mixin configuration " + filename)
            check(config.get("plugin") == selector, "Missing condition for " + filename)
            check(config.get("required") is True and config["injectors"]["defaultRequire"] == 1,
                  "Missing injection guard " + filename)
            for side in ("mixins", "client", "server"):
                for name in config.get(side, []):
                    declarations.append((config["package"]+"."+name).replace(".", "/")+".class")
        annotated = {n for n in names if n.startswith("com/chemiera/chera/") and n.endswith(".class")
                     and b"Lorg/spongepowered/asm/mixin/Mixin;" in jar.read(n)}
        check(len(declarations) == len(set(declarations)), "Duplicate mixin declaration")
        check(set(declarations) == annotated,
              f"Mixin classes and declarations disagree: {set(declarations) ^ annotated}")
        for row in table("processes"):
            key="guide.chera.note."+row["id"]
            check(zh.get(key)==row["note"] and en.get(key),key)
        articles, linked = verify_wiki(files, jar)
        verify_ores(jar.read)
        verify_machine_art(files, jar)
        verify_material_art(jar.read)
        adv=sum(n.startswith("data/chera/advancement"+s+"/") for n in files)
        check(adv>=41, "Missing advancements")
        print(path.name,len(models),"items,",len(images),"textures,",len(zh),"translations,",
              articles,"Chemiera articles,",linked,"Machinera articles,",adv,"advancements")
    return path


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    for arg in ("--assets","--update","--dist"):
        parser.add_argument(arg, action="store_true")
    args=parser.parse_args()
    if args.assets:
        roots=[ROOT/"src/neoforge/1.21.1/build/generated/chera", ROOT/"src/common/src/main/resources"]
        paths={file.relative_to(root).as_posix() for root in roots for file in (root/"assets").rglob("*.png")}
        check(len(paths)>300, "Generate 1.21.1 resources first")
        verify_ores(lambda path: (roots[0] / path).read_bytes())
        verify_material_art(lambda path: (roots[0] / path).read_bytes())
        artwork(paths,args.update)
        print("Registered",len(paths),"textures")
        return
    archives=[validate(loader, v) for loader, targets in TARGETS.items() for v in targets]
    if args.dist:
        dest=ROOT/"dist"
        dest.mkdir(exist_ok=True)
        hashes=[]
        for src in archives:
            shutil.copy2(src,dest/src.name)
            data=(dest/src.name).read_bytes()
            check(data==src.read_bytes(),src.name)
            hashes.append(sha256(data).hexdigest()+"  "+src.name)
        (dest/"SHA256SUMS").write_text("\n".join(hashes)+"\n",encoding="utf8")


if __name__=="__main__":
    main()
