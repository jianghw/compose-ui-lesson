# NetMonitor — KMP Compose 网络监控教学应用

> 在非 Root 手机上实现网络流量监控、拦截与 Mock 的跨平台应用。  
> **Android 端** 基于 Jetpack Compose + VpnService 构建。  
> **桌面端** 基于 Compose Desktop (JVM) 构建。  
> **Web 端** 内嵌 HTML/JS SPA，浏览器直接访问。  
> 所有核心文件附带完整中文教学注释 `[Compose 教学]`。

---

## 项目概述

NetMonitor 是一个 **跨平台网络调试工具**，通过 **VPN 服务 + 本地 HTTP 代理 + 远程控制** 的方式，在不 Root 手机的情况下实现：

| 功能 | Android App | 桌面端控制台 | Web 浏览器 |
|------|:-----------:|:-----------:|:----------:|
| 网络请求实时捕获 | ✅ | ✅ (远程) | ✅ (远程) |
| 请求/响应详情查看 | ✅ | ✅ | ✅ |
| 拦截规则管理 (CRUD) | ✅ | ✅ | ✅ |
| Mock 数据返回 | ✅ | ✅ | ✅ |
| 请求阻断/延迟/重定向 | ✅ | ✅ | ✅ |
| 拦截启停控制 | ✅ | ✅ | ✅ |
| 流量统计 | ✅ | ✅ | ✅ |

> 本项目同时也是 **Jetpack Compose + Compose Multiplatform + Kotlin 教学项目**，所有核心文件均包含中文教学注释，解释涉及的技术知识点。

---

## 快速开始

### 1. 构建 Android APK

```bash
set JAVA_HOME=D:\Program Files\Android\Android Studio\jbr
gradlew :androidApp:assembleDebug
# APK: androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

### 2. 安装到手机

1. 安装 APK → 打开应用
2. **Dashboard** 点击「启动拦截」→ 授权 VPN
3. 开始捕获网络请求

### 3. 远程控制

#### 方式 A：桌面端控制台（Compose Desktop）

```bash
gradlew :desktopApp:run
```

- 输入手机 IP:9527 → 连接
- 或通过 USB: `adb forward tcp:9527 tcp:9527`，连接 `127.0.0.1:9527`

#### 方式 B：Web 管理面板（浏览器）

手机浏览器打开：
```
http://<手机IP>:8081/
```

或电脑浏览器通过 USB ADB 转发：
```bash
adb forward tcp:8081 tcp:8081
# 浏览器打开 http://127.0.0.1:8081/
```

---

## 技术架构

```
┌──────────────────────────────────────────────────────────────────┐
│                       远程控制层 (Remote)                          │
│  ┌──────────────┐     ┌──────────────────┐                       │
│  │ Web 管理面板  │     │  桌面端控制台     │                       │
│  │ (HTML/CSS/JS)│     │ (Compose Desktop)│                       │
│  │ http://:8081 │     │  TCP :9527       │                       │
│  └──────┬───────┘     └────────┬─────────┘                       │
│         │ WebSocket            │ TCP Socket                       │
│  ┌──────▼──────────────────────▼──────────────────────────┐      │
│  │                 Android 服务端                           │      │
│  │  WebServer(:8081) + ControlServer(:9527)                │      │
│  │  REST/WS + 协议编解码 (ProtocolCodec)                    │      │
│  └──────────────┬─────────────────────────────┬───────────┘      │
└─────────────────┼─────────────────────────────┼──────────────────┘
                  │                             │
┌─────────────────▼─────────────────────────────▼──────────────────┐
│                  Android VPN 拦截层                               │
│  ┌────────────────────┐       ┌───────────────────────────────┐  │
│  │  VpnService         │       │  本地 HTTP 代理 (:8080)        │  │
│  │  TUN 虚拟网卡        │──────►│  HTTP 解析 + 规则匹配         │  │
│  │  系统流量 → VPN 接口  │       │  转发/Mock/拦截/延迟          │  │
│  └────────────────────┘       └───────────────────────────────┘  │
└──────────────────────────────────────────────────────────────────┘

┌──────────────────────────────────────────────────────────────────┐
│                   KMP 共享层 (commonMain)                         │
│  ┌────────────┐  ┌──────────┐  ┌──────────┐  ┌────────────────┐  │
│  │ 数据模型    │  │ 规则引擎  │  │ 模拟引擎  │  │ 通信协议        │  │
│  │ Captured   │  │RuleEngine│  │MockEngine│  │ControlMessage  │  │
│  │ Packet/Rule│  │Pattern   │  │录制定位   │  │ProtocolCodec   │  │
│  └────────────┘  └──────────┘  └──────────┘  └────────────────┘  │
└──────────────────────────────────────────────────────────────────┘
```

### 通信协议

```
┌─────────────────────┐         TCP :9527         ┌──────────────────┐
│   Android (服务端)   │◄═══════════════════════►│   桌面端 (客户端)  │
│                     │     [4字节长度头][JSON]    │                   │
│  ControlServer      │                          │  ControlClient    │
│  WebServer (:8081)  │◄──── WS/REST API ───────│  浏览器 (Web)     │
└─────────────────────┘                          └──────────────────┘

