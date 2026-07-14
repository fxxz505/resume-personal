<script setup lang="ts">
import { computed, ref } from 'vue'
import { useAppStore } from '@/stores/app'
import type { ResumeCustomization } from '@/types'
import {
  ArrowRight, Check, CheckCircle2, CircleAlert, FileText, Loader2, Plus,
  Send, Sparkles, Target, Trash2, Wand2, X,
} from 'lucide-vue-next'

const store = useAppStore()

const showForm = ref(false)
const generating = ref(false)
const form = ref({ sourceResumeId: '', targetCompany: '', targetPosition: '', jobDescription: '' })
const selectedCustomization = ref<ResumeCustomization | null>(null)
const showApplyDialog = ref(false)
const applyTitle = ref('')
const creatingApplicationId = ref<string | null>(null)

const hasResumes = computed(() => store.resumes.length > 0)
const totalMatchedKeywords = computed(() => store.customizations.reduce((total, item) => total + item.matchedKeywords.length, 0))
const averageMatchScore = computed(() => {
  if (!store.customizations.length) return 0
  return Math.round(store.customizations.reduce((total, item) => total + item.matchScore, 0) / store.customizations.length)
})

function getResumeTitle(id?: string) {
  return store.resumes.find((resume) => resume.id === id)?.title || '源简历已删除'
}

function applicationCount(customization: ResumeCustomization) {
  if (!customization.appliedResumeId) return 0
  return store.applications.filter((application) => application.resumeId === customization.appliedResumeId).length
}

async function submitGenerate() {
  if (!form.value.sourceResumeId || !form.value.targetCompany || !form.value.targetPosition || !form.value.jobDescription) return
  generating.value = true
  try {
    await store.generateCustomization(form.value.sourceResumeId, form.value.targetCompany, form.value.targetPosition, form.value.jobDescription)
    showForm.value = false
    form.value = { sourceResumeId: '', targetCompany: '', targetPosition: '', jobDescription: '' }
  } finally {
    generating.value = false
  }
}

function viewDetail(customization: ResumeCustomization) {
  selectedCustomization.value = customization
}

function openApplyDialog(customization: ResumeCustomization) {
  selectedCustomization.value = customization
  applyTitle.value = `${customization.targetCompany}-${customization.targetPosition}-定制版`
  showApplyDialog.value = true
}

async function confirmApply() {
  if (!selectedCustomization.value || !applyTitle.value.trim()) return
  try {
    await store.applyCustomizationAsResume(selectedCustomization.value.id, applyTitle.value.trim())
    showApplyDialog.value = false
    selectedCustomization.value = null
  } catch {
    // Store displays the error message.
  }
}

async function createApplication(customization: ResumeCustomization) {
  creatingApplicationId.value = customization.id
  try {
    await store.createApplicationFromCustomization(customization.id)
  } finally {
    creatingApplicationId.value = null
  }
}

function matchTone(score: number) {
  if (score >= 70) return 'bg-emerald-50 text-emerald-700 ring-emerald-200'
  if (score >= 40) return 'bg-amber-50 text-amber-700 ring-amber-200'
  return 'bg-rose-50 text-rose-700 ring-rose-200'
}
</script>

