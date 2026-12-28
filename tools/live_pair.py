"""Run the real two-JVM client probe with a loopback-only server in an isolated workspace."""
import argparse
from pathlib import Path
import re
import shutil
import socket
import subprocess
import tempfile
import time
import uuid

ROOT = Path(__file__).resolve().parents[1]
TARGETS = ('1.19.2', '1.20.1', '1.21.1', '26.1.2', '26.2')


def wait_for(path, server, timeout=90, absent=False):
    end = time.monotonic() + timeout
    while path.exists() == absent:
        if server.poll() is not None or time.monotonic() >= end:
            raise RuntimeError(f'Lost server or timed out waiting for {path.name}')
        time.sleep(0.15)


def command(folder, server, action):
    token = uuid.uuid4().hex
    temp = folder / ('pending-' + token)
    temp.write_text(f'{token} {action}\n', encoding='utf-8')
    temp.replace(folder / 'server.command')
    result = folder / f'server.{token}.done'
    wait_for(result, server)
    reply = result.read_text(encoding='utf-8').strip()
    if not reply.startswith('OK ' + action + ' '):
        raise RuntimeError(reply)


def isolated_sources(folder):
    folder.mkdir()
    for filename in ('settings.gradle', 'gradle.properties', 'build.gradle', 'gradlew',
                     'LICENSE', 'LICENSE-ASSETS', 'NOTICE.md', 'COPYING'):
        shutil.copy2(ROOT / filename, folder / filename)
    for name in ('src', 'spec', 'assets', 'gradle', 'tools'):
        shutil.copytree(ROOT / name, folder / name, ignore=shutil.ignore_patterns(
            'build', '.gradle', '__pycache__', 'run', 'runs'))


def run(args):
    version = args.version
    loader = 'forge' if version in TARGETS[:2] else 'neoforge'
    wiki = args.wiki or (ROOT.parent / 'WikiEra' / 'src' / loader / version / 'build'
                         / ('devlibs' if loader == 'forge' else 'libs')
                         / f'wikiera-{loader}-{version}-4.1.0.jar')
    if not wiki.is_file():
        raise FileNotFoundError(f'Missing Wikiera client/server dependency {wiki}. Supply --wiki.')
    output = args.output.resolve() / (version + '-' + uuid.uuid4().hex[:10])
    output.mkdir(parents=True)
    print('Chemiera live evidence', output, flush=True)
    archive = args.packs.resolve()
    with socket.socket() as bound:
        bound.bind(('127.0.0.1', 0))
        port = bound.getsockname()[1]
    gradle = ['./gradlew', '--max-workers=3', f'-Pchera.live.dir={output}',
              f'-Pchera.live.port={port}']
    if args.offline:
        gradle.append('--offline')
    key = f':{loader}:{version}:'
    with tempfile.TemporaryDirectory(prefix='chemiera-remote-') as work:
        # An in-place dependency rebuild during a long run must not change the ZIP underneath
        # either classloader. Give both processes one private, immutable set of dependencies.
        deps = Path(work) / 'libs'
        deps.mkdir()
        for pattern in (f'mhera-{loader}-{version}-4.1.0.jar', 'wikiera-common-4.1.0.jar'):
            shutil.copy2(args.libs.resolve() / pattern, deps / pattern)
        wiki_copy = deps / wiki.name
        shutil.copy2(wiki.resolve(), wiki_copy)
        gradle.append('-Pchera.wiki=' + str(wiki_copy.resolve()))
        gradle.append('-Pmhera_libs_dir=' + str(deps.resolve()))
        host = Path(work) / 'server'
        guest = Path(work) / 'client'
        isolated_sources(host)
        isolated_sources(guest)
        serve = gradle + ['-Pchera.live', '-Pchera.live.packs=' + str(archive),
                          '-Pchera.live.eula=' + str(args.eula.resolve()), key + 'runCheraLiveServer']
        with (output/'server.log').open('w') as log:
            server = subprocess.Popen(serve, cwd=host, stdout=log, stderr=subprocess.STDOUT)
            try:
                wait_for(output / 'server.ready', server, 240)
                for mode in args.viewers:
                    wait_for(output / 'server.player', server, 15, absent=True)
                    command(output, server, 'install')
                    cli = gradle + ['-Pchera.client', '-Pchera.connect', '-Pchera.viewers=' + mode]
                    if args.rejoin:
                        cli += ['-Pchera.rejoin']
                    if args.mezz and mode != 'emi':
                        cli += ['-Pchera.mezz=' + str(args.mezz.resolve())]
                    report = output / (mode + '.log')
                    with report.open('w') as client:
                        result = subprocess.run(cli + [key + 'runCheraClient'], cwd=guest,
                                                stdout=client, stderr=subprocess.STDOUT, timeout=420)
                    data = report.read_text(encoding='utf-8', errors='replace')
                    match = re.search('Chemiera client profile: (.+)', data)
                    if match:
                        profile = Path(match[1].strip()).resolve()
                        if profile.is_relative_to(guest.resolve()) and (profile / 'screenshots').exists():
                            shutil.copytree(profile / 'screenshots', output/mode)
                    if (result.returncode or 'CHERA-LIVE PASS client' not in data
                            or 'Skipping provider com.chemiera.' in data
                            or 'Exception loading plugin provided by mhera' in data
                            or 'Exception loading plugin provided by chera' in data
                            or 'Disabling failed recipe viewer' in data
                            or len(list((output/mode).glob('*.png'))) != (19 if args.rejoin else 18)):
                        raise RuntimeError(f'Failed client, inspect {report}')
                    print(version, mode, 'PASS', flush=True)
            finally:
                try:
                    if server.poll() is None and (output / 'server.ready').exists():
                        command(output, server, 'stop')
                    server.wait(timeout=45)
                finally:
                    if server.poll() is None:
                        server.terminate()
                        server.wait(timeout=30)
            if server.returncode:
                raise RuntimeError('Dedicated server failed')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('version', choices=TARGETS)
    parser.add_argument('--viewers', nargs='+', choices=('emi','jei','both'), default=['jei','emi'])
    libraries = ROOT / '.mhera-libs'
    if not libraries.exists():
        libraries = ROOT.parent / 'Ecolera' / '.mhera-libs'
    parser.add_argument('--libs', type=Path, default=libraries, help='Directory of matching Machinera and Wikiera JARs')
    parser.add_argument('--wiki', type=Path, help='Matching Wikiera mod JAR (use devlibs on Forge)')
    parser.add_argument('--packs', type=Path, default=ROOT/'dist/datapacks')
    parser.add_argument('--eula', type=Path, required=True, help='Existing accepted test-server configuration')
    parser.add_argument('--mezz', type=Path, help='Matching MezzConfig JAR for JEI if needed')
    parser.add_argument('--output', type=Path, default=ROOT/'build/live-reports')
    parser.add_argument('--offline', action='store_true')
    parser.add_argument('--rejoin', action='store_true', help='Reconnect with the same client after the in-flight disconnect test')
    run(parser.parse_args())
