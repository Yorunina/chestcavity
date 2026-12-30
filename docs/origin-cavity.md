# 起源胸腔配置：`chestcavity:init_chest_cavity`

把配置放在 `data/<命名空间>/powers/<名称>.json`，并把对应的 `<命名空间>:<名称>` 放到**目标起源**的 `powers` 里。每个起源只挂一个此类型的能力。布局 ID 引用 `cc_inventory_types`，不是实体的 `cc_types`。槽号从 0 开始。

服务端在起源真正改变后处理新起源授予的能力，单独授予 Power、读档或重复设置相同起源不会执行。离开后再次进入是一次新的切换，不是永久限领；同布局的赠送规则需由玩法入口约束再次进入。不要同时运行旧初始化脚本。该工厂不检查外层 `condition`，不要用它限制整次重建；槽位匹配写在 `merge.changes` 里。

| `mode` | 适用 | 字段 |
|---|---|---|
| `reset`（省略时默认） | 开局重建 | `inventory_type`、`organs`，可选 `old_items`（默认 `box`） |
| `expand` | 只换布局，保留物品 | `from_inventory_type`、`inventory_type`，可选 `slot_map` |
| `merge` | 在迁移结果上按条件改格子，同一布局也可用 | 同 `expand`，另需非空 `changes` |

## 最少写什么？

- 在原编号末尾加格：只写 `type`、`mode: "expand"`、`from_inventory_type` 和 `inventory_type`，不用列物品和槽号。
- 格子重排：先比较两张布局。用下面的工具生成 `slot_map`，把结果保存到目标 Power；**不要**把数组理解为「新增的槽」。
- 只调几件：用 `merge`，只列有变化的目标槽。原地调整也显式填两次同一布局 ID，避免给错误的来源套用规则。不要把 `changes` 写成无条件覆盖。

### 按坐标生成配置（可选，Python 3，无第三方包）

从 `RibCage/kubejs/data/` 运行，两个参数是布局 ID。工具只向终端打印 JSON，不改包，也不需要玩家安装 Python。

```sh
python ../../../chestcavity/tools/origin_slot_map.py kubejs:dead_undead kubejs:reborn_undead 5:7 11:13
```

可先省掉最后两项。工具会报告没有同坐标目标的旧槽，本例是 5 和 11。检查布局后，以 `旧槽:新槽` 指定左右侧翼，其余 13 格按**完全相同的坐标**匹配；不猜最近格。目标重复、越界、坐标重叠、缩容或还有未匹配的槽时不输出配置。只追加格子且原号不变时自动省略 `slot_map`。如果底图坐标系或特殊槽用途改变，需人工核对，不要直接套用。要按原编号搬运而非按坐标搬运时不用这个工具。

`5:7` 是生成工具的参数，不是游戏的 JSON 语法。运行时仍只有一种数组写法，避免布局刷新后自动改变旧存档的去向。下例把同一数组按原布局的三排分行，方便对图。

## 无损扩容

```json
{
  "type": "chestcavity:init_chest_cavity",
  "mode": "expand",
  "from_inventory_type": "kubejs:dead_undead",
  "inventory_type": "kubejs:reborn_undead",
  "slot_map": [
    1, 2, 3, 4, 5,
    7, 8, 9, 10, 11, 12, 13,
    15, 16, 17
  ]
}
```

`slot_map[旧槽号]` 是目标槽号。这里旧 8 号移到新 10 号，0、6、14、18 是新增空位。移动整叠原件，不按物品 ID 重建，不消耗背包空间。**省略** `slot_map` 表示原号迁移；填写时必须为每个旧槽（包括空槽）给出唯一且合法的目标。不会自动猜测坐标，也不必重排已有布局。

## 条件替换与补空

