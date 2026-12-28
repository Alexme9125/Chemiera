# 化工纪元工艺扩展指南

调整现有机器的原料、产物、耗时、能耗和反应条件，可以直接用世界数据包。需要按模组配置生成多条工艺，或从自动化控制器查询、选定工艺时，使用 [ChemieraApi](../src/common/src/main/java/com/chemiera/chera/api/ChemieraApi.java)。两种方式都使用机器本身的配方匹配、库存、供电和存档逻辑，无需自行混入控制器。

接口随化工纪元 4.1.0 发布。使用早期同名测试包时，请按 [SHA-256](https://github.com/Alexme9125/Chemiera/releases/download/v4.1.0/SHA256SUMS.txt) 核对客户端和服务端的文件。只需给服务器或单人世界安装数据包，所用物品、流体所属的内容模组则应在两端安装。

[新增机型与槽位](MACHINE_RULES.md) · [催化剂磨损与再生](GAMEPLAY_RULES.md) · [工程车和油田](VEHICLE_AND_OIL_RULES.md) · [原料标签](MATERIAL_TAGS.md)

## 先跑一个例子

1. 在仓库根目录执行 `python3 -B tools/process_pack.py examples/stoneworks --out dist/datapacks`，把 [Stoneworks 示例](../examples/stoneworks) 打包。从 `dist/datapacks/` 选与游戏版本相同的一个 `stoneworks-*.zip`，原样放到测试世界的 `datapacks` 目录。打开世界或在服务器上执行 `/reload`。用 `/datapack list enabled` 检查是否启用。已经停用过的包可用 `/datapack enable` 加上补全给出的包名启用。
2. 让慢速研磨机加工一份圆石。每批消耗 16 FE/t，运行 120 刻，得到一份沙砾，有 12.5% 的概率多得一份。再放入木炭，每批应为 60 刻。
3. 停用该包并重载。圆石工艺消失，木炭工艺恢复为每批 80 刻。如果移除工艺时机器正在运行，需要重新选方。先在测试存档验证再改正式工厂。

[查看示例源码](../examples/stoneworks/data/) · [新增圆石工艺](../examples/stoneworks/data/stoneworks/chera/processes/milling/stone.json) · [覆盖木炭工艺](../examples/stoneworks/data/chera/chera/processes/charcoal_milling.json)

### 从内置工艺开始修改

在项目根目录运行下列命令。第一条导出两份可编辑的定义，另写一份停用干海带热解的文件。导出工具不会覆盖已有 JSON。编辑完成后再运行第二条。

```sh
python3 tools/process_pack.py my-pack --export charcoal_milling --export cobalt_precipitation --disable kelp_pyrolysis
python3 tools/process_pack.py my-pack --out dist/datapacks --version 1.21.1
```

省略 `--version` 可一次生成五个版本的 ZIP。打包工具写入对应的 `pack.mcmeta`，收录工艺、玩法规则和物品、方块、流体标签 JSON。可从[内置工艺表](../spec/processes.tsv)第一列查找可导出的 ID。导出保留概率副产物和环保纪元依赖条件。先用 `--export`，再在 JSON 中调整数值，可以避免漏写原配方的副产物。

## 文件结构与优先级

文件路径为 `data/<命名空间>/chera/processes/<路径>.json`，使用 UTF-8。文件名和相对目录决定 ID。无需填写 `id` 或 `type` 顶层字段。

- `data/stoneworks/chera/processes/milling/stone.json` 定义 `stoneworks:milling/stone`。
- `data/chera/chera/processes/charcoal_milling.json` 完整覆盖 `chera:charcoal_milling`。这里连续两个 `chera` 分别是命名空间和资源目录。内置配方仍用原短名存档。
- 同一路径的文件按原版资源包优先级取一份。高优先级文件提供完整定义，字段不会逐层合并。只写 `{"disabled": true}` 可停用该 ID。删除文件、撤销数据包并重载，会重新读取下一层定义。
- 可加 `"required_mods": ["ecera"]`。任一依赖缺失时跳过这份操作，保留 Java 或内置定义。同一路径的低优先级 JSON 已被资源管理器遮盖。停用文件也可带这一条件。
- Java 附属先提供默认值，世界数据包最后决定增删。机器、百科纪元和查看器的数据源使用生效目录。服务端同步成功后，客户端按新目录查询。如果机型与槽位布局没变，机器的配方列表会在原菜单刷新。改装或更换布局后需重新打开菜单查看新槽位。百科纪元、[JEI](LIVE_JEI.md) 与 [EMI](LIVE_EMI.md) 按工艺 ID 更新正在显示的内容，不改写查看器的收藏文件。

```json
{
  "machine": "slow_mill",
  "group": "mineral",
  "items_in": [{"id": "minecraft:cobblestone", "amount": 1}],
  "items_out": [{"id": "minecraft:gravel", "amount": 1, "bonus": 1, "bonus_chance": 1250}],
  "ticks": 120,
  "fe_per_tick": 16,
  "note": "每批得到一份沙砾，有 12.5% 的概率多得一份。"
}
```

| 字段 | 范围和含义 |
| --- | --- |
| `machine` | 填写下表中的内置机器短名，或 [自定义机型](MACHINE_RULES.md)的完整 ID |
| `ticks`、`fe_per_tick` | 必填整数。用时 1 至 1,000,000 刻，基础功率 0 至 1,000,000 FE/t |
| `items_in`、`items_out` | 每项为 `id` 和 `amount`，每种物品 1 至 64 件。按物品实际堆叠上限核算所需槽数 |
| `fluids_in`、`fluids_out` | 每种流体 1 至 8,000 mB。每一侧每种流体最多出现一次 |
| `chance` | 仅用于物品输出。万分比 1 至 10,000，省略即必出。单独使用时，未命中就不产出该物品 |
| `bonus`、`bonus_chance` | 仅用于必出的物品。两项一起指定额外数量和万分比，例如 `1` 和 `1250`。单项总数最多 64，机器开工时为最高可能产量留出空间 |
| `catalyst` | 催化反应池及开启独立催化槽的机型可用，填写物品 ID。普通催化剂可重复使用，化工纪元内置高级催化剂沿用失活规则 |
| `heat`、`pressure` | 各为 0 至 3。0 表示不指定该条件。催化反应池及开启温压控制的机型可设置非零值 |
| `group` | 百科分类，默认 `inorganic`。可用 `biomass`、`salts`、`inorganic`、`nitrogen`、`aluminium`、`mineral`、`specialty`、`coal`、`oils`、`petroleum`、`organic`、`polymer`、`electronics` |
| `equation`、`note` | 可选的展示方程式与说明，上限分别为 512 和 1,024 个 Java 字符。配平和数值平衡由扩展作者核对 |

每批至少有一种输入和一种输出，未用的数组可以省略。每个数组内的 ID 需唯一。物品和流体的输入可以用 `{"tag": "命名空间:标签", "amount": 1}` 或在 `id` 中使用 `#命名空间:标签`。[标签示例](MATERIAL_TAGS.md)给出游戏版本对应的目录。输出和催化剂使用完整注册 ID，暂不支持物品组件匹配或自定义脚本。服务器会拒绝多余字段、未知物料、越界数量及超出槽位的工艺。单个文件最多 64 KiB，最多读取 2,048 份工艺文件。生效目录含内置和附属工艺，总计最多 2,048 条，编码后最多 8 MiB。

| 机器短名 | 输入物品槽 / 流体罐 | 输出物品槽 / 流体罐 |
| --- | --- | --- |
| `pyrolyzer` | 1 / 1 | 4 / 2 |
| `molten_electrolyzer` | 1 / 1 | 4 / 4 |
| `dissolver`、`freezer` | 1 / 1 | 1 / 1 |
| `slow_mill`、`polymer_press` | 1 / 0 | 1 / 0 |
| `crystallizer`、`filter` | 0 / 1 | 1 / 1 |
| `vacuum_still`、`distillation_tower` | 0 / 1 | 0 / 3 |
| `catalytic_pool` | 4 / 2，可升至 6 / 3 | 4 / 2，可升至 6 / 3 |

催化剂另占一槽。用到额外物品槽需要托盘升级件，用到第三个流体罐需要扩容升级件。钻井机和抽油机操作油藏，不接受这种工艺。

### 输入标签的匹配

服务端读入已绑定的原生标签，归并旧机电兼容物料，并把流动体映射到源流体。每条输入允许任选一种成员，整笔数量需要由同一种物料提供。每份文件最多展开 512 种组合。展开后第一种工艺保留原 ID，其他组合附加由投入物料确定的路径。避免用同一物料同时充当两个独立输入。空标签会使本次加载失败，给选装模组的输入声明 `required_mods` 可以避免缺少该模组时产生空标签。

## Java 附属

用对应版本的化工纪元作为编译依赖，运行时由模组加载器加载。可选联动请先检查 `chera` 已安装，再加载引用下列类的联动代码。示例只依赖 Java 17 和化工纪元公共层，安装到模组初始化流程后调用一次 `Stoneworks.register()` 即可。

```java
import com.chemiera.chera.api.ChemieraApi;
import com.chemiera.chera.data.Catalog;
import java.util.List;

public final class Stoneworks {
    public static void register() {
        ChemieraApi.configure("stoneworks", r -> r.add(new Catalog.Process(
                "milling/stone", "slow_mill",
                List.of(new Catalog.Part("minecraft:cobblestone", 1, 10000)), List.of(),
                List.of(new Catalog.Part("minecraft:gravel", 1, 10000, 1, 1250)), List.of(),
                "", 120, 16, 0, 0, "mineral", "", "圆石研磨", false)));
    }
}
```

- `configure(owner, writer)` 一次提交这个附属的全部变更。再次调用会替换该附属上一批定义。`ChemieraApi.configure("stoneworks", r -> {})` 撤回该附属整层。运行中更新请在逻辑服务端主线程执行。世界关闭只清除该世界的数据包层，按世界生成的 Java 规则需要由附属自行撤回。
- `r.add(process)` 将短名放入自身命名空间，也接受自身完整 ID。`r.replace(process)` 要求目标已存在，使用目标 ID，例如 `chera:charcoal_milling`。`r.disable("chera:kelp_pyrolysis")` 停用已有默认项。一个 ID 只可改一次。两个附属同时修订同一默认项会拒绝冲突提交，先前的生效目录保持不变。依赖别的附属新增的 ID 时，需在它注册后再提交。
- `Catalog.Process` 的最后一个布尔参数表示是否要求环保纪元。`Catalog.Part` 的五个参数依次为 ID、数量、基础万分比、额外数量和额外万分比。普通输入使用三个参数，第三个传 `10000`。
- `ChemieraApi.process("stoneworks:milling/stone")` 按 ID 查询，缺失时返回 `null`。`processes()` 返回完整的不可变列表。`forMachine("slow_mill")` 返回自动匹配的顺序，先考虑输入种类和催化剂合计较多的配方。更新后重新查询，避免长期保存旧列表的序号。
- [ProcessNode](../src/minecraft/shared/src/main/java/com/chemiera/chera/machine/ProcessNode.java) 公开 `selectedProcessId()` 和 `selectProcess(id)`。后者只接受逻辑服务端主线程操作，返回是否成功。传入空字符串恢复自动选方。调用方负责核对操作者身份和设备访问权限。不要直接把客户端提供的坐标或 ID 交给控制器。

## 重载与旧工厂

工艺文件全部解析、校验成功后才替换生效目录。当工艺定义有误时，先根据日志中的包名、路径或工艺 ID 修正文件再重载。首次开服遇到无效包时可能无法启动。NeoForge 26.x 在初次开服时等物品组件就绪后检查堆叠上限。

仅修改百科分类、说明和方程式可沿用在途进度。改变原料、产物、概率、耗时、功率、反应条件、催化剂或机型时，机器会停止不相容的旧批次。已花的电力不退，库存保留，旧进度不能换领新产物。检查物料和输出口后，重新选方或切回自动模式。

机型、油田、工程车和高级催化剂可经 [Gameplay 和世界数据包](GAMEPLAY_RULES.md) 调整。机电纪元自己的工业配方和燃料登记仍走对应接口。数据包不能凭空注册物品或为任意流体设定发电值。

[扩展审查](EXTENSION_REVIEW.md) · [兼容混入](MIXIN_AUDIT.md) · [多人同步](PROCESS_SYNC.md) · [跨版本测试](tests/extensions.md)
