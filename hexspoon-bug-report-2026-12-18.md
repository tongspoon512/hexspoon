# HexSpoon Bug 汇总与核实报告

- 日期：2026-12-18
- 基线：仓库 HEAD `2b0779f`，`modVersion=0.1.4`
- 范围：`Common`、`Fabric`、`NeoForge` 源码与资源、构建配置
- 说明：全程只读排查，未修改任何代码，未提交、未推送、未创建分支或 issue。
- 核实条件：本机存在上游 HexCasting 26.1.2-0.11.4 源码（`/tmp/HexCast261`），可用于核对 HexCasting API/语言键；但 Minecraft 26.1.2 本体与 Create 6.0.9 源码/jar 不在当前环境，涉及它们内部语义的条目会标注“需实机/反编译确认”。

## 0. 汇总

### 0.1 既有审查报告（2026-12-17）

原报告共 94 条：高 20、中 51、低 23。复核结论：

- 绝大多数高/中条目可在当前代码中复现。
- 误报 2 条：**I-06**、**E-06**。
- 严重性修正 1 条：**D-05**（不会导致服务端崩溃，通常表现为动作静默失败）。
- 依赖外部 API、需实机或反编译确认：**A-02**、**K-06**、**I-07**、**I-08**、**E-14**，以及 D-11 的部分网络行为。
- 已通过 `/tmp/HexCast261` 源码确认：**A-01**（目标方法签名确为 `(long, boolean, boolean)`，正确槽位是 `3`）、**D-02**（剪接台文档明确要求扣媒质）、**R-01**（黑无常注释明确他人领域只能通过重叠抹除）、**N-C05**（`edify` 与 `bonemeal` 是两个不同动作）。

### 0.2 本轮新增发现

去重并复核后新增 **36 条**：

- 高：6 条
- 中：14 条
- 低中：5 条
- 低：11 条

已排除的误报/不成立项：

- 报告 E-06：`getSignal(pos.relative(face), face)` 与原版 `Level.getBestNeighborSignal` 的用法一致，**不是缺陷**。
- 报告 I-06：当前 Scrying Lens 使用 `HexCreatingItems.IOTA_WIRE`，未找到 `new ItemStack(HexCreatingBlocks.IOTA_WIRE_CONNECTOR)`，**与当前代码不符**。
- 新增排查中的 `MixinMediaHelper` “整体反转排序可能反转优先级”：上游 `MediaHelper.scanPlayerForMediaStuff` 本身就是先按 `compareMediaItem` 升序排序再 `reverse()`，Mixin 的排序方式与上游一致，**不成立**。
- `OpCreateDomain` 的 NaN 路径：`getPositiveDouble` 对 NaN 判断 `0 <= double` 为 false，会抛 mishap；NaN 只能通过非法 NBT 或其它非 `getPositiveDouble` 入口进入，原判断范围已收窄。

---

# Part A：既有审查报告 94 条核实结果

## A.1 高优先级

| ID | 核实结论 | 是否玩法要求 | 修复方案 |
|---|---|---|---|
| M-01 矩阵反序列化 OOM | 真实。`MatrixIota.kt:106-132` 先分配后校验；`display()` 同路径 | 否 | 分配前校验 `1..maxMatrixSize` 与总元素数；严格校验每行长度；`display()` 复用安全解析 |
| M-02 字符串 repeat OOM | 真实。`StringOperators.kt:29-52` 直接 `str.repeat(num)` | 否 | repeat 前按 `maxStringLength` 校验；空串单判；给重复次数设上限 |
| M-03 字符串被当正则 | 真实。`StringOperators.kt:109,139` 调用 Java 成员 `replaceFirst`，按正则解析 | 否 | 改为 `indexOf` + 字面量拼接，避免正则语义 |
| M-04 实体查询无上限 | 真实。`OpGetEntitiesByDyn.kt:21-33` 半径/结果数无上限 | 大范围查询是玩法，但无上限不是要求 | 半径 clamp 到配置上限/施法距离；结果数上限；超限抛 mishap |
| C-01 剪贴板回包走错网络栈 | 真实。`HexSpoonClipboardHandler.java:53-54` 用 HexCasting 的发送器，包注册在 `HexSpoonPacketHandler.java:52-56` | 否 | 改用 `HexSpoonNetworking.sendToServer(...)` |
| C-02 `/hexParse` 无权限 | 真实。`HexParseCommand.java:35-57` 无 `requires`/配置 | 需决策（工具面向玩家，但多人服不应默认人人可用） | 增加权限等级配置；`share` 单独限制 |
| C-03 `/hexParse` 矩阵 OOM | 真实。`IotaCode.kt:327-343` 先分配后校验；`catch (Throwable)` 吞 OOM | 否 | 分配前校验尺寸；只捕获 `Exception`，不吞 `Error` |
| C-05 字符串绕过长度配置 | 真实。`IotaCode.kt:285-291` 使用 `makeUnchecked` | 否 | 改用 `StringIota.make` 或显式校验；服务端二次校验 |
| K-01 入队越界 | 真实。`HexCassetteActions.kt:67-99` 有标签时只检查 `size < 2` | 否 | 移除标签后重新校验剩余元素数量，不足抛 mishap |
| K-06 末地返回丢队列 | 未实机验证，逻辑上可能。`NEVER_COPY` + 仅复制 `owned` | 否 | 实机验证死亡/跨维度/返回末地；按 respawn 原因区分清队列与保留队列 |
| A-01 缓释锯 Mixin 槽位 | **已用 HexCasting 源码确认**：`PlayerBasedCastEnv.java:151` 签名为 `protected long extractMediaFromInventory(long costLeft, boolean allowOvercast, boolean simulate)`，实例方法槽位 `this=0, long=1-2, allowOvercast=3, simulate=4`；`index=2` 错误 | 否 | `index` 改为 `3`；补加载与实机测试（注意不同 Mixin 版本对找不到 LVT 槽位可能直接报注入失败或静默跳过，`required=true` 时风险更高） |
| A-02 成长法术 20 倍 | 代码确认传入 `seconds * 20`（`OpLifeGrow.kt:50`）；是否为 20 倍取决于 26.1.2 `AgeableMob#ageUp` 单位（本环境无 MC 源码） | 否（注释明确避免一次施法刷出成年生物） | 用 26.1.2 反编译确认单位；若为秒则改为 `mob.ageUp(seconds, true)`；补测试 |
| M-09 空前缀隐藏全部聊天 | 真实。`ChatEventHandler.kt:24-40` 中 `startsWith("")` 恒真 | 否 | 空前缀视为清除（null），或在处理器中判空走普通分支 |
| M-20 NeoForge 前缀死亡丢失 | 真实。`HexSpoonAttachments.kt:44-45` 无 `copyOnDeath` | 否 | 增加 `.copyOnDeath()` 或在 Clone 事件复制 |
| D-01 选区扩展方向错误 | 真实。`Selection.kt:47` `expandBy` 固定 `of(from, to + extra)` | 否 | 先按 min/max 计算新起止，再按原方向还原；正反向都测试 |
| D-02 剪接台不扣媒质 | 真实。`consumesMedia` 全仓库只赋值不读取；指南书明确“每次编辑都会从媒质槽消耗少量媒质” | 否 | 在 `runAction`/`drawPattern` 按 `consumesMedia` 从 `MEDIA_SLOT` 模拟并扣费；不足拒绝；创造豁免 |
| D-03 延迟施法任务键/泄漏 | 真实。`OpScheduleCall.kt:54-158` 中 `TaskPool.key` 强引用 key，`WeakHashMap` 无法回收；玩家实例作键；`myImage` 为全局可变字段 | 否 | 改用 UUID 作键；`TaskPool` 不保存 key；空池移除；重生/换维度按 UUID 处理；`myImage` 改 `ThreadLocal` 栈或显式传递 |
| R-01 可接管他人领域 | 真实。`OpSarielStrategy.kt:18-31`、`OpBaiWuchangStrategy.kt:17-22` 无 owner 校验；`OpHeiWuchangStrategy.kt:23-27` 有且注释明确 | 否 | `setSpells/setActive/remove` 统一校验 `caster.uuid == ownerId`；`OpMahoragaPurification` 增加范围校验 |
| R-02 无量空处永久 NoAI | 真实。`InfinityVoidField.kt:38-41` 二次施加覆盖 `previousNoAi=true` | 否 | 已有锁只延长 `endTick`，保留最初的 `previousNoAi` |
| R-03 无量空处锁无法恢复 | 真实。`InfinityVoidField.kt:54-69` 取不到实体仍 `iter.remove()`；锁不持久化 | 否 | 取不到实体时保留记录重试；锁持久化；玩家锁同样处理 |
| E-01 黑板平移只移一段 | 真实。`AllBoardOperations.java:61-96` 2/3 用 `getLeft/getRight` 半段；4/5 只横向移动 | 否 | 2/3 改用 `getLeftAndRight`；4/5 按行整体移动并校验目标空位 |
| E-02 集群扫描 64 截断 | 真实。`AnalyticalEngineClusterScanner.java:37-63` 非引擎邻居也加入 `seen` | 否 | 只把引擎部件加入 `seen`，单独统计部件数 |
| E-03 移除任意 TrainGate 方块 | 真实。`TrainGateBlock.java:33-36` 移除后状态已变空气；`TrainGateCoreBlockEntity.java:199-223` 再读状态取不到 axis | 否 | 把移除前的 `state`（含 axis）传入 `destroyGateAt`，覆盖所有移除路径 |
| I-01 注液器 Mixin 未注册 | 真实。`FillingBySpoutMixin.java:18-20` 不在任何 mixin 配置；配置包名均为 `dev.hexspoon.*` | 否（功能整体失效） | 增加独立 mixin 配置（包名 `pub.pigeon.yggdyy.hexcreating.mixin`）并在两个加载器注册；核对 Create 目标类/方法描述符 |

