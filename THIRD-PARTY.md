# Third-party components / 第三方组件

除下文列明的 MIT 衍生贴图/音效外，本项目自有代码与原创资源采用 **GPL-3.0-only**（见 `LICENSE.txt`）。第三方组件保持各自许可，本项目不重新许可它们。

源码/对应源：https://github.com/KirinVX/mekanism_superb_works-1.20.1-forge （每个 Release 同时提供 source zip 与 SHA-256；若单独取得 jar 而未附源码，可按 GPLv3 第 6 条从上述仓库/Release 获取对应源码）。

> NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
> 本项目不是 Mekanism 或 Superb Warfare 官方作品，也未获其背书。

## 强制模组依赖（不打包其 jar）

| 组件 | 作者/来源 | 许可 | 使用方式 |
| --- | --- | --- | --- |
| Mekanism 1.20.1-10.4.16.80 | Aidancbrady, Thommy101, Thiakil, pupnewfster, dizzyd 等；https://github.com/mekanism/Mekanism | MIT | 深度机器集成：`BlockTile`/`TileEntityConfigurableMachine`/`MekanismTileContainer`/`GuiConfigurableTile` 及侧配置、升级、安全、红石、气体/能量、警告与声音框架；运行期 Maven 依赖，不打包 MEK jar。 |
| Mekanism `crusher.ogg` | Mekanism 项目 | MIT | 复制到 `assets/mekanism_superb_works/sounds/assembly_table_running.ogg`，改名为“通用卓越装配台：工作中”；MIT 见 `licenses/third-party/Mekanism-MIT.txt`。 |
| Mekanism `steel_casing.png` | Mekanism 项目 | MIT | `assets/mekanism_superb_works/textures/block/assembly_table.png` 为其**修改衍生物**（仅中心标记变化，其余像素相同）；MIT 见 `licenses/third-party/Mekanism-MIT.txt`。 |
| Mekanism `upgrade_energy.png` | Mekanism 项目 | MIT | `assets/mekanism_superb_works/textures/item/capacity_upgrade.png` 为其**修改衍生物**（保留升级插件边框/配色，中央图案替换为“品”型排布的三个方块）；MIT 见 `licenses/third-party/Mekanism-MIT.txt`。 |
| Mekanism: Empowered Core（枚举扩展/Mixin 思路） | Lapis256；https://github.com/Lapis256/MekanismEmpowered | MIT | 参考其 `MixinUpgrade` 的 `Upgrade` 枚举追加方案（`@Invoker("<init>")` + 在 `values()` 前注入 `$VALUES`）及通过 `UpgradeUtils` 暴露自定义升级的思路；本模组重写为仅新增 CAPACITY 的 `UpgradeMixin`/`UpgradeUtilsMixin`，不引入该模组代码/资产；MIT 见 `licenses/third-party/MekanismEmpoweredCore-MIT.txt`。 |
| Superb Warfare 0.8.9 | Atsuishio, Roki27, Light_Quanta；Superb Warfare 项目 | 其 0.8.9 `META-INF/mods.toml` 声明 **GNU General Public License v3.0**；不打包 | 运行期**只读反射**读取 `vehicle_assembling` 配方/输入与结果；不链接、不复制其类文件或素材，也不打包其 jar。 |

## 可选运行期兼容（不打包、不链接）

- **JEI**（Just Enough Items，mezz；MIT）：`compileOnly` 编译；运行期若安装则由 `@JeiPlugin` 注册配方点击区；标记槽左键/R 通过反射调用 JEI runtime；幽灵槽拖动使用 MEK 的 `IJEIGhostTarget` 支持。不打包 JEI。
- **InstantUnify 1.0.0**：可选运行期兼容（读取其配置以做标签统一）；不打包；未安装时使用标签回退。其许可以上游为准；本项目不复制其代码/资源。
- **KubeJS** 等整合包脚本：本模组不定义/打包其物品或代码；权重条目中未知 ID 会被跳过。

## 构建期工具（不打包其代码）

- ForgeGradle / Forge MDK / Gradle / Minecraft/Forge 依赖仅用于构建；不随模组 jar 分发其代码。仓库 `licenses/third-party/` 中保留 Forge/Gradle 的许可与 NOTICE 文本供参考；**发行 jar 只包含 Mekanism 的 MIT 许可文本**（`META-INF/licenses/third-party/Mekanism-MIT.txt`），不包含 Forge/Gradle 许可文件或代码。
- `gradle/wrapper/gradle-wrapper.jar` 为 Gradle Wrapper（Apache-2.0，随 Gradle 许可/NOTICE 使用），仅用于构建，不进入模组 jar。

## 本项目资产

- **MIT 衍生**：方块贴图 `textures/block/assembly_table.png`（由 MEK `steel_casing.png` 修改，见上表）；物品贴图 `textures/item/capacity_upgrade.png`（由 MEK `upgrade_energy.png` 修改，中央图案改为“品”型三方块，见上表）；工作音效 `assembly_table_running.ogg`（MEK `crusher.ogg` 改名，见上表）。
- **MIT 技术参考**：`UpgradeMixin`/`UpgradeUtilsMixin` 的枚举扩展方式参考 Mekanism: Empowered Core（Lapis256，MIT；见上表与 `licenses/third-party/MekanismEmpoweredCore-MIT.txt`）。
- **原创（GPL-3.0-only）**：方块模型/方块状态、物品模型、语言文本、配方、战利品表、`textures/gui/switch/precision.png` 等。GUI 背景由继承的 Mekanism `GuiConfigurableTile` 在运行期绘制，未复制 MEK GUI 贴图；`textures/gui/assembly_table.png` 旧占位文件已删除。
- 所有外部资源的版权归原作者；本项目仅按对应许可使用并署名。
