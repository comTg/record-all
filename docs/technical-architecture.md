# Record All 技术架构与项目框架

## 1. 技术选型

- 平台：Android 原生应用。
- 语言：Kotlin。
- UI：Jetpack Compose + Material 3。
- 架构：模块化 + MVVM + Repository。
- 异步：Kotlin Coroutines + Flow。
- 本地数据库：Room。
- 设置存储：DataStore。
- 依赖注入：Hilt。
- 后台任务：WorkManager。
- 导航：Navigation Compose。
- 构建：Gradle Kotlin DSL。
- 图表：优先封装在 `core:ui` 中；第一版可使用成熟 Compose 图表库或自绘轻量图表，具体库在实现阶段根据维护状态确认。

版本策略：

- Android Gradle Plugin、Kotlin、Compose BOM、Room、Hilt 等版本在创建项目时使用当时稳定版。
- 不在文档中硬编码易过期版本号。
- 通过 Gradle Version Catalog 集中管理依赖。

## 2. 项目模块

推荐 Gradle 模块结构：

```text
:app

:core:common
:core:model
:core:database
:core:data
:core:domain
:core:ui
:core:sync
:core:notifications

:feature:records
:feature:calendar
:feature:stats
:feature:notes
:feature:settings
:feature:vehicle
```

## 3. 模块职责

### 3.1 app

- 应用入口。
- 全局主题。
- 根导航。
- 依赖注入入口。
- 应用级初始化。

### 3.2 core:common

- 时间工具。
- Result/Error 抽象。
- Dispatcher 注入。
- 通用扩展函数。

### 3.3 core:model

- 纯 Kotlin domain model。
- 不依赖 Android UI 和 Room。
- 定义 `TrackableItem`、`EventRecord`、`Note`、统计结果等模型。

### 3.4 core:database

- Room database。
- Entity、DAO、Migration。
- 本地查询聚合模型。
- 不暴露 Room Entity 给 UI。

### 3.5 core:data

- Repository 实现。
- Local/Remote DataSource 编排。
- Entity 与 domain model 映射。
- 本地优先的数据流。

### 3.6 core:domain

- 用例和业务计算。
- 统计计算器。
- 提醒判定逻辑。
- 不依赖 Android 框架。

### 3.7 core:ui

- Design system。
- 通用 Compose 组件。
- 图表组件。
- 空状态、错误状态、加载状态。

### 3.8 core:sync

- 纯 Kotlin/JVM 模块，只负责传输层：`RemoteSyncStore` 接口（读写一份远端快照）和它的 WebDAV 实现。
- `WebDavClient`：基于 OkHttp 的极简 WebDAV 客户端（GET / PUT / MKCOL / PROPFIND），Basic 认证；配置多个地址时连不上才换下一个，并记住上次连通的地址。
- `WebDavRemoteStore`：快照文件为 `<服务器>/<目录>/record-all-sync.json`，写入时带 If-Match / If-None-Match，父目录不存在时逐级 MKCOL。
- 不认识 Room 和业务数据；快照格式、合并规则在 `core:data` 的 `sync` 包里。

### 3.9 core:notifications

- 通知权限处理。
- 提醒调度。
- WorkManager worker。
- Android notification channel。

### 3.10 feature modules

- `feature:records`：记录首页、事项详情、事件编辑。
- `feature:calendar`：月历、日期事件列表。
- `feature:stats`：统计概览、单事项统计详情。
- `feature:notes`：笔记列表、笔记编辑。
- `feature:settings`：设置、导出、关于。
- `feature:vehicle`：用车总览、充电记录、记一次充电和车辆设置弹层、记录首页的用车卡片。

### 3.11 用车模块的分层

```text
core:model      Vehicle、ChargeRecord、ChargeType、ChargeRecordDraft
core:database   VehicleEntity、ChargeRecordEntity、VehicleDao（独立 DAO）、MIGRATION_1_2
core:domain     vehicle/ChargeSegmentCalculator   区间与电耗
                vehicle/VehicleStatsCalculator    周期指标、月度序列、充电构成
                vehicle/ChargeRecordValidator     录入校验与实时预览
core:data       VehicleRepository、OfflineFirstVehicleRepository
core:ui         MetricTile、SectionCard、MonthlyBarChart（统计页和用车页共用）
feature:vehicle VehicleHomeScreen、ChargeRecordsScreen、ChargeEditorDialog、VehicleEditorDialog、VehicleSummaryCard
```

- 计算全部是纯函数：输入充电记录和电池容量，输出区间和统计；内部统一用「电量% 和 km」计算，kWh 只在最后换算。
- ViewModel 只组合 Flow 和格式化，校验文案在 feature 层，不写进 domain。

## 4. 依赖方向

推荐依赖方向：

```text
feature:* -> core:ui
feature:* -> core:model
feature:* -> core:domain
feature:* -> core:data

core:data -> core:model
core:data -> core:database
core:data -> core:sync（只依赖 RemoteSyncStore 接口）

core:domain -> core:model

core:database -> core:model

app -> feature:*
app -> core:*
```

约束：

- UI 不直接访问 DAO。
- feature 模块不直接依赖 Room Entity。
- feature 模块之间不互相依赖：需要组合时由 `app` 通过插槽拼装，例如 `RecordsRoute` 的 `header` 插槽放入 `feature:vehicle` 的用车卡片，保存反馈通过回调交给记录页的 snackbar。
- domain 不依赖 Android UI 和数据库实现。
- sync 只暴露接口和状态，不把具体云厂商泄漏到业务层。

