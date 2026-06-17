<template>
  <div class="app-layout">
    <Sidebar
      :active-view="activeView"
      :has-skill="activeSkillId !== null"
      :sessions="sessions"
      :current-session-id="sessionId"
      @navigate="handleNavigate"
      @select-session="switchSession"
      @new-session="newSession"
      @delete-session="deleteSession"
    />
    <div class="main-content">
      <ChatWindow
        v-show="activeView === 'chat'"
        ref="chatWindow"
        :session-id="sessionId"
        :active-skill-name="activeSkillName"
        @new-session="newSession"
      />
      <RagPanel v-if="activeView === 'rag'" />
      <ToolsPanel v-if="activeView === 'tools'" />
      <SkillsPanel
        v-if="activeView === 'skills'"
        :active-skill-id="activeSkillId"
        @activate="activateSkill"
        @deactivate="deactivateSkill"
      />
    </div>
  </div>
</template>

<script>
import Sidebar from './components/Sidebar.vue'
import ChatWindow from './components/ChatWindow.vue'
import RagPanel from './components/RagPanel.vue'
import ToolsPanel from './components/ToolsPanel.vue'
import SkillsPanel from './components/SkillsPanel.vue'

export default {
  name: 'App',
  components: { Sidebar, ChatWindow, RagPanel, ToolsPanel, SkillsPanel },
  data() {
    return {
      activeView: 'chat',
      sessionId: this.generateSessionId(),
      activeSkillId: null,
      activeSkillName: null,
      sessions: []
    }
  },
  mounted() {
    this.sessions.push({
      id: this.sessionId,
      title: '新对话',
      timestamp: Date.now()
    })
  },
  methods: {
    generateSessionId() {
      return 'session-' + Date.now() + '-' + Math.random().toString(36).substr(2, 9)
    },
    handleNavigate(view) {
      this.activeView = view
    },
    clearChat() {
      this.updateSessionTitle()
      this.sessionId = this.generateSessionId()
      this.activeSkillId = null
      this.activeSkillName = null
      this.sessions.unshift({
        id: this.sessionId,
        title: '新对话',
        timestamp: Date.now()
      })
    },
    newSession() {
      this.updateSessionTitle()
      this.sessionId = this.generateSessionId()
      this.activeSkillId = null
      this.activeSkillName = null
      this.sessions.unshift({
        id: this.sessionId,
        title: '新对话',
        timestamp: Date.now()
      })
      this.$nextTick(() => {
        if (this.$refs.chatWindow) {
          this.$refs.chatWindow.focusInput()
        }
      })
    },
    switchSession(sessionId) {
      if (sessionId === this.sessionId) return
      this.updateSessionTitle()
      this.sessionId = sessionId
      this.activeSkillId = null
      this.activeSkillName = null
      this.activeView = 'chat'
    },
    deleteSession(sessionId) {
      const idx = this.sessions.findIndex(s => s.id === sessionId)
      if (idx === -1) return
      this.sessions.splice(idx, 1)
      if (sessionId === this.sessionId) {
        if (this.sessions.length > 0) {
          this.switchSession(this.sessions[0].id)
        } else {
          this.clearChat()
        }
      }
    },
    updateSessionTitle() {
      const session = this.sessions.find(s => s.id === this.sessionId)
      if (session && session.title === '新对话' && this.$refs.chatWindow) {
        const msgs = this.$refs.chatWindow.messages
        if (msgs.length > 0) {
          const firstMsg = msgs.find(m => m.role === 'user')
          if (firstMsg) {
            session.title = firstMsg.content.substring(0, 30) + (firstMsg.content.length > 30 ? '...' : '')
          }
        }
      }
    },
    activateSkill(skillId, skillName) {
      this.activeSkillId = skillId
      this.activeSkillName = skillName
      if (this.$refs.chatWindow) {
        this.$refs.chatWindow.clearMessages()
      }
      fetch('/api/skills/activate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ sessionId: this.sessionId, skillId })
      }).catch(err => console.error('Failed to activate skill:', err))
    },
    deactivateSkill() {
      this.activeSkillId = null
      this.activeSkillName = null
      if (this.$refs.chatWindow) {
        this.$refs.chatWindow.clearMessages()
      }
      fetch('/api/skills/deactivate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ sessionId: this.sessionId })
      }).catch(err => console.error('Failed to deactivate skill:', err))
    }
  }
}
</script>
