# 工程机械和油田恢复规则

在世界数据包中可以调整四种工程机械，也可以新增或修改油田恢复方式。改完执行 `/reload`，在线玩家会收到当前生效的规则。多人共用同一油田的储量和恢复记录。车辆的行驶、施工、扣料与耗能由服务器判定。

[示例包 fieldwork](../examples/fieldwork/data) 把推土机的作业宽度扩大到五格，并加入一种要同时投入黏土球和水的恢复方式。可在仓库根目录为相应游戏版本生成 ZIP，再将它放入世界的 `datapacks` 目录。

```sh
python3 tools/process_pack.py examples/fieldwork --version 1.21.1 --out build/packs
```

## 工程机械

用 `data/chera/chera/vehicles/<车辆名>.json` 修改一款车。第一个 `chera` 是车辆所属命名空间，第二个是化工纪元读取规则的目录。这里支持四种已注册的车辆。规则文件不会注册新实体或改变车辆碰撞箱。

| 车辆 | 文件名 | 基础速度（格/刻） | 每次作业耗能（FE） | 作业间隔（刻） |
| --- | --- | ---: | ---: | ---: |
| 盾构机 | `tunnel_borer.json` | 0.070 | 1,800 | 3 |
| 推土机 | `bulldozer.json` | 0.126 | 700 | 2 |
| 挖掘机 | `excavator.json` | 0.105 | 1,050 | 8 |
| 压路机 | `road_roller.json` | 0.161 | 500 | 2 |

[推土机示例](../examples/fieldwork/data/chera/chera/vehicles/bulldozer.json) 保留原来的动力和辅助模式，只改四项参数。

```json
{
  "speed": 0.15,
  "work_fe": 450,
  "interval": 3,
  "radius": 2
}
```

| 字段 | 范围和默认值 | 效果 |
| --- | --- | --- |
| `speed` | 0.01 至 0.30，默认见上表 | 前进时的目标速度。倒车为 65%，高性能燃油仍有 15% 的速度加成。 |
| `work_fe` | 1 至 1,000,000，默认见上表 | 成功改变一格或卸下一批货物后支付的基础能量。 |
| `move_fe`、`turn_fe` | 各为 1 至 1,000,000，默认 36、24 | 实际移动、转向时每刻分别支付。 |
| `interval` | 1 至 200，默认见上表 | 两次成功作业之间的最小间隔。高性能燃油减少 1 刻，最低 1 刻。 |
| `fuel_efficiency`、`electric_efficiency` | 各为 25 至 400，默认 100 | 对应动力的效率百分数。每笔费用按基础能量 × 100 ÷ 效率向上取整。 |
| `radius` | 盾构机 1 至 3，推土机、压路机 0 至 3，默认 1 | 作业宽度为半径的两倍加一格。盾构机开同宽同高的方形隧道，衬砌模式再向外增加一圈。 |
| `reach` | 挖掘机专用，2.5 至 6.5，默认 3.5 | 中档臂长，单位为格。驾驶员还可上下各调两档，每档 0.65 格。 |
| `assist`、`auxiliary` | 布尔值，默认均为 `true` | 分别允许驾驶辅助和第二作业模式。 |
| `combustion`、`electric` | 布尔值，默认均为 `true` | 分别允许燃油和电驱动，至少保留一种。仅允许电驱动时，新车先装动力改装套件再充电。 |

要停用整款车辆，请将文件写为 `{"disabled":true}`。已有车辆会停车，仍可卸货、回收燃料和拆车。禁用或更换规则不会折算已存的油量、电量或驾驶员的货物。油箱仍为 16,000 mB，电池为 4,000,000 FE。改电驱前先用空桶或机电纪元流体单元收回剩余燃料。

车辆始终需要驾驶员输入。增大作业范围后，一次成功动作仍只处理一格，挖掘机遇到障碍物时优先处理近处表面。规则不能越过区块加载、世界边界、建造权限、容器保护、领地事件或货仓容量检查。

## 油田恢复

油田按主世界 128 × 128 格区域划分。抽空后，在任一已钻好的井位上给抽油机供应恢复材料和电力。同一时刻整片油田只让一口井施工。断电或缺料时不扣材料，完成时一次性扣除所需物品和流体。若多种方式都备齐，优先使用 `priority` 最小且尚未用过的方式，同优先级按完整 ID 字典序排列。

| 内置 ID | 投入 | 恢复初始储量 | 优先级 |
| --- | --- | ---: | ---: |
| `chera:water` | 水 4,000 mB | 30% | 10 |
| `chera:gas` | 注气筒 × 1 | 45% | 20 |
| `chera:chemical` | 化学驱油剂 × 1 | 60% | 30 |

三种内置方式各耗时 300 刻，消耗 128 FE/t。[新增恢复方式的示例](../examples/fieldwork/data/fieldwork/chera/recovery/brine.json) 位于 `data/fieldwork/chera/recovery/brine.json`，其永久 ID 是 `fieldwork:brine`。

```json
{
  "item": "minecraft:clay_ball",
  "count": 2,
  "fluid": "minecraft:water",
  "amount": 500,
  "ticks": 20,
  "fe_per_tick": 32,
  "percent": 25,
  "priority": 5
}
```

例如初始储量 1,000,000 mB 的油田，抽空后供应两颗黏土球、500 mB 水，连续工作 20 刻共用 640 FE，完成后可再开采 250,000 mB。黏土球可分放在抽油机两个输入槽中。