```json
{
  "type": "chestcavity:init_chest_cavity",
  "mode": "merge",
  "from_inventory_type": "kubejs:reborn_undead",
  "inventory_type": "kubejs:reborn_undead",
  "changes": [
    {"slot": 0, "item": "minecraft:apple", "only_empty": true},
    {"slot": 1, "item": "minecraft:diamond", "replace_if": "kubejs:rotten_rib"},
    {"slot": 2, "item": "minecraft:iron_ingot", "replace_if": "#minecraft:planks"}
  ]
}
```

上例是测试配方，不是进阶奖励。每条规则针对迁移后的一个槽位。可同时使用 `slot_map`。同一目标槽只写一次，`only_empty: true` 和 `replace_if` 必须二选一。后者匹配单个物品 ID 或 `#` 开头的物品标签。

- 未配置、条件不匹配、已是目标物品、带 `chestcavity:cannot_remove` 物品标签或 `cannotRemove:1b` 的原件，均不替换。条件不满足只跳过该条，不阻止其他条执行。
- 命中替换时，把整叠原件原样退回背包，每叠预留一个空位，不合并、不落地。新物品是一件默认状态的物品，不把旧物的耐久、附加数据或能力复制到另一种物品上。需要原件继续留在胸腔时，选 `expand`。
- 只处理已实际初始化的胸腔。原布局不符、缺失布局、原库存大小异常、缩容、映射冲突、越界、有人开着这副胸腔或退回空间不足时，不换布局、不改任何格子、不发放部分物品。

## 开局兼容

```json
{
  "type": "chestcavity:init_chest_cavity",
  "inventory_type": "kubejs:dead_undead",
  "organs": [{"slot": 8, "item": "kubejs:soul_cage"}]
}
```

`organs: []` 是重建为空，不是保留。`old_items` 只适用于 `reset`，只接受以下两种值。`expand` 和 `merge` 均禁止填写 `organs` 或 `old_items`。两端需同时更新模组并完整重启；旧模组可能忽略新字段，仍装盒。

- 省略或 `"old_items": "box"`：沿用原逻辑。仅首次选择且原腔为未生成的默认空腔时省略装盒；重选遇到这种空腔时先生成原装器官再装盒。已生成的原腔即使首选也装盒。
- 在上例与 `organs` 同级增加 `"old_items": "drop"`：不装盒、不往背包塞物品，也不补生成旧器官。重选或不能确认是全新原装时，按旧库存实际长度逐格掉落，每个非空槽一整叠，保留原件的数量、耐久、附加数据和超出新布局的尾槽。先关闭指向旧腔的窗口；若世界拒收掉落实体，撤掉本次已生成的掉落，保留原腔并记录错误，不回滚已变更的起源。

**为什么首选也可能看到掉落？** Origins 的 `isFirstPick()` 表示此前没有选齐、本次选齐了所有适用层，不代表玩家刚建档。玩家首次食物更新就可能生成默认胸腔并设 `opened`。`drop` 仅在首选、已生成、旧快照为空、布局和容量均为默认，且每一格都与默认模板按该身体规则补入兼容数据后的结果完全相符时，省去这套初始物品。比较包括空位、计数、完整标签和能力数据，不只看归属。读档、改装后已有非空快照，即使恢复同样布局也按实物退还。没有另存选择历史；若外部操作连快照与每格数据都恢复成全新状态，无法再区分。

## 进阶道具的接入顺序

单条件进度触发无损扩容时，服务端优先使用 `InitChestCavityPower.tryUpgradeExpansion(player, layerId, sourceId, trigger)`。后三项是起源层、源起源和进度的 `ResourceLocation`。目标由源起源的 `upgrades` 决定，目标起源须只挂一项胸腔初始化能力，模式为 `expand` 且容量严格增加。脚本只处理道具使用条件和反馈，返回 `true` 才消耗一件。不要在脚本里重复解析能力、槽位或手动安装库存。

首次授予进度时走 Origins 升级事件；已有进度则使用同一升级目标切换。两者都由目标起源的能力执行扩容。如果身份已变而源胸腔尚未扩容，只允许来自该目标起源的能力补做迁移。三条路径都核对身份、布局、容量和逐槽物品数据。进度须专用于这一项升级，不要挂其他奖励或多层联动。

