# NetMonitor - KMP Compose 网络监控教学应用

> 在非 Root 手机上实现网络流量监控、拦截与 Mock 的 Android 应用，基于 Jetpack Compose 构建，附带完整中文教学注释。

## 项目概述

NetMonitor 是一个 **Android 网络调试工具**，通过 **VPN 服务 + 本地 HTTP 代理** 的方式，在不 Root 手机的情况下实现：

- **网络请求实时捕获与展示**
- **请求/响应的拦截与管理**
- **Mock 数据返回（接口模拟）**
- **请求重定向与延迟注入**
- **每请求详情查看**

> 本项目同时也是 **Jetpack Compose 与 Kotlin 多平台（KMP）教学项目**，所有核心文件均包含中英文注释，解释涉及的技术知识点。

## 项目截图（预览）

| 首页仪表盘 | 监控列表 | 规则管理 | 请求详情 |
|-----------|---------|---------|---------|
| 实时统计、启停拦截 | 请求列表、搜索过滤 | 创建/编辑拦截规则 | 请求/响应详情查看 |

## 技术架构

```
┌─────────────────────────────────────────────────────┐
│                    UI (Compose)                      │
│  DashboardScreen │ MonitorScreen │ RuleListScreen    │
│  StatsScreen     │ PacketDetail  │ SettingsScreen    │
└───────────────┬─────────────────────────┬───────────┘
                │ ViewModel + StateFlow   │
┌───────────────▼─────────────────────────▼───────────┐
│              Repository / Engine                     │
│  CaptureRepository  │  RuleEngine  │  MockEngine    │
└───────────────┬─────────────────────────┬───────────┘
                │                         │
┌───────────────▼─────────┐ ┌─────────────▼───────────┐
│   Android VPN Service   │ │   Local HTTP Proxy      │
│  (TUN 虚拟网卡)          │ │  (ServerSocket:8080)    │
│  系统流量 → VPN 接口     │ │  HTTP解析 → 规则匹配     │
│                        │ │  转发/Mock/拦截/延迟     │
└─────────────────────────┘ └─────────────────────────┘
```

### 核心原理

| 层次 | 技术 | 说明 |
|------|------|------|
| **网络拦截** | `VpnService` | Android 系统级 VPN API，捕获所有 TCP 流量 |
| **HTTP 代理** | `ServerSocket` | 本地 8080 端口监听，解析 HTTP 请求/响应 |
| **规则引擎** | `RuleEngine` | 匹配请求域名/路径/方法，执行对应动作 |
| **数据缓存** | `PacketCache` | 内存 LRU 缓存 + SQLite 持久化 |
| **状态管理** | `StateFlow` | ViewModel 层暴露状态，UI 层订阅自动刷新 |
| **UI 框架** | `Jetpack Compose` | 声明式 UI，Material 3 设计语言 |

## 功能详解

### 1. 网络捕获

- 通过 **VpnService** 建立虚拟网卡
- 所有应用流量路由到本地 HTTP 代理
- 实时解析 HTTP 请求/响应
- HTTPS 仅捕获连接信息（域名、端口、时长）

### 2. 流量监控

- **Dashboard 首页**：总请求数、活跃应用、拦截统计、最近请求列表
- **Monitor 详情页**：分页加载、搜索过滤、请求列表
- **Stats 统计页**：请求趋势、方法分布、耗时分布

### 3. 规则控制

支持 **6 种规则动作**：

| 动作 | 说明 | 典型场景 |
|------|------|---------|
| `PassThrough` | 放行请求 | 白名单规则 |
| `Block` | 拦截请求，返回 403 | 屏蔽广告/统计 |
| `Mock` | 返回自定义 Mock 数据 | 接口联调 |
| `Delay` | 延迟后转发 | 弱网模拟 |
| `Redirect` | 重定向到其他服务器 | 环境切换 |
| `ModifyRequest` | 修改请求头/体 | 调试测试 |

### 4. 请求详情

