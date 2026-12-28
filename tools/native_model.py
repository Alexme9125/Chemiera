"""Run after native GameTests. Evaluates ModelPart geometry and poses without opening a game window."""
import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'src'
TARGETS = ('forge/1.19.2', 'forge/1.20.1', 'neoforge/1.21.1', 'neoforge/26.1.2', 'neoforge/26.2')
PACKAGE = Path('com/chemiera/chera/vehicle')


def java_bin(home):
    if not home and sys.platform == 'darwin' and Path('/usr/libexec/java_home').exists():
        probe = subprocess.run(['/usr/libexec/java_home', '-v', '25'], capture_output=True, text=True)
        if probe.returncode == 0:
            home = probe.stdout.strip()
    if home or os.environ.get('JAVA_HOME'):
        return Path(home or os.environ['JAVA_HOME']) / 'bin'
    javac = shutil.which('javac')
    if javac:
        return Path(javac).parent
    raise SystemExit('Specify the JDK 25 installation using --java-home.')


def run(target, java):
    build = SRC / target / 'build'
    manifest = build / 'tmp/downloadAssets/nfrt_artifact_manifest.properties'
    jars = [p for p in (build / 'moddev/artifacts').glob('*.jar')
            if re.fullmatch(r'(?:forge|neoforge|minecraft-patched)-[0-9.\-]+\.jar', p.name)]
    if len(jars) != 1 or not manifest.is_file():
        task = target.replace('/', ':')
        raise SystemExit(f'Prepare the matching game libraries with ./gradlew -Pchera.qa :{task}:runNativeQa')
    for line in manifest.read_text(encoding='utf-8').splitlines():
        if '=' not in line or line.startswith('#'):
            continue
        jar = Path(line.partition('=')[2].replace('\\\\', '\\').replace('\\:', ':'))
        if (jar.suffix == '.jar' and jar.is_file() and not jar.name.endswith('-sources.jar')
                and not jar.name.startswith(('slf4j-simple-', 'jst-cli-bundle-'))):
            jars.append(jar)
    work = build / 'native-model'
    work.mkdir(exist_ok=True)
    cp = os.pathsep.join(map(str, [work, *jars]))
    shared = SRC / 'minecraft/shared/src/main/java' / PACKAGE
    sources = [SRC / 'common/src/main/java' / PACKAGE / 'Plant.java',
               shared / 'PlantGeometry.java', shared / 'VehiclePose.java',
               SRC / 'qa/geometry/java' / PACKAGE / 'GeometryCheck.java']
    subprocess.run([java / 'javac', '-proc:none', '-encoding', 'UTF-8', '-d', work,
                    '-classpath', cp, *sources], cwd=work, check=True)
    report = work / 'geometry.txt'
    subprocess.run([java / 'java', '-classpath', cp, 'com.chemiera.chera.vehicle.GeometryCheck',
                    report], cwd=work, check=True)
    print(target, report.read_text(encoding='utf-8').strip().replace('\n', '   '))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--java-home', help='JDK 25 root directory')
    parser.add_argument('--target', choices=TARGETS, help='Check only the selected target')
    args = parser.parse_args()
    java = java_bin(args.java_home)
    for target in ([args.target] if args.target else TARGETS):
        run(target, java)


if __name__ == '__main__':
    main()