| 字段 | 规则 |
| --- | --- |
| `item`、`fluid` | 物品和流体至少选一种，同时填写时二者都要备齐。填写完整注册 ID。覆盖内置方式时，可将原有材料写成空字符串以去除该项。 |
| `count` | 物品数量 1 至 64，默认 1，还须放得进两个输入槽。无物品时省略或写 0。 |
| `amount` | 流体 1 至 8,000 mB，默认 1,000 mB。覆盖注水方式默认 4,000 mB。无流体时省略或写 0。 |
| `ticks`、`fe_per_tick` | 耗时 1 至 1,000,000 刻，功率 0 至 1,000,000 FE/t，默认 300 刻和 128 FE/t。 |
| `percent` | 初始储量的 1% 至 100%，取整数百分比，新增方式默认 30。 |
| `priority` | 0 至 10,000 的整数，新增方式默认 100。 |

物料在服务器实际注册表中检查。缺失物料、越界数据和未知字段会使规则校验失败。每次施工按实际经过的刻数扣电。如果同一方式的耗时、功率、用量、原料或恢复比例改变，下次开工重新计时。只改优先级会保留这道工序的进度。另一口井先完成一次恢复后，原来那一轮的进度不能挪到下一轮。

### 旧存档与永久记录

- 内置三种方式沿用旧存档的使用标记。尚未成功执行任何新增方式的世界继续写入原有格式。
- 第一次完成新增方式后，油田数据改用第二版格式。世界保存全部已用方式的完整 ID，同时保留旧标记、初始储量、剩余储量、当前轮次总量和钻井位置。回退到只支持第一版格式的旧程序前，应恢复升级前的世界副本。
- 暂时停用规则、卸下数据包、重启或调整配方都不会清除记录。每种方式在同一油田只生效一次。改名会创建不同的方式，升级数据包时应保持原有 ID。
- 当前启用的方式全部用尽且储量归零后，抽油机显示油田枯竭。后来安装了含全新 ID 的数据包，旧油田也能使用该新增方式。勘探结果按优先级列出前八种可用方式和恢复比例，超出时显示余下数量。

## Java 接口

在服务端通过 `com.chemiera.chera.api.Gameplay` 一次提交一个提供方的规则。短 ID 自动加上提供方命名空间。修改已有车辆要写完整 ID。数据包可以覆盖 Java 默认值。

```java
Gameplay.configure("quarry", rules -> {
    rules.set("vehicles", "chera:excavator", Map.of(
            "reach", 4.5, "electric_efficiency", 125));
    rules.set("recovery", "clay_wash", Map.of(
            "item", "minecraft:clay_ball", "count", 3,
            "fluid", "minecraft:water", "amount", 2000,
            "percent", 18, "ticks", 180, "fe_per_tick", 96));
    rules.disable("recovery", "chera:gas");
});
```

用 `Gameplay.current().vehicles()` 和 `Gameplay.current().recovery()` 按完整 ID 查询当前有效规则。停用的 ID 不在对应表中。重新加载后需重新查询。调用 `Gameplay.configure("quarry", rules -> {})` 撤回该提供方的全部规则，不影响已经写入油田的使用记录。

### 额外施工许可

附属模组可用 `com.chemiera.chera.vehicle.VehicleWork.register` 添加服务端施工限制。例如在主世界低于 Y=0 的位置禁止铺路与压实。

```java
VehicleWork.Registration guard = VehicleWork.register("quarry:surface_roads", attempt ->
        attempt.action() != VehicleWork.Action.COMPACT
        || !attempt.dimension().equals(Level.OVERWORLD)
        || attempt.target().getY() >= 0);
```

回调收到车辆规则、车辆与驾驶员 UUID、维度、位置、原方块、拟放置方块、动力和作业模式。动作有 `DIG`、`FILL`、`LINE`、`COMPACT`、`DUMP`。所有回调都同意后仍需通过正常权限检查。返回 `false` 或抛出运行时异常会停止这次操作，不消耗施工能量和材料。请用唯一的完整 ID 注册一次，临时限制结束时调用 `guard.close()`，不要在回调里修改世界。

## 验证

```sh
./gradlew :test:test --tests '*VehicleAndRecoveryTest' --tests '*Reservoir*' --tests '*DriveTest'
python3 tools/process_pack.py examples/stoneworks --out build/packs
python3 tools/process_pack.py examples/fieldwork --out build/packs
./gradlew -Pchera.qa -Pchera.qa.processPackDir=build/packs runNativeQa
python3 tools/native_model.py
```

专项单元测试覆盖旧存档逐值往返、扩展历史、规则撤销与再启用、非法数据、动力效率和驾驶输入。Forge 1.19.2、1.20.1 与 NeoForge 1.21.1、26.1.2、26.2 的独立 GameTest 世界均记录了 `CHERA-QA PASS fieldwork`。测试使用真实抽油机和自动化端口，在独立构造的空油田上验证双泵争用、投入和一次性恢复。实际世界钻井与多井共享流量由 `oilfield` 用例单独检查。工程车用例检查禁用、额外许可、五格宽推土、作业间隔和余油。五端模型测试分别计算四种车辆各 480 帧的姿态，不包含图形客户端截图和长期多人游玩。