## A.2 中优先级（MoreIotas）

| ID | 核实 | 是否玩法要求 | 修复方案 |
|---|---|---|---|
| M-05 矩阵除法未处理奇异/非方阵 | 真实。`MatrixOperators.kt:68-87` 标量分支未查方阵；`invert()` 异常非 mishap | 否 | invert 前查方阵；捕获 EJML 异常转 mishap |
| M-06 0 维矩阵不可反序列化 | 真实。`OpMakeMatrix.kt:27-28` 空列表产出 `0x0`，`deserialise` 要求 >0 | 否 | 统一只允许正维度；空列表/端点拆分抛 mishap |
| M-07 混合列表静默填 0 | 真实。`OpMakeMatrix.kt:44-65` 内层 `when` 无 `else` | 否 | 补 `else` 抛 `MishapInvalidIota`，或先整体校验列类型 |
| M-08 读实体动作缺距离校验 | 真实。`OpGetHeldItem.kt:20-39` 等未 `assertEntityInRange` | 否 | 取得实体后统一 `env.assertEntityInRange(entity)`；补 `argc` |
| M-10 前缀玩家普通聊天不更新缓存 | 真实。`ChatEventHandler.kt:33-37` | 否 | 任何消息先更新 `lastMessages[uuid]`；匹配前缀时再写截断内容 |
| M-11 告示牌/书长度未校验 | 真实。`OpSetBlockString.kt:51-93` | 否 | 按当前版本 SignText/书页上限校验，超限抛 mishap |
| M-12 矩阵指数循环无上限 | 真实。`MatrixExponentials.java:29-54` `j≈log2(maxAbs)` 可上千次 | 否 | 拒绝非有限值；限制 `|x|`/维度；设 `j` 阈值或运算预算 |
| M-13 物品数量不限 | 真实。`OperatorMakeItem.kt:23-32` | 否 | 按 `maxStackSize` 校验/抛 mishap；反序列化同样校验 |
| M-14 旋转轴未归一化 | 真实。`OpRotationMatrix.kt:19-36` | 否 | 归一化轴；零向量抛 mishap 或返回单位阵 |

## A.3 中优先级（HexDebug / 剪接台 / 聊天 / 网络 / 磁带 / HexCreating）

