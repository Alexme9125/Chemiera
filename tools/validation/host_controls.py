"""Build and run isolated, no-Chemiera control worlds using the five supported loaders.

Run with Python 3 from the Chemiera checkout. --machinera is the checkout
where the new matched jars were built. --ecosystem contains Machinera and
Ecolera, including the two archived host sets. All Gradle outputs stay in
--work and the control classpath contains only the selected hosts and probe.
"""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import sys
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
MATRIX = {
    "1.19.2": ("forge", "forge_1192", 17, "forge19"),
    "1.20.1": ("forge", "forge_1201", 17, "forge20"),
    "1.21.1": ("neoforge", "neoforge_1211", 21, "neo21"),
    "26.1.2": ("neoforge", "neoforge_2612", 25, "neo26"),
    "26.2": ("neoforge", "neoforge_262", 25, "neo26"),
}
SETS = ("old35", "old75", "paired")


def digest(data):
    return hashlib.sha256(data).hexdigest()


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    if isinstance(data, str):
        data = data.encode("utf-8")
    if not path.is_file() or path.read_bytes() != data:
        path.write_bytes(data)


def jars(args, group, mc):
    loader = MATRIX[mc][0]
    ver = "4.0.0" if group == "old35" else "4.1.0"
    stem = f"{loader}-{mc}-{ver}.jar"
    old = args.ecosystem / "Machinera/build/fe/full-wthit" / mc / "mods"
    eco = args.ecosystem / "Ecolera"
    host_base = {"old35": old, "old75": eco / ".mhera-libs",
                 "paired": args.machinera / "src" / loader / mc / "build/libs"}[group]
    if group == "paired" and args.paired_libs:
        host_base = args.paired_libs
    eco_base = old if group == "old35" else eco / "src" / loader / mc / "build/libs"
    return host_base / ("mhera-" + stem), eco_base / ("ecera-" + stem)


def read_jar(path):
    raw = path.read_bytes()
    with zipfile.ZipFile(io.BytesIO(raw)) as z:
        paths = sorted(z.namelist())
        packaged = {}
        for name in paths:
            hit = re.fullmatch(r"data/(mhera|ecera)/(chemical_reaction/.+)\.json", name)
            if hit:
                key = hit[1]+":"+hit[2]
                if key in packaged:
                    raise ValueError(f"Repeated reaction {key} in {path}")
                packaged[key] = json.loads(z.read(name))
        terms = {}
        for name in paths:
            if not name.endswith(('/chemical-reaction-recipes.tsv', '/workshop-recipes.tsv',
                                 '/processing-recipes.tsv', '/classic-processing.tsv')):
                continue
            content = z.read(name)
            terms[Path(name).name] = {"rows": len(content.decode().splitlines()) - 1, "sha256": digest(content)}
        resources = {name: digest(z.read(name)) for name in paths if re.match(
                r"data/(mhera|ecera)/(recipes?|chemical_reaction|mhera_recipes)/.+\.json$", name)}
    return {"filename": path.name, "sha256": digest(raw), "tables": terms,
            "resource_count": len(resources), "resource_sha256": digest(json.dumps(resources, sort_keys=True).encode())}, packaged


def expected(host, addon):
    active = {"mhera", "minecraft"}
    if addon:
        active.add("ecera")
    for id_, obj in sorted({**host, **addon}.items()):
        mods = set(obj.get("required_mods", []))
        if obj.get("required_mod"):
            mods.add(obj["required_mod"])
        if mods <= active:
            yield id_, json.dumps(obj, ensure_ascii=False, separators=(",", ":"))


