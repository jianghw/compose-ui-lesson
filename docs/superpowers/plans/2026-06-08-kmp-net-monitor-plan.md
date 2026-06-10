# KMP 网络监控管理工具 — MVP 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 构建 Android 端 VPN 网络拦截 MVP，能拦截 HTTP 请求、应用规则、模拟返回，并以 Compose 教学注释呈现。

**Architecture:** KMP 分层架构 — shared 模块的 commonMain 放纯逻辑（模型、规则引擎、仓库接口），androidMain 放平台实现（VPN、代理、数据库），androidApp 放 Compose UI + Android 组件。

**Tech Stack:** Kotlin 1.9.24, KMP, Jetpack Compose (BOM 2024.05.00), SQLDelight 2.0.2, kotlinx.serialization, kotlinx.coroutines, Android VpnService, Material 3, Compose Navigation, Vico Charts

---

## File Map

### shared/src/commonMain/kotlin/com/kmp/netmonitor/

| File | Responsibility |
|------|---------------|
| `model/HttpMethod.kt` | HTTP 方法枚举 |
| `model/CapturedRequest.kt` | 请求数据模型 |
| `model/CapturedResponse.kt` | 响应数据模型 + CertInfo |
| `model/CapturedPacket.kt` | 一次完整请求-响应记录 |
| `model/Rule.kt` | 规则模型：Rule, RuleCondition, RuleAction, MockResponse |
| `model/TrafficStats.kt` | 流量统计模型 |
| `model/PacketFilter.kt` | 查询过滤条件 |
| `model/AppError.kt` | 统一错误模型 |
| `engine/Interceptor.kt` | 拦截引擎接口 + InterceptorState + MatchResult |
| `engine/PatternMatcher.kt` | 域名/路径通配符匹配 |
| `engine/RuleEngine.kt` | 规则匹配引擎 |
| `engine/MockEngine.kt` | 模拟返回 + 录制回放引擎 |
| `repository/CaptureRepository.kt` | 数据仓库接口 |
| `protocol/ControlMessage.kt` | 端间通信消息定义 |
| `protocol/ProtocolCodec.kt` | 消息序列化/反序列化 |

### shared/src/commonTest/kotlin/com/kmp/netmonitor/

| File | Responsibility |
|------|---------------|
| `TestData.kt` | 测试数据工厂 |
| `engine/PatternMatcherTest.kt` | 模式匹配测试 |
| `engine/RuleEngineTest.kt` | 规则引擎测试 |
| `engine/MockEngineTest.kt` | 模拟引擎测试 |
| `protocol/ProtocolCodecTest.kt` | 协议编解码测试 |

### shared/src/androidMain/kotlin/com/kmp/netmonitor/

| File | Responsibility |
|------|---------------|
| `vpn/VpnInterceptor.kt` | VPN 拦截器（Interceptor 接口实现） |
| `vpn/LocalHttpProxy.kt` | 本地 HTTP 代理服务器 |
| `vpn/PacketParser.kt` | IP/TCP/UDP 包解析 |
| `vpn/TcpHandler.kt` | TCP 连接处理 + HTTP 解析 |
| `cert/CertManager.kt` | 自签 CA 证书生成/安装管理 |
| `identify/AppIdentifier.kt` | uid → 包名映射 |
| `db/PacketCache.kt` | 内存环形缓冲区缓存 |
| `db/AndroidCaptureRepository.kt` | 仓库实现（双层存储） |

### androidApp/src/main/kotlin/com/kmp/netmonitor/

