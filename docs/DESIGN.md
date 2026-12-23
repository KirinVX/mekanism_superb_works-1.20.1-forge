# Mekanism: Superb Works — 当前设计基线（2.0.16）

本文描述**当前实现**（2.0.16，首个公开版本）。
任何与代码不一致之处以代码为准并应修正本文；发布前已按代码核对。

## 1. 身份、依赖与许可

| 项 | 值 |
| --- | --- |
| modid / 命名空间 / 工程 | `mekanism_superb_works` / `mekanism_superb_works-1.20.1-forge` |
| 中文 / 英文展示名 | 通用机械：卓越工坊 / Mekanism: Superb Works |
| 方块 ID | `mekanism_superb_works:assembly_table`（中文“通用卓越装配台”） |
| 版本 | 2.0.16（封版候选） |
| Minecraft / Forge | 1.20.1 / Forge 47.4.x（编译 47.4.10） |
| 强制前置 | Mekanism 10.4.16.80（mods.toml `[10.4.16,10.5)`）；Superb Warfare 0.8.9（`[0.8.9,0.8.10)`） |
| 可选前置 | JEI 15.x（`compileOnly`；运行时可选）；InstantUnify 1.0.0（标签统一；运行时可选） |
| 本项目许可 | 自有代码与原创资源 **GPL-3.0-only**（`LICENSE.txt`）；版权人 KirinVX（`NOTICE.txt`） |
| 第三方 | Mekanism MIT（机器框架/组件、`crusher.ogg` 音效、由 `steel_casing` 修改的方块贴图）；JEI MIT（仅可选、不打包）；Superb Warfare 其 mods.toml 声明 GPL v3.0，仅运行期只读反射，不打包/不链接。详见 `THIRD-PARTY.md`、`licenses/third-party/` |

本项目为独立附属模组，不是 Mekanism 或 Superb Warfare 官方作品。

## 2. 机器与模式

- 一台 `Assembly Table`：`AssemblyTableBlock extends BlockTile`；`AssemblyTableTile extends TileEntityConfigurableMachine`；`AssemblyTableContainer extends MekanismTileContainer`；`AssemblyTableScreen extends GuiConfigurableTile`。
- 方块属性：`AttributeStateFacing`、`ACTIVE`、`INVENTORY`、`REDSTONE`、`SECURITY`、`COMPARATOR`、`AttributeGui`、`AttributeSound`、`AttributeUpgradeSupport(SPEED, ENERGY, GAS, MUFFLING)`、`AttributeEnergy`。
- 拆解（DISMANTLE，默认）：单槽（`SINGLE`）输入集装箱 → 6×4（24 槽，`GRID`）输出材料；可选精准拆解。
- 装配（ASSEMBLE）：必须在幽灵标记槽选定配方；6×4 为输入，单槽为输出；精准开关在装配下只保存状态、不发生作用。
- `cycleMode()`/`toggleMode()`：原地换向；重置当前周期与 pending、保留槽内物品、**不重置逐面 I/O 配置**（`configureItemRoles` 快照并恢复 ITEM 各面 `DataType`）；若槽内已有物品则 `hintTicks=100`（状态栏显示“请检查槽位”约 5 秒）。
- `togglePrecision()`：拆解模式下切换精准会重置当前周期（已耗能量/气体不退）；装配下仅保存开关。

## 3. GUI 布局与交互