## 5. 架构模式

每个功能模块采用：

```text
Compose Screen
  -> ViewModel
  -> UseCase / Repository
  -> LocalDataSource / RemoteDataSource
  -> Room / Future API
```

ViewModel 暴露 `StateFlow<UiState>`，Screen 只渲染状态和发送事件。

UI 状态统一表达：

- Loading。
- Content。
- Empty。
- Error。

## 6. WebDAV 同步

Repository 和 UI 不感知同步：所有写入照常进 Room，同步在后台把本地数据库和远端快照双向合并。

```text
app        SyncSettingsRepository（DataStore：连接信息、自动同步开关、上次结果）
           SyncCoordinator（互斥执行、记录结果、测试连接）  SyncWorker（WorkManager）
core:data  SnapshotSyncManager   读远端 → 合并并写回本地 → 需要时上传，冲突重试
           sync/SyncMerger       按行 last-write-wins 合并（纯函数）
           sync/SyncSnapshotCodec 快照 JSON 格式
           sync/RoomSyncLocalStore 在一个事务里读本地全部行、合并、Upsert 回写
core:database SyncDao            读全部行（含墓碑）+ @Upsert
core:sync  RemoteSyncStore / WebDavRemoteStore / WebDavClient
```

一次同步：

1. GET 远端快照（不存在视为空；文件损坏时用本地数据重建；`schemaVersion` 比本机新则停止，不覆盖）。
2. 在一个 Room 事务里读出本地全部行，与远端按 id 合并：取 `updatedAt` 较新者，相同再比 `version`，仍相同按内容字符串比较，保证各设备选出同一个赢家；远端较新的行 Upsert 回本地并标记 `SYNCED`。放在事务里，用户在同步过程中的修改不会被覆盖。
3. 合并结果与远端不同才 PUT 上传；服务端返回 412（被其他设备抢先写入）时重新读取合并，最多 3 次。

设计取舍：

- 整份快照而不是增量日志：个人数据量小（几千行以内），实现和排错都简单，远端文件也能直接看懂。
- 合并只取并集、从不丢行，删除靠 `deletedAt` 墓碑传播。即使服务端不支持条件写入（如 dufs 会忽略 If-Match）、偶尔被并发覆盖，被覆盖的设备本地仍保留数据，下一次同步会把它补回去。
- 外键保护：远端行引用了两边都不存在的父行时丢弃该子行（笔记则清空关联），避免写回本地时违反约束。
- 依赖设备时钟做 last-write-wins，设备间时钟偏差可能让较早的修改胜出；个人使用场景可接受。

触发时机：打开 App（`onStart`）、离开 App（`onStop`，不含旋转屏幕）时安排一次有网络约束的一次性任务；开启自动同步时另有每 6 小时的定时任务；设置页可手动「立即同步」，保存连接设置后也会立即同步。

默认连接信息在构建时从根目录 `webdav.properties`（不入库）写入 `BuildConfig`；App 内保存过设置后以 DataStore 为准。服务器多为局域网 / Tailscale 上的 http 服务，`network_security_config` 允许明文流量。

## 7. 提醒架构

提醒逻辑分为三层：

- `core:domain`：判断某事项是否超过阈值。
- `core:notifications`：调度 WorkManager 和发送通知。
- `feature:records/settings`：提供提醒配置 UI。

第一版提醒策略：

- 每个事项可设置 `reminderThresholdDays`。
- 每天定时检查一次。
- 只有用户开启提醒并授权通知后才发送。
- 已归档或删除的事项不提醒。
- 当用户新增该事项事件后，提醒状态自动重置。

## 8. 统计架构

统计不直接写死在 UI 中，使用独立 calculator/usecase：

- `GetItemStatsUseCase`
- `GetGlobalStatsUseCase`
- `BuildCalendarHeatmapUseCase`
- `BuildFrequencySeriesUseCase`

这样可以对统计公式做纯 JVM 单元测试。

用车统计同样放在 `core:domain`：`ChargeSegmentCalculator` 把充电记录切成区间并判定状态，`VehicleStatsCalculator` 汇总周期指标、月度序列和充电构成，`ChargeRecordValidator` 负责录入校验。异常阈值写成常量，测试数据取自方案附录 A。

## 9. 导航

底部导航：

- Records。
- Calendar。
- Stats。
- Notes。
- Settings。

「记录」Tab 是嵌套导航图，用车页面挂在它下面，底部导航保持「记录」高亮：

```text
records_graph
├── records            # 记录首页
├── vehicle            # 用车总览
└── vehicle/records    # 充电记录列表
```

- 根 `TopAppBar` 按路由显示标题；非 Tab 页显示返回箭头，用车总览右上角是车辆设置入口。
- 在「记录」Tab 内再点「记录」回到记录首页。
- 充电录入和车辆编辑用弹层（`RecordDialog`），不单独占路由。

内部页面：

- ItemDetail。
- EditItem。
- EditEvent。
- NoteEditor。
- StatsDetail。

深链第一版不是重点，但路由命名应稳定，方便后续通知点击进入事项详情。

## 10. 数据导出

第一版至少预留导出入口。推荐实现：

- JSON 导出：完整保留数据结构。`version: 2` 起包含 `vehicles`、`chargeRecords`。
- CSV 导出：方便查看事件记录；用车另有充电记录 CSV，区间里程、用电和电耗在导出时计算。

导入和自动备份可以放到后续版本。

