package com.kmp.netmonitor.android.server

/**
 * [Compose 教学] Web 管理界面静态资源
 *
 * 知识点：
 * - 嵌入式资源：将 HTML/CSS/JS 存放在内存中，无需外部文件
 * - 单页应用（SPA）：所有 UI 逻辑在单个 HTML 中，通过 WebSocket 与服务器通信
 * - 响应式设计：适配手机和桌面浏览器
 *
 * 通过 http://<手机IP>:8080/ 访问
 */
object WebStaticAssets {

    fun getAsset(path: String): String? {
        return when (path) {
            "index.html", "" -> INDEX_HTML
            "app.js" -> APP_JS
            "style.css" -> STYLE_CSS
            else -> null
        }
    }

    private val INDEX_HTML = """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>NetMonitor 远程管理</title>
    <link rel="stylesheet" href="/style.css">
</head>
<body>
    <header>
        <h1>🔍 NetMonitor 远程控制台</h1>
        <div id="connectionStatus" class="status-badge disconnected">未连接</div>
    </header>

    <nav>
        <button class="nav-btn active" data-tab="dashboard" onclick="switchTab('dashboard')">📊 总览</button>
        <button class="nav-btn" data-tab="packets" onclick="switchTab('packets')">📦 数据包</button>
        <button class="nav-btn" data-tab="rules" onclick="switchTab('rules')">📋 规则</button>
        <button class="nav-btn" data-tab="stats" onclick="switchTab('stats')">📈 统计</button>
    </nav>

    <main>
        <!-- 总览 -->
        <section id="dashboard-tab" class="tab-content active">
            <div class="stats-grid">
                <div class="stat-card">
                    <span class="stat-label">拦截状态</span>
                    <span id="interceptorState" class="stat-value">-</span>
                </div>
                <div class="stat-card">
                    <span class="stat-label">数据包总数</span>
                    <span id="packetCount" class="stat-value">0</span>
                </div>
                <div class="stat-card">
                    <span class="stat-label">上行流量</span>
                    <span id="uploadBytes" class="stat-value">0 B</span>
                </div>
                <div class="stat-card">
                    <span class="stat-label">下行流量</span>
                    <span id="downloadBytes" class="stat-value">0 B</span>
                </div>
            </div>
            <div class="actions">
                <button id="interceptorToggle" class="btn btn-primary" onclick="toggleInterceptor()">启动拦截</button>
            </div>
            <div class="packet-list" id="recentPackets">
                <h3>最近数据包</h3>
                <p class="hint">等待数据...</p>
            </div>
        </section>

        <!-- 数据包列表 -->
        <section id="packets-tab" class="tab-content">
            <div class="filter-bar">
                <input type="text" id="hostFilter" placeholder="域名过滤" oninput="loadPackets()">
                <select id="limitSelect" onchange="loadPackets()">
                    <option value="20">20条</option>
                    <option value="50" selected>50条</option>
                    <option value="100">100条</option>
                </select>
                <button class="btn btn-sm" onclick="loadPackets()">刷新</button>
            </div>
            <div id="packetsTable" class="packet-table">
                <div class="table-header">
                    <span>时间</span><span>方法</span><span>域名</span><span>路径</span><span>状态</span><span>大小</span>
                </div>
                <div id="packetsBody" class="table-body">
                    <p class="hint">暂无数据</p>
                </div>
            </div>
        </section>

        <!-- 规则管理 -->
        <section id="rules-tab" class="tab-content">
            <div class="actions">
                <button class="btn btn-primary" onclick="showAddRule()">+ 添加规则</button>
                <button class="btn btn-sm" onclick="loadRules()">刷新</button>
            </div>
            <div id="ruleList" class="rule-list">
                <p class="hint">暂无规则</p>
            </div>
        </section>

        <!-- 统计 -->
        <section id="stats-tab" class="tab-content">
            <div class="stats-grid">
                <div class="stat-card">
                    <span class="stat-label">实时上行</span>
                    <span id="liveUpload" class="stat-value">0 B/s</span>
                </div>
                <div class="stat-card">
                    <span class="stat-label">实时下行</span>
                    <span id="liveDownload" class="stat-value">0 B/s</span>
                </div>
                <div class="stat-card">
                    <span class="stat-label">总请求数</span>
                    <span id="liveCount" class="stat-value">0</span>
                </div>
            </div>
        </section>
    </main>

    <!-- 添加规则弹窗 -->
    <div id="ruleModal" class="modal" style="display:none">
        <div class="modal-content">
            <span class="close" onclick="closeModal()">&times;</span>
            <h3>添加规则</h3>
            <div class="form-group">
                <label>规则名称</label>
                <input type="text" id="ruleName" placeholder="拦截百度请求">
            </div>
            <div class="form-group">
                <label>域名模式（支持通配符 *.baidu.com）</label>
                <input type="text" id="ruleHost" placeholder="*.baidu.com">
            </div>
            <div class="form-group">
                <label>路径模式</label>
                <input type="text" id="rulePath" placeholder="/api/*">
            </div>
            <div class="form-group">
                <label>动作</label>
                <select id="ruleAction">
                    <option value="mock">Mock 响应</option>
                    <option value="block">阻断</option>
                    <option value="delay">延迟</option>
                    <option value="passthrough">放行</option>
                </select>
            </div>
            <div id="mockConfig" class="form-group">
                <label>Mock 状态码</label>
                <input type="number" id="mockStatusCode" value="200">
                <label>Mock Body</label>
                <textarea id="mockBody" placeholder='{"message":"mocked"}'></textarea>
            </div>
            <button class="btn btn-primary" onclick="addRule()">保存</button>
        </div>
    </div>

    <script src="/app.js"></script>
</body>
</html>
""".trimIndent()

