# Record All 数据模型设计

## 1. 设计原则

- 本地优先：Room 数据库是第一版事实来源。
- 事件型记录：每次发生都保存为独立事件。
- 派生展示：最近一次、距今天数、平均间隔等从事件计算得到。
- 同步预留：所有核心实体使用稳定 UUID，并保留创建、更新、删除和同步元数据。
- 软删除：删除实体时标记 `deletedAt`，为未来同步和恢复留空间。

## 2. 核心实体

### 2.1 TrackableItem

表示一个长期跟踪事项，例如理发、打网球、体检。

字段建议：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | UUID/String | 稳定主键 |
| name | String | 事项名称 |
| description | String? | 描述 |
| iconKey | String? | 图标标识 |
| colorKey | String? | 颜色标识 |
| sortOrder | Int | 自定义排序 |
| archivedAt | Instant? | 归档时间 |
| reminderEnabled | Boolean | 是否启用提醒 |
| reminderThresholdDays | Int? | 超过多少天未记录提醒 |
| createdAt | Instant | 创建时间 |
| updatedAt | Instant | 更新时间 |
| deletedAt | Instant? | 软删除时间 |
| version | Long | 本地版本 |
| syncState | SyncState | 同步状态预留 |

### 2.2 EventRecord

表示某个事项的一次发生记录。

字段建议：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | UUID/String | 稳定主键 |
| itemId | UUID/String | 所属事项 |
| occurredAt | Instant | 发生时间 |
| timeZoneId | String | 记录时区 |
| note | String? | 事件备注 |
| createdAt | Instant | 创建时间 |
| updatedAt | Instant | 更新时间 |
| deletedAt | Instant? | 软删除时间 |
| version | Long | 本地版本 |
| syncState | SyncState | 同步状态预留 |

### 2.3 Note

表示一条轻量笔记。笔记可以独立存在，也可以关联事项或事件。

字段建议：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | UUID/String | 稳定主键 |
| title | String | 标题 |
| body | String | 正文 |
| linkedItemId | UUID/String? | 可选关联事项 |
| linkedEventId | UUID/String? | 可选关联事件 |
| pinned | Boolean | 是否置顶 |
| archivedAt | Instant? | 归档时间 |
| createdAt | Instant | 创建时间 |
| updatedAt | Instant | 更新时间 |
| deletedAt | Instant? | 软删除时间 |
| version | Long | 本地版本 |
| syncState | SyncState | 同步状态预留 |

约束：

- `linkedEventId` 存在时，事件本身已经能推导出事项。
- `linkedItemId` 和 `linkedEventId` 可以同时为空，表示独立笔记。
- 第一版不做多标签，避免笔记系统膨胀。

### 2.4 AppSetting

保存本地设置。

字段建议：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| key | String | 设置键 |
| value | String | 设置值 |
| updatedAt | Instant | 更新时间 |

主题、排序偏好、首次启动状态等轻量设置放在 DataStore；需要查询关系的数据放在 Room。

### 2.5 Vehicle（`vehicles`，v2 新增）

用车模块的车辆档案。P1 只显示一辆：最早创建的未归档车辆。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | UUID/String | 稳定主键 |
| name | String | 车辆名称 |
| batteryCapacityKwh | Double? | 电池标称容量，用于把电量% 换算成 kWh |
| archivedAt | Instant? | 归档时间；归档后首页卡片消失，数据保留 |
| createdAt / updatedAt / deletedAt / version / syncState | — | 同上 |

### 2.6 ChargeRecord（`charge_records`，v2 新增）

一次充电。用车模块只有这一种录入动作，里程、电耗、费用都由它派生。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | UUID/String | 稳定主键 |
| vehicleId | UUID/String | 所属车辆，外键 `vehicles.id` |
| occurredAt | Instant | 充电时间 |
| timeZoneId | String | 记录时区，用于月份归属 |
| odometerKm | Double | 表显总里程 |
| socBefore | Int | 充电前电量 %，0~100 |
| socAfter | Int | 充电后电量 %，0~100，大于 socBefore |
| costCents | Long | 本次总金额，单位分，≥ 0 |
| chargeType | ChargeType | 充电方式 |
| missedPrevious | Boolean | 上次充电漏记：本区间里程照算，不计电耗 |
| location | String? | 地点或运营商 |
| note | String? | 备注 |
| createdAt / updatedAt / deletedAt / version / syncState | — | 同上 |

索引：`(vehicle_id, occurred_at)`。删除车辆时软删除车辆和它的全部充电记录。

约定：

- 金额用整数「分」存储，避免浮点累加误差；电量% 用整数，和车机显示一致。
- 不复用 `EventRecord`：数值字段需要聚合、校验和排序，放进 JSON 扩展列既难查询也没有类型安全。

