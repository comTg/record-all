# ADR 0001: Android 技术栈选择

## 状态

Accepted

## 背景

Record All 第一版目标是快速做出稳定的 Android 个人记录应用，同时为后续新增模块、云同步、多端扩展保留空间。

项目需要：

- 离线可用。
- 本地数据可靠。
- UI 开发效率高。
- 易于扩展功能模块。
- 统计和提醒逻辑便于测试。

## 决策

采用原生 Android 技术栈：

- Kotlin。
- Jetpack Compose。
- Material 3。
- Room。
- DataStore。
- Hilt。
- WorkManager。
- Coroutines + Flow。
- Navigation Compose。
- Gradle Kotlin DSL + Version Catalog。

采用功能模块化结构：

- `core:*` 承接通用模型、数据、UI、同步、通知能力。
- `feature:*` 承接记录、日历、统计、笔记、设置等业务功能。

## 原因

- Kotlin + Compose 是现代 Android 原生开发的主流路线。
- Room 适合本地优先的数据模型。
- Flow 能自然表达本地数据库变化。
- WorkManager 适合轻量后台提醒。
- Hilt 和模块化能保持依赖边界清晰。
- 原生 Android 比跨平台方案更适合先打磨系统通知、离线数据库、Compose 体验。

## 备选方案

### Flutter / React Native

优点：

- 未来做 iOS 更直接。
- 跨平台 UI 一致。

缺点：

- 第一版主要目标是 Android，跨平台会引入额外工程复杂度。
- Android 原生通知、后台任务和数据库体验需要额外桥接。

### 单模块 Android

优点：

- 起步最快。
- 配置最少。

缺点：

- 后续新增模块和同步时容易积累结构债。
- feature 边界不清晰，测试和维护成本会上升。

## 影响

- 第一版工程搭建略重于单模块项目。
- 后续扩展记录类型、提醒、导入导出、云同步时更平滑。
- 需要在早期严格控制模块边界，避免过度抽象。

