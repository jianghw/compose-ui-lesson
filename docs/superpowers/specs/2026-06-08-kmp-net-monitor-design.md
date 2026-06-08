# KMP 网络监控管理工具 — 设计文档

> 项目：compose-ui-lesson  
> 日期：2026-06-08  
> 状态：已审核

## 概述

构建一个 KMP（Kotlin Multiplatform）跨端网络监控管理工具，Android 端基于 VPN 方案拦截/控制其他应用的网络请求，桌面端（JVM）作为远程控制台。应用同时作为 Jetpack Compose 教学项目，代码内大量中文注释解释 Compose 用法。

### 核心定位

用真实有功能的网络管理工具来教 Compose（C 方案：做中学）。

### 关键决策

| 维度 | 决定 |
|------|------|
| 项目类型 | KMP（Android + 桌面 JVM） |
| 教学方式 | 代码内中文注释为主 |
| 核心功能 | VPN 方案网络拦截，12 项全功能 |
| 桌面端 | 完整远程控制台（规则管理 + 流量查看），MVP 后做 |
| 连接方式 | 局域网 Wi-Fi + USB/ADB，MVP 后做 |
| 数据存储 | 内存 + 数据库双层 |
| 目标用户 | 普通用户，手机无 root，接受 VPN 授权弹窗 |
| MVP 范围 | Android 单端：VPN 拦截 + 请求查看 + 规则过滤 |

### 功能清单（12 项全功能）

| # | 功能 | 说明 | MVP |
|---|------|------|-----|
| 1 | 实时流量监控 | 显示所有应用的实时网络请求列表 | ✅ |
| 2 | 请求详情查看 | 查看请求/响应的 headers、body、状态码 | ✅ |
| 3 | 请求拦截 & 模拟返回 | 拦截指定请求，返回自定义的响应数据 | ✅（HTTP） |
| 4 | 请求转发/重定向 | 将请求重定向到另一个服务器 | ✅ |
| 5 | 请求修改 | 修改发出的请求 headers/body | ✅（HTTP） |
| 6 | 域名/URL 过滤规则 | 按域名、URL 模式设置拦截/放行规则 | ✅ |
| 7 | 应用级过滤 | 按应用（包名）过滤，只监控/拦截特定应用 | ✅ |
| 8 | 流量统计 | 按应用统计流量使用量（上行/下行） | ✅ |
| 9 | 网络延迟模拟 | 给指定请求添加延迟，模拟慢网络 | ✅ |
| 10 | 录制 & 回放 | 录制请求历史，后续可回放模拟 | 后续 |
| 11 | 导出/分享 | 导出请求记录（HAR 格式等） | 后续 |
| 12 | SSL/TLS 信息查看 | 查看证书信息、TLS 版本等 | 后续 |

---

## 1. 项目结构

```
compose-ui-lesson/
├── shared/                          # KMP 共享模块
│   ├── build.gradle.kts
│   └── src/
│       ├── commonMain/kotlin/       # 核心共享代码
│       │   └── com.kmp.netmonitor/
│       │       ├── model/           # 数据模型
│       │       │   ├── CapturedPacket.kt
│       │       │   ├── CapturedRequest.kt
│       │       │   ├── CapturedResponse.kt
│       │       │   ├── HttpRequest.kt
│       │       │   ├── HttpResponse.kt
│       │       │   ├── Rule.kt      # 拦截规则
│       │       │   └── TrafficStats.kt
│       │       ├── engine/          # 拦截引擎接口
│       │       │   ├── Interceptor.kt
│       │       │   ├── RuleEngine.kt
│       │       │   └── MockEngine.kt
│       │       ├── repository/      # 数据存储层
│       │       │   └── CaptureRepository.kt
│       │       └── protocol/        # 端间通信协议
│       │           └── ControlProtocol.kt
│       ├── commonTest/kotlin/       # 共享测试
│       ├── androidMain/kotlin/      # Android 平台实现
│       │   └── com.kmp.netmonitor/
│       │       ├── vpn/             # VPN 拦截实现
│       │       ├── proxy/           # 本地代理服务器
│       │       ├── cert/            # 证书管理
│       │       ├── db/              # 数据库实现
│       │       └── identify/        # 应用包名识别
│       └── desktopMain/kotlin/      # 桌面端实现（MVP 后）
│           └── com.kmp.netmonitor/
│               └── remote/          # 远程控制客户端
├── androidApp/                      # Android 应用模块
│   ├── build.gradle.kts
│   └── src/main/
│       ├── kotlin/com.kmp.netmonitor/
│       │   ├── ui/                  # Compose UI
│       │   │   ├── dashboard/       # 首页/总览
│       │   │   ├── monitor/         # 流量监控
│       │   │   ├── rules/           # 规则管理
│       │   │   ├── stats/           # 流量统计
│       │   │   ├── recorder/        # 录制回放
│       │   │   ├── settings/        # 设置
│       │   │   ├── theme/           # 主题配置
│       │   │   └── components/      # 共享 UI 组件
│       │   ├── service/             # VpnService 等
│       │   ├── MainActivity.kt
│       │   └── NetMonitorApp.kt     # Application + Navigation
│       └── AndroidManifest.xml
├── desktopApp/                      # 桌面应用模块（MVP 后）
│   └── build.gradle.kts
├── build.gradle.kts                 # 根构建配置
├── settings.gradle.kts
└── gradle.properties
```

**关键设计决策：**