    private val APP_JS = """
// WebSocket 连接
let ws = null;
let interceptorRunning = false;

// 初始化 WebSocket 连接
function connectWebSocket() {
    const protocol = location.protocol === 'https:' ? 'wss:' : 'ws:';
    ws = new WebSocket(protocol + '//' + location.host + '/ws');

    ws.onopen = function() {
        document.getElementById('connectionStatus').textContent = '已连接';
        document.getElementById('connectionStatus').className = 'status-badge connected';
    };

    ws.onclose = function() {
        document.getElementById('connectionStatus').textContent = '已断开';
        document.getElementById('connectionStatus').className = 'status-badge disconnected';
        // 3秒后重连
        setTimeout(connectWebSocket, 3000);
    };

    ws.onmessage = function(event) {
        const msg = JSON.parse(event.data);
        if (msg.type === 'packet') {
            addPacketToRecent(msg.data);
        } else if (msg.type === 'stats') {
            updateStats(msg);
        } else if (msg.type === 'state') {
            interceptorRunning = msg.state === 'RUNNING';
            const btn = document.getElementById('interceptorToggle');
            btn.textContent = interceptorRunning ? '停止拦截' : '启动拦截';
            btn.className = interceptorRunning ? 'btn btn-danger' : 'btn btn-primary';
        }
    };
}

// 标签切换
function switchTab(tab) {
    document.querySelectorAll('.tab-content').forEach(el => el.classList.remove('active'));
    document.querySelectorAll('.nav-btn').forEach(el => el.classList.remove('active'));
    document.getElementById(tab + '-tab').classList.add('active');
    document.querySelector('[data-tab="' + tab + '"]').classList.add('active');

    if (tab === 'packets') loadPackets();
    if (tab === 'rules') loadRules();
}

// API 调用
async function api(method, path, body) {
    try {
        const resp = await fetch(path, {
            method: method,
            headers: {'Content-Type': 'application/json'},
            body: body ? JSON.stringify(body) : undefined
        });
        return await resp.json();
    } catch (e) {
        console.error('API error:', e);
        return null;
    }
}

// === 拦截器控制 ===

async function toggleInterceptor() {
    const btn = document.getElementById('interceptorToggle');
    if (interceptorRunning) {
        await api('POST', '/api/interceptor/stop');
        interceptorRunning = false;
        btn.textContent = '启动拦截';
        btn.className = 'btn btn-primary';
    } else {
        await api('POST', '/api/interceptor/start');
        interceptorRunning = true;
        btn.textContent = '停止拦截';
        btn.className = 'btn btn-danger';
    }
}

// === 数据包 ===

let recentPackets = [];

function addPacketToRecent(packet) {
    recentPackets.unshift(packet);
    if (recentPackets.length > 50) recentPackets.pop();
    renderRecentPackets();
    // 如果 packet 标签激活，也更新表格
    if (document.getElementById('packets-tab').classList.contains('active')) {
        addPacketToTable(packet);
    }
}

function renderRecentPackets() {
    const container = document.getElementById('recentPackets');
    if (recentPackets.length === 0) {
        container.innerHTML = '<h3>最近数据包</h3><p class="hint">等待数据...</p>';
        return;
    }
    let html = '<h3>最近数据包 (' + recentPackets.length + ')</h3>';
    recentPackets.slice(0, 10).forEach(p => {
        const status = p.response ? p.response.statusCode : '...';
        const size = p.response ? formatBytes(p.response.bodySize || 0) : '-';
        const label = p.isMocked ? '👉 Mock' : (p.isModified ? '✏️ 修改' : '');
        html += '<div class="packet-row">' +
            '<span class="method-' + p.request.method.toLowerCase() + '">' + p.request.method + '</span>' +
            '<span>' + p.request.host + '</span>' +
            '<span class="path">' + truncate(p.request.path, 30) + '</span>' +
            '<span class="status-' + (status >= 400 ? 'error' : 'ok') + '">' + status + '</span>' +
            '<span>' + size + '</span>' +
            (label ? '<span class="badge">' + label + '</span>' : '') +
            '</div>';
    });
    container.innerHTML = html;
}

async function loadPackets() {
    const host = document.getElementById('hostFilter').value;
    const limit = document.getElementById('limitSelect').value;
    let url = '/api/packets?limit=' + limit;
    if (host) url += '&host=' + encodeURIComponent(host);
    const data = await api('GET', url);
    if (data) {
        renderPacketsTable(data);
    }
}

function renderPacketsTable(packets) {
    const body = document.getElementById('packetsBody');
    if (!packets || packets.length === 0) {
        body.innerHTML = '<p class="hint">暂无数据</p>';
        return;
    }
    let html = '';
    packets.forEach(p => {
        const time = new Date(p.timestamp).toLocaleTimeString();
        const status = p.response ? p.response.statusCode : '...';
        const size = p.response ? formatBytes(p.response.bodySize || 0) : '-';
        html += '<div class="table-row">' +
            '<span title="' + new Date(p.timestamp).toLocaleString() + '">' + time + '</span>' +
            '<span class="method-' + p.request.method.toLowerCase() + '">' + p.request.method + '</span>' +
            '<span title="' + p.request.host + '">' + truncate(p.request.host, 25) + '</span>' +
            '<span title="' + p.request.path + '">' + truncate(p.request.path, 20) + '</span>' +
            '<span class="status-' + (status >= 400 ? 'error' : 'ok') + '">' + status + '</span>' +
            '<span>' + size + '</span>' +
            '</div>';
    });
    body.innerHTML = html;
}

function addPacketToTable(packet) {
    const body = document.getElementById('packetsBody');
    const firstRow = body.querySelector('.table-row');
    const time = new Date(packet.timestamp).toLocaleTimeString();
    const status = packet.response ? packet.response.statusCode : '...';
    const size = packet.response ? formatBytes(packet.response.bodySize || 0) : '-';
    const row = document.createElement('div');
    row.className = 'table-row';
    row.innerHTML = '<span>' + time + '</span>' +
        '<span class="method-' + packet.request.method.toLowerCase() + '">' + packet.request.method + '</span>' +
        '<span>' + truncate(packet.request.host, 25) + '</span>' +
        '<span>' + truncate(packet.request.path, 20) + '</span>' +
        '<span class="status-' + (status >= 400 ? 'error' : 'ok') + '">' + status + '</span>' +
        '<span>' + size + '</span>';
    if (firstRow) {
        body.insertBefore(row, firstRow);
    } else {
        body.appendChild(row);
    }
    // 限制显示行数
    while (body.children.length > 100) {
        body.removeChild(body.lastChild);
    }
}

// === 规则管理 ===

async function loadRules() {
    const rules = await api('GET', '/api/rules');
    const container = document.getElementById('ruleList');
    if (!rules || rules.length === 0) {
        container.innerHTML = '<p class="hint">暂无规则</p>';
        return;
    }
    let html = '';
    rules.forEach(r => {
        const actionLabel = r.action.type || Object.keys(r.action)[0] || 'unknown';
        const hostPatterns = r.condition.hostPatterns.join(', ') || '*';
        html += '<div class="rule-card">' +
            '<div class="rule-header">' +
            '<strong>' + r.name + '</strong>' +
            '<span class="badge badge-' + actionLabel.toLowerCase() + '">' + actionLabel + '</span>' +
            (r.enabled ? '<span class="badge badge-ok">启用</span>' : '<span class="badge">禁用</span>') +
            '<button class="btn btn-sm btn-danger" onclick="deleteRule(' + r.id + ')">删除</button>' +
            '</div>' +
            '<div class="rule-detail">目标: ' + hostPatterns + '</div>' +
            '</div>';
    });
    container.innerHTML = html;
}

async function deleteRule(id) {
    if (!confirm('确定删除此规则？')) return;
    await api('DELETE', '/api/rules/' + id);
    loadRules();
}

function showAddRule() {
    document.getElementById('ruleModal').style.display = 'block';
}

function closeModal() {
    document.getElementById('ruleModal').style.display = 'none';
}

async function addRule() {
    const action = document.getElementById('ruleAction').value;
    let ruleAction = {};
    if (action === 'mock') {
        ruleAction = {Mock: {response: {statusCode: parseInt(document.getElementById('mockStatusCode').value), headers: {}, bodyAsBase64: btoa(document.getElementById('mockBody').value || '')}}};
    } else if (action === 'block') {
        ruleAction = {Block: {}};
    } else if (action === 'delay') {
        ruleAction = {Delay: {delayMs: 1000}};
    } else {
        ruleAction = {PassThrough: {}};
    }

    const rule = {
        id: 0,
        name: document.getElementById('ruleName').value || 'Web Rule',
        enabled: true,
        priority: 0,
        condition: {
            hostPatterns: [document.getElementById('ruleHost').value || '*'],
            pathPatterns: [document.getElementById('rulePath').value || '*'],
            methodFilters: [],
            schemeFilters: []
        },
        action: ruleAction,
        createdAt: Date.now(),
        updatedAt: Date.now()
    };

    await api('POST', '/api/rules', rule);
    closeModal();
    loadRules();
}

// === 状态更新 ===

function updateStats(stats) {
    document.getElementById('liveUpload').textContent = formatBytes(stats.upload || 0) + '/s';
    document.getElementById('liveDownload').textContent = formatBytes(stats.download || 0) + '/s';
    document.getElementById('liveCount').textContent = stats.count || 0;
}

// === 定时刷新状态 ===

async function refreshStatus() {
    const status = await api('GET', '/api/status');
    if (status) {
        document.getElementById('interceptorState').textContent = status.interceptorState;
        document.getElementById('packetCount').textContent = status.packetCount;
        document.getElementById('uploadBytes').textContent = formatBytes(status.uploadBytes || 0);
        document.getElementById('downloadBytes').textContent = formatBytes(status.downloadBytes || 0);
        interceptorRunning = status.interceptorState === 'RUNNING';
        const btn = document.getElementById('interceptorToggle');
        btn.textContent = interceptorRunning ? '停止拦截' : '启动拦截';
        btn.className = interceptorRunning ? 'btn btn-danger' : 'btn btn-primary';
    }
}

// === 工具函数 ===

function formatBytes(bytes) {
    if (!bytes || bytes === 0) return '0 B';
    const units = ['B', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(1024));
    return (bytes / Math.pow(1024, i)).toFixed(i > 0 ? 1 : 0) + ' ' + units[i];
}

function truncate(str, max) {
    if (!str) return '';
    return str.length > max ? str.substring(0, max) + '...' : str;
}

// 点击弹窗外部关闭
window.onclick = function(event) {
    const modal = document.getElementById('ruleModal');
    if (event.target === modal) closeModal();
};

// 页面加载后初始化
window.onload = function() {
    connectWebSocket();
    refreshStatus();
    // 每 3 秒刷新状态
    setInterval(refreshStatus, 3000);
};
""".trimIndent()

