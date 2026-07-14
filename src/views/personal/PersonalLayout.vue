<script setup lang="ts">
import { onMounted, onUnmounted, ref, computed, nextTick } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import {
  FileText, Files, Settings, KanbanSquare, BarChart3, Sparkles, Command, Loader2,
  Mail, Heart, Calendar, GitBranch, Shield, Database,
  Wand2, FlaskConical, ClipboardList, MessageSquare,
} from 'lucide-vue-next'
import { useAppStore } from '@/stores/app'
import { useExtensionIntegration } from '@/composables/useExtensionIntegration'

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
  <div class="personal-scope flex h-screen bg-gray-50 font-mono">
    <!-- 侧边导航 -->
    <aside class="flex w-16 shrink-0 flex-col border-r border-gray-200 bg-gray-900 lg:w-56">
      <div class="flex items-center justify-center gap-2 px-3 py-4 lg:justify-start lg:px-5">
        <div class="flex h-7 w-7 items-center justify-center rounded-lg bg-gradient-to-br from-personal-400 to-personal-700">
          <Sparkles class="h-4 w-4 text-white" />
        </div>
        <div class="hidden lg:block">
          <div class="text-sm font-bold text-white">ResumePro</div>
          <div class="text-[10px] text-personal-400">Personal Edition</div>
        </div>
      </div>

      <nav class="flex-1 space-y-0.5 overflow-y-auto px-3 py-2">
        <button
          v-for="item in navItems"
          :key="item.name"
          class="flex w-full items-center justify-center gap-3 rounded-md px-3 py-1.5 text-xs font-medium transition-all lg:justify-start"
          :class="route.name === item.name
            ? 'bg-personal-700 text-white'
            : 'text-gray-400 hover:bg-gray-800 hover:text-gray-200'"
          @click="router.push(item.path)"
        >
          <component :is="item.icon" class="h-4 w-4 shrink-0" />
          <span class="hidden truncate lg:block">{{ item.label }}</span>
        </button>
      </nav>

      <div class="border-t border-gray-800 p-2 lg:p-3">
        <div class="mb-2 flex items-center justify-center gap-2 rounded-md bg-gray-800 px-2 py-2 lg:justify-start lg:px-3">
          <div class="h-6 w-6 rounded-full bg-personal-500 text-center text-[10px] leading-6 text-white">{{ store.userInfo?.name?.charAt(0).toUpperCase() || 'U' }}</div>
          <div class="hidden flex-1 lg:block">
            <div class="text-xs text-gray-300">{{ store.userInfo?.name || '用户' }}</div>
            <div class="text-[10px] text-gray-500">{{ store.userInfo?.edition || 'personal' }}</div>
          </div>
          <div class="hidden h-2 w-2 rounded-full bg-accent-green lg:block"></div>
        </div>
      </div>
    </aside>

    <!-- 主内容 -->
    <div class="flex flex-1 flex-col overflow-hidden">
      <!-- 顶部栏 -->
      <header class="flex items-center justify-between border-b border-gray-200 bg-white px-6 py-2.5">
        <div class="flex items-center gap-3">
          <span class="text-sm font-medium text-gray-700">{{ navItems.find(n => n.name === route.name)?.label || '工作台' }}</span>
        </div>
        <div class="flex items-center gap-3">
          <button class="flex items-center gap-1.5 rounded-md border border-gray-200 px-3 py-1.5 text-xs text-gray-500 hover:bg-gray-50" @click="openCommandPalette">
            <Command class="h-3 w-3" />
            <span>Ctrl+K</span>
          </button>
        </div>
      </header>

      <main class="flex-1 overflow-auto scrollbar-thin">
        <div v-if="!initialized" class="flex h-96 items-center justify-center">
          <Loader2 class="h-7 w-7 animate-spin text-personal-500" />
        </div>
        <router-view v-else />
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
            @keydown.esc="closeCommandPalette"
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
