<script setup lang="ts">
import { computed, ref, shallowRef } from 'vue'
import { useAppStore } from '@/stores/app'
import { Database, Download, Upload, Shield, Loader2, AlertTriangle, Puzzle, Copy, RefreshCw } from 'lucide-vue-next'
import { generateExtensionPairingCode, revokeExtensionPairing } from '@/utils/extensionIntegration'
import { buildStorageBreakdown } from '@/utils/localDataMaintenance'
import { removeItem, STORAGE_KEYS } from '@/api/localDb'

import { reviewBackup } from '@/utils/backupReview'

const store = useAppStore()
const importing = ref(false)
const importError = ref('')
const importPreview = shallowRef<{
  name: string
  data: Record<string, unknown>
  rows: ReturnType<typeof reviewBackup>
  includesSecrets: boolean
} | null>(null)
const restoreSecrets = ref(false)
const changes = computed(() => importPreview.value?.rows.filter(row =>
  row.changed && (row.key !== 'encryptedModelSecret' || restoreSecrets.value)) ?? [])
function cancelImport() {
  importPreview.value = null
  restoreSecrets.value = false
  importError.value = ''
}
const includeSecrets = ref(false)
const fileInput = ref<HTMLInputElement | null>(null)
const maskedResumeId = ref('')
const extensionPairing = ref<{ code: string; expiresAt: string } | null>(null)
const storageWarning = computed(() => storageStats.value.totalBytes > 3.5 * 1024 * 1024)
const categoryLabels = { resume: '简历正文', version: '版本与备份', ai: 'AI 对话与记录', job: '求职记录', document: '检查与模板', settings: '设置与密钥', other: '其他' }

const storageStats = computed(() => {
  const values: Record<string, string> = {}
  let recordCount = 0
  Object.entries(localStorage).forEach(([key, value]) => {
    if (!key.startsWith('resumepro_')) return
    values[key] = value
    try {
      const parsed = JSON.parse(value)
      recordCount += Array.isArray(parsed) ? parsed.length : 1
    } catch {
      recordCount += 1
    }
  })
  return { ...buildStorageBreakdown(values), recordCount }
})

function formatBytes(bytes: number) {
  if (bytes < 1024) return `${bytes} B`
  return `${(bytes / 1024).toFixed(1)} KB`
}

function cleanupAiHistory() {
  if (!confirm('确定清理本地 AI 对话和 AI 操作记录吗？此操作不会删除简历。')) return
  removeItem(STORAGE_KEYS.chatHistory)
  removeItem(STORAGE_KEYS.aiAudit)
  store.clearChatMessages()
}

function cleanupOldVersions() {
  if (!confirm('确定清理所有简历版本、自动备份和最近撤销记录吗？正式简历不会被删除。')) return
  removeItem(STORAGE_KEYS.resumeVersions)
  removeItem(STORAGE_KEYS.autoBackups)
  removeItem(STORAGE_KEYS.suggestionUndo)
  window.location.reload()
}

async function exportBackup() {
  await store.exportAllData(includeSecrets.value)
}

function chooseBackup() {
  fileInput.value?.click()
}

async function importBackup(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  cancelImport()
  importing.value = true
  try {
    const result = await store.previewImport(file)
    importPreview.value = {
      name: file.name, data: result.data, includesSecrets: result.preview.includesSecrets,
      rows: reviewBackup(result.preview.keys, result.data, STORAGE_KEYS),
    }
  } catch {
    importError.value = '备份文件不完整或格式不支持，未修改本地数据。'
  } finally {
    importing.value = false
    if (fileInput.value) fileInput.value.value = ''
  }
}

async function confirmImport() {
  if (!importPreview.value || importing.value || !changes.value.length) return
  importing.value = true
  importError.value = ''
  try {
    const expected = Object.fromEntries(importPreview.value.rows.map(row => [row.key, row.before]))
    await store.importAllData(importPreview.value.data, restoreSecrets.value, expected)
    cancelImport()
  } catch (error) {
    importError.value = error instanceof Error && error.message.startsWith('预览后')
      ? error.message
      : '导入失败，请检查备份格式和浏览器剩余空间。'
  } finally { importing.value = false }
}

async function exportMaskedResume() {
  if (!maskedResumeId.value) return
  await store.exportResumeMasked(maskedResumeId.value)
}

function generatePairingCode() {
  extensionPairing.value = generateExtensionPairingCode()
}

async function copyPairingCode() {
  if (!extensionPairing.value) return
  await navigator.clipboard?.writeText(extensionPairing.value.code)
}

function revokePairing() {
  revokeExtensionPairing()
  extensionPairing.value = null
}
</script>