- `shared/` 是核心 KMP 模块，`commonMain` 放纯逻辑（模型、规则引擎、仓库接口），不含平台依赖
- `androidMain` 实现 VPN + 代理的具体逻辑，`desktopMain` 后续填充
- `androidApp/` 是 Android 应用壳，引用 `shared` 模块，放 Compose UI + Android 组件（Activity/Service）
- 规则引擎在 `commonMain`，两端共享规则定义和匹配逻辑

---

## 2. 核心数据模型

### 流量捕获模型

```kotlin
// commonMain - 一次完整的网络交互记录
data class CapturedPacket(
    val id: Long,                     // 唯一标识
    val appId: String,                // 来源应用包名
    val appName: String,              // 应用名称（Android 端填充）
    val timestamp: Long,              // 捕获时间戳
    val request: CapturedRequest,     // 请求信息
    val response: CapturedResponse?,  // 响应（可能为空，如拦截后模拟）
    val isMocked: Boolean,            // 是否为模拟返回
    val isModified: Boolean,          // 请求是否被修改
    val latencyMs: Long?,             // 响应延迟
)

data class CapturedRequest(
    val method: HttpMethod,           // GET/POST/PUT/DELETE...
    val scheme: String,               // http / https
    val host: String,                 // 域名
    val port: Int,                    // 端口
    val path: String,                 // 路径
    val fullPath: String,             // 完整 URL
    val headers: Map<String, String>, // 请求头
    val contentType: String?,         // Content-Type
    val body: ByteArray?,             // 请求体
    val bodySize: Long,               // 请求体大小
)

data class CapturedResponse(
    val statusCode: Int,              // 状态码
    val statusMessage: String,        // 状态描述
    val headers: Map<String, String>, // 响应头
    val contentType: String?,         // Content-Type
    val body: ByteArray?,             // 响应体
    val bodySize: Long,               // 响应体大小
    val tlsVersion: String?,          // TLS 版本
    val certificateInfo: CertInfo?,   // 证书信息
)

data class CertInfo(
    val issuer: String,               // 颁发者
    val subject: String,              // 主体
    val validFrom: Long,              // 生效时间
    val validTo: Long,                // 过期时间
    val serialNumber: String,         // 序列号
)

enum class HttpMethod { GET, POST, PUT, DELETE, PATCH, HEAD, OPTIONS, TRACE, CONNECT }
```

### 规则模型

```kotlin
// commonMain - 拦截规则
data class Rule(
    val id: Long,
    val name: String,                 // 规则名称
    val enabled: Boolean,             // 是否启用
    val priority: Int,                // 优先级，数字越大越先匹配
    val condition: RuleCondition,     // 匹配条件
    val action: RuleAction,           // 执行动作
    val createdAt: Long,
    val updatedAt: Long,
)

data class RuleCondition(
    val appFilters: List<String>,     // 包名过滤，空=全部应用
    val hostPatterns: List<String>,   // 域名匹配模式（支持通配符 *.example.com）
    val pathPatterns: List<String>,   // 路径匹配模式
    val methodFilters: List<HttpMethod>, // HTTP 方法过滤，空=全部
    val schemeFilters: List<String>,  // http/https 过滤
)

sealed class RuleAction {
    data class Mock(val response: MockResponse) : RuleAction()           // 模拟返回
    data class ModifyRequest(                                            // 修改请求
        val addHeaders: Map<String, String>,
        val removeHeaders: List<String>,
        val replaceBody: ByteArray?,
    ) : RuleAction()
    data class Redirect(val targetHost: String, val targetPort: Int) : RuleAction()  // 重定向
    data class Delay(val delayMs: Long) : RuleAction()                  // 延迟模拟
    data object Block : RuleAction()                                     // 阻断请求
    data object PassThrough : RuleAction()                               // 放行（仅记录）
}

data class MockResponse(
    val statusCode: Int,
    val headers: Map<String, String>,
    val body: ByteArray?,
    val delayMs: Long,               // 模拟延迟
)
```

### 流量统计模型

```kotlin
// commonMain - 流量统计
data class TrafficStats(
    val appId: String,
    val appName: String,
    val totalRequests: Long,
    val totalUploadBytes: Long,
    val totalDownloadBytes: Long,
    val statsByHost: Map<String, HostStats>,
    val periodStart: Long,
    val periodEnd: Long,
)

data class HostStats(
    val host: String,
    val requestCount: Long,
    val uploadBytes: Long,
    val downloadBytes: Long,
)
```

**关键设计决策：**

- `CapturedPacket` 是核心单元，一次请求-响应对应一条记录
- `Rule` 用 sealed class 表达动作类型，编译期类型安全，扩展新动作只需加子类
- `RuleCondition` 支持多维度过滤，所有过滤条件都是列表（OR 语义），维度之间是 AND 语义
- 模型全部放在 `commonMain`，桌面端和 Android 端共享同一套数据结构
- `ByteArray?` 用于 body，大文件场景后续可考虑文件引用

---

## 3. 拦截引擎与规则引擎

### 拦截引擎接口（commonMain）

```kotlin
// commonMain - 拦截引擎抽象接口
interface Interceptor {
    // 启动拦截，返回流量流
    fun start(): Flow<CapturedPacket>
    
    // 停止拦截
    fun stop()
    
    // 当前状态
    val state: StateFlow<InterceptorState>
}

enum class InterceptorState {
    IDLE, STARTING, RUNNING, STOPPING, ERROR
}

// 规则匹配结果
data class MatchResult(
    val matchedRule: Rule?,
    val action: RuleAction,
    val modifiedRequest: CapturedRequest?,  // 如果请求被修改
)
```

