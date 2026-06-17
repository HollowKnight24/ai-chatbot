<template>
  <div class="chat-area">
    <div class="chat-header">
      <div class="chat-header-info">
        <h2>AI 智能对话</h2>
        <span v-if="activeSkillName">当前技能: {{ activeSkillName }}</span>
        <span v-else>自动模式 — AI 自动判断工具/RAG/直接回答</span>
      </div>
      <div class="chat-header-actions">
        <button class="btn" @click="startNewSession">🗑 新对话</button>
      </div>
    </div>

    <div class="messages-container" ref="messagesContainer">
      <div v-if="messages.length === 0" class="empty-state">
        <div class="icon">🤖</div>
        <h3>开始对话</h3>
        <p>AI 会自动判断是否需要调用工具（天气/计算器/时间）、检索知识库或直接回答。无需手动设置，直接提问即可！</p>
      </div>

      <div
        v-for="(msg, index) in messages"
        :key="index"
        class="message"
        :class="msg.role"
      >
        <div class="message-avatar">{{ msg.role === 'user' ? '👤' : '🤖' }}</div>
        <div class="message-content">{{ msg.content }}</div>
      </div>

      <div v-if="isLoading" class="message assistant">
        <div class="message-avatar">🤖</div>
        <div class="message-content">
          <div class="typing-indicator">
            <span></span><span></span><span></span>
          </div>
        </div>
      </div>
    </div>

    <div class="input-area">
      <div class="input-wrapper">
        <textarea
          v-model="inputText"
          placeholder="输入您的消息... (Shift+Enter 换行, Enter 发送)"
          rows="1"
          @keydown="handleKeydown"
          :disabled="isLoading"
          ref="inputTextarea"
        ></textarea>
        <button
          class="send-btn"
          @click="sendMessage"
          :disabled="!inputText.trim() || isLoading"
        >▶</button>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'ChatWindow',
  props: {
    sessionId: { type: String, required: true },
    activeSkillName: { type: String, default: null }
  },
  emits: ['clear', 'new-session'],
  data() {
    return {
      messages: [],
      inputText: '',
      isLoading: false
    }
  },
  watch: {
    sessionId(newId, oldId) {
      if (newId !== oldId) {
        this.messages = []
        this.inputText = ''
        this.loadHistory()
      }
    }
  },
  mounted() {
    this.loadHistory()
  },
  methods: {
    async loadHistory() {
      try {
        const res = await fetch(`/api/chat/history?sessionId=${encodeURIComponent(this.sessionId)}`)
        if (res.ok) {
          const history = await res.json()
          if (Array.isArray(history) && history.length > 0) {
            this.messages = history
            this.$nextTick(() => this.scrollToBottom())
          }
        }
      } catch (err) {
        console.error('Failed to load chat history:', err)
      }
    },
    handleKeydown(e) {
      if (e.key === 'Enter' && !e.shiftKey) {
        e.preventDefault()
        this.sendMessage()
      }
    },
    async sendMessage() {
      const text = this.inputText.trim()
      if (!text || this.isLoading) return

      this.messages.push({ role: 'user', content: text })
      this.inputText = ''
      this.isLoading = true

      this.$nextTick(() => this.scrollToBottom())

      try {
        const res = await fetch('/api/chat/send', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            sessionId: this.sessionId,
            message: text
          })
        })

        const data = await res.json()
        this.messages.push({ role: 'assistant', content: data.response || '抱歉，没有收到回复。' })
      } catch (err) {
        this.messages.push({ role: 'assistant', content: '网络错误：' + err.message })
      } finally {
        this.isLoading = false
        this.$nextTick(() => this.scrollToBottom())
      }
    },
    startNewSession() {
      this.$emit('new-session')
    },
    focusInput() {
      this.$nextTick(() => {
        if (this.$refs.inputTextarea) {
          this.$refs.inputTextarea.focus()
        }
      })
    },
    clearMessages() {
      this.messages = []
    },
    scrollToBottom() {
      const container = this.$refs.messagesContainer
      if (container) {
        container.scrollTop = container.scrollHeight
      }
    }
  }
}
</script>