- 面板 `176×238`（`dynamicSlots=true`；`inventoryLabelX=8`、`inventoryLabelY=144`、`titleLabelY=5`）；容器 `getInventoryYOffset()=156`。
- `AssemblyTableTile` 常量：
  - 网格：`GRID_X=8, GRID_Y=59, GRID_COLS=6, GRID_ROWS=4, GRID_SIZE=24`（18 GUI 间距）；
  - 单槽：`SINGLE_X=152, SINGLE_Y=77`（右缘 168 对齐物品栏）；
  - 标记：`MARKER_X=131, MARKER_Y=16`；DUMP：`DUMP_X=128, DUMP_Y=38`；
  - 迷你气体条：`GAS_BAR_X=127, GAS_BAR_Y=93, W=8, H=14`（`GuiChemicalBar`）；气体槽：`GAS_SLOT_X=124, GAS_SLOT_Y=113`（`OUTPUT_2` 青色 + `SlotOverlay.MINUS`，`GuiTankBar` 滴管）；
  - 能量条：`ENERGY_BAR_X=163, ENERGY_BAR_Y=14`（右缘 168）；能量槽：`ENERGY_SLOT_X=8, ENERGY_SLOT_Y=36`；
  - 进度箭头：`PROGRESS_X=119, PROGRESS_Y=82`（`GuiProgress` 28×8：拆解 `SMALL_LEFT`，装配 `SMALL_RIGHT`；常驻显示，方向随模式，进度取 `getScaledProgress`）；
  - 状态面板：`STATUS_X=27, STATUS_Y=14, STATUS_W=88, STATUS_H=40`（`GuiInnerScreen`，三行：状态 / 模式 / 配方）；精准开关：`GuiDigitalSwitch(97,26)`、`LOWER_ICON`、透明 `precision.png`，tooltip 仅“精准拆解”；
  - 模式开关：`ToggleButton(7,14)`；能量/侧配/安全/升级/传输配置标签由 MEK 基类自动提供；红石检测标签由 `Attributes.REDSTONE` 自动添加。
- 槽组边框：自绘 `RoleFrame` **1px** 外框，按模式实时刷新：输出组蓝 `0xFF4141A0`、输入组红 `0xFF9C4043`（拆解：网格输出/单槽输入；装配：网格输入/单槽输出）。
- 状态文本：`mekanism_superb_works.status.<name>`：空闲/工作中/无匹配/配方歧义/输入不符/能量不足/乙烯不足/空间不足/权重无效/红石待机/请选择配方；`marker.empty/selected` = “配方：空 / 配方：已选”。
- 清空按钮（MEK DUMP）：`dump()` 等价 `clearMarker()`；仅当单槽与 6×4 全部为空且进度为 0 时允许改/清标记（`canEditMarker()`）；`trySetMarker` 失败一律置 `hintTicks=100`，`clearMarker` 失败只在已有标记时置提示；输入/进度不满足时均拒绝。
- 标记槽：EXTRA 幽灵槽，不实际放物品；携带物品左键 → 设置/更换标记（仅接受配方结果且 `findMarker` 唯一）；Shift+点击 DUMP 清空；空手左键或 R 打开 JEI 物品配方；悬停显示已标记物品自身 tooltip（空无提示）；支持 JEI 拖动标记（`IJEIGhostTarget`）。
- 鼠标在 GUI 内但不在标记槽时的其它行为全部走 MEK/原版槽位交互。

## 4. 输入/自动化/红石

- `AssemblySlot extends BasicInventorySlot`：无自定义 `insertItem`、无数量截断/锁定；上限为原版 64；`setStackInternal` 走 `setStackUnchecked` 供机器自身输出放置。
- 策略（`AssemblyTableTile.isItemValid/canInsert/canExtract`）：
  - GRID：仅装配模式；标记为空 → `isItemValid=false` 且 `canInsert=false`（手动与外部均整体拒绝）；已选标记 → 对 `MANUAL` 与 `EXTERNAL` 均放行属于配方任一输入（item/tag）的物品（`gridManualAllowed`），不再检查剩余数量；不属于配方/无效配方/`assemble_non_container` 不允许的非容器结果 → 整体拒绝。装配下 GRID 仅 `MANUAL`/`INTERNAL` 可抽取（`EXTERNAL` 不可抽取）。
  - SINGLE：拆解模式 + `singleAllowed`（`findDismantle` 唯一且匹配当前绑定配方）；手动/外部（`EXTERNAL` 在拆解单槽允许）可输入，`INTERNAL` 不接受（机器输出放置走 `setStackInternal`）；装配下 SINGLE 为输出，`canExtract` 为 true 且不接受输入。
  - 拆解下 GRID 为输出：`canExtract=true`（任意自动化可抽），`canInsert=false`。
