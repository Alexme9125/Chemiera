# 工艺扩展复验

测试使用五个游戏版本、三套机电纪元 JAR，分别验证安装与不安装环保纪元的情况。每个组合在独立的 GameTest 世界中启动。化工纪元由对应版本的开发源码加载，测试夹具仅存在于测试进程中。下表各行的 10 组都包括 Forge 1.19.2、1.20.1 和 NeoForge 1.21.1、26.1.2、26.2。

| 机电纪元样本 | 组合通过 | 旧批次混入 | 26.x 矿物混入 | 实际日志摘要 |
| --- | --- | --- | --- | --- |
| 4.0.0，旧 35 条 | 10 / 10 | 启用 | 启用 | [逐项记录](extensions-35.json) |
| 4.1.0，旧 75 条 | 10 / 10 | 启用 | 启用 | [逐项记录](extensions-75.json) |
| 4.1.0，配套版 | 10 / 10 | 跳过 | 跳过 | [逐项记录](extensions-paired.json) |

实际检查的项目如下。每个组合保留一次通过的记录。Forge 端移除同步注册中未使用的事件总线参数后重新跑了该端的 12 组，结果取自复测。

- `mixin_selection` 检查目标类是否真正含有兼容接口和注入方法。两个旧版启用四个批次混入。矿物兼容只在 26.x 打包。配套机电的所有组合均由机电自身处理。样本校验值和判定原理见[混入审查](../MIXIN_AUDIT.md)。
- `extensions` 使用公开 Java 接口注册、选方和运行。验证了 JSON 覆盖、停用、缺少依赖、额外产量、低堆叠物品所需托盘、运行时修改、失败后保留原表以及改方后的存档回读。
- `process_pack` 使用由 [Stoneworks](../../examples/stoneworks) 生成的示例 ZIP 触发服务器资源重载。新增圆石工艺的额外产量概率为 12.5%，木炭研磨改为 60 刻。再次重载移除数据包后，圆石工艺消失，木炭恢复为 80 刻。
- 同一世界还检查了矿物生成、机电供电、首批肥料、矿物回收、催化条件、旧厂库存、油田和工程机械。上次联动开发的[无化工对照](host-controls.md)没有重计入这 30 组。

## 构建和协议

[34 项单元测试](extensions-unit.json)通过，其中注册和覆盖 5 项、网络编解码与会话 12 项。五个目标通过格式、公共层导入检查、构建及[发行包核验](extensions-archives.txt)，两个 Forge 版已执行发行映射。按 Java 17 编译[文档中的示例](../ADDON_INTEGRATION.md)，分别用五个成品 JAR 验证注册、按机型查询、额外产量与撤回。

`tools/verify.py` 对照每个成品内化工纪元自己的 `@Mixin` 类与配置中的类名，检查重复项、遗漏、加载声明和兼容选择器。服务器测试另外检查目标类实际转换的结果。静态检查无法替代世界中的加载测试。

## 复查一套样本

先准备匹配的机电纪元和构建所需的百科纪元依赖。以下示例使用本地默认机电依赖。另两套可通过 `-Pmhera_version` 和 `-Pmhera_libs_dir` 指定，同一组两个命令需使用同一份样本。旧 35 条版需配套的环保纪元样本。

```sh
./gradlew spotlessApply check build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar
python3 tools/verify.py --dist
python3 tools/process_pack.py examples/stoneworks --out dist/datapacks
python3 tools/process_pack.py examples/fieldwork --out dist/datapacks
./gradlew --continue -Pchera.qa -Pchera.qa.processPackDir=dist/datapacks runNativeQa > build/base.log 2>&1
./gradlew --continue -Pchera.qa -Pchera.qa.processPackDir=dist/datapacks -Pchera.qa.ecoDir=../Ecolera runNativeQa > build/eco.log 2>&1
python3 tools/native_report.py --both --pack --worldgen build/base.log build/eco.log
```

本轮没有用独立远程图形客户端验证玩家登录、切服时的真实网络连接、JEI 或 EMI 已打开页面的刷新。协议测试用连接对象模拟会话。真实玩家存档未参与复验。