def registry(bridge):
    old = bridge.startswith("forge")
    typ = "Identifier" if bridge == "neo26" else "ResourceLocation"
    imports = ("import net.minecraftforge.fml.ModList;\nimport net.minecraftforge.registries.ForgeRegistries;"
               if old else "import net.neoforged.fml.ModList;\nimport net.minecraft.core.registries.BuiltInRegistries;")
    api = ("ForgeRegistries.ITEMS.getValue(key)" if old else "BuiltInRegistries.ITEM.getOptional(key).orElseThrow()")
    return f"""package control;
import net.minecraft.resources.{typ};
import net.minecraft.world.item.ItemStack;
{imports}

final class Registry {{
    static boolean loaded(String mod) {{ return ModList.get().isLoaded(mod); }}
    static ItemStack stack(String id) {{
        var key = {typ}.tryParse(id);
        return new ItemStack({api});
    }}
}}
"""


def stage_fixture(work, mc, java, res):
    loader, _, _, bridge = MATRIX[mc]
    # Reuse the existing template generator, copying only the pad, pack metadata and
    # loader declaration. No QA dimension, world preset or mod data is included.
    scratch = work / "fixture" / mc
    subprocess.run([sys.executable, "-B", ROOT / "tools/native_fixture.py", mc, scratch], check=True)
    for path in scratch.rglob("*"):
        if not path.is_file() or path.name not in ("mods.toml", "neoforge.mods.toml", "yard.nbt", "pack.mcmeta"):
            continue
        dest = res / str(path.relative_to(scratch)).replace("chera_qa", "host_control")
        if path.suffix == ".nbt":
            write(dest, path.read_bytes())
        else:
            text = path.read_text().replace("chera_qa", "host_control").replace('modId="chera"', 'modId="mhera"')
            write(dest, text.replace("Chemiera GameTests", "Machinera Controls"))
    source = ROOT / "src/qa"
    entry = source / ("forge" if loader == "forge" else bridge) / "java/com/chemiera/qa/NativeQa.java"
    text = entry.read_text().replace('package com.chemiera.qa;', 'package control;').replace("chera_qa", "host_control")
    if bridge == "neo26":
        text = text[:text.index('Map.of(')] + 'Map.of("baseline", HostControl::run);\n\n    ' + text[text.index('private static Identifier id('):]
    else:
        text = text[:text.index('    @GameTest(')] + '''    @GameTest(templateNamespace = "host_control", template = "yard", timeoutTicks = 200)
    public static void baseline(GameTestHelper helper) {
        HostControl.run(helper);
    }
}
'''
    # The fixture's Chemiera extension registrar is absent in a host-only world.
    write(java / "NativeQa.java", text.replace("ProcessExtensionChecks.register();", ""))
    grid = (source / bridge / "java/com/chemiera/qa/Recipes.java").read_text()
    grid = grid[:grid.index('    static ItemStack craft(')] + grid[grid.index('    static ItemStack grid('):]
    grid = grid.replace("package com.chemiera.qa;", "package control;")
    grid = grid.replace("Ports.operator(level)", "new net.minecraftforge.common.util.FakePlayer(level, "
                        "new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), \"Control\"))")
    write(java / "Recipes.java", grid)
    write(java / "Registry.java", registry(bridge))
    write(java / "HostControl.java", (HERE / "HostControl.java").read_bytes())


