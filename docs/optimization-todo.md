# Record All 优化与功能迭代待办

> 本文档是一次代码走查后整理的**可执行待办清单 + 进度跟踪**。
> 与 [功能完善与迭代方案](improvement-plan.md) 的关系:那份描述 P0–P7 的模块从无到有(基本已完成);本文档聚焦**当前代码里新发现的正确性 Bug、缺口和打磨项**,逐项完成并回写状态。

## 状态图例

- ⬜ 待开始
- 🔄 进行中
- ✅ 已完成
- ⏸ 暂缓(需真机/模拟器或额外基础设施验证)

## 执行约定

- 按下面顺序自上而下逐项完成。
- 每完成一项:勾选任务、把状态改为 ✅、在文末「进度日志」追加一条。
- 每项尽量本地 `./gradlew test`(纯逻辑)或 `:app:assembleDebug`(整体编译)验证;需真机运行才能验证的标 ⏸ 并说明。
- 全部完成后交由用户验收。

## 环境限制(重要)

当前开发沙箱**无外网**,且本地 Gradle 缓存缺少若干构建所需构件(如 KSP2 的 `symbol-processing-aa-embeddable`、部分 AndroidX AAR:lifecycle 2.8.7 / savedstate / collection 等)。因此:

- 只能本地编译/测试**纯 JVM 模块**(`core:domain`、`core:model`、`core:common`)。
- **所有 Android 模块**(`app`、`core:ui`、`core:data`、各 `feature`)本地无法编译——需联网(或预热缓存)后由本机/CI 验证。
- 标记说明:✅ 已完成并本地验证;🔄 代码完成,待联网/CI 编译验证;⏸ 需真机。

---

## A. 正确性修复(低成本高价值,先做)

