# OpenWeibo v1.0.0 与原版（v0.12.2）的主要区别

本文档总结了当前现代化版本（`v1.0.0`）相对于原版（`v0.12.2`，基线提交 `08a1ac8`）在**安全性、系统目标、UI 视觉、功能体验与工程化发布**等方面的全部改动。

---

## 一、核心对比总览

| 维度 | 原版（v0.12.2） | 当前版本（v1.0.0） |
| --- | --- | --- |
| **Android 平台支持** | `minSdk 26` / `targetSdk 35` | **仅支持 Android 16+（`minSdk/compileSdk/targetSdk = 36`）** |
| **构建工具链** | Gradle 8.9 · AGP 8.7.3 · Kotlin 2.0.21 | **Gradle 8.13 · AGP 8.13.2 · Kotlin 2.1.21** |
| **依赖源** | 阿里云 Maven + 腾讯云 Gradle 镜像 | **Google 官方仓库 + Google Maven Central GCS 镜像 + Gradle 官方分发源** |
| **字体方案** | 内置 `Geist` / `GeistMono` 第三方 TTF 字体 | **全面调用 Android 系统默认字体**（已删除内置字体与协议文件） |
| **UI 风格** | 黑白终端 / Windows 风格、硬边框、英文等宽标签 | **Android 16 Material 3 / Material You 动态取色**、圆角色调卡片、胶囊导航栏 |
| **应用图标** | 大号折线 `W` + 易被裁切的右上角绿点 | **重绘珊瑚红渐变自适应图标**（居中信息流气泡 + 信号弧）+ 独立 Material You 单色主题层 |
| **登录交互** | WebView + 底部常驻「我已登录，继续」手动按钮 | **极简全屏 WebView + 多信号 `SUB` Cookie 自动检测秒进**，移除底部常驻按钮 |
| **Release 构建** | 未开启混淆与资源压缩（`isMinifyEnabled = false`） | **开启 R8 代码混淆与资源压缩**（Release APK 缩减至 ~4.7 MB） |
| **发布与更新** | 手动打包、无应用内更新检测 | **GitHub Actions 自动测试、自动签名、自动语义化版本迭代与 Release 发布 + 应用内更新检测跳转浏览器下载** |

---

## 二、安全性加固

1. **会话 Cookie 作用域严格隔离（防跨域/降级泄露）**
   - 新增 `WeiboSecurity` 工具类与 OkHttp 网络拦截器 `credentialScopingNetworkInterceptor()`，应用于 `WeiboApi`、`WeiboChatApi`、`WeiboNotificationApi`、`VideoSaver` 与视频播放器。
   - 仅对可信的微博/新浪 HTTPS 域名发送 `Cookie`、`X-XSRF-TOKEN` 与 `X-Up-Auth`；在任意请求（包括 HTTP 重定向跳数）离开可信域名时自动剥离凭证，并全局禁用 `followSslRedirects`（防止 HTTPS→HTTP 降级重定向）。
   - 视频播放器从 `DefaultHttpDataSource` 替换为基于 OkHttp 的 `ScopedCookieHttpDataSource`。
2. **退出登录与登录完成后彻底清理 WebView 明文 Cookie**
   - 原版退出登录仅清除了加密的 `SharedPreferences`，WebView 自带的 `CookieManager` 仍在磁盘保留明文 Cookie，导致退出后可能自动重登。
   - 现已在 `SessionManager.clear()`（退出登录/会话过期）以及登录校验成功后，统一清除 `CookieManager` 与 `WebStorage`。
3. **登录 WebView 加固**
   - 将 `mixedContentMode` 收紧为 `MIXED_CONTENT_NEVER_ALLOW`，显式关闭 `allowFileAccess` 与 `allowContentAccess`。
   - 重写 `shouldOverrideUrlLoading`，限制顶层导航仅允许微博/新浪可信 HTTPS 域名。
4. **视频上传动态地址校验**
   - 对 `dispatch` 接口动态下发的 `init_url`、`upload_url`、`check_url` 增加 HTTPS 与微博/新浪可信域名校验。

---

## 三、Android 16+ 专属现代化与依赖升级

- **移除历史 Android 兼容代码**：
  - 移除 `WRITE_EXTERNAL_STORAGE` 权限声明、旧版外部存储路径写入代码及运行时权限弹窗，统一使用 `MediaStore` 分区存储保存图片与视频。
  - 移除 Android 9 以下的旧版 `GifDecoder` 回退分支，直接使用系统原生 `AnimatedImageDecoder`。
  - 移除 `themes.xml` 中在 Android 15/16 Edge-to-Edge 模式下已废弃的 `statusBarColor`、`navigationBarColor`、`windowDrawsSystemBarBackgrounds`，改用 `SystemBarStyle.auto` 与预测性返回（`enableOnBackInvokedCallback="true"`）。