隔离回归：首次右键后核对进度和物品；已扩容再次使用不扣；保留进度重选源起源后右键；另在目标身份下撤销进度，重选源起源，开胸时用命令授予进度制造迁移被拒的状态，关窗后右键补做并重登复核。错误起源不扣物。

### 其他迁移模式的底层接口

Origins 先写入身份，再触发胸腔逻辑。胸腔拒绝迁移**不会撤销起源**。道具在服务端先检查当前起源、目标和进阶资格，再调用下面的只读预检。传入目标 Power 的配置 ID，不是起源 ID 或 Power 类型。

```js
const Init = Java.loadClass('net.tigereye.chestcavity.compat.origins.InitChestCavityPower')
const RL = Java.loadClass('net.minecraft.resources.ResourceLocation')
const ready = Init.canMigrate(player, new RL('ccqa:grow'))
```

`ccqa:grow` 是示例 ID。只有已注册的迁移 Power 且当前可执行时才返回 true。此接口不检查起源归属、是否挂载、剧情或领取消耗条件，也不预留物品。预检通过后在同一服务端操作中触发原生 `upgrades`，回读目标起源、布局和物品后再扣道具。不要用重新授予开局起源回滚。管理员强制切换、直接授予进度等绕过预检的入口需单独处理。

## 仅补做失败的扩容

当身份已切到目标但胸腔仍是来源布局时，可在服务端核对目标身份、升级关系和消耗条件后调用 `InitChestCavityPower.retryExpansion(player, powerId)`。只允许玩家已持有的 `expand`，且目标格数严格增加；复用同一份迁移预检和安装逻辑，不重发起源、进度、开局器官，不处理 `reset`、`merge` 或原格数重排。返回 `false` 则不扣物品，先排除打开的胸腔或配置问题；返回 `true` 后调用方仍须核对结果并结算。此接口本身不判断剧情条件。

## 回归

- `python tests/origins/test_reset.py -v`：使用 PATH 上的 JDK 17、Gradle 依赖缓存和兄弟主包的 Origins JAR。离线执行源码中的配置编解码、校验和重建分支；物品、库存、玩家与世界由夹具代替，不代表实机掉落或回调时序。
- 隔离实测 `drop` 时在启用的单层从全新角色选定，检查背包、地面及新腔，无手术盒或额外人体器官。另用带附加数据的旧角色首次选择、满包且原末槽有受损物品的重选、未生成空腔、同身份重复设置、重登和复活对照。按旧槽逐叠核对，区分地面实体与稍后自动拾取；另移除 `old_items` 复测旧装盒。

- 在 Chest Cavity 仓库运行 `python tests/origins/test_slot_map.py -v`。离线生成不检查游戏注册表或当前玩家的资格；两端要确认实装类有 `InitChestCavityPower.canMigrate`，不能只按版本号判断。

- 仅在独立测试服使用 `tests/origins/cc_migration.js`：复制到 `kubejs/server_scripts/`，准备上述两份布局、Origins、KubeJS 和 Chest Cavity 及其依赖，保留 `origins:origin` 层的定义（可停用）。完整重启。脚本创建独立的 `cctest` 配置，并使用 Forge 测试玩家操作库存，不要放入正式整合包。
- 检查各项 `CC-PASS`、最后的 `CC-DONE`，且无 `CC-FAIL`。预期拒绝用例会记录 `Cannot migrate chest cavity` 和不存在的 `cctest:unknown` 布局错误。脚本验证起源切换事件和存档序列化，不能代表真人进度或多人界面。
- 客户端另做原生 `upgrades` 回归：测试层给源起源挂一个无显示的单条件进度，目标挂上述 `expand`；通过 `/advancement grant` 触发，不用 `/origin set` 代替进阶。对比 `/data get entity @s ChestCavity` 和实际开胸槽位，核对重进世界、原件返回及开窗拒绝。多人另测他人正在开胸时预检拒绝，关窗后重新预检。
