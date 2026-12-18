<script setup lang="ts">
import { onMounted, onUnmounted, ref, computed, nextTick, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import {
  FileText, Files, PanelsTopLeft, Settings, KanbanSquare, BarChart3, Menu, X, Search, Command, Loader2,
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
const showCommandPalette = ref(false)
const searchQuery = ref('')
const searchInput = ref<HTMLInputElement | null>(null)

/** 命令面板可搜索项（复用导航项） */
const commandItems = computed(() => navItems.map(item => ({
  label: item.label,
  path: item.path,
  icon: item.icon,
})))

/** 根据搜索词过滤命令项 */
const filteredItems = computed(() => {
  const q = searchQuery.value.trim().toLowerCase()
  if (!q) return commandItems.value
  return commandItems.value.filter(item => item.label.toLowerCase().includes(q))
})

/** 全局键盘事件：Ctrl+K / Cmd+K 打开命令面板 */
function handleGlobalKeydown(e: KeyboardEvent) {
  if (e.key === 'Escape') { menuOpen.value = false; closeCommandPalette() }
  if ((e.ctrlKey || e.metaKey) && (e.key === 'k' || e.key === 'K')) {
    e.preventDefault()
    openCommandPalette()
  }
}

/** 打开命令面板并聚焦输入框 */
function openCommandPalette() {
  showCommandPalette.value = true
  searchQuery.value = ''
  nextTick(() => {
    searchInput.value?.focus()
  })
}

/** 关闭命令面板 */
function closeCommandPalette() {
  showCommandPalette.value = false
  searchQuery.value = ''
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
        <strong>{{ navItems.find(n => n.name === route.name)?.label || '快速创建简历' }}</strong>
        <button class="finder" @click="openCommandPalette"><Search :size="16"/>搜索功能<kbd><Command :size="12"/> K</kbd></button>
      </header>
      <main ref="main" class="flex-1 overflow-auto scrollbar-thin" :data-page="route.name === 'demo' ? 'workspace' : route.name">
        <div v-if="!initialized" class="flex h-96 items-center justify-center">
          <Loader2 class="h-7 w-7 animate-spin text-personal-500" />
        </div>
        <router-view v-else :key="route.name" />
      </main>
    </div>

    <!-- 命令面板（Ctrl+K 快速搜索/导航） -->
    <teleport to="body">
      <div
        v-if="showCommandPalette"
        class="fixed inset-0 z-50 flex items-start justify-center pt-24 bg-black/40"
        @click.self="closeCommandPalette"
      >
        <div class="w-full max-w-xl overflow-hidden rounded-xl bg-white shadow-2xl dark:bg-slate-800">
          <!-- 搜索输入框 -->
          <input
            ref="searchInput"
            v-model="searchQuery"
            type="text"
            placeholder="搜索页面或功能..."
            class="w-full border-b border-gray-100 bg-transparent px-4 py-3 text-sm outline-none dark:border-slate-700 dark:text-slate-100"
            @keydown.esc="closeCommandPalette" @keydown.enter="filteredItems.length && router.push(filteredItems[0].path); closeCommandPalette()"
          />
          <!-- 导航结果列表 -->
          <div class="max-h-80 overflow-y-auto">
            <router-link
              v-for="item in filteredItems"
              :key="item.path"
              :to="item.path"
              class="flex items-center gap-3 px-4 py-2.5 text-sm text-gray-700 hover:bg-gray-100 dark:text-slate-200 dark:hover:bg-slate-700"
              @click="closeCommandPalette"
            >
              <component :is="item.icon" class="h-4 w-4 text-gray-400" />
              <span>{{ item.label }}</span>
            </router-link>
            <div v-if="filteredItems.length === 0" class="px-4 py-6 text-center text-xs text-gray-400">
              没有匹配的页面
            </div>
          </div>
        </div>
      </div>
    </teleport>
  </div>
</template>