| ID | 核实 | 是否玩法要求 | 修复方案 |
|---|---|---|---|
| D-04 NeoForge 死亡清缓存、/reload 不清 | 真实。NeoForge 死亡 `forget()` 删 `CACHED_MEDIA`；两边重载清理不一致 | 否 | 统一生命周期；NeoForge 补 `END_DATA_PACK_RELOAD` 清缓存 |
| D-05 clampView 未同步 data.selection | 真实但**严重性下调**：`SplicingTableData.kt:18-23` `convertOrNull` 捕获 `Throwable`，通常表现为动作静默失败而非崩服 | 否 | 先 `clampView` 再构造 `data` 或同步 `data.selection`；转换器校验选区范围（另见新增 N-D01） |
| D-06 clearContent 清成 0 长度 | 真实。`SplicingTableBlockEntity.kt:295-297` `stacks.clear()` 但 `getContainerSize` 返回 4 | 否 | 逐槽置 `ItemStack.EMPTY` |
| D-07 更换列表/剪贴板物品撤销栈处理 | 真实。只在空槽时清撤销栈；剪贴板删除条目后 index 只做 `min` | 否 | 记录 list holder 身份/物品，变化时清空或重建撤销栈；剪贴板按 Entry 定位/重置 |
| D-08 撤销/重做忽略写入失败 | 真实。`UndoStack.kt:18-53` `moveTo` 先推进 index，`applyTo` 忽略返回值 | 否 | `applyTo` 返回成功与否，成功才推进 index；恢复后重新 `clampView` |
| D-09 个人媒质读取口径不同 | 真实。`OpGetPersonalMedia.kt:16-19` 直接读 `getAttributeValue`，不检查启用/启明 | 否 | 用 `enablesManaForPlayer` 判断；通过 `PersonalManaHolder` 统一口径（另见新增 N-D03） |
| D-10 SilencedCastingEnv 仅包装 PlayerBased | 真实。`SilencedCastingEnv.kt:33-37` | 否 | 做通用代理包装，或对不支持环境明确拒绝/文档化 |
| D-11 服务端信任客户端 | 真实（安全加固）。drawPattern 未校验 staff 槽；C2S 未查 stillValid/距离；`readNbt()!!` | 否 | 服务端校验目标/权限/距离；`readNbt` 判空并限制大小（另见新增 N-D06） |
| C-04 displayMinimal 默认 Locale | 真实。`IotaCode.kt:458-472` | 否 | 统一 `Locale.ROOT`；处理 `-0` 输出成 `"-"` 的边界 |
| C-06 不支持的 iota 静默变 garbage | 真实。`encode` 的 `when` 缺 `moreiotas:item_stack`、`hexspoon:area` 等 | 否 | 补编码/解析，或 read 时明确报不支持 |
| C-07 客户端剪贴板可被无确认拉取 | 真实（隐私边界） | 需决策：单人可自动允许，多人应确认/记忆 | 首次按服务器确认；服务端确认有可写目标再拉取；限频/限长 |
| C-08 PatternAliases 失败仍 loaded | 真实。`PatternAliases.kt:20-34` 先 `loaded=true` 再 `runCatching` 吞异常 | 否 | 成功解析后再置 loaded；失败拒绝覆盖/备份；原子写入 |
| C-09 畸形数字静默 NaN | 真实（低）。`NUMBER` 正则过宽，`toDoubleOrNull() ?: NaN` | 否 | 严格解析，失败报错；定义 NaN/Inf 表示 |
| C-10 环境音垂直位置用 pMouseX | 真实（低）。`HexSpoonSpellcastingScreen.kt:875-876` | 否 | 改为 `pMouseY / height` |
| K-02 槽满仍消耗卡带 | 真实。`HexCassetteItems.kt:26-42` 槽满仍 `super.finishUsingItem` | 否（注释：吃下增加槽位） | 槽满返回原物品栈，不消耗 |
| K-03 延迟校验放行小数/NaN | 真实。`HexCassetteActions.kt:88-94` | 否 | 检查有限值；`abs(d - rounded) <= TOLERANCE` 且 `rounded > 0`；用 `rounded` |
| K-04 同 tick 取消的到期咒术仍施放 | 真实。`CassetteState.kt:40-46` `queued.cast` 无条件执行 | 否 | 施放前确认 `hexes[key] === queued`，否则跳过 |
| K-05 死亡等待重生期间仍 tick | 真实。Fabric 初始化器遍历全部 `playerList.players`，无死亡清队列；文档明确“Dying also forcibly ends all of my Cassettes” | 否 | 跳过 `isDeadOrDying` 玩家，或在死亡事件清空 `hexes` 保留 `owned` |
| K-07 客户端缓存换服不清理 | 真实（低） | 否 | `ClientPlayConnectionEvents.DISCONNECT` 清空 `CassetteClientStorage` |
| K-08 S2C count 未校验 | 真实（低）。`MsgCassetteSyncS2C.kt:29-35` 直接 `ArrayList(count)` | 否 | 校验 `count` 范围；解包后校验 `keys.size <= owned`（另见新增 N-D06） |
| K-09 超长标签超 writeUtf | 真实（低）。`maxStringLength` 可到 65536，`writeUtf` 默认 32767 | 否 | 入队限制标签长度（按字节）或用短哈希 id |
| E-04 inputQueue 未持久化 | 真实。`AnalyticalEngineControllerBlockEntity.java:474-506` 未保存队列 | 否 | 序列化 `inputQueue` 并恢复，或明确拒绝在卸载时排队 |
| E-05 投媒质溢出仍扣物品 | 真实。`setMediaBuffer` 截断到 `MAX_MEDIA`；`AnalyticalEngineControllerBlock.java:101-107` 仍 `shrink(1)` | 否 | 先算剩余容量，只消耗可容纳部分或满容量时拒绝 |
| E-06 红石端口查错面 | **误报/不成立**。`getSignal(pos.relative(face), face)` 与原版 `Level.getBestNeighborSignal` 的调用方式一致（同一方向参数），不是缺陷 | — | 无需修复 |
| E-07 Observer CHARGED 不刷新 | 真实。`IotaPackObserverBlock.java:57-67` 只在 `neighborChanged` 重算 | 否 | iota 写入时主动刷新/通知邻居，或 `getSignal` 动态读取 |
| E-08 EMIT 部分成功静默丢弃 | 真实。`AnalyticalEngineRuntime.java:157-185` 任一端口成功即 true；失败端口不重试；失败尝试也计数 | 否 | 全部成功才推进 PC/弹栈，或失败端口补发/入队；仅成功计数 |
| E-09 每 Pattern 新建 CastingImage | 真实。`AnalyticalEngineRuntime.java:221-263` 丢失 `parenCount/parenthesized/userData` | 半设计限制（逐图案执行可接受，但状态丢失应明确或修） | 控制器保存并复用 VM/Image 状态，至少持久化关键字段 |
| E-10 控制器运行数据未同步 | 真实。`aluCount/rpm/kineticCount` 不写入 `saveModData`，仅 `cyclePort` 调 `sync()` | 否 | 持久化并同步这些字段；状态变化时 `sync()` |
| E-11 非玩家移除线缆不清理 | 真实。`IotaWireConnectorBlock.java:108-117` 只处理 `playerWillDestroy` | 否 | 在通用移除钩子清理对端并掉落线缆 |
| E-12 黑板 clearContent 清 0 长度 | 真实（低）。`BoardBlockEntity.java:110-113` | 否 | 逐槽置 EMPTY |
| E-13 readOnly 标记不生效 | 真实（低）。`SimpleIotaBlock.java:74-109` `tryReceiveIotaPack` 无条件覆盖 | 否 | 接收/设置时检查 `readOnly` |
| E-14 线缆卷未记录维度 | 未逐行复核，逻辑很可能成立 | 否 | NBT 存维度 key，使用前校验 |
| I-02 NeoForge 流体缺翻译键 | 真实。`HexCreatingFluidTypes.java:14-28` 用 `fluid.hexcreating.media/soul`，lang 无此键 | 否 | 中英文 lang 补键 |
| I-03 文案 25mB vs 配方 2025mB | 真实。`soul_from_raw_soul.json` 为 `164025` droplets = 2025 mB；lang 写 25mB | 否 | 统一文案与配方 |
| I-04 Patchouli 条目只有 Fabric 条件 | 真实。多个条目用 `fabric:load_conditions` | 否 | 为 NeoForge 提供 `neoforge:conditions` 或分开资源 |
| I-05 train_gate 缺战利品表 | 真实。注册了 `TRAIN_GATE` 方块与 BlockItem，但 loot_table 只有 `train_gate_core/frame` | 否 | 补 `train_gate` loot table，或明确仅创造物品并去掉 BlockItem |
| I-06 Scrying Lens 图标是空气 | **误报/与当前代码不符**。`HexCreatingClientRegistration.java:70-75` 使用 `HexCreatingItems.IOTA_WIRE`，全仓库未找到 `new ItemStack(HexCreatingBlocks.IOTA_WIRE_CONNECTOR)` | — | 无需修复；核对报告是否针对旧版 |
| I-07 注液器/配方量可能超 Create 容量 | 未验证（需 Create 6.0.9 容量常量） | 否 | 对照 Create 容量；超限则拆分消耗或降低配方量级 |
| I-08 Ponder 反射私有字段 | 未验证（依赖 Create 版本字段名） | 否 | 改用公开 API；失败时兜底禁用相关场景 |
| I-09 FlayMindBySpout 忽略 entityIn/全量扫描 | 真实（低）。`FlayMindBySpout.java:37-55` | 否 | 按方块/实体缓存配方；明确无实体注液语义；`canItemBeFilled` 补流体判断 |
| I-10 初始化入口不对称 | 真实（低）。Fabric 直接调 `HexCreatingRegistration.init()`，NeoForge 走 `HexCreatingCompat.init()` | 否 | 统一入口；`init()` 加幂等 guard |
| A-03 三日凌空倾斜三角形范围错 | 真实。`ThreeSunsAdriftField.kt:282-297` 只取 `probeY` 判断整列 | 否 | 逐方块按中心点 `shape.contains` 判断，或限制近似水平并对明显倾斜报 mishap |
| A-04 移形换位不触发邻接更新 | 真实。`OpTranspose.kt:153-173` 只用 `Block.UPDATE_CLIENTS` | 否 | 用 `UPDATE_ALL`/`UPDATE_NEIGHBORS`，两阶段交换并处理附加方块/方块实体 |
| A-05 贝塞尔粒子逐点发包 | 真实（优化项） | 否 | 合并粒子发送或自定义粒子包 |
| R-04 停服清理破坏领域核心绑定 | 真实。`AreaField.kt:258-270` 停服调 `onDomainClosed()`；`DomainCoreBlockEntity.java:206-210` 清空 `domainId` 并 `setChanged()` | 否（文档：领域咒核代替玩家维持领域） | 停服 `clear()` 不调用会持久化修改状态的 `onDomainClosed()`；重启后按已存 `domainId` 重新绑定 |
| R-05 AreaShape.intersects 采样漏判/成本高 | 真实。`AreaShape.java:336-383`；球 r=9 与立方体(5,5,5)-(12,12,12) 实际相交但采样返回 false | 否 | 球-立方体用解析距离；凸多面体用 SAT；缓存法线/基/凸包 |
| R-06 tick 快照中已删领域仍施法 | 真实。`AreaField.kt:234-255` | 否 | 快照存 id，执行前按 `domains[id] === domain` 重新校验 |
| R-07 多核心绑定互相覆盖 | 真实。`bind` 覆盖单个 `mediaSource`；`attachPendingSources` 只取第一个 | 否 | 改为 source 集合/栈；unbind 回退到下一个并通知（另见新增 N-C07） |
| R-08 欧几里得“重心”是顶点平均 | 真实。`AreaShape.java:99-111` | 否（指南书写“重心”；规则多边形无差，不规则有误差） | 多边形用鞋带公式求面积重心 |
| R-09 区域之馏化无实体上限 | 真实。`OpDomainZoneDistillation.kt:29-40` | 否 | 配置上限截断/分批，或超限抛 mishap |
| R-10 owner 死亡重复全量 sync | 真实（低/优化）。`onOwnerDeath` 循环内每次 `sync` | 否 | 循环后统一 `sync` 一次；增量 dirty |

