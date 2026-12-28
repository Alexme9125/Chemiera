"""Export editable built-in processes and build standalone world data packs."""
import argparse
import csv
import json
from pathlib import Path
import re
from zipfile import ZipFile, ZIP_DEFLATED

ROOT = Path(__file__).resolve().parents[1]
# Data versions read from the five client JAR version.json entries.
FORMATS = {'1.19.2': 10, '1.20.1': 15, '1.21.1': 48, '26.1.2': [101, 1], '26.2': [107, 1]}


def export(name, folder, disabled):
    key = name[6:] if name.startswith('chera:') else name
    if not re.fullmatch(r'[a-z0-9_]+', key):
        raise ValueError('Expected a built-in process name')
    with (ROOT/'spec/processes.tsv').open(encoding='utf8') as src:
        row = next((r for r in csv.DictReader(src, delimiter='\t',quoting=csv.QUOTE_NONE)
                    if r['id']==key),None)
    if row is None:
        raise ValueError('Unknown built-in process '+key)
    output = folder/'data/chera/chera/processes'/(key+'.json')
    doc = {'machine':row['machine'],'group':row['group']}
    for src, field in [('itemsIn','items_in'),('fluidsIn','fluids_in'),
                       ('itemsOut','items_out'),('fluidsOut','fluids_out')]:
        if row[src]:
            lane = doc[field] = []
            for entry in row[src].split(','):
                item,*numbers=entry.split('@')
                lane.append({'id':item, **dict(zip(('amount','chance','bonus','bonus_chance'),map(int,numbers)))})
    for field in ('catalyst','note','equation'):
        if row[field]:
            doc[field]=row[field]
    for field in ('ticks','fe','heat','pressure'):
        doc['fe_per_tick' if field=='fe' else field]=int(row[field])
    if row['eco']=='1':
        doc['required_mods']=['ecera']
    if disabled:
        doc={'disabled':True}
    output.parent.mkdir(parents=True,exist_ok=True)
    with output.open('x',encoding='utf8') as stream:
        json.dump(doc,stream,indent=2,ensure_ascii=False)
        stream.write('\n')
    return output


def build(folder, dest, version):
    roots = ['chera/'+k for k in ('processes','machines','vehicles','recovery','catalysts')]
    roots.extend(('tags/item', 'tags/fluid', 'tags/block'))
    files=sorted(p for prefix in roots for p in (folder/'data').glob('*/'+prefix+'/**/*.json'))
    if not files:
        raise ValueError('No Chemiera gameplay or tag files under data/<namespace>/')
    metadata={'description':'Chemiera · '+folder.name}
    fmt=FORMATS[version]
    if isinstance(fmt,int):
        metadata['pack_format']=fmt
    else:
        metadata.update(min_format=fmt,max_format=fmt)
    for path in files:
        if not path.resolve().is_relative_to(folder.resolve()) or path.stat().st_size>65536:
            raise ValueError(path)
        json.loads(path.read_text(encoding='utf-8'))
    dest.mkdir(parents=True,exist_ok=True)
    target=dest/(folder.name+'-'+version+'.zip')
    with ZipFile(target,'w',compression=ZIP_DEFLATED) as z:
        z.writestr('pack.mcmeta',json.dumps({'pack':metadata},ensure_ascii=False))
        for path in files:
            name=path.relative_to(folder).as_posix()
            if version in ('1.19.2','1.20.1'):
                name=re.sub(r'^data/([^/]+)/tags/(item|fluid|block)/',r'data/\1/tags/\2s/',name)
            z.write(path,name)
    return target


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('folder',type=Path,help='Pack source directory')
    parser.add_argument('--export',action='append',default=[],metavar='ID',help='Copy a built-in to an editable JSON, never overwrite')
    parser.add_argument('--disable',action='append',default=[],metavar='ID',help='Write a tombstone for a built-in')
    parser.add_argument('--version',choices=FORMATS,help='Default is all five targets')
    parser.add_argument('--out',type=Path,help='Build pack ZIPs here')
    args=parser.parse_args()
    if not (args.out or args.export or args.disable):
        parser.error('choose --export, --disable or --out')
    for name in args.export+args.disable:
        print(export(name,args.folder,name in args.disable))
    if args.out:
        for version in ([args.version] if args.version else FORMATS):
            print(build(args.folder,args.out,version))
