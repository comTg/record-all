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

## 3. 枚举

### 3.1 SyncState

第一版不做真实云同步，但保留状态：

- `LOCAL_ONLY`：仅本地存在。
- `PENDING_CREATE`：待上传创建。
- `PENDING_UPDATE`：待上传更新。
- `PENDING_DELETE`：待上传删除。
- `SYNCED`：已同步。
- `CONFLICT`：未来冲突处理预留。

第一版可以统一写入 `LOCAL_ONLY`，但数据结构不要阻碍后续升级。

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

## 5. 未来同步设计

第一版只实现本地数据源，但 Repository 接口按本地 + 远程双数据源预留：

- `LocalRecordDataSource`
- `RemoteRecordDataSource`
- `RecordRepository`

未来同步策略建议：

- 客户端生成 UUID，避免服务端分配 ID 导致迁移困难。
- 每条记录维护 `updatedAt` 和 `version`。
- 删除使用墓碑记录，即 `deletedAt`。
- 第一阶段冲突策略采用 last-write-wins。
- 重要冲突以后可在 UI 中提示用户手动选择。

