"""Audit the client and server logs from live_pair.py and build an offline screenshot report."""
import argparse
from collections import defaultdict
import hashlib
import json
from pathlib import Path
import re
import shutil
from PIL import Image

TARGETS = ('1.19.2','1.20.1','1.21.1','26.1.2','26.2')
MODES = ('jei', 'emi', 'both')
ACTIONS = ('login remove open mill install mill reload mill remove mill close wiki book install book reload '
           'book remove book install assay remove removed close_wiki viewer visible install visible reload visible '
           'remove visible override visible withdraw visible dismiss install open_assay view_assay remove '
           'no_assay dismiss install disconnect local').split()
CAPTURES = (3,5,7,9,12,14,16,18,20,22,25,27,29,31,33,35,39,41)
COMMANDS = {'open', 'close', 'remove', 'install', 'reload', 'override', 'withdraw'}
CLIENT = re.compile(r'CHERA-LIVE OK (\d+) (\w+) enabled=(\w+) screen=(\w+) charcoal=(\d+) stone=(\w+) assay=(\w+) rows=(\d+)')
SERVER = re.compile(r'Server fixture ([\w-]+) OK (\w+) packs=(\w+) menu=(\w+) rows=(\d+) charcoal=(\d+) stone=(\w+) tags=(\d+)')
SOURCE = Path(__file__).resolve().parent


def require(condition, problem):
    if not condition:
        raise ValueError(problem)


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def check_log(path):
    text = path.read_text(encoding='utf-8', errors='replace')
    require('BUILD SUCCESSFUL' in text, f'{path} unfinished')
    for failure in ('CHERA-LIVE FAIL', 'Exception loading plugin provided by mhera',
                    'Exception loading plugin provided by chera', 'Disabling failed recipe viewer',
                    'Rejected invalid process catalog', 'EMI has not published the new process catalog',
                    'ZipFile invalid LOC header', 'BUILD FAILED'):
        require(failure not in text, f'{path} contains {failure}')
    return text


