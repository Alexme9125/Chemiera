# EMI 工艺页随服务器更新

加入服务器后，EMI 使用服务器已生效的工艺和玩法规则。服务器安装、修改或移除数据包后执行 `/reload`，在线玩家的 EMI 会重新建立工艺索引。Java 附属模组更改生效目录时也会触发检查。整合包作者无需再向 EMI 注册一次化工纪元工艺。

### 正在查看的页面

- 如果仍在看化工纪元的工艺，刷新完成后按工艺 ID 重新定位。物品、流体、用量、耗时和产物概率随新定义变化。当前页显示多条工艺时，优先保留指针所在的工艺，否则使用首先绘制的一条。
- 如果原工艺已经删除，回到该机器当前可用的工艺列表。整类工艺都消失时，退回打开 EMI 前的界面。
- 页面重建只针对当前化工纪元分类。刷新期间已切换到别的界面时，不会强行打开 EMI。返回历史中的旧化工纪元分类时也会检查其是否已经失效。

重建会按当前机器重新列出工艺，原先由物品查询筛出的部分条目和其他标签页可能不再保留。EMI 的收藏、配方树和历史记录由 EMI 管理，化工纪元不会改写其存档。

### 刷新机制

[ChemieraEmiPlugin](../src/minecraft/shared/src/main/java/com/chemiera/chera/compat/ChemieraEmiPlugin.java) 在 EMI 正常注册阶段创建工作站、工艺及容器转换。每次注册都引用一份完整的查看器目录，使用以下标识。

| 项目 | 示例 |
| --- | --- |
| 内置工艺 | `chera:/process/charcoal_milling` |
| 数据包工艺 | `chera:/process/stoneworks/milling/stone` |
| 数据包机器分类 | `chera:fieldwork/assay_station` |
| 容器灌装与排空 | `chera:/fill/…`、`chera:/pour/…` |

[EmiLive](../src/minecraft/shared/src/main/java/com/chemiera/chera/compat/EmiLive.java) 通过客户端的 `ViewerRefresh` 监听已提交的目录。EMI 收到原版标签和配方更新时也可能自行重建。化工纪元先等待 6 个客户端刻，检查 EMI 现有分类是否已对应新目录。若仍是旧目录，调用 EMI 的公开运行时方法 `EmiReloadManager.reload()`。每次目录变更最多主动请求两次，两次至少相隔 80 刻。等待 EMI 重建索引期间，工艺机的服务端执行不受影响。

EMI 的查询接口 `EmiApi.getRecipeManager()` 只读。化工纪元让 EMI 重建包含其他模组在内的索引，避免自行修改索引或留下已删除的输入、输出记录。安装大型整合包时，重建可能需要一些时间。切服或断线后会清理上次连接保存的页面位置和管理器引用。

热刷新使用 EMI 的公开运行时类 `EmiReloadManager` 和 `RecipeScreen`，它们位于 `dev.emi.emi.api` 包之外。升级 EMI 或其移植版时，需要重新验证这两个类的兼容性。此功能没有新增 Mixin，也没有使用反射访问查看器内部字段。EMI 和 JEI 各有独立的监听标识，不会相互调用注册接口。

### 如何检查

在独立客户端测试工程中运行以下命令可以检查五端的 EMI 接口和测试代码能否编译。

```sh
./gradlew -Pchera.client -Pchera.connect -Pchera.viewers=emi compileCheraClientProbeJava
```

[EmiCheck](../src/clientqa/live/java/com/chemiera/clientqa/EmiCheck.java) 仅参与联机测试。它直接读取 EMI 管理器，按下表检查 `stoneworks` 与 `fieldwork` 两个示例包。对圆石和砂的查询同时检查原料与产物反查索引。

| EMI 中的记录 | 两包停用 | 两包启用 |
| --- | ---: | ---: |
| 木炭研磨 `charcoal_milling` | 80 刻 | 60 刻 |
| 圆石研磨 `stoneworks:milling/stone` | 0 条 | 1 条 |
| 淘洗分析台 `fieldwork:assay_station` | 0 个分类 | 1 个分类 |
| 淘洗工艺 `fieldwork:assay_sand` | 0 条 | 1 条 |

测试还会打开 EMI 慢速研磨机页面，保持页面打开并依次启用两包、再次重载、移除两包。只有当前分类和当前 EMI 管理器对应，且最新目录的木炭研磨条目确实在该屏幕执行过绘制，页面检查才会通过。即使重载前后耗时都是 60 刻，也会核对目录来源，防止旧页面误报通过。查看器的绘制日志为 `CHERA-QA EMI visible`，整轮客户端完成标记为 `CHERA-LIVE PASS client`。

### 联机实测

测试客户端直接连接本机独立运行的专用服务器。登录时服务器已启用两个示例包，随后在同一连接内完成卸载、安装和重复重载。表中数字是保持 EMI 配方页打开期间实际绘制的木炭研磨时长，单位为刻。版本和构建 ID 与[可选依赖清单](../gradle/optional-mods.gradle)对应。

| 目标 | EMI 版本 | 构建 ID | 页面时长 |
| --- | --- | --- | --- |
| Forge 1.19.2 | 1.1.24 | `lvh62wOB` | 80 → 60 → 60 → 80 |
| Forge 1.20.1 | 1.1.24 | `Axuu9I9R` | 80 → 60 → 60 → 80 |
| NeoForge 1.21.1 | 1.1.24 | `5sIPA1To` | 80 → 60 → 60 → 80 |
| NeoForge 26.1.2 | 1.1.26-SNAPSHOT-SNAPSHOT | `N2tHzL14` | 80 → 60 → 60 → 80 |
| NeoForge 26.2 | 1.1.29-SNAPSHOT-SNAPSHOT | `jlaivqox` | 80 → 60 → 60 → 80 |

以上客户端均通过工艺数量、分类、原料和产物反查，以及断线后本地目录恢复检查。Forge 1.19.2 截图显示功率保持 16 FE/t，启用后单批耗能从 1,280 FE 降为 960 FE。

EMI 开发模式会报告共享标签和示例包标签缺少译名，两个 Forge 版本还报告 EMI 自身的酿造配方 ID 提示。这些提示在每次重建时重复出现，本次未发现化工纪元的 `chera:/process/` 工艺存在重复或缺失。NeoForge 26.1.2 会提示所用 EMI 版本仍带有 `@OnlyIn` 注解，选择“继续进入主菜单”后完成了全部检查。NeoForge 26.2 的一次启动在进入世界前记录了鼠标滚动事件访问未初始化帧率跟踪器的异常，随后完成了登录和全部页面检查。

[完整联机实测](tests/live.md)还验证了不触发标签重载的 Java 工艺更新、撤下当前查看的机型和双查看器同装。26.x 在 EMI 后台重建时强制断线，附魔、祛魔配方或 JEI 兼容层可能记录空指针。四组追加测试在同一客户端重新连接后均恢复查询和显示。未测试自定义收藏、配方树及历史记录的跨会话持久化。