消息格式：4字节大端序长度头 + kotlinx.serialization JSON
连接方式：USB (adb forward) 或 Wi-Fi 直连
```

---

## 项目结构

```
compose-ui-lesson/
├── shared/                                    ★ KMP 共享模块
│   └── src/
│       ├── commonMain/kotlin/com/kmp/netmonitor/   # 跨平台共享代码
│       │   ├── model/                          # 数据模型
│       │   │   ├── CapturedPacket.kt           #   捕获数据包
│       │   │   ├── CapturedRequest.kt          #   请求模型
│       │   │   ├── CapturedResponse.kt         #   响应模型
│       │   │   ├── HttpMethod.kt               #   HTTP 方法枚举
│       │   │   ├── Rule.kt                     #   拦截规则
│       │   │   ├── PacketFilter.kt             #   过滤条件
│       │   │   ├── TrafficStats.kt             #   流量统计
│       │   │   └── AppError.kt                 #   统一错误模型
│       │   ├── engine/                         # 引擎
│       │   │   ├── Interceptor.kt              #   拦截器接口
│       │   │   ├── PatternMatcher.kt           #   通配符匹配
│       │   │   ├── RuleEngine.kt               #   规则匹配引擎
│       │   │   └── MockEngine.kt               #   Mock + 录制回放
│       │   ├── repository/
│       │   │   └── CaptureRepository.kt        #   数据仓库接口
│       │   ├── protocol/                       # ★ 端间通信协议
│       │   │   ├── ControlMessage.kt           #   消息定义
│       │   │   └── ProtocolCodec.kt            #   编解码器
│       │
│       ├── androidMain/kotlin/com/kmp/netmonitor/android/
│       │   ├── db/                             # Android 数据持久化
│       │   │   ├── AndroidCaptureRepository.kt #   仓库实现 (双缓冲)
│       │   │   └── PacketCache.kt              #   LRU 内存缓存
│       │   └── server/                         # ★ 远程控制服务端
│       │       ├── ControlServer.kt            #   TCP 服务器 (:9527)
│       │       ├── WebServer.kt                #   HTTP/WS 服务器 (:8081)
│       │       └── WebStaticAssets.kt          #   嵌入的 Web 前端
│       │
│       ├── desktopMain/kotlin/com/kmp/netmonitor/remote/
│       │   └── ControlClient.kt               # ★ TCP 客户端 (桌面端)
│       │
│       └── commonTest/kotlin/com/kmp/netmonitor/  # 测试
│           ├── engine/                        # 引擎测试
│           │   ├── PatternMatcherTest.kt
│           │   ├── RuleEngineTest.kt
│           │   └── MockEngineTest.kt
│           ├── protocol/
│           │   └── ProtocolCodecTest.kt       # 协议编解码测试
│           └── TestData.kt                    # 测试数据工厂
│
├── androidApp/                                 ★ Android 应用壳
│   └── src/main/kotlin/com/kmp/netmonitor/
│       ├── MainActivity.kt                     # 入口 Activity
│       ├── NetMonitorApp.kt                    # Application + DI + 远程服务启动
│       ├── VpnInterceptorHolder.kt             # 拦截器代理持有者
│       │
│       ├── proxy/                             ★ 本地 HTTP 代理
│       │   ├── LocalHttpProxy.kt               #   代理服务器
│       │   ├── ProxyConnection.kt              #   HTTP 连接处理
│       │   ├── HttpParser.kt                   #   HTTP 协议解析
│       │   ├── ParsedHttpRequest.kt            #   请求数据结构
│       │   ├── ParsedHttpResponse.kt           #   响应数据结构
│       │   ├── TcpRelay.kt                     #   TUN → TCP 中继
│       │   ├── TcpRelayConnection.kt           #   中继连接管理
│       │   └── AppForegroundTracker.kt         #   前台应用追踪
│       │
│       ├── service/                            # VPN 服务
│       │   ├── NetMonitorVpnService.kt         #   VPN + 代理联动
│       │   └── VpnNotificationHelper.kt        #   前台通知管理
│       │
│       ├── cert/                               # 证书管理 (MITM)
│       │   ├── CertificateManager.kt           #   CA 证书生成
│       │   └── MitmProxyHandler.kt             #   HTTPS 中间人
│       │
│       ├── permission/                         # 权限管理
│       │   ├── PermissionManager.kt            #   权限申请
│       │   └── PermissionGuideScreen.kt        #   引导页面
│       │
│       └── ui/                                ★ Compose UI
│           ├── NetMonitorNavigation.kt         #   导航路由
│           ├── dashboard/                      #   首页仪表盘
│           ├── monitor/                        #   监控列表 + 详情
│           ├── rules/                          #   规则管理
│           ├── stats/                          #   统计
│           ├── settings/                       #   设置
│           ├── components/                     #   通用组件
│           └── theme/                          #   Material 3 主题
│
├── desktopApp/                                ★ 桌面端控制台 (新)
│   └── src/main/kotlin/com/kmp/netmonitor/desktop/
│       ├── Main.kt                             #   应用入口
│       ├── RemoteMonitorApp.kt                 #   主 UI + 底部导航
│       ├── model/ConnectionState.kt            #   连接状态
│       ├── viewmodel/DashboardViewModel.kt     #   ViewModel
│       └── ui/                                 #   4 个 Tab 页面
│           ├── ConnectionPanel.kt              #   连接面板
│           ├── DashboardScreen.kt              #   总览
│           ├── PacketListScreen.kt             #   数据包列表
│           ├── RuleListScreen.kt               #   规则管理
│           └── StatsScreen.kt                  #   流量统计
│
├── docs/
│   └── superpowers/
│       ├── specs/                              # 设计文档
│       └── plans/                              # 实现计划
│
├── build.gradle.kts                            # 根构建脚本
├── settings.gradle.kts                         # 项目设置 (含 desktopApp)
└── gradle.properties                           # Gradle 配置
```

---

## 功能详解

### 1. 网络捕获 (VpnService)

| 层次 | 技术 | 原理 |
|------|------|------|
| **VPN 虚拟网卡** | `VpnService.Builder` | 系统路由所有流量到 TUN 接口 |
| **系统 HTTP 代理** | `setHttpProxy()` | HTTP 流量自动转发到本地代理 :8080 |
| **TCP 中继** | `TcpRelay` | 非 HTTP 流量通过 TCP 中继解析 |
| **HTTPS** | `MitmProxyHandler` | CONNECT 隧道 → 自签名证书 MITM |

### 2. 本地代理 (LocalHttpProxy)

```
请求流程：
客户端 ──HTTP──► 本地代理 :8080 ──► 规则匹配 ──► 执行动作 ──► 实际服务器
                     │                  │
                     ▼                  ▼
                 记录数据              Mock/Block/Delay/PassThrough
