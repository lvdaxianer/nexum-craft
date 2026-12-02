<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SkillMarketplacePage from './SkillMarketplacePage.vue'
import McpMarketplacePage from './McpMarketplacePage.vue'
import ModelMarketplacePage from './ModelMarketplacePage.vue'
import type { MarketplaceTab } from '../stores/marketplace.store'

const route = useRoute()
const router = useRouter()
const tabs: Array<{ id: MarketplaceTab; label: string; hint: string }> = [
  { id: 'skill', label: 'Skill 广场', hint: '公共能力与项目引用' },
  { id: 'mcp', label: 'MCP 广场', hint: '工具授权与作用域' },
  { id: 'model', label: '模型广场', hint: '统一 Key 下的模型配置' },
]
const activeTab = computed<MarketplaceTab>(() => tabs.some((tab) => tab.id === route.query.tab) ? route.query.tab as MarketplaceTab : 'skill')
const activeComponent = computed(() => ({ skill: SkillMarketplacePage, mcp: McpMarketplacePage, model: ModelMarketplacePage }[activeTab.value]))

async function selectTab(tab: MarketplaceTab) {
  await router.replace({ query: { ...route.query, tab } })
}
</script>

<template>
  <div class="marketplace-page">
    <section class="page-heading">
      <div><p class="page-heading__eyebrow">MARKETPLACE / SHARED CAPABILITIES</p><h1>资源广场</h1><p>管理平台公共 Skill、MCP 工具和公司统一 Key 下的模型能力。</p></div>
      <span class="page-heading__scope">私有化实例 · 管理员配置</span>
    </section>
    <nav class="market-tabs" aria-label="资源类型" role="tablist">
      <button v-for="tab in tabs" :key="tab.id" :data-market-tab="tab.id" type="button" role="tab" :aria-selected="activeTab === tab.id" @click="selectTab(tab.id)"><strong>{{ tab.label }}</strong><span>{{ tab.hint }}</span></button>
    </nav>
    <component :is="activeComponent" />
  </div>
</template>

<style lang="scss" scoped>
.marketplace-page { display: grid; gap: 1.25rem; }
.page-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.page-heading__eyebrow { margin: 0 0 0.6rem; color: var(--color-accent); font-size: 0.67rem; font-weight: 800; letter-spacing: 0.12em; }
.page-heading h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(2rem, 5vw, 3.25rem); letter-spacing: -0.07em; }
.page-heading p:last-child { margin: 0.7rem 0 0; color: var(--color-text-secondary); line-height: 1.6; }
.page-heading__scope { color: var(--color-text-muted); font-size: 0.7rem; }
.market-tabs { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 0.65rem; }
.market-tabs button { display: grid; gap: 0.35rem; min-height: 4.4rem; padding: 0.85rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); color: var(--color-text-muted); cursor: pointer; text-align: left; }
.market-tabs button:hover, .market-tabs button[aria-selected='true'] { border-color: rgba(110, 231, 183, 0.38); background: rgba(110, 231, 183, 0.08); color: var(--color-text-primary); }
.market-tabs strong { color: inherit; font-size: 0.8rem; }
.market-tabs span { color: var(--color-text-muted); font-size: 0.67rem; }
@media (max-width: 40rem) { .page-heading { align-items: stretch; flex-direction: column; } .market-tabs { grid-template-columns: 1fr; } .market-tabs button { min-height: 3.4rem; } }
</style>