    private val STYLE_CSS = """
* {
    margin: 0;
    padding: 0;
    box-sizing: border-box;
}

body {
    font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif;
    background: #0f172a;
    color: #e2e8f0;
    min-height: 100vh;
}

header {
    background: linear-gradient(135deg, #1e293b, #334155);
    padding: 16px 24px;
    display: flex;
    justify-content: space-between;
    align-items: center;
    border-bottom: 1px solid #475569;
}

header h1 {
    font-size: 20px;
    font-weight: 600;
}

.status-badge {
    padding: 4px 12px;
    border-radius: 12px;
    font-size: 13px;
    font-weight: 500;
}

.status-badge.connected { background: #166534; color: #bbf7d0; }
.status-badge.disconnected { background: #7f1d1d; color: #fecaca; }
.status-badge.connecting { background: #854d0e; color: #fef08a; }

nav {
    display: flex;
    gap: 4px;
    padding: 12px 24px;
    background: #1e293b;
    border-bottom: 1px solid #334155;
}

.nav-btn {
    padding: 8px 20px;
    border: none;
    background: transparent;
    color: #94a3b8;
    border-radius: 8px;
    cursor: pointer;
    font-size: 14px;
    font-weight: 500;
}

.nav-btn:hover { background: #334155; color: #e2e8f0; }
.nav-btn.active { background: #3b82f6; color: white; }

main {
    padding: 24px;
    max-width: 1200px;
    margin: 0 auto;
}

.tab-content { display: none; }
.tab-content.active { display: block; }

.stats-grid {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
    gap: 16px;
    margin-bottom: 24px;
}

.stat-card {
    background: #1e293b;
    border-radius: 12px;
    padding: 20px;
    border: 1px solid #334155;
}

.stat-label {
    display: block;
    font-size: 13px;
    color: #94a3b8;
    margin-bottom: 8px;
}

.stat-value {
    display: block;
    font-size: 24px;
    font-weight: 700;
    color: #3b82f6;
}

.actions {
    margin-bottom: 16px;
    display: flex;
    gap: 8px;
    align-items: center;
}

.btn {
    padding: 10px 24px;
    border: none;
    border-radius: 8px;
    font-size: 14px;
    font-weight: 500;
    cursor: pointer;
}

.btn-primary { background: #3b82f6; color: white; }
.btn-primary:hover { background: #2563eb; }
.btn-danger { background: #dc2626; color: white; }
.btn-danger:hover { background: #b91c1c; }
.btn-sm { padding: 6px 14px; font-size: 13px; }

.hint {
    color: #64748b;
    padding: 40px;
    text-align: center;
}

.packet-list, .rule-list, .packet-table {
    background: #1e293b;
    border-radius: 12px;
    padding: 16px;
    border: 1px solid #334155;
}

.packet-list h3 {
    margin-bottom: 12px;
    font-size: 16px;
    color: #94a3b8;
}

.packet-row, .table-row {
    display: grid;
    grid-template-columns: 60px 1fr 1fr 60px 80px auto;
    gap: 8px;
    padding: 8px 0;
    border-bottom: 1px solid #1e293b;
    align-items: center;
    font-size: 13px;
}

.table-header {
    display: grid;
    grid-template-columns: 60px 1fr 1fr 60px 80px auto;
    gap: 8px;
    padding: 8px 0;
    font-weight: 600;
    color: #94a3b8;
    font-size: 12px;
    border-bottom: 1px solid #334155;
}

.method-get { color: #22c55e; }
.method-post { color: #3b82f6; }
.method-put { color: #f59e0b; }
.method-delete { color: #ef4444; }

.status-ok { color: #22c55e; }
.status-error { color: #ef4444; }

.path { color: #94a3b8; }

.badge {
    padding: 2px 8px;
    border-radius: 6px;
    font-size: 11px;
    background: #334155;
    color: #94a3b8;
}

.badge-ok { background: #166534; color: #bbf7d0; }
.badge-mock { background: #6b21a8; color: #e9d5ff; }
.badge-block { background: #7f1d1d; color: #fecaca; }
.badge-delay { background: #854d0e; color: #fef08a; }

/* 规则卡片 */
.rule-card {
    padding: 12px;
    border: 1px solid #334155;
    border-radius: 8px;
    margin-bottom: 8px;
}

.rule-header {
    display: flex;
    gap: 8px;
    align-items: center;
    margin-bottom: 4px;
}

.rule-header strong { flex: 1; }

.rule-detail {
    font-size: 12px;
    color: #64748b;
}

/* 过滤栏 */
.filter-bar {
    display: flex;
    gap: 8px;
    margin-bottom: 12px;
    align-items: center;
}

.filter-bar input, .filter-bar select {
    padding: 8px 12px;
    background: #0f172a;
    border: 1px solid #334155;
    border-radius: 6px;
    color: #e2e8f0;
    font-size: 13px;
}

.filter-bar input { flex: 1; }

/* 弹窗 */
.modal {
    position: fixed;
    top: 0;
    left: 0;
    width: 100%;
    height: 100%;
    background: rgba(0,0,0,0.6);
    z-index: 100;
}

.modal-content {
    background: #1e293b;
    margin: 10% auto;
    padding: 24px;
    max-width: 480px;
    border-radius: 12px;
    border: 1px solid #334155;
}

.close {
    float: right;
    font-size: 24px;
    cursor: pointer;
    color: #64748b;
}

.close:hover { color: #e2e8f0; }

.form-group {
    margin-bottom: 16px;
}

.form-group label {
    display: block;
    font-size: 13px;
    color: #94a3b8;
    margin-bottom: 4px;
}

.form-group input, .form-group select, .form-group textarea {
    width: 100%;
    padding: 8px 12px;
    background: #0f172a;
    border: 1px solid #334155;
    border-radius: 6px;
    color: #e2e8f0;
    font-size: 14px;
}

.form-group textarea {
    min-height: 80px;
    font-family: monospace;
}
""".trimIndent()
}
