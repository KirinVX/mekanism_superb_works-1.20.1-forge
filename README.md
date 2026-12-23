# 通用机械：卓越工坊（Mekanism: Superb Works）

面向 **Minecraft 1.20.1 / Forge 47.4.x** 的 **Mekanism × Superb Warfare** 附属机器：
`mekanism_superb_works:assembly_table`（通用卓越装配台 / Superb Assembly Table）。

**版本：2.1.0（已发布；最新 Release 为 2.1.0）**

> **NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.**
> 本项目不是 Mekanism 或 Superb Warfare 官方作品，也未获其背书。
> 源码与对应源：https://github.com/KirinVX/mekanism_superb_works-1.20.1-forge

## 前置与许可

| 项 | 值 |
| --- | --- |
| 强制前置 | Mekanism `10.4.16.80`（`[10.4.16,10.5)`）；Superb Warfare `0.8.9`（`[0.8.9,0.8.10)`） |
| 可选 | JEI `15.x`（原生“显示配方”悬停/点击、标记槽左键/R 查配方；编译期 `compileOnly`）；InstantUnify（标签统一兼容） |
| 本项目许可 | 自有代码与除下述 MIT 衍生贴图/音效外的原创资源：**GPL-3.0-only**（`LICENSE.txt`）；版权人 KirinVX；每个 Release 随附对应 source zip |
| 机器贴图 | 六面贴图由 **1CEWOOD** 创作并提供（Copyright (C) 2026 1CEWOOD；GPL-3.0-only） |
| 第三方 | Mekanism（MIT）机器框架/组件、`crusher.ogg` 音效、`upgrade_energy.png` 衍生容量升级贴图（署名见 `NOTICE.txt`、`THIRD-PARTY.md`、`licenses/third-party/Mekanism-MIT.txt`）；Mekanism: Empowered Core（MIT）的 Upgrade 枚举扩展/Mixin 技术思路（见 `licenses/third-party/MekanismEmpoweredCore-MIT.txt`）；JEI（MIT，可选、不打包）；Superb Warfare（其 mods.toml 声明 GPL v3.0）仅运行期只读反射，不打包/不链接 |

对应源码随 Release 的 source zip 提供，也可从上述仓库获取；单独取得 jar 时可按 GPLv3 第 6 条从仓库/Release 获取源码。

版本门：依赖元数据给出兼容区间，但运行期 `VersionGate` 只接受**核心版本恰为 0.8.9 / 1.0.0**（可带 `-`/`+` 后缀）；例如 SBW 0.8.9.1 会被拒绝并导致配方索引为空，InstantUnify 1.0.0.1 会回退标签。

## 功能

- **一台机器、原地换向**：模式开关在拆解 ↔ 装配间切换；切换不锁物品、不重置逐面 I/O 配置。
- **拆解**：单输入槽放入 SBW 载具集装箱 → 6×4（24 槽）输出材料；可选**精准拆解**（只对拆解生效）。
- **装配**：必须先在幽灵标记槽选定一个配方（点击标记槽或 JEI 拖动）；6×4 变为输入槽，单槽为输出。
  - 输入槽按普通容器交互（无数量锁定）：手动/Shift 点击/漏斗均可整组放入；
  - 只接受该配方所需的物品/标签；标记为空、配方无效或物品不属于配方时整体拒绝；
  - 开工条件：配方每个材料数量 **≥ 所需**；完成时只按配方数量消耗，剩余材料留在输入槽；
  - 幽灵预览：客户端按无序配方计算仍缺少的数量，**仅显示在空槽**；缺少数量为**橙色**并带深色底，真实材料保留原版白色实际计数；不额外发送数据包；
  - 状态栏第三行显示“配方：空 / 配方：已选”；悬停标记槽显示已标记物品 tooltip；空手左键或 R 打开该物品的 JEI 配方（非作弊查询）；携带物品左键设置/更换标记；Shift+点击清空按钮清除标记。
  - **不提供自动匹配**：没有标记时输入槽锁定；请先选定配方，并让自动化按该配方投料。
