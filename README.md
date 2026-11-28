# Record All

![Platform](https://img.shields.io/badge/platform-Android-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.0-7F52FF)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)
![Min SDK](https://img.shields.io/badge/minSdk-26-34A853)
![Status](https://img.shields.io/badge/status-early%20development-F9AB00)

Record All 是一个本地优先的 Android 个人记录应用，用来快速回答：

> 我上次做某件事是什么时候？

它适合记录理发、运动、体检、换牙刷、保养设备等低频但重要的生活事件。项目第一版聚焦轻量记录、历史回看、基础统计和离线可用，后续会继续扩展日历、笔记、提醒、导出和同步预留能力。

![Record All mobile prototype](docs/prototypes/record-all-mobile-prototype.png)

## 项目状态

当前仓库的五个底部导航模块均已可用,具备完整的本地记录闭环、日历、统计、笔记、提醒与设置/导出能力。

已实现：

- Android 原生多模块工程，使用 Gradle Kotlin DSL 和 Version Catalog 管理依赖。
- Jetpack Compose + Material 3 应用壳，使用 Navigation Compose 的底部导航真实路由。
- 记录模块：事项列表/搜索/排序、本月记录数、需要关注数量;新增/编辑/归档事项(名称、颜色、图标、描述、提醒阈值);快速记录、补录(DatePicker)、事件编辑与删除;事项详情含时间轴、总次数、平均/最长间隔与关联笔记。
- 日历模块：月视图、每日事件标记、点选日期查看当天事件、按事项筛选。
- 统计模块：全局概览、近 12 个月趋势、星期分布热力、单事项统计。
- 笔记模块：独立笔记、搜索、置顶、关联事项。
- 提醒：基于 WorkManager 的“超过 N 天未记录”通知,含 Android 13+ 通知权限流程。
- 用车模块(纯电):记录首页用车卡片与快捷「充电」;记一次充电(表显里程、充电前后电量%、金额,实时预览本区间电耗并校验录入);用车总览(本月/今年/全部的里程、百公里电耗、充电费用、每公里成本,月度趋势,充电构成);按月分组的充电记录;设置页车辆管理与充电记录 CSV 导出。
- 设置：浅色/深色/跟随系统主题、JSON 全量(含用车数据,`version: 2`)与 CSV 事件导出、关于页。
- WebDAV 云同步:全部数据(含软删除墓碑)以一份 JSON 快照保存在 WebDAV 上,按行 last-write-wins 双向合并;打开/离开 App 时和后台每 6 小时自动同步,也可在设置页手动同步;支持主地址 + 备用地址自动切换(如 Tailscale + 局域网)。
- 本地 Room 数据库(schema v2,`MIGRATION_1_2` 只新增用车两张表)、Repository(记录/笔记/用车)、本地优先数据流、AppContainer 依赖容器。
- 核心日期、统计、用车区间/统计/校验计算、Repository 行为、数据库迁移(JVM 上用 SQLite 实跑)与数据导出的 JVM 单元测试;androidTest 迁移测试需设备运行。

规划中：

- 将事项详情、编辑下沉为独立 navigation 路由,并视规模评估迁移到 Hilt。
- 笔记关联到具体事件、事件详情页、日历热力图与更丰富的统计图表。
- 同步:冲突提示、远端历史备份、清理长期不用的墓碑。
- 用车模块 P2:里程快照、桌面快捷方式、日历联动、多车切换、导入历史充电记录。
- 更完整的无障碍走查与发布签名流程。

## 技术栈

- 语言：Kotlin
- UI：Jetpack Compose、Material 3、Navigation Compose
- 架构：模块化、MVVM、Repository、手写依赖容器(AppContainer)
- 异步：Kotlin Coroutines、Flow
- 数据库：Room
- 偏好：DataStore(主题、同步设置)
- 后台：WorkManager(提醒检查、后台同步)
- 网络：OkHttp(WebDAV 同步)
- 构建：Gradle Wrapper、Gradle Kotlin DSL、Version Catalog
- 测试：JUnit、kotlin-test、kotlinx-coroutines-test

关键版本以 [gradle/libs.versions.toml](gradle/libs.versions.toml) 为准。

## 项目结构

```text
.
├── app/                    # Android 应用入口、根导航、应用初始化
├── core/
│   ├── common/             # 通用工具，例如日期计算
│   ├── model/              # 纯 Kotlin domain model
│   ├── database/           # Room database、DAO、Entity、schema
│   ├── data/               # Repository 接口与本地优先实现
│   ├── domain/             # 业务计算，例如统计间隔
│   ├── sync/               # 远端存储边界与 WebDAV 客户端
│   └── ui/                 # 主题、设计 token、通用 Compose 组件
├── feature/
│   ├── records/            # 记录首页、事项详情、事件记录 UI
│   ├── notes/              # 笔记列表与编辑
│   ├── calendar/           # 月历与当天事件
│   ├── stats/              # 统计概览与图表
│   └── vehicle/            # 用车:充电记录、里程、电耗与花费
├── docs/                   # 产品、架构、数据模型、路线图和原型文档
└── gradle/                 # Gradle wrapper 与版本目录
```

## 快速开始

### 环境要求

- Android Studio 或等价 Android SDK 环境
- JDK 17
- Android SDK Platform 36
- 可选：一台 Android 8.0 及以上设备或模拟器

### 拉取与构建

```bash
git clone https://github.com/comTg/record-all.git
cd record-all
./gradlew :app:assembleDebug
```

安装到已连接设备：

```bash
./gradlew :app:installDebug
```

也可以直接用 Android Studio 打开仓库根目录，选择 `app` 配置运行。

> Debug 构建不需要 release 签名文件。不要为了本地调试复制 `keystore.properties.example`；只有准备 release 包时才需要创建真实的 `keystore.properties`。

## 常用命令

```bash
# 运行全部可用测试
./gradlew test

# 运行 app debug 构建
./gradlew :app:assembleDebug

# 运行 release 构建，需要先配置签名
./gradlew :app:assembleRelease
```

## Release 签名

Release 构建会读取根目录的 `keystore.properties`：

```properties
storeFile=keystore/recordall-release.jks
storePassword=...
keyAlias=recordall
keyPassword=...
```

真实的 `keystore.properties`、`keystore/`、`*.jks` 和 `*.keystore` 都应保留在本机，不要提交到仓库。更多说明见 [docs/release-build.md](docs/release-build.md)。

## WebDAV 同步默认配置

构建时会读取根目录的 `webdav.properties`，作为 App 里 WebDAV 同步的默认连接信息（App 内修改过设置后以 App 内为准）：

```properties
serverUrl=http://100.64.0.1:5005
backupUrl=http://192.168.1.2:5005
username=...
password=...
directory=apps/record-all
```

- `serverUrl` 连不上时自动改用 `backupUrl`；同步文件保存在 `<服务器>/<directory>/record-all-sync.json`。
- 文件含密码，已被 `.gitignore` 忽略，参照 `webdav.properties.example` 创建。不创建也可以构建，届时在设置页「云同步」里手动填写。
- 配置了默认连接时自动同步默认开启，Debug 构建也不再写入演示数据，避免把演示数据同步到云端。

## 文档

- [产品需求文档](docs/product-requirements.md)
- [数据模型设计](docs/data-model.md)
- [技术架构与项目框架](docs/technical-architecture.md)
- [UI 设计规范](docs/ui-design-guidelines.md)
- [实施路线图](docs/implementation-roadmap.md)
- [开发规范与语言约定](docs/development-guidelines.md)
- [HTML 移动端原型](docs/prototypes/record-all-mobile-prototype.html)
- [用车模块设计方案](docs/superpowers/specs/2026-10-13-vehicle-module-design.md)

## 开发约定

- 文档使用中文，代码命名使用英文。
- UI 层不直接访问 DAO，feature 模块不依赖 Room Entity。
- ViewModel 暴露单一 `UiState`，Screen 负责渲染状态和分发事件。
- 时间点使用 `Instant` 保存，展示层再转换为本地日期。
- 统计、提醒、日期分组等业务逻辑优先放在 `core:domain` 或可测试的纯 Kotlin 层。
- 新增共享 UI 组件前，优先确认至少有两个功能会复用。

## 贡献

欢迎提交 issue、建议和 pull request。比较适合优先参与的方向：

- 完善记录模块的编辑、归档和排序。
- 补齐日历、统计、笔记、设置模块。
- 增加 Room migration、DAO 和 ViewModel 测试。
- 改进 Compose 预览、深色模式和无障碍体验。
- 完善 CI、发布流程和开源治理文件。

提交 PR 前建议至少运行：

```bash
./gradlew test :app:assembleDebug
```

## 许可证

本项目基于 MIT 许可证开源，详见 [LICENSE](LICENSE)。
