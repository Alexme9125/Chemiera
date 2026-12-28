# 化工纪元玩法扩展

可以在同一个数据包里定义机器、加工配方、催化剂和油田恢复方式，也可以调整现有工程车的作业参数。附属模组可以在启动或运行时提供同样的规则，并为工程机械登记作业许可回调。所有这些扩展都通过普通注册、服务端事件和现有的游戏对象实现。

[工艺与槽位字段](ADDON_INTEGRATION.md) · [机型改装](MACHINE_RULES.md) · [工程车和油田](VEHICLE_AND_OIL_RULES.md) · [物品和流体标签](MATERIAL_TAGS.md) · [多人同步](PROCESS_SYNC.md) · [测试记录](tests/gameplay.md)

## 在测试世界试用

在仓库根目录执行 `python3 -B tools/process_pack.py examples/fieldwork --out dist/datapacks`，把 [Fieldwork 示例](../examples/fieldwork) 打包。从 `dist/datapacks/` 中选取与游戏版本相同的 `fieldwork-*.zip`，原样放到世界的 `datapacks` 目录。用 `/datapack list enabled` 检查启用状态，必要时用 `/datapack enable` 加上补全给出的包名启用。修改文件后执行 `/reload`。可同时使用原有的 `stoneworks` 示例。

| 想试的玩法 | 操作和预期结果 |
| --- | --- |
| [淘洗分析台](../examples/fieldwork/data/fieldwork/chera/machines/assay_station.json) | 清空闲置的催化反应池，主手持机电纪元高级电路板右击改装。装入燧石、沙子和水。每批得到黏土球和沙砾，回收 750 mB 水。机型有两个物品输入槽、三个输出槽、进出各一个流体罐和独立催化槽 |
| [湿磨石料](../examples/fieldwork/data/fieldwork/chera/processes/tumble_stone.json) | 在普通催化反应池放入铁粒，供给石头或圆石及水。用推荐档处理两批，铁粒变为氧化铁。取出氧化铁，与 150 mB 氢气一起送入热解炉，可回收一颗铁粒和 150 mB 水 |
| [推土机](../examples/fieldwork/data/chera/chera/vehicles/bulldozer.json) | 作业宽度调整为五格，工作间隔三刻。仍由玩家驾驶，作业要通过方块和领地权限检查 |
| [油田恢复](../examples/fieldwork/data/fieldwork/chera/recovery/brine.json) | 油田当前储量抽空后，投入两个黏土球和 500 mB 水。连续供给 32 FE/t 共 20 刻，恢复初始储量的 25%。同一油田只能成功一次 |

停用并重新加载后，示例添加的工艺和标签消失。改装机先停机，原有槽位和库存留在机器里。恢复原定义可接着处理相容的批次。也可以暂停、取消在途批次、清空槽位和储罐后用高级电路板切回催化反应池。油田记得已经用过的恢复方式。

## 资源路径与加载顺序

| 数据目录 | 键的含义 |
| --- | --- |
| `data/<命名空间>/chera/machines/<路径>.json` | 新机型 ID。使用催化反应池作机架 |
| `data/<命名空间>/chera/processes/<路径>.json` | 工艺 ID。`machine` 可引用本包新定义的机型 |
| `data/<命名空间>/chera/catalysts/<路径>.json` | 活性催化剂物品的注册 ID |
| `data/<命名空间>/chera/vehicles/<路径>.json` | 现有工程车 ID |
| `data/<命名空间>/chera/recovery/<路径>.json` | 恢复方式的永久 ID，会随油田保存 |

同名文件遵循原版数据包优先级。每个文件是完整定义，未写字段取该规则的默认值。先应用内置规则，再应用 Java 提供者，最后应用世界数据包。一条规则可加 `"required_mods": ["ecera"]` 指定所需模组。只写 `{"disabled": true}` 可停用一个 ID。停用机型时也应停用仍引用它的工艺。停用催化剂的磨损规则会使它成为普通永久催化剂。

工艺和对应规则一起校验。错误的物品、空输入标签、无效布局、冲突或越界会拒绝本次更新，保留之前的化工目录。初次开服遇到无效包，请先根据日志修正文件。加载规则上限为 512 条变更，每条最多 48 个字段，单文件 64 KiB，化工工艺和玩法定义源文件合计 16 MiB。含标签展开的生效工艺总计最多 2,048 条，规则与工艺的网络正文合计最多 8 MiB。

## 催化剂的寿命和再生