- **容量升级（大缓存）**：`mekanism_superb_works:capacity_upgrade`（物品可堆叠 64，机器最多安装 2 个）通过 **MEK 原生升级标签页/升级槽**安装（与速度/能量/气体/消音同级；不另开 GUI 槽位），支持 MEK 原生安装进度/卸载与数量显示；物品继承 MEK 原生 `ItemUpgrade`，**潜行 + 右键机器**可直接安装，tooltip 沿用“按住 Shift 查看详情 / 最多可安装：2”原生样式。
  - 基础每格上限 64；**每个升级使 6×4 槽组每格堆叠上限 ×2**：1 个→128，2 个→256（满升级 4 组）；**只作用于 6×4 槽组**（拆解时输出组、装配时输入组同一组槽位），单槽仍为 64。
  - 装配所需材料单格超过 64（如整合包装配配方的 96/80）时，安装 1 个容量升级即可让单格容纳 128；满 2 个支持 256。
  - 升级标签页的“可用升级”中显示容量升级（品字形三方块图标）；安装后列表显示“容量升级”及数量（最高 2/2）。描述文本保持 MEK 简洁风格，只说明提高 6×4 槽位堆叠上限，不列出具体数值。移除升级后，已超过新上限的现有堆叠不会被删除，但后续插入/合并受新上限限制。
- **回收**：唯一模式为“加权概率 + 随机舍入”：
  - `q`：共享总保存率（`quantity_rate_min..quantity_rate_max`）；`s_i`：每种物品独立种类保存率（`retention_rate_min..retention_rate_max`）；
  - 权重 = 概率倍率：`w_i = min(1, weight_i / max(1, default_weight))`；`p_i = q/10000 × s_i/10000 × w_i`；
  - 产出：`amount × p` 的整数部分必出，小数部分按概率额外产出 1 个（随机舍入）；上限为 `amount`；
  - 低权重/稀有物品未开精准时仍有概率，但概率较低；精准开启时若配方含 eligible rare（`rare && weight>0`）且本次无 rare 产出，则均匀选一个保底 1 个；精准费用倍率（默认 8× 能量 / 4× 乙烯）仅对拆解且配方含 eligible rare 时生效；
  - 全部输出权重为 0 时拒绝整单（不耗材料/能量/气体）；`weight=0` 的单项永不产出。
- **MEK 机制**：机器基类/GUI/侧配/升级/安全/红石检测/消音/警告/气体与能量管理继承自 MEK；能量/乙烯按 tick 消耗；**红石检测按钮生效**（禁用/高/低/脉冲；不满足时状态“红石待机”，不耗能、不推进、保留进度与待处理产物）；自动弹出使用 **MEK 原生 `TileComponentEjector`**（物品/气体/能量按输出面与各配置的“弹出”开关；与 MEK 机器行为一致）；循环音效使用 **MEK 原生 `TileEntityMekanism` 声音路径**（激活播放/停用停止/消音与冷却）；拆解输出/装配输出可被漏斗等抽取。
- **安全与边界**：输出槽放不下整单结果时，不放入任何产物、不消耗输入，保留 pending 结果与输入，状态“空间不足”；腾出空间后自动继续。结果全部被保存率舍去（0 个物品）时正常消耗输入。
- **GUI 槽位配色（MEK 风格）**：化学品输入槽固定为 **INPUT 红色**（不随拆解/装配模式变化），气体按 MEK 化学罐方式逐面配置输入 / 输出 / 输入输出；标记槽为**青色**（DARK_AQUA）；6×4 / 单槽仍按输入红、输出蓝边框随模式切换。
- **机器贴图**：32×32 六面像素贴图（正面屏幕与警示条、左右侧百叶、背面接口、顶部导轨、底部面板；由 **1CEWOOD** 提供），六面模型随机器朝向旋转；物品栏沿用同一方块模型。
- **其它**：镐 `mineable/pickaxe`；拆台按 MEK loot `copy_nbt` 保留内容物/气体/能量/升级/配置/自定义状态；中文配置注释。

