# 玩法扩展与标签复验

本轮使用三组真实机电纪元依赖。每组分别装入与移除环保纪元，在 Forge 1.19.2、1.20.1 和 NeoForge 1.21.1、26.1.2、26.2 上创建独立 GameTest 世界。化工纪元以开发源码和测试模组运行。另行检查最终成品包，不将这两种结果相加。

| 机电纪元 | 未安装环保纪元 | 安装环保纪元 | 批次混入 | 26.x 矿物混入 | 逐项记录 |
| --- | --- | --- | --- | --- | --- |
| 4.0.0，旧 35 条 | 5 / 5 | 5 / 5 | 启用 | 启用 | [10 个世界](gameplay-35.json) |
| 4.1.0，旧 75 条 | 5 / 5 | 5 / 5 | 启用 | 启用 | [10 个世界](gameplay-75.json) |
| 4.1.0，本地配套版 | 5 / 5 | 5 / 5 | 跳过 | 跳过 | [10 个世界](gameplay-paired.json) |

每个世界均收录 24 项运行记录。以唯一世界 ID 和加载目标清点 30 组。部分版本在主动撤掉示例标签时会提示上轮标签不再存在，程序在重新绑定后确认旧成员已清空。

## 服务端实际操作

- 原版资源管理器从测试世界的 `datapacks` 目录启用两份真实示例 ZIP，加载后执行以下检查，再移除两份包，核对原有机型、工艺与标签恢复。
- 在空反应池上用高级电路板改装淘洗分析台，运行对应工艺，检查物品与流体端口。另用 Java 提交六物品槽、四流体罐的机型，检查改装、停机、删除规则、保存、读回和恢复，核对被缩减的槽位不会吞掉库存。
- 以两种石料和水的原生标签选方。在控制器里投入铁粒，两批后取出氧化铁，送入热解炉再生。改动寿命时另检查运行中和存档中的旧进度不会照新规则结算。
- 两台真实抽油机争用同一份测试油田记录，成功的一台用 640 FE、两个黏土球和 500 mB 水恢复初始储量的 25%。另外的世界油田测试覆盖钻井、共用产量和旧恢复机制。
- 驾驶推土机测试五格宽作业、三刻间隔、停用和恢复、附属回调拒绝及实际耗油。其他车辆继续执行原有作业和范围检查。
- 核对 113 对源流体和流动体。旧 35 条宿主验证 113 个桶和 113 个单元，另外两组宿主各增加七种机电原生容器。安装环保纪元时检查六个选装流体注册项，未安装时相应标签为空。
- 核对机电目标类上的实际混入与[能力判定](../MIXIN_AUDIT.md)一致。本轮未新增 Mixin。

## 工程和发行包

[50 项单元测试](gameplay-unit.json)全部通过。覆盖 Java 规则与工艺一起提交、冲突回退、规则专属更新、网络分片、旧版油田格式往返、新增恢复 ID 的持久化，以及停用后恢复等行为。

[发行文件](gameplay-archives.txt)通过五端检查、Forge 发行映射和混入清单核对。[标签对照](gameplay-tags.txt)按自有注册 ID 计算，包含兼容物料。归档摘要的 434 个物品只统计主表。另有 23 个兼容物品，合计 457 个，[逐项索引](../material-tags.tsv)也列出 226 个流体注册项。

按 Java 17 分别对五个发行包编译和运行独立接入示例，核对机型、工艺、油田、车辆和催化剂注册、查询及撤回。[模型检查](gameplay-models.txt)在各版本逐车采样 480 个姿态，覆盖扩宽机具和挖掘机臂。没有启动远程图形客户端验收实际连接、手册、JEI 或 EMI 刷新和模型画面。未对玩家存档或安装目录进行操作。

## 复查本地依赖

在工程根目录执行。切换机电样本时同时设置 `-Pmhera_version`、`-Pmhera_libs_dir` 并选择配套的环保纪元依赖。`--baseline` 可额外指定上一轮同一注册表的旧包目录。

```sh
./gradlew spotlessApply check build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar
python3 -B tools/verify.py --dist
python3 -B tools/verify_tags.py --dist dist --index docs/material-tags.tsv
python3 -B tools/process_pack.py examples/stoneworks --out dist/datapacks
python3 -B tools/process_pack.py examples/fieldwork --out dist/datapacks
./gradlew --continue -Pchera.qa -Pchera.qa.processPackDir=dist/datapacks runNativeQa > build/base.log 2>&1
./gradlew --continue -Pchera.qa -Pchera.qa.processPackDir=dist/datapacks -Pchera.qa.ecoDir=../Ecolera runNativeQa > build/eco.log 2>&1
python3 -B tools/native_report.py --both --worldgen --pack build/base.log build/eco.log
python3 -B tools/native_model.py
```
