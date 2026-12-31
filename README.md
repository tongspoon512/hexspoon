# HexSpoon

![封面](artwork/cover.jpg)

**HexSpoon** 是 [Hex Casting（咒法学）](https://github.com/gamma-delta/HexMod) 26.1.2 分支的非官方附属合集，把原本零散缝合在 HexCasting 移植版里的额外玩法整体抽离，做成一个独立的、Fabric / NeoForge 双加载器模组。

> 本体负责咒法的骨架，HexSpoon 负责往汤里加料。

- 模组 ID：`hexspoon`
- 版本：`0.2.0`
- 环境：客户端 + 服务端（键盘施法界面等部分内容仅客户端）
- 许可：MIT

## 依赖

| 类型 | Fabric | NeoForge |
| --- | --- | --- |
| 必需 | HexCasting `0.11.4`（26.1.2）、Fabric API、Fabric Language Kotlin、Cloth Config | HexCasting `0.11.4`（26.1.2）、Kotlin for Forge、Cloth Config |
| 可选 | Create（Create-Fly）、Patchouli、ModMenu、JEI | Create（Create: Adapted）、Patchouli |
| 软联动 | 未安装 Create 时不会触碰任何 Create 相关类 | 同左 |

## 内容

### 咒术拖延（来自 HexDebug）
- **剪接台**：把已画好的图案拆成笔画、可视化拼接与编辑。
- **个人媒质**：玩家自带媒质池，随启迪进度解锁，按配置自动回复，参与媒质扫描并拥有最高消耗优先级。
- **施法调度**：延后执行的咒术队列（`OpScheduleCall`），支持跨 tick 运行与玩家下线清理。

### 磁带（来自 HexCassettes）
- 可录制的咒术磁带：把图案序列录进磁带，随时播放。
- 槽位上限、死亡保留、重生同步、跨维度同步与进度触发。
- 磁带界面与快捷键。

### MoreIotas
- 字符串、矩阵、物品/物品类型、聊天前缀等额外 iota 类型与算术。
- 成书与书与笔可作为字符串列表 iota 读取。
- 矩阵尺寸、字符串长度、设置方块字符串开销、命名开销等配置。

### Create 联动（HexCreating）
- 领域咒核、媒质罐与流体能力，可由 Create 管道与注液器访问。
- 思想钥匙、分析引擎系列方块与操作图案。
- **调频**（`hexcreating:tune_frequency`）把玩家绑定到指定方块所属的 Create 物流网络；**发报**（`hexcreating:dispatch`）打开自建发报机界面，跨维度浏览绑定网络库存、搜索、加入发报单并填写蛙港地址发报，不依赖当前维度的库存终端。
- 仅在安装 Create 时注册，未安装时完全跳过。

### 自有法术
- **领域系**：风 / 火 / 水 / 土领域、欧几里得净化、萨莉尔策略、黑白无常策略、摩诃罗迦净化、领域蒸馏。
- **生活系**：繁殖、催熟、兴奋、无为转变。
- **移动与交互**：移形换位、拾取物品、进阶拾取、获得经验、坠落方块、布尔平面。
- **粒子**：`spawn_particles` / `spawn_bezier_particles`。
- **无下限**：`infinite_void`，领域锁定期间禁止目标施法。
- **咒力打击（黑闪）**（`hexspoon:curse_strike`，不依赖 Create）：对目标实体造成 5 点伤害；若同一 tick 内施术者先对其造成近战物理伤害，则取消原物理伤害，改为在 tick 末结算 `(物理伤害 + 5)^2.5` 的黑闪伤害（无视护甲与受击间隔，上限 10000）。
- **三阳漂移**、**新宿决战**挑战进度。

### 理智值系统
- 每个玩家单独保存的理智值（上限默认 100，随玩家存档持久化），默认在**屏幕右侧**显示竖向紫晶理智条（位置、尺寸、数值格式、暗角强度均可服务端配置）。
- 损耗来源：过载施法扣血、施法事故（令牌桶限速）、身处他人领域、自己的领域被抹除、无量空处命中与封锁、无为转变、拖延之策略推迟执行。
- 恢复来源：自然恢复、靠近紫水晶晶簇/紫水晶块、潜行右键紫水晶粉或紫水晶碎片、睡醒恢复。
- 理智过低会跌入濒裂与「失神」：失神期间短暂锁定施法、行动迟缓并弹出提示字幕。
- 二期玩法：**濒裂狂喜**（濒裂且未失神时任意手段施法 -70% 媒质、自然恢复减半）、**灵视**（新图案，n 秒内以紫色线框显示 64 格内紫水晶母岩与实体，可穿透方块与粒子特效）、**精神冲击 / 屏障护盾**（带 10 秒心智韧性防连发）、**梦魇实体**（心象 / 失形梦魇，零掉落）、**禁忌灵魂液 / 宁神药剂**、**梦境低语**字幕。
- 全部参数位于 `config/hexspoon/server.json` 的 `sanity` 节点（配置界面「服务端 → 理智值系统」），客户端不单独建理智配置文件，表现参数由服务端同步下发。
- 管理员命令：`/hexspoon sanity get|set|add|reset`。

### 物品
| 物品 ID | 说明 |
| --- | --- |
| `hexspoon:lens_assembly` | 探知透镜组，可查看多方块/实体并进入网格间距界面 |
| `hexspoon:slow_release_saw` | 缓释锯，已启迪玩家携带时禁止以消耗生命值的方式过载施法 |
| `hexspoon:soul_elixir` | 禁忌灵魂液：立即恢复 40 理智，随后 120 秒内所有理智损耗 ×1.5（易感期） |
| `hexspoon:calming_potion` | 宁神药剂：30 秒内自然恢复翻倍并清除易感期 |

> 由四个附属迁移而来的内容保留原有命名空间（`hexdebug:`、`hexcassettes:`、`hexcreating:`），以免破坏旧存档与资源引用；HexSpoon 新内容统一使用 `hexspoon:`。

### Hexcessible 施法界面
- 键盘直接输入图案（`awsedq` 六方向），带图案补全、别名与内联文档。
- 可调网格间距与自动补全数量。
- 无背景遮罩，世界画面直接透出。

### 新增策略法术
- **佛尔循环之策略**（id `hexspoon:for_loop`，hexParse 短名 `for_loop`，西南起始 `qaweedwaqqwde`）：出栈栈顶的列表 iota、次顶的非负整数（次数）与再下方的任意 iota，以该任意 iota 置于栈顶作为起始栈，把列表连续执行对应次数（最多 4096 次）。各轮之间栈自然延续、不重置也不收集结果列表；次数为 0 时不执行列表，任意 iota 留在栈顶。
- **理智之精思**（`hexspoon:sanity_get`，`qawqwd`）：压入施法者当前理智百分比（0～100），消耗 0.5 紫水晶粉。
- **守心之策略**（`hexspoon:sanity_stabilize`，`qwdwaq`）：按实际恢复的理智点数消耗媒质（每点 0.25 粉），失神锁期间不可用。
- **灵视**（`hexspoon:clairvoyance`，`awdqwq`）：n 秒内以紫色线框显示 64 格内紫水晶母岩与实体，线框可穿透方块与粒子特效显示，消耗 0.5×n 紫水晶粉。
- **精神冲击**（`hexspoon:psychic_shock`，`dwqawq`）：对目标玩家造成理智伤害并消耗自身少量理智；**屏障护盾**（`hexspoon:barrier_shield`，`wqawdq`）：30 秒护盾，下一次精神冲击减半、领域损耗减半。

### 法术轮盘（来自 Hex Spell Wheel）
- 手持法术书时按 `~`（可改键，归入 `hexspoon:binds` 分类）打开法术书轮盘。
- 单层模式：≤8 页直接显示页面，>8 页先显示章节；点击页面即可翻页。
- 紧凑双层模式：外圈页面 + 内圈章节，可选打开上次访问的章节；≤8 页时自动回退单层。
- 支持方形 / 圆形两种布局，以及外圈、内圈的散布、尺寸与半径参数。
- Ctrl+点击页面时施放另一只手中的 HexCasting 施法物品；Alt+点击可两次确认后为页面设置图标（另一手持物品作为图标，空手重置为纸图标）。
- 快捷栏与副手法术书显示当前页码和图标提示，可在配置中关闭。
- 图标支持物品与贴图（`item:` / `sprite:`），配置界面可增删改按页面名称或页面 iota hash 匹配的映射。
- 首次启动会尝试一次性导入旧版 `config/hex-spell-wheel.v1.2.json` 或 `hex-spell-wheel.properties` + `.txt`，不覆盖已有配置、不删除旧文件。

### HexParse
- `/hexparse` 命令：把图案文本或剪贴板内容解析为咒术，直接执行或写入物品。
- 客户端剪贴板双向互通。

### 教程书
- 除 Pehkui 外，剪接台、个人媒质、咒术拖延、磁带、MoreIotas、Create 联动、领域/生活/粒子等书页全部随本模组提供，自动叠加进咒法学指南书。
- 新增《咒力打击》与《调频与发报》条目（后者带 Create 双端加载条件），含中英双语文案。

## 配置

由 Cloth Config 生成，位于 `config/hexspoon/`。

`server.json`：

| 配置项 | 说明 |
| --- | --- |
| `maxCassettes` | 磁带槽位上限 |
| `personalMediaPool` | 是否启用个人媒质池 |
| `personalMediaMax` | 个人媒质池上限 |
| `personalMediaRegenStep` / `personalMediaRegenInterval` | 每次回复量与间隔（tick） |
| `personalMediaAfterEnlightened` | 启迪后是否启用 |
| `enablesMindEnvActions` | 是否允许心灵环境图案 |
| `bypassesSilencedEnvRestrictions` | 是否绕过静默环境限制 |
| `showDelayedSpellErrors` | 是否显示延迟咒术的错误 |
| `maxMatrixSize` / `maxStringLength` | 矩阵维度与字符串长度上限 |
| `setBlockStringCost` / `nameCost` | 设置方块字符串 / 命名的媒质开销 |
| `idleTransfigurationWhitelist` / `idleTransfigurationBlacklist` | 无为转变的白/黑名单 |
| `sanity` | 理智值系统全部参数（总开关、上限、失神、各类扣减/恢复倍率、紫水晶安抚、睡眠恢复、死亡策略、右侧理智条与暗角表现等） |

`client.json`：

| 配置项 | 说明 |
| --- | --- |
| `patternAutocompleteCount` | 补全候选数量 |
| `showPatternDocsInAutocomplete` | 补全列表内联显示图案文档 |
| `spellWheel` | 法术轮盘配置：`compact`、`openLast`、`itemHints`、`preferHash`、`allowEmpty`、`displayMode`、`outer`/`inner` 环形参数、`icons`/`hashIcons` 图标映射、`legacyMigrated` |

> 法术轮盘的完整设置界面可从模组配置入口进入（Fabric 通过 ModMenu，NeoForge 通过模组配置按钮），在其中选择“常规设置”或“法术轮盘设置”。
>
> 咒术网格间距不再出现在模组配置界面，改为每个玩家单独保存于玩家数据（随各自存档持久化，默认 1.0），使用探知透镜组在游戏内调整。

## 实现方式

HexSpoon 依赖 HexCasting，并通过 Mixin 注入少数组件，本体不会反向依赖本模组：

| 注入点 | 作用 |
| --- | --- |
| `PlayerBasedCastEnv#isVecInRangeEnvironment` | 自有领域视作额外施法范围 |
| `PlayerBasedCastEnv#extractMediaFromInventory` | 缓释锯拦截过载施法；统计过载扣血对应的理智损耗 |
| `PlayerBasedCastEnv#<init>` | 挂载理智系统的施法事故后置扩展 |
| `CastingEnvironment#precheckAction` | 无下限领域锁定与理智失神锁施法 |
| `MediaHelper#scanPlayerForMediaStuff` | 个人媒质池参与媒质扫描 |
| `ClientMessageHandlers#openSpellGui` | 改用 Hexcessible 施法界面 |
| `ClientMessageHandlers#newSpellPattern` | 服务端图案更新转发给新界面 |
| `GridSoundInstance#tick` | 施法界面环境音延续与跟随鼠标 |
| `FabricXplatImpl` / `NeoForgeXplatImpl#findDataHolder` | 成书作为 iota 数据源 |

## 构建

本仓库与 HexCasting 仓库并列存放（默认目录名 `HexMod`）：

```
/home/tongsun9
├── HexMod/        # HexCasting 本体，需先构建
└── hexspoon/      # 本仓库
```

`libs/` 下的依赖通过相对符号链接指向 `../HexMod` 的产物与 `HexMod/libs`：

- `libs/hexcasting-{fabric,neoforge}-26.1.2-0.11.4.jar`
- `libs/patchouli-*.jar`、`libs/create-fly-*.jar`
- `libs/create-adapted-deps/*.jar`

构建：

```bash
# 先在本体仓库构建
cd ../HexMod && ./gradlew :Fabric:jar :NeoForge:jar

# 再构建 HexSpoon
cd ../hexspoon && ./gradlew :Fabric:jar :NeoForge:jar
```

产物：

- `Fabric/build/libs/hexspoon-fabric-26.1.2-0.1.6.jar`
- `NeoForge/build/libs/hexspoon-neoforge-26.1.2-0.1.6.jar`

### NeoForge 离线构建前置

NeoForge 模块默认复用本机 Minecraft 实例的 NeoForge 26.1.2.85 依赖（`~/instances/`），不联网拉取官方 NeoForge 构件；缺少对应文件时可通过 Gradle 属性覆盖路径（写在 `gradle.properties` 或命令行 `-P`）：

| 属性 | 默认值 | 用途 |
| --- | --- | --- |
| `neoForgeLocalPatchedJar` | `~/instances/libraries/net/neoforged/minecraft-client-patched/26.1.2.85/minecraft-client-patched-26.1.2.85.jar` | NeoForge 补丁后的 Minecraft 客户端 jar |
| `neoForgeLocalMcJar` | 回退为 `~/instances/versions/26.1.2-NeoForge/26.1.2-NeoForge.jar` | 未找到补丁 jar 时使用的合并 Minecraft jar |
| `neoForgeLocalUniversalJar` | `~/instances/libraries/net/neoforged/neoforge/26.1.2.85/neoforge-26.1.2.85-universal.jar` | NeoForge 通用 jar |
| `neoForgeLocalLibraries` | `~/instances/libraries` | 依赖库根目录 |
| `neoForgeLocalVersionJson` | `~/instances/versions/26.1.2-NeoForge/26.1.2-NeoForge.json` | 版本清单（用于解析依赖库列表） |
| `kotlinForForgeJar` | `~/instances/versions/26.1.2-NeoForge/mods/kotlinforforge-6.5.0-all.jar`（缺失时自动匹配同目录 `kotlinforforge-*-all.jar`） | Kotlin for Forge |
| `createNeoForgeJar` | `~/instances/versions/26.1.2-NeoForge/mods/create-adapted-26.1.2-1.31-public-external-assets.jar`（缺失时自动匹配同目录 `create-adapted-*.jar`） | Create: Adapted（可选） |

> 该离线方式暂未替换为官方 NeoForge Gradle 插件/仓库依赖；若需在无本机实例的环境构建，请先提供上述属性指向的 jar 文件。

## 目录结构

```
Common/   平台无关代码：API、配置、领域/法术、HexParse、Hexcessible 界面、mixin
Fabric/   平台实现：入口、注册、网络、CCA、客户端初始化、事件
NeoForge/ 平台实现：入口、注册、网络、附件、客户端初始化、事件
artwork/  封面与图标源文件
libs/     依赖 jar 的符号链接
```

## 致谢

- [Hex Casting](https://github.com/gamma-delta/HexMod) 及其作者
- [HexDebug](https://github.com/object-Object/HexDebug)、[HexCassettes](https://github.com/miyucomics/HexCassettes)、[MoreIotas](https://github.com/ram-talia/MoreIotas)、[HexCreating](https://github.com/yggdyy/HexCreating) 原作者
- Create、Patchouli 等前置模组作者

理智值系统的部分彩蛋文案致谢（引用与改写来源）：
- [SCP-3001《Red Reality / 红现实》](https://scp-wiki.wikidot.com/scp-3001)（[中文译文](https://scp-wiki-cn.wikidot.com/scp-3001)，SCP Wiki，CC BY-SA 3.0 协议，原作者与译者见条目页信息栏）：用于《回环之外》章末斜体彩蛋与濒裂提示字幕。
- H. P. Lovecraft《克苏鲁的呼唤》（*The Call of Cthulhu*）与《星之彩》（*The Colour Out of Space*）、Frank Belknap Long《廷达罗斯之犬》（*The Hounds of Tindalos*）（公有领域文本）：用于理智条目引言以及失神、无量空处的提示字幕。

封面由 AI 生成，可自由用于本模组的发布页。