- **自动匹配已放弃并从代码移除**：没有 `autoMatch` 配置/字段/缓存/`findAutoMatches`/输入签名统计；`chooseCandidate` 在拆解按单槽查 `findDismantle`，装配无标记直接 `NEED_MARKER`（“请选择配方”），有标记按 `findMarker`（结果唯一才可用，否则 `AMBIGUOUS_RECIPE`）。旧配置中的 `features.auto_match` 被忽略并写 obsolete 警告。
- 装配开工校验（`inputsMatch` → `AssemblyRecipe.matchesAtLeast`）：按配方行回溯匹配 item/tag，允许标签/同一物品满足多行；**要求每行 ≥ 所需数量，不要求相等/无多余**。
- 完成消耗：`planConsumption` 回溯得到每种物品精确消耗量（`Map<Item,Integer>`）；`finishCycle` 在放产物前确认输入与计划，`placePending` 后按物品精确扣减（不会因标签误扣其他物品）；多余材料保留在输入槽。
- 输出原子性：`canPlacePending`/`placePending` 通过 `simulateInsert` 对整单结果预演（可合并已有堆叠、使用空槽）；**全部放得下才一次性写入**；不足时状态 `NOT_ENOUGH_OUTPUT_SPACE`（“空间不足”），不扣输入，`pendingOutputs`（含随机结果）与进度保存在 NBT；空间恢复后继续。结果为 0 个物品时无需空间，正常消耗输入。
- 自动弹出 `ejectOutputs()`：仅当 ITEM 配置 `isEjecting()` 为 true，且该方向经 `RelativeSide.fromDirections(facing, direction)` 映射的 `DataType.canOutput()` 为 true 时，向相邻 `IItemHandler` 推送当前输出组（拆解 GRID / 装配 SINGLE）；否则不推送。漏斗等仍可从输出侧抽取。
- 红石：`processServer` 开头 `if (!MekanismUtils.canFunction(this)) { status=DISABLED; setActive(false); return; }`，支持 MEK 四种模式（禁用/HIGH/LOW/PULSE），不满足时状态“红石待机”，不耗能量/气体、不推进、不消耗输入，保留进度/pending；恢复后继续。自动弹出不受工作红石门控（独立执行）。
- 能量/气体：`MachineEnergyContainer.input`（usage/storage 来自配置）；拆解按 tick 消耗 `mekanism:ethene`（`per_cycle_mb/cycle_ticks`，受升级与精准倍率影响）；装配不耗乙烯；精准费用仅在拆解且配方含 eligible rare（`rare && weight>0`）时生效。缺少能量/气体时状态“能量不足/乙烯不足”，不耗材料。
- 升级：SPEED/ENERGY/GAS/MUFFLING（MEK 原生上限 8/8/8/4）；`getScaledProgress` 使用速度升级后的 ticks。
- 音效：`canPlaySound()` 返回 false；自管单个循环 `SoundInstance`（`SoundHandler.startTileSound`，冷却重试 20t），非激活/消音/拆除时停止。

## 5. 回收与精准

唯一模式（`RetentionMode` 与 `mode` 配置已删除）：**加权概率 + 随机舍入**。

```
q   = draw(quantity_rate_min .. quantity_rate_max)         // 万分比，共享
s_i = draw(retention_rate_min .. retention_rate_max)       // 万分比，每种物品独立
w_i = min(1, weight_i / max(1, default_weight))            // 概率倍率；普通(默认权重)物品=1，default_weight 默认 10
p_i = clamp(q/10000 × s_i/10000 × w_i, 0, 1)
output_i = min(amount_i, floor(amount_i × p_i) + Bernoulli(frac(amount_i × p_i)))
```

