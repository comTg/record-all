# Record All 文档索引

`Record All` 是一个本地优先、预留同步能力的 Android 个人记录应用。第一版聚焦记录“上次做某事是什么时候”、时间轴/日历回顾、统计可视化、轻量笔记和简单提醒。

## 文档

- [产品需求文档](product-requirements.md)
- [数据模型设计](data-model.md)
- [技术架构与项目框架](technical-architecture.md)
- [UI 设计规范](ui-design-guidelines.md)
- [HTML 移动端原型](prototypes/record-all-mobile-prototype.html)
- [原型总览 PNG](prototypes/record-all-mobile-prototype.png)
- [开发规范与语言约定](development-guidelines.md)
- [Release 构建与签名](release-build.md)
- [实施路线图](implementation-roadmap.md)
- [技术选型 ADR](adr/0001-android-stack.md)
- [Superpowers 设计规格](superpowers/specs/2026-06-08-record-all-design.md)
- [UI 设计规格](superpowers/specs/2026-06-08-record-all-ui-design.md)
- [用车模块设计方案](superpowers/specs/2026-10-13-vehicle-module-design.md)
- [用车模块 HTML 原型](prototypes/vehicle-module-mock.html)

## 当前确认的关键决策

- 首页采用“记录优先”结构。
- 记录模型采用“事件型为主，自动计算最后一次”。
- 笔记可独立存在，也可关联事项或具体事件。
- 技术路线采用原生 Android：Kotlin + Jetpack Compose。
- 数据策略采用本地优先，预留云同步能力。
- 统计第一版包含基础统计和可视化。
- 提醒第一版支持“超过 N 天未记录时提醒”。
- 用车模块（纯电）以记录首页卡片为入口，不新增底部 Tab；数据库 v2 新增 `vehicles`、`charge_records` 两张表，不改旧表。