def audit(root, version, mode, destination):
    log = root / (mode + '.log')
    client = check_log(log)
    actions=list(ACTIONS)
    if 'CHERA-LIVE STEP 46 reconnect' in client:
        actions.extend('reconnect login viewer visible dismiss disconnect local'.split())
    require(f'CHERA-LIVE PASS client {version} {mode} steps={len(actions)}' in client, f'{log} missing pass')
    before, marker, tail = client.partition('CHERA-LIVE STEP 44 disconnect')
    disconnect, _, reconnect = tail.partition('CHERA-LIVE STEP 46 reconnect')
    require(marker and all('Critical error occ' not in section and 'NullPointerException' not in section
                           for section in (before, reconnect)), f'Unexpected live or reconnect error in {log}')
    warnings = []
    occurrences = defaultdict(int)
    lines = disconnect.splitlines()
    for i, line in enumerate(lines):
        if 'NullPointerException' not in line:
            continue
        stack = ' '.join(lines[i+1:i+5])
        if 'EmiPortClient.getEnchantmentRegistry' in stack and 'client.level' in line:
            if 'EmiAnvilEnchantRecipe' in stack:
                warning = 'EMI anvil recipe during disconnect'
            elif 'EmiGrindstoneDisenchantingBookRecipe' in stack:
                warning = 'EMI grindstone recipe during disconnect'
            elif version.startswith('26.') and re.search(r'VanillaPlugin\.(?:lambda\$)?addRepair', stack):
                warning = 'EMI repair enchantments during disconnect'
            else:
                raise ValueError(f'Unknown enchantment lookup in {log}')
        elif (version.startswith('26.') and 'client.level' in line and 'registryAccess()' in line
              and 'dev.emi.emi.runtime.EmiTagKey.registry' in stack
              and 'dev.emi.emi.registry.EmiTags.get' in stack):
            warning = 'EMI tag lookup during disconnect'
        elif mode == 'both' and ('JemiPlugin.runtime' in line or
                (line.endswith('Exception: null') and i and 'Exception thrown adding adding JEI recipe' in lines[i-1])):
            warning = 'EMI JEI bridge during disconnect'
        else:
            raise ValueError(f'Unclassified disconnect issue in {log}: {line}')
        occurrences[warning] += 1
        if warning not in warnings:
            warnings.append(warning)
    require('Critical error occ' not in disconnect or warnings, f'Unknown reload error in {log}')
    require('Connecting to 127.0.0.1' in client, f'{log} not a loopback connection')
    actual = CLIENT.findall(client)
    require(len(actual)==len(actions), f'{log} step count {len(actual)}')
    # Only one client is connected at a time. Match that client's request token by the
    # ordinal of the launch in this run, independently of the host's displayed locale.
    server = check_log(root/'server.log')
    rounds = defaultdict(dict)
    preloads = 0
    for token, action, enabled, menu, size, ticks, stone, tags in SERVER.findall(server):
        if menu=='disconnected' and action=='install':
            preloads += 1
            continue
        if action=='stop' or '_' not in token:
            continue
        name, index = token.rsplit('_', 1)
        require(index.isdigit() and int(index) not in rounds[name], f'Duplicate server request {token}')
        rounds[name][int(index)] = (action, enabled, menu, int(size), int(ticks), stone, int(tags))
    order = sorted((root/(v+'.log') for v in MODES if (root/(v+'.log')).exists()),
                   key=lambda p:p.stat().st_mtime_ns)
    require(len(rounds)==len(order)==preloads, f'{root} incomplete or overlapping connections')
    token = list(rounds)[order.index(log)]
    responses = rounds[token]
    require(set(responses)=={i for i,a in enumerate(actions) if a in COMMANDS}, f'{log} incomplete acknowledgements')
    checks = []
    enabled = True
    overridden = False
    images = {}
    for i, (idx, action, packed, screen, ticks, stone, assay, size) in enumerate(actual):
        where = f'{log} step {i}'
        require(int(idx)==i and actions[i]==action, where+' sequence')
        if action=='reconnect':
            checks.append(dict(step=i,action=action,screen=screen,ticks=int(ticks),rows=int(size),stoneworks=stone=='true',fieldwork=assay=='true'))
            enabled=True
            continue
        if action in ('install','remove'):
            enabled=action=='install'
        if action in ('override','withdraw'):
            overridden=action=='override'
        if action=='local':
            enabled=False
        flag = str(enabled).lower()
        expected = 60 if enabled else 47 if overridden else 80
        require(int(ticks)==expected and stone==assay==flag, where+' recipe state')
        if action!='disconnect':
            require(packed==flag, where+' mode')
        if i in responses:
            reply = responses[i]
            require((action,flag,int(size),expected,flag,2 if enabled else 0)==reply[:2]+reply[3:],
                    where+' server/client mismatch')
            if 2<=i<=9:
                require(reply[2]=='mill',where+' server lost mill')
            if 11<=i<=22:
                require(reply[2]=='none',where+' unexpected server menu while browsing Wikiera')
        if action=='mill':
            require(screen=='ProcessScreen',where+' mill GUI')
        if action in ('wiki','book','assay','removed'):
            expected_screen = {'1.19.2':'WikiScreen1192','1.20.1':'WikiScreen1201',
                               '1.21.1':'WikiScreen1211'}.get(version, 'WikiScreen26x')
            require(screen==expected_screen,where+' Wikiera GUI')
        if action=='close_wiki':
            require(screen=='world',where+' Wikiera did not close')
        if action in ('visible','view_assay'):
            require(screen==('RecipesGui' if mode=='jei' else 'RecipeScreen'),where+' viewer')
        if action=='no_assay':
            require(screen not in ('RecipeScreen','RecipesGui'),where+' orphan viewer')
        row=dict(step=i, action=action, screen=screen, ticks=int(ticks), rows=int(size),
                 stoneworks=stone=='true', fieldwork=assay=='true')
        if i in responses:
            row['server']=list(responses[i])
        if i in CAPTURES or i==49:
            filename=f"{i:02d}-{action}-{'on' if enabled else 'off'}.png"
            png=root/mode/filename
            with Image.open(png) as image:
                require(image.width>=640 and image.height>=360 and image.format=='PNG',where+' image')
                image.verify()
            path=Path(version)/mode/filename
            target=destination/path
            target.parent.mkdir(parents=True,exist_ok=True)
            shutil.copyfile(png,target)
            row['sha256']=digest(png)
            images[str(i)]=path.as_posix()
        checks.append(row)
    require([r['ticks'] for r in checks if r['action']=='visible' and r['step']<46]==[80,60,60,80,47,80], 'Timing sequence')
    require(checks[0]['rows']-checks[1]['rows']==5, 'Wrong number of new recipes')
    return dict(version=version,viewer=mode,steps=checks,connection=token,images=images,disconnect_warnings=warnings,
                disconnect_warning_counts=dict(occurrences),
                server_sha256=digest(root/'server.log'),client_sha256=digest(log),
                combined_jei_runtime=sorted(set(re.findall(r'combined JEI runtime=(true|false)',client))))


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('runs',type=Path,help='Parent directory of run folders')
    parser.add_argument('--output',type=Path,required=True)
    parser.add_argument('--json',type=Path,help='Copy the structured audit to a second location')
    parser.add_argument('--matrix',action='store_true',help='Require all 5 versions by 3 viewer configurations')
    args=parser.parse_args()
    results=[]
    for version in TARGETS:
        for mode in MODES:
            logs=list(args.runs.glob(f'{version}-*/{mode}.log'))
            if not logs and not args.matrix:
                continue
            require(len(logs)==1, f'Expected one launch for {version}/{mode}, got {len(logs)}')
            row=audit(logs[0].parent,version,mode,args.output)
            print('PASS',version,mode,len(row['steps']),len(row['images']),row['disconnect_warnings'])
            results.append(row)
    require(results and len({r['connection'] for r in results})==len(results), 'Missing or duplicate connections')
    body=json.dumps(results,ensure_ascii=False,indent=2)
    (args.output/'runs.json').write_text(body+'\n',encoding='utf-8')
    if args.json:
        args.json.write_text(body+'\n',encoding='utf-8')
    page=(SOURCE/'live_report.html').read_text(encoding='utf-8')
    (args.output/'index.html').write_text(page.replace('/* EVIDENCE */',body),encoding='utf-8')


if __name__=='__main__':
    main()