- `Bernoulli(frac)` 用整数万分比抽签；`amount=1` 且期望 <0.5 的 rare 也能以 `p_i` 概率产出（旧附加模式的半值舍入已删除）。
- 权重不再除以总权重；`default_weight` 是基准；`weight` 仅作概率倍率。`weight=0` 单项永不产出；全部条目权重和为 0 → `INVALID_TOTAL_WEIGHT`（“权重无效”）拒绝整单、不消耗输入。
- 标签统一后按代表物品解析权重/rare（`WeightResolver`：按文件顺序、后匹配整条覆盖；`#tag` 或物品 ID；未知跳过）。
- 精准：`precision && hasEligibleRare` 且计算结果中没有任何 eligible rare 产出 → 在有资格组中均匀随机选一个置为 **1**；若已有 rare 产出则不覆盖；`eligibleRare = rare && weight>0`。精准费用条件只看配方是否存在 eligible rare，与实际是否触发保底无关。
- 配置校验：`quantity_rate_*`、`retention_rate_*` 范围 0..10000；各自 `min>max` 时该对重置为 10000 并警告；越界回退默认并警告；`default_weight` 0..1,000,000；未知 `mode`/`retention_rate`/`auto_match` 旧键兼容处理：
  - `mode`：obsolete，忽略并警告；
  - 仅旧 `retention_rate`：作 `retention_rate_min`、`max=10000` 并警告；存在新键时忽略旧键并警告；
  - `auto_match`：obsolete，忽略并警告。
- 配置模板与测试实例键：`quantity_rate_min/max`、`retention_rate_min/max`、`default_weight`、`weights`；模板默认 10000/10000/10000/10000、default_weight=10；测试实例 q=8000/8000、s=8000/10000、default_weight=10。

## 6. 配方索引

- `RecipeIndexManager` 在服务端启动/数据包重载/玩家加入同步时重建 `AssemblyRecipeIndex`；`ClientRecipeIndex` 在客户端用同步的 `RecipeManager` + `RegistryAccess` 懒构建并按实例缓存（无额外网络包）。
- `AssemblyRecipeIndex.build(...)` 扫描所有 `superbwarfare:vehicle_assembling` 配方；`SbwRecipeAdapter` 反射读取 SBW 0.8.9 数据（仅在运行期）；`SbwIngredientContract`/`IngredientAmountParser`/`RegexSafety`/`TagSelector`/`UnifyConfigParser` 处理输入字符串、标签与 InstantUnify；无法解析的配方跳过并写日志。
- 索引内容：按 id、按结果（`ResultKey(itemId, containerEntityType)`）分组；`findMarker` 按标记结果唯一匹配；`findDismantle` 按单槽结果唯一匹配；`dismantleNonContainer` 控制物品结果（非集装箱）拆解；`assembleNonContainer` 控制物品结果装配。
- 没有自动匹配、没有输入签名分组、没有 AE2 专用代码/样板供给；结果相同的多条配方会使标记/拆解进入 `AMBIGUOUS_RECIPE`。目标配方只需标记选择；自动化按已选配方投料。

## 7. JEI 与幽灵提示

