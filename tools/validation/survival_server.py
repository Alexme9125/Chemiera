"""Run the Monetera commission trial with the exact seven packaged NeoForge jars."""
from pathlib import Path
from zipfile import ZipFile
import argparse
import hashlib
import json
import re
import shutil
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[2]
COMMERCE = ROOT.parent/"Monetera"
sys.path.insert(0, str(COMMERCE/"src/qa"))
from run_client_server_live import LiveJointSession, pick_free_port


def run(version, fixture, bundle):
    build = COMMERCE/"src/neoforge"/version/"build"
    manifest = json.loads((build/"client-server-live/launch.json").read_text())
    manifest["server"]["jvmArgs"] += ["-Dmnera.qa.mode=flat", "-Dmnera.qa.phase=commission"]
    fixture = fixture.resolve()
    work = Path(tempfile.mkdtemp(prefix="seven-mod-", dir=build))
    port = pick_free_port()
    session = LiveJointSession(version, "enhanced", "zh_cn", manifest, work, port)
    mods = session.server_dir/"mods"
    mods.mkdir(parents=True)
    # Reuse the corresponding local test server configuration. No player worlds are copied.
    shutil.copyfile(fixture/"eula.txt",session.server_dir/"eula.txt")
    props = (fixture/"server.properties").read_text()
    if "server-ip=127.0.0.1" not in props:
        raise ValueError("Expected the local test profile")
    (session.server_dir/"server.properties").write_text(re.sub(r"(?m)^server-port=\d+",f"server-port={port}",props))
    row = next(r for r in json.loads((bundle/"manifest.json").read_text()) if r["minecraft"] == version)
    data = bundle/row["archive"]
    if hashlib.sha256(data.read_bytes()).hexdigest() != row["archive_sha256"]:
        raise ValueError("Bundle digest mismatch")
    with ZipFile(data) as z:
        for name,digest in row["sha256"].items():
            if name != Path(name).name or not name.endswith(".jar"):
                raise ValueError(name)
            payload=z.read("mods/"+name)
            if hashlib.sha256(payload).hexdigest()!=digest:
                raise ValueError("Component digest mismatch")
            (mods/name).write_bytes(payload)
    print(work,flush=True)
    process=session._spawn("server")
    try:
        process.wait(timeout=150)
    except subprocess.TimeoutExpired:
        process.terminate()
        raise
    result=session.server_dir/"qa-report-enhanced-commission.json"
    if process.returncode or not result.is_file():
        raise RuntimeError((work/"server.log").read_text()[-1700:])
    report=json.loads(result.read_text())
    if report["status"]!="passed" or any(i["status"]!="passed" for i in report["checks"]):
        raise ValueError(report.get("problem","Game checks failed"))
    print(version,report["passedCount"],"checks passed",result,flush=True)


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("version",choices=("1.21.1","26.1.2","26.2"))
    parser.add_argument("fixture",type=Path,help="run/server from the existing local commission test")
    parser.add_argument("--bundle",type=Path,default=ROOT/"dist/survival-4.1.0")
    args=parser.parse_args()
    run(args.version,args.fixture,args.bundle)