## A.4 低优先级与构建/资源

| ID | 核实 | 是否玩法要求 | 修复方案 |
|---|---|---|---|
| M-15 聊天缓存不清理/线程不一致 | 真实（低） | 否 | 玩家退出/停服清理；按服务器实例持有；统一 `ConcurrentHashMap` |
| M-16 非玩家读自己聊天回落全局 | 真实（低） | 否 | 区分“全局查询”与“指定玩家” |
| M-17 字符串索引未整数校验 | 真实（低） | 否 | 复用容差/正整数校验；定义 NaN/负值行为 |
| M-18 标量^矩阵非正基数 | 真实（低） | 否 | `base<=0` 抛 mishap |
| M-19 暴露可变矩阵/幂为 1 共享 | 真实（低） | 否 | 字段私有化或防御性拷贝；`intMatrixPower` 在 `power==1` 也复制 |
| B-01 README 版本 0.1.0 vs 0.1.4 | 真实 | 否 | 更新 README 或引用 `gradle.properties` |
| B-02 顶层无命名空间资源副本 | 真实。`data/recipe/**`、`data/loot_table/**` 与 `data/hexcreating/**` 重复 | 否 | 删除多余顶层目录 |
| B-03 fabric.mod.json sources 指向 HexCasting | 真实 | 否 | 改为 hexspoon 仓库地址 |
| B-04 NeoForge 构建依赖本机固定路径 | 真实。`NeoForge/build.gradle:21-52` | 否（构建问题） | 改用官方 NeoForge 构建插件/依赖，或明确环境前置与属性覆盖 |
| B-05 未直接声明 cardinal-components 依赖 | 真实。`fabric.mod.json` depends 无 CCA | 否 | 在 `depends` 声明 `cardinal-components-base/entity/item/block` |

### A.5 领域补充（设计/口径问题）

- `AreaShape.area()` 对多边形只返回顶面面积，对球/立方体为表面积：属文档/平衡口径问题，修改前需确认设计意图。
- 五芒星用凸包做包含测试（`AreaShape.java:38` 已注明）：属有意设计，非 bug。

---

# Part B：本轮新增发现（去重后 36 条）

## B.1 Common / 法术 / 领域（10 条）

### N-C01 [中] 领域定时施法缺少异常隔离；Sariel 接受任意 ListIota

- 位置：`Common/src/main/java/at/petrak/hexcasting/common/casting/actions/spells/domain/AreaField.kt:253-254`；`OpSarielStrategy.kt:20`
- 问题：`AreaField.tick` 直接 `vm.queueExecuteAndWrapIotas(domain.spells, level)`，无 `try/catch`；`OpSarielStrategy` 用 `args.getList(1, argc)` 接受任意 `ListIota`（字符串/嵌套列表等）。
- 核实：HexCasting `CastingVM.executeInner` 会捕获 `Exception` 并转为 mishap，所以普通错误类型 iota 通常不会崩服；但 `Error`（如深层嵌套导致的 `StackOverflowError`）不会被捕获，会逃出服务端 tick。缺少输入校验和兜底仍是实质健壮性问题。
- 修复：`OpSarielStrategy` 写入前校验列表元素可执行/限制嵌套深度；`AreaField.tick` 用 `try/catch (Throwable)` 包裹 VM 执行并记录日志，禁止异常外泄。
- 置信度：确认（缺少校验/隔离）；崩溃路径需构造极端输入验证。

### N-C02 [中] 粒子法术计费与文档相差约 1000 倍

- 位置：`Common/src/main/java/dev/hexspoon/actions/spells/OpSpawnParticles.kt:50`；`OpSpawnBezierParticles.kt:53`；文档 `Common/src/main/resources/assets/hexspoon/lang/en_us.json:189-190`
- 问题：代码为 `DUST_UNIT / 100 + (amount - 1) * (DUST_UNIT / 10_000)`（基础 0.01 粉、每粒子 0.0001 粉）；文档明确写 “one amethyst dust plus one more per eight particles/samples”。
- 影响：256 粒子实际约 0.0355 粉，文档约 33 粉，差距约 900 倍；可极低成本刷粒子造成带宽/渲染压力，且与设计文档不符。
- 修复：确认设计口径后统一，若按文档则改为 `DUST_UNIT + ((amount - 1) / 8) * DUST_UNIT`（或对应向上取整），并同步两个法术与文档。
- 置信度：确认（代码与文档不一致；哪边为准需产品确认）。

### N-C03 [中] `OpFallBlock` 未排除水logged方块，可搬运/复制水

- 位置：`Common/src/main/java/dev/hexspoon/actions/spells/OpFallBlock.kt:41-45,54-55`
- 问题：`isFallable` 只检查 `!state.liquid()`，水logged 楼梯/台阶等 `liquid()` 为 false 但 `getFluidState()` 非空。`removeBlock(pos, false)` 会按流体状态保留水（原位置变水），随后 `FallingBlockEntity` 携带水logged状态下落并放置水logged方块，形成水源复制/搬运。文档也明确 fluids 应被拒绝。
- 修复：`isFallable` 增加 `state.getFluidState().isEmpty()`；必要时检查 `state.canBeReplaced()`/碰撞形状。
- 置信度：确认。

### N-C04 [中] 非有限浮点（NaN/Infinity）缺少校验

- 位置：`Common/src/main/java/at/petrak/hexcasting/api/casting/area/AreaShape.java:143,185,253-255`；`OpSpawnParticles.kt:39-41`；`OpCreateDomain.kt:43-47,64,73-74`
- 问题：
  - `AreaShape.isDegenerate` 对球只判断 `radius < 0.5 || radius > MAX`，NaN 两边均为 false；
  - `AreaShape.deserialize` 直接读取 NBT 中的 NaN/Infinity 半径与 depth；`containsInPolygon` 中 `depth > this.depth + EPS` 在 depth 为 NaN/Infinity 时失效；
  - `OpSpawnParticles` 的 `abs(spread.x) > MAX_SPREAD` 对 NaN 恒 false，NaN spread 会传入 `sendParticles`。
  - 注意：`OpCreateDomain` 使用的 `getPositiveDouble` 对 NaN 判断 `0 <= double` 为 false，会抛 mishap，因此正常施法路径不能通过 NaN 半径创建领域；但非法 NBT 与其它 `getDouble` 入口仍可进入。
- 修复：在 `AreaShape` 构造/反序列化、`OpSpawnParticles` 等入口统一 `Double.isFinite` 校验；`isDegenerate` 对非有限值直接返回 true；`deserialize` 对非法值抛异常。
- 置信度：确认（反序列化与 NaN 比较逻辑）；`OpCreateDomain` 路径已收窄。

### N-C05 [低中] 地领域半价列表漏掉 `bonemeal` 动作

- 位置：`Common/src/main/java/at/petrak/hexcasting/common/casting/actions/spells/domain/DomainCastEnv.java:51-59`；文档 `Common/src/main/resources/assets/hexspoon/lang/en_us.json:173`
- 问题：文档明确列出地领域半价包括 “bonemeal”，但 `EARTH_ACTIONS` 只有 `edify` 等，没有 `hexcasting:bonemeal`。
- 核实：HexCasting 源码中 `edify`（`HexActions.java` 附近）与 `bonemeal` 是两个不同动作；`edify` 是催生“启迪之树”/树苗，不是骨粉催熟。
- 修复：`EARTH_ACTIONS` 补充 `HexAPI.modLoc("bonemeal")`；顺便核对其他三系列表是否有类似遗漏。
- 置信度：确认。

### N-C06 [低中] 施法界面滚动时未阻止翻动手中法术书

- 位置：`Common/src/main/java/dev/hexspoon/client/gui/HexSpoonSpellcastingScreen.kt:506`；对照 `:533-541`
- 问题：`mouseScrolled` 无条件调用 `ShiftScrollListener.onScroll(pDelta, false)`；`keyPressed` 已有 `patternSink == null` 保护，注释也写明嵌入式网格不得翻页。
- 影响：在剪接台等嵌入式界面滚动网格时，会触发手持法术书翻页/音效。
- 修复：仅在 `patternSink == null` 时调用 `ShiftScrollListener.onScroll`。
- 置信度：确认。

