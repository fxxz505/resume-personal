<script setup lang="ts">
import { ref, computed, nextTick, onMounted } from 'vue'
import { useAppStore } from '@/stores/app'
import { renderMarkdown, stripModelReasoning } from '@/utils/markdown'
import {
  MessageSquare, Send, Trash2, Loader2, Bot, User, AlertCircle, FileText, Square,
} from 'lucide-vue-next'

const store = useAppStore()

// 输入与滚动控制
const input = ref('')
const messagesContainer = ref<HTMLElement | null>(null)
const selectedResumeId = ref<string>('')

// 是否有关联简历
const hasResumes = computed(() => store.resumes.length > 0)

// 当前简历 ID（可能为空字符串表示不关联）
const currentResumeId = computed(() => selectedResumeId.value || undefined)

// 消息列表（过滤掉 system 消息，不在气泡中展示）
const visibleMessages = computed(() =>
  store.chatMessages.filter((m) => m.role !== 'system'),
)

function renderAssistantMessage(content: string) {
  return renderMarkdown(stripModelReasoning(content))
}

// 是否可发送
const canSend = computed(() => input.value.trim().length > 0 && !store.chatLoading && store.isModelConfigured)

// 发送消息
async function handleSend() {
  const text = input.value.trim()
  if (!text || store.chatLoading) return
  input.value = ''
  try {
    await store.sendChatMessage(text, currentResumeId.value)
    scrollToBottom()
  } catch {
    // 错误已由 store 处理
  }
}

// 回车发送（Shift+Enter 换行）
function handleKeydown(e: KeyboardEvent) {
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    handleSend()
  }
}

// 清空对话
function handleClear() {
  if (!confirm('确定要清空所有对话记录吗？此操作不可恢复。')) return
  store.clearChatMessages()
}

