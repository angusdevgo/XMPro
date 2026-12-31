<div align="center">
  <br/>
  <img width="112" height="112" src="assets/branding/xmpro.png" alt="XMPro Logo">
  <h1>XMPro</h1>
  <p><strong>纯净、轻快、省电的喜马拉雅第三方 Android 客户端</strong></p>
  <p>Jetpack Compose · Material 3 · Media3 · Rust 原生核心</p>

  <p>
    <a href="https://github.com/angusdevgo/XMPro/releases/latest">
      <img src="https://img.shields.io/github/v/release/angusdevgo/XMPro?style=for-the-badge&color=1A4D38&labelColor=0F2B1F&label=Release" alt="Latest Release">
    </a>
    <a href="https://github.com/angusdevgo/XMPro/releases">
      <img src="https://img.shields.io/github/downloads/angusdevgo/XMPro/total?style=for-the-badge&color=2E6F56&labelColor=0F2B1F&label=Downloads" alt="Total Downloads">
    </a>
    <a href="https://github.com/angusdevgo/XMPro/actions/workflows/android.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/angusdevgo/XMPro/android.yml?style=for-the-badge&labelColor=0F2B1F&label=CI" alt="Android CI">
    </a>
    <a href="LICENSE">
      <img src="https://img.shields.io/badge/License-AGPL--3.0--or--later-3B7A5E?style=for-the-badge&labelColor=0F2B1F" alt="License">
    </a>
  </p>

  <p>
    <img src="https://img.shields.io/badge/Android-7.0%2B-1A4D38?style=flat-square&logo=android&logoColor=white" alt="Android 7.0+">
    <img src="https://img.shields.io/badge/ABI-arm64--v8a%20(16KB)-2E6F56?style=flat-square" alt="arm64-v8a">
    <img src="https://img.shields.io/badge/Kotlin-2.0.20-4B836B?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.0.20">
    <img src="https://img.shields.io/badge/Rust-Native%20Core-5D937B?style=flat-square&logo=rust&logoColor=white" alt="Rust Native Core">
  </p>

  <p>
    <a href="#功能一览">功能一览</a> &nbsp;·&nbsp;
    <a href="#架构亮点">架构亮点</a> &nbsp;·&nbsp;
    <a href="#下载与安装">下载与安装</a> &nbsp;·&nbsp;
    <a href="#本地构建">本地构建</a> &nbsp;·&nbsp;
    <a href="#许可与致谢">许可与致谢</a>
  </p>
  <br/>
</div>

---

## 功能一览

<table width="100%">
  <tr>
    <td width="50%" valign="top">
      <h3>🎧 沉浸播放与 AI 文稿</h3>
      <ul>
        <li><b>AI 语音文稿</b>：播放页左滑封面即可阅读，支持自然分段、逐词高亮跟随、点按跳转与持久化时间轴校准</li>
        <li><b>原生 DSP 音效</b>：内置 7 套精选听书音效预设与 10 档声音增强，支持多档音质实时切换</li>
        <li><b>智能跳过头尾</b>：支持官方推荐点位一键应用、专辑级独立跳过与倍速记忆，以及单集临时豁免</li>
        <li><b>系统联动</b>：Media3 托管播放，锁屏、蓝牙与流体云完整支持上/下一集控制与定时关闭</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>🧭 发现、榜单与互动</h3>
      <ul>
        <li><b>分类与榜单</b>：首页集成推荐、分类筛选、题材频道与全品类官方 Top 100 榜单</li>
        <li><b>完整评论区</b>：支持封面弹幕、本集/全书书评切换、回复分页展开，以及发表、回复与删除评论</li>
        <li><b>百集分段选集</b>：长篇有声书按每 100 集快速定位，待播队列支持倒序、区间筛选与单条移出</li>
        <li><b>统一松绿视觉</b>：Material 3 Expressive 动效、流动波浪进度条与深色 / OLED 纯黑主题</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>📚 书单、离线与云同步</h3>
      <ul>
        <li><b>独立书单视图</b>：历史、听更新、订阅、收藏与书签清晰分区，支持顶部一键管理已关注主播</li>
        <li><b>分组离线下载</b>：按专辑自动归类管理，支持下载队列批量暂停、继续与清理</li>
        <li><b>跨端进度同步</b>：本地与云端播放进度自动取新续播，支持多账号一键切换与备份迁移</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>⚡ 省电、流畅与安全</h3>
      <ul>
        <li><b>低功耗听书</b>：默认优先硬件 Audio Offload 直通，配合 200 MB 本地缓存、蜂窝智能音质与下一集预加载</li>
        <li><b>高刷顺滑体验</b>：针对 120Hz 优化界面重组与手势动画，滑动与页面切换稳定跟手</li>
        <li><b>安全可靠更新</b>：本地存储支持原子写入与损坏自动回退，应用内自动检查更新并校验 <code>SHA256SUMS</code></li>
      </ul>
    </td>
  </tr>