| File | Responsibility |
|------|---------------|
| `NetMonitorApp.kt` | Application + 依赖注入设置 |
| `MainActivity.kt` | 主 Activity |
| `service/NetMonitorVpnService.kt` | Android VpnService 实现 |
| `service/VpnNotificationHelper.kt` | 前台通知管理 |
| `ui/theme/Theme.kt` | Material 3 主题 + Dynamic Color |
| `ui/theme/Color.kt` | 颜色定义 |
| `ui/theme/Type.kt` | 字体定义 |
| `ui/NetMonitorNavigation.kt` | 导航图定义 |
| `ui/dashboard/DashboardScreen.kt` | 首页总览 |
| `ui/dashboard/DashboardViewModel.kt` | 首页状态管理 |
| `ui/monitor/MonitorScreen.kt` | 流量监控列表 |
| `ui/monitor/MonitorViewModel.kt` | 监控状态管理 |
| `ui/monitor/PacketDetailScreen.kt` | 请求详情页 |
| `ui/rules/RuleListScreen.kt` | 规则列表 |
| `ui/rules/RuleListViewModel.kt` | 规则列表状态管理 |
| `ui/rules/RuleEditScreen.kt` | 规则编辑页 |
| `ui/rules/RuleEditViewModel.kt` | 规则编辑状态管理 |
| `ui/stats/StatsScreen.kt` | 流量统计 |
| `ui/stats/StatsViewModel.kt` | 统计状态管理 |
| `ui/settings/SettingsScreen.kt` | 设置页 |
| `ui/components/ErrorHandler.kt` | 统一错误展示组件 |
| `ui/components/StatusBar.kt` | 拦截状态指示条 |
| `permission/PermissionManager.kt` | 权限检查 + 引导 |
| `permission/PermissionGuideScreen.kt` | 权限引导页 |

### Build files

| File | Responsibility |
|------|---------------|
| `build.gradle.kts` | 根构建配置 |
| `settings.gradle.kts` | 模块注册 |
| `gradle.properties` | Gradle 属性 |
| `gradle/wrapper/gradle-wrapper.properties` | Gradle 版本 |
| `shared/build.gradle.kts` | shared 模块构建 |
| `androidApp/build.gradle.kts` | Android 应用构建 |

---

## Task 1: 项目骨架 + Gradle 配置

**Files:** build.gradle.kts, settings.gradle.kts, gradle.properties, gradle/wrapper/gradle-wrapper.properties, shared/build.gradle.kts, androidApp/build.gradle.kts, AndroidManifest.xml, NetMonitorApp.kt, MainActivity.kt, strings.xml, themes.xml

- [ ] **Step 1: 创建根 build.gradle.kts**

```kotlin
plugins {
    kotlin("multiplatform") version "1.9.24" apply false
    kotlin("android") version "1.9.24" apply false
    id("com.android.application") version "8.4.1" apply false
    id("com.android.library") version "8.4.1" apply false
    id("app.cash.sqldelight") version "2.0.2" apply false
    kotlin("plugin.serialization") version "1.9.24" apply false
}
```

- [ ] **Step 2: 创建 settings.gradle.kts**

```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "compose-ui-lesson"
include(":shared")
include(":androidApp")
```

- [ ] **Step 3: 创建 gradle.properties**

```properties
org.gradle.jvmargs=-Xmx2048M -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
```

- [ ] **Step 4: 创建 gradle-wrapper.properties**

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

- [ ] **Step 5: 创建 shared/build.gradle.kts**

```kotlin
plugins {
    kotlin("multiplatform")
    id("com.android.library")
    id("app.cash.sqldelight")
    kotlin("plugin.serialization")
}

kotlin {
    androidTarget {
        compilations.all {
            kotlinOptions { jvmTarget = "17" }
        }
    }
    jvm("desktop")
    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
        }
        androidMain.dependencies {
            implementation("androidx.core:core-ktx:1.13.1")
        }
    }
}

android {
    namespace = "com.kmp.netmonitor.shared"
    compileSdk = 34
    defaultConfig { minSdk = 24 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

sqldelight {
    databases {
        create("AppDatabase") {
            packageName.set("com.kmp.netmonitor.db")
        }
    }
}
```

- [ ] **Step 6: 创建 androidApp/build.gradle.kts**

```kotlin
plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("plugin.serialization")
}

android {
    namespace = "com.kmp.netmonitor"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.kmp.netmonitor"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(project(":shared"))
    val composeBom = platform("androidx.compose:compose-bom:2024.05.00")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("app.cash.sqldelight:android-driver:2.0.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("com.patrykandpatrick.vico:compose-m3:2.0.0-alpha.28")
}
```

