# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## `0.1.5` - 2026-12-20

### Added

- 新增配置项：实体查询半径上限 `maxEntityQueryRadius`（默认 64）、`/hexParse` 与 `/hexParse share` 权限等级（默认 OP 2）。
- 新增双端 `hexcreating.mixins.json`，补齐注液器 `FillingBySpout` 兼容注入；补齐 `minecraft:mineable/pickaxe` 标签、`train_gate` 战利品表、12 个 `facing × energized` blockstate 变体，以及缺失的翻译键和 Patchouli `neoforge:conditions`。

### Changed

- 清理双端 `data/recipe`、`data/loot_table` 顶层重复副本共 104 个文件；`fabric.mod.json` 仓库地址改为 hexspoon 仓库并补充 Cardinal Components 依赖声明；NeoForge 离线构建支持属性覆盖与缺失告警，README 同步版本与构建说明。

### Fixed

- **MoreIotas**：矩阵分配、切分、求逆、指数与旋转轴校验；字符串长度、重复、替换、索引与基数校验；实体查询半径与 `argc` 校验；聊天缓存双端更新、清理、并发与全局/指定玩家区分；物品数量按 `maxStackSize` 校验；`StringIota` 写入前二次校验；混合列表与空值处理。
- **HexDebug / 剪接台 / 聊天**：剪接台默认选区与边界校验、按 `consumesMedia` 消耗媒质、槽位逐槽清空与承载物切换重建撤销栈、键盘与别名快捷键转发、同步与缓存清理；剪贴板网络发送改走平台网络层，补齐权限、长度、限频与严格数字解析，解析文件原子写入。
- **HexCassettes**：槽满不消耗卡带；延迟法术参数有限值与容差校验、到期施放前确认队列一致；死亡/断线清理队列并保留槽位；S2C 数据长度校验与标签长度限制。
- **领域与法术**：Sariel/Bai/Hei/Mahoraga 统一 owner 与范围校验；无量空处重复施加只延长结束时间并保留原始 NoAI；实体缺失保留记录重试与 NoAI 锁持久化；区域之馏化上限 256；停服清理不误持久化；领域几何有限值校验、向下探测排除流体与空碰撞；粒子计费按文档调整并排除含水方块；多源绑定改为栈并清理空键；成书 iota 按配置截断；无为转变 mishap 索引修正。
- **HexCreating**：分析机输入/输出队列持久化、容量不足整份拒绝、失败端口保留重试、状态与显示源同步；黑板逐槽清空、`readOnly` 拒绝写入、活字原位替换、通用移除钩子掉落活字；Kelvin 燃烧边界与负 tick 拒绝；线缆卷选择清空与维度校验、连接器点击面与创造模式豁免、连接器转发跳过来源方块；读写器进度按 1/100 RPM 线性累积；Ponder 反射失败回退公共 API 并增加递归与时长保护。
- **构建与资源**：修复 Patchouli 条件、翻译键、模型与 blockstate 缺失。
