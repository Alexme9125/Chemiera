# 化工纪元的物品和流体标签

数据包可按标签选取工艺原料。附属模组也可以直接查询指定标签当前包含的注册 ID。要跟随其他数据包增减成员，选一个含义明确的标签。工艺只允许某种物质、某个纯度或某个加工阶段时，直接指定该物料的 ID 更合适。

[按中文名或注册 ID 查标签](material-tags.tsv)。索引含 587 个物品和 244 个流体注册项，展开了标签之间的引用。每行分列列出化工纪元、Forge 与 NeoForge 适用的标签，空白的共通标签列表示该物料没有加入对应平台的共通标签。可在表格软件里用制表符分列筛选。

## 在工艺里使用

[石料洗选示例](../examples/fieldwork/data/fieldwork/chera/processes/tumble_stone.json)接受石头或圆石，每批还需要 100 mB 水。以下是输入部分。

```json
{
  "items_in": [{"tag": "fieldwork:stone_items", "amount": 1}],
  "fluids_in": [{"tag": "fieldwork:wash_water", "amount": 100}]
}
```

同一个输入位置填 `tag` 或 `id` 其中之一。这里的 `tag` 值带命名空间，省略开头的 `#`。输出填具体的物品或流体 ID。安装示例后可以在世界中执行 `/reload`，再查看百科纪元中该机器的可选工艺。更多字段见[工艺扩展指南](ADDON_INTEGRATION.md)。

| 游戏版本 | 物品标签文件 | 流体标签文件 | 共通标签命名空间 |
| --- | --- | --- | --- |
| Forge 1.19.2、1.20.1 | `data/fieldwork/tags/items/stone_items.json` | `data/fieldwork/tags/fluids/wash_water.json` | `forge` |
| NeoForge 1.21.1、26.1.2、26.2 | `data/fieldwork/tags/item/stone_items.json` | `data/fieldwork/tags/fluid/wash_water.json` | `c` |

[石料标签](../examples/fieldwork/data/fieldwork/tags/item/stone_items.json)明确列出两种石料，[水标签](../examples/fieldwork/data/fieldwork/tags/fluid/wash_water.json)只列出 `minecraft:water`。若要把其他模组的同类物料加进自己维护的标签，可以同时引用已有标签和选装物料。下面是流体标签文件的一种写法。

```json
{
  "replace": false,
  "values": [
    "#chera:ethanol",
    {"id": "example:ethanol", "required": false},
    {"id": "example:flowing_ethanol", "required": false}
  ]
}
```

标签文件的 `values` 里用 `#` 引用另一标签。`required: false` 允许缺少一项注册物。当一条工艺完全依赖环保纪元时，给工艺加 `"required_mods": ["ecera"]`，以免未安装时得到空输入。标签中的每个成员都可能成为原料，多个输入标签还会产生组合。不要将所有流体桶或全部金属锭当作某一种金属、某一种燃料的等价原料。

## 电子工业与精炼厂

电子工作台用的分立器件属于 `chera:discrete_devices`。图纸、芯片、掩模和裸片分列在 `chera:drawings`、`chera:integrated_circuits`、`chera:chip_fabrication/mask` 和 `chera:chip_fabrication/die`。各类芯片用途不同，需要某一功能时直接选对应的注册 ID。待焊板和树脂基板属于 `chera:board_stock`，不能用作成品高级电路板。

`chera:ore_pulps` 包含深钻产出的矿浆，`chera:platinum_group_liquors` 包含分离后保留两种金属的母液。铂锭和钯锭分别加入对应平台的 `ingots/platinum` 和 `ingots/palladium`。

## 如何选标签

下表中省略的命名空间均为 `chera`。物品、流体分属两个注册表。桶和流体单元属于物品。

