# 版本说明

## 2.1.0 — 容量升级（正式发布）

发布日期：2026-12-23

适用：Minecraft 1.20.1 / Forge 47.4.x；Mekanism 10.4.16.80；Superb Warfare 0.8.9。

### 新增

- **容量升级（`mekanism_superb_works:capacity_upgrade`）**：物品可堆叠 64 个；机器最多安装 **2 个**；通过 **MEK 原生升级标签页/升级槽**安装（与速度/能量/气体/消音同级，使用 MEK 的安装/卸载/数量界面；不另开 GUI 槽位）。
  - 基础每格上限 64；**每个升级使 6×4 槽组每格堆叠上限 ×2**：1 个→128，2 个→256（满升级 4 组物品）。
  - **只作用于 6×4 槽组**（拆解输出组 / 装配输入组共用这组槽位）；单槽仍为 64。升级标签页的“可用升级”显示容量升级（品字形三方块图标）；已安装列表显示“容量升级”及数量（最高 2/2）；描述文本按 MEK 简洁风格只说明提高堆叠上限，不显示具体数值。
  - 装配单格超过 64 的配方（如 96/80）安装 1 个容量升级即可容纳；满 2 个支持 256。移除升级后现有超上限堆叠保留，后续插入按新上限限制。
  - 物品贴图沿用 MEK 升级插件风格（MIT 衍生，见 `NOTICE.txt`/`THIRD-PARTY.md`），中央图案为紧凑、边框相接的“品”字形三方块。
  - 机器被拆下时，容量升级随 MEK 原生 `componentUpgrade` 一并保存/恢复。
- 为让自定义升级走 MEK 原生升级槽，加入 `UpgradeMixin`（在 `Upgrade` 枚举末尾追加 CAPACITY）与 `UpgradeUtilsMixin`（升级图标/列表使用本模组物品）；枚举扩展方式参考 Mekanism: Empowered Core（MIT，新增许可文本 `licenses/third-party/MekanismEmpoweredCore-MIT.txt`）。
- **修复漏掉的 MEK 原生升级行为**：`CapacityUpgradeItem` 改为继承 `mekanism.common.item.ItemUpgrade`，因此与 MEK 升级插件一样支持**潜行 + 右键机器直接安装**（`ItemUpgrade.useOn` → `TileComponentUpgrade.addUpgrades`，按剩余可安装数消耗物品），并继承原生的“按住详情键查看描述 / 最多可安装：2”tooltip 与稀有度；不再手写 tooltip/`IUpgradeItem`。
- **与 MEK 10.4.16.80 源码对比去重**：删除自实现、改用 MEK 原生：① 自动弹出改用 `TileComponentEjector.setOutputData(configComponent, ITEM, GAS, ENERGY)` + `TileEntityConfigurableMachine.onUpdateServer` 原生 tick；② 循环音效改用 `TileEntityMekanism` 原生 `updateSound`/`canPlaySound`（不再自管 SoundInstance/冷却/`setRemoved`）；③ `getInfo` 非容量升级委托 `super.getInfo`（复用 MEK 默认 SPEED/倍率说明）。容量升级 Math/Mixin、配方循环与回收、幽灵提示、JEI 等 MEK 无对应功能的自有逻辑保留。
- 创造标签现在实际列出装配台与容量升级（之前标签为空）。
- GUI 槽位配色对齐 MEK：化学品输入槽改为 `DataType.INPUT`（红色），**不随模式切换变化**；气体侧配置改为 MEK 单罐 IO 方式（`setupIOConfig`，可逐面配置输入/输出/输入输出；提取谓词允许外部抽取）；标记槽改为青色 `SlotType.OUTPUT_2`（DARK_AQUA）。
- **机器六面贴图更新**：由 **1CEWOOD** 创作并提供（Copyright (C) 2026 1CEWOOD，GPL-3.0-only）的 32×32 像素六面贴图（`textures/block/assembly_table_{front,back,left,right,top,bottom}.png`）替换 2.0.16 的 MEK `steel_casing` 衍生占位贴图；模型改为 `minecraft:block/cube` 六面映射（正面屏幕与警示条、左右侧百叶、背面接口、顶部导轨、底部面板），随机器朝向旋转；物品模型复用该方块模型。设计稿“MSW 2.0.16”为旧版标注，本版本按 2.1.0 收录。
- 输出空间预演（`simulateInsert`）改用 6×4 槽组动态上限；基础无升级时行为仍为 64。
- SelfCheck 增至 **64 项**（新增容量上限算术边界检查）。

