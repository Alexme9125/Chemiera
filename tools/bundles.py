"""Package locally verified Chemiera jars with their matching, separately built dependencies."""
import argparse
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
from verify import ROOT, TARGETS, VERSION, check


def digest(name, data):
    return sha256(data).hexdigest() + "  " + name + "\n"


def bundle(target, host, addon, wiki=None):
    jars = [host, addon] + ([wiki] if wiki else [])
    directory = ROOT / "dist" / ("with-wikiera" if wiki else "paired")
    directory.mkdir(parents=True, exist_ok=True)
    mods = "Chemiera-Machinera" + ("-Wikiera" if wiki else "")
    name = f"{mods}-{target}-{VERSION}.zip"
    labels = "化工纪元、机电纪元和百科纪元" if wiki else "化工纪元与机电纪元"
    usage = ("按 H 或打开《纪元百科全书》，在化工纪元分区查阅工艺。机电纪元分区已同步更新联动配方。"
             if wiki else "此包不含百科纪元。如需在游戏中查阅工艺，请另装同版本的百科纪元，或改用三模组包。")
    note = f"""{labels}  {target}  {VERSION} 本地测试版
备份存档后解压。将包内的 {len(jars)} 个 JAR 放入对应游戏版本和加载器的 mods 目录。请移出同一模组的旧文件。客户端和服务端应使用相同版本，环保纪元可选。
{usage}
独立工艺手册物品已移除，旧手册不会自动转换。已有工厂先看 docs/LINKAGE.md 和 docs/LEGACY.md。
本次仍使用 4.1.0 文件名，请用 SHA256SUMS 区分。使用过新增的油田恢复方式后，回退旧版需还原升级前的存档。
"""
    temp = directory / (name + ".tmp")
    hashes = ""
    with ZipFile(temp, "w", ZIP_DEFLATED) as archive:
        for jar in jars:
            data = jar.read_bytes()
            with ZipFile(jar) as mod:
                check(mod.testzip() is None, jar)
                check("META-INF/mods.toml" in mod.namelist() or "META-INF/neoforge.mods.toml" in mod.namelist(), jar)
            archive.writestr(jar.name, data)
            hashes += digest(jar.name, data)
        archive.writestr("SHA256SUMS", hashes)
        archive.writestr("安装说明.txt", note)
        for doc in ("docs/LINKAGE.md", "docs/LEGACY.md"):
            archive.write(ROOT/doc, doc)
    with ZipFile(temp) as archive:
        check(archive.testzip() is None and all(archive.read(jar.name) == jar.read_bytes() for jar in jars), name)
    temp.replace(directory / name)
    return directory / name


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--libs", type=Path, default=ROOT/".mhera-libs")
    parser.add_argument("--wiki", type=Path, default=ROOT.parent/"WikiEra")
    args = parser.parse_args()
    sums = {}
    for loader, versions in TARGETS.items():
        for game in versions:
            target = f"{loader}-{game}"
            chera = ROOT/"dist"/f"chera-{target}-{VERSION}.jar"
            mhera = args.libs/f"mhera-{target}-{VERSION}.jar"
            wiki = args.wiki/"src"/loader/game/"build/libs"/f"wikiera-{target}-{VERSION}.jar"
            check(digest(chera.name, chera.read_bytes()) in (chera.parent/"SHA256SUMS").read_text(), chera)
            for extra in (None, wiki):
                path = bundle(target, mhera, chera, extra)
                sums[path.parent] = sums.get(path.parent, "") + digest(path.name, path.read_bytes())
                print(path.name)
    for directory, hashes in sums.items():
        (directory/"SHA256SUMS").write_text(hashes, encoding="utf8")


if __name__ == "__main__":
    main()
