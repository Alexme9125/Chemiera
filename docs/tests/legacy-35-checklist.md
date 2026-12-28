# 早期 35 条反应表验收清单

## 取样与结果

使用本地保存的机电纪元 4.0.0 和环保纪元 4.0.0 实包，在模组开发环境启动独立 GameTest 专服。化工纪元从当前工程源码编译。每个组合使用单独的测试世界。

| 游戏版本 | 加载器 | 机电和化工 | 另装环保纪元 | 35 条版写出后由 75 条版读取 |
| --- | --- | --- | --- | --- |
| 1.19.2 | Forge 43.5.0 | 通过 | 通过 | 通过 |
| 1.20.1 | Forge 47.4.28 | 通过 | 通过 | 通过 |
| 1.21.1 | NeoForge 21.1.265 | 通过 | 通过 | 通过 |
| 26.1.2 | NeoForge 26.1.2.128 | 通过 | 通过 | 通过 |
| 26.2 | NeoForge 26.2.0.95 | 通过 | 通过 | 通过 |

- [实包清单](legacy-35-samples.json)记录十个依赖包的文件名、JAR 和加载器元数据的 SHA-256。五个机电包的反应表均为 35 条，原始表摘要为 `72d4a8379f64f0c6e8b48d1ab01e6190ba3bb7b0bfd7264983a8cfeaa49b4016`。同名 4.0.0 包可能含有 75 条反应，复测时需分开取样。
- [十组独立专服记录](legacy-35-runs.json)保留运行标识、机电反应表规模、化工工艺条数、工作台、在途保护、旧物资、自然矿床和其他游戏内断言。未装环保纪元时，实际生效的机电反应池配方有 60 条，化工工艺有 271 条。三者同装时分别为 77 条和 283 条。机电池的 35 条数字表示安装前的内置基线。
- [五组库存交接记录](legacy-35-handoff.json)来自另一次未安装环保纪元的保存和加载。每组包含原测试世界与接收世界的标识，以及移交的控制器 NBT 文件大小和 SHA-256。全程保持同一游戏版本和加载器。

## 核对内容

1. 检查机电物料和流体是否已注册，确认早期版本使用 16 项保留物料。核对制酸、硅酸钠、白炭黑、补强胶、水解糖液和乙醇的生产入口，核实所有生效工艺引用的物品及流体均已注册。
2. 通过游戏的工作台管理器组装铅酸、磷酸铁锂和三元锂电池，以及车载动力电池。检查带电旧电池仍能放电。投料验证旧石膏粉的件数和材料识别。
3. 验证镍、锌成品锭存在于对应通用标签。检查三种新增矿物没有误入普通金属矿石、粗金属和金属粉标签，机电粉碎机不直接接收这些矿石，三种精矿各自只有对应慢速研磨工艺作为来源。
4. 在真实机电控制器里构造酸洗和高炉两种在途状态。酸洗批次运行 45 / 60 刻，保有钢锭 4 个、盐酸 100 mB 和 16,000 FE。高炉运行 1,000 / 4,000 刻，余空气 3,000 mB。在停机、保存、重载与确认放弃旧进度期间，核实没有再次扣料、生成额外钢材或退回用掉的气体。该项使用人工构造的旧批次字段，单独记录在 `legacy_migration`。
5. 在旧机电加热池中构造已运行 90 / 120 刻的自动发酵批次。放入 8 份糖和 1,000 mB 水，第二个输出罐预放 8,000 mB 水。推进 6 刻，任务仍为原发酵配方，进度为 90 刻，电量仍为 16,000 FE。腾空第二个输出罐后只重新开工一次。运行至 60 刻时保存并加载，再运行 60 刻。核对糖和进水均耗尽，输出 160 mB 乙醇及 120 mB 二氧化碳，电量余 4,480 FE。此项在 [MigrationChecks.legacy()](../../src/qa/shared/java/com/chemiera/qa/MigrationChecks.java) 内执行。早期 35 条内置表中没有这条发酵配方，旧进度由测试构造，生产配方来自化工联动。
6. 将催化反应池连同 733 mB 硫酸、381 mB 的未满单元、一桶盐酸、三只乙醇单元、7 份石膏粉、8,192 FE 的磷酸铁锂电池和 4,009 FE 控制器电量写入 NBT。接收端从实际文件装入，依次验证转换与第二次重载，检查物料数量、自定义标记、充电量、旧电池容量和重复转换。每次从电池副本放出 512 FE，核对剩余 7,680 FE。
7. 同时运行制肥、合成氨、铜矿回收、油田双井、扩建、掉落和工程车检查。自然矿床按每个世界 64 个区块抽样。日志中的合并测试项与游戏显示的测试个数分别统计。

未装环保纪元的 `legacy_migration` 日志摘要只列了酸洗和高炉。该轮执行的 `legacy()` 已包含满罐发酵断言。两轮之间只补充了通过时的日志文字，逐字核对了两轮的测试方法体。

## 复测

先准备编译所需的 `.mhera-libs/wikiera-common-4.1.0.jar`，并将各版本依赖放在 `样本目录/<游戏版本>/mods/` 中。以下命令从项目根目录执行。开始时选用空白的测试目录，避免覆盖此前保留的测试样本。

```sh
python3 tools/legacy_samples.py "样本目录" --require-eco
./gradlew --continue -Pchera.qa -Pmhera_version=4.0.0 \
  -Pmhera_libs_dir=build/legacy-samples/host \
  -Pchera.qa.stockDir=build/legacy-samples/stock \
  runNativeQa > build/legacy-35-base.log 2>&1
./gradlew --continue -Pchera.qa -Pmhera_version=4.0.0 \
  -Pmhera_libs_dir=build/legacy-samples/host \
  -Pchera.qa.stockDir=build/legacy-samples/stock-eco \
  -Pchera.qa.ecoDir=build/legacy-samples/eco \
  runNativeQa > build/legacy-35-eco.log 2>&1
./gradlew --continue -Pchera.qa -Pmhera_version=4.1.0 \
  -Pmhera_libs_dir="含 75 条表的机电依赖目录" \
  -Pchera.qa.stockDir=build/legacy-samples/stock \
  runNativeQa > build/legacy-75-import.log 2>&1
python3 tools/legacy_report.py --base build/legacy-35-base.log \
  --eco build/legacy-35-eco.log --donor build/legacy-35-base.log \
  --receiver build/legacy-75-import.log --stock build/legacy-samples/stock
```

交接测试覆盖同一游戏版本、同一加载器内的控制器与物品数据。没有改动玩家原始存档，也未验证真实工厂的全部第三方物流、客户端交互和跨版本迁移。兼容材料与玩家操作见 [旧厂兼容说明](../LEGACY.md)。
