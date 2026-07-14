<script setup lang="ts">
import { ref, computed } from 'vue'
import { useAppStore } from '@/stores/app'
import { Shield, Loader2, CheckCircle2, AlertTriangle, AlertCircle, RefreshCw, FileSearch } from 'lucide-vue-next'

const store = useAppStore()

const selectedResumeId = ref('')

const hasResumes = computed(() => store.resumes.length > 0)

const severityConfig = {
  high: { icon: AlertCircle, color: 'text-red-500', bg: 'bg-red-50', border: 'border-red-200', label: '严重' },
  medium: { icon: AlertTriangle, color: 'text-orange-500', bg: 'bg-orange-50', border: 'border-orange-200', label: '警告' },
  low: { icon: AlertTriangle, color: 'text-yellow-500', bg: 'bg-yellow-50', border: 'border-yellow-200', label: '提示' },
}

const typeLabels: Record<string, string> = {
  format: '格式', keyword: '关键词', structure: '结构', content: '内容', encoding: '编码',
}

const scoreColor = computed(() => {
  const s = store.atsResult?.overallScore || 0
  if (s >= 80) return 'text-green-600'
  if (s >= 60) return 'text-orange-600'
  return 'text-red-600'
})

const scoreBg = computed(() => {
  const s = store.atsResult?.overallScore || 0
  if (s >= 80) return 'from-green-400 to-green-600'
  if (s >= 60) return 'from-orange-400 to-orange-600'
  return 'from-red-400 to-red-600'
})

async function runCheck() {
  if (!selectedResumeId.value) return
  await store.runATSCheck(selectedResumeId.value)
}

async function selectResume(id: string) {
  selectedResumeId.value = id
  await store.fetchATSResult(id)
}
</script>

