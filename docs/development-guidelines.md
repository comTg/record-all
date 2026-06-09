# Record All 开发规范与语言约定

## 1. 语言

- 主语言使用 Kotlin。
- UI 使用 Jetpack Compose。
- Gradle 配置使用 Kotlin DSL。
- 文档使用中文，代码命名使用英文。

## 2. Kotlin 约定

- 优先使用不可变数据类。
- 使用 `Flow` 暴露持续变化的数据。
- suspend 函数用于一次性异步操作。
- 时间点使用 `Instant`，展示层再转换为本地日期。
- 避免在 UI 层直接处理复杂日期和统计计算。
- 错误使用明确的 domain error 或 Result 类型，不在深层直接吞掉异常。

## 3. Compose 约定

- Screen 负责页面结构。
- Stateless Composable 负责可复用 UI。
- ViewModel 暴露单一 `UiState`。
- UI 事件通过明确的 callback 或 event 传回 ViewModel。
- Preview 覆盖常见状态：content、empty、loading、error。
- 文案不要写死在复杂组件内部，便于后续国际化。

## 4. 命名约定

- 事项：`TrackableItem`。
- 事件记录：`EventRecord`。
- 笔记：`Note`。
- 首页聚合模型：`ItemOverview`。
- 统计模型：`ItemStats`、`FrequencySeries`、`HeatmapEntry`。

## 5. 包结构建议

示例：

```text
com.recordall.core.model
com.recordall.core.data
com.recordall.core.database
com.recordall.core.domain
com.recordall.core.ui
com.recordall.feature.records
com.recordall.feature.calendar
com.recordall.feature.stats
com.recordall.feature.notes
com.recordall.feature.settings
```

最终包名可以在创建 Android 项目时确定。建议使用稳定、简短、不绑定个人账号的包名，例如：

```text
com.vetoer.recordall
```

## 6. 测试约定

优先测试：

- 统计计算。
- 提醒阈值判断。
- 日期分组和时区转换。
- DAO 查询。
- Repository 本地优先行为。
- ViewModel 状态转换。

测试类型：

- JVM unit test：domain 和 data mapper。
- Room instrumentation test：DAO 和 migration。
- Compose UI test：关键新增记录流程。
- Screenshot test：后续可加入，第一版不强制。

## 7. 可维护性约定

- 不让单个 ViewModel 同时承担多个页面职责。
- 不让 feature 模块直接依赖数据库 Entity。
- 不为未来功能过度设计 UI，但数据层保留必要扩展字段。
- 新增功能优先作为 feature module 接入。
- 通用组件进入 `core:ui` 前，需要至少被两个功能复用。