| 用途 | 物品标签 | 覆盖范围 |
| --- | --- | --- |
| 矿物分类 | `ore_samples`、`fine_ores`、`concentrates`、`metal_tailings`、`mineral_residues`、`trace_recovery` | 原始矿物、细磨矿、精矿、含金属尾矿、处理残渣与伴生回收料分别归类 |
| 冶金分拣 | `ingots`、`alloys`、`plates`、`iron_charges`、`electrolysis_charges` | 可区分成品金属、含碳铁料和熔融电解炉料 |
| 无机原料 | `carbonates`、`hydrogen_carbonates`、`chlorides`、`sulfates`、`oxides`、`metal_hydroxides` | 部分物品同时属于多个成分分类 |
| 农业和有机材料 | `fertilizers`、`fertilizer_ingredients`、`plant_residues`、`resins`、`rubber_materials`、`fiber_products` | 肥料与制肥原料分开，材料分类不改变物品的使用效果 |
| 催化剂 | `catalysts`、`regenerable_catalysts`、`spent_catalysts` | 可用催化剂与失活品分开，分类本身不授予催化或再生能力 |
| 装配和装备 | `machines`、`structures`、`electronics`、`battery_parts`、`batteries`、`engineering_armor`、`vehicles`、`drive_parts` | 电池组和零部件分开，工程套装分类包括量子工程套装 |
| 容器 | `buckets`、`fluid_cells`、`containers/diesel` 等 | 前两类区分桶和单元，后一种按内容物选取两类容器。物品输入按件消耗，不自动完成抽液或返还空容器 |

| 用途 | 流体标签 | 选择依据 |
| --- | --- | --- |
| 同种介质 | `diesel`、`nitrogen`、`sulfuric_acid` 等 | 每种化工介质有一项同名标签，包含源流体和流动态。需要区分两者时使用单个 ID |
| 酸碱和盐 | `acids`、`mineral_acids`、`alkalis`、`brines` | 无机酸与全部酸分别归类，碱液组也收录石灰乳、氨水和已注册的机电氢氧化钠溶液 |
| 湿法冶金 | `slurries`、`ore_liquors`、`mother_liquors`、`refined_liquors` | 按工序分流。浸出液和母液可能含不同金属，指定回收产物时应使用具体介质 |
| 燃料和石油 | `fuels`、`distillates`、`coal_products`、`fuel_blending` | 燃料组只有柴油、合成柴油、生物柴油、高性能燃油及其流动态。馏分和调和原料不自动取得发电热值 |
| 有机原料 | `alcohols`、`aldehydes`、`esters`、`olefins`、`aromatics`、`polymer_feedstocks` | 可按官能团或工序分拣 |
| 环保纪元 | `ecolera_inputs` | 天然气、水煤气和培养液及其流动态。未安装环保纪元时允许为空 |

### 共通标签和旧存货

* 五端沿用各自的共通命名空间。例如柴油分别使用 `forge:diesel`、`c:diesel`，柴油桶使用 `forge:buckets/diesel`、`c:buckets/diesel`。流体单元不进入桶标签。共通标签只追加内容，避免覆盖其他模组已有的成员。
* 12 种矿石的浅层方块和深层方块共用各自的矿种标签。共通标签 `ores_in_ground/stone` 和 `ores_in_ground/deepslate` 分别收录两种基底的方块和物品。探测元件和光学晶体配方分别使用 `chera:ores/cinnabar` 和 `chera:ores/realgar`。
* 矿石共通标签保持原有加工边界。石灰石、芒硝不进入通用 `ores` 组，辉银矿不并入普通银矿，朱砂不并入粉末。含铜尾矿、细磨矿、精矿也不会经本模组的标签重新进入通用原矿加工。
* 旧宿主缺少原生物料时，`chera:legacy_` 开头的注册物保留在标签内。比如 `chera:gypsum_dusts` 包含旧石膏粉和存在时的 `mhera:gypsum_dust`。`chera:ethanol` 同时兼容旧乙醇和存在时的机电乙醇。与流体同名的 `containers/<介质>` 也会检查对应的原生桶和单元。
* 可查阅[新增分类表](../tools/material_tags.py)、[矿物共通标签](../tools/world.py)及[早期宿主兼容表](../tools/legacy.py)。最终成员还取决于世界启用的数据包和其他模组。

## Java 查询和重载