### A1. 深色模式:底部导航栏硬编码白色 🔄(代码完成,待编译验证)
- **目标**:`NavigationBar` 不再固定白色,跟随主题。
- **涉及**:[RecordAllRoot.kt:82](../app/src/main/java/com/vetoer/recordall/RecordAllRoot.kt#L82)
- **验收**:深色主题下底部导航栏为深色 token(`SurfaceBase`),浅色下不变。

### A2. 深色模式:事项强调色用了浅色常量 🔄(代码完成,待编译验证)
- **目标**:`colorForKey` 走主题感知调色板,深色下使用 `DarkRecordColors.Accent*`。
- **涉及**:[RecordVisuals.kt:32](../feature/records/src/main/kotlin/com/vetoer/recordall/feature/records/RecordVisuals.kt#L32)、`core/ui/theme`
- **验收**:深色模式下事项卡片强调色为深色版本;浅色不变;调用点仍可用。

### A3. `today`/本月计数跨零点/跨月不刷新 🔄(代码完成,待编译验证)
- **目标**:App 挂后台跨过零点后,"距今天数""本月记录数""需要关注""今天高亮"能刷新。
- **涉及**:RecordsViewModel、CalendarViewModel、StatsViewModel(`today`/`currentMonth` 目前构造时 `val` 捕获)
- **验收**:模拟日期推进后 UI 指标随之更新(至少在 `onResume`/重新订阅时重算);相关逻辑有单测覆盖。

### A4. 事件日期选择器用了 UTC ✅(已核实为非缺陷,不改动)
- **结论**:`EventEditorDialog` 的 DatePicker 读写两端都用 UTC(写入 `selectedDate.toEpochDay() * MILLIS_PER_DAY`,读回 `Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC)`),这正是 Material3 DatePicker 的推荐用法(其内部日期运算固定按 UTC)。两端一致,不存在"差一天",`selectedDate` 是无时区的 `LocalDate`,展示与保存口径一致。
- **决定**:不做改动,避免把正确逻辑改出回归。

### A5. 统一"天数"口径 ✅(本地测试通过)
- **目标**:统计的平均/最长间隔与首页"距今天数"口径一致(按日历日,考虑事件时区)。
- **涉及**:[IntervalStatsCalculator.kt:31](../core/domain/src/main/kotlin/com/vetoer/recordall/core/domain/stats/IntervalStatsCalculator.kt#L31)、[RecordMappers.kt:57](../core/data/src/main/kotlin/com/vetoer/recordall/core/data/mapper/RecordMappers.kt#L57)
- **验收**:同一批数据两处口径一致;`IntervalStatsCalculatorTest` 增补跨零点/跨时区样例并通过。

---

## B. 数据 / 功能缺口(新增)

### B1. JSON 导入 / 恢复(往返) ⬜
- **目标**:能读回 `DataExporter.buildJson` 导出的备份,恢复事项/事件/笔记(本地优先应用的"数据安全感")。
- **涉及**:新增 `DataImporter`、Repository 批量 upsert、SettingsScreen 入口
- **验收**:导出→清库→导入后数据一致;冲突/版本字段处理明确;有解析单测。

### B2. 笔记关联到具体事件 ⬜
- **目标**:笔记可关联某一次事件(`linkedEventId`),事件详情能看到并跳转关联笔记。
- **涉及**:RecordDao 新增 `observeNotesForEvent`、NoteRepository、NotesScreen 编辑器、事件详情入口
- **验收**:可给某次事件加笔记并在事件处看到;搜索/列表不受影响;有 DAO/Repository 单测。

### B3. 全局时间轴页面 ⬜
- **目标**:倒序查看所有事项的最近事件(PRD「全局时间轴」)。
- **涉及**:复用 `observeAllEvents()`;可并入统计或记录 Tab,或作为独立入口
- **验收**:与首页/日历同一事件展示一致;空态正常。

### B4. 核心动作快捷入口(App Shortcut / 小组件) ⏸
- **目标**:桌面长按快捷方式或小组件一键"记一笔"。
- **涉及**:App Shortcuts(静态/动态)、可选 Glance 小组件
- **验收**:需真机验证点击后正确写入事件。

### B5. "预计下次"预测 ⬜
- **目标**:基于平均间隔展示"预计还有 N 天 / 已逾期",可按逾期程度排序。
- **涉及**:core:domain 预测逻辑、RecordsViewModel、首页卡片
- **验收**:预测值与样例一致;无数据/单条时降级正常;有单测。

---

## C. 架构 / 工程

### C1. 详情页 / 事件编辑提为导航路由 ⬜
- **目标**:详情从页面内 `selectedItemId` 状态改为 `records/{itemId}` 真实路由(返回键、进程恢复、深链)。
- **涉及**:RecordsScreen、RecordAllRoot NavHost
- **验收**:系统返回键从详情回列表;进程被杀后能恢复到详情;底部 Tab 切换行为正常。

### C2. Room DAO instrumented 测试 + 迁移脚手架 ⏸
- **目标**:用真实 Room 校验总览 SQL(相关子查询 + GROUP BY),并搭好迁移测试骨架。
- **涉及**:`androidTest/` 或 Robolectric、`MigrationTestHelper`
- **验收**:关键 DAO 查询有针对真实 SQLite 的测试(需设备/Robolectric 运行)。

### C3. Release 混淆 / 资源裁剪 ⬜
- **目标**:release 构建开启 R8/`shrinkResources` 并配 proguard 规则。
- **涉及**:[app/build.gradle.kts:55](../app/build.gradle.kts#L55)、`proguard-rules.pro`
- **验收**:`assembleRelease` 逻辑正确(签名就绪时);debug 不受影响。

### C4. 全局错误态 ⬜
- **目标**:Repository/加载失败时给出错误提示与重试,而非静默空白。
- **涉及**:各 ViewModel 的 UiState 增加错误分支、各 Screen 错误 UI
- **验收**:注入失败可展示错误态;正常路径不回归。

### C5. 小清理 ⬜
- **目标**:移除死代码,消除重复。
- **涉及**:`PlaceholderScreen`([RecordAllRoot.kt:140](../app/src/main/java/com/vetoer/recordall/RecordAllRoot.kt#L140))、`RecordAllColors` 与 `LightRecordColors` 重复
- **验收**:编译通过;无未使用告警残留。

---

## D. 打磨

### D1. 提醒质量(可配时间 / 深链 / 稍后提醒) ⏸
- **目标**:提醒时间可配置、通知点击深链到事项、支持 snooze、避免每日重复轰炸。
- **涉及**:ReminderWorker、ReminderNotifier、设置页、MainActivity 深链
- **验收**:需真机验证通知触发/点击/稍后。

### D2. 无障碍 contentDescription ⬜
- **目标**:补齐纯图标按钮语义标签(归档、排序、详情图标、日历筛选、日历日格、笔记关联图标)。
- **涉及**:RecordsScreen、CalendarScreen、NotesScreen
- **验收**:关键图标/可点区域有 `contentDescription`;日历日格读作「X月X日,N 条记录」。

### D3. 通知权限 rationale ⬜
- **目标**:首次请求前给一次性说明,避免冷启动即弹。
- **涉及**:MainActivity、设置页
- **验收**:未授权时有说明引导;已授权不打扰。

### D4. 搜索下沉到 DAO(可选) ⬜
- **目标**:事项/笔记搜索由内存过滤改为 DAO/FTS 查询(数据量大时)。
- **涉及**:RecordDao、NoteRepository、相关 ViewModel
- **验收**:搜索结果与现状一致;大数据量下不卡。

---

## 进度日志

<!-- 每完成一项在此追加:日期 · 任务号 · 摘要 · 验证方式 -->
- 2026-07-01 · A4 · 核实 `EventEditorDialog` 日期选择器 UTC 读写两端一致,是 Material3 推荐用法,非缺陷,不改动。
- 2026-07-01 · A5 · `IntervalStatsCalculator` 间隔改为按事件时区的日历日差;新增跨零点、跨时区两个测试。验证:`./gradlew :core:domain:test --offline` BUILD SUCCESSFUL。
- 2026-07-01 · A1 · `RecordAllRoot` 底部 `NavigationBar` 改用 `LocalRecordColors.current.SurfaceBase`,移除硬编码白色与无用 `Color` 导入。验证:待联网/CI 编译(沙箱无法编译 Android 模块)。
- 2026-07-01 · A2 · `accentColorForKey` 改为 `@Composable` 读 `LocalRecordColors`;`colorForKey` 委托之;`AccentColorChoices` 收敛为 key 列表,取色器改用 `colorForKey`。验证:待联网/CI 编译。
- 2026-07-01 · A3 · 新增 `core:data` 的 `currentDateFlow`(按分钟检测跨零点 + distinct),Records/Calendar/Stats 三个 VM 改用之;新增 `CurrentDateFlowTest`。验证:纯逻辑已写测试,但 `core:data` 依赖 `core:database`(KSP)本地无法编译,待联网/CI。
- 2026-10-13 · C2(部分) · 随用车模块 P1 做了第一次 schema 迁移(v1 → v2),迁移测试骨架已搭好:androidTest `MigrationTest`(`MigrationTestHelper`,schema 已打进测试 APK)和 JVM `Migration1To2Test`(sqlite-jdbc 实跑迁移并比对 `2.json` 结构)。验证:`./gradlew test :core:database:assembleDebugAndroidTest` 通过;androidTest 运行和总览 SQL 的 DAO 测试仍待设备,C2 保持 ⏸。
