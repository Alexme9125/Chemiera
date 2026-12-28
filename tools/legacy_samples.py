"""Stage existing five-target Machinera and Ecolera 4.0.0 builds for reproducible legacy GameTests.

Usage: python3 tools/legacy_samples.py <folder containing each target's mods subfolder>
Run with -Pchera.qa -Pmhera_version=4.0.0 -Pmhera_libs_dir=build/legacy-samples/host.
For Ecolera also pass -Pchera.qa.ecoDir=build/legacy-samples/eco.
To test stock handoff, pass -Pchera.qa.stockDir=build/legacy-samples/stock to both old and new runs.
Use separate stock directories per profile. No production saves or running instances are read.
"""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import zipfile

ROOT = Path(__file__).resolve().parents[1]
TABLE = 'com/machinera/mhera/content/chemical-reaction-recipes.tsv'
BASELINE = '72d4a8379f64f0c6e8b48d1ab01e6190ba3bb7b0bfd7264983a8cfeaa49b4016'


def fingerprint(data):
    return hashlib.sha256(data).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path)
    parser.add_argument('--require-eco', action='store_true')
    args = parser.parse_args()
    dest = ROOT / 'build/legacy-samples'
    host = dest / 'host'
    wiki = ROOT / '.mhera-libs/wikiera-common-4.1.0.jar'
    if not wiki.is_file():
        raise SystemExit('Supply the compile-only Wikiera API in .mhera-libs.')
    pairs = [(wiki, host / wiki.name)]
    samples = []
    for version in ('1.19.2', '1.20.1', '1.21.1', '26.1.2', '26.2'):
        platform = 'forge' if version in ('1.19.2', '1.20.1') else 'neoforge'
        for mod in ('mhera', 'ecera'):
            file = f'{mod}-{platform}-{version}-4.0.0.jar'
            src = args.source / version / 'mods' / file
            if not src.is_file() and mod == 'ecera' and not args.require_eco:
                continue
            target = host if mod == 'mhera' else dest / 'eco/src' / platform / version / 'build/libs'
            with zipfile.ZipFile(src) as jar:
                metadata = jar.read('META-INF/' + ('mods.toml' if platform == 'forge' else 'neoforge.mods.toml'))
                sample = {'file': file, 'sha256': fingerprint(src.read_bytes()), 'metadata': fingerprint(metadata)}
                if mod == 'mhera':
                    reactions = jar.read(TABLE)
                    sample['table'] = fingerprint(reactions)
                    sample['rows'] = len(reactions.splitlines()) - 1
                    if sample['table'] != BASELINE:
                        raise SystemExit(f'{file} has a different reaction table. Expected the original 35-row test fixture.')
            pairs.append((src, target / file))
            samples.append(sample)
    for src, dst in pairs:
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(src, dst)
    output = dest / 'samples.json'
    output.write_text(json.dumps(samples, indent=2) + '\n', encoding='utf-8')
    print(output)


if __name__ == '__main__':
    main()
