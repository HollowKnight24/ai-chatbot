<template>
  <div class="chat-area">
    <div class="chat-header">
      <div class="chat-header-info">
        <h2>⚡ Skills 技能</h2>
        <span>提示词技能 + 动作技能（Wikipedia）</span>
      </div>
    </div>

    <div class="messages-container">
      <!-- Active skill indicator -->
      <div v-if="activeSkillId" style="margin-bottom: 16px;">
        <div style="padding: 10px 14px; background: rgba(99,102,241,0.1); border: 1px solid var(--primary); border-radius: var(--radius-sm); font-size: 13px; color: var(--primary-light);">
          ✅ 当前激活: <strong>{{ activeSkillId }}</strong>
          <button
            style="margin-left: 12px; color: var(--error); background: none; border: none; cursor: pointer; font-size: 12px;"
            @click="$emit('deactivate')"
          >停用</button>
        </div>
      </div>

      <!-- Prompt Skills section -->
      <h3 style="margin-bottom: 12px; font-size: 14px; color: var(--text-secondary);">
        📝 提示词技能 (Prompt Skills)
      </h3>
      <div
        v-for="skill in promptSkills"
        :key="skill.id"
        class="skill-item"
        :class="{ 'active-skill': skill.id === activeSkillId }"
        @click="selectPromptSkill(skill)"
      >
        <div class="skill-name">{{ skill.name }}</div>
        <div class="skill-desc">{{ skill.description }}</div>
      </div>

      <!-- Action Skills section -->
      <h3 style="margin: 24px 0 12px; font-size: 14px; color: var(--text-secondary);">
        ⚡ 动作技能 (Action Skills)
      </h3>

      <!-- Wikipedia Search card -->
      <div class="skill-item" style="cursor: default; flex-direction: column; align-items: flex-start;">
        <div style="width: 100%;">
          <div class="skill-name">🔍 Wikipedia 搜索</div>
          <div class="skill-desc">搜索维基百科文章，获取相关条目列表和链接</div>
        </div>
        <div style="margin-top: 10px; width: 100%;">
          <input
            v-model="wikiSearchQuery"
            placeholder="输入搜索关键词..."
            style="width: 100%; padding: 8px 10px; background: var(--bg-primary); border: 1px solid var(--border); border-radius: 6px; color: var(--text-primary); font-size: 13px; box-sizing: border-box;"
            @keydown.enter="executeWikiSearch"
          />
          <button
            style="margin-top: 6px; padding: 6px 14px; background: var(--primary); color: white; border: none; border-radius: 6px; cursor: pointer; font-size: 12px;"
            @click="executeWikiSearch"
            :disabled="!wikiSearchQuery.trim() || searchLoading"
          >搜索</button>
        </div>
        <!-- Loading -->
        <div v-if="searchLoading" style="margin-top: 8px; font-size: 12px; color: var(--text-muted);">搜索中...</div>
        <!-- Result inline below search card -->
        <div v-if="searchResult" style="margin-top: 10px; width: 100%;">
          <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
            <span style="font-size: 11px; color: var(--primary-light);">搜索结果</span>
            <button style="color: var(--text-muted); background: none; border: none; cursor: pointer; font-size: 11px;" @click="searchResult = null">✕</button>
          </div>
          <div style="font-size: 13px; color: var(--text-primary); white-space: pre-wrap; line-height: 1.6; max-height: 300px; overflow-y: auto; background: var(--bg-primary); padding: 10px; border-radius: 6px; border: 1px solid var(--border);">{{ searchResult }}</div>
        </div>
      </div>

      <!-- Wikipedia Summary card -->
      <div class="skill-item" style="cursor: default; flex-direction: column; align-items: flex-start; margin-top: 12px;">
        <div style="width: 100%;">
          <div class="skill-name">📖 Wikipedia 摘要</div>
          <div class="skill-desc">获取指定维基百科文章的摘要内容和描述</div>
        </div>
        <div style="margin-top: 10px; width: 100%;">
          <input
            v-model="wikiSummaryTitle"
            placeholder="输入文章标题（如 Java, Spring Boot）..."
            style="width: 100%; padding: 8px 10px; background: var(--bg-primary); border: 1px solid var(--border); border-radius: 6px; color: var(--text-primary); font-size: 13px; box-sizing: border-box;"
            @keydown.enter="executeWikiSummary"
          />
          <button
            style="margin-top: 6px; padding: 6px 14px; background: var(--primary); color: white; border: none; border-radius: 6px; cursor: pointer; font-size: 12px;"
            @click="executeWikiSummary"
            :disabled="!wikiSummaryTitle.trim() || summaryLoading"
          >获取摘要</button>
        </div>
        <!-- Loading -->
        <div v-if="summaryLoading" style="margin-top: 8px; font-size: 12px; color: var(--text-muted);">获取中...</div>
        <!-- Result inline below summary card -->
        <div v-if="summaryResult" style="margin-top: 10px; width: 100%;">
          <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px;">
            <span style="font-size: 11px; color: var(--primary-light);">摘要结果</span>
            <button style="color: var(--text-muted); background: none; border: none; cursor: pointer; font-size: 11px;" @click="summaryResult = null">✕</button>
          </div>
          <div style="font-size: 13px; color: var(--text-primary); white-space: pre-wrap; line-height: 1.6; max-height: 300px; overflow-y: auto; background: var(--bg-primary); padding: 10px; border-radius: 6px; border: 1px solid var(--border);">{{ summaryResult }}</div>
        </div>
      </div>

      <!-- Loading state -->
      <div v-if="loading" style="text-align: center; padding: 20px; color: var(--text-muted);">
        <div class="typing-indicator" style="display: inline-flex;">
          <span></span><span></span><span></span>
        </div>
      </div>

      <!-- Explanation -->
      <div style="margin-top: 24px; padding: 16px; background: var(--bg-tertiary); border-radius: var(--radius-sm);">
        <h4 style="font-size: 13px; margin-bottom: 8px; color: var(--text-muted);">💡 Skills 说明</h4>
        <ul style="font-size: 12px; color: var(--text-secondary); padding-left: 18px; line-height: 1.8;">
          <li><strong>提示词技能</strong>: 通过切换 System Prompt 改变 AI 行为模式（编程、翻译、写作等）</li>
          <li><strong>动作技能</strong>: 直接调用外部API执行具体操作（Wikipedia 搜索/摘要）</li>
          <li>提示词技能激活后在对话页面中使用</li>
          <li>动作技能结果直接显示在对应卡片下方</li>
          <li>Wikipedia API 完全免费，无需 API Key</li>
        </ul>
      </div>
    </div>
  </div>
