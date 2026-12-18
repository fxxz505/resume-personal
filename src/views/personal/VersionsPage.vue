<script setup lang="ts">
import { ref, computed, watch, nextTick } from 'vue'
import { useAppStore } from '@/stores/app'
import { useToast } from '@/composables/useToast'
import { GitBranch, Plus, X, Loader2, RotateCcw, Trash2, Clock, Save, GitCompare } from 'lucide-vue-next'

import type { ResumeVersion } from '@/types'
import { compareContent } from '@/utils/versionDiff'

const store = useAppStore()
const toast = useToast()

const selectedResumeId = ref('')
const showCreateForm = ref(false)
const creating = ref(false)
const newVersion = ref({ label: '', note: '' })
const comparingVersion = ref<ResumeVersion | null>(null)

const hasResumes = computed(() => store.resumes.length > 0)

const currentResume = computed(() => store.resumes.find((r) => r.id === selectedResumeId.value))

watch(selectedResumeId, async (id) => {
  comparingVersion.value = null
  showCreateForm.value = false
  if (id) {
    await store.fetchVersions(id)
  }
})

async function openCreateForm() {
  if (!selectedResumeId.value) {
    toast.warning('请先选择简历')
    return
  }
  newVersion.value = { label: `v${store.resumeVersions.length + 1}`, note: '' }
  showCreateForm.value = true
}

async function submitCreate() {
  if (!newVersion.value.label.trim()) return
  creating.value = true
  try {
    await store.createVersion(selectedResumeId.value, newVersion.value.label, newVersion.value.note || undefined)
    showCreateForm.value = false
  } catch (e) {
    // 错误已由 store 处理
  } finally {
    creating.value = false
  }
}

watch(() => store.resumes, list => {
  if (!list.some(item => item.id === selectedResumeId.value)) {
    selectedResumeId.value = list.find(item => item.id === store.currentResume?.id)?.id || list[0]?.id || ''
  }
}, { immediate: true })

const reviewTitle = ref<HTMLElement | null>(null)
const versionDiff = computed(() => comparingVersion.value && currentResume.value
  ? compareContent(currentResume.value.content, comparingVersion.value.content) : [])

async function compareVersion(version: ResumeVersion) {
  comparingVersion.value = version
  await nextTick()
  reviewTitle.value?.focus()
  reviewTitle.value?.scrollIntoView({ block: 'start' })
}

async function restore() {
  const version = comparingVersion.value
  if (!version || !versionDiff.value.length || store.loading.submitting) return
  try {
    await store.rollbackVersion(selectedResumeId.value, version.id)
    comparingVersion.value = null
  } catch {
    // Keep the comparison available after a failed write.
  }
}

async function deleteSnapshot(version: ResumeVersion) {
  if (!confirm(`删除快照「${version.versionLabel}」？此操作无法撤销。`)) return
  try {
    await store.deleteVersion(version.id)
  } catch {
    // Store reports the error.
  }
}
</script>