### N-C07 [低] 领域多源绑定覆盖、pending 丢弃、空列表泄漏

- 位置：`Common/src/main/java/at/petrak/hexcasting/common/casting/actions/spells/domain/AreaField.kt:184-205,272-275`
- 问题：`bind` 直接覆盖旧 `mediaSource` 且不通知旧源；`attachPendingSources` 只取第一个 pending；`unbind` 不移除空列表键。与既有 R-07 相关但为额外细节。
- 修复：维护源集合/栈；替换旧源前通知；处理全部 pending；`unbind` 后清理空键。
- 置信度：确认。

### N-C08 [低] 成书 iota 绕过 `maxStringLength`

- 位置：`Common/src/main/java/dev/hexspoon/api/BookPages.kt:19,25`
- 问题：`StringIota.makeUnchecked` 绕过服务器配置上限；若管理员调低 `maxStringLength`，读取长页成书得到超限 iota，后续持久化/反序列化可能被拒或损坏。
- 修复：使用 `StringIota.make` 并处理超限，或按配置截断；保证与反序列化使用同一上限。
- 置信度：确认。

### N-C09 [低] 无为转变 mishap 栈索引写错

- 位置：`Common/src/main/java/dev/hexspoon/actions/spells/OpIdleTransfiguration.kt:35`
- 问题：`argc = 2`，`args[1]` 为栈顶，反向索引应为 `0`，当前传 `1`。
- 修复：改为 `MishapInvalidIota.ofType(args[1], 0, "type.entity")`。
- 置信度：确认。

### N-C10 [低] 领域向下探测把植物、雪层、地毯、含水方块当作地面

- 位置：`Common/src/main/java/at/petrak/hexcasting/common/casting/actions/spells/domain/OpCreateDomain.kt:139-149`
- 问题：`groundDepth` 停止条件为 `!state.isAir && !state.liquid()`，未检查碰撞形状/固体属性；高草、花、雪层、地毯、火把、海带、水logged 方块都会终止探测，领域底面偏高。
- 修复：使用 `!state.getCollisionShape(level, pos).isEmpty()` 或 `state.isSolid()`，并排除 `!state.getFluidState().isEmpty()`。
- 置信度：确认。

## B.2 HexDebug / HexCassettes / MoreIotas（6 条）

### N-D01 [高] 剪接台默认选区为 Range(0,0) 且绘制图案未校验越界，可抛 IndexOutOfBounds

- 位置：`Fabric/src/main/java/gay/object/hexdebug/blocks/splicing/SplicingTableBlockEntity.kt:49,55-59,174-179,220-234`；`Selection.kt:29,89-93`
- 问题：`containerData` 初始全 0，`selection` 由 `fromRawIndices(0,0)` 得到 `Range(0,0)` 而非 `null`；`drawPattern` 先 `getData` 捕获旧 selection，再 `clampView`（只改 containerData，不改 `data.selection`），随后 `ReadWriteList.convertOrNull` 不校验选区边界，`drawPattern(pattern, data)` 中 `typedSelection.mutableSubList(list)` 对空列表调用 `subList(0,1)` 抛出 `IndexOutOfBoundsException`，该调用不在 `convertOrNull` 的 try/catch 内。
- 影响：新放置剪接台/空列表上绘制图案时服务端包处理抛出未捕获异常；新表格也会默认“选中第 0 项”。（与既有 D-05 相关，但根因是默认选区与缺少边界校验，单独列出。）
- 修复：`SplicingTableBlockEntity` 初始化时 `setSelection(null)`（或默认 -1）；`drawPattern`/`runAction` 在转换前重新读取并 clamp 选区；`ReadWriteList`/`ReadWriteListRange` 转换校验 `start/end` 在列表范围内。
- 置信度：确认。

### N-D02 [中] 剪接台嵌入网格不转发键盘绘制/别名快捷键

- 位置：`Fabric/src/main/java/gay/object/hexdebug/gui/splicing/SplicingTableScreen.kt:249-273`；`Common/src/main/java/dev/hexspoon/client/gui/HexSpoonSpellcastingScreen.kt:511-566`
- 问题：`SplicingTableScreen.keyPressed` 仅在 overlay 打开时转发全部按键，或单独转发 Ctrl+Space；overlay 关闭时 Q/W/E/A/D（键盘绘制）与 Ctrl+E（别名编辑）不会传给嵌入的 `HexSpoonSpellcastingScreen`。
- 影响：剪接台内无法使用键盘绘制图案和别名编辑；`keyReleased` 也未转发。
- 修复：`hasStaffItem` 时对未处理按键尝试转发给 `guiSpellcasting.keyPressed`（先处理剪接台自身快捷键或按条件转发）；同步转发 `keyReleased`。
- 置信度：确认。

### N-D03 [中] `get_personal_media` 对未启迪/禁用玩家返回哨兵值 -1919810

- 位置：`Common/src/main/java/gay/object/hexdebug/actions/OpGetPersonalMedia.kt:16-19`；`HexDebugAttributes.java:26`；`PersonalManaHolder.kt:65-70`；默认配置 `DEFAULT_PERSONAL_MEDIA_AFTER_ENLIGHTENED = true`（`HexSpoonConfig.kt:21`）
- 问题：`PERSONAL_MEDIA` 默认值为 `INIT_MEDIA_MARKER = -1919810.0`，只有调用 `PersonalManaHolder.getMedia()` 才通过 `tryContinue()` 把 marker 替换为缓存/0。默认配置下未启迪玩家不会调用 `getMedia()`，`OpGetPersonalMedia` 直接读 `getAttributeValue` 返回 -1919810；池禁用时同样。
- 修复：`OpGetPersonalMedia` 使用 `PersonalManaHolder.get(caster)?.getMedia() ?: 0` 或显式调用 `tryContinue()`；也可在属性读取入口统一处理 marker。
- 置信度：确认。

### N-D04 [低中] `OpActionString` 特殊图案使用不存在的 `rawhook` 翻译键

- 位置：`Common/src/main/java/ram/talia/moreiotas/common/casting/actions/strings/OpActionString.kt:30-37`
- 问题：代码返回 `hexcasting.action.rawhook.hexcasting:open_paren` 等键；HexCasting 0.11.4 语言文件中不存在该键，实际键为 `hexcasting.action.hexcasting:open_paren` 等（`SpecialPatterns` 已弃用/改为普通 Action）。
- 影响：对 Introspection/Retrospection/Consideration/Evanition 使用 `action_string` 返回原始键字符串。
- 修复：删除四个特殊分支走 `PatternShapeMatch.Normal` + `HexAPI.getActionI18n`，或改用正确键。
- 置信度：确认。

### N-D05 [中] 卡带/守护进程施法优先消耗个人媒质池，违反文档

- 位置：`Common/src/main/java/dev/hexspoon/mixin/MixinMediaHelper.java:20-34`；`Fabric/src/main/java/miyucomics/hexcassettes/CassetteCastEnv.kt:12,33-34`；文档 `en_us.json:23`
- 问题：Mixin 将 `PersonalManaHolder`（`consumptionPriority = Int.MAX_VALUE`）加入 `MediaHelper.scanPlayerForMediaStuff`；`CassetteCastEnv` 调用 `extractMediaFromInventory`（HexCasting `PlayerBasedCastEnv.java:151-152` 内部会走 `scanPlayerForMediaStuff`），因此卡带施法会先扣个人池。文档明确 “daemons still extract media solely from my inventory and blood”。
- 修复：为卡带施法环境提供不含个人池的媒质源列表（例如自行扫描物品栏/生命值，或让 Mixin 能识别并跳过卡带环境）。
- 置信度：确认（排序反转部分经核对上游 `MediaHelper` 为 sort+reverse，Mixin 行为正确；问题仅在卡带环境不应包含个人池）。

### N-D06 [高] 网络反序列化无界分配 + S2C 类型暴露给 serverbound