</template>

<script>
export default {
  name: 'SkillsPanel',
  props: {
    activeSkillId: { type: String, default: null }
  },
  emits: ['activate', 'deactivate'],
  data() {
    return {
      promptSkills: [],
      loading: false,
      wikiSearchQuery: '',
      wikiSummaryTitle: '',
      searchLoading: false,
      searchResult: null,
      summaryLoading: false,
      summaryResult: null
    }
  },
  mounted() {
    this.fetchSkills()
  },
  methods: {
    async fetchSkills() {
      this.loading = true
      try {
        const res = await fetch('/api/skills/list/prompt')
        this.promptSkills = await res.json()
      } catch (err) {
        console.error(err)
      } finally {
        this.loading = false
      }
    },
    selectPromptSkill(skill) {
      if (skill.id === this.activeSkillId) {
        this.$emit('deactivate')
      } else {
        this.$emit('activate', skill.id, skill.name)
      }
    },
    async executeWikiSearch() {
      const query = this.wikiSearchQuery.trim()
      if (!query || this.searchLoading) return
      this.searchLoading = true
      this.searchResult = null
      try {
        const res = await fetch('/api/skills/execute', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ skillId: 'wikipedia-search', input: query })
        })
        const data = await res.json()
        this.searchResult = data.result || '无结果'
      } catch (err) {
        this.searchResult = '执行失败: ' + err.message
      } finally {
        this.searchLoading = false
      }
    },
    async executeWikiSummary() {
      const title = this.wikiSummaryTitle.trim()
      if (!title || this.summaryLoading) return
      this.summaryLoading = true
      this.summaryResult = null
      try {
        const res = await fetch('/api/skills/execute', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ skillId: 'wikipedia-summary', input: title })
        })
        const data = await res.json()
        this.summaryResult = data.result || '无结果'
      } catch (err) {
        this.summaryResult = '执行失败: ' + err.message
      } finally {
        this.summaryLoading = false
      }
    }
  }
}
</script>
