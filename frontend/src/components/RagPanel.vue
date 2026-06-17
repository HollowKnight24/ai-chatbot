<template>
  <div class="chat-area">
    <div class="chat-header">
      <div class="chat-header-info">
        <h2>📚 知识库检索 (RAG)</h2>
        <span>基于向量检索的智能问答</span>
      </div>
      <button class="btn" @click="reloadDocs" :disabled="loading">🔄 重新加载</button>
    </div>

    <div class="messages-container" ref="ragContainer">
      <div style="margin-bottom: 20px;">
        <h3 style="margin-bottom: 12px; font-size: 14px; color: var(--text-secondary);">
          已加载文档 ({{ documents.length }})
        </h3>
        <div class="doc-list">
          <div v-for="doc in documents" :key="doc.name" class="doc-item">
            <span class="doc-icon">📄</span>
            <span class="doc-name">{{ doc.name }}</span>
            <span class="doc-size">{{ formatSize(doc.size) }}</span>
          </div>
        </div>
        <div v-if="loading" style="text-align: center; padding: 20px; color: var(--text-muted);">
          <div class="typing-indicator" style="display: inline-flex;">
            <span></span><span></span><span></span>
          </div>
        </div>
      </div>

      <div
        v-for="(item, index) in queries"
        :key="index"
        style="margin-bottom: 20px;"
      >
        <div class="message user" style="max-width: 80%; align-self: flex-end;">
          <div class="message-avatar">👤</div>
          <div class="message-content">{{ item.question }}</div>
        </div>
        <div class="message assistant" style="max-width: 90%; align-self: flex-start; margin-top: 8px;">
          <div class="message-avatar">📚</div>
          <div class="message-content">{{ item.answer }}</div>
        </div>
      </div>

      <div v-if="queries.length === 0" class="empty-state">
        <div class="icon">📚</div>
        <h3>RAG 知识库检索</h3>
        <p>基于 LangChain4j + 本地嵌入模型（AllMiniLmL6V2），将文档向量化后存入内存向量数据库。提问时自动检索最相关的文档片段，结合 DeepSeek 大模型生成精准回答。</p>
        <p style="margin-top: 8px; font-size: 12px; color: var(--text-muted);">嵌入模型: AllMiniLmL6V2 (免费本地运行)</p>
      </div>
    </div>

    <div class="input-area">
      <div class="input-wrapper">
        <textarea
          v-model="question"
          placeholder="输入您的问题，系统将检索知识库并生成回答..."
          rows="1"
          @keydown="handleKeydown"
          :disabled="loading"
        ></textarea>
        <button class="send-btn" @click="searchRag" :disabled="!question.trim() || loading">▶</button>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'RagPanel',
  data() {
    return {
      documents: [],
      queries: [],
      question: '',
      loading: false
    }
  },
  mounted() {
    this.loadDocuments()
  },
  methods: {
    async loadDocuments() {
      try {
        const res = await fetch('/api/rag/documents')
        const data = await res.json()
        this.documents = data.documents || []
      } catch (err) {
        console.error('Failed to load documents:', err)
      }
    },
    async searchRag() {
      const q = this.question.trim()
      if (!q || this.loading) return

      this.loading = true
      try {
        const res = await fetch('/api/rag/query', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ question: q })
        })
        const data = await res.json()
        this.queries.push({ question: q, answer: data.answer || '查询失败' })
        this.question = ''
        this.$nextTick(() => this.scrollToBottom())
      } catch (err) {
        this.queries.push({ question: q, answer: '查询失败：' + err.message })
      } finally {
        this.loading = false
      }
    },
    async reloadDocs() {
      this.loading = true
      try {
        await fetch('/api/rag/reload', { method: 'POST' })
        await this.loadDocuments()
      } catch (err) {
        console.error(err)
      } finally {
        this.loading = false
      }
    },
    handleKeydown(e) {
      if (e.key === 'Enter' && !e.shiftKey) {
        e.preventDefault()
        this.searchRag()
      }
    },
    scrollToBottom() {
      const el = this.$refs.ragContainer
      if (el) el.scrollTop = el.scrollHeight
    },
    formatSize(bytes) {
      return bytes < 1024 ? bytes + ' B' : (bytes / 1024).toFixed(1) + ' KB'
    }
  }
}
</script>