### 规则引擎（commonMain）

```kotlin
// commonMain - 规则匹配引擎，纯逻辑，无平台依赖
class RuleEngine {
    private val rules = MutableStateFlow<List<Rule>>(emptyList())
    
    val allRules: StateFlow<List<Rule>> = rules.asStateFlow()
    
    fun addRule(rule: Rule) { ... }
    fun removeRule(id: Long) { ... }
    fun updateRule(rule: Rule) { ... }
    
    // 核心匹配方法：对请求按优先级遍历规则，返回首个匹配结果
    fun match(request: CapturedRequest): MatchResult
}

// 模式匹配工具（commonMain）
object PatternMatcher {
    // 支持 *.example.com 通配符匹配
    fun matchesHost(pattern: String, host: String): Boolean
    
    // 支持 /api/*/detail 路径通配符
    fun matchesPath(pattern: String, path: String): Boolean
}
```

### 模拟引擎（commonMain）

```kotlin
// commonMain - 模拟返回引擎
class MockEngine {
    // 录制仓库：保存请求-响应对，用于回放
    private val recordings = MutableStateFlow<List<RecordedSession>>(emptyList())
    
    // 根据规则构造模拟响应
    fun buildMockResponse(action: RuleAction.Mock): CapturedResponse
    
    // 录制：保存一组请求-响应对
    fun startRecording(name: String): RecordingSession
    fun stopRecording(session: RecordingSession)
    
    // 回放：按录制数据模拟响应
    fun replay(sessionName: String): Flow<CapturedResponse>
}

data class RecordedSession(
    val name: String,
    val packets: List<CapturedPacket>,
    val createdAt: Long,
)

class RecordingSession(
    val name: String,
    val packets: MutableList<CapturedPacket>,
)
```

### Android VPN 实现（androidMain）

```kotlin
// androidMain - VPN 拦截实现
class VpnInterceptor(
    private val context: Context,
    private val ruleEngine: RuleEngine,
    private val mockEngine: MockEngine,
    private val repository: CaptureRepository,
) : Interceptor {
    
    override fun start(): Flow<CapturedPacket> {
        // 1. 启动 VpnService，创建 TUN 接口
        // 2. 启动本地 TCP/UDP 代理服务器（分 HTTP/HTTPS）
        // 3. 流量从 TUN → 代理服务器 → 规则引擎匹配 → 执行动作
        // 4. HTTPS: SNI 路由确定目标，如需解密则用自签 CA 做 MITM
        // 5. 捕获结果写入 repository + 发送到 Flow
    }
    
    override fun stop() { ... }
    override val state = MutableStateFlow(InterceptorState.IDLE)
}
```

### 数据流

```
其他App发出请求
    ↓
Android VPN TUN 接口捕获
    ↓
本地代理服务器（androidMain）
    ↓ 解析为 CapturedRequest
规则引擎匹配（commonMain）
    ↓ MatchResult
┌───────────────────────────────────┐
│ action 分发：                      │
│  PassThrough → 转发并记录          │
│  Block → 直接丢弃                  │
│  Mock → MockEngine 构造响应返回    │
│  ModifyRequest → 修改后转发        │
│  Redirect → 重定向到目标服务器      │
│  Delay → 添加延迟后执行上述动作     │
└───────────────────────────────────┘
    ↓
构造 CapturedPacket → repository 存储 + Flow 发射
    ↓
UI 层 Compose 订阅 Flow → 实时显示
```

**关键设计决策：**

- 规则引擎、模拟引擎是纯逻辑，放在 `commonMain`，桌面端可直接复用规则管理和匹配
- Android VPN 实现是 `Interceptor` 接口的平台实现，后续桌面端可提供 JVM 代理实现
- 规则匹配按优先级遍历，首个匹配即执行，简化逻辑避免多规则冲突
- HTTPS MITM 是可选行为：默认只记录 SNI/目标不解密，用户主动开启才做解密

---

## 4. 数据存储层

### 仓库接口（commonMain）

```kotlin
// commonMain - 仓库接口，定义存储能力
interface CaptureRepository {
    // 近期数据（内存缓存）
    val recentPackets: StateFlow<List<CapturedPacket>>
    
    // 存储捕获数据
    suspend fun savePacket(packet: CapturedPacket)
    
    // 查询历史数据（数据库）
    suspend fun queryPackets(filter: PacketFilter): List<CapturedPacket>
    
    // 删除数据
    suspend fun deletePackets(before: Long? = null)
    
    // 流量统计
    suspend fun getTrafficStats(periodStart: Long, periodEnd: Long): List<TrafficStats>
    
    // 规则持久化
    suspend fun saveRule(rule: Rule)
    suspend fun deleteRule(id: Long)
    suspend fun getAllRules(): List<Rule>
    
    // 录制会话持久化
    suspend fun saveRecording(session: RecordedSession)
    suspend fun getRecordings(): List<RecordedSession>
    
    // 导出
    suspend fun exportAsHar(packets: List<CapturedPacket>): String
    suspend fun exportAsJson(packets: List<CapturedPacket>): String
}

data class PacketFilter(
    val appId: String? = null,            // 按应用过滤
    val hostContains: String? = null,     // 域名包含
    val pathContains: String? = null,     // 路径包含
    val method: HttpMethod? = null,       // HTTP 方法
    val timeFrom: Long? = null,           // 起始时间
    val timeTo: Long? = null,             // 结束时间
    val isMocked: Boolean? = null,        // 是否模拟
    val statusCode: Int? = null,          // 状态码
    val limit: Int = 100,                 // 分页大小
    val offset: Int = 0,                  // 偏移
)
```