<template>
  <div class="mx-auto max-w-4xl p-6 versions">
    <div class="mb-6 flex items-center justify-between">
      <div>
        <h1 class="flex items-center gap-2 text-lg font-bold text-gray-800">
          <GitBranch class="h-5 w-5 text-personal-600" /> 简历版本管理
        </h1>
        <p class="mt-1 text-xs text-gray-400">保存已提交的简历内容，对比变化后再恢复。</p>
      </div>
      <button
        v-if="selectedResumeId && !comparingVersion"
        class="flex items-center gap-1 rounded-md bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800"
        @click="openCreateForm"
      >
        <Plus class="h-3 w-3" /> 保存版本
      </button>
    </div>

    <!-- 简历选择 -->
    <div class="mb-4 rounded-lg border border-gray-200 bg-white p-4">
      <label class="mb-2 block text-xs font-medium text-gray-700">选择简历</label>
      <select aria-label="选择简历" :disabled="store.loading.submitting" v-model="selectedResumeId" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none">
        <option v-if="!hasResumes" value="">暂无简历</option>
        <option v-for="r in store.resumes" :key="r.id" :value="r.id">{{ r.title }}{{ r.targetPosition ? `（${r.targetPosition}）` : '' }}</option>
      </select>
    </div>

    <!-- 空状态 -->
    <div v-if="!hasResumes" class="flex flex-col items-center justify-center py-20 text-gray-300">
      <GitBranch class="h-12 w-12" />
      <p class="mt-3 text-sm">请先创建简历</p>
    </div>

    <div v-else-if="!selectedResumeId" class="flex flex-col items-center justify-center py-20 text-gray-300">
      <Clock class="h-12 w-12" />
      <p class="mt-3 text-sm">选择简历查看版本历史</p>
    </div>

    <!-- 加载状态 -->
    <div v-else-if="store.loading.versions" class="flex justify-center py-16">
      <Loader2 class="h-6 w-6 animate-spin text-personal-500" />
    </div>

    <section v-else-if="comparingVersion" class="review" aria-label="版本差异">
      <button class="text-sm text-personal-700" :disabled="store.loading.submitting" @click="comparingVersion = null">← 返回版本列表</button>
      <h2 ref="reviewTitle" tabindex="-1" class="mt-4 text-lg font-semibold">{{ comparingVersion.versionLabel }} · {{ versionDiff.length }} 处变化</h2>
      <p v-if="!versionDiff.length" class="py-6 text-sm text-gray-600">当前简历与该快照的正文相同。</p>
      <template v-else>
        <p class="my-3 text-sm text-gray-600">恢复时会先保存当前正文，之后可从「恢复前」快照找回。模板保持不变。</p>
        <article v-for="item in versionDiff" :key="item.label">
          <h3>{{ item.label }}</h3>
          <div class="grid gap-3 sm:grid-cols-2">
            <div><span>当前内容</span><p>{{ item.current ?? '未填写' }}</p></div>
            <div><span>恢复后</span><p>{{ item.target ?? '将移除' }}</p></div>
          </div>
        </article>
        <div class="mt-5 flex justify-end">
          <button class="btn-personal" :disabled="store.loading.submitting" @click="restore"><RotateCcw :size="15"/> 保存当前快照并恢复</button>
        </div>
      </template>
    </section>
    <template v-else>
      <!-- 版本列表 -->
      <div v-if="store.resumeVersions.length > 0" class="space-y-2">
        <h3 class="text-xs font-semibold text-gray-700">历史版本 ({{ store.resumeVersions.length }})</h3>
        <div
          v-for="(version, idx) in store.resumeVersions"
          :key="version.id"
          class="rounded-lg border border-gray-200 bg-white p-3"
        >
          <div class="flex flex-wrap items-start justify-between gap-3">
            <div class="flex min-w-0 items-start gap-3">
              <!-- 时间线 -->
              <div class="flex flex-col items-center">
                <div class="h-3 w-3 rounded-full border-2" :class="idx === 0 ? 'border-personal-500 bg-personal-500' : 'border-gray-300 bg-white'"></div>
                <div v-if="idx < store.resumeVersions.length - 1" class="h-full w-0.5 bg-gray-200"></div>
              </div>
              <div class="flex-1">
                <div class="flex items-center gap-2">
                  <p class="text-sm font-semibold text-gray-800">{{ version.versionLabel }}</p>
                  <span class="rounded bg-gray-100 px-1.5 py-0.5 text-[9px] text-gray-500">评分 {{ version.overallScore }}</span>
                </div>
                <p class="mt-0.5 flex items-center gap-1 text-[10px] text-gray-400">
                  <Clock class="h-2.5 w-2.5" /> {{ new Date(version.createdAt).toLocaleString('zh-CN') }}
                </p>
                <p v-if="version.note" class="mt-1 text-[10px] text-gray-600">{{ version.note }}</p>
              </div>
            </div>
            <div class="flex items-center gap-1">
              <button class="flex items-center gap-1 rounded border border-personal-200 px-2 py-1 text-[10px] text-personal-700 hover:bg-personal-50" @click="compareVersion(version)"><GitCompare class="h-2.5 w-2.5" /> 对比与恢复</button>
              <button class="rounded p-2 text-gray-500 hover:bg-red-50 hover:text-red-600" :aria-label="`删除快照 ${version.versionLabel}`" @click="deleteSnapshot(version)">
                <Trash2 class="h-3 w-3" />
              </button>
            </div>
          </div>
        </div>
      </div>

      <div v-else class="rounded-lg border border-dashed border-gray-200 py-12 text-center text-xs text-gray-300">
        暂无历史版本，点击右上角"保存版本"创建第一个快照
      </div>
    </template>

    <!-- 创建版本弹窗 -->
    <teleport to="body">
      <div v-if="showCreateForm" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" @click.self="showCreateForm = false">
        <div class="w-full max-w-sm rounded-lg bg-white p-5 shadow-2xl animate-scale-in">
          <div class="flex items-start justify-between">
            <h2 class="text-base font-bold text-gray-800">保存版本快照</h2>
            <button class="text-gray-400 hover:text-gray-600" @click="showCreateForm = false"><X class="h-4 w-4" /></button>
          </div>
          <div class="mt-4 space-y-3">
            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">版本标签 *</label>
              <input v-model="newVersion.label" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：投互联网版、投国企版" />
            </div>
            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">备注（可选）</label>
              <textarea v-model="newVersion.note" class="h-16 w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：针对字节跳动调整了项目描述"></textarea>
            </div>
          </div>
          <div class="mt-5 flex gap-2">
            <button class="flex-1 rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50" @click="showCreateForm = false">取消</button>
            <button class="flex flex-1 items-center justify-center gap-1 rounded bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800 disabled:opacity-50" :disabled="creating || !newVersion.label.trim()" @click="submitCreate">
              <Loader2 v-if="creating" class="h-3 w-3 animate-spin" />
              <Save v-else class="h-3 w-3" />
              保存
            </button>
          </div>
        </div>
      </div>
    </teleport>
  </div>
</template>

<style scoped>
.versions { overflow-wrap: anywhere; }
.versions button { min-height: 36px; font-size: 13px; }
.review h2 { scroll-margin-top: 24px; }
.review article { padding: 18px 0; border-bottom: 1px solid #dfe6e5; }
.review h3 { margin-bottom: 10px; font-size: 14px; font-weight: 600; }
.review article .grid > div { padding: 12px 16px; background: #fff; border-left: 3px solid #cbd5e1; }
.review article .grid > div:last-child { background: #edf8f4; border-color: #198170; }
.review article span { color: #566967; font-size: 12px; }
.review article p { white-space: pre-wrap; font-size: 14px; margin-top: 4px; }
</style>