- 位置：`Fabric/src/main/java/miyucomics/hexcassettes/network/MsgCassetteSyncS2C.kt:29-35`；`Fabric/src/main/java/gay/object/hexdebug/networking/HexDebugMessages.kt:131-134,173-178`；`Fabric/src/main/java/dev/hexspoon/fabric/network/HexSpoonPacketHandler.java:50,54,124-125`；`NeoForge/src/main/java/dev/hexspoon/neoforge/network/HexSpoonNeoForgePacketHandler.kt:57-69,83-89`
- 问题：
  - `MsgCassetteSyncS2C.deserialize` 直接 `ArrayList<String>(count)`；`MsgSplicingTableNewDataS2C.deserialize` 直接 `List(buf.readVarInt())`，无长度上限；
  - Fabric 的 `registerType` 将所有包（含 S2C 类型）同时注册进 `serverboundPlay`；NeoForge 统一通道在 `handleServerbound` 中按 id 解码全部 `DECODERS`（含 S2C 类型），且在 `enqueueWork` 前于网络线程解码；
  - `MsgSplicingTableDrawPatternC2S.deserialize` 对 `buf.readNbt()!!` 直接 `!!`。
- 影响：恶意客户端发送小载荷并伪造巨大 `count` 即可触发服务端大数组分配/OOM；空 NBT 触发 NPE。属于远程 DoS/健壮性缺陷。（与既有 K-08、D-11 部分重叠，此条补充 serverbound 注册与 NeoForge 解码路径。）
- 修复：为所有 count 设置严格上限并检查 `readableBytes`；C2S/S2C 分开注册；NeoForge serverbound 只允许 C2S id 白名单；`readNbt` 判空并限制图案大小；解码异常转为断开/忽略。
- 置信度：确认。

## B.3 HexCreating（16 条）

### N-E01 [高] 缺少 `minecraft:mineable/pickaxe` 标签，金属方块用镐也不掉落

- 位置：`Fabric/src/main/java/pub/pigeon/yggdyy/hexcreating/blocks/HexCreatingBlocks.java:33-40,52-85`（NeoForge 同名文件相同）；两个加载器 `data/` 下均无 `minecraft/tags/block` 文件
- 问题：`metalProps()` 使用 `.requiresCorrectToolForDrops()`，但没有生成 `minecraft:mineable/pickaxe` 标签；生存模式用镐破坏这些方块不会掉落（对应 loot table 只掉方块自身）。
- 影响：`circle_inputer/outputer/amplifier`、`train_gate_frame/core`、`iota_reader/writer/connector/pack_observer`、`analytical_engine_*`、`domain_core` 等生存挖掘全部无掉落。
- 修复：在两个加载器添加 `data/minecraft/tags/block/mineable/pickaxe.json` 列出所有金属方块；或去掉 `.requiresCorrectToolForDrops()`。
- 置信度：确认。

### N-E02 [高] HexCreating 全部法术动作缺少距离校验

- 位置：`Fabric/src/main/java/pub/pigeon/yggdyy/hexcreating/cast/HexCreatingActions.kt:94-245`（NeoForge 同）
- 问题：各动作只 `args.getBlockPos(...)`，随后直接 `env.world.getBlockState/getBlockEntity`，没有 `env.assertVecInRange` 或 `env.assertPosInRangeForEditing`。对比 Common 的 `OpAdvancedPickup.kt:28` 正常调用 `assertPosInRangeForEditing`。
- 影响：可远程读取/修改任意坐标燃烧器、拆除/架设任意 TrainGate、强制加载并读取远处方块实体，造成越权修改、信息泄露和卡顿。
- 修复：每个坐标参数使用前 `env.assertVecInRange(Vec3.atCenterOf(pos))`；修改世界的动作使用 `assertPosInRangeForEditing` 并限制 `pos1/pos2` 距离。
- 置信度：确认。

### N-E03 [高] `CircleAmplifierBlock` 未实现 IBE/无 ticker，增幅器完全失效

- 位置：`Fabric/src/main/java/pub/pigeon/yggdyy/hexcreating/blocks/circle_amplifier/CircleAmplifierBlock.java:27-47,68-69`；`CircleAmplifierBlockEntity.java:8-12`；对照 `AnalyticalEngineKineticInterfaceBlock.java:13-18` 注释
- 问题：`CircleAmplifierBlock` 只实现 `ICircleComponent, EntityBlock`，未实现 `IBE<CircleAmplifierBlockEntity>`，也未重写 `getTicker`；其方块实体继承 `KineticBlockEntity`，没有 ticker 不会接入 Create 动力网络，`getSpeed()` 恒 0，`extend = abs(speed)/4` 恒 0，应力也不参与计算。
- 修复：实现 `IBE<CircleAmplifierBlockEntity>`（提供 `getBlockEntityClass/getBlockEntityType`），或重写 `getTicker` 调用 `be.tick()`。
- 置信度：确认。

### N-E04 [高] `loadModData`/`read` 阶段依赖 `level`：存档 iota 丢失，分析引擎可能 NPE

- 位置：`CircleInputerBlockEntity.java:42-59`；`SimpleIotaBlock.java:92-97`；`IotaWriteBlockEntity.java:92-105`；`IotaReadBehaviour.java:146-169`；`IotaWriteBehaviour.java:158-181`；`AnalyticalEngineControllerBlockEntity.java:509-535`（Fabric/NeoForge 对应位置相同）
- 问题：HexCasting `HexBlockEntity.loadAdditional` 直接调用 `loadModData`，而方块实体加载阶段 `level` 尚未设置：
  - `CircleInputerBlockEntity.loadModData` 的循环包在 `if (this.level instanceof ServerLevel)` 中，加载时全部跳过并把 `iotas` 置空 → 存档 iota 永久丢失；
  - `SimpleIotaBlock`、`IotaWriteBlockEntity`、读写行为同样因 `level` 为空/客户端 `ClientLevel` 而不反序列化；
  - `AnalyticalEngineControllerBlockEntity.loadModData` 把可能为 null 的 `serverLevel` 传给 `IotaType.deserialize`；HexCasting `EntityIota.deserialize`（`/tmp/HexCast261/.../EntityIota.java:85`）直接调用 `world.getEntity(uuid)`，遇到 EntityIota 时 NPE。
- 修复：不要在 `loadModData`/`read` 中依赖 `level`；保存原始 tag 并在首次服务端 tick/`setLevel` 后延迟反序列化；无法延迟时对 null `ServerLevel` 保护并回退 `GarbageIota`；客户端同步需在 `write(clientPacket=true)` 写出所需数据并在客户端安全反序列化。
- 置信度：确认。

### N-E05 [中] IOTA_READER / IOTA_WRITER 探知之镜客户端显示为空

- 位置：`IotaReadBehaviour.java:153,165`；`IotaWriteBlockEntity.java:97-104`；`HexCreatingClientRegistration.java:38-62`（NeoForge 同）
- 问题：`write` 在 `clientPacket` 时跳过 `targetIota`；`read` 要求 `level instanceof ServerLevel`，客户端 `ClientLevel` 恒不满足；写入器同理。探知之镜检查 `getTargetIota() != null` 永远失败，写入器显示 Null。
- 修复：`write` 在 `clientPacket` 也序列化 iota；`read` 为客户端提供不依赖 `ServerLevel` 的反序列化/显示路径。
- 置信度：确认。

### N-E06 [中] 黑板粘贴时跳过空白/旋转方块，空白不会蚀刻

- 位置：`AllBoardOperations.java:135-150`；`AllBoardPasters.java:110-123`（Fabric/NeoForge 同）
- 问题：`matcherFor` 把目标图案所有旋转以及空白 `SQUARE` 都加入 candidates，因此 `matcher.matches(handler.getStack())` 对空白/旋转方块也为 true；`AllBoardOperations` 遇到 matches 直接 `continue`，既不消耗候选方块也不替换/蚀刻。
- 影响：先放空白方块再粘贴时全部保持空白；旋转方向错误的方块不会纠正，只有空槽会被正确填充。
- 修复：仅在槽位已严格等于 `matcher.result()` 时跳过；空白/旋转方块应作为可匹配来源被替换为 `matcher.result()`，并正确消耗来源物品。
- 置信度：确认。

