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

当前仓库处于早期开发阶段，已经具备可运行的 Android 多模块基础和记录功能闭环。

已实现：

- Android 原生多模块工程，使用 Gradle Kotlin DSL 和 Version Catalog 管理依赖。
- Jetpack Compose + Material 3 应用壳，包含底部导航。
- 记录首页：事项列表、搜索、本月记录数、需要关注数量。
- 事项管理：新增事项、颜色选择。
- 事件记录：快速记录今天、补录历史日期、填写备注、软删除事件。
- 事项详情：历史时间轴、总次数、平均间隔、最长间隔。
- 本地 Room 数据库、Repository、本地优先数据流和预览种子数据。
- 核心日期、统计和 Repository 行为的 JVM 单元测试。

规划中：

- 日历、统计、笔记、设置等模块的完整页面。
- 事项编辑、归档、排序、提醒配置。
- 数据导出、通知提醒、深色模式完善和无障碍检查。
- 后续同步边界和云端实现。

## 技术栈

- 语言：Kotlin
- UI：Jetpack Compose、Material 3
- 架构：模块化、MVVM、Repository
- 异步：Kotlin Coroutines、Flow
- 数据库：Room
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
│   └── ui/                 # 主题、设计 token、通用 Compose 组件
├── feature/
│   └── records/            # 记录首页、事项详情、事件记录 UI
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

## 文档

- [产品需求文档](docs/product-requirements.md)
- [数据模型设计](docs/data-model.md)
- [技术架构与项目框架](docs/technical-architecture.md)
- [UI 设计规范](docs/ui-design-guidelines.md)
- [实施路线图](docs/implementation-roadmap.md)
- [开发规范与语言约定](docs/development-guidelines.md)
- [HTML 移动端原型](docs/prototypes/record-all-mobile-prototype.html)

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

当前仓库尚未声明开源许可证。正式复用、分发或商用前，请先等待维护者补充 `LICENSE` 文件或取得明确授权。