<template>
  <div class="mx-auto max-w-5xl p-6 font-mono">
    <div class="mb-6">
      <h1 class="flex items-center gap-2 text-lg font-bold text-gray-800">
        <Shield class="h-5 w-5 text-personal-600" /> ATS 兼容性检测
      </h1>
      <p class="mt-1 text-xs text-gray-400">检测简历能否被招聘系统（ATS）正确解析 · 提升简历通过率</p>
    </div>

    <!-- 简历选择 -->
    <div class="mb-4 rounded-lg border border-gray-200 bg-white p-4">
      <label class="mb-2 block text-xs font-medium text-gray-700">选择简历</label>
      <div class="flex gap-2">
        <select
          v-model="selectedResumeId"
          class="flex-1 rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none"
          @change="selectResume(selectedResumeId)"
        >
          <option value="">请选择简历...</option>
          <option v-for="r in store.resumes" :key="r.id" :value="r.id">{{ r.title }}</option>
        </select>
        <button
          class="flex items-center gap-1 rounded-md bg-personal-700 px-4 py-2 text-xs font-medium text-white transition hover:bg-personal-800 disabled:opacity-50"
          :disabled="!selectedResumeId || store.loading.ats"
          @click="runCheck"
        >
          <Loader2 v-if="store.loading.ats" class="h-3 w-3 animate-spin" />
          <RefreshCw v-else class="h-3 w-3" />
          {{ store.loading.ats ? '检测中...' : '开始检测' }}
        </button>
      </div>
    </div>

    <!-- 空状态 -->
    <div v-if="!hasResumes" class="flex flex-col items-center justify-center py-20 text-gray-300">
      <FileSearch class="h-12 w-12" />
      <p class="mt-3 text-sm">请先创建简历</p>
    </div>

    <div v-else-if="!store.atsResult && !store.loading.ats" class="flex flex-col items-center justify-center py-20 text-gray-300">
      <Shield class="h-12 w-12" />
      <p class="mt-3 text-sm">选择简历并点击"开始检测"</p>
      <p class="mt-1 text-xs">系统将检测格式、关键词、结构等 ATS 兼容性问题</p>
    </div>

    <!-- 检测结果 -->
    <div v-else-if="store.atsResult" class="space-y-4">
      <!-- 总分 -->
      <div class="rounded-lg border border-gray-200 bg-white p-5">
        <div class="flex items-center justify-between">
          <div>
            <p class="text-xs text-gray-500">ATS 兼容性总分</p>
            <p class="mt-1 text-3xl font-bold" :class="scoreColor">{{ store.atsResult.overallScore }}<span class="text-base text-gray-400">/100</span></p>
          </div>
          <div class="text-right">
            <p class="text-xs text-gray-500">文本提取率</p>
            <p class="mt-1 text-xl font-bold text-gray-700">{{ store.atsResult.textExtractRate }}%</p>
          </div>
        </div>
        <!-- 进度条 -->
        <div class="mt-3 h-2 overflow-hidden rounded-full bg-gray-100">
          <div class="h-full rounded-full bg-gradient-to-r transition-all duration-500" :class="scoreBg" :style="{ width: `${store.atsResult.overallScore}%` }"></div>
        </div>
        <p class="mt-2 text-[10px] text-gray-400">检测时间：{{ new Date(store.atsResult.checkedAt).toLocaleString('zh-CN') }}</p>
      </div>

      <!-- 通过项 -->
      <div v-if="store.atsResult.passedChecks.length > 0" class="rounded-lg border border-green-200 bg-green-50 p-4">
        <h3 class="mb-2 flex items-center gap-1 text-xs font-semibold text-green-700">
          <CheckCircle2 class="h-4 w-4" /> 通过的检查项 ({{ store.atsResult.passedChecks.length }})
        </h3>
        <div class="flex flex-wrap gap-2">
          <span v-for="check in store.atsResult.passedChecks" :key="check" class="flex items-center gap-1 rounded-full bg-white px-2 py-0.5 text-[10px] text-green-600">
            <CheckCircle2 class="h-2.5 w-2.5" /> {{ check }}
          </span>
        </div>
      </div>

      <!-- 问题列表 -->
      <div v-if="store.atsResult.issues.length > 0" class="space-y-2">
        <h3 class="text-xs font-semibold text-gray-700">发现的问题 ({{ store.atsResult.issues.length }})</h3>
        <div
          v-for="(issue, i) in store.atsResult.issues"
          :key="i"
          class="rounded-lg border p-3"
          :class="[severityConfig[issue.severity].border, severityConfig[issue.severity].bg]"
        >
          <div class="flex items-start gap-2">
            <component :is="severityConfig[issue.severity].icon" class="mt-0.5 h-4 w-4 shrink-0" :class="severityConfig[issue.severity].color" />
            <div class="flex-1">
              <div class="flex items-center gap-2">
                <p class="text-xs font-semibold text-gray-800">{{ issue.message }}</p>
                <span class="rounded px-1 py-0.5 text-[9px]" :class="severityConfig[issue.severity].color">
                  {{ severityConfig[issue.severity].label }}
                </span>
                <span class="rounded bg-gray-200 px-1 py-0.5 text-[9px] text-gray-600">{{ typeLabels[issue.type] }}</span>
                <span v-if="issue.section" class="text-[9px] text-gray-400">· {{ issue.section }}</span>
              </div>
              <p class="mt-1 text-[10px] text-gray-600">{{ issue.suggestion }}</p>
            </div>
          </div>
        </div>
      </div>

      <!-- 关键词密度 -->
      <div v-if="store.atsResult.keywordDensity.length > 0" class="rounded-lg border border-gray-200 bg-white p-4">
        <h3 class="mb-2 text-xs font-semibold text-gray-700">关键词密度分析</h3>
        <div class="flex flex-wrap gap-2">
          <div v-for="kw in store.atsResult.keywordDensity" :key="kw.keyword" class="flex items-center gap-1 rounded bg-gray-50 px-2 py-1 text-[10px]">
            <span class="text-gray-700">{{ kw.keyword }}</span>
            <span class="rounded-full px-1.5 text-[9px]" :class="kw.count > 0 ? 'bg-green-100 text-green-600' : 'bg-red-100 text-red-600'">
              {{ kw.count }}次
            </span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