### 说明

- 容量升级默认配方参考 MEK 现有升级插件（有序 `G / A#A / G`；`G=#forge:glass/silica`、`A=#mekanism:alloys/infused`），中心材料改为钻石粉 `#forge:dusts/diamond`；配方文件 `data/mekanism_superb_works/recipes/capacity_upgrade.json`；创造标签中也可获取。
- 构建通过 `clean build`（离线环境可用 `--offline`）与 `SelfCheck: 64 checks, 0 failures`；本 Release 提供 jar、source zip 与 SHA-256（见 GitHub Release `v2.1.0`）。

### 已知限制 / 未逐项确认（2.1.0）

- 与同样扩展 Mekanism `Upgrade` 枚举的其他模组同时使用需要额外兼容验证（未与这类模组联合测试）；服务端与客户端均需安装本模组。
- 以下交互尚未逐项实机确认：Shift+点击类 GUI 交互（DUMP 清空、Shift+左键整组移动）、拆台物品逐字段回放/扳手、升级 GUI 拖入、外部气体管道/升级卡、逐面禁用/反向细节、红石 HIGH/LOW/PULSE 完整通电/断电切换、完整整合包 KubeJS 固定炮台覆盖、InstantUnify 实际配置回归、默认容量升级配方的工作台逐格合成流程（数据包加载已验证）。请以实际环境测试为准。
- 不提供自动匹配配方 / AE2 专用集成；不提供附加回收模式；旧 1.0.0 存档不兼容；整体美术仍可能继续调整。

## 2.0.16 — 首个公开版本

发布日期：2026-12-23

适用：Minecraft 1.20.1 / Forge 47.4.x；Mekanism 10.4.16.80；Superb Warfare 0.8.9。

### 内容

- 通用卓越装配台（`mekanism_superb_works:assembly_table`）：拆解 SBW 载具集装箱为材料；按已选配方装配载具/物品；拆解与装配原地切换。
- 拆解：单槽输入 → 6×4 输出；可选精准拆解（配方含 eligible rare 时能量 ×8、乙烯 ×4，并在未产出 rare 时保底 1 个）。
- 装配：必须先选配方（幽灵标记槽，支持 JEI 拖动/点击）；6×4 为输入、单槽为输出；输入按普通容器交互（无数量锁定）；每种材料 ≥ 所需即可开工，只消耗配方数量，多余材料保留；缺少数量以橙色显示在空槽中（客户端计算、无额外数据包）。
- 回收模型：加权概率 + 随机舍入；`q` 共享总保存率、`s_i` 每种物品独立在 min/max 间抽取、权重为概率倍率；所有条目均有概率产出，稀有物品在未开精准时概率较低；精准开启保底 1 个 rare。
- MEK 集成：侧配置、升级（速度/能量/气体/消音）、安全、红石检测（禁用/高/低/脉冲）、能量与乙烯、气体/能量槽、自动弹出、警告、音效、拆台掉落保留。
- JEI 可选：进度箭头上显示 JEI 原生“显示配方”提示并打开载具装配类别；标记槽空手左键/R 打开标记物品配方；标记槽保持物品 tooltip。
- 镐 `mineable/pickaxe`；中文配置注释；GPL-3.0-only 许可与第三方署名（见 `NOTICE.txt`/`THIRD-PARTY.md`）。

### 不提供

- 自动匹配配方 / AE2 专用集成：需先选配方；标准 ItemHandler 自动化按已选配方工作。
- 附加回收模式：仅上述加权概率模型。
- 最终美术：当前为占位风格。
- 旧 1.0.0 存档迁移（不兼容）。

### 已知未逐项实机确认

Shift+点击类修饰键交互（DUMP 清空/Shift+左键整组移动）、拆台物品逐字段回放/扳手、升级 GUI 拖入、外部气体管道/升级卡、逐面禁用/反向细节、红石 HIGH/LOW/PULSE 完整通电/断电切换、完整整合包 KubeJS 固定炮台覆盖、InstantUnify 实际配置回归；最新加权回收模型的概率以 SelfCheck 56 项与解析计算为准。请以实际环境测试为准。

### 构建

Java 17；`./gradlew clean build`（含 56 项 `selfCheck`）。
