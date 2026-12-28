"""Produce auditable evidence for the historical hosts and same-game-version NBT handoff.

Run after generating fixtures with legacy_samples.py and executing the legacy and updated host runs.
"""
import argparse
from hashlib import sha256
import json
from pathlib import Path

from legacy_samples import BASELINE, ROOT
from native_report import MARKER, TARGETS, read_run


def runs(log, with_eco, profile, handoff, migration=False):
    data = log.read_text(encoding='utf-8')
    if 'BUILD SUCCESSFUL' not in data or 'BUILD FAILED' in data:
        raise ValueError(f'Failed or incomplete build in {log}')
    result = {}
    for folder in MARKER.findall(data):
        run = read_run(folder)
        checks = run['checks']
        if run['errors'] or run['ecolera'] != with_eco or 'PASS' not in run['worldgen']:
            raise ValueError(f'Unexpected run in {log}: {run}')
        if not checks.get('linkage', '').startswith(f'host={profile} '):
            raise ValueError(f'Missing host profile {profile} in {log}')
        expected = f'host={profile} handoff={handoff} acid=733 cell=381 gypsum=7 LFP=8192 FE reloads=2'
        if checks.get('legacy_stock') != expected:
            raise ValueError(f'Incorrect stock check {run["target"]} in {log}')
        if migration and not checks.get('legacy_migration'):
            raise ValueError(f'No legacy controller test in {log}')
        if run['target'] in result:
            raise ValueError(f'Repeated target in {log}')
        result[run['target']] = run
    if set(result) != set(TARGETS):
        raise ValueError(f'Missing targets in {log}')
    return result


def write(suffix, output):
    path = ROOT / 'docs/tests' / f'legacy-35-{suffix}.json'
    path.write_text(json.dumps(output, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    print(path.relative_to(ROOT))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for field in ('base', 'eco', 'donor', 'receiver'):
        parser.add_argument('--' + field, required=True, type=Path, help='Gradle console log')
    parser.add_argument('--stock', required=True, type=Path, help='Unchanged donor NBT folder')
    parser.add_argument('--samples', type=Path, default=ROOT / 'build/legacy-samples/samples.json')
    args = parser.parse_args()
    samples = json.loads(args.samples.read_text(encoding='utf-8'))
    names = {row['file'] for row in samples}
    expected = {f'{mod}-{t.replace("/", "-")}-4.0.0.jar' for mod in ('mhera', 'ecera') for t in TARGETS}
    if names != expected or any(row.get('table') != BASELINE for row in samples if row['file'].startswith('mhera-')):
        raise ValueError('Wrong historical JAR set')
    profiles = [runs(args.base, False, 35, 'write', True), runs(args.eco, True, 35, 'write', True)]
    donor = runs(args.donor, False, 35, 'write')
    receiver = runs(args.receiver, False, 75, 'read')
    handoff = []
    for name in TARGETS:
        path = args.stock / (name.replace('/', '-') + '.nbt')
        handoff.append({
            'target': name, 'size': path.stat().st_size,
            'nbt_sha256': sha256(path.read_bytes()).hexdigest(),
            'donor_world': donor[name]['id'], 'donor': donor[name]['checks']['legacy_stock'],
            'receiver_world': receiver[name]['id'], 'receiver': receiver[name]['checks']['legacy_stock']
        })
    write('samples', samples)
    write('runs', {'ok': True, 'runs': [group[name] for name in TARGETS for group in profiles]})
    write('handoff', {'ok': True, 'profiles': handoff})


if __name__ == '__main__':
    main()