// 滚动到底部
function scrollToBottom() {
  nextTick(() => {
    const el = messagesContainer.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

// 格式化时间
function formatTime(timestamp: string): string {
  try {
    return new Date(timestamp).toLocaleTimeString('zh-CN', {
      hour: '2-digit',
      minute: '2-digit',
    })
  } catch {
    return ''
  }
}

onMounted(() => {
  scrollToBottom()
})
</script>

<template>
  <div class="flex h-full flex-col bg-gray-50 font-mono">
    <!-- 顶部标题栏 -->
    <div class="flex items-center justify-between border-b border-gray-200 bg-white px-6 py-3">
      <div class="flex items-center gap-2">
        <MessageSquare class="h-5 w-5 text-personal-600" />
        <div>
          <h1 class="text-sm font-bold text-gray-800">AI 简历助手</h1>
          <p class="text-[10px] text-gray-400">基于当前模型配置的对话式 AI，可关联简历上下文</p>
        </div>
      </div>
      <button
        class="flex items-center gap-1 rounded-md border border-gray-200 px-3 py-1.5 text-xs text-gray-500 transition hover:bg-red-50 hover:text-red-500 hover:border-red-200"
        :disabled="store.chatLoading || visibleMessages.length === 0"
        :class="{ 'opacity-50 cursor-not-allowed': store.chatLoading || visibleMessages.length === 0 }"
        @click="handleClear"
      >
        <Trash2 class="h-3 w-3" /> 清空对话
      </button>
    </div>

    <!-- 消息列表区域 -->
    <div ref="messagesContainer" class="flex-1 overflow-y-auto scrollbar-thin px-6 py-4">
      <!-- 空状态 -->
      <div v-if="visibleMessages.length === 0" class="flex h-full flex-col items-center justify-center text-center">
        <div class="flex h-16 w-16 items-center justify-center rounded-full bg-personal-50">
          <Bot class="h-8 w-8 text-personal-500" />
        </div>
        <p class="mt-4 text-sm font-medium text-gray-600">开始与 AI 简历助手对话</p>
        <p class="mt-1 text-xs text-gray-400">可以让我帮你优化简历、模拟面试、分析岗位匹配度等</p>
        <div class="mt-6 grid grid-cols-1 gap-2 text-left sm:grid-cols-2">
          <button
            v-for="suggestion in [
              '帮我优化简历中的工作经历描述',
              '模拟一次前端工程师的技术面试',
              '分析这个岗位的 JD 关键词',
              '如何写好个人简介？',
            ]"
            :key="suggestion"
            class="rounded-md border border-gray-200 bg-white px-3 py-2 text-xs text-gray-600 transition hover:border-personal-300 hover:bg-personal-50 hover:text-personal-700"
            @click="input = suggestion"
          >
            {{ suggestion }}
          </button>
        </div>
      </div>

      <!-- 消息气泡列表 -->
      <div v-else class="mx-auto max-w-3xl space-y-4">
        <div
          v-for="(msg, idx) in visibleMessages"
          :key="idx"
          class="flex gap-3"
          :class="msg.role === 'user' ? 'flex-row-reverse' : 'flex-row'"
        >
          <!-- 头像 -->
          <div
            class="flex h-8 w-8 shrink-0 items-center justify-center rounded-full"
            :class="msg.role === 'user' ? 'bg-personal-100' : 'bg-gray-200'"
          >
            <User v-if="msg.role === 'user'" class="h-4 w-4 text-personal-600" />
            <Bot v-else class="h-4 w-4 text-gray-600" />
          </div>

          <!-- 气泡内容 -->
          <div
            class="flex max-w-[80%] flex-col"
            :class="msg.role === 'user' ? 'items-end' : 'items-start'"
          >
            <div
              class="whitespace-pre-wrap break-words rounded-lg px-3 py-2 text-sm"
              :class="msg.role === 'user'
                ? 'bg-personal-700 text-white'
                : 'bg-white border border-gray-200 text-gray-700'"
            >
              <template v-if="msg.role === 'assistant'"><div class="chat-markdown" v-html="renderAssistantMessage(msg.content)" /></template>
              <template v-else>{{ msg.content }}</template>
            </div>
            <span class="mt-1 px-1 text-[10px] text-gray-400">{{ formatTime(msg.timestamp) }}</span>
          </div>
        </div>

        <!-- 加载中的助手消息占位 -->
        <div v-if="store.chatLoading" class="flex gap-3">
          <div class="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-gray-200">
            <Bot class="h-4 w-4 text-gray-600" />
          </div>
          <div class="flex items-center gap-2 rounded-lg border border-gray-200 bg-white px-3 py-3">
            <Loader2 class="h-3.5 w-3.5 animate-spin text-personal-500" />
            <span class="text-xs text-gray-400">AI 正在思考...</span>
          </div>
        </div>
      </div>
    </div>

    <!-- 底部输入区域 -->
    <div class="border-t border-gray-200 bg-white px-6 py-3">
      <!-- 简历关联选择 -->
      <div class="mx-auto mb-2 flex max-w-3xl items-center gap-2">
        <FileText class="h-3.5 w-3.5 shrink-0 text-gray-400" />
        <span class="text-[10px] text-gray-400">关联简历上下文（可选）：</span>
        <select
          v-model="selectedResumeId"
          class="flex-1 rounded border border-gray-200 bg-white px-2 py-1 text-[11px] text-gray-600 focus:border-personal-500 focus:outline-none"
          :disabled="store.chatLoading || !store.isModelConfigured"
        >
          <option value="">不关联简历</option>
          <option v-for="r in store.resumes" :key="r.id" :value="r.id">
            {{ r.title || r.content?.basicInfo?.name || '未命名简历' }}
          </option>
        </select>
      </div>

      <!-- 未配置 API Key 提示 -->
      <div v-if="!store.isModelConfigured" class="mx-auto mb-2 flex max-w-3xl items-center gap-2 rounded-md border border-amber-200 bg-amber-50 px-3 py-1.5">
        <AlertCircle class="h-3.5 w-3.5 shrink-0 text-amber-500" />
        <span class="text-[11px] text-amber-700">尚未完成模型配置，请先到「AI 设置」保存 Base URL、API 密钥和主模型</span>
      </div>

      <!-- 输入框 + 发送按钮 -->
      <div class="mx-auto flex max-w-3xl items-end gap-2">
        <textarea
          v-model="input"
          rows="2"
          placeholder="输入消息，Enter 发送，Shift+Enter 换行..."
          class="flex-1 resize-none rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none disabled:bg-gray-50 disabled:text-gray-400"
          :disabled="store.chatLoading || !store.isModelConfigured"
          @keydown="handleKeydown"
        />
        <button
          v-if="store.chatLoading"
          class="flex items-center gap-1 rounded-md border border-red-200 px-4 py-2 text-xs font-medium text-red-600 transition hover:bg-red-50"
          @click="store.cancelChatResponse()"
        >
          <Square class="h-3 w-3" /> 取消生成
        </button>
        <button
          v-else
          class="flex items-center gap-1 rounded-md bg-personal-700 px-4 py-2 text-xs font-medium text-white transition hover:bg-personal-800 disabled:cursor-not-allowed disabled:opacity-50"
          :disabled="!canSend"
          @click="handleSend"
        >
          <Send class="h-3 w-3" /> 发送
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.chat-markdown :deep(h1), .chat-markdown :deep(h2), .chat-markdown :deep(h3) { margin: 0.7rem 0 0.35rem; color: #1f2937; font-weight: 700; line-height: 1.4; }
.chat-markdown :deep(h1) { font-size: 1.05rem; }
.chat-markdown :deep(h2) { font-size: 0.98rem; }
.chat-markdown :deep(h3) { font-size: 0.92rem; }
.chat-markdown :deep(p) { margin: 0.45rem 0; line-height: 1.75; }
.chat-markdown :deep(ul), .chat-markdown :deep(ol) { margin: 0.45rem 0; padding-left: 1.25rem; }
.chat-markdown :deep(ul) { list-style: disc; }
.chat-markdown :deep(ol) { list-style: decimal; }
.chat-markdown :deep(li) { margin: 0.2rem 0; line-height: 1.65; }
.chat-markdown :deep(strong) { color: #0f766e; font-weight: 700; }
.chat-markdown :deep(code) { border-radius: 0.2rem; background: #f3f4f6; padding: 0.05rem 0.25rem; color: #374151; font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 0.82em; }
.chat-markdown :deep(pre) { margin: 0.65rem 0; overflow-x: auto; border-radius: 0.45rem; background: #111827; padding: 0.75rem; color: #e5e7eb; }
.chat-markdown :deep(pre code) { display: block; border-radius: 0; background: transparent; padding: 0; color: inherit; font-size: 0.78rem; line-height: 1.6; white-space: pre; }
.chat-markdown :deep(hr) { margin: 0.85rem 0; border: 0; border-top: 1px solid #e5e7eb; }
</style>