<template>
  <div class="mx-auto max-w-4xl p-6">
    <header class="mb-6">
      <h1 class="flex items-center gap-2 text-lg font-bold text-gray-800"><Database class="h-5 w-5 text-personal-600" /> 数据管理</h1>
      <p class="mt-1 text-xs text-gray-500">离线个人版：数据只保存在当前浏览器，不需要登录或注册。</p>
    </header>

    <section class="mb-4 rounded-lg border border-gray-200 bg-white p-4">
      <h2 class="text-sm font-semibold text-gray-800">本地存储概览</h2>
      <div class="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-3">
        <div class="rounded bg-gray-50 p-3"><p class="text-lg font-bold text-gray-800">{{ store.resumeCount }}</p><p class="text-[10px] text-gray-500">简历</p></div>
        <div class="rounded bg-gray-50 p-3"><p class="text-lg font-bold text-gray-800">{{ store.applicationCount }}</p><p class="text-[10px] text-gray-500">投递记录</p></div>
        <div class="rounded bg-gray-50 p-3"><p class="text-lg font-bold text-gray-800">{{ (storageStats.totalBytes / 1024).toFixed(1) }} KB</p><p class="text-[10px] text-gray-500">本地数据占用</p></div>
      </div>
      <p class="mt-3 text-[10px] text-gray-400">当前共保存约 {{ storageStats.recordCount }} 条本地记录。</p>
      <div class="mt-3 border-t border-gray-100 pt-3"><p class="text-[10px] font-semibold text-gray-600">存储分类</p><div class="mt-2 grid gap-2 sm:grid-cols-3"><div v-for="(bytes, category) in storageStats.categories" :key="category" class="flex items-center justify-between rounded bg-gray-50 px-2.5 py-2 text-[10px]"><span class="text-gray-500">{{ categoryLabels[category] }}</span><span class="font-medium text-gray-700">{{ formatBytes(bytes) }}</span></div></div></div>
      <p v-if="storageWarning" class="mt-2 flex items-center gap-1 text-[10px] text-orange-700"><AlertTriangle class="h-3 w-3" /> 本地存储接近浏览器限制，建议立即导出备份并清理不需要的版本。</p>
      <div class="mt-3 flex flex-wrap gap-2"><button class="rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50" @click="cleanupAiHistory">清理 AI 对话</button><button class="rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50" @click="cleanupOldVersions">清理旧版本</button></div>
    </section>

    <section class="mb-4 rounded-lg border border-gray-200 bg-white p-4">
      <div class="flex items-start gap-3">
        <div class="rounded-lg bg-teal-50 p-2"><Puzzle class="h-5 w-5 text-teal-700" /></div>
        <div class="min-w-0 flex-1">
          <h2 class="text-sm font-semibold text-gray-800">浏览器插件配对</h2>
          <p class="mt-1 text-xs leading-5 text-gray-500">插件仅在你主动点击后读取当前职位页可见文字。确认保存前不会写入数据；不读取 Cookie、不自动投递。</p>
          <div v-if="extensionPairing" class="mt-3 rounded-md border border-teal-100 bg-teal-50 p-3">
            <p class="text-[10px] text-teal-800">在插件中输入以下一次性配对码（10 分钟内有效）</p>
            <div class="mt-2 flex items-center gap-2"><code class="rounded bg-white px-2 py-1 text-sm font-bold tracking-[0.2em] text-teal-900">{{ extensionPairing.code }}</code><button class="rounded border border-teal-200 p-1.5 text-teal-700 hover:bg-white" aria-label="复制配对码" @click="copyPairingCode"><Copy class="h-3.5 w-3.5" /></button></div>
            <p class="mt-2 text-[10px] text-teal-700">有效至 {{ new Date(extensionPairing.expiresAt).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }) }}</p>
            <button class="mt-3 text-xs text-gray-500 underline hover:text-red-600" @click="revokePairing">撤销此配对码</button>
          </div>
          <button v-else class="mt-3 flex items-center gap-1 rounded-md border border-teal-200 px-3 py-1.5 text-xs text-teal-800 hover:bg-teal-50" @click="generatePairingCode"><RefreshCw class="h-3 w-3" /> 生成插件配对码</button>
        </div>
      </div>
    </section>

    <section class="mb-4 rounded-lg border border-gray-200 bg-white p-4">
      <div class="flex items-start gap-3">
        <div class="rounded-lg bg-blue-50 p-2"><Download class="h-5 w-5 text-blue-600" /></div>
        <div class="min-w-0 flex-1">
          <h2 class="text-sm font-semibold text-gray-800">导出本地备份</h2>
          <p class="mt-1 text-xs text-gray-500">导出 JSON 文件。更换浏览器、清除缓存或使用其他设备前，请先备份。</p>
          <label class="mt-3 flex items-center gap-2 text-xs text-gray-600"><input v-model="includeSecrets" type="checkbox" class="rounded border-gray-300 text-personal-700 focus:ring-personal-500" /> 包含已加密的模型密钥</label>
          <button class="mt-3 flex items-center gap-1 rounded-md bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800" @click="exportBackup"><Download class="h-3 w-3" /> 导出备份</button>
        </div>
      </div>
    </section>

    <section class="mb-4 rounded-lg border border-gray-200 bg-white p-4">
      <div class="flex items-start gap-3">
        <div class="rounded-lg bg-green-50 p-2"><Upload class="h-5 w-5 text-green-600" /></div>
        <div class="min-w-0 flex-1">
          <h2 class="text-sm font-semibold text-gray-800">导入本地备份</h2>
          <p class="mt-1 text-xs text-gray-500">从之前导出的 JSON 备份恢复数据。导入会覆盖同名数据。</p>
          <button class="mt-3 flex items-center gap-1 rounded-md border border-gray-200 px-3 py-1.5 text-xs text-gray-700 hover:bg-gray-50 disabled:opacity-50" :disabled="importing" @click="chooseBackup"><Loader2 v-if="importing" class="h-3 w-3 animate-spin" /><Upload v-else class="h-3 w-3" /> {{ importing ? '导入中...' : '选择备份文件' }}</button>
          <input ref="fileInput" type="file" accept=".json,application/json" class="hidden" @change="importBackup" />
          <p class="mt-2 flex items-start gap-1 text-[10px] text-orange-600"><AlertTriangle class="mt-0.5 h-3 w-3 shrink-0" /> 导入前建议先导出当前数据。</p>
          <p v-if="importError" role="alert" class="mt-2 text-xs text-red-600">{{ importError }}</p>
          <div v-if="importPreview" class="mt-4 border-t border-gray-200 pt-4 text-xs text-gray-700">
            <h3 class="font-semibold text-gray-900">导入预览 · <span class="break-all">{{ importPreview.name }}</span></h3>
            <label v-if="importPreview.includesSecrets" class="mt-3 flex items-center gap-2">
              <input v-model="restoreSecrets" :disabled="importing" type="checkbox" /> 同时覆盖本机的加密模型密钥
            </label>
            <table v-if="changes.length" class="my-3 w-full text-right">
              <caption class="pb-2 text-left text-gray-500">仅列出变化的类别。即使数量相同，内容也会整类替换。</caption>
              <thead><tr><th class="text-left">数据类别</th><th>当前</th><th>恢复后</th></tr></thead>
              <tbody>
                <tr v-for="row in changes" :key="row.key" class="border-t border-gray-100">
                  <th scope="row" class="py-2 text-left font-normal">{{ row.label }}</th>
                  <td>{{ row.current }}</td>
                  <td :class="row.incoming < row.current ? 'font-semibold text-red-700' : 'text-gray-900'">{{ row.incoming || '清空' }}</td>
                </tr>
              </tbody>
            </table>
            <p v-else class="my-3">没有需要覆盖的数据。</p>
            <div class="flex flex-wrap gap-2">
              <button class="rounded bg-personal-700 px-3 py-1.5 text-white disabled:opacity-50" :disabled="importing || !changes.length" @click="confirmImport">确认覆盖导入</button>
              <button class="rounded border border-gray-300 px-3 py-1.5" :disabled="importing" @click="cancelImport">取消</button>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section v-if="store.resumes.length" class="rounded-lg border border-gray-200 bg-white p-4">
      <div class="flex items-start gap-3">
        <div class="rounded-lg bg-purple-50 p-2"><Shield class="h-5 w-5 text-purple-600" /></div>
        <div class="min-w-0 flex-1">
          <h2 class="text-sm font-semibold text-gray-800">脱敏简历导出</h2>
          <p class="mt-1 text-xs text-gray-500">导出前会遮蔽联系方式，便于分享和审阅。</p>
          <div class="mt-3 flex gap-2">
            <select v-model="maskedResumeId" class="min-w-0 flex-1 rounded-md border border-gray-200 px-3 py-1.5 text-xs"><option value="">选择简历</option><option v-for="resume in store.resumes" :key="resume.id" :value="resume.id">{{ resume.title }}</option></select>
            <button class="rounded-md border border-purple-200 px-3 py-1.5 text-xs text-purple-700 hover:bg-purple-50 disabled:opacity-50" :disabled="!maskedResumeId" @click="exportMaskedResume">导出</button>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>
