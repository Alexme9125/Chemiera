# 机器界面与百科纪元

## 查工艺

安装与游戏版本、加载器匹配的百科纪元后，按默认键 H 或打开《纪元百科全书》。在顶部选择“化工纪元”。把鼠标停在背包或机器中的物品上按 H，可以直达对应词条。也可以手持百科全书，潜行右击机器。

[入门页](screenshots/handbook.png) · [合成氨](screenshots/reaction.png) · [钢和碳板](screenshots/routes.png)

- “入门与生产路线”收录第一批肥料、机器操作与扩建、油田增产、工程装备和车辆施工等内容。从“按目标选择生产路线”可以进入 12 条路线。
- “分类工艺”按生产领域分成 12 组。各工艺列出投料和产量，并注明催化剂、扩展件、温度和压力等条件。反应式说明物质如何转化，物品和流体按批次配方中的数量投入。
- 设备词条中的“查看本机工艺”按机器筛选。物品配方卡的两个按钮可以切换合成和用途。机型、配方和催化剂规则随服务器同步更新。只安装机电纪元和化工纪元时，共有 271 道内置工艺。安装环保纪元后另有 12 道。

## 机电纪元的配方

[按产线查找](screenshots/linkage.png) · [常温反应表](screenshots/ambient.png) · [加热反应表](screenshots/heated.png)

机电纪元分区的设备、材料和电池词条随化工纪元一起更新。高炉用氢气处理矿石时产出还原铁。炼钢需先配炭，再通入压缩空气或氧气。做高级充电电池时，先组装未注液电池组，再到普通化学反应池注入 100 mB 硫酸。基础充电电池仍可直接在工作台合成。

[高炉](screenshots/blast-furnace.png) · [高级充电电池](screenshots/battery.png) · [加热化学反应池](screenshots/heated-pool.png) · [旧厂改线](LINKAGE.md)

设备和材料说明介绍内置工艺。整合包更改原料或数量时，请查看当前反应表、工艺页和物品配方卡。卸下化工纪元后，机电纪元分区使用自己的词条和配方。切换模组组合前请备份世界。

## 操作机器

![催化反应池运行合成氨工艺](screenshots/synthesis.png)

左侧放原料，右侧取产物，中央显示进度、供电和当前状态。储罐有独立的刻度。锁住的槽位需要装入对应的流体罐扩展升级或物体托盘升级。催化剂单独占一格。温度和压力选 A 时，使用工艺推荐的档位。

点击进度箭头或产物栏打开[选方列表](screenshots/recipes.png)。长配方只在主面板显示首项，指向原料或产物标题可以查看完整清单。暂停后可以取消本批，已消耗的电力不会退还。

[方块纹理对照](screenshots/machines-compare.png) · [模型和动作预览](screenshots/machine-showcase.gif) · [游戏内摆放](screenshots/fleet.png)

方块对照图和动作预览根据模型与纹理离线绘制。其他图片来自 NeoForge 1.21.1 的独立测试世界。

## 数据来源与复验

- [静态词条](../tools/encyclopedia.py)保留入门、材料、装备和路线。每次构建从[机电纪元的配套依赖](../tools/linked_wiki.py)读取原书，以原有的词条和章节标识生成联动说明。机电纪元文件不变。
- [ChemieraWiki](../src/minecraft/shared/src/main/java/com/chemiera/chera/compat/ChemieraWiki.java)按客户端当前工艺目录生成工艺、机型索引和驱油比例。[ReactionWiki](../src/minecraft/shared/src/main/java/com/chemiera/chera/compat/ReactionWiki.java)在基础书库加载后合并联动词条，并从机电纪元的生效配方读取反应表。两者均由百科纪元加载，无需为生产设备安装百科纪元。
- [联机与成品检查](tests/wikiera.md)区分了构建、单人世界、独立服务端和联机验证。
