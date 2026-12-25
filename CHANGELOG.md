# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## 0.1.6 - 2026-12-25

### Added

- 新增法术图案 **佛尔循环之策略**（`hexspoon:for_loop`，hexParse id `for_loop`，西南起始 `qaweedwaqqwde`）：出栈列表 iota、数字 iota 与任意 iota，以任意 iota 作为栈起始连续执行列表对应次数（上限 4096），附书页条目与中英文本。
- 移植 **Hex Spell Wheel**（法术轮盘）核心客户端功能：手持法术书按 `~` 打开轮盘、单层/紧凑双层布局、方形/圆形样式、页面翻页、Ctrl+点击施放副手/主手施法物品、Alt+点击设置图标、快捷栏与副手法术书页码/图标 HUD 提示。
- 新增法术轮盘配置界面与图标映射编辑（按页面名称或 iota hash 匹配，支持 `item:` 与 `sprite:` 图标），配置并入 `config/hexspoon/client.json` 的 `spellWheel` 节点。
- 配置入口改为包装界面，同时保留原 AutoConfig 常规设置与新的法术轮盘设置入口（Fabric ModMenu / NeoForge `IConfigScreenFactory`）。
- 支持一次性导入旧版 `hex-spell-wheel.v1.2.json` 以及 `hex-spell-wheel.properties` + `.txt` 配置，不覆盖已有配置且保留旧文件。

### Changed

- 整理 hexspoon 新增教程书条目（领域、粒子、拾取、高阶拾取、生活法术、坠落方块、移形换位、无为转变、三日凌空、无量空处、个人媒质、剪接台、`for_loop`）的分页与文字长度，避免文字过长触发自动缩字；领域条目改为先放两页介绍文字页，再连续排列具体图案页，详细机制放在图案之后的说明页；重撰无为转变、无量空处、三日凌空与领域教程书文案（中英双语），更贴近原版手札文风并补充领域重叠裁决等隐藏机制说明。
- **三日凌空**持续时间改为永久：移除 20 分钟自动熄灭倒计时，白昼持续至所有太阳被水、细雪或雨水熄灭，或被同维度新展开的三日凌空顶替；旧存档中未燃尽的白昼读档后同样转为永久。
- `pickup_item`（拾取物品）媒质消耗调整为 `DUST_UNIT / 8`（0.125 个紫水晶粉）。
- `/hexParse` 与 `/hexParse share` 默认权限等级调整为 0（未开启作弊/无 OP 即可使用，仍受服务端配置项控制）。
- 立方框架使用独立 16×16 贴图；网格音效坐标与跟随逻辑改用自建 `AbstractTickableSoundInstance` 子类实现，移除对应声音 Mixin。

### Fixed

- 修正上游 `prefer_hash` 开关误读写 `itemHints`、旧配置迁移读取错误路径、紧凑模式外圈页名数组越界、贴图图标路径重复拼接 `textures/` 与 `.png`、缺失语言键及配置界面重复扫描贴图/物品列表的问题。

## `0.1.5` - 2026-12-20

### Added

- 新增配置项：实体查询半径上限 `maxEntityQueryRadius`（默认 64）、`/hexParse` 与 `/hexParse share` 权限等级（默认 0，无需作弊/OP）。
- 新增双端 `hexcreating.mixins.json`，补齐注液器 `FillingBySpout` 兼容注入；补齐 `minecraft:mineable/pickaxe` 标签、`train_gate` 战利品表、12 个 `facing × energized` blockstate 变体，以及缺失的翻译键和 Patchouli `neoforge:conditions`。

### Changed

- 清理双端 `data/recipe`、`data/loot_table` 顶层重复副本共 104 个文件；`fabric.mod.json` 仓库地址改为 hexspoon 仓库并补充 Cardinal Components 依赖声明；NeoForge 离线构建支持属性覆盖与缺失告警，README 同步版本与构建说明。
- `pickup_item`（拾取）媒质消耗由 0.01 紫水晶粉调整为 0.125 紫水晶粉（1250 media）；`/hexParse` 命令默认权限等级改为 0，未开启作弊的单人存档也可使用。
- 立方框架（`hexcreating:cube_frame`）改用独立物品贴图（等距黄铜立方体线框 + 媒质核心），不再复用方块贴图 `slate_casing`。

### Fixed

- **MoreIotas**：矩阵分配、切分、求逆、指数与旋转轴校验；字符串长度、重复、替换、索引与基数校验；实体查询半径与 `argc` 校验；聊天缓存双端更新、清理、并发与全局/指定玩家区分；物品数量按 `maxStackSize` 校验；`StringIota` 写入前二次校验；混合列表与空值处理。
- **HexDebug / 剪接台 / 聊天**：剪接台默认选区与边界校验、按 `consumesMedia` 消耗媒质、槽位逐槽清空与承载物切换重建撤销栈、键盘与别名快捷键转发、同步与缓存清理；剪贴板网络发送改走平台网络层，补齐权限、长度、限频与严格数字解析，解析文件原子写入。
- **HexCassettes**：槽满不消耗卡带；延迟法术参数有限值与容差校验、到期施放前确认队列一致；死亡/断线清理队列并保留槽位；S2C 数据长度校验与标签长度限制。
- **领域与法术**：Sariel/Bai/Hei/Mahoraga 统一 owner 与范围校验；无量空处重复施加只延长结束时间并保留原始 NoAI；实体缺失保留记录重试与 NoAI 锁持久化；区域之馏化上限 256；停服清理不误持久化；领域几何有限值校验、向下探测排除流体与空碰撞；粒子计费按文档调整并排除含水方块；多源绑定改为栈并清理空键；成书 iota 按配置截断；无为转变 mishap 索引修正。
- **HexCreating**：分析机输入/输出队列持久化、容量不足整份拒绝、失败端口保留重试、状态与显示源同步；黑板逐槽清空、`readOnly` 拒绝写入、活字原位替换、通用移除钩子掉落活字；Kelvin 燃烧边界与负 tick 拒绝；线缆卷选择清空与维度校验、连接器点击面与创造模式豁免、连接器转发跳过来源方块；读写器进度按 1/100 RPM 线性累积；Ponder 反射失败回退公共 API 并增加递归与时长保护。
- **构建与资源**：修复 Patchouli 条件、翻译键、模型与 blockstate 缺失。