- **核心库升级**：
  - Compose BOM `2024.10.01` → `2025.05.01`
  - AndroidX `core-ktx 1.16.0`、`lifecycle 2.9.1`、`activity-compose 1.10.1`
  - **Coil 2 → Coil 3**（`io.coil-kt.coil3` `3.2.0`，接入 `OkHttpNetworkFetcherFactory`）
  - OkHttp `4.12.0` → `5.1.0`、Media3 `1.5.1` → `1.7.1`、Jsoup `1.18.1` → `1.24.1`（修复旧版漏洞）、`kotlinx-serialization-json 1.8.1`
  - 消除全部编译废弃警告（`AutoMirrored` 图标、移除 `databaseEnabled`、升级 Kotlin 2 `compilerOptions` DSL），全量 UA 更新至 `Android 16 / Chrome 136`。

---

## 四、UI 视觉、字体与图标重塑

- **系统默认字体**：删除打包在 APK 中的 `geist.ttf`、`geist_mono.ttf` 及字体协议文件，全应用改用 `FontFamily.Default`（自动跟随系统字体，计数区域启用 `tnum` 等宽数字）。
- **Material 3 动态取色**：`OpenWeiboTheme` 接入 Android 16 原生 `dynamicDarkColorScheme` / `dynamicLightColorScheme`，全应用色彩跟随系统壁纸自动适配。
- **现代组件重塑**：
  - 底部导航栏升级为原生 Material 3 `NavigationBar`；
  - 卡片圆角升级为 `20.dp`，弱化硬边框，按钮与筛选标签统一为圆润胶囊样式，开关替换为原生 Material 3 `Switch`；
  - 清除「我的」与「登录」页面中的 `WINDOWS EDITION`、`OpenCode Windows 风格`、`Geist / NATIVE` 等旧版桌面终端文案与装饰。
- **全新应用图标**：重绘符合 Android 16 Adaptive Icon 安全区规范的珊瑚红渐变矢量图标（居中圆润信息流气泡 + 广播信号弧），并提供独立的 Material You 单色主题图标。

---

## 五、新增功能与体验优化

1. **登录页体验升级**：移除底部常驻的「我已登录，继续」按钮，扩大网页登录可视区；同时监听页面加载、SPA 路由变化及 `SUB=` Cookie 写入，登录完成后自动验证并直接进入主界面。
2. **应用内更新检测与浏览器下载**：新增 `UpdateChecker`，应用启动时静默检查 GitHub Releases 最新版本，「我的 → 关于 → 检查更新」支持手动检测；发现新版本弹窗提示并直接跳转系统浏览器下载 `OpenWeibo-vX.Y.Z.apk`。
3. **接收其他应用分享直达发博**：在 `MainActivity` 中正式打通 `ACTION_SEND` / `ACTION_SEND_MULTIPLE`，从相册、微信、QQ 分享图片或视频到 OpenWeibo 时自动打开发微博页并附带对应媒体。
4. **自由搜索入口与交互式搜索栏**：在时间线与热搜页顶栏新增搜索按钮，搜索页升级为可自由输入、清空、回车提交的胶囊搜索栏，不再局限于点击热搜词条。
5. **首页时间线本地轻量缓存**：新增按 UID 隔离的 `FeedCacheStore`，冷启动时优先秒出缓存内容并在后台静默刷新，退出登录时自动清空缓存。

---

## 六、自动化构建、签名与版本迭代

- **单元测试**：补齐 `WeiboSecurityTest`、`WeiboTextTest`、`UpdateCheckerTest` JVM 单元测试。
- **CI 自动签名与发布**（`.github/workflows/build.yml`）：
  - 每次推送到 `main` 自动运行单元测试、打包 R8 混淆后的**正式签名 APK**（命名为 `OpenWeibo-v<version>.apk`），并自动发布 GitHub Release。
  - 基于 `version.properties` 与 Conventional Commits 规范自动迭代版本号：
    - 破坏性变更（`BREAKING CHANGE` / `!:`）→ 大版本 `+1`（`1.0.0` → `2.0.0`）
    - 新功能（`feat:`）→ 中版本 `+1`（`1.0.0` → `1.1.0`）
    - 修复/常规改动（`fix:` / `chore:` 等）→ 小版本 `+1`（`1.0.0` → `1.0.1`）