### Android 实现

```kotlin
// androidMain - 双层存储实现
class AndroidCaptureRepository(
    private val database: AppDatabase,       // SQLDelight
    private val memoryCache: PacketCache,    // 内存缓存
) : CaptureRepository {
    
    // 内存缓存：最近 500 条，环形缓冲区
    // 数据库：全部历史，按时间分页查询
    // 写入策略：先写内存（UI 立即可见），异步写数据库
    // 查询策略：近期走内存，历史走数据库
}
```

### 数据库表设计

**captured_packets 表：**

| 列名 | 类型 | 说明 |
|------|------|------|
| id | INTEGER | 主键 |
| app_id | TEXT | 来源包名 |
| app_name | TEXT | 应用名 |
| timestamp | INTEGER | 时间戳 |
| method | TEXT | HTTP 方法 |
| scheme | TEXT | http/https |
| host | TEXT | 域名 |
| port | INTEGER | 端口 |
| path | TEXT | 路径 |
| full_path | TEXT | 完整 URL |
| req_headers | TEXT | 请求头 JSON |
| req_body | BLOB | 请求体 |
| req_body_size | INTEGER | 请求体大小 |
| status_code | INTEGER | 响应状态码 |
| resp_headers | TEXT | 响应头 JSON |
| resp_body | BLOB | 响应体 |
| resp_body_size | INTEGER | 响应体大小 |
| is_mocked | INTEGER | 是否模拟 0/1 |
| is_modified | INTEGER | 是否修改 0/1 |
| latency_ms | INTEGER | 延迟 |
| tls_version | TEXT | TLS 版本 |
| cert_info | TEXT | 证书信息 JSON |

**rules 表：**

| 列名 | 类型 | 说明 |
|------|------|------|
| id | INTEGER | 主键 |
| name | TEXT | 规则名 |
| enabled | INTEGER | 是否启用 0/1 |
| priority | INTEGER | 优先级 |
| condition | TEXT | 条件 JSON |
| action_type | TEXT | 动作类型 |
| action_data | TEXT | 动作数据 JSON |
| created_at | INTEGER | 创建时间 |
| updated_at | INTEGER | 更新时间 |

**recordings 表：**

| 列名 | 类型 | 说明 |
|------|------|------|
| id | INTEGER | 主键 |
| name | TEXT | 会话名 |
| packets_json | TEXT | 录制数据 JSON |
| created_at | INTEGER | 创建时间 |

**traffic_stats 表（按应用+域名聚合）：**

| 列名 | 类型 | 说明 |
|------|------|------|
| id | INTEGER | 主键 |
| app_id | TEXT | 包名 |
| host | TEXT | 域名 |
| date | TEXT | 日期 YYYY-MM-DD |
| request_count | INTEGER | 请求数 |
| upload_bytes | INTEGER | 上行字节 |
| download_bytes | INTEGER | 下行字节 |

### Body 存储策略

- 小 body（< 64KB）：直接存数据库 BLOB
- 大 body（≥ 64KB）：存文件到 `files/bodies/{packetId}_{req|resp}.bin`，数据库存文件路径引用
- 避免数据库膨胀，查询性能不受影响

**关键设计决策：**

- 仓库接口在 `commonMain`，具体实现（SQLDelight/Room）在平台层
- 双层存储：内存缓存保 UI 流畅，数据库保数据持久
- 规则和录制数据用 JSON 序列化 condition/action，灵活且易扩展
- Body 分大小走不同存储路径，平衡查询性能和存储空间

---

## 5. Android VPN 拦截实现细节

### VpnService 架构

```
┌─────────────────────────────────────────────────┐
│                  Android 系统                     │
│  其他App → 网络请求 → 路由到 TUN 接口            │
└──────────────────────┬──────────────────────────┘
                       ↓
┌──────────────────────────────────────────────────┐
│              NetMonitorVpnService                 │
│  ┌────────────┐     ┌──────────────────────┐     │
│  │ TUN Reader │────→│ PacketParser         │     │
│  │ (JNI/NIO)  │     │ IP→TCP/UDP→HTTP      │     │
│  └────────────┘     └──────────┬───────────┘     │
│                                ↓                  │
│                     ┌─────────────────────┐       │
│                     │ HttpProxyServer      │       │
│                     │ (本地 127.0.0.1)     │       │
│                     │                      │       │
│                     │  1. 解析请求          │       │
│                     │  2. RuleEngine.match  │       │
│                     │  3. 执行动作          │       │
│                     │  4. 构造 CapturedPacket│      │
│                     │  5. 写入 Repository   │       │
│                     └──────────┬───────────┘       │
│                                ↓                  │
│  ┌──────────────┐    ┌────────────────────┐       │
│  │ TUN Writer   │←───│ ResponseBuilder    │       │
│  │ (回写响应)    │    │ (构造响应包)        │       │
│  └──────────────┘    └────────────────────┘       │
└──────────────────────────────────────────────────┘
```

### HTTPS 处理策略

```
HTTPS 请求到达代理:
  ↓
提取 SNI（Server Name Indication）确定目标域名
  ↓
用户是否开启 HTTPS 解密？
  ├─ 否 → 仅记录目标域名/端口，作为 TCP 隧道转发（不解密）
  │        可实现：域名过滤、阻断、延迟、流量统计
  │        不可实现：查看/修改请求体、模拟响应体
  │
  └─ 是 → MITM 拦截
           1. 代理向客户端出示自签证书（伪装为目标域名）
           2. 代理与真实服务器建立真实 TLS 连接
           3. 中间解密→规则匹配→可能修改→重新加密
           首次使用需引导用户安装自签 CA 证书
```