<template>
  <div class="workflow-page mx-auto max-w-7xl space-y-5 p-4 sm:p-6">
    <section class="overflow-hidden rounded-2xl bg-slate-950 px-5 py-6 text-white shadow-sm sm:px-7 sm:py-8">
      <div class="flex flex-col gap-6 lg:flex-row lg:items-end lg:justify-between">
        <div class="max-w-2xl">
          <div class="mb-3 flex items-center gap-2 text-xs font-semibold tracking-[0.18em] text-cyan-300">
            <Wand2 class="h-4 w-4" /> RESUME STUDIO
          </div>
          <h1 class="text-2xl font-bold tracking-tight sm:text-3xl">简历定制化引擎</h1>
          <p class="mt-3 text-sm leading-6 text-slate-300">将源简历和岗位 JD 组合为可追踪的专属版本。先确认匹配，再保存或创建手动投递记录。</p>
        </div>
        <button class="inline-flex items-center justify-center gap-2 rounded-xl bg-cyan-400 px-4 py-2.5 text-sm font-semibold text-slate-950 transition hover:bg-cyan-300 disabled:cursor-not-allowed disabled:bg-slate-600 disabled:text-slate-300" :disabled="!hasResumes" @click="showForm = true">
          <Sparkles class="h-4 w-4" /> 新建定制
        </button>
      </div>
      <div class="mt-7 grid grid-cols-2 gap-px overflow-hidden rounded-xl bg-slate-700 sm:grid-cols-4">
        <div class="bg-slate-900/80 p-3"><p class="text-xs text-slate-400">定制版本</p><p class="mt-1 text-xl font-semibold">{{ store.customizations.length }}</p></div>
        <div class="bg-slate-900/80 p-3"><p class="text-xs text-slate-400">平均匹配度</p><p class="mt-1 text-xl font-semibold">{{ averageMatchScore }}%</p></div>
        <div class="bg-slate-900/80 p-3"><p class="text-xs text-slate-400">已匹配关键词</p><p class="mt-1 text-xl font-semibold">{{ totalMatchedKeywords }}</p></div>
        <div class="bg-slate-900/80 p-3"><p class="text-xs text-slate-400">可用源简历</p><p class="mt-1 text-xl font-semibold">{{ store.resumes.length }}</p></div>
      </div>
    </section>

    <section class="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
      <div class="flex items-center gap-3">
        <div class="flex h-9 w-9 items-center justify-center rounded-lg bg-cyan-50 text-cyan-700"><Target class="h-5 w-5" /></div>
        <div><h2 class="font-semibold text-slate-900">定制流程</h2><p class="text-xs text-slate-500">每一步都保留在本地，投递需要你手动确认。</p></div>
      </div>
      <div class="mt-5 grid gap-4 md:grid-cols-3">
        <div class="flex gap-3"><span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-slate-900 text-xs font-bold text-white">1</span><div><p class="text-sm font-medium text-slate-800">选择源简历与岗位 JD</p><p class="mt-1 text-xs leading-5 text-slate-500">提供公司、岗位和完整职责要求。</p></div></div>
        <div class="flex gap-3"><span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-slate-900 text-xs font-bold text-white">2</span><div><p class="text-sm font-medium text-slate-800">检查关键词与摘要</p><p class="mt-1 text-xs leading-5 text-slate-500">确认匹配、缺失关键词和定制摘要。</p></div></div>
        <div class="flex gap-3"><span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-slate-900 text-xs font-bold text-white">3</span><div><p class="text-sm font-medium text-slate-800">保存或创建投递</p><p class="mt-1 text-xs leading-5 text-slate-500">生成独立版本，便于后续 A/B 统计。</p></div></div>
      </div>
    </section>

    <div v-if="store.loading.customization" class="flex min-h-72 items-center justify-center rounded-2xl border border-slate-200 bg-white"><Loader2 class="h-7 w-7 animate-spin text-cyan-600" /></div>

    <section v-else-if="store.customizations.length === 0" class="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-14 text-center shadow-sm">
      <div class="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-cyan-50 text-cyan-700"><Wand2 class="h-7 w-7" /></div>
      <h2 class="mt-5 text-lg font-semibold text-slate-900">从一个岗位开始定制</h2>
      <p class="mx-auto mt-2 max-w-md text-sm leading-6 text-slate-500">粘贴 JD 后生成关键词匹配、定制摘要和求职信草稿；不会自动投递或同步外部平台。</p>
      <button class="mt-6 inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-slate-700 disabled:cursor-not-allowed disabled:bg-slate-300" :disabled="!hasResumes" @click="showForm = true"><Plus class="h-4 w-4" /> 创建第一份定制简历</button>
      <p v-if="!hasResumes" class="mt-3 text-xs text-amber-700">请先在工作台创建或导入一份源简历。</p>
    </section>

    <section v-else class="space-y-4">
      <div class="flex items-end justify-between"><div><h2 class="text-lg font-semibold text-slate-900">定制记录</h2><p class="mt-1 text-sm text-slate-500">点击卡片查看摘要、关键词和求职信。</p></div><span class="text-xs text-slate-400">按创建时间排序</span></div>
      <div class="grid gap-4 xl:grid-cols-2">
        <article v-for="customization in store.customizations" :key="customization.id" class="group rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:-translate-y-0.5 hover:border-cyan-300 hover:shadow-md">
          <div class="flex items-start justify-between gap-4">
            <button class="min-w-0 text-left" @click="viewDetail(customization)"><p class="truncate text-base font-semibold text-slate-900">{{ customization.targetCompany }} <span class="text-slate-300">/</span> {{ customization.targetPosition }}</p><p class="mt-1 text-xs text-slate-500">源简历：{{ getResumeTitle(customization.sourceResumeId) }}</p></button>
            <span class="shrink-0 rounded-full px-2.5 py-1 text-xs font-semibold ring-1" :class="matchTone(customization.matchScore)">{{ customization.matchScore }}% 匹配</span>
          </div>
          <p class="mt-4 line-clamp-2 text-sm leading-6 text-slate-600">{{ customization.customizedSummary || '尚未生成定制摘要。' }}</p>
          <div class="mt-4 grid grid-cols-2 gap-3 border-y border-slate-100 py-3 text-xs"><div><p class="text-slate-400">已匹配</p><p class="mt-1 font-semibold text-emerald-700">{{ customization.matchedKeywords.length }} 个关键词</p></div><div><p class="text-slate-400">关联投递</p><p class="mt-1 font-semibold text-slate-700">{{ applicationCount(customization) }} 条记录</p></div></div>
          <div class="mt-4 flex flex-wrap gap-1.5"><span v-for="keyword in customization.matchedKeywords.slice(0, 5)" :key="keyword" class="rounded-md bg-emerald-50 px-2 py-1 text-xs text-emerald-700">{{ keyword }}</span><span v-if="customization.missingKeywords.length" class="rounded-md bg-rose-50 px-2 py-1 text-xs text-rose-700">缺 {{ customization.missingKeywords.length }} 项</span></div>
          <div class="mt-5 flex flex-wrap gap-2"><button class="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50" @click="viewDetail(customization)">查看详情 <ArrowRight class="h-3.5 w-3.5" /></button><button class="inline-flex items-center gap-1.5 rounded-lg bg-cyan-50 px-3 py-2 text-xs font-medium text-cyan-800 hover:bg-cyan-100" @click="openApplyDialog(customization)"><FileText class="h-3.5 w-3.5" /> 保存版本</button><button class="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3 py-2 text-xs font-medium text-white hover:bg-slate-700 disabled:opacity-60" :disabled="creatingApplicationId === customization.id" @click="createApplication(customization)"><Loader2 v-if="creatingApplicationId === customization.id" class="h-3.5 w-3.5 animate-spin" /><Send v-else class="h-3.5 w-3.5" /> 创建投递</button><button class="ml-auto rounded-lg p-2 text-slate-400 hover:bg-rose-50 hover:text-rose-600" aria-label="删除定制记录" @click="store.deleteCustomization(customization.id)"><Trash2 class="h-4 w-4" /></button></div>
        </article>
      </div>
    </section>

    <teleport to="body"><div v-if="showForm" class="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/45 p-4" @click.self="showForm = false"><div class="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white p-6 shadow-2xl"><div class="flex items-start justify-between"><div><p class="text-xs font-semibold tracking-wider text-cyan-700">NEW CUSTOMIZATION</p><h2 class="mt-1 text-xl font-bold text-slate-900">生成定制化简历</h2><p class="mt-1 text-sm text-slate-500">先生成草稿，再决定是否保存为独立简历。</p></div><button class="rounded-lg p-2 text-slate-400 hover:bg-slate-100" aria-label="关闭" @click="showForm = false"><X class="h-5 w-5" /></button></div><div class="mt-6 space-y-4"><label class="block"><span class="mb-1.5 block text-sm font-medium text-slate-700">源简历 <b class="text-rose-600">*</b></span><select v-model="form.sourceResumeId" class="w-full rounded-xl border border-slate-200 bg-white px-3 py-2.5 text-sm outline-none focus:border-cyan-500 focus:ring-2 focus:ring-cyan-100"><option value="">请选择简历</option><option v-for="resume in store.resumes" :key="resume.id" :value="resume.id">{{ resume.title }}</option></select></label><div class="grid gap-4 sm:grid-cols-2"><label><span class="mb-1.5 block text-sm font-medium text-slate-700">目标公司 <b class="text-rose-600">*</b></span><input v-model="form.targetCompany" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-cyan-500 focus:ring-2 focus:ring-cyan-100" placeholder="例如：字节跳动" /></label><label><span class="mb-1.5 block text-sm font-medium text-slate-700">目标岗位 <b class="text-rose-600">*</b></span><input v-model="form.targetPosition" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-cyan-500 focus:ring-2 focus:ring-cyan-100" placeholder="例如：前端工程师" /></label></div><label class="block"><span class="mb-1.5 block text-sm font-medium text-slate-700">岗位 JD <b class="text-rose-600">*</b></span><textarea v-model="form.jobDescription" class="h-48 w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm leading-6 outline-none focus:border-cyan-500 focus:ring-2 focus:ring-cyan-100" placeholder="粘贴岗位职责、任职要求和优先条件…"></textarea></label></div><div class="mt-6 flex flex-col-reverse gap-3 sm:flex-row sm:justify-end"><button class="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-medium text-slate-600 hover:bg-slate-50" @click="showForm = false">取消</button><button class="inline-flex items-center justify-center gap-2 rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-700 disabled:cursor-not-allowed disabled:bg-slate-300" :disabled="generating || !form.sourceResumeId || !form.targetCompany || !form.targetPosition || !form.jobDescription" @click="submitGenerate"><Loader2 v-if="generating" class="h-4 w-4 animate-spin" /><Sparkles v-else class="h-4 w-4" />{{ generating ? '正在生成…' : '生成定制草稿' }}</button></div></div></div></teleport>

    <teleport to="body"><div v-if="selectedCustomization && !showApplyDialog" class="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/45 p-4" @click.self="selectedCustomization = null"><div class="max-h-[90vh] w-full max-w-3xl overflow-y-auto rounded-2xl bg-white p-6 shadow-2xl"><div class="flex items-start justify-between gap-4"><div><p class="text-xs font-semibold tracking-wider text-cyan-700">CUSTOMIZED RESUME</p><h2 class="mt-1 text-xl font-bold text-slate-900">{{ selectedCustomization.targetCompany }} / {{ selectedCustomization.targetPosition }}</h2><p class="mt-1 text-sm text-slate-500">{{ getResumeTitle(selectedCustomization.sourceResumeId) }} · {{ new Date(selectedCustomization.createdAt).toLocaleString('zh-CN') }}</p></div><button class="rounded-lg p-2 text-slate-400 hover:bg-slate-100" aria-label="关闭" @click="selectedCustomization = null"><X class="h-5 w-5" /></button></div><div class="mt-6 grid gap-4 sm:grid-cols-[1.35fr_0.65fr]"><section class="rounded-xl bg-slate-50 p-4"><p class="text-xs font-semibold text-slate-500">定制摘要</p><p class="mt-2 text-sm leading-6 text-slate-700">{{ selectedCustomization.customizedSummary || '未生成摘要' }}</p></section><section class="rounded-xl border border-cyan-100 bg-cyan-50 p-4"><p class="text-xs font-semibold text-cyan-700">JD 匹配度</p><p class="mt-1 text-3xl font-bold text-cyan-900">{{ selectedCustomization.matchScore }}%</p><p class="mt-1 text-xs text-cyan-700">用于辅助判断，不代表投递结果。</p></section></div><div class="mt-5 grid gap-4 sm:grid-cols-2"><section><p class="mb-2 flex items-center gap-1.5 text-sm font-semibold text-emerald-800"><CheckCircle2 class="h-4 w-4" /> 已匹配关键词</p><div class="flex flex-wrap gap-1.5"><span v-for="keyword in selectedCustomization.matchedKeywords" :key="keyword" class="rounded-md bg-emerald-50 px-2 py-1 text-xs text-emerald-700">{{ keyword }}</span><span v-if="!selectedCustomization.matchedKeywords.length" class="text-xs text-slate-400">暂无</span></div></section><section><p class="mb-2 flex items-center gap-1.5 text-sm font-semibold text-rose-800"><CircleAlert class="h-4 w-4" /> 需补充关键词</p><div class="flex flex-wrap gap-1.5"><span v-for="keyword in selectedCustomization.missingKeywords" :key="keyword" class="rounded-md bg-rose-50 px-2 py-1 text-xs text-rose-700">{{ keyword }}</span><span v-if="!selectedCustomization.missingKeywords.length" class="text-xs text-slate-400">暂无</span></div></section></div><section v-if="selectedCustomization.coverLetter" class="mt-5"><p class="mb-2 text-sm font-semibold text-slate-800">求职信草稿</p><pre class="max-h-60 overflow-y-auto whitespace-pre-wrap rounded-xl border border-slate-200 bg-slate-50 p-4 text-sm leading-6 text-slate-700">{{ selectedCustomization.coverLetter }}</pre></section><div class="mt-6 flex flex-wrap gap-2 border-t border-slate-100 pt-5"><button class="inline-flex items-center gap-1.5 rounded-xl bg-cyan-50 px-3.5 py-2.5 text-sm font-medium text-cyan-800 hover:bg-cyan-100" @click="openApplyDialog(selectedCustomization)"><Check class="h-4 w-4" /> 保存为独立简历</button><button class="inline-flex items-center gap-1.5 rounded-xl bg-slate-900 px-3.5 py-2.5 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-60" :disabled="creatingApplicationId === selectedCustomization.id" @click="createApplication(selectedCustomization)"><Loader2 v-if="creatingApplicationId === selectedCustomization.id" class="h-4 w-4 animate-spin" /><Send v-else class="h-4 w-4" /> 创建手动投递</button></div></div></div></teleport>

    <teleport to="body"><div v-if="showApplyDialog" class="fixed inset-0 z-[60] flex items-center justify-center bg-slate-950/45 p-4" @click.self="showApplyDialog = false"><div class="w-full max-w-md rounded-2xl bg-white p-6 shadow-2xl"><div class="flex items-center gap-3"><div class="flex h-10 w-10 items-center justify-center rounded-xl bg-cyan-50 text-cyan-700"><FileText class="h-5 w-5" /></div><div><h2 class="font-semibold text-slate-900">保存为独立简历</h2><p class="text-xs text-slate-500">原始简历不会被覆盖。</p></div></div><label class="mt-5 block"><span class="mb-1.5 block text-sm font-medium text-slate-700">版本名称</span><input v-model="applyTitle" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-cyan-500 focus:ring-2 focus:ring-cyan-100" /></label><div class="mt-6 flex justify-end gap-3"><button class="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-medium text-slate-600 hover:bg-slate-50" @click="showApplyDialog = false">取消</button><button class="rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-700 disabled:opacity-50" :disabled="!applyTitle.trim()" @click="confirmApply">确认保存</button></div></div></div></teleport>
  </div>
</template>

<style scoped>
.workflow-page > section { border-radius: 0.5rem; box-shadow: none; }
.workflow-page > section:first-child { background: #fff; border: 1px solid #e5e7eb; color: #111827; }
.workflow-page > section:first-child h1 { color: #111827 !important; }
.workflow-page > section:first-child p { color: #6b7280 !important; }
.workflow-page > section:first-child button { background: #0f766e !important; color: #fff !important; }
.workflow-page > section:first-child [class*='bg-slate-900'],
.workflow-page > section:first-child [class*='bg-slate-700'] { background: #f9fafb !important; }
.workflow-page > section:first-child [class*='text-slate-400'] { color: #6b7280 !important; }
.workflow-page [class*='text-cyan'] { color: #0f766e !important; }
.workflow-page [class*='bg-cyan'] { background-color: #f0fdfa; }
.workflow-page [class*='border-cyan'] { border-color: #99f6e4; }
</style>
