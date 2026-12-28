"""Check every cell of the 3 x 5 x 2 x 2 installation matrix against GameTest reports."""
from itertools import product
from pathlib import Path
import hashlib
import json
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
LOG = ROOT / 'docs/tests'
PROFILES = {'old35': 'verified-35-runs', 'old75': 'legacy-75-runs', 'paired': 'paired-runs'}
TARGETS = ['forge/1.19.2', 'forge/1.20.1', 'neoforge/1.21.1', 'neoforge/26.1.2', 'neoforge/26.2']


def require(value, message):
    if not value:
        raise ValueError(message)


def read(name):
    return json.loads((LOG / (name + '.json')).read_text(encoding='utf8'))


def inspect(machinera=None):
    entries = {}
    cases = read('host-controls')
    for r in cases['native_cases']:
        key = r['profile'], r["loader"] + '/' + r['minecraft'], r['ecolera'], False
        require(key not in entries and r['status']=='passed' and 'chera=false' in r['marker'], key)
        entries[key] = r['chemical_pool']
    for profile, name in PROFILES.items():
        report = read(name)
        require(report['ok'] and not report.get('errors'), name)
        for r in report['runs']:
            key = profile, r['target'], r['ecolera'], True
            checks = r['checks']
            require(key not in entries and not r['errors'] and 'PASS' in r['worldgen'], key)
            require({'linkage','legacy_stock','recovery','survival_power','survival_batch',
                     'integration','machine_ports','assembly','earthworks','earthworks_range','copper',
                     'first_fertilizer','oilfield','catalysis','worldgen',
                     'migration' if profile == 'paired' else 'legacy_migration'} <= checks.keys(),key)
            require('acid=733 cell=381 gypsum=7 LFP=8192 FE reloads=2' in checks['legacy_stock'], key)
            link = re.match(r'host=(\d+) active=(\d+) wood=(\d+) blast=(\d+)', checks['linkage'])
            require(link, key)
            host, active, wood, blast = map(int, link.groups())
            require(host == (35 if profile == 'old35' else 75), key)
            require(wood == (1 if host == 35 else [32,36,36,40,40][TARGETS.index(r['target'])]), key)
            require(blast == (14 if r['ecolera'] else 8), key)
            for ore in ('spodumene','sphalerite','nickel_copper_sulfide'):
                require(re.search(r'\b'+ore+'=[1-9]',r['worldgen']['SAMPLE']),key)
            entries[key] = active
    require(entries.keys() == set(product(PROFILES, TARGETS, (False,True), (False,True))), entries.keys())
    if machinera:
        for target in TARGETS:
            ref=cases['archives_and_expected_recipe_manifests']['paired'][target.split('/')[1]]['host']
            jar=Path(machinera)/'src'/target/'build/libs'/ref['filename']
            require(hashlib.sha256(jar.read_bytes()).hexdigest()==ref['sha256'],jar)
    lines=['# 联动测试矩阵','',
           '共 60 个独立服务端组合。每格按不装环保纪元、装环保纪元的顺序列出实际可用的反应池配方数量。人数、区块状态和第三方数据包不计为额外组合。','',
           '| 机电样本 | 游戏目标 | 无化工纪元 | 有化工纪元 |','| --- | --- | --- | --- |']
    for profile, target in product(PROFILES,TARGETS):
        pair = [' / '.join(str(entries[profile,target,eco,addon]) for eco in (False,True)) for addon in (False,True)]
        lines.append('| '+' | '.join([{'old35':'旧 35 条','old75':'旧 75 条','paired':'配套版'}[profile],target,*pair])+' |')
    lines+=['','35 条旧版的制浆使用一个限定木材种类的标签，避开旧菜单的条目上限。75 条机电按各版本分别展开木材。','',
            '[无化工对照](host-controls.md) · [35 条机电](verified-35-runs.json) · [75 条机电](legacy-75-runs.json) · [配套版](paired-runs.json)']
    (LOG/'linkage-matrix.md').write_text('\n'.join(lines)+'\n',encoding='utf8')
    print(f'{len(entries)}/60 server cases verified')


if __name__=='__main__':
    inspect(sys.argv[1] if len(sys.argv)>1 else None)