</table>

---

## 架构亮点

XMPro 采用 **Kotlin / Jetpack Compose + Rust 原生核心（JNI）** 混合架构，在保持约 3 MB 轻量体积的同时兼顾流畅度与续航：

| 模块 | 实现方式 | 作用 |
| :--- | :--- | :--- |
| **UI 与交互层** | Kotlin · Jetpack Compose · Material 3 | 声明式高刷界面、流畅手势与系统动态取色 |
| **媒体与网络层** | AndroidX Media3 · OkHttp · Coil | 硬件 Offload 低功耗播放、连接复用与磁盘缓存 |
| **原生计算核心** | Rust (`libxmpro_core.so`) | 实时 PCM 音效处理、加解密与签名、AI 文稿解析分段、原子存储校验 |

---

## 下载与安装

1. 前往 [**GitHub Releases**](https://github.com/angusdevgo/XMPro/releases/latest) 下载最新版文件：
   - `XMPro-<版本>-android-arm64-v8a.apk`
   - `SHA256SUMS`（校验文件）
2. 在 Android 设备上直接安装即可。

> [!NOTE]
> - **系统要求**：Android 7.0（API 24）及以上，支持 `arm64-v8a`（已适配 Android 15+ 16KB 页对齐）。
> - **无损升级**：同一签名与包名可直接覆盖安装，完整保留登录态、收听进度与本地配置。

---

## 本地构建

<details>
<summary><strong>点击展开构建环境、签名配置与目录结构</strong></summary>

<br/>

### 环境依赖

| 组件 | 要求 |
| :--- | :--- |
| **JDK** | JDK 17（配置 `JAVA_HOME`） |
| **Android SDK / NDK** | `compileSdk 35` · Build-Tools 35 · NDK `27.2.12479018` |
| **Rust 工具链** | `stable` + `aarch64-linux-android` target |
| **Gradle** | 仓库内置 `android/gradlew`（Gradle 8.9 / AGP 8.7.3） |

### 签名配置

构建 APK 需提供签名凭据（通过环境变量或本地未入库的 `android/keystore.properties` 配置）：

```properties
ANDROID_KEYSTORE_PATH=/path/to/release.jks
ANDROID_KEYSTORE_PASSWORD=...
ANDROID_KEY_ALIAS=...
ANDROID_KEY_PASSWORD=...
```

### 常用命令

```sh
# 运行 Rust 核心测试
cargo test --manifest-path rust/xmpro-core/Cargo.toml

# 运行 Android 单元测试（无需签名）
./android/gradlew -p android :app:testDebugUnitTest

# 构建 Debug / Release APK（自动编译并打包 libxmpro_core.so）
./android/gradlew -p android :app:assembleDebug
./android/gradlew -p android :app:assembleRelease
```

产物输出路径：
- `android/app/build/outputs/apk/debug/app-debug.apk`
- `android/app/build/outputs/apk/release/app-release.apk`

### 目录结构

```text
├── android/app/src/main/kotlin/teikengstudio/xmpro/
│   ├── api/           # 接口请求、签名与数据解析
│   ├── data/          # 本地存储、多账号与同步状态
│   ├── download/      # 离线下载与队列调度
│   ├── model/         # 领域数据模型
│   ├── nativebridge/  # Rust JNI 桥接与回退层
│   ├── player/        # Media3 播放服务与音效接入
│   ├── ui/            # Jetpack Compose 页面与 ViewModel
│   └── updater/       # 应用内更新检查与校验
└── rust/xmpro-core/   # Rust 原生核心（DSP / 加密 / 文稿 / 存储）
```

</details>

---

## 许可与致谢

本项目基于 [AGPL-3.0-or-later](LICENSE) 协议开源。

- [teikengstudio/XMPlus](https://github.com/teikengstudio/XMPlus) — 部分功能与实现参考
- [sld272/Ximalaya-Downloader-Next](https://github.com/sld272/Ximalaya-Downloader-Next) — 登录与签名算法参考
- 感谢 [LINUX DO](https://linux.do/) 社区提供的技术交流环境

> [!IMPORTANT]
> **免责声明**：本项目与喜马拉雅官方无任何关联，仅供个人学习与研究使用，请使用自有账号并遵守相关服务条款。