点击任意请求查看完整信息：
- 请求行：方法、URL、协议版本
- 请求头：所有 Header
- 请求体：原始内容
- 响应行：状态码、状态消息
- 响应头：所有 Header
- 响应体：原始内容
- 耗时、是否 Mock/修改

## 环境要求

| 项目 | 版本 |
|------|------|
| Java | 17+（Android Studio 自带 JBR） |
| Android Studio | Ladybug (2024.2+) |
| Gradle | 8.7 |
| Kotlin | 2.0+ |
| Android SDK | API 34 |
| Min SDK | 24 (Android 7.0) |
| Target SDK | 34 (Android 14) |

## 快速开始

### 使用命令行构建

```bash
# 配置 Java 环境（Android Studio 自带的 JBR）
set JAVA_HOME=D:\Program Files\Android\Android Studio\jbr

# 编译 Kotlin 代码（快速检查编译错误）
gradlew compileDebugKotlin

# 完整构建（生成 APK）
gradlew assembleDebug

# APK 输出路径
# androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

### 使用 Android Studio

1. 用 Android Studio 打开项目根目录
2. 等待 Gradle 同步完成
3. 点击 **Run** 运行到模拟器或真机

### 安装与使用

1. 安装 APK 到 Android 7.0+ 设备
2. 打开应用 → **Dashboard** 首页
3. 点击 **启动拦截** → 系统弹出 VPN 授权
4. 确认授权后，开始捕获网络请求
5. 在 **规则** 页面创建拦截规则
6. 在 **监控** 页面查看实时捕获的请求

## 项目结构

```
compose-ui-lesson/
├── androidApp/                          # Android 应用模块
│   └── src/main/kotlin/com/kmp/netmonitor/
│       ├── MainActivity.kt              # 入口 Activity
│       ├── NetMonitorApp.kt             # Application 全局初始化
│       │
│       ├── proxy/                       ★ HTTP 代理核心
│       │   ├── LocalHttpProxy.kt        #  代理服务器
│       │   ├── ProxyConnection.kt       #  连接处理
│       │   ├── HttpParser.kt            #  HTTP 协议解析
│       │   ├── ParsedHttpRequest.kt     #  请求数据模型
│       │   └── ParsedHttpResponse.kt    #  响应数据模型
│       │
│       ├── service/                     # VPN 服务
│       │   ├── NetMonitorVpnService.kt  #  VPN + 代理联动
│       │   └── VpnNotificationHelper.kt #  前台通知管理
│       │
│       ├── engine/                      # 规则引擎
│       │   ├── Interceptor.kt           #  拦截器接口
│       │   ├── RuleEngine.kt            #  规则匹配引擎
│       │   ├── MockEngine.kt            #  Mock 响应生成
│       │   └── VpnInterceptor.kt        #  VPN 拦截实现
│       │
│       ├── model/                       # 数据模型
│       │   ├── CapturedPacket.kt        #  捕获数据包
│       │   ├── Rule.kt                  #  拦截规则
│       │   └── PacketFilter.kt          #  过滤条件
│       │
│       ├── repository/                  # 数据存储
│       │   ├── PacketCache.kt           #  内存 LRU 缓存
│       │   ├── CaptureRepository.kt     #  仓库接口
│       │   └── AndroidCaptureRepository.kt #  实现（内存+DB）
│       │
│       ├── permission/                  # 权限管理
│       │   ├── PermissionManager.kt     #  权限申请
│       │   └── PermissionGuideScreen.kt #  引导页面
│       │
│       └── ui/                          ★ Compose UI
│           ├── NetMonitorNavigation.kt  #  # 导航路由
│           ├── dashboard/               # 首页仪表盘
│           ├── monitor/                 # 监控详情
│           ├── rules/                   # 规则管理
│           ├── stats/                   # 统计页面
│           ├── settings/                # 设置页面
│           ├── components/              # 通用组件
│           └── theme/                   # Material 3 主题
│
├── shared/                              # KMP 共享模块
│   └── src/commonMain/kotlin/com/kmp/netmonitor/
│       ├── model/                       # 共享数据模型
│       └── engine/                      # 共享引擎接口
│
├── docs/
│   └── superpowers/
│       ├── specs/                       # 设计文档
│       └── plans/                       # 实现计划
│
├── build.gradle.kts                     # 根构建脚本
├── settings.gradle.kts                  # 项目设置
└── gradle.properties                    # Gradle 配置
```

## Compose 教学知识点一览

项目中所有核心 Kotlin 文件均包含 `[Compose 教学]` 注释块，解释相关知识点：

| 知识点 | Kotlin/Compose | Android/系统 |
|--------|---------------|-------------|
| 声明式 UI | `@Composable`, 组合 vs 继承 | N/A |
| 状态管理 | `remember`, `mutableStateOf` | `StateFlow`, `collectAsState()` |
| 列表 | `LazyColumn`, `items()` | `RecyclerView` 对比 |
| 布局 | `Column`, `Row`, `Box`, `Modifier` | `ConstraintLayout` 对比 |
| Material 3 | `Card`, `Button`, `NavigationBar` | `MaterialTheme`, `colorScheme` |
| 生命周期 | `LaunchedEffect`, `DisposableEffect` | `ViewModel`, `viewModelScope` |
| 协程 | `launch`, `withContext(IO)` | `Dispatchers`, `Job` |
| 网络 IO | `ServerSocket`, `InputStream` | Coroutine 适配 |
| 数据流 | `Flow`, `StateFlow`, `combine()` | `stateIn()`, `SharingStarted` |
| 设计模式 | MVVM + 单向数据流 | 接口隔离 + 依赖注入 |
| HTTP 协议 | HTTP 请求/响应解析 | 代理服务器原理 |
| VPN | N/A | `VpnService`, TUN 虚拟网卡 |

## 开发路线图

- [x] 项目初始化（KMP + Compose）
- [x] 数据模型定义
- [x] 规则引擎
- [x] HTTP 解析 + 本地代理
- [x] VPN 服务搭建
- [x] 基础 UI 框架
- [x] APK 构建验证
- [ ] TUN 数据包完整转发
- [ ] HTTPS MITM 代理
- [ ] WebSocket 支持
- [ ] 实时流量图表
- [ ] 请求导出（HAR/CSV）

## 构建状态

| 环境 | 状态 |
|------|------|
| compileDebugKotlin | ✅ 通过 |
| assembleDebug (APK) | ✅ 通过 |
| APK 大小 | ~17.5MB |

## 技术说明

### 为什么不使用 Root 方案？

| 方案 | 优缺点 |
|------|--------|
| **VPN 服务**（本项目） | ✅ 无需 Root，系统级 API，捕获所有应用流量<br>❌ HTTPS 需要自签名证书，TUN 包处理复杂 |
| **代理模式** | ✅ 实现简单<br>❌ 需要每个应用单独配置代理 |
| **Root + iptables** | ✅ 最强控制力<br>❌ 需要 Root 权限，不通用 |
| **Xposed 框架** | ✅ 可以 Hook 任意方法<br>❌ 需要 Root，兼容性问题多 |

### 关于 HTTPS

> HTTPS 流量是加密的，VPN 服务只能看到 TCP 层面的连接信息（目标 IP、端口、时序）。
> 要解密 HTTPS 内容，需要实现 **MITM（中间人）代理**：
> 1. 设备安装自签名 CA 证书
> 2. 代理服务器拦截 CONNECT 请求
> 3. 建立两条 SSL 连接：客户端←→代理←→服务器
> 4. 代理解密后转发明文

本项目的 `ProxyConnection.handleConnect()` 目前是直通模式（仅隧道），不涉及 HTTPS 解密。

## 许可证

本项目仅供学习交流使用，请勿用于非法用途。

---

**Built with [AtomCode](https://atomgit.com) · [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) · [Jetpack Compose](https://developer.android.com/jetpack/compose)**