### N-E07 [中] Kelvin 加热类法术的 FADING/溢出/剩余燃烧时间问题

- 位置：`HexCreatingActions.kt:99-145`（Fabric/NeoForge 同）
- 问题：
  - `HeatGambit`/`SuperHeatGambit` 把 `FADING` 与 `NONE` 一起拒绝，但 Create 中 FADING 仍是正常燃烧（剩余燃烧时间 <125 tick），应允许续火；`SEETHING` 未拒绝，`HeatGambit` 的 `cast` 遇到 `SPECIAL` 直接返回但已扣媒质；
  - `abs(args.getInt(1, argc))` 对 `Int.MIN_VALUE` 仍为负；`targetTick + remainingBurnTime` 可能 int 溢出为负，`min(MAX, 负数)` 会把燃烧时间设为负值；
  - `NORMAL → SPECIAL` 分支直接 `min(MAX, targetTick)`，丢弃当前剩余燃烧时间，与已是 SPECIAL 分支不一致。
- 修复：仅拒绝 `NONE`（`HeatGambit` 可额外拒绝 `SEETHING` 避免无效扣费）；用 long 饱和加法并先 clamp；超热转换保留现有剩余时间；拒绝负数/非有限 tick。
- 置信度：确认（溢出/逻辑部分）；FADING 语义需对照 Create-Fly 6.0.9 源码/字节码最终确认。

### N-E08 [中] 黑板 `Container` 契约问题：截断堆叠、接受任意物品、`stillValid` 恒 false

- 位置：`BoardBlockEntity.java:30-33,99-107`；`BoardConnected.java:272-276`；`AllBoardOperations.java:116-121,149`
- 问题：`setItem` 直接接受任意 `ItemStack`（含 64 堆叠/非 `SQUARE`）；`setSquare` 遇到 `count > 1` 直接 `copyWithCount(1)`，多余物品静默销毁；`stillValid` 恒返回 `false`。漏斗/其他容器插入堆叠方块后，任意黑板操作都会丢 63 个物品。
- 修复：重写 `canPlaceItem`/`setItem` 只接受正确的单个 `SQUARE`；`setSquare` 对 `count > 1` 拒绝或返还/掉落多余物品；`stillValid` 按玩家与方块距离判断。
- 置信度：确认。

### N-E09 [中] 线缆卷轴成功后 `shrink(1)` 未清 NBT，堆叠卷轴残留旧连接坐标

- 位置：`IotaWireReelItem.java:52-64,104-110`（Fabric/NeoForge 同）
- 问题：`useOn` 直接往共享 `ItemStack` 写 `pos0/pos1/id0/id1/cur`；成功连接后 `shrink(1)` 只减数量，不清 NBT。若堆叠数 >1，剩余卷轴仍带旧 `pos1/id1`；下一次只点一个插座时 `cur==0` 分支只覆盖 `pos0/id0`，旧的 `pos1/id1` 仍在，潜行使用会连到旧目标或重复连接旧插座对。
- 修复：成功连接后清除这些 NBT 键；每次开始新连接时同时清掉 `pos1/id1`；或对 `stack.copy()` 修改后写回并在消耗前清理原 stack。
- 置信度：确认。

### N-E10 [中] 线缆连接器物品点击已有连接器时放错位置，且创造模式也消耗

- 位置：`IotaWireConnectorItem.java:26-53`（Fabric/NeoForge 同）
- 问题：类注释说“点击已有连接器的另一面可增加插座”，但代码始终 `targetPos = clickedPos.relative(clicked)`，从不检查 `clickedPos` 本身是否已是连接器；点击已有连接器面时实际目标是相邻方块（空气则多放一个连接器，否则 PASS）。另外 `stack.shrink(1)` 未判断创造模式。
- 修复：先判断 `level.getBlockState(clickedPos).is(IOTA_WIRE_CONNECTOR)`，是则在 `clickedPos` 上按点击面设置对应属性；仅点击方块不是连接器且相邻为空气时放置新连接器；`shrink` 前检查 `instabuild`。
- 置信度：确认。

### N-E11 [低中] `circle_amplifier` 方块状态缺少 `energized` 变体，模型缺失

- 位置：`Common/src/main/resources/assets/hexcreating/blockstates/circle_amplifier.json:1-30`；`CircleAmplifierBlock.java:28-41`；模型 `circle_amplifier_work.json` 未被引用
- 问题：方块定义 `ENERGIZED` 布尔属性，共 `facing × energized` 12 种状态，但 blockstate 只有 6 个 `facing=...` 变体；所有状态都匹配不到 variant，资源加载报缺失模型，充能工作模型也不会显示。
- 修复：为 6 个朝向分别补充 `facing=...,energized=false/true` 变体（base/work 模型），或改用 multipart。
- 置信度：确认。

### N-E12 [低] 紫水晶灯文档/语言键承诺的快捷键控制界面未实现

- 位置：`Common/src/main/resources/assets/hexcreating/lang/en_us.json:200,202`（zh_cn 同）；`AmethystLampBlock.java:21-62`；全工程无 `KeyMapping`/Screen/对应网络包
- 问题：语言文件与 Patchouli 页面写明按 `hexcreating.control_amethyst_lamp` 打开附近灯具控制界面，但实际只实现了扳手切换 `POWER`。
- 修复：实现快捷键 + 界面（或删除对应语言键与 Patchouli 描述）。
- 置信度：确认。

### N-E13 [低] 读取器/写入器在极低转速下被强制按 1 RPM 推进进度

- 位置：`IotaReadBehaviour.java:110`；`IotaWriteBehaviour.java:102`（Fabric/NeoForge 同）
- 问题：`Math.max(1L, Math.round(speed))` 使 `0 < speed < 0.5` 时按 1 RPM 推进，违背注释“进度随转速线性增长”。
- 修复：用 double 累积进度（`progress += speed` 后比较阈值）或按 `speed` 比例缩放，不要 `max(1L, ...)`；或明确最低转速阈值。
- 置信度：确认。

### N-E14 [低] 黑板被爆炸/活塞破坏时内部方块不掉落

- 位置：`BoardBlock.java:142-155`；`data/hexcreating/loot_table/blocks/board.json`（Fabric/NeoForge 同）
- 问题：黑板只在 `playerDestroy` 中手动掉落内部 `squares`；`getDrops`/`spawnAfterBreak`/`affectNeighborsAfterRemoval` 未处理内容物。爆炸、活塞、`/setblock` 等非玩家破坏路径只掉黑板本体，16 个槽位中的方块消失。
- 修复：在 `getDrops` 或通用移除钩子中掉落内部方块，并避免与 `playerDestroy` 重复掉落。
- 置信度：确认。

### N-E15 [低] Ponder `PatternDisplay.show` 存在潜在无限递归

- 位置：`HexPonderUtils.java:278-289`（Fabric/NeoForge 同）
- 问题：`if (per < 0 || per * strokes.size() >= duration) { show(duration, duration / strokes.size(), colors); return; }`。当 `duration <= 0` 时新 `per` 仍 <=0；当 `duration % strokes.size() == 0` 且初始 `per * size >= duration` 时，新 `per = duration/size` 使乘积恰好等于 `duration`，条件再次成立且 `per` 不再变化，无限递归最终 `StackOverflowError`。当前场景参数暂不触发，属潜在崩溃。
- 修复：增加 `duration <= 0` 保护；递归时保证 `newPer >= 1` 且严格小于原 `per`（或直接 `min(duration / size, per)` 并设终止条件）。
- 置信度：确认（潜在）。

### N-E16 [低中] 线缆连接器转发后无条件回送相邻方块，紧贴分析引擎会误判自环

- 位置：`IotaWireConnectorBlock.java:284-304`；`AnalyticalEngineControllerBlockEntity.java:267-275`
- 问题：`ConnectorBlockEntity.tryReceiveIotaPack` 转发后仍无条件把包回送给插座相邻方块；若该相邻方块正是发送者（分析引擎输出端口紧贴连接器），分析引擎在端口模式判断前先做 origin 自环检测，会误触发 `noteSelfLoop()`，连续 3 tick 后以 `PORT_CONFLICT` 暂停。
- 修复：转发时跳过来源终端/已访问终端；分析引擎对直接相邻连接器的回送做去重。
- 置信度：疑似（需实机或完整终端路径验证）。

