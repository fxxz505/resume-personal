<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import KeywordReview from '@/components/KeywordReview.vue'
import { kanbanStatusConfig } from '@/constants/kanbanConfig'
import { useRoute } from 'vue-router'
import { ArrowRight, FileText, Trash2 } from 'lucide-vue-next'
import { useAppStore } from '@/stores/app'
import type { ResumeCustomization } from '@/types'
import { compareContent } from '@/utils/versionDiff'
import { findUnverifiedResumeClaims } from '@/utils/aiReview'

const store = useAppStore()
const route = useRoute()
const mode = ref<'local' | 'ai'>('local')
const sourceId = ref('')
const company = ref('')
const position = ref('')
const jd = ref('')
const jobId = ref('')
const job = computed(() => store.jobs.find(row => row.id === jobId.value))
const selected = ref('')
const draft = computed(() => store.customizations.find(item => item.id === selected.value))
const source = computed(() => store.resumes.find(row => row.id === draft.value?.sourceResumeId))
const saved = computed(() => store.resumes.find(row => row.id === draft.value?.appliedResumeId))
const title = ref('')
const summary = ref('')
const verified = ref(false)
const busy = ref(false)
const error = ref('')
const original = computed(() => draft.value?.originalSummary ?? source.value?.content.basicInfo.summary ?? '')
const risks = computed(() => findUnverifiedResumeClaims(original.value, summary.value))
const changes = computed(() => {
  if (!source.value || !draft.value) return []
  const content = draft.value.customizedContent
  return compareContent(source.value.content, saved.value?.content ?? { ...content, basicInfo: { ...content.basicInfo, summary: summary.value } })
})
const linked = computed(() => store.applications.filter(row => draft.value && (row.customizationId === draft.value.id ||
  (draft.value.jobId && row.jobId === draft.value.jobId) || (draft.value.appliedResumeId && row.resumeId === draft.value.appliedResumeId))))
watch(summary, () => { verified.value = false })
watch(() => store.resumes, rows => {
  if (!sourceId.value) sourceId.value = store.currentResume?.id || rows[0]?.id || ''
}, { immediate: true })
watch(() => store.jobs.find(row => row.id === route.query.jobId), row => {
  if (!row) return
  jobId.value = row.id
  company.value = row.company
  position.value = row.position
  jd.value = row.jobDescription || ''
}, { immediate: true })

function review(item: ResumeCustomization) {
  selected.value = item.id
  title.value = `${item.targetCompany} · ${item.targetPosition}`
  summary.value = item.customizedSummary || item.customizedContent.basicInfo.summary || ''
  verified.value = false
  error.value = ''
  document.querySelector('main')?.scrollTo(0, 0)
}
async function run(task: () => Promise<void>) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try { await task() }
  catch (e) { error.value = e instanceof Error ? e.message : '操作失败，请重试' }
  finally { busy.value = false }
}
function submitGenerate() {
  return run(async () => {
    const id = job.value?.company === company.value && job.value.position === position.value ? jobId.value : undefined
    review(await store.generateCustomization(sourceId.value, company.value.trim(), position.value.trim(), jd.value.trim(), mode.value, id))
  })
}
function save(item: ResumeCustomization) {
  return run(async () => { await store.applyCustomizationAsResume(item.id, title.value.trim(), summary.value.trim()) })
}
function track(item: ResumeCustomization) {
  return run(async () => { await store.createApplicationFromCustomization(item.id) })
}
function remove(item: ResumeCustomization) {
  if (!window.confirm('删除这条定制记录？已保存的简历和投递记录会保留。')) return
  if (selected.value === item.id) selected.value = ''
  void store.deleteCustomization(item.id)
}
</script>

