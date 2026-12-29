"""Audit the QA runs identified in one or more Gradle logs, failing on missing evidence.

Example:
    ./gradlew --continue -Pchera.qa runNativeQa > build/base.log 2>&1
    ./gradlew --continue -Pchera.qa -Pchera.qa.ecoDir=../Ecolera runNativeQa > build/eco.log 2>&1
    python3 tools/native_report.py --both build/base.log build/eco.log
"""
import argparse
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
TARGETS = ("forge/1.19.2", "forge/1.20.1", "neoforge/1.21.1", "neoforge/26.1.2", "neoforge/26.2")
REQUIRED = {"mixin_selection", "extensions", "survival_power", "survival_batch", "integration", "machine_ports", "ore_hosts", "ore_drops", "first_fertilizer", "catalysis", "recovery", "linkage",
            "copper", "assembly", "oilfield", "earthworks", "earthworks_range"}
MARKER = re.compile(r"Chemiera native GameTest directory: (.+)$", re.MULTILINE)
CASE = re.compile(r"CHERA-QA PASS (\w+) (.+)$", re.MULTILINE)


def read_run(directory):
    location = Path(directory.strip())
    target = "/".join(location.parts[-5:-3])
    if target not in TARGETS or location.parent.name != "native-tests":
        raise ValueError("Unrecognized GameTest directory " + str(location))
    source = location / "logs/latest.log"
    if not source.is_file():
        source = ROOT / "src" / target / "build/native-tests" / location.name / "logs/latest.log"
    text = source.read_text(encoding="utf-8")
    checks = dict(CASE.findall(text))
    mode = re.search(r"Ecolera=(true|false)", checks.get("integration", ""))
    errors = [line for line in text.splitlines() if "LogTestReporter" in line and "failed" in line]
    terrain = re.findall(r"CHERA-QA (PASS|SKIP|PARTIAL|SAMPLE) worldgen (.+)$", text, re.MULTILINE)
    missing = sorted(REQUIRED - checks.keys())
    if missing:
        errors.append("Missing " + ", ".join(missing))
    if not mode:
        errors.append("Ecolera status unavailable")
    if not re.search(r"All \d+ required tests passed", text):
        errors.append("No successful GameTest completion")
    return {
        "target": target,
        "ecolera": None if not mode else mode[1] == "true",
        "id": location.name,
        "checks": checks,
        "worldgen": dict(terrain),
        "errors": errors,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("logs", type=Path, nargs="+", help="Gradle console logs, one per invocation")
    parser.add_argument("--both", action="store_true", help="Require every target with and without Ecolera")
    parser.add_argument("--all", action="store_true", help="Require all targets, either profile")
    parser.add_argument("--pack", action="store_true", help="Require installing and removing the sample process ZIP")
    parser.add_argument("--worldgen", action="store_true", help="Require a complete geological survey on every run")
    parser.add_argument("--json", action="store_true", help="Emit detailed JSON")
    args = parser.parse_args()
    runs, errors = [], []
    for log in args.logs:
        try:
            raw = log.read_text(encoding="utf-8")
            locations = MARKER.findall(raw)
            if not locations:
                errors.append(f"No QA directories in {log}")
            if "BUILD SUCCESSFUL" not in raw or "BUILD FAILED" in raw:
                errors.append(f"Gradle did not finish successfully in {log}")
            runs.extend(read_run(location) for location in locations)
        except (OSError, ValueError) as exc:
            errors.append(str(exc))
    if args.pack:
        for row in runs:
            if not {"process_pack", "gameplay_pack", "fieldwork", "machine_rules", "material_tags", "material_tags_removed"} <= row["checks"].keys():
                row["errors"].append("Both gameplay and process pack reloads must be verified")
    if args.worldgen:
        for row in runs:
            if not {"PASS", "SAMPLE"} <= row["worldgen"].keys():
                row["errors"].append("World generation coverage incomplete")
    passed = {(row["target"], row["ecolera"]) for row in runs if not row["errors"]}
    if args.both:
        for target in TARGETS:
            for eco in (False, True):
                if (target, eco) not in passed:
                    errors.append(f"Missing successful {target} with Ecolera={eco}")
    elif args.all:
        for target in TARGETS:
            if not any(row[0] == target for row in passed):
                errors.append("Missing successful " + target)
    ok = bool(runs) and not errors and not any(row["errors"] for row in runs)
    if args.json:
        print(json.dumps({"ok": ok, "errors": errors, "runs": runs}, ensure_ascii=False, indent=2))
    else:
        for row in sorted(runs, key=lambda r: (r["target"], str(r["ecolera"]))):
            status = "FAIL" if row["errors"] else "PASS"
            print(f"{status}  {row['target']:<17} Ecolera={row['ecolera']}  "
                  f"{len(row['checks'].keys() & REQUIRED)}/{len(REQUIRED)} checks  {row['id']}")
            for label in ("SKIP", "PARTIAL", "PASS"):
                if label in row["worldgen"]:
                    print(f"      {label} worldgen  {row['worldgen'][label]}")
            for error in row["errors"]:
                print("      " + error)
        for error in errors:
            print(error, file=sys.stderr)
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