## B.4 平台 / 资源 / 构建（4 条）

### N-P01 [中] NeoForge 的 Create 可选依赖版本范围与实际 Create: Adapted 1.31 不匹配

- 位置：`NeoForge/src/main/resources/META-INF/neoforge.mods.toml:60-65`；`NeoForge/build.gradle:86-90`
- 问题：`modId="create"` 声明 `versionRange="[6.0,)"`，而开发/构建实际使用 `create-adapted-26.1.2-1.31-public-external-assets.jar`（版本 1.31），永远不满足 `[6.0,)`。
- 影响：安装 Create: Adapted 1.31 时 NeoForge 依赖校验可能判定不兼容或软联动失效；Fabric 侧 `"create": "*"` 不受影响。
- 修复：改为实际支持的版本范围（如 `[1.31,)` 或 `*`），并确认 Create: Adapted 的 modId/version。
- 置信度：确认（版本范围错误；具体界面表现取决于 NeoForge）。

### N-P02 [低] hexcreating 缺少分析机状态与 5 个显示源翻译键

- 位置：`Common/src/main/resources/assets/hexcreating/lang/en_us.json:54-57,234-253`（zh_cn 同）；`AnalyticalEngineControllerBlock.java:83`；`HexCreatingDisplaySources.java:33-42`
- 问题：缺少 `hexcreating.analytical_engine.status` 及 `hexcreating.display_source.analytical_engine_status_display_source`、`..._pointer_display_source`、`..._stack_display_source`、`..._media_display_source`、`..._error_display_source`。
- 影响：右键分析机控制器与显示链接源列表显示原始键。
- 修复：中英文 lang 补齐 6 个键。
- 置信度：确认。

### N-P03 [低] 多处自定义 Mishap 翻译键缺失

- 位置：`Common/src/main/resources/assets/hexspoon/lang/en_us.json:154-157`（zh_cn 同）；`OperatorUtils.kt:25-26,42,74,103,109`；`AreaUtils.kt:15`；`OperatorExtractItem.kt:43`
- 问题：`MishapInvalidIota.of` 生成 `hexcasting.mishap.invalid_value.<name>`，`ofType` 生成 `...class.<name>`。HexCasting 0.11.4 与 hexspoon 的 lang 缺少 `invalid_value.double`、`invalid_value.string`、`invalid_value.numvecmat`、`invalid_value.class.area`、`invalid_value.class.booleannull`、`invalid_value.class.stringstringlist`、`invalid_value.class.blockitementityitemframeitem` 等键（`int.positive` 已存在，不缺失）。
- 影响：对应类型错误时 mishap 文本显示原始键。
- 修复：在 hexspoon 的 en_us/zh_cn 中补齐缺失键。
- 置信度：确认（缺失键名以实际 `of/ofType` 调用为准）。

### N-P04 [低] 配置项 `maxCassettes` 缺少 AutoConfig 翻译键

- 位置：`FabricHexSpoonConfig.java:80-81`；`NeoForgeHexSpoonConfig.java:80-81`；`Common/src/main/resources/assets/hexspoon/lang/en_us.json:294-330`（zh_cn 同）
- 问题：`maxCassettes` 带 `@ConfigEntry.Gui.Tooltip`，但两份 lang 均无 `text.autoconfig.hexspoon.option.server.maxCassettes` 及 `...@Tooltip`。
- 修复：补齐名称与 Tooltip 键。
- 置信度：确认。

---

# Part C：误报、已排除与需实机/外部源码确认项

## C.1 误报/不成立

1. **既有报告 E-06**：`getSignal(pos.relative(face), face)` 与原版 `Level.getBestNeighborSignal` 的调用方式一致，不是缺陷。
2. **既有报告 I-06**：当前 Scrying Lens 使用 `HexCreatingItems.IOTA_WIRE`，全仓库未找到报告所指写法。
3. **新增排查：`MixinMediaHelper` 排序反转**：HexCasting `MediaHelper.scanPlayerForMediaStuff` 本身是 `sortWith(::compareMediaItem)` 后 `reverse()`，Mixin 方式正确。
4. **新增排查：`OpSarielStrategy` 接受非 Pattern 列表必崩**：HexCasting `CastingVM.executeInner` 捕获 `Exception` 并转 mishap；只有 `Error`（如极端深层嵌套）才会外泄，已收窄为 N-C01 的健壮性问题。
5. **新增排查：`OpCreateDomain` NaN 半径**：`getPositiveDouble` 对 NaN 会抛 mishap，正常施法路径不可达；NaN 风险保留在 N-C04 的 NBT/`getDouble` 入口。

## C.2 需要实机或外部源码确认

- **A-02**：`AgeableMob#ageUp(int, boolean)` 在 26.1.2 中参数单位是秒还是 tick；本环境无 MC 源码。
- **K-06**：Fabric CCA `NEVER_COPY` 在跨维度/末地返回时的实际复制行为。
- **I-07**：Create 6.0.9 的罐/工作盆容量常量。
- **I-08**：Create Ponder 内部字段名与版本兼容性。
- **N-E07 的 FADING 语义**：需对照 Create-Fly 6.0.9 的 `BlazeBurnerBlockEntity.getHeatLevel()` 实现确认；溢出与剩余时间逻辑已由代码确认。
- **N-E16**：需实机复现“分析引擎输出端口紧贴连接器”的自环触发。
- **D-11 / N-D06 的部分网络行为**：需实际客户端发包验证。

## C.3 设计取舍/需产品确认

1. C-02 `/hexParse` 权限默认值（所有人 vs OP/配置）。
2. C-07 剪贴板拉取隐私（单人自动、多人确认/记忆）。
3. E-09 分析机逐图案执行时是否跨图案保留 VM/Image 状态。
4. M-04 实体查询半径上限（可配置上限而非硬拒绝）。
5. R-08 重心精度与领域 `area()` 定价口径。
6. A-02 成长法术（待 API 单位确认后决定是否改）。
7. N-C02 粒子法术计费（按文档还是按当前低成本）。

---

# Part D：修复优先级与验证建议

## D.1 P0（安全/崩溃/严重失效）

1. M-01 + C-03（矩阵 OOM）、M-02（字符串 repeat OOM）、M-03（正则注入/错误语义）。
2. A-01（Mixin 槽位改为 `3`，否则缓释锯功能失效/可能启动注入失败）。
3. C-01（剪贴板回包走正确网络栈）、C-02（`/hexParse` 权限配置）。
4. N-D06 + K-08（网络包无界分配、S2C 暴露给 serverbound、`readNbt()!!`）。
5. N-E04（`loadModData` 依赖 `level` 导致存档丢失/NPE）。
6. N-D01（剪接台默认选区越界）。
7. N-E02（HexCreating 动作无距离校验）、N-E01（无 mineable 标签导致不掉落）、N-E03（增幅器无 ticker）。

## D.2 P1（玩法状态与文档契约）

- D-01、D-02、D-03、R-01、R-02、R-03、R-04、A-02（确认后）、N-D03、N-D05、N-C03、N-C05、N-E05、N-E06、N-E07、N-E08、N-E09、N-E10。

## D.3 P2（功能失效/核心体验/资源）

- E-01、E-02、E-03、I-01、K-02~K-05、D-04、D-06~D-11、M-05~M-14、N-C01、N-C04、N-C06~N-C10、N-D02、N-D04、N-E11~N-E16、N-P01~N-P04。

## D.4 验证建议

- 纯逻辑问题（矩阵/字符串/选区/领域几何/计费）抽到 Common 并补单元测试。
- 每个修复同时覆盖 Fabric/NeoForge 两份重复实现，或先抽 Common。
- 依赖外部 API 的项（A-01、A-02、N-E07、K-06、N-E16）在准备齐 HexCasting/Create/MC 源码或实机环境后逐项验证。
- 资源类修复（N-E01、N-E11、N-P02~N-P04）可用数据包加载/资源校验或启动日志确认。
- 本次仅生成文档，未修改任何代码，未提交、未推送、未创建分支或 issue。