- 可选 JEI 插件 `compat.AssemblyTableJeiPlugin`（`@JeiPlugin`，仅 JEI 加载；`compileOnly` JEI 15.75）：`IGuiHandlerRegistration.addRecipeClickArea(AssemblyTableScreen.class, PROGRESS_X, PROGRESS_Y, 28, 9, SBW RecipeType)` → 进度箭头上显示 JEI 原生“显示配方”提示，点击在两种模式下打开 `superbwarfare:vehicle_assembling` 类别。已移除 2.0.5 的透明点击区/手写 showTypes。
- 标记槽空手左键 / R（GLFW R，最后鼠标位置命中标记槽）：`JeiRecipeOpener.openItemRecipes(marker)` 反射 `IIngredientManager.createTypedIngredient` → `IFocusFactory.createFocus(RecipeIngredientRole.OUTPUT, typed)` → `IRecipesGui.show(List<IFocus>)`（非作弊查询）。手持物品左键仍设置标记；JEI 未安装时这些查询静默无动作（debug 日志）。
- 幽灵预览（`AssemblyTableScreen`）：
  - 纯客户端：`ClientRecipeIndex.current().findMarker(marker).recipe()`，仅装配 + 标记非空 + 无 MEK 窗口时；
  - 无序聚合：按 item/tag key 汇总需求（同 key 多行相加），扫描整个 6×4 汇总已有数量（`IngredientSpec.matches`）；`missing = required - present`，`missing<=0` 不提示；
  - 只占用空槽（不覆盖真实材料）；每个仍缺材料一项，`chosen` 为第一个未用空槽；没有空槽则该材料不提示；
  - 绘制顺序：`render()` 中 `super.render(...)` 之后先 `renderGhostIcons`（0.5 alpha、基础 z；仅空槽，无真实图标/计数叠加问题），再 `renderGhostCounts`（`pose.translate(0,0,350)`，深色底 `0xBB303030` + **橙色 `#FFA500`** 缺少数量，带阴影；高于槽位/物品图标与计数层 z≈250..300、低于 tooltip）；`renderTooltip` 在幽灵绘制前被延迟（`deferringTooltips`），然后 `super.renderTooltip` 补绘；MEK 窗口打开时跳过；
  - 不发送任何数据包/不同步幽灵字段（2.0.5 的 24 组 ghost stack/count 同步已删除）。

## 8. 安全、掉落与存档

- 继承 MEK 的安全/所有者；`AttributeEnergy` 接入 MEK 能量；`IHasDumpButton` → DUMP。
- NBT 自定义键：`MswMode, MswPrecision, MswMarker, MswBoundRecipe, MswProgress, MswHasPending, MswPendingOutputs`；容器同步：模式/精准/状态/进度/hintTicks/marker 与既有 MEK 同步字段。
- 掉落：MEK loot table（`copy_nbt`）保留机器物品的 `mekData`（内容物/能量/气体/升级/配置等）；合成表按有序配方，不校验 NBT、不继承 owner。
- 挖掘：`data/minecraft/tags/blocks/mineable/pickaxe.json` → `mekanism_superb_works:assembly_table`。
- 配方/贴图/音效：`assembly_table_running.ogg` 为 MEK `crusher.ogg` 改名（MIT，见 NOTICE/THIRD-PARTY）；方块贴图由 MEK `steel_casing.png` 修改（MIT 署名）；其余模型/语言/GUI 占位图为项目原创（GPL-3.0-only）。美术最终设计**暂缓**。

## 9. 明确放弃/暂缓/不在范围

- **自动匹配配方**：放弃，不保留代码（见 §4）；无 `auto_match`、无 AE2 自动配方/签名匹配。
- **附加回收模式**：已删除；旧键兼容仅用于加载提示。
- **美术设计**：暂缓；当前为占位风格。
- **AE2 专项集成**：无；仅通用 ItemHandler 输入/输出。
- **未验证/已知限制**：Shift+点击类修饰键交互、完整 KubeJS 整合包覆盖、旧 1.0.0 存档不兼容、部分升级/气体/侧配逐项实机、红石完整通电/断电切换、AE2 仅按通用 ItemHandler 未单独实测等（详见 `docs/RELEASE-NOTES.md` 的“已知未逐项实机确认”）。

## 10. 构建与验证

- Java 17；`./gradlew build`（含 `selfCheck` 56 项）；`./gradlew selfCheck`。
- Maven：Mekanism（modmaven.dev）；JEI（maven.blamejared.com，`compileOnly`）；SBW 不参与编译。
- 维护要求：`README.md`/本文/配置注释/`THIRD-PARTY.md`/`NOTICE.txt` 必须与当前代码及依赖许可一致；验证流水账、测试截图/日志、历史版本记录不进入公开仓库（仅保留必要的当前设计/回收/版本说明）。