### 证书管理

```kotlin
// androidMain - 证书管理
class CertManager(private val context: Context) {
    
    // 生成自签 CA 根证书（仅首次）
    fun ensureRootCA(): KeyPair
    
    // 为指定域名动态生成证书（用 CA 签发）
    fun generateCertForHost(host: String): KeyPair
    
    // 引导用户安装 CA 到系统证书（需要用户手动操作）
    fun installRootCAIntent(): Intent
    
    // 检查 CA 是否已安装
    fun isRootCAInstalled(): Boolean
    
    // Android 7+ 用户证书不被信任的解决方案提示
    fun showTrustGuide(): String
}
```

### 包名识别

```kotlin
// androidMain - 从网络连接识别来源应用
class AppIdentifier(private val context: Context) {
    
    // 方式 1: /proc/net/tcp 解析（Android 5-10 有效）
    // 从连接的 inode 匹配 /proc/<pid>/fd/ 中的 socket
    
    // 方式 2: ConnectivityManager（Android 10+）
    // NetworkStatsManager 按应用查询流量
    
    // 方式 3: VpnService 的保护套接字
    // 通过 uid 确定包名
    
    fun getPackageName(uid: Int): String?
    fun getAppName(packageName: String): String
}
```

### MVP 阶段 VPN 功能边界

| 功能 | MVP | 后续 |
|------|-----|------|
| HTTP 完整拦截/查看/修改 | ✅ | |
| HTTPS SNI 识别 + TCP 隧道 | ✅ | |
| HTTPS MITM 解密 | | ✅ |
| 域名/URL 规则过滤 | ✅ | |
| 应用包名过滤 | ✅ | |
| 模拟返回（HTTP） | ✅ | |
| 模拟返回（HTTPS） | | ✅ |
| 延迟模拟 | ✅ | |
| 阻断请求 | ✅ | |
| 重定向 | ✅ | |
| 请求修改（HTTP） | ✅ | |
| 请求修改（HTTPS） | | ✅ |
| SSL/TLS 证书信息查看 | | ✅ |
| 录制/回放 | | ✅ |
| 导出 HAR | | ✅ |

**关键设计决策：**

- MVP 先跑通 HTTP 全链路 + HTTPS 隧道模式，HTTPS MITM 作为后续重点攻克
- 证书管理独立模块，安装引导在首次使用时弹出
- 包名识别是关键能力，通过 uid → 包名映射，不同 Android 版本策略不同
- VPN Service 用前台 Service 保活，通知栏显示拦截状态

---

## 6. Compose UI 与教学架构

### 导航结构

```
App
├── 首页 / Dashboard          — 拦截状态总览、快捷开关
├── 流量监控 / Monitor        — 实时请求列表
│   ├── 请求列表              — 可过滤、搜索
│   └── 请求详情              — headers/body/状态码
├── 规则管理 / Rules          — 拦截规则 CRUD
│   ├── 规则列表
│   ├── 新建/编辑规则
│   └── 规则模板（常用规则快捷创建）
├── 流量统计 / Stats          — 按应用/域名统计
├── 录制回放 / Recorder       — 录制会话管理
├── 设置 / Settings           — VPN 配置、证书管理、导出
│   ├── 证书安装引导
│   ├── HTTPS 解密开关
│   └── 数据导出
└── 关于 / About              — 项目说明、Compose 学习指引
```

### 技术选型

| 选项 | 选择 | 理由 |
|------|------|------|
| 导航 | Compose Navigation | KMP 兼容 |
| 状态管理 | StateFlow + ViewModel | 单一数据源，与 Flow 天然配合 |
| 列表 | LazyColumn + LazyVerticalGrid | 大数据量性能保障 |
| 图表 | Vico 或 YCharts | 流量统计图表 |
| JSON 树展示 | 自定义 Compose 递归组件 | headers/body 树形查看 |
| 主题 | Material 3 Dynamic Color | Android 12+ 取色，教学价值高 |

### UI 层架构

```kotlin
// 每个 Feature 一个包，内含：
// com.kmp.netmonitor.ui.monitor/
//   MonitorScreen.kt       — Compose UI
//   MonitorViewModel.kt    — 状态管理
//   MonitorNavigation.kt   — 导航定义

// ViewModel 模式
class MonitorViewModel(
    private val repository: CaptureRepository,
    private val ruleEngine: RuleEngine,
) : ViewModel() {
    
    // UI 直接订阅 StateFlow，Composable 自动重组
    val packets: StateFlow<List<CapturedPacket>> = 
        repository.recentPackets
    
    val filterState = mutableStateOf(PacketFilter())
    
    // 搜索/过滤触发查询
    fun updateFilter(filter: PacketFilter) { ... }
}
```

### Compose 教学注释规范