def stage(args, group):
    project = args.work / group
    settings = (ROOT / "settings.gradle").read_text().split("rootProject.name")[0]
    write(project / "settings.gradle", settings + "rootProject.name = 'host-controls'\n" +
          "".join(f"include '{mc}'\n" for mc in MATRIX))
    props = (ROOT / 'gradle.properties').read_text()
    write(project / "gradle.properties", props)
    write(project / "build.gradle", """plugins {
    id 'net.neoforged.moddev' apply false
    id 'net.neoforged.moddev.legacyforge' apply false
}
allprojects {
    group = 'qa.control'
    version = '1'
    repositories { mavenCentral() }
}
""")
    write(project / "host-controls.gradle", (HERE / "host-controls.gradle").read_bytes())
    manifest = {}
    for mc, (loader, prop, java, _) in MATRIX.items():
        core, eco = jars(args, group, mc)
        current = project / mc
        # The server task requires the loader's installed asset index pointer. Reuse it
        # from an already prepared profile of the same game version where possible.
        asset = "build/moddev/minecraft_assets.properties"
        for prior in (args.work / "old35" / mc, args.machinera / "src" / loader / mc):
            if (prior / asset).is_file():
                write(current / asset, (prior / asset).read_bytes())
                break
        for artifact in (core, eco):
            write(project / "hosts" / artifact.name, artifact.read_bytes())
        hostinfo, regular = read_jar(core)
        eco_info, optional = read_jar(eco)
        n = hostinfo["tables"]["chemical-reaction-recipes.tsv"]["rows"]
        if n != (35 if group == "old35" else 75):
            raise ValueError(f"Wrong baseline {group} {core} {n}")
        ver = "4.0.0" if group == "old35" else "4.1.0"
        plugin = "net.neoforged.moddev" + (".legacyforge" if loader == "forge" else "")
        write(current / "build.gradle", f"""plugins {{ id '{plugin}' }}
ext.platform = '{loader}'
ext.loaderVersion = providers.gradleProperty('{prop}').get()
ext.javaLevel = {java}
ext.hostVersion = '{ver}'
apply from: rootProject.file('host-controls.gradle')
""")
        res = current / "src/main/resources"
        stage_fixture(project, mc, current / "src/main/java/control", res)
        record = {"host": hostinfo, "addon": eco_info}
        for state, extra in (("solo", {}), ("eco", optional)):
            rows = list(expected(regular, extra))
            payload = "".join(key + "\t" + data + "\n" for key, data in rows)
            write(res / f"expected-{state}.tsv", payload)
            record[state] = {"count": len(rows), "sha256": digest(payload.encode())}
        manifest[mc] = record
    write(project / "manifest.json", json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")


def launch(args, group, state):
    work = args.work / group
    command = [str(ROOT / "gradlew"), "--project-dir", str(work), "--offline", "--continue",
               "--parallel", f"--max-workers={args.workers}", "--console=plain",
               "-Peco=" + ("true" if state == "eco" else "false")]
    if all((work / mc / "build/moddev/minecraft_assets.properties").is_file() for mc in args.targets):
        command.extend(["-x", "downloadAssets"])
    command.extend(f":{mc}:runControl" for mc in args.targets)
    log = args.work / f"{group}-{state}.log"
    print(f"Starting {group}/{state} -> {log}", flush=True)
    with log.open("w", encoding="utf-8") as fw:
        result = subprocess.run(command, cwd=work, stdout=fw, stderr=subprocess.STDOUT)
    print(f"Finished {group}/{state} with status {result.returncode}", flush=True)
    return result.returncode


def parse():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--work", type=Path, required=True)
    parser.add_argument("--ecosystem", type=Path, required=True)
    parser.add_argument("--machinera", type=Path, required=True)
    parser.add_argument("--paired-libs", type=Path,
                        help="Read paired Machinera release jars directly from this directory")
    parser.add_argument("--sets", nargs="+", choices=SETS, default=SETS)
    parser.add_argument("--states", nargs="+", choices=("solo", "eco"), default=("solo", "eco"))
    parser.add_argument("--targets", nargs="+", choices=MATRIX, default=list(MATRIX))
    parser.add_argument("--workers", type=int, choices=range(1, 5), default=3)
    parser.add_argument("--stage-only", action="store_true")
    args = parser.parse_args()
    for path in ("work", "ecosystem", "machinera"):
        setattr(args, path, getattr(args, path).resolve())
    return args


def main():
    args = parse()
    failures = []
    for group in args.sets:
        stage(args, group)
        if args.stage_only:
            continue
        for state in args.states:
            if launch(args, group, state):
                failures.append(f"{group}/{state}")
    if failures:
        raise SystemExit("Failed controls: " + ", ".join(failures))


if __name__ == "__main__":
    main()
