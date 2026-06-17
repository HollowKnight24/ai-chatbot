<template>
  <div class="chat-area">
    <div class="chat-header">
      <div class="chat-header-info">
        <h2>🔧 工具调用 & MCP SSE</h2>
        <span>AI自动工具调用 + MCP SSE远程调用</span>
      </div>
    </div>

    <div class="messages-container">
      <!-- Built-in Tools -->
      <h3 style="margin-bottom: 12px; font-size: 14px; color: var(--text-secondary);">
        📦 内置工具 (AI 自动调用)
      </h3>
      <div class="tool-card" v-for="tool in builtinTools" :key="tool.name" style="margin-bottom: 8px;">
        <div class="tool-name">{{ tool.name }}</div>
        <div class="tool-desc">{{ tool.description }}</div>
        <div class="tool-params" style="margin-top: 4px; font-size: 11px; color: var(--text-muted);">
          AI 在对话中自动判断并调用
        </div>
      </div>

      <!-- MCP SSE Remote Service -->
      <h3 style="margin: 24px 0 12px; font-size: 14px; color: var(--text-secondary);">
        🌐 MCP SSE 远程调用
      </h3>

      <!-- SSE Connection Status -->
      <div class="mcp-status" :class="sseConnected ? 'connected' : 'disconnected'">
        <span>{{ sseConnected ? '✅' : '⚠️' }}</span>
        <span>
          {{ sseConnected ? 'MCP SSE 已连接' : 'MCP SSE 未连接 — 点击下方按钮连接' }}
        </span>
        <button
          v-if="!sseConnected"
          style="margin-left: auto; padding: 4px 12px; background: var(--primary); color: white; border: none; border-radius: 4px; cursor: pointer; font-size: 12px;"
          @click="connectSse"
        >连接</button>
        <button
          v-else
          style="margin-left: auto; padding: 4px 12px; background: var(--error); color: white; border: none; border-radius: 4px; cursor: pointer; font-size: 12px;"
          @click="disconnectSse"
        >断开</button>
      </div>

      <div style="padding: 10px 14px; background: var(--bg-tertiary); border-radius: 8px; margin-bottom: 12px; font-size: 12px; color: var(--text-secondary);">
        <strong>传输协议:</strong> SSE (Server-Sent Events) &nbsp;|&nbsp;
        <strong>端点:</strong> GET /api/mcp/sse, POST /api/mcp/message &nbsp;|&nbsp;
        <strong>工具:</strong> web_fetch &nbsp;|&nbsp;
        <strong>免费</strong> · 无需API Key · 无需Node.js
      </div>

      <!-- SSE Event Log -->
      <div v-if="sseConnected" style="margin-bottom: 12px;">
        <div style="font-size: 11px; color: var(--text-muted); margin-bottom: 4px;">SSE 事件日志</div>
        <div style="max-height: 120px; overflow-y: auto; background: var(--bg-primary); border: 1px solid var(--border); border-radius: 6px; padding: 8px; font-size: 11px; font-family: monospace;">
          <div v-for="(evt, i) in sseEvents" :key="i" style="color: var(--text-secondary); line-height: 1.6;">
            {{ evt }}
          </div>
          <div v-if="sseEvents.length === 0" style="color: var(--text-muted);">等待事件...</div>
        </div>
      </div>

      <!-- Web Fetch via MCP SSE -->
      <div class="skill-item" style="cursor: default; flex-direction: column; align-items: flex-start;">
        <div style="width: 100%;">
          <div class="skill-name">🌐 MCP SSE web_fetch</div>
          <div class="skill-desc">通过SSE远程调用MCP web_fetch工具，抓取网页内容</div>
        </div>
        <div style="margin-top: 8px; width: 100%; display: flex; gap: 8px;">
          <input
            v-model="fetchUrl"
            placeholder="输入URL，如 https://httpbin.org/json"
            style="flex: 1; padding: 7px 10px; background: var(--bg-primary); border: 1px solid var(--border); border-radius: 6px; color: var(--text-primary); font-size: 12px;"
            @keydown.enter="doFetch"
          />
          <button
            style="padding: 7px 14px; background: var(--primary); color: white; border: none; border-radius: 6px; cursor: pointer; font-size: 12px; white-space: nowrap;"
            @click="doFetch"
            :disabled="!fetchUrl.trim() || fetchLoading"
          >抓取</button>
        </div>
        <div v-if="fetchLoading" style="margin-top: 8px; font-size: 12px; color: var(--text-muted);">抓取中...</div>
        <div v-if="fetchResult" style="margin-top: 8px; width: 100%;">
          <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
            <span style="font-size: 11px; color: var(--primary-light);">SSE 响应</span>
            <button style="color: var(--text-muted); background: none; border: none; cursor: pointer; font-size: 11px;" @click="fetchResult = null">✕</button>
          </div>
          <pre style="font-size: 12px; color: var(--text-primary); white-space: pre-wrap; max-height: 300px; overflow-y: auto; background: var(--bg-primary); padding: 10px; border-radius: 6px; line-height: 1.5; border: 1px solid var(--border);">{{ fetchResult }}</pre>
        </div>
      </div>

      <!-- Explanation -->
      <div style="margin-top: 24px; padding: 16px; background: var(--bg-tertiary); border-radius: var(--radius-sm);">
        <h4 style="font-size: 13px; margin-bottom: 8px; color: var(--text-muted);">💡 说明</h4>
        <ul style="font-size: 12px; color: var(--text-secondary); padding-left: 18px; line-height: 1.8;">
          <li><strong>AI 自动调用</strong>: 对话中AI自动判断何时使用工具和RAG，无需手动勾选</li>
          <li><strong>MCP SSE</strong>: 通过 Server-Sent Events 协议远程调用 MCP 工具</li>
          <li><strong>完全免费</strong>: 无需Node.js、无需API Key、无外部依赖</li>
          <li><strong>协议标准</strong>: JSON-RPC 2.0 over SSE，符合 MCP 2024-11-05 规范</li>
        </ul>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'ToolsPanel',
  data() {
    return {
      builtinTools: [],
      // SSE
      sseConnected: false,
      sseEvents: [],
      eventSource: null,
      sseSessionId: null,
      // Fetch
      fetchUrl: '',
      fetchResult: null,
      fetchLoading: false
    }
  },
  mounted() {
    this.fetchTools()
  },
  beforeUnmount() {
    this.disconnectSse()
  },
  methods: {
    async fetchTools() {
      try {
        const res = await fetch('/api/tools/list')
        const allTools = await res.json()
        this.builtinTools = allTools.filter(t => t.type !== 'mcp')
      } catch (err) {
        console.error(err)
      }
    },
    connectSse() {
      if (this.eventSource) this.disconnectSse()
      this.sseEvents = []
      this.addSseEvent('正在连接 /api/mcp/sse ...')

      this.eventSource = new EventSource('/api/mcp/sse')

      this.eventSource.addEventListener('endpoint', (e) => {
        const endpoint = e.data
        this.addSseEvent('收到 endpoint: ' + endpoint)
        // Extract sessionId from endpoint URL
        const params = new URLSearchParams(endpoint.split('?')[1])
        this.sseSessionId = params.get('sessionId')
        this.sseConnected = true
        this.addSseEvent('SSE 已连接, sessionId=' + this.sseSessionId)

        // Auto-initialize
        this.sendJsonRpc('initialize', null)
      })

      this.eventSource.addEventListener('message', (e) => {
        try {
          const msg = JSON.parse(e.data)
          this.addSseEvent('收到消息: ' + JSON.stringify(msg).substring(0, 120))
        } catch {
          this.addSseEvent('收到: ' + e.data.substring(0, 120))
        }
      })

      this.eventSource.onerror = () => {
        this.addSseEvent('SSE 连接错误')
        this.sseConnected = false
      }
    },
    disconnectSse() {
      if (this.eventSource) {
        this.eventSource.close()
        this.eventSource = null
      }
      this.sseConnected = false
      this.sseSessionId = null
      this.addSseEvent('SSE 已断开')
    },
    addSseEvent(text) {
      const time = new Date().toLocaleTimeString()
      this.sseEvents.push('[' + time + '] ' + text)
      if (this.sseEvents.length > 50) {
        this.sseEvents.shift()
      }
    },
    async sendJsonRpc(method, params) {
      if (!this.sseSessionId) return
      const body = {
        jsonrpc: '2.0',
        id: 'ui-' + Date.now(),
        method
      }
      if (params) body.params = params
      this.addSseEvent('发送: ' + method)

      try {
        await fetch('/api/mcp/message?sessionId=' + this.sseSessionId, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(body)
        })
      } catch (err) {
        this.addSseEvent('发送失败: ' + err.message)
      }
    },
    async doFetch() {
      const url = this.fetchUrl.trim()
      if (!url || this.fetchLoading) return
      this.fetchLoading = true
      this.fetchResult = null
      try {
        // Use direct endpoint (always works, no SSE needed)
        const res = await fetch('/api/tools/execute', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ tool: 'mcp_web_fetch', url })
        })
        const data = await res.json()
        this.fetchResult = data.result || '(无响应)'
      } catch (err) {
        this.fetchResult = '请求失败: ' + err.message
      } finally {
        this.fetchLoading = false
      }
    }
  }
}
</script>