- [ ] **Step 7: 创建 AndroidManifest.xml**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <application
        android:name=".NetMonitorApp"
        android:allowBackup="true"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.NetMonitor">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:theme="@style/Theme.NetMonitor">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <service
            android:name=".service.NetMonitorVpnService"
            android:exported="false"
            android:foregroundServiceType="specialUse"
            android:permission="android.permission.BIND_VPN_SERVICE">
            <intent-filter>
                <action android:name="android.net.VpnService" />
            </intent-filter>
        </service>
    </application>
</manifest>
```

- [ ] **Step 8: 创建 NetMonitorApp.kt 和 MainActivity.kt**

NetMonitorApp.kt — Application 子类，空壳，后续填充依赖注入。
MainActivity.kt — ComponentActivity + setContent + NetMonitorTheme + Scaffold + Greeting 占位。

- [ ] **Step 9: 创建资源文件 strings.xml + themes.xml**

- [ ] **Step 10: 生成 Gradle Wrapper 并验证编译**

Run: `gradlew.bat tasks --console=plain 2>&1 | findstr "BUILD"`

- [ ] **Step 11: Commit**

```
feat: project skeleton with KMP + Compose + SQLDelight build config
```

---

## Task 2: 共享数据模型

**Files:** 8 个 model 文件在 shared/src/commonMain/kotlin/com/kmp/netmonitor/model/

- [ ] **Step 1:** 创建 HttpMethod.kt — 枚举 + fromString 解析
- [ ] **Step 2:** 创建 CapturedRequest.kt — @Serializable data class，body 用 bodyAsBase64: String?
- [ ] **Step 3:** 创建 CapturedResponse.kt + CertInfo.kt — 同上
- [ ] **Step 4:** 创建 CapturedPacket.kt — 包含 request + response?，isMocked/isModified 标记
- [ ] **Step 5:** 创建 Rule.kt — RuleAction sealed class（Mock/ModifyRequest/Redirect/Delay/Block/PassThrough），RuleCondition，MockResponse，Rule
- [ ] **Step 6:** 创建 TrafficStats.kt + HostStats
- [ ] **Step 7:** 创建 PacketFilter.kt — 查询过滤条件，所有字段有默认值
- [ ] **Step 8:** 创建 AppError.kt — sealed class 错误模型
- [ ] **Step 9:** 编译验证 `gradlew.bat :shared:compileKotlinAndroid`
- [ ] **Step 10:** Commit

关键点：所有 body 字段用 `bodyAsBase64: String?` 而非 `ByteArray?`，确保跨平台序列化安全。RuleAction 全部用 @Serializable 标注。

---

## Task 3: 拦截引擎接口 + PatternMatcher + 测试

**Files:** Interceptor.kt, PatternMatcher.kt, TestData.kt, PatternMatcherTest.kt

- [ ] **Step 1:** 创建 Interceptor.kt — interface Interceptor + InterceptorState enum + MatchResult data class
- [ ] **Step 2:** 写 PatternMatcherTest（失败测试）— 覆盖域名通配符 *.xxx / xxx.* / 精确匹配 / * / 空，路径通配符 /api/*/detail / /api/** / 精确 / * / 空
- [ ] **Step 3:** 运行测试确认失败
- [ ] **Step 4:** 实现 PatternMatcher — matchesHost() 和 matchesPath()，使用字符串操作和正则转换
- [ ] **Step 5:** 运行测试确认通过
- [ ] **Step 6:** 创建 TestData.kt — sampleRequest / sampleResponse / samplePacket / sampleRule 工厂方法
- [ ] **Step 7:** Commit

---

## Task 4: RuleEngine + 测试

**Files:** RuleEngine.kt, RuleEngineTest.kt

- [ ] **Step 1:** 写 RuleEngineTest — 12 个测试用例覆盖：无规则 PassThrough、域名通配符、路径模式、多条件 AND、部分匹配放行、优先级排序、禁用规则跳过、Mock/Redirect/Delay/ModifyRequest 动作、方法过滤
- [ ] **Step 2:** 运行测试确认失败
- [ ] **Step 3:** 实现 RuleEngine — MutableStateFlow<List<Rule>>，setRules/addRule/removeRule/updateRule，match() 方法按优先级遍历 + PatternMatcher 匹配，维度间 AND + 维度内 OR 语义
- [ ] **Step 4:** 运行测试确认通过
- [ ] **Step 5:** Commit

---

## Task 5: MockEngine + 仓库接口 + 通信协议 + 测试

**Files:** MockEngine.kt, CaptureRepository.kt, ControlMessage.kt, ProtocolCodec.kt, MockEngineTest.kt, ProtocolCodecTest.kt

- [ ] **Step 1:** 创建 MockEngine.kt — buildMockResponse()、录制会话管理（startRecording/recordPacket/stopRecording）、replay() 返回 Flow、RecordedSession/RecordingSession 数据类
- [ ] **Step 2:** 创建 CaptureRepository.kt — 接口定义，recentPackets StateFlow + suspend CRUD 方法
- [ ] **Step 3:** 创建 ControlMessage.kt — sealed class 定义端间通信消息（Android→桌面推送 + 桌面→Android 控制 + 通用 Response）
- [ ] **Step 4:** 创建 ProtocolCodec.kt — encode（4字节长度头+JSON）、decode、readLengthHeader
- [ ] **Step 5:** 写 MockEngineTest — buildMockResponse / recordAndReplay / replayEmitsResponses
- [ ] **Step 6:** 写 ProtocolCodecTest — encodeDecode PacketCaptured / SetInterceptor / readLengthHeader
- [ ] **Step 7:** 运行所有 commonTest 确认通过
- [ ] **Step 8:** Commit

---

## Task 6: Android 数据库 + 仓库实现

**Files:** AppDatabase.sq, PacketCache.kt, AndroidCaptureRepository.kt

- [ ] **Step 1:** 创建 AppDatabase.sq — captured_packets 表（含索引）、rules 表、recordings 表 + SQLDelight 查询方法
- [ ] **Step 2:** 创建 PacketCache.kt — ArrayDeque 环形缓冲区 + MutableStateFlow 暴露
- [ ] **Step 3:** 创建 AndroidCaptureRepository.kt — 实现 CaptureRepository，双层存储（cache + SQLDelight），JSON 序列化 condition/action/headers，行→模型映射方法
- [ ] **Step 4:** 验证 SQLDelight 代码生成 `gradlew.bat :shared:generateCommonMainAppDatabaseInterface`
- [ ] **Step 5:** Commit

注意：SQLDelight 的 insert/select 方法名需要与 .sq 文件中的命名一致。AndroidCaptureRepository 中映射行数据时使用 SQLDelight 生成的类型。

---

## Task 7: VPN 核心 + 本地代理

**Files:** NetMonitorVpnService.kt, VpnNotificationHelper.kt, VpnInterceptor.kt, LocalHttpProxy.kt, PacketParser.kt, TcpHandler.kt, AppIdentifier.kt, CertManager.kt

- [ ] **Step 1:** 创建 AppIdentifier.kt — uid → 包名/应用名映射，使用 PackageManager
- [ ] **Step 2:** 创建 CertManager.kt — 自签 CA 证书生成（KeyPairGenerator + X509Certificate），安装引导（KeyChain.createInstallIntent），证书信任检查
- [ ] **Step 3:** 创建 PacketParser.kt — 解析 IP 头（版本/IHL/总长度/协议/源地址/目的地址），TCP 头（源端口/目的端口/序列号/标志位），UDP 头
- [ ] **Step 4:** 创建 TcpHandler.kt — TCP 连接状态机，HTTP 请求行+头部+body 解析，响应构造
- [ ] **Step 5:** 创建 LocalHttpProxy.kt — ServerSocket 监听，接受连接，解析 HTTP 请求，调用 RuleEngine.match()，根据 MatchResult 执行动作（Block 断开/Mock 返回自定义响应/Redirect 转发/ModifyRequest 修改后转发/Delay 延迟/PassThrough 直接转发）
- [ ] **Step 6:** 创建 VpnInterceptor.kt — 实现 Interceptor 接口，VpnService.Builder 配置（addAddress/addRoute/addDnsServer/addDisallowedApplication），protect() 保护代理 socket，读取 Vpn 输入流→PacketParser→路由到 LocalHttpProxy
- [ ] **Step 7:** 创建 NetMonitorVpnService.kt — 继承 VpnService，管理 VpnInterceptor 生命周期，前台 Service + Notification
- [ ] **Step 8:** 创建 VpnNotificationHelper.kt — 前台通知渠道 + 通知构建 + 实时更新请求数/流量
- [ ] **Step 9:** 验证编译
- [ ] **Step 10:** Commit

VPN 拦截流程：App → 系统 TCP → VPN TUN 接口 → VpnService 读取 IP 包 → PacketParser 解析 → TCP 重组 → HTTP 解析 → RuleEngine 匹配 → 执行动作 → 写回 VPN 接口。HTTPS 流量走 CONNECT 隧道模式（不解密，只记录域名和流量）。

---

## Task 8: Compose UI 主题 + 导航 + 权限

**Files:** Theme.kt, Color.kt, Type.kt, NetMonitorNavigation.kt, PermissionManager.kt, PermissionGuideScreen.kt, StatusBar.kt, ErrorHandler.kt

- [ ] **Step 1:** 创建 Color.kt — 定义主色/次色/背景色等颜色常量
- [ ] **Step 2:** 创建 Type.kt — 定义字体排版（Typography）
- [ ] **Step 3:** 创建 Theme.kt — NetMonitorTheme Composable，lightColorScheme/darkColorScheme + dynamicColor，包含大量中文教学注释
- [ ] **Step 4:** 创建 NetMonitorNavigation.kt — NavHost + 路由定义（dashboard/monitor/packetDetail/rules/ruleEdit/stats/settings），BottomNavigationBar
- [ ] **Step 5:** 创建 PermissionManager.kt — VPN 授权检查（VpnService.prepare）、通知权限（ActivityCompat.requestPermissions）、证书安装引导
- [ ] **Step 6:** 创建 PermissionGuideScreen.kt — 权限引导页面 UI，步骤说明 + 按钮
- [ ] **Step 7:** 创建 StatusBar.kt — 拦截状态指示条（运行中/已停止/错误），collectAsState 订阅 InterceptorState
- [ ] **Step 8:** 创建 ErrorHandler.kt — 统一错误展示，when 穷举 AppError，Snackbar 可恢复 + 全屏不可恢复
- [ ] **Step 9:** 更新 MainActivity.kt — 使用 NetMonitorNavigation 替代 Greeting 占位
- [ ] **Step 10:** 验证编译
- [ ] **Step 11:** Commit

---

## Task 9: 核心页面 UI + ViewModel

**Files:** DashboardScreen/ViewModel, MonitorScreen/ViewModel, PacketDetailScreen, RuleListScreen/ViewModel, RuleEditScreen/ViewModel, StatsScreen/ViewModel, SettingsScreen

- [ ] **Step 1:** 创建 DashboardViewModel.kt — 汇总数据（总请求数/活跃应用数/拦截数），订阅 Interceptor.state + repository.recentPackets
- [ ] **Step 2:** 创建 DashboardScreen.kt — 总览卡片（请求数/拦截数/流量）+ 快捷操作按钮（启动/停止拦截）+ 最近请求列表
- [ ] **Step 3:** 创建 MonitorViewModel.kt — 分页查询 CapturedPacket，搜索过滤（host/app/method），排序
- [ ] **Step 4:** 创建 MonitorScreen.kt — LazyColumn 列表，每项显示 method+host+path+statusCode+latency，下拉刷新 + 搜索栏，点击导航到详情
- [ ] **Step 5:** 创建 PacketDetailScreen.kt — 请求详情（method/URL/headers/body）、响应详情（statusCode/headers/body）、标记（mocked/modified）
- [ ] **Step 6:** 创建 RuleListViewModel.kt — 规则列表 + 启用/禁用切换 + 删除
- [ ] **Step 7:** 创建 RuleListScreen.kt — 规则列表 LazyColumn，每项显示名称+条件摘要+动作+开关，FAB 添加规则
- [ ] **Step 8:** 创建 RuleEditViewModel.kt — 规则编辑（新建/修改），条件配置，动作配置
- [ ] **Step 9:** 创建 RuleEditScreen.kt — 表单 UI：规则名称、条件配置（域名/路径/方法/应用）、动作选择（Mock/Block/Redirect/Delay/ModifyRequest）、Mock body 编辑
- [ ] **Step 10:** 创建 StatsViewModel.kt — 流量统计数据，按应用/域名聚合
- [ ] **Step 11:** 创建 StatsScreen.kt — Vico 图表展示流量统计，按应用/按域名切换
- [ ] **Step 12:** 创建 SettingsScreen.kt — 证书管理、数据清理、关于
- [ ] **Step 13:** 验证编译
- [ ] **Step 14:** Commit

每个 Screen/ViewModel 都包含大量中文 [Compose 教学] 注释，解释 Compose 用法：
- @Composable 函数的意义
- Modifier 链式调用
- StateFlow.collectAsState()
- LazyColumn/LazyListState
- remember/derivedStateOf
- LaunchedEffect/side-effect
- Navigation navigate/navigateUp
- ViewModel + viewModel() 注入

---

## Task 10: 集成 + 端到端验证

**Files:** 更新 NetMonitorApp.kt、NetMonitorNavigation.kt

- [ ] **Step 1:** 更新 NetMonitorApp.kt — 初始化 AndroidCaptureRepository（AndroidSqliteDriver）、RuleEngine、MockEngine，提供全局访问
- [ ] **Step 2:** 端到端流程验证 — 首页启动拦截 → 授权 VPN → 请求列表实时更新 → 点击查看详情 → 创建规则 → 规则生效（请求被拦截/模拟）
- [ ] **Step 3:** 确认所有教学注释完整，无 TODO/TBD
- [ ] **Step 4:** 运行 `gradlew.bat assembleDebug` 确认完整构建成功
- [ ] **Step 5:** 运行所有 commonTest `gradlew.bat :shared:allTests`
- [ ] **Step 6:** Final Commit

```
feat: complete MVP - VPN interception, rule engine, Compose UI with teaching annotations
```

---

## Dependency Graph

```
Task 1 (骨架)
  └── Task 2 (数据模型)
        └── Task 3 (Interceptor接口 + PatternMatcher)
              └── Task 4 (RuleEngine)
                    └── Task 5 (MockEngine + 仓库接口 + 协议)
                          ├── Task 6 (数据库 + 仓库实现)
                          │     └── Task 7 (VPN核心 + 代理) ← 依赖仓库
                          │           └── Task 8 (UI主题 + 导航 + 权限)
                          │                 └── Task 9 (核心页面 UI + ViewModel)
                          │                       └── Task 10 (集成 + 验证)
                          └── Task 8 (UI主题) ← 仓库接口供 ViewModel 使用
```

Task 6-8 可部分并行：Task 6 (数据库) 和 Task 8 (UI主题/导航) 无直接依赖，可同时进行。Task 7 (VPN) 依赖 Task 6。Task 9 依赖 Task 7 + Task 8。

---

## Risk Mitigation

| 风险 | 缓解措施 |
|------|---------|
| Gradle 版本/插件兼容问题 | 使用经过验证的版本组合：Kotlin 1.9.24 + AGP 8.4.1 + Compose BOM 2024.05 |
| SQLDelight 代码生成失败 | .sq 文件语法严格，先验证单个表再添加查询 |
| VPN 拦截在模拟器上不工作 | 先用 LocalHttpProxy 独立测试，VPN 层后续集成 |
| HTTPS 解密复杂度高 | MVP 只做隧道模式，不解密 HTTPS 内容，只记录 SNI |
| Vico 图表库 API 变更 | 使用固定版本，必要时降级到 MPAndroidChart |