```kotlin
/**
 * [Compose 教学] MonitorScreen - 流量监控主页面
 * 
 * 知识点：
 * - Scaffold：Material 3 布局骨架，提供 TopAppBar + 内容区 + FAB
 * - LazyColumn：懒加载列表，只渲染可见项，适合大数据量
 * - collectAsState：将 StateFlow 转为 Compose State，数据变化自动重组
 * - remember：在重组中保持对象引用，避免重复创建
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitorScreen(
    viewModel: MonitorViewModel = viewModel(),
    onPacketClick: (Long) -> Unit,  // [教学] 点击回调，导航到详情页
) {
    // [教学] collectAsState() 订阅 ViewModel 的 StateFlow
    // 当 repository 有新数据时，UI 自动刷新
    val packets by viewModel.packets.collectAsState()
    val filter by viewModel.filterState
    
    Scaffold(
        topBar = {
            // [教学] TopAppBar 是 Material 3 顶栏组件
            // navigationIcon / title / actions 三个槽位
            TopAppBar(
                title = { Text("流量监控") },
                actions = {
                    // [教学] IconButton + Icon 组合
                    // Material Icons 是内置图标库，有上千个矢量图标
                    IconButton(onClick = { /* 显示过滤 */ }) {
                        Icon(Icons.Default.FilterList, "过滤")
                    }
                }
            )
        }
    ) { paddingValues ->
        // [教学] paddingValues 处理 Scaffold 的内边距
        // 避免内容被 TopAppBar / BottomNav 遮挡
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues)
        ) {
            items(
                items = packets,
                key = { it.id }  // [教学] key 帮助 Compose 识别列表项，优化 Diff
            ) { packet ->
                PacketItem(packet = packet, onClick = { onPacketClick(packet.id) })
            }
        }
    }
}
```

### 主要 Compose 组件教学覆盖

| 页面 | 教学的 Compose 控件/概念 |
|------|--------------------------|
| Dashboard | Scaffold, Card, Switch, AnimatedVisibility, StateFlow |
| Monitor | LazyColumn, collectAsState, SwipeRefresh, SearchBar |
| 请求详情 | TabRow, LazyVerticalGrid (headers), ScrollableTabRow |
| 规则管理 | DropdownMenu, Chip, Slider, AlertDialog |
| 规则编辑 | TextField, OutlinedTextField, RadioGroup, ExposedDropdownMenu |
| 流量统计 | BarChart/LineChart (Vico), LazyVerticalGrid, AnimatedNumber |
| 录制回放 | BottomSheetScaffold, FloatingActionButton, LinearProgressIndicator |
| 设置 | Preference (自定义), Switch, NavigationDrawer |
| 全局 | Material 3 主题, Dynamic Color, 深色模式, Navigation |

**关键设计决策：**

- 每个 Feature 独立包，Screen + ViewModel + Navigation 三文件结构，职责清晰
- 注释风格统一：类级注释概述知识点，行内注释解释具体用法
- UI 层不直接依赖 Android 平台 API，通过 ViewModel 和 Repository 接口访问数据
- MVP 阶段重点覆盖 Dashboard、Monitor、规则管理三个页面，其他页面简化

---

## 7. 端间通信协议（MVP 后实现）

### 通信架构

```
┌─────────────────┐         ┌─────────────────┐
│   Android 端     │◄──────►│   桌面端         │
│  (服务端角色)     │  TCP    │  (客户端角色)    │
│                  │         │                  │
│  ControlServer   │         │  ControlClient   │
│  (端口 9527)     │         │                  │
└─────────────────┘         └─────────────────┘

连接方式：
  Wi-Fi: 桌面端输入手机 IP:9527 直连
  USB:   adb forward tcp:9527 tcp:9527，桌面端连 127.0.0.1:9527
```

### 协议设计

```kotlin
// commonMain - 通信协议，两端共享
sealed class ControlMessage {
    
    // === Android → 桌面：推送数据 ===
    
    // 实时推送捕获的请求
    data class PacketCaptured(val packet: CapturedPacket) : ControlMessage()
    
    // 推送拦截器状态变化
    data class InterceptorStateChanged(val state: InterceptorState) : ControlMessage()
    
    // 推送流量统计
    data class StatsUpdated(val stats: List<TrafficStats>) : ControlMessage()
    
    // === 桌面端 → Android：控制指令 ===
    
    // 启动/停止拦截
    data class SetInterceptor(val running: Boolean) : ControlMessage()
    
    // 规则 CRUD
    data class AddRule(val rule: Rule) : ControlMessage()
    data class UpdateRule(val rule: Rule) : ControlMessage()
    data class DeleteRule(val ruleId: Long) : ControlMessage()
    data class RequestRules(val nameContains: String? = null, val enabledOnly: Boolean = false) : ControlMessage()
    
    // 录制控制
    data class StartRecording(val name: String) : ControlMessage()
    data class StopRecording(val name: String) : ControlMessage()
    data class StartReplay(val name: String) : ControlMessage()
    data class RequestRecordings(val nameContains: String? = null) : ControlMessage()
    
    // 查询历史
    data class QueryPackets(val filter: PacketFilter) : ControlMessage()
    
    // 导出
    data class ExportData(val format: ExportFormat, val filter: PacketFilter) : ControlMessage()
    
    // === 通用响应 ===
    data class Response(
        val requestId: String,     // 对应请求的 ID
        val success: Boolean,
        val data: String? = null,  // JSON 数据
        val error: String? = null,
    ) : ControlMessage()
}

enum class ExportFormat { HAR, JSON, CSV }
```

### 序列化

```kotlin
// commonMain - 消息序列化
// 使用 kotlinx.serialization，两端共享编解码
// 格式：4字节长度头 + JSON payload
// [length: Int32][ControlMessage JSON]

object ProtocolCodec {
    fun encode(message: ControlMessage): ByteArray
    fun decode(bytes: ByteArray): ControlMessage
}
```

### Android 端服务

