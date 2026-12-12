<div align="center">
  <img width="128" height="128" src="assets/branding/xmpro.png" alt="XMPro">
  <h1>XMPro</h1>
  <p>纯净、现代的喜马拉雅第三方 Android 客户端 · Kotlin + Jetpack Compose</p>

  [![Android CI](https://github.com/angusdevgo/XMPro/actions/workflows/android.yml/badge.svg)](https://github.com/angusdevgo/XMPro/actions/workflows/android.yml)
  [![GitHub release](https://img.shields.io/github/release/angusdevgo/XMPro)](https://github.com/angusdevgo/XMPro/releases/latest)
  [![GitHub downloads](https://img.shields.io/github/downloads/angusdevgo/XMPro/total)](https://github.com/angusdevgo/XMPro/releases)
  [![License](https://img.shields.io/badge/license-AGPL--3.0--or--later-blue)](LICENSE)

  <p>
    <a href="#核心特性">核心特性</a> ·
    <a href="#下载与安装">下载与安装</a> ·
    <a href="#本地构建">本地构建</a> ·
    <a href="#许可与致谢">许可与致谢</a>
  </p>
</div>

---

## 项目简介

**XMPro** 是面向 Android 平台的喜马拉雅第三方收听客户端，采用 **Kotlin + Jetpack Compose + Material 3** 原生构建，结合磨砂玻璃视觉层次与轻量流畅的交互体验。

- **系统要求**：Android 7.0（API 24）及以上，仅构建 `arm64-v8a` 架构
- **核心引擎**：AndroidX Media3（ExoPlayer + MediaSessionService）

---

## 核心特性

### 发现与浏览
- **首页频道**：顶部居中气泡频道栏，支持自定义频道增减与排序。
- **分类发现**：推荐与小说频道内置全部分类、子分类筛选、热门/最新排序及无限滚动分页。
- **官方榜单**：独立「榜单」频道，支持切换全品类官方专辑榜单，展示 Top 100 排位徽章与完整分页。

### 沉浸播放
- **后台与系统联动**：锁屏、通知栏（含流体云）完整显示封面、进度与上一集/下一集控制，息屏自动连播。
- **实时音效**：内置软件 DSP 音效引擎，提供 20 档听书音效预设，支持实时切换与强度调节。
- **跳过片头片尾**：智能模式接入官方推荐位置自动定位；手动模式支持 0–180 秒精细调节并支持一键定位建议位置。
- **评论与弹幕**：播放页封面支持开启单集评论弹幕；评论面板支持切换「本集 / 全书」与「热门 / 最新」，专辑页顶部直达全书书评区。
- **选集与队列**：长篇专辑按每 100 集分段展示，待播队列同步支持区间筛选；支持 0.5×–3.0× 倍速记忆、定时关闭与多档音质切换。

### 离线下载
- **专辑分组**：已下载内容按专辑自动归类，支持展开查看单集明细。
- **队列管理**：下载中列表支持批量暂停、批量继续与清理操作，重启后自动恢复安全状态。

### 个人与听时
- **书单与进度**：听更新、订阅、历史、收藏独立维护（订阅不自动关注主播）；支持播放书签与云端进度双向同步。
- **听时与福利**：显示设备可用听时，支持福利任务展示、低余额自动领取及完整接口状态反馈。

### 账号与外观
- **多账号与迁移**：支持多账号免重登一键切换、Cookie 导出导入迁移，以及配置与书单的备份恢复。
- **视觉主题**：支持 Android 12+ 动态取色、7 套内置预设主题、深色模式与 OLED 纯黑模式，配合磨砂玻璃卡片与沉浸状态栏。
- **应用内更新**：内置检查更新，下载后自动校验 `SHA256SUMS` 并调起系统安装。

---

## 下载与安装

前往 [Releases](https://github.com/angusdevgo/XMPro/releases) 下载最新版本：

- `XMPro-<版本>-android-arm64-v8a.apk`
- `SHA256SUMS`（可选校验文件）

> **注意**：安装包仅支持 `arm64-v8a` 设备（Android 7.0+）。`debug` 与 `release` 使用同一 `applicationId` 与签名，可直接覆盖升级并保留本地数据。

---

## 本地构建

### 环境要求

| 项目 | 要求 |
| :--- | :--- |
| **JDK** | JDK 17（配置 `JAVA_HOME`） |
| **Android SDK** | `compileSdk 35` / Build-Tools 35 |
| **Gradle** | 使用仓库自带 `android/gradlew`（Gradle 8.9 / AGP 8.7.3） |

### 签名配置

构建 APK 时需提供签名信息（四项缺一不可，可通过环境变量或 `android/keystore.properties` 提供，文件已忽略入库）：

```properties
ANDROID_KEYSTORE_PATH=/path/to/release.jks
ANDROID_KEYSTORE_PASSWORD=...
ANDROID_KEY_ALIAS=...
ANDROID_KEY_PASSWORD=...
```

### 常用命令

```sh
# 运行单元测试（无需签名）
./android/gradlew -p android :app:testDebugUnitTest

# 构建 Debug / Release APK
./android/gradlew -p android :app:assembleDebug
./android/gradlew -p android :app:assembleRelease
```

产物输出路径：
- `android/app/build/outputs/apk/debug/app-debug.apk`
- `android/app/build/outputs/apk/release/app-release.apk`

### 源码结构

```text
android/app/src/main/kotlin/teikengstudio/xmpro/
├── api/       # 接口封装、签名与数据解析
├── data/      # 本地持久化、多账号与听时账本
├── download/  # 离线下载调度与任务管理
├── model/     # 领域数据模型
├── player/    # 播放控制与 DSP 音效处理
├── ui/        # Jetpack Compose 页面与 ViewModel
└── updater/   # 应用内更新检查、下载与校验
```

---

## 许可与致谢

本项目基于 [AGPL-3.0-or-later](LICENSE) 开源。

- [teikengstudio/XMPlus](https://github.com/teikengstudio/XMPlus)：部分功能与实现参考
- [sld272/Ximalaya-Downloader-Next](https://github.com/sld272/Ximalaya-Downloader-Next)：登录与签名算法参考
- 感谢 [LINUX DO](https://linux.do/) 社区提供的技术交流环境

> **免责声明**：本项目与喜马拉雅官方无任何关联，仅供个人学习与研究使用，请使用自有账号并遵守相关服务条款。
