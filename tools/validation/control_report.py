"""Verify all 30 completed native controls and write the public, portable evidence."""
import argparse
import collections
import csv
import io
import json
from pathlib import Path
import re
import zipfile

from host_controls import MATRIX, SETS, ROOT, digest, read_jar, expected, write


def require(ok, message):
    if not ok:
        raise ValueError(message)


def package_json(path):
    with zipfile.ZipFile(path) as jar:
        return {key: json.loads(jar.read(key)) for key in jar.namelist()
                if re.fullmatch(r'data/mhera/(?:recipes?|chemical_reaction|mhera_recipes)/.+\.json', key)}


def difference(before, after):
    removed = sorted(before.keys() - after.keys())
    added = sorted(after.keys() - before.keys())
    changed = sorted(k for k in before.keys() & after.keys() if before[k] != after[k])
    return dict(removed=removed, added=added, changed=changed, unchanged=len(before)-len(removed)-len(changed))


def read_case(root, group, mc, name, source, specs):
    case = f"{group}/{mc}/{name}"
    # The recorded Gradle work directory distinguishes each launch from any stale successful log.
    transcript = (root / f"{group}-{name}.log").read_text(encoding='utf-8', errors='replace')
    run = re.findall(r"HOST-CONTROL directory " + re.escape(mc) + r" (.+)", transcript)
    require(len(run) == 1 and "BUILD SUCCESSFUL" in transcript, "Incomplete launch " + case)
    folder = Path(run[0].strip())
    require(folder.parent == root / group / mc / 'build/control' / name, "Incorrect profile " + case)
    log = (folder / 'logs/latest.log').read_bytes()
    text = log.decode("utf-8", errors="replace")
    marker = re.findall(r"HOST-CONTROL PASS [^\n]+", text)
    done = re.findall(r"All (\d+) required tests passed", text)
    require(len(marker) == 1 and len(done) == 1, "No GameTest completion " + case)
    require("required tests failed" not in text, "GameTest failure " + case)
    enable = name == 'eco'
    version = "4.0.0" if group == "old35" else "4.1.0"
    require("Loaded Machinera (机电纪元) " + version in text, "Host mismatch " + case)
    require(("Initialized Ecolera (" in text) == enable, "Ecolera lifecycle mismatch " + case)
    pool = dict(expected(specs[0], specs[1] if enable else {}))
    model = "".join(k + "\t" + v + "\n" for k, v in pool.items()).encode()
    data = (root / group / mc / 'src/main/resources' / f'expected-{name}.tsv').read_bytes()
    require(model == data and digest(data) == source[name]['sha256'], "Probe inputs have changed " + case)
    expected_marker = (f"HOST-CONTROL PASS chera=false eco={str(enable).lower()} pool={len(pool)}"
                       f" steel={14 if enable else 8} centrifuge=2 extractor=1 crafts=5")
    require(marker[0].strip() == expected_marker, "Counter mismatch " + case)
    return dict(profile=group, minecraft=mc, loader=MATRIX[mc][0], ecolera=enable,
                chemical_pool=len(pool), core_pool=sum(k.startswith('mhera:') for k in pool),
                ecolera_pool=sum(k.startswith('ecera:') for k in pool), status="passed",
                steel=14 if enable else 8, host_version=version,
                log_sha256=digest(log), marker=marker[0].strip(), gametests_passed=int(done[0])), pool


def report(root, destination):
    cases = []
    ids = collections.defaultdict(list)
    data = {name: json.loads((root/name/'manifest.json').read_text()) for name in SETS}
    deltas = {}
    for mc in MATRIX:
        previous = None
        for group in SETS:
            source = data[group][mc]
            specs = []
            for alias in ('host', 'addon'):
                archive = root / group / 'hosts' / source[alias]['filename']
                snapshot, mappings = read_jar(archive)
                require(snapshot == source[alias], f"Archive changed after launch: {archive.name}")
                specs.append(mappings)
                if alias == 'host' and group == 'old75':
                    previous = package_json(archive)
                elif alias == 'host' and group == 'paired':
                    compare = data['old75'][mc]['host']
                    require(compare['tables'] == source[alias]['tables'], "Host TSV drift " + mc)
                    deltas[mc] = difference(previous, package_json(archive))
                    require(not deltas[mc]['removed'] and not any(
                        '/chemical_reaction/' in row or '/mhera_recipes/' in row
                        for field in ('added', 'changed') for row in deltas[mc][field]),
                        "Unexpected host process difference " + mc)
            for state in ("solo", "eco"):
                case, terms = read_case(root, group, mc, state, source, specs)
                cases.append(case)
                for key, content in terms.items():
                    normalized = json.dumps(json.loads(content), sort_keys=True, separators=(",", ":"),
                                            ensure_ascii=False)
                    ids[key, digest(normalized.encode())].append(f"{group}/{mc}/{state}")
    require(len(cases) == 30, "Expected 30 isolated controls")
    result = {
        "method": "GameTest control fixture. Chemiera is absent from every mod set.",
        "profile_keys": {"old35": "4.0.0 archive", "old75": "4.1.0 archive",
                         "paired": "Machinera built with the integration changes"},
        "summary": {"controls": len(cases), "chemical_recipes_compared": sum(c["chemical_pool"] for c in cases),
                    "craft_grids_executed": len(cases)*5, "furnace_recipes_counted": sum(c["steel"] for c in cases),
                    "centrifuge_id_checks": len(cases)*2, "extractor_lookups": len(cases)},
        "native_cases": cases,
        "archives_and_expected_recipe_manifests": data,
        "paired_minus_archived_75": deltas,
    }
    write(destination / "host-controls.json", json.dumps(result, ensure_ascii=False, indent=2) + "\n")
    out = io.StringIO()
    table = csv.writer(out, delimiter="\t", lineterminator="\n")
    table.writerow(("recipe_id", "canonical_pack_json_sha256", "passing_profiles", "profiles"))
    for (name, stamp), profiles in sorted(ids.items()):
        table.writerow((name, stamp, len(profiles), ",".join(profiles)))
    write(destination / "host-controls.tsv", out.getvalue())
    print(json.dumps(result["summary"], ensure_ascii=False))


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--work", required=True, type=Path)
    cli.add_argument("--out", type=Path, default=ROOT / 'docs/tests')
    args = cli.parse_args()
    report(args.work.resolve(), args.out.resolve())