<template>
  <div class="tailor mx-auto max-w-4xl p-4 sm:p-8">
    <header class="flex items-center justify-between gap-3">
      <h1 class="text-2xl font-semibold tracking-tight">岗位定制</h1>
      <button v-if="draft" :disabled="busy" @click="selected = ''; error = ''">返回定制列表</button>
      <router-link v-else to="/favorites">从职位收藏选择 →</router-link>
    </header>
    <p v-if="error" role="alert" class="my-4 text-rose-700">{{ error }}</p>
    <template v-if="draft">
      <h2>{{ draft.targetCompany }} · {{ draft.targetPosition }}</h2>
      <details><summary>查看职位描述</summary><p class="whitespace-pre-wrap">{{ draft.jobDescription }}</p></details>
      <p class="mt-5 text-slate-500">{{ draft.mode === 'local' ? '本地关键词覆盖' : 'AI 估算匹配度' }} · {{ draft.matchedKeywords.length + draft.missingKeywords.length ? `${draft.matchScore}%` : '未识别关键词' }} · 仅供参考</p>
      <div class="mt-3 grid gap-4 sm:grid-cols-2">
        <div><strong>已有依据</strong><p class="text-emerald-700">{{ draft.matchedKeywords.join('、') || '暂无' }}</p></div>
        <div><strong>待核对 · 未自动添加</strong><p class="text-amber-800">{{ draft.missingKeywords.join('、') || '暂无' }}</p></div>
      </div>
      <KeywordReview :key="draft.id" :draft="draft" :editable="!saved" :summary="summary"
        @saved="draft.keywordActions = $event" @append="summary = [summary.trim(), $event].filter(Boolean).join('\n')" />
      <details v-if="draft.coverLetter"><summary>求职信草稿</summary><p class="whitespace-pre-wrap">{{ draft.coverLetter }}</p></details>
      <template v-if="!saved">
        <h2>核对独立版本</h2>
        <p v-if="draft.appliedResumeId" class="text-amber-800">原定制版已删除。可以从生成时的草稿重新保存。</p>
        <label>版本名称<input v-model="title" maxlength="150"></label>
        <label>定制简介<textarea v-model="summary" rows="4" /></label>
        <button v-if="summary !== original" @click="summary = original">保留原文</button>
        <button v-if="summary !== draft.customizedSummary" @click="summary = draft.customizedSummary">恢复建议</button>
        <label v-if="risks.length" class="text-amber-800"><input v-model="verified" type="checkbox"> 已核对新增事实：{{ risks.map(risk => risk.value).join('、') }}</label>
      </template>
      <h2>与源简历的差异 · {{ changes.length }}</h2>
      <p class="text-slate-500">{{ source ? `对比当前保存的「${source.title}」` : '源简历已删除，无法对比' }}</p>
      <p v-if="source && !changes.length">正文相同，可在独立版本中继续编辑。</p>
      <div v-for="change in changes" :key="change.label" class="border-b py-3">
        <strong>{{ change.label }}</strong>
        <div class="mt-1 grid gap-2 sm:grid-cols-2">
          <div class="bg-slate-100 p-2 text-slate-600">原文 · {{ change.current || '无' }}</div>
          <div class="bg-emerald-50 p-2 text-emerald-900">定制 · {{ change.target || '无' }}</div>
        </div>
      </div>
      <button v-if="!saved" class="primary mt-5" :disabled="busy || !title.trim() || (!!risks.length && !verified)" @click="save(draft)">确认保存独立版本</button>
      <template v-else>
        <h2>已保存 · {{ saved.title }}</h2>
        <div class="flex flex-wrap items-center gap-4">
          <router-link :to="{ name: 'workspace', query: { resumeId: saved.id } }">编辑定制版 →</router-link>
          <button v-if="!linked.length" class="primary" :disabled="busy" @click="track(draft)">加入待投递</button>

        </div>
        <p class="mt-3 text-slate-500">仅在本地记录。实际投递后，请在投递管理中更新状态。</p>
      </template>
      <section v-if="linked.length">
        <h2>查看投递记录（{{ linked.length }}）</h2>
        <router-link v-for="row in linked" :key="row.id" :to="{ name: 'tracking', query: { applicationId: row.id } }" class="flex justify-between gap-3 border-b py-3">
          <span>{{ row.company }} · {{ row.position }}<small class="block text-slate-500">{{ row.submittedResume?.title || store.resumes.find(resume => resume.id === row.resumeId)?.title || '未关联简历' }}</small></span>
          <span class="shrink-0">{{ kanbanStatusConfig[row.currentStatus]?.title }} →</span>
        </router-link>
      </section>
    </template>
    <template v-else>
      <form v-if="store.resumes.length" @submit.prevent="submitGenerate">
        <fieldset :disabled="busy">
          <label>源简历 · 使用最近保存的正文<select v-model="sourceId" required><option v-for="row in store.resumes" :key="row.id" :value="row.id">{{ row.title }}</option></select></label>
          <div class="grid gap-x-4 sm:grid-cols-2">
            <label>目标公司<input v-model="company" required maxlength="100"></label>
            <label>目标岗位<input v-model="position" required maxlength="100"></label>
          </div>
          <label>职位描述<textarea v-model="jd" required rows="5" maxlength="12000" placeholder="粘贴岗位职责和技能要求" /></label>
          <div class="flex flex-wrap gap-5">
            <label><input v-model="mode" type="radio" value="local"> 本地整理</label>
            <label><input v-model="mode" type="radio" value="ai"> AI 改写简介</label>
          </div>
          <p class="mb-4 text-slate-500">{{ mode === 'local' ? '按关键词将相关技能和项目排在前面，不新增经历，也不发送数据。' : '将向已配置的模型发送简历摘要和岗位信息，生成简介与求职信草稿。' }}</p>
          <button class="primary" :disabled="!sourceId || !company.trim() || !position.trim() || !jd.trim()">{{ busy ? '生成中…' : '生成定制草稿' }} <ArrowRight class="inline h-4 w-4" /></button>
        </fieldset>
      </form>
      <router-link v-else class="mt-6 block" to="/workspace">先创建或导入简历 →</router-link>
      <h2>定制记录 · {{ store.customizations.length }}</h2>
      <div v-for="item in store.customizations" :key="item.id" class="flex items-center gap-3 border-b py-3">
        <FileText class="h-5 w-5 shrink-0 text-slate-400" />
        <button class="min-w-0 flex-1 text-left" :disabled="busy" @click="review(item)">
          <strong>{{ item.targetCompany }} · {{ item.targetPosition }}</strong>
          <span class="block text-xs text-slate-500">{{ new Date(item.createdAt).toLocaleDateString() }} · {{ item.appliedResumeId ? store.resumes.some(row => row.id === item.appliedResumeId) ? '已保存' : '版本已删除' : '待核对' }}</span>
        </button>
        <button aria-label="删除定制记录" :disabled="busy" @click="remove(item)"><Trash2 class="h-4 w-4" /></button>
      </div>
    </template>
  </div>
</template>

<style scoped>
.tailor { color: #1e293b; font-size: 14px; line-height: 1.7; overflow-wrap: anywhere; }
h2 { margin: 28px 0 10px; font-size: 18px; font-weight: 600; }
label { display: block; margin: 16px 0 6px; font-weight: 500; }
input:not([type]), select, textarea { display: block; width: 100%; padding: 9px 12px; margin-top: 5px; border: 1px solid #cbd5e1; border-radius: 8px; background: white; font-weight: 400; }
fieldset { min-width: 0; }
summary, a, button { cursor: pointer; color: #0f766e; font-weight: 500; }
details { margin: 12px 0; }
button { padding: 8px; }
.primary { color: white; background: #115e59; padding: 10px 18px; border-radius: 8px; }
button:hover, a:hover { text-decoration: underline; }
button:disabled { opacity: .55; cursor: default; }
</style>
