<script setup lang="ts">
import { onMounted, onUnmounted, ref, computed, nextTick, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import {
  FileText, Files, PanelsTopLeft, Settings, KanbanSquare, BarChart3, Menu, X, Search, ArrowRight, Loader2,
  Mail, Heart, Calendar, GitBranch, Shield, Database,
  Wand2, FlaskConical, ClipboardList, MessageSquare,
} from 'lucide-vue-next'
import { useAppStore } from '@/stores/app'
import { useExtensionIntegration } from '@/composables/useExtensionIntegration'

const offlineReady = ref(false)
const connected = ref(navigator.onLine)
let controller: ServiceWorker | null = null
function syncConnection() {
  connected.value = navigator.onLine
  offlineReady.value = controller?.state === 'activated'
}
function trackController() {
  controller?.removeEventListener('statechange', syncConnection)
  controller = navigator.serviceWorker?.controller ?? null
  controller?.addEventListener('statechange', syncConnection)
  syncConnection()
}
onMounted(() => {
  trackController()
  navigator.serviceWorker?.addEventListener('controllerchange', trackController)
  window.addEventListener('online', syncConnection)
  window.addEventListener('offline', syncConnection)
})
onUnmounted(() => {
  navigator.serviceWorker?.removeEventListener('controllerchange', trackController)
  controller?.removeEventListener('statechange', syncConnection)
  window.removeEventListener('online', syncConnection)
  window.removeEventListener('offline', syncConnection)
})

const router = useRouter()
const route = useRoute()
const store = useAppStore()
useExtensionIntegration()

// 初始化数据（首次进入时加载）
const initialized = ref(false)
onMounted(async () => {
  try {
    await store.init()
    initialized.value = true
  } catch {
    // 本地版不会失败，兜底标记为已初始化
    initialized.value = true
  }
  // 注册全局 Ctrl+K / Cmd+K 快捷键
  window.addEventListener('keydown', handleGlobalKeydown)
})

onUnmounted(() => {
  window.removeEventListener('keydown', handleGlobalKeydown)
})

const navItems = [
  { name: 'workspace', label: '工作台', icon: FileText, path: '/' },
  { name: 'demo', label: '模板示例', icon: PanelsTopLeft, path: '/demo' },
  { name: 'resumes', label: '简历管理', icon: Files, path: '/resumes' },
  { name: 'Chat', label: 'AI 对话', icon: MessageSquare, path: '/chat' },
  { name: 'model', label: 'AI 设置', icon: Settings, path: '/model' },
  { name: 'tracking', label: '投递管理', icon: KanbanSquare, path: '/tracking' },
  { name: 'interview', label: '面试管理', icon: Calendar, path: '/interview' },
  { name: 'favorites', label: '职位收藏', icon: Heart, path: '/favorites' },
  { name: 'cover-letter', label: '求职信', icon: Mail, path: '/cover-letter' },
  { name: 'versions', label: '版本管理', icon: GitBranch, path: '/versions' },
  { name: 'ats', label: 'ATS 检测', icon: Shield, path: '/ats' },
  { name: 'analytics', label: '数据分析', icon: BarChart3, path: '/analytics' },
  { name: 'customization', label: '简历定制化', icon: Wand2, path: '/customization' },
  { name: 'ab-test', label: 'A/B 测试', icon: FlaskConical, path: '/ab-test' },
  { name: 'interview-review', label: '面试复盘', icon: ClipboardList, path: '/interview-review' },
  { name: 'data', label: '数据管理', icon: Database, path: '/data' },
]

const menuOpen = ref(false)
const main = ref<HTMLElement>()
const groups = [
  { title: '简历', keys: ['workspace','resumes','demo','versions','customization','ats'] },
  { title: '求职', keys: ['favorites','tracking','interview','interview-review','analytics'] },
  { title: '工具', keys: ['Chat','cover-letter','ab-test'] },
  { title: '设置', keys: ['model','data'] },
].map(g => ({ ...g, items: g.keys.map(k => navItems.find(i => i.name === k)!) }))
watch(() => route.fullPath, () => {
  menuOpen.value = false
  closeCommandPalette()
  main.value?.scrollTo(0, 0)
})

// ===== 命令面板（Ctrl+K） =====
const palette = ref<HTMLDialogElement>()
const searchQuery = ref('')
const activeIndex = ref(0)
const shortcut = navigator.platform.includes('Mac') ? '⌘ K' : 'Ctrl K'
const synonyms: Record<string, string> = {
  workspace: '编辑 导入 打印 pdf 预览 编辑器', resumes: '列表 我的简历', demo: '样例 风格 template',
  versions: '历史 对比 恢复', customization: '岗位 匹配 jd', ats: '筛查 关键词',
  favorites: '收藏夹 岗位', tracking: '跟进 提醒 看板 申请', interview: '日程 安排 日历',
  analytics: '统计 报表', Chat: '聊天 助手', model: '模型密钥 api key',
  data: '备份 还原 导出 数据迁移', 'cover-letter': '自荐信', 'ab-test': '实验',
}
const commands = groups.flatMap(group => group.items.map(item => ({
  ...item, group: group.title,
  terms: `${item.label} ${item.path} ${synonyms[item.name] ?? ''}`.toLowerCase(),
})))
const filteredItems = computed(() => {
  const terms = searchQuery.value.toLowerCase().trim().split(/\s+/)
  return commands.filter(item => terms.every(term => item.terms.includes(term)))
})
watch(searchQuery, () => {
  activeIndex.value = 0
  palette.value?.querySelector('[role=listbox]')?.scrollTo(0, 0)
})

function handleGlobalKeydown(e: KeyboardEvent) {
  if (e.isComposing || e.defaultPrevented) return
  if (e.key === 'Escape') menuOpen.value = false
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
    e.preventDefault()
    if (e.repeat) return
    if (palette.value?.open) closeCommandPalette()
    else openCommandPalette()
  }
}

