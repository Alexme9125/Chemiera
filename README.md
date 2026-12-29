<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> 化工纪元 (Chemiera)</h1>

**简体中文** · [English](README.en.md)

![化工纪元 (Chemiera) 项目封面](assets/brand/cover.jpg)

> `main` 分支维护 4.x。化工纪元会改变机电纪元的部分配方。给已有工厂加装前，请先备份存档，在相同 Minecraft 版本和加载器的副本上检查[受影响的生产线](docs/LINKAGE.md)和[旧库存](docs/LEGACY.md)。

化工纪元（Chemiera，模组 ID 为 `chera`）是[机电纪元](https://github.com/Alexme9125/Machinera)的工业化学附属模组。第一台热解炉可以把小麦加工成草木灰和木炭。草木灰能直接配肥，也能经浸取和过滤后结晶制成碳酸钾。矿场可以回收母液和尾矿中的金属，炼油厂则能给挖掘机和推土机供应燃料，也供盾构机与压路机使用。

## 游戏画廊

以下画面来自 NeoForge 1.21.1 的测试世界。点击图片可查看原图。

<table>
  <tr>
    <td align="center">
      <a href="docs/screenshots/fleet.png"><img src="docs/screenshots/fleet.png" alt="工程机械与生产设备" width="260"></a><br>
      工程机械与生产设备
    </td>
    <td align="center">
      <a href="docs/screenshots/synthesis.png"><img src="docs/screenshots/synthesis.png" alt="催化反应池合成氨" width="260"></a><br>
      催化反应池合成氨
    </td>
    <td align="center">
      <a href="docs/screenshots/battery.png"><img src="docs/screenshots/battery.png" alt="百科纪元中的高级充电电池" width="260"></a><br>
      百科纪元中的高级充电电池
    </td>
  </tr>
</table>

[机器工作动画](docs/screenshots/machine-showcase.gif) · [工程机械动作预览](docs/earthworks.gif) · [工艺原理](docs/screenshots/reaction.png) · [机电纪元配方变化](docs/screenshots/linkage.png)

## 下载与安装

按 Minecraft 版本和加载器下载一份[机电纪元 4.2.0](https://github.com/Alexme9125/Machinera/releases/tag/v4.2.0)和下表中对应的化工纪元 JAR，一起放入游戏实例的 `mods/` 目录。多人游戏时，客户端和服务端请使用同一组文件。

| Minecraft | 加载器 | Java | 构建产物 |
| --- | --- | ---: | --- |
| 1.19.2 | Forge 43.5.0 | 17 | [chera-forge-1.19.2-4.2.0.jar](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/chera-forge-1.19.2-4.2.0.jar) |
| 1.20.1 | Forge 47.4.28 | 17 | [chera-forge-1.20.1-4.2.0.jar](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/chera-forge-1.20.1-4.2.0.jar) |
| 1.21.1 | NeoForge 21.1.265 | 21 | [chera-neoforge-1.21.1-4.2.0.jar](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/chera-neoforge-1.21.1-4.2.0.jar) |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | [chera-neoforge-26.1.2-4.2.0.jar](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/chera-neoforge-26.1.2-4.2.0.jar) |
| 26.2 | NeoForge 26.2.0.95 | 25 | [chera-neoforge-26.2-4.2.0.jar](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/chera-neoforge-26.2-4.2.0.jar) |

[4.2.0 更新说明](https://github.com/Alexme9125/Chemiera/releases/tag/v4.2.0) · [SHA-256 校验文件](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/SHA256SUMS.txt)

已有工厂的高炉、反应池和电池生产线可能需要改线。机电纪元早期构建包缺少重新选择配方的按钮时，请按[老工厂开机说明](docs/LINKAGE.md)处理。新矿脉在新生成的区块里出现，旧区块也能勘探石油。

## 矿石开采

12 种矿石都有深层方块。普通开采的矿石可以和同种浅层矿石堆叠，精准采集会保留深层方块。两种方块都能直接用于原有配方。各矿种的生成高度见[生产指南](docs/PROCESS.md#第一批矿和第一炉铝)。

## 开始生产

1. 在工作台四角放铁板，上排中间放电路板，中排依次放玻璃、基础机壳、玻璃，下排中间放熔炉，合成热解炉。
2. 在热解炉旁放一台火力发电机，往发电机里放一块煤。向热解炉放入四份小麦，流体口留空。以 24 FE/t 运行 160 刻，得到两份草木灰和一块木炭。
3. 将一份草木灰和一份骨粉合成三份机电纪元肥料。想继续做钾肥，可把两份草木灰和 500 mB 水送进搅拌溶解仓。

机器会自动匹配配方。点击进度箭头或产物栏可[选定工艺](docs/screenshots/recipes.png)，鼠标指向“原料”或“产物”能看每批完整用量。安装百科纪元后，按 `H` 进入“化工纪元”，即可根据生产目标、设备或物料查询工艺。机电纪元分区里的[高炉](docs/screenshots/blast-furnace.png)和[高级充电电池](docs/screenshots/battery.png)等词条也会列出变动后的做法。

[后工业生存试玩指南](docs/SURVIVAL.md) · [生产指南](docs/PROCESS.md) · [机器界面与百科](docs/WIKIERA.md) · [完整工艺表](spec/processes.tsv) · [工艺和物料变动](docs/LINKAGE.md)

## 纪元（Era）模组生态

| 模组 | 依赖关系 | 玩法与联动 |
| --- | --- | --- |
| [机电纪元 (Machinera)](https://github.com/Alexme9125/Machinera) | 必需 | 提供 FE 电网、加工设备和工业材料。化工纪元会调整炼钢、电池和电路板等工艺 |
| [百科纪元 (Wikiera)](https://github.com/Alexme9125/Wikiera) | 可选 | 可查阅 12 条生产路线与设备用法，查看配方、反应原理及机电纪元调整后的生产工序 |
| [环保纪元 (Ecolera)](https://github.com/Alexme9125/Ecolera) | 可选 | 在 271 道基础工艺以外，增加 12 道涉及天然气、水煤气和培养液等原料的工艺 |

配方查看器可选用 [JEI](docs/LIVE_JEI.md) 或 [EMI](docs/LIVE_EMI.md)。早期测试包中的独立工艺手册已移除。旧存档可能提示物品缺失，原有手册不会自动换成《纪元百科全书》。

## 开源协议与声明

- 源代码采用 LGPL-3.0-only 许可（[LICENSE](LICENSE) · [COPYING](COPYING)）。
- 原创游戏美术、模型、项目图标与封面采用 CC BY-SA 4.0 许可（[LICENSE-ASSETS](LICENSE-ASSETS) · [素材来源清单](assets/SOURCES.md)）。
- 游戏截图中的第三方内容归各自权利人所有。署名与声明见 [NOTICE.md](NOTICE.md)。

## 参与开发与源码构建

[提交问题](https://github.com/Alexme9125/Chemiera/issues/new) · [提交 Pull Request](https://github.com/Alexme9125/Chemiera/compare) · [工艺扩展](docs/ADDON_INTEGRATION.md) · [玩法扩展](docs/GAMEPLAY_RULES.md) · [物品与流体标签](docs/MATERIAL_TAGS.md) · [验证记录](docs/VALIDATION.md)

反馈问题时请附上 Minecraft、加载器和相关模组的版本，并写明复现步骤与实际结果。

五个目标平台共用 Gradle 9.2.1。请准备 JDK 17、21 和 25，另需 Python 3.9 或更高版本及 Pillow。Windows 下请使用 `gradlew.bat`。

1. 将机电纪元 4.2.0 的五个发行 JAR 放入仓库根目录的 `.mhera-libs/`。
2. 在[百科纪元 4.2.0 源码](https://github.com/Alexme9125/Wikiera/tree/v4.2.0)中执行 `./gradlew :common:jar`，将 `src/common/build/libs/common-4.2.0.jar` 复制到化工纪元的 `.mhera-libs/` 并命名为 `wikiera-common-4.2.0.jar`。这个库仅用于编译。
3. 在化工纪元根目录执行以下命令。成品和校验文件输出到 `dist/`，不含其他模组。

```sh
python3 -B tools/chemistry/generate.py
./gradlew spotlessApply check
./gradlew build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar
python3 -B tools/verify.py --dist
python3 -B tools/verify_tags.py --dist dist --index docs/material-tags.tsv
```

改动纹理后，先运行 `./gradlew :neoforge:1.21.1:generateChemieraResources`，检查资源，再用 `python3 -B tools/verify.py --assets --update` 更新素材清单。
