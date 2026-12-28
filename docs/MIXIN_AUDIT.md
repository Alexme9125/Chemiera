# 化工纪元的机电兼容混入

配套机电纪元自己处理在途批次和待绑定矿物标签。装上这套机电时，化工纪元在目标类转换前跳过全部五个兼容混入。旧机电仍能使用同一份化工纪元安装包。其他附属和数据包无需添加这些混入。

## 判定时机与范围

[LegacyMixinPlugin](../src/minecraft/shared/src/main/java/com/chemiera/chera/previous/LegacyMixinPlugin.java) 由 Mixin 在加载配置时调用。它通过 Mixin 服务读取机电自身的类文件，用 ASM 查看方法声明和调用点，不提前加载游戏类。两份配置各自作一次决定，`shouldApplyMixin` 在转换前返回结果。配方重载不再触发这项检查。

- [旧批次配置](../src/common/src/main/resources/chera.legacy_batches.json) 查找公开静态方法 `BatchMigration.review(int, long, long, boolean, boolean, boolean)`，并核实返回类型为 `BatchMigration.Review`。有这项能力时，四个旧批次混入全部跳过，机器不会获得旧接口、旧字段或处理旧进度的回调。原先反应池和工坊每刻调用的 `needsBatchGuard()` 已删除。
- [矿物配置生成器](../tools/legacy.py) 只给 NeoForge 26.x 打包矿物混入。配置检查机电的 `ChemicalPoolNative`。仅当指定的 `bindOreCooking(ModifyRecipeJsonsEvent)` 调用了 `Stream.flatMap` 且该类尚未检查 `HolderSet.Named.isBound()` 时，才启用旧兼容逻辑。没有该入口的宿主也跳过。这个判定独立于批次接口，允许机电分别回移两项修复。
- 两项判定均不读取模组版本、反应条数、物品注册顺序或其他附属的 ID。数据包里的配方增删不会改变混入开关。

## 保留的旧端行为

| 混入 | 旧机电需要它的原因 |
| --- | --- |
| [ChannelAccess](../src/minecraft/shared/src/main/java/com/chemiera/chera/batchmixin/ChannelAccess.java) | 分开读取每条通道的选方和在途 ID。挂起后可恢复该通道的进度。 |
| [PoolGuard](../src/minecraft/shared/src/main/java/com/chemiera/chera/batchmixin/PoolGuard.java) | 旧反应池在匹配失败时会清空进度。按原 ID 核验在途批次，保留暂时缺料、缺出口或已失效的目标，防止自动通道换方。 |
| [WorkshopGuard](../src/minecraft/shared/src/main/java/com/chemiera/chera/batchmixin/WorkshopGuard.java) | 旧高炉按刻消耗气体。在受影响的旧批次继续升温或扣气前停机，保留剩余库存。 |
| [ControllerUse](../src/minecraft/shared/src/main/java/com/chemiera/chera/batchmixin/ControllerUse.java) | 旧面板缺少解除挂起的控件。具备配置权限的玩家可空手右击查看原因，空手潜行右击放弃旧进度。 |
| [LegacyOreTags](../src/neoforge/26.x/src/main/java/com/chemiera/chera/legacy/LegacyOreTags.java) | 旧机电在准备熔炼配方时可能先遇到尚未绑定的标签。只在这个入口包装映射函数，已绑定标签和其他参数继续交给原函数。未绑定的 `c:ingots/nickel` 和 `c:ingots/zinc` 查询化工已注册的对应锭，其他待绑定标签在本次查询中暂不提供候选。 |

矿物兼容不再指向编译器生成的匿名方法名，也不依赖调用序号。它不替换整个配方事件，不改写全局标签，不修改第三方的配方表。启用这项兼容时配置要求实际命中注入点，避免旧匹配点失效时静默跳过。

## 复验

三套机电各跑五端，分别启用和停用环保纪元。[30 个组合](tests/extensions.md)均成功启动并通过全部必需的 GameTest。测试在独立副本中使用同加载器、同游戏版本的机电实包，每次启动创建空白测试世界，不读取玩家存档。下面的 35 和 75 表示去掉表头后的机电内置反应条数。旧 75 条版与配套版都标为 4.1.0。

[MigrationChecks](../src/qa/shared/java/com/chemiera/qa/MigrationChecks.java) 在实际机电类加载后检查两个控制器、内层通道和两个方块的交互方法。26.x 还检查矿物处理方法。日志中的 `CHERA-QA PASS mixin_selection` 附带 `batch` 和 `ore` 两项结果。随后实际放置机器并验证在途酸洗、二氧化碳出口阻塞、发酵重启和高炉余气。

旧 35 条版原表没有钢锭酸洗和糖水发酵。测试在控制器数据里写入这两个在途 ID，分别验证缺失配方的挂起和化工补入发酵配方后的重新开批。其余两组也使用同样的初始控制器数据。

| 机电样本 | 五端批次混入 | Forge 1.19.2、1.20.1 与 NeoForge 1.21.1 矿物混入 | NeoForge 26.1.2、26.2 矿物混入 |
| --- | --- | --- | --- |
| 旧 35 条版 | 启用 | 未打包 | 启用 |
| 旧 75 条版 | 启用 | 未打包 | 启用 |
| 配套版 | 跳过 | 未打包 | 跳过 |

下表列出测试所用机电 JAR 的 SHA-256 前 12 位，便于区分文件名相同的两组样本。

| 加载器与游戏版本 | 旧 35 条版 | 旧 75 条版 | 配套版 |
| --- | --- | --- | --- |
| Forge 1.19.2 | `ff98834885e0` | `8e2427fbf62d` | `b1d81e391096` |
| Forge 1.20.1 | `4968939b9b42` | `e9b98c0e16cd` | `2816d52affd0` |
| NeoForge 1.21.1 | `bd9cd6193aa3` | `aa29afdd51c0` | `4f8c212b6c6e` |
| NeoForge 26.1.2 | `70b4d090069d` | `74d0fbb1e3ff` | `ed8ed1bc5bf4` |
| NeoForge 26.2 | `625664be08ff` | `f02ae93b6688` | `1a7438ff04a5` |

使用下面的命令对每组宿主分别运行。目录中放五端相应的机电 JAR 和构建所需的百科依赖。两份同版本号的 75 条版应放在不同目录。

```sh
./gradlew --parallel --continue -Pchera.qa -Pmhera_version=4.0.0 -Pmhera_libs_dir=/path/to/old35 runNativeQa
./gradlew --parallel --continue -Pchera.qa -Pmhera_version=4.1.0 -Pmhera_libs_dir=/path/to/old75 runNativeQa
./gradlew --parallel --continue -Pchera.qa -Pmhera_version=4.1.0 -Pmhera_libs_dir=/path/to/paired runNativeQa
```

本次复验覆盖服务端启动、实际类转换和控制器存档往返。没有测试单独的图形客户端或任意第三方对同一方法的改写。新的机电分支若改变批次接口签名或矿物标签遍历方式，应重跑以上检查并复核判定条件。