```kotlin
// androidMain - 通信服务端
class ControlServer(
    private val repository: CaptureRepository,
    private val ruleEngine: RuleEngine,
    private val mockEngine: MockEngine,
    private val interceptor: Interceptor,
) {
    private val connections = MutableStateFlow<List<ClientConnection>>(emptyList())
    
    // 启动 TCP 监听
    fun start(port: Int = 9527)
    
    // 拦截器有新数据时，广播给所有连接的桌面端
    fun broadcastPacket(packet: CapturedPacket)
    
    // 处理桌面端发来的控制指令
    fun handleCommand(message: ControlMessage)
}
```

### 桌面端客户端

```kotlin
// desktopMain - 通信客户端
class ControlClient(
    private val host: String,
    private val port: Int = 9527,
) {
    val connectionState: StateFlow<ConnectionState>
    val receivedPackets: Flow<CapturedPacket>
    val interceptorState: StateFlow<InterceptorState>
    
    fun connect()
    fun disconnect()
    fun sendCommand(message: ControlMessage)
}
```

**关键设计决策：**

- 协议定义在 `commonMain`，两端共享消息类型和序列化，避免协议不一致
- Android 是服务端（数据源），桌面端是客户端（控制台），符合实际使用场景
- 长度头 + JSON 格式，简单可靠，调试时可人工解读
- USB 通过 ADB 端口转发，对上层协议完全透明
- MVP 阶段不实现此模块，但接口和数据结构提前定义好

---

## 8. 错误处理与权限管理

### 权限管理

```kotlin
// androidMain - 权限管理器
class PermissionManager(private val context: Context) {
    
    // Android 必需权限清单
    enum class RequiredPermission {
        VPN,            // VpnService 授权（系统弹窗，非运行时权限）
        NOTIFICATION,   // 前台 Service 通知（Android 13+）
        INSTALL_CERT,   // 安装证书（需用户手动操作）
    }
    
    // 检查权限状态
    fun checkPermission(permission: RequiredPermission): PermissionState
    
    // 请求权限
    fun requestPermission(permission: RequiredPermission): ActivityResultLauncher<*>
    
    // 引导流程：按顺序检查并引导用户授权
    fun getPermissionGuide(): List<PermissionStep>
}

data class PermissionStep(
    val permission: RequiredPermission,
    val title: String,
    val description: String,
    val action: () -> Unit,       // 触发授权的 Action
    val isGranted: Boolean,
)

enum class PermissionState { GRANTED, DENIED, NOT_REQUESTED }
```

### 首次使用引导流

```
App 首次启动
    ↓
Dashboard 显示权限状态卡片
    ↓
用户点击"开始使用"
    ↓
Step 1: VPN 授权 → 系统弹窗确认
    ↓
Step 2: 通知权限 → 运行时请求（Android 13+）
    ↓
Step 3: HTTPS 解密（可选）→ 引导安装 CA 证书
    ↓
全部完成 → 可启动拦截
```

### 错误处理架构

```kotlin
// commonMain - 统一错误模型
sealed class AppError {
    // VPN 相关
    data class VpnNotAuthorized(val message: String) : AppError()
    data class VpnSetupFailed(val reason: String) : AppError()
    data class VpnRevoked(val message: String) : AppError()          // 用户撤销了 VPN
    data class AnotherVpnRunning(val vpnName: String?) : AppError()  // 其他 VPN 占用
    
    // 证书相关
    data class CertNotInstalled(val message: String) : AppError()
    data class CertInstallFailed(val reason: String) : AppError()
    
    // 代理相关
    data class ProxyStartFailed(val port: Int, val reason: String) : AppError()
    data class ConnectionFailed(val host: String, val port: Int) : AppError()
    
    // 规则引擎
    data class InvalidRule(val ruleId: Long, val reason: String) : AppError()
    data class RuleConflict(val rule1: Long, val rule2: Long) : AppError()
    
    // 存储
    data class DatabaseError(val operation: String, val reason: String) : AppError()
    data class StorageFull(val availableBytes: Long) : AppError()
    
    // 通信（桌面端）
    data class ConnectionLost(val reason: String) : AppError()
    data class ProtocolError(val message: String) : AppError()
}

// commonMain - Result 包装
typealias AppResult<T> = Result<T>

// 使用方式
fun capturePacket(packet: CapturedPacket): AppResult<Unit> {
    return runCatching {
        repository.savePacket(packet)
    }
}
```

### UI 错误展示

```kotlin
// UI 层统一处理错误的 Composable
@Composable
fun ErrorHandler(
    error: AppError?,
    onRetry: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    // 根据错误类型展示：
    // - VpnNotAuthorized → 全屏引导页，带"授权 VPN"按钮
    // - AnotherVpnRunning → 对话框提示关闭其他 VPN
    // - CertNotInstalled → 引导卡片，带"安装证书"按钮
    // - 网络错误 → Snackbar + 重试按钮
    // - 数据库错误 → Snackbar
    // - 可恢复错误 → Snackbar with action
    // - 不可恢复错误 → 全屏错误页
}
```

### VPN 生命周期管理

```kotlin
// androidMain - VPN 生命周期保护
class VpnLifecycleManager(
    private val context: Context,
    private val interceptor: VpnInterceptor,
) {
    // 监听 VPN 被系统/用户断开
    fun observeVpnState(): Flow<InterceptorState>
    
    // VPN 断开时自动清理
    fun onVpnDisconnected()
    
    // 网络变化时重建连接（Wi-Fi 切换等）
    fun onNetworkChanged()
    
    // 保活策略：
    // - 前台 Service + 常驻通知
    // - 通知显示实时请求数/流量
    // - 用户点击通知回到 App
}
```