```java
import com.chemiera.chera.MaterialTags;

var logs = MaterialTags.items("minecraft:logs");
var fuels = MaterialTags.fluids("chera:fuels");
```

查询返回按完整注册 ID 排序、去重、不可变的 `List<String>`。不存在的标签返回空列表。两个接口读取原生注册表，保留实际注册的兼容物料 ID。只显式列出水源的标签不会自动加入流动水。

[Forge 实现](../src/forge/shared/src/main/java/com/chemiera/chera/MaterialTags.java)和 [NeoForge 实现](../src/neoforge/shared/src/main/java/com/chemiera/chera/MaterialTags.java)均在查询时核对成员当前绑定。首次加载时，资源监听器可能读不到标签。重新加载时，它也可能读到上一次的成员。服务端应在标签绑定后再展开配方，在世界停止时清理本世界的展开结果。

* Forge 和 NeoForge 1.21.1 监听 `TagsUpdatedEvent`，仅处理 `SERVER_DATA_LOAD`。NeoForge 26.x 监听 `TagsUpdatedEvent.ServerDataLoad`。
* 启动时等待 `ServerAboutToStartEvent`，以便同时取得已绑定的标签和物品组件。附属若需跨重载观察，应重新调用查询方法。之前返回的列表不会就地改变。
* 两个 Forge 目标和 NeoForge 1.21.1 在撤销数据包后，标签正向列表仍可能列出旧成员。额外核对注册项当前的标签绑定后，撤销测试包能立即读到空集合。上述三端的日志可能会提示原来定义的 `fieldwork:stone_items` 和 `fieldwork:wash_water` 已不在当前数据包中。此处未新增 Mixin。

## 覆盖率与检查

对照后工业生存试玩版的五个目标版本。按每个 JAR 内由化工纪元提供的标签文件计数，含共通命名空间。覆盖率按去重后的化工注册 ID 计算，选装成员不计入分母。

| 目标 | 物品标签文件 | 自有物品覆盖 | 流体标签文件 | 自有流体覆盖 |
| --- | ---: | ---: | ---: | ---: |
| Forge 1.19.2、1.20.1 | 295 | 587/587 | 201 | 244/244 |
| NeoForge 1.21.1、26.1.2、26.2 | 291 | 587/587 | 201 | 244/244 |

`chera` 自有命名空间提供 205 个物品标签和 156 个流体标签。122 种介质对应 244 个流体 ID、122 个桶和 122 个单元。其余 343 个物品包括方块物品、装备、车辆和 4 个失活催化剂。Forge 额外区分头盔、胸甲、护腿和靴子四个共通子组。

将共通命名空间和目录名按平台对应后，五端的差异来自上述四个盔甲子组，以及制浆原木标签 `chera:pulp_logs`。后者按游戏版本收录已加入的树种。

在生成资源后或构建完成后，可按现有产物任选相应命令。最后一条需要两份注册表相同的发行目录。

```bash
python3 -B tools/verify_tags.py --generated
python3 -B tools/verify_tags.py
python3 -B tools/verify_tags.py --dist dist --index docs/material-tags.tsv
python3 -B tools/verify_tags.py --dist dist --baseline "$OLD_DIST"
```

[静态检查](../tools/verify_tags.py)从原始表重建注册清单，核对物品和流体类型、目录单复数、可选项、嵌套引用、循环引用、桶与单元、失活催化剂和矿物加工边界。[服务器检查](../src/qa/shared/java/com/chemiera/qa/MaterialTagChecks.java)在示例包加载后读取原版和第三方标签，逐种核对介质和容器，并在撤销示例包后确认两项示例标签均已清空。

实测中，旧版机电纪元的 35 条反应配置下，五端都能读到 113 个桶和 113 个单元。配套机电纪元另有 7 种原生介质的容器，连同兼容库存共读到 120 个桶和 120 个单元。安装环保纪元时，`chera:ecolera_inputs` 返回 6 个流体 ID，撤去环保纪元后该标签为空。这些数字统计的是注册 ID，同种物质的不同容器仍需按各自的物品 ID 区分。