## 不在范围 / 已知限制

- **自动匹配配方**：不提供；空标记装配永远锁定，必须选配方。没有 AE2 专用集成/自动供给；任何标准 ItemHandler 自动化按已选配方投料/取产物。
- **附加回收模式**：不提供；仅“加权概率 + 随机舍入”单一模型。
- **美术**：机器六面贴图已更新为 **1CEWOOD** 提供的 32×32 像素风格；容量升级图标沿用 MEK 升级插件衍生样式；GUI 使用 MEK 原生界面，最终整体美术仍可能继续调整。
- **旧 1.0.0 存档**：不兼容，不提供迁移。
- **容量升级获取**：默认合成配方参考 MEK 现有升级插件，中心材料改为钻石粉：有序合成 `G / A#A / G`，其中 `G=#forge:glass/silica`、`A=#mekanism:alloys/infused`、`#=#forge:dusts/diamond`；也可从创造标签获取。配方文件：`data/mekanism_superb_works/recipes/capacity_upgrade.json`。
- **Upgrade 枚举扩展兼容性**：容量升级通过 Mixin 在 Mekanism 的 `Upgrade` 枚举末尾追加常量（与 Mekanism: Empowered Core 同类技术）；与同样扩展该枚举的其他模组同时使用时需要额外兼容验证（未与这类模组联合测试）。服务端/客户端都需安装本模组。
- 以下交互尚未逐项实机确认：Shift+点击类 GUI 交互（DUMP 清空、Shift+左键整组移动）、拆台物品逐字段回放/扳手、升级 GUI 拖入、外部气体管道/升级卡、逐面禁用/反向细节、红石 HIGH/LOW/PULSE 完整通电/断电切换、完整整合包 KubeJS 固定炮台覆盖、InstantUnify 实际配置回归、默认容量升级配方的工作台逐格合成流程（数据包加载已验证）。请以实际环境测试为准。

## 配置

配置文件：`config/mekanism_superb_works.toml`（首次启动生成中文注释模板）。主要键与默认值：

- `[usage] assembly_table`（J/t，默认 `"2500"`）；`[storage] assembly_table`（J，默认 `"5000000"`）；
- `[precision] energy_multiplier`（8）、`gas_multiplier`（4）；
- `[work] cycle_ticks`（200）；`[gas] per_cycle_mb`（200）、`capacity_mb`（1000）；
- `[features] dismantle_non_container`、`assemble_non_container`（均默认 true；分别控制物品结果/非集装箱配方）；
- `[retention] quantity_rate_min/max`、`retention_rate_min/max`（默认均 10000）、`default_weight`（默认 10）、`weights`；
  无效值回退默认并写入日志；单人进世界时房主可见聊天警告；`min>max` 两者回退 10000；旧 `mode`/`auto_match`/`retention_rate` 键会被忽略并提示。

回收与权重模型详见 `docs/RETENTION.md`；完整设计见 `docs/DESIGN.md`。

## 构建与自检

需要 **Java 17**；通过 `JAVA_HOME` 或环境配置指定 JDK 17，不要把本机 JDK 路径提交到 `gradle.properties`。

```powershell
.\gradlew.bat clean build --console=plain
.\gradlew.bat selfCheck --console=plain
```

- `build` 包含 `selfCheck`（64 项）。
- Mekanism 依赖来自 `https://modmaven.dev/`；JEI API 来自 `https://maven.blamejared.com/`（仅 `compileOnly`，不会打入 jar）；SBW 仅运行期反射，不参与编译。
- 发布产物：GitHub Releases（`v2.1.0`：jar、source zip、SHA-256）；对应源码也可从仓库获取。

## 文档

- [设计基线](docs/DESIGN.md)
- [回收与权重模型](docs/RETENTION.md)
- [版本说明](docs/RELEASE-NOTES.md)
- [第三方组件与许可](THIRD-PARTY.md) / [NOTICE](NOTICE.txt)