**关键设计决策：**

- 错误模型用 sealed class，编译期穷举，不会遗漏错误分支
- VPN 授权是系统级弹窗而非运行时权限，需要特殊处理流程
- HTTPS 证书安装作为可选项，不阻塞核心功能使用
- VPN 断开/网络切换等边界场景纳入生命周期管理
- UI 错误展示分级：可恢复的用 Snackbar，不可恢复的用全屏引导

---

## 9. 测试策略

### 分层测试

```
┌─────────────────────────────────────────────────┐
│                  测试金字塔                       │
│                                                  │
│              ┌─────────┐                         │
│              │  UI 测试  │  少量，关键流程          │
│             ┌┴─────────┴┐                        │
│             │ 集成测试    │  中等，ViewModel+Repo   │
│            ┌┴───────────┴┐                       │
│            │  单元测试     │  大量，纯逻辑          │
│           ┌┴─────────────┴┐                      │
│           │ commonMain 测试 │  最多，跨平台共享     │
│           └───────────────┘                      │
└─────────────────────────────────────────────────┘
```

### commonMain 单元测试（最多）

```kotlin
// commonTest - 规则引擎测试
class RuleEngineTest {
    @Test fun matchHostWildcard()           // 域名通配符
    @Test fun matchPathPattern()            // 路径模式
    @Test fun matchMultipleConditions()     // 多条件 AND 语义
    @Test fun noMatchReturnsPassThrough()   // 无匹配返回 PassThrough
    @Test fun higherPriorityFirst()         // 优先级：高优先级先匹配
    @Test fun disabledRuleSkipped()         // 禁用的规则不参与匹配
    @Test fun mockAction()                  // Mock 动作
    @Test fun modifyRequestAction()         // 修改请求动作
    @Test fun redirectAction()              // 重定向动作
    @Test fun delayAction()                 // 延迟动作
    @Test fun blockAction()                 // 阻断动作
}

// commonTest - 模式匹配测试
class PatternMatcherTest {
    @Test fun wildcardPrefix()     // *.example.com
    @Test fun wildcardSuffix()     // api.*
    @Test fun exactMatch()
    @Test fun pathWithParams()     // /api/*/detail?*
    @Test fun noMatch()
}

// commonTest - 模拟引擎测试
class MockEngineTest {
    @Test fun buildMockResponse()
    @Test fun recordAndReplay()
    @Test fun replayWithDelay()
}

// commonTest - 协议编解码测试
class ProtocolCodecTest {
    @Test fun encodeDecode()
    @Test fun largePayload()
    @Test fun malformedInput()
}
```

### androidMain 集成测试（中等）

```kotlin
// androidInstrumentedTest - VPN 拦截集成测试
class VpnInterceptorTest {
    @Test fun startStopVpn()
    @Test fun captureHttpRequest()
    @Test fun httpsTunnelMode()
    @Test fun ruleBlocksRequest()
    @Test fun mockResponseReturned()
}

// androidInstrumentedTest - 数据库集成测试
class RepositoryIntegrationTest {
    @Test fun saveAndQueryPackets()
    @Test fun filterByApp()
    @Test fun filterByHost()
    @Test fun trafficStatsAggregation()
    @Test fun exportAsHar()
}
```

### UI 测试（少量，关键流程）

```kotlin
// androidInstrumentedTest - 关键 UI 流程
class MainActivityTest {
    @Test fun showsPermissionGuideOnFirstLaunch()
    @Test fun showsCapturedPacketsAfterIntercept()
    @Test fun createRuleAndVerifyApplied()
}
```

### 测试基础设施

```kotlin
// commonTest - 测试数据工厂
object TestData {
    fun sampleRequest(
        method: HttpMethod = HttpMethod.GET,
        host: String = "api.example.com",
        path: String = "/v1/users",
    ) = CapturedRequest(...)
    
    fun sampleRule(
        hostPattern: String = "*.example.com",
        action: RuleAction = RuleAction.Block,
    ) = Rule(...)
    
    fun samplePacket(
        request: CapturedRequest = sampleRequest(),
    ) = CapturedPacket(...)
}
```

**关键设计决策：**

- commonMain 的纯逻辑（规则引擎、模式匹配、协议编解码）测试最多，可跨平台运行
- VPN 拦截测试用 instrumented test，需要真实 Android 环境
- UI 测试只覆盖关键流程，不过度追求覆盖率
- 测试数据工厂集中管理，避免测试代码重复
- MVP 阶段重点确保规则引擎和模式匹配的正确性

---

## 技术栈汇总

| 类别 | 技术 |
|------|------|
| 语言 | Kotlin |
| 跨端框架 | Kotlin Multiplatform |
| UI 框架 | Jetpack Compose / Compose Multiplatform |
| 导航 | Compose Navigation |
| 状态管理 | StateFlow + ViewModel |
| 网络拦截 | Android VpnService + 本地代理 |
| 数据库 | SQLDelight（KMP 兼容） |
| 序列化 | kotlinx.serialization |
| 协程 | kotlinx.coroutines |
| 图表 | Vico |
| 依赖注入 | 手动注入（MVP 简洁），后续可迁移 Hilt |
| 构建 | Gradle Kotlin DSL |
| 最低 Android 版本 | API 24 (Android 7.0) |
| 目标 Android 版本 | API 34 (Android 14) |