[示例规则](../examples/fieldwork/data/minecraft/chera/catalysts/iron_nugget.json)放在 `data/minecraft/chera/catalysts/iron_nugget.json`，对应 `minecraft:iron_nugget`。附属模组可以选用任意已注册且可放进独立催化槽的物品。未登记磨损规则的催化剂始终可用。

```json
{
  "life": 2,
  "wear": 1,
  "extra_wear": 1,
  "minimum_efficiency": 60,
  "spent": "chera:iron_oxide",
  "regeneration": "fieldwork:restore_iron"
}
```

| 字段 | 默认值 | 用途 |
| --- | --- | --- |
| `life` | 128 | 总耐用度，1 至 1,000,000 |
| `wear` | 1 | 每完成一批扣除的耐用度，1 至 `life`。中途断电、满仓、暂停均不扣 |
| `extra_wear` | 0 | 温度、压力每高出各自的推荐档一级，额外扣除的耐用度，0 至 `life`。自动档及未指定条件不增加磨损 |
| `minimum_efficiency` | 75 | 活性低于一半后反应逐渐变慢。最低效率可设为 25 至 100，单位为百分比 |
| `spent` | 新增规则必填 | 失活后原槽中的替代物品，可由管道取出。不能与活性物品相同，也不能由多条规则共用 |
| `regeneration` | 可选 | 指向一条[再生工艺](../examples/fieldwork/data/fieldwork/chera/processes/restore_iron.json)。百科纪元和机器配方提示会显示可用的再生设备和耗时 |

再生按普通工艺执行。将 `spent` 指定的物品列入 `items_in`，把活性物品列入必出的 `items_out`。可自由指定设备、辅助原料、副产物和能耗，工艺成功结算后产出新物品。只写工艺 ID 不会自动生成配方。未提供对应工艺或停用该工艺时，提示中不显示再生路线。覆盖内置三种高级催化剂时可以只写寿命，保留原有失活物品和再生工艺。

磨损值跟随物品保存。更换规则时，不相容的在途工艺会停机，保留库存和催化剂，已花的 FE 不返还。若缩短寿命后现有磨损已达上限，控制器再次检查该催化剂时会转换为失活物品。

## Java 接入

使用 [Gameplay](../src/common/src/main/java/com/chemiera/chera/api/Gameplay.java) 注册规则。`Gameplay.configure(owner, rules -> …)` 整批替换该提供者的规则，保留其工艺。`Gameplay.configure(owner, (rules, recipes) -> …)` 同时提交规则和工艺。后者适合声明新机型和引用该机型的工艺。运行时更新请在逻辑服务端主线程进行。

```java
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import java.util.List;
import java.util.Map;

public final class OreLab {
    public static void register() {
        Gameplay.configure("orelab", (rules, recipes) -> {
            rules.set("catalysts", "minecraft:iron_nugget", Map.of(
                "life", 32, "spent", "chera:iron_oxide", "regeneration", "orelab:restore"));
            recipes.add(new Process(
                "restore", "pyrolyzer",
                List.of(new Part("chera:iron_oxide", 1, 10000)),
                List.of(new Part("mhera:hydrogen", 150, 10000)),
                List.of(new Part("minecraft:iron_nugget", 1, 10000)),
                List.of(new Part("minecraft:water", 150, 10000)),
                "", 60, 32, 0, 0, "mineral", "Fe₂O₃ + 3H₂ → 2Fe + 3H₂O", "铁粒再生", false));
        });
    }
}
```

- `rules.set` 支持完整 ID，未加命名空间时使用提供者 ID。用 `rules.disable(folder, id)` 停用规则。两个 Java 提供者修改同一条规则时会拒绝冲突。把同一提供者的全部规则集中提交。
- `Gameplay.current()` 返回不可变快照。通过 `machines()`、`vehicles()`、`recovery()`、`catalysts()` 读取当前目录。跨重载重新查询，勿长期使用旧的机器序号。
- 用 `Gameplay.configure("orelab", (rules, recipes) -> {})` 撤回该提供者的全部规则与工艺。Java 注册随模组存续，世界数据包随该世界卸载。
- 数据包可调整现有逻辑和注册物料。新增方块或实体注册、全新的车辆运动方式需要额外的 Java 实现。

```sh
python3 tools/process_pack.py examples/fieldwork --out dist/datapacks
```

该命令从通用目录生成五个版本。编写标签时使用单数 `tags/item` 和 `tags/fluid`，打包器会为两个 Forge 版本转换目录。服务器或单人世界安装 ZIP 即可。多人客户端仍须安装与服务端一致的模组及使用的内容依赖。
