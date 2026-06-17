<template>
  <aside class="sidebar" :class="{ open: sidebarOpen }">
    <div class="sidebar-header">
      <div class="sidebar-logo">🤖</div>
      <div class="sidebar-title">AI ChatBot</div>
    </div>

    <!-- Navigation items -->
    <nav class="sidebar-nav">
      <button
        v-for="item in navItems"
        :key="item.id"
        class="nav-item"
        :class="{ active: activeView === item.id }"
        @click="$emit('navigate', item.id)"
      >
        <span class="icon">{{ item.icon }}</span>
        <span>{{ item.label }}</span>
      </button>
    </nav>

    <!-- Conversation list -->
    <div class="sidebar-section" v-if="sessions.length > 0">
      <div class="sidebar-section-header">
        <span>对话列表</span>
        <button class="btn-icon" @click="$emit('new-session')" title="新建对话">+</button>
      </div>
      <div class="session-list">
        <div
          v-for="session in sessions"
          :key="session.id"
          class="session-item"
          :class="{ active: session.id === currentSessionId }"
          @click="$emit('select-session', session.id)"
        >
          <div class="session-item-title">{{ session.title }}</div>
          <button
            class="session-item-delete"
            @click.stop="$emit('delete-session', session.id)"
            title="删除对话"
          >×</button>
        </div>
      </div>
    </div>

    <div class="sidebar-footer">
      Powered by DeepSeek + LangChain4j
    </div>
  </aside>
</template>

<script>
export default {
  name: 'SidebarNav',
  props: {
    activeView: { type: String, default: 'chat' },
    hasSkill: { type: Boolean, default: false },
    sessions: { type: Array, default: () => [] },
    currentSessionId: { type: String, default: '' }
  },
  emits: ['navigate', 'toggle-sidebar', 'select-session', 'new-session', 'delete-session'],
  data() {
    return {
      sidebarOpen: false,
      navItems: [
        { id: 'chat', icon: '💬', label: 'AI 对话' },
        { id: 'rag', icon: '📚', label: '知识库 (RAG)' },
        { id: 'tools', icon: '🔧', label: '工具 & MCP' },
        { id: 'skills', icon: '⚡', label: 'Skills 技能' }
      ]
    }
  }
}
</script>
