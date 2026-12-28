# 自定义加工机型

机型使用现有的催化反应池作机架。数据包作者可以决定槽位、图标、名称、催化槽和温压控制，给每种机型配置独立的工艺。世界中的方块仍为 `chera:catalytic_pool`，管线方向、机电权限、储电和掉落沿用该方块。数据包无需在游戏运行时注册新方块。

## 在生存模式试用

1. 加载与游戏版本一致的 `fieldwork` 示例包，合成并放置催化反应池。清空物品栏、所有储罐、催化槽、升级件和电池槽，结束当前批次。
2. 主手拿机电纪元的高级电路板（`mhera:advanced_circuit`），直接右击机架。每次切换到按完整 ID 排序的下一种机型，末尾回到催化反应池。电路板可重复使用。只有具备建造和配置权限的玩家才能切换。
3. 切换到“淘洗分析台”后，空手打开面板。放入两份沙子、一份泥土和 1,000 mB 水。独立催化槽放一块燧石。以 16 FE/t 运行 80 刻，消耗 1,280 FE，得到一个黏土球、一份沙砾和 750 mB 回收水。燧石可以继续使用。
4. 输出槽和输出罐支持自动提取。面板左上角的机型名称可悬停查看完整 ID 及改装方法。没有加载额外机型时，原催化反应池的操作不变。

## 两份数据文件

[机型文件](../examples/fieldwork/data/fieldwork/chera/machines/assay_station.json) 的相对路径是 `data/fieldwork/chera/machines/assay_station.json`，因此机型 ID 为 `fieldwork:assay_station`。同一命名空间可建立多个机型，也支持子目录。内置机型仍使用原短名，例如 `slow_mill`。内置机型及其槽位由模组定义。

[配套工艺](../examples/fieldwork/data/fieldwork/chera/processes/assay_sand.json) 位于 `data/fieldwork/chera/processes/assay_sand.json`，其中的 `machine` 填写机型完整 ID。一个机型可配多条工艺。需要同时移除机型和工艺时，应在同一轮重载中撤下或禁用引用它的工艺。

| 机型字段 | 默认值 | 含义 |
| --- | --- | --- |
| `input_items`、`output_items` | 0 | 每侧 0 至 6 个固体槽，按输入和输出分别计算。 |
| `input_fluids`、`output_fluids` | 0 | 每侧 0 至 4 个流体槽，每槽 8,000 mB。 |
| `catalyst` | `false` | 提供独立的单件催化槽。可用催化剂由当前工艺确定，不占用固体槽。 |
| `controls` | `false` | 提供温压控制，供设置了 `heat` 或 `pressure` 的工艺使用。 |
| `expandable` | `false` | 默认所有声明的槽位都可用。开启时，每侧超过 4 个固体槽的部分需物品托盘升级，超过 2 个流体槽的部分需流体罐扩展升级。只显示用得上的升级槽。 |
| `icon` | `chera:catalytic_pool` | 已注册物品的完整 ID。 |
| `name` | 机型完整 ID | 客户端没有对应翻译时显示的名称，最多 160 个字符。 |
| `translation` | `machine.命名空间.路径` | 资源包语言文件里的翻译键。路径中的斜杠转为点。 |
| `required_mods` | 无 | 数据包中的可选前置模组列表。需要其他附属时，为对应工艺也声明依赖。 |

输入和输出各至少有一个物料槽。催化槽、电池槽和升级槽不计入物料槽。工艺的物料种类、堆叠容量和控制需求必须适用于机型。无效定义会使本次更新失败，原先可用的整套配置仍然有效。

## Java 附属注册

使用 `com.chemiera.chera.api.Gameplay`、`com.chemiera.chera.data.Catalog.Part` 和 `com.chemiera.chera.data.Catalog.Process`。在附属注册阶段或服务端主线程内一次提交同一提供者的机型和工艺。示例使用 `samplelab`，发布时请换成自己的命名空间。

```java
Gameplay.configure("samplelab", (rules, recipes) -> {
    rules.set("machines", "samplelab:sieve", Map.of(
        "input_items", 1, "output_items", 2,
        "icon", "minecraft:gravel", "name", "砾石筛"));
    recipes.add(new Process(
        "sift", "samplelab:sieve",
        List.of(new Part("minecraft:gravel", 2, 10000)), List.of(),
        List.of(new Part("minecraft:sand", 1, 10000),
                new Part("minecraft:flint", 1, 1250)), List.of(),
        "", 80, 16, 0, 0, "mineral", "", "筛出沙子，偶尔筛出燧石。", false));
});
```

`Gameplay.current().machines()` 提供机型表，`MachineLayout.of(id)` 查询当前有效槽位。保留的配置对象是快照，规则重载后应重新查询。附属可通过 `ProcessNode.configureMachine(player, id)` 请求改装，服务器仍会校验距离、权限、手持电路板和库存。自动化端口按当前布局排列，重载或改装时会通知缓存失效。使用面向该侧的端口索引，勿把工具内部的催化剂槽号当成管线索引。

## 旧档和热重载

旧存档没有机型字段时沿用原方块。改装后保存完整机型 ID 和槽位布局。机型被移除、变更会遮住已有物料，或运行中缩减槽位或移除控制功能时，控制器先停机，保留原面板、物品、流体、已付费用和当批随机种子。只增加槽位且工艺不变时可以继续。待恢复时按工艺 ID、执行参数及催化剂规则再次核验。执行条件已经改变的旧进度不能用于结算新工艺。

恢复原定义即可继续仍然有效的工作。也可以暂停后取消当批，从原面板取回物品，用空容器点击储罐取出流体，并拆下升级件。缩减后的布局能容纳所有库存后自动启用。若机型已移除，清空后用高级电路板切回原机架。已消耗的 FE 不返还。机型变化会让旧面板失效，重新打开即可查看新布局。