## 3. 枚举

### 3.1 SyncState

- `LOCAL_ONLY`：仅本地存在。
- `PENDING_CREATE`：待上传创建。
- `PENDING_UPDATE`：待上传更新。
- `PENDING_DELETE`：待上传删除。
- `SYNCED`：已同步。
- `CONFLICT`：未来冲突处理预留。

本地写入时由 Repository 写入 `LOCAL_ONLY` / `PENDING_*`；WebDAV 同步从远端拉下来的行写为 `SYNCED`。同步合并不依赖这个字段（每次都对整表做按行比较），它只是本机状态，不写入远端快照。

### 3.2 ChargeType

- `HOME`：家充。
- `PUBLIC_AC`：公共慢充。
- `PUBLIC_DC`：公共快充。
- `OTHER`：其他。

数据库存枚举名字符串；读到未知值时按 `OTHER` 处理。

## 4. 查询模型

### 4.1 首页事项列表

首页需要的数据：

- 事项基础信息。
- 最近一次事件时间。
- 距今天数。
- 是否达到提醒阈值。
- 最近一条事件备注摘要。

建议通过 DAO 查询聚合得到 `ItemOverview`，不要在 UI 层遍历所有事件。

### 4.2 时间轴

全局时间轴按 `occurredAt desc` 查询事件，并 join 事项名称、颜色、图标。

支持：

- 分页加载。
- 按事项筛选。
- 排除软删除和归档事项。

### 4.3 日历

月视图按时间范围查询事件，按本地日期分组。

注意：

- 存储使用 `Instant`。
- 展示按用户当前时区或事件记录时区转为 LocalDate。
- 补录过去日期时保留用户选择的日期时间。

### 4.4 统计

统计计算以事件表为基础：

- 总次数：事件数量。
- 最近一次：最大 `occurredAt`。
- 平均间隔：相邻事件间隔平均值。
- 最长间隔：相邻事件间隔最大值。
- 周/月频率：按日期桶聚合。
- 热力图：按 LocalDate 聚合计数。

统计逻辑应放在 domain/usecase 或 data 层的专用 calculator 中，便于单元测试。

### 4.5 用车统计

用车的区间和统计都是派生数据，不落库，每次从该车全部充电记录计算（单车一年约 100~200 条）：

- 相邻两次充电之间是一个区间，归属到后一次充电所在的月份（按记录自身时区）。
- 区间里程 = 本次表显里程 − 上次表显里程；区间用电 = 上次充后% − 本次充前%。
- 电耗、续航、每公里成本只用有效区间汇总；漏记、异常区间的里程照算，但不计电耗。
- 充电次数、费用、充入电量按充电日期（账单口径）汇总。
- 改了电池容量，历史 kWh 数值自动按新值重算。

计算在 `core:domain` 的 `ChargeSegmentCalculator`、`VehicleStatsCalculator` 中完成，口径见[用车模块设计方案 §3](superpowers/specs/2026-10-13-vehicle-module-design.md#3-核心概念与计算口径)。

## 5. 同步（WebDAV 快照）

同步依赖上面每张表都有的字段：

- 客户端生成 UUID 作为主键，多设备新增不会撞 id。
- 每次修改都更新 `updatedAt` 并递增 `version`，合并时同一 id 取较新的一行（last-write-wins）。
- 删除是墓碑记录（`deletedAt`），和普通修改一样参与合并，所以删除也会同步到其他设备。

远端快照 `record-all-sync.json`：

| 字段 | 说明 |
| --- | --- |
| format | 固定为 `record-all-sync` |
| schemaVersion | 快照格式版本，当前为 1；新增表或字段时提升，旧版 App 读到更高版本会停止同步而不是覆盖 |
| generatedAt | 生成时间 |
| trackableItems / eventRecords / notes / vehicles / chargeRecords | 各表全部行（含墓碑），字段同上，时间为 ISO-8601 字符串，按 id 排序，不含 `syncState` |

合并流程和取舍见[技术架构 §6](technical-architecture.md#6-webdav-同步)。重要冲突的手动选择留待以后。

## 6. Schema 版本

| 版本 | 变更 | 迁移 |
| --- | --- | --- |
| 1 | `trackable_items`、`event_records`、`notes` | — |
| 2 | 新增 `vehicles`、`charge_records` 和索引 `(vehicle_id, occurred_at)`，不改旧表 | `MIGRATION_1_2` |

演进规则：每次结构变更都提升数据库版本、追加 `Migration`、提交 `core/database/schemas/` 下的新 schema JSON；不启用破坏性迁移。

