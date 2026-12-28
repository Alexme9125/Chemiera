# 化工纪元扩展与死代码审查

[使用 Java 接口与世界数据包](ADDON_INTEGRATION.md) · [混入启用条件](MIXIN_AUDIT.md) · [目录同步](PROCESS_SYNC.md) · [跨版本复验](tests/extensions.md)

本次检查从 4.1.0 的 283 条内置工艺出发，覆盖五个游戏版本共用和各自的源码、测试入口、资源生成器。对附属作者最有用的结论是，现有化工设备的批次可以经 [ChemieraApi](../src/common/src/main/java/com/chemiera/chera/api/ChemieraApi.java) 或服务端[工艺数据包](../src/minecraft/shared/src/main/java/com/chemiera/chera/ProcessData.java)调整。新设备的槽位、钻井逻辑和燃料登记各有独立入口。下文区分原有行为、本次清理及仍由代码决定的规则。

## 原有扩展边界

| 审查起点 | 对扩展作者的影响 |
| --- | --- |
| `Catalog.ORIGINAL` 从包内的工艺表读取。原来的 `Catalog.refresh()` 重建物料别名和查询表，调用方是 `LegacyBridge`。 | 在世界的数据包里另放一份同名 TSV，原实现不会加载它。现有的 [LegacyMaterials.adapt](../src/common/src/main/java/com/chemiera/chera/data/LegacyMaterials.java#L125) 仍负责旧机电纪元的物料映射。 |
| [Integration.install](../src/minecraft/shared/src/main/java/com/chemiera/chera/Integration.java#L26) 向机电纪元登记流体单元、四种燃料及单进单出配方。机电反应及旧产线替换另走 [IndustrialRules](../src/minecraft/shared/src/main/java/com/chemiera/chera/IndustrialRules.java)。 | 这些表服务于机电纪元自己的机器。给化工设备添加一条产油配方，不会自动赋予该流体发电能力，也不会替换机电反应池的同名配方。 |
| [ProcessNode](../src/minecraft/shared/src/main/java/com/chemiera/chera/machine/ProcessNode.java) 原先按机器和环保纪元状态筛选，再按输入种类及催化剂排序。`refreshRecipes` 已经会按工艺 ID 和定义重新绑定旧批次。[ViewRecipe.categories](../src/minecraft/shared/src/main/java/com/chemiera/chera/compat/ViewRecipe.java) 也已有来源变化检查。 | 原有刷新逻辑有实际用途。扩展后仍需核对自动选方、进行中的工作、手册与已打开的查看器。只验证载入时有新配方，不足以确认修改后不会按旧消耗交付新产物。 |

## 死代码判定

基线有 152 个 Java 文件和 27 个 Python 文件，排除构建输出。使用 JDK 的 `JavacTask.parse()` 遍历语法树，对照方法声明、标识符、成员访问、方法引用和注解，再检查各平台源码集、服务清单及测试。重复方法体按语法树输出一致且长于 180 字符计组。Python 侧核对导入、局部赋值、脚本入口和生成结果。按名称统计会混合重载，也看不到外部模组的动态调用，这些计数只用于筛选核查对象。

| 初筛结果 | 调用证据与处置 |
| --- | --- |
| 6 个没有普通调用的私有方法 | [ControllerUse](../src/minecraft/shared/src/main/java/com/chemiera/chera/batchmixin/ControllerUse.java#L23) 的交互提示、[PoolGuard](../src/minecraft/shared/src/main/java/com/chemiera/chera/batchmixin/PoolGuard.java#L29) 的三个反应池注入点和 [WorkshopGuard](../src/minecraft/shared/src/main/java/com/chemiera/chera/batchmixin/WorkshopGuard.java#L26) 的车间注入点由[批次配置](../src/common/src/main/resources/chera.legacy_batches.json)加载。26.x 的 [LegacyOreTags](../src/neoforge/26.x/src/main/java/com/chemiera/chera/legacy/LegacyOreTags.java#L20) 由 [legacy.py](../tools/legacy.py#L48) 生成的配置加载。六处均保留。 |
| 11 个在本仓找不到普通调用的方法名 | [PowerCell](../src/minecraft/shared/src/main/java/com/chemiera/chera/gear/PowerCell.java) 实现机电纪元 `EuItem` 及原版耐久条回调。材质和颜色回调由 Forge 的 `ChFluidType`、NeoForge 的 `FluidClient` 提供。`MachineHost.invalidateMachinePorts` 对应机电纪元 `MachineAccessTarget`。保留接口签名。 |
| 12 个方法参数在当前实现中未读 | 例如 1.19.2 的 `Bindings.tab`、1.20.1 的 `Bindings.properties`、装备电力回调、不同版本测试里的 `MigrationStore.save` 和客户端巡检入口。它们接受同一调用侧传入的参数，未删减签名。 |
| 4 个局部变量疑似未读 | 首轮扫描遗漏赋值左侧的数组下标和字段接收对象。[Reservoirs](../src/minecraft/shared/src/main/java/com/chemiera/chera/machine/Reservoirs.java#L26) 的 `n` 用在 `a[n++]`，[PlantGeometry](../src/minecraft/shared/src/main/java/com/chemiera/chera/vehicle/PlantGeometry.java#L267) 的 `bucket`、`head`、`link` 指向模型部件。计入这两种引用后，四项均排除。 |
| 11 组较长的相同方法体 | 合并控制器交互后剩 10 组，涉及流体接口、拆机、车辆放置、装备数据和测试适配。实现相同的部分仍可能依赖不同的加载器类型或返回值。1.20.1 与 1.21.1 的 `RigAxis`、`JeiDraw` 各有一对内容相同的文件，分别编入对应目标。 |

另有三类入口无法靠搜索 Java 或 Python 调用表达式判断。

* [服务提供者清单](../src/common/src/main/resources/META-INF/services)将 `Integration` 和 `ChemieraRecipes` 分别交给机电纪元和百科纪元加载。JEI、EMI 分别发现 `@JeiPlugin`、`@EmiEntrypoint`。新加入的 `ChemieraApi.configure`、`Registrar.disable` 等也要允许第三方调用。
* [generate.py](../tools/chemistry/generate.py#L6) 导入 `industry` 和 `assembly` 时就登记工艺和合成。[industry.py](../tools/chemistry/industry.py#L298) 同样通过导入 `linkage` 登记联动物料。移除这些看似未读的导入会减少生成表的行数。
* [vehicles.py](../tools/vehicles.py) 可单独重建车辆材质和中英文提示。在独立目录重新生成后，`earthworks.png` 与两份 `vehicle_*.json` 均和原文件逐字节相同。[旧版兼容验收](tests/legacy-35-checklist.md)、[无化工对照](tests/host-controls.md)、[地质核验](PROCESS.md)及[联动核验](VALIDATION.md)也各有手动执行的脚本。

## 本次清理

* 三份私有的控制器交互方法合并到包内的 [Instruments.useController](../src/minecraft/shared/src/main/java/com/chemiera/chera/machine/Instruments.java#L24)。[Forge](../src/forge/shared/src/main/java/com/chemiera/chera/machine/ProcessBlockBase.java#L19) 仍用 `use`，[NeoForge 1.21.1](../src/neoforge/1.21.1/src/main/java/com/chemiera/chera/machine/ProcessBlockBase.java#L21) 和 [26.x](../src/neoforge/26.x/src/main/java/com/chemiera/chera/machine/ProcessBlockBase.java#L19) 保留各自的 `useItemOn`、`useWithoutItem` 及返回类型。五个调用点都先尝试专用工具，再由服务端尝试容器换液，未换液才打开菜单。公开的 `Instruments.interact`、权限检查和拆机回调保留。
* [art.py](../tools/art.py#L25) 删除未用的 `Path`、`BLUE` 及必定被前项 `ash` 命中的 `potash` 颜色分支，保留生效的颜色和纹理随机数调用次序。
* [audit.py](../tools/chemistry/audit.py#L182) 对首批肥料只解析一次，保留原料和产量两项检查。仅有序合成需要建立镜像检查表。忽略未读取的列，保留投入产出、闭环与能耗记账。
* [labels.py](../tools/labels.py#L119) 和 [host_controls.py](../tools/validation/host_controls.py#L169) 省去未使用的变量名，保留字段解包及平台适配值。对照测试的 `stage_fixture` 仍需使用平台适配值。

* 由 [LegacyMixinPlugin](../src/minecraft/shared/src/main/java/com/chemiera/chera/previous/LegacyMixinPlugin.java) 在类转换前判断是否需要旧端兼容。配套机电不再注入旧接口和每刻回调。[发行包检查](../tools/verify.py)按注解反查配置，阻止未声明、重复或缺少条件的混入打包。
* 首次扩展完成后复查 172 个 Java 文件，六个没有普通调用的私有方法仍全是兼容注入点。移除新增的 Forge 同步入口中未使用的事件总线参数后，参数初筛结果回到原有的 12 个。静态检查没有发现可以直接删掉的私有 Java 方法。

## 后续扩展

机型、槽位、油田恢复、车辆参数和催化剂现已开放给 [Gameplay 与世界数据包](GAMEPLAY_RULES.md)。物品和流体支持 [原生标签](MATERIAL_TAGS.md)。本轮没有增加 Mixin。再次用相同方法检查 194 个 Java 文件，六个缺少显式调用的私有方法仍然都由旧版兼容混入触发。

## 仍由代码决定的规则

| 入口 | 扩展时应核对的限制 |
| --- | --- |
| [ChemieraApi.configure](../src/common/src/main/java/com/chemiera/chera/api/ChemieraApi.java) 与 [ProcessData.prepare 和 tagsReady](../src/minecraft/shared/src/main/java/com/chemiera/chera/ProcessData.java) | 同一提供者再次配置会替换该提供者的整组改动。数据包位于 `data/<命名空间>/chera/processes/<路径>.json`，覆盖 Java 默认值。输入可以用物品和流体标签，输出与催化剂使用精确注册 ID。可选模组的配方需要考虑缺少物料的情况，可在数据包中声明 `required_mods`。 |
| [ProcessNode.selectProcess](../src/minecraft/shared/src/main/java/com/chemiera/chera/machine/ProcessNode.java) | 外部控制器按稳定 ID 选方，空字符串恢复自动模式。该入口检查服务端线程，不接收玩家身份。若另做遥控界面，调用方仍需先验证操作者权限、控制距离和目标机器。 |
| [MachineLayout.of](../src/common/src/main/java/com/chemiera/chera/machine/MachineLayout.java#L14) 与 [Plant.tick](../src/minecraft/shared/src/main/java/com/chemiera/chera/machine/Plant.java#L132) | 十种加工机和初馏塔有明确槽位。钻机、抽油机直接操作油田状态。扩展机型在催化反应池机架上单独定义布局、催化槽和温压控制，最多每侧六个物品槽和四个流体罐。核算槽位要考虑物品堆叠上限、托盘和储罐升级。例如 17 个末影珍珠占两格，单个输入槽的慢速研磨机无法处理。 |
| [ProcessMath.forecast](../src/common/src/main/java/com/chemiera/chera/machine/ProcessMath.java#L37) 与 [ProcessNode](../src/minecraft/shared/src/main/java/com/chemiera/chera/machine/ProcessNode.java) | 合成氨的平衡调整依赖 `ammonia_synthesis` 和特定气体 ID。复制到新 ID 不会自动继承该计算。高级催化剂由 `CatalystRule` 按物品 ID 配置。再生的实际投入和产出由对应工艺控制。 |
| [ChemieraWiki](../src/minecraft/shared/src/main/java/com/chemiera/chera/compat/ChemieraWiki.java) 与 [ChemieraApi.GROUPS](../src/common/src/main/java/com/chemiera/chera/api/ChemieraApi.java) | 百科按十二个工艺组的名称组织词条。更改组名须同步检查导航与语言键。客户端同步后按工艺标识更新目录。 |
| [world.py](../tools/world.py#L56) 与 [audit.py](../tools/chemistry/audit.py#L436) | 内置世界生成核对固定矿床清单，内置平衡检查只读取工程定义。第三方新增配方需要单独核算主金属回收、保底和额外产量、可逆燃料及供电闭环。 |

## 验证范围

用两份独立的 `tools` 和 `spec` 快照比较，仅在第二份应用上述四处 Python 文件的改动。各版本分别运行生成器，按相对文件名和 SHA-256 比较。两份快照的 14 个 `spec` 文件、审计输出和 8,177 个资源目录文件均一致。资源计数包含每端的输出目录标识文件。

| 游戏版本 | 1.19.2 | 1.20.1 | 1.21.1 | 26.1.2 | 26.2 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 生成文件 | 1,452 | 1,452 | 1,451 | 1,911 | 1,911 |

可在各自的工程副本运行下列命令，准备对照目录和本地机电、环保纪元构建物后再执行最后一项。

```bash
python3 -B tools/chemistry/generate.py
for mc in 1.19.2 1.20.1 1.21.1 26.1.2 26.2; do
    python3 -B tools/resources.py "$mc" "build/review/$mc"
done
python3 -B tools/vehicles.py
python3 -B tools/validation/host_controls.py --stage-only --work "$WORK" \
    --ecosystem "$ECOSYSTEM" --machinera "$MACHINERA"
```

再在完整源码树调用 `audit.check_all()`，输出与基线相同，含 146 个配平方程、137 项加工、90 项工作台合成和 4 项机电加工。对照脚本三组五端的 231 个准备文件逐字节相同。`--stage-only` 仅检查准备结果。控制器提取核验了原方法体、五个调用点和公开或受保护的方法签名。这里的静态检查与生成物比较不替代五端编译、服务器运行或客户端交互验证。