```

### 3. 规则引擎 (6 种动作)

| 动作 | 说明 | UI 颜色 |
|------|------|---------|
| `PassThrough` | 放行请求 | 灰色 |
| `Block` | 拦截，返回 403 | 红色 |
| `Mock` | 自定义状态码 + Body | 紫色 |
| `Delay` | 延迟后转发 | 橙色 |
| `Redirect` | 重定向到其他服务器 | 蓝色 |
| `ModifyRequest` | 修改请求头/体 | 黄色 |

### 4. 远程控制 (Remote Control)

#### 桌面端控制台

- **连接面板**：输入手机 IP + 端口，支持 USB (adb forward) 和 Wi-Fi
- **总览**：拦截启停、实时流量、数据包计数
- **数据包**：LazyColumn 实时显示，方法/域名/路径/状态/大小/标记
- **规则**：添加/删除规则，支持 Mock/阻断/延迟
- **统计**：流量柱状图，上行/下行/请求数对比

#### Web 管理面板

- 内嵌在 Android 端的 HTTP 服务器 (:8081)
- REST API: `/api/status`, `/api/packets`, `/api/rules`
- WebSocket 实时推送: `/ws`
- 深色主题 SPA，响应式设计

---

## 通信协议

```
┌──────────────────────────────────────────┐
│           ControlMessage (Sealed Class)   │
├──────────────────────────────────────────┤
│ Android → 桌面：                          │
│   PacketCaptured     捕获的新数据包        │
│   InterceptorStateChanged  状态变更       │
│   TrafficStatsUpdate  流量统计            │
│   Hello              连接握手             │
│   PacketsResponse    批量数据包响应        │
├──────────────────────────────────────────┤
│ 桌面 → Android：                          │
│   SetInterceptor     启停拦截             │
│   AddRule           添加规则              │
│   UpdateRule        更新规则              │
│   DeleteRule        删除规则              │
│   QueryPackets      查询历史数据          │
│   Disconnect        断开连接              │
├──────────────────────────────────────────┤
│ 通用：                                    │
│   CommonResponse    操作结果响应           │
└──────────────────────────────────────────┘
```

---

## Compose 教学知识点一览

项目中所有核心 Kotlin 文件均包含 `[Compose 教学]` 注释块，完整覆盖以下知识点：

| 知识点 | 示例文件 | 覆盖内容 |
|--------|---------|---------|
| **声明式 UI** | 所有 Screen 文件 | `@Composable`, 组合模式 |
| **状态管理** | ViewModel + Screen | `remember`, `mutableStateOf`, `StateFlow` |
| **导航** | `NetMonitorNavigation.kt` | `NavHost`, `NavController` |
| **列表** | `MonitorScreen.kt`, `PacketListScreen.kt` | `LazyColumn`, `items()` |
| **布局** | 所有 UI 文件 | `Column`, `Row`, `Box`, `Modifier` |
| **Material 3** | `Theme.kt`, 所有 Screen | 暗色主题、Card、Button、NavigationBar |
| **生命周期** | `LaunchedEffect`, `DisposableEffect` | 协程安全调用 |
| **协程** | 所有 ViewModel | `launch`, `withContext(IO)`, `SupervisorJob` |
| **KMP** | `shared/` 全部 | `commonMain/androidMain/desktopMain` |
| **序列化** | `ControlMessage.kt` | `@Serializable`, `kotlinx.serialization` |
| **TCP Socket** | `ControlServer.kt`, `ControlClient.kt` | `ServerSocket`, 粘包处理 |
| **HTTP/WS** | `WebServer.kt` | 原始 HTTP 解析, WebSocket 握手 |
| **设计模式** | 全局 | MVVM + 单向数据流, 仓库模式 |

---

## 环境要求

| 项目 | 版本 | 说明 |
|------|------|------|
| Java | 17+ | Android Studio 自带 JBR |
| Android Studio | Ladybug (2024.2+) | 或更高版本 |
| Gradle | 8.7 | 项目自带 Wrapper |
| Kotlin | 1.9.24 | KMP + Compose |
| Android SDK | API 34 | compileSdk |
| Min SDK | 24 (Android 7.0) | |
| Compose | BOM 2024.05 | Desktop: 1.6.11 |

---

## 开发路线图

### ✅ 已完成

- [x] 项目初始化（KMP + Compose + SQLDelight）
- [x] 共享数据模型定义
- [x] 规则引擎（6 种动作）
- [x] Mock 模拟引擎（录制回放）
- [x] HTTP 解析 + 本地代理 (:8080)
- [x] VPN 服务搭建 + TUN 中继
- [x] 系统 HTTP 代理集成 (API 26+)
- [x] 证书管理器 + MITM 代理
- [x] 前台应用追踪 (UsageStatsManager)
- [x] 完整 Compose UI（6 页面）
- [x] KMP 通信协议 (ControlMessage)
- [x] Android TCP 服务端 (ControlServer :9527)
- [x] Android HTTP + WebSocket 服务端 (WebServer :8081)
- [x] 嵌入式 Web 管理界面
- [x] 桌面端 Compose Desktop 应用
- [x] 端间通信集成（拦截器持有者 + 代理）

### 🚧 待实现

- [ ] TUN 数据包完整转发（IPv6 支持）
- [ ] HTTPS MITM 代理完善
- [ ] WebSocket 支持
- [ ] 实时流量图表（Vico 图表库）
- [ ] 请求导出（HAR/CSV/SQLite）
- [ ] 桌面端打包安装包 (MSI/DMG/DEB)
- [ ] CI/CD (GitHub Actions)

---

## 构建状态

| 命令 | 说明 | 状态 |
|------|------|------|
| `gradlew :androidApp:assembleDebug` | Android APK | ✅ |
| `gradlew :desktopApp:run` | 桌面应用 | ✅ (需 JVM) |
| `gradlew :shared:build` | 共享模块 | ✅ |
| `gradlew :shared:allTests` | 共享模块测试 | ✅ |

---

## 技术说明

### 为什么不使用 Root 方案？

| 方案 | 优缺点 |
|------|--------|
| **VPN 服务**（本项目） | ✅ 无需 Root，系统级 API，捕获所有应用流量 |
| **代理模式** | ✅ 实现简单，❌ 需要每个应用单独配置 |
| **Root + iptables** | ✅ 最强控制力，❌ 需要 Root 权限 |
| **Xposed 框架** | ✅ 可以 Hook 任意方法，❌ 兼容性问题多 |

### 关于 HTTPS

> HTTPS 流量是加密的，VPN 只能看到 TCP 连接信息（目标 IP、端口、时序）。  
> 要解密 HTTPS 内容，需要实现 **MITM（中间人）代理**：
> 1. 设备安装自签名 CA 证书
> 2. 代理拦截 CONNECT 请求
> 3. 建立两条 SSL 连接：客户端←→代理←→服务器
> 4. 代理解密后转发明文

---

## 许可证

本项目仅供学习交流使用，请勿用于非法用途。

---

**Built with [AtomCode](https://atomgit.com) · [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) · [Jetpack Compose](https://developer.android.com/jetpack/compose)**