function openCommandPalette() {
  if (menuOpen.value || document.querySelector('[aria-modal=true], dialog[open]')) return
  searchQuery.value = ''
  activeIndex.value = 0
  palette.value?.showModal()
  palette.value?.querySelector('[role=listbox]')?.scrollTo(0, 0)
}
function closeCommandPalette() {
  palette.value?.close()
}
function chooseCommand(index: number) {
  const item = filteredItems.value[index]
  if (!item) return
  closeCommandPalette()
  void router.push(item.path)
}
function navigateResults(e: KeyboardEvent) {
  if (e.isComposing || e.keyCode === 229) return
  if (e.key === 'Enter') {
    e.preventDefault()
    chooseCommand(activeIndex.value)
    return
  }
  if (e.key !== 'ArrowDown' && e.key !== 'ArrowUp') return
  e.preventDefault()
  const count = filteredItems.value.length
  if (!count) return
  activeIndex.value = (activeIndex.value + (e.key === 'ArrowDown' ? 1 : -1) + count) % count
  nextTick(() => palette.value?.querySelector('[aria-selected=true]')?.scrollIntoView({ block: 'nearest' }))
}

</script>

<template>
  <div class="personal-scope shell">
    <button v-if="menuOpen" class="nav-mask" aria-label="关闭菜单" @click="menuOpen=false" />
    <aside id="navigation" :class="{ expanded: menuOpen }">
      <div class="brand"><span><FileText :size="21"/></span>ResumePro<button class="mobile-menu ml-auto" aria-label="收起导航" @click="menuOpen=false"><X/></button></div>
      <nav aria-label="主导航">
        <section v-for="group in groups" :key="group.title">
          <h2>{{ group.title }}</h2>
          <router-link v-for="item in group.items" :key="item.path" :to="item.path" @click="menuOpen=false">
            <component :is="item.icon" :size="17"/>{{ item.label }}
          </router-link>
        </section>
      </nav>
      <router-link to="/data" class="local-status" @click="menuOpen=false"><Shield :size="17"/><div role="status">本地存储<small class="block text-xs text-gray-500">{{ offlineReady ? (connected ? '可离线编辑' : '正在离线编辑') : '离线缓存未就绪' }}</small></div><span>备份</span></router-link>
    </aside>
    <div class="desk">
      <header class="topline">
        <button class="mobile-menu" :aria-expanded="menuOpen" aria-controls="navigation" aria-label="打开导航" @click="menuOpen=true"><Menu/></button>
        <strong>{{ navItems.find(n => n.name === route.name)?.label || (route.name === 'submission' ? '投递快照' : '快速创建简历') }}</strong>
        <button class="finder" aria-haspopup="dialog" aria-keyshortcuts="Control+k Meta+k" @click="openCommandPalette"><Search :size="16"/>搜索功能<kbd aria-hidden="true">{{ shortcut }}</kbd></button>
      </header>
      <main ref="main" class="flex-1 overflow-auto scrollbar-thin" :data-page="route.name === 'demo' || route.name === 'submission' ? 'workspace' : route.name">
        <div v-if="!initialized" class="flex h-96 items-center justify-center">
          <Loader2 class="h-7 w-7 animate-spin text-personal-500" />
        </div>
        <router-view v-else :key="route.name === 'submission' ? route.path : route.name" />
      </main>
    </div>

    <dialog ref="palette" class="command-search" aria-label="搜索功能" @click.self="closeCommandPalette">
      <div>
        <div class="command-field">
          <Search :size="19" />
          <input v-model="searchQuery" autofocus autocomplete="off" role="combobox" aria-label="搜索页面或功能"
            aria-expanded="true" aria-controls="command-results" aria-autocomplete="list"
            :aria-activedescendant="filteredItems.length ? `command-${activeIndex}` : undefined"
            placeholder="搜索功能，如备份、跟进…" @keydown="navigateResults" />
          <button aria-label="关闭搜索" @click="closeCommandPalette"><X :size="18" /></button>
        </div>
        <div id="command-results" role="listbox" aria-label="搜索结果">
          <div v-for="(item, index) in filteredItems" :id="`command-${index}`" :key="item.path"
            role="option" :aria-selected="index === activeIndex" @pointermove="activeIndex = index" @click="chooseCommand(index)">
            <component :is="item.icon" :size="17" />{{ item.label }}
            <small>{{ item.group }}</small><ArrowRight v-if="index === activeIndex" :size="16" />
          </div>
        </div>
        <p v-if="!filteredItems.length" role="status">没有匹配的功能，试试“模板”或“备份”</p>
        <footer>↑ ↓ 选择 · Enter 打开 · Esc 关闭</footer>
      </div>
    </dialog>
  </div>
</template>

<style scoped>
.command-search { margin: min(12dvh, 100px) auto 0; width: min(540px, 94vw); padding: 0; border: 0; border-radius: 14px; color: #233b3c; box-shadow: 0 16px 56px #10292730; }
.command-search::backdrop { background: #10252755; }
.command-field, [role=option] { display: flex; align-items: center; gap: 12px; }
.command-field { padding: 8px 10px 8px 18px; border-bottom: 1px solid #e0e9e6; }
.command-field input { flex: 1; min-width: 0; outline: none; font-size: 16px; }
.command-field button { padding: 11px; color: #536767; }
[role=listbox] { max-height: min(420px, 52dvh); overflow-y: auto; padding: 6px; overscroll-behavior: contain; }
[role=option] { padding: 12px; font-size: 14px; border-radius: 7px; cursor: pointer; }
[aria-selected=true] { background: #e5f5ef; color: #096959; }
small { margin-left: auto; color: #536767; }
p, footer { color: #536767; font-size: 13px; padding: 12px 18px; }
footer { border-top: 1px solid #e0e9e6; }
@media (max-width: 600px) {
  .command-search { margin-top: 3dvh; }
  footer { display: none; }
}
</style>
