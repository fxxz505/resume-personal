<script setup lang="ts">
import { computed, ref } from 'vue'
import { useAppStore } from '@/stores/app'
import type { ABTestVariant } from '@/types'
import { getVariantMetrics } from '@/utils/abTestMetrics'
import { BarChart3, FlaskConical, Loader2, Plus, RefreshCw, Sparkles, Target, Trash2, Trophy, X } from 'lucide-vue-next'

const store = useAppStore()
const showForm = ref(false)
const syncingTestId = ref<string | null>(null)
const form = ref({
  testName: '', baseResumeId: '',
  variantA: { resumeId: '', label: 'A 版本', changes: '' },
  variantB: { resumeId: '', label: 'B 版本', changes: '' },
})

const hasResumes = computed(() => store.resumes.length > 1)
const completedTests = computed(() => store.abTests.filter((test) => test.winner && test.winner !== 'inconclusive').length)
const totalSamples = computed(() => store.abTests.reduce((total, test) => total + test.stats.a.sent + test.stats.b.sent, 0))

function getResumeTitle(id: string) {
  return store.resumes.find((resume) => resume.id === id)?.title || '简历已删除'
}

function metrics(test: ABTestVariant, key: 'a' | 'b') {
  return getVariantMetrics(test.stats[key])
}

function completion(test: ABTestVariant, key: 'a' | 'b') {
  return Math.min(100, Math.round((test.stats[key].sent / 10) * 100))
}

function conclusion(test: ABTestVariant) {
  if (test.winner === 'A' || test.winner === 'B') return `${test.winner} 版本的面试率领先至少 5 个百分点，可作为下一轮主版本。`
  if (test.winner === 'inconclusive') return '样本已满足要求，但两组面试率差异不足 5 个百分点，建议继续采样。'
  return `每个版本至少需 10 条投递记录；当前 A ${test.stats.a.sent} / B ${test.stats.b.sent}。`
}

async function submitCreate() {
  if (!form.value.testName || !form.value.variantA.resumeId || !form.value.variantB.resumeId || form.value.variantA.resumeId === form.value.variantB.resumeId) return
  try {
    await store.createABTest({ testName: form.value.testName, baseResumeId: form.value.baseResumeId, variantA: form.value.variantA, variantB: form.value.variantB })
    showForm.value = false
    form.value = { testName: '', baseResumeId: '', variantA: { resumeId: '', label: 'A 版本', changes: '' }, variantB: { resumeId: '', label: 'B 版本', changes: '' } }
  } catch {
    // Store displays the error message.
  }
}

async function syncFromApplications(test: ABTestVariant) {
  syncingTestId.value = test.id
  try {
    await store.syncABTestFromApplications(test.id)
  } finally {
    syncingTestId.value = null
  }
}

async function record(test: ABTestVariant, variant: 'A' | 'B', event: 'sent' | 'viewed' | 'interviewed' | 'offered') {
  await store.recordABTestResult(test.id, variant, event)
}
</script>

<template>
  <div class="workflow-page mx-auto max-w-7xl space-y-5 p-4 sm:p-6">
    <section class="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-7">
      <div class="flex flex-col gap-5 lg:flex-row lg:items-end lg:justify-between">
        <div><div class="flex items-center gap-2 text-xs font-semibold tracking-[0.16em] text-violet-700"><FlaskConical class="h-4 w-4" /> RESUME EXPERIMENTS</div><h1 class="mt-2 text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">简历 A/B 测试</h1><p class="mt-2 max-w-2xl text-sm leading-6 text-slate-500">比较两份独立简历的投递转化。数据只来自你手动维护的投递记录，不会抓取或同步外部招聘平台。</p></div>
        <button class="inline-flex items-center justify-center gap-2 rounded-xl bg-violet-700 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-violet-800 disabled:cursor-not-allowed disabled:bg-slate-300" :disabled="!hasResumes" @click="showForm = true"><Plus class="h-4 w-4" /> 新建测试</button>
      </div>
      <div class="mt-7 grid grid-cols-2 gap-3 sm:grid-cols-4"><div class="rounded-xl bg-violet-50 p-3"><p class="text-xs text-violet-700">进行中</p><p class="mt-1 text-2xl font-semibold text-violet-950">{{ store.abTests.length }}</p></div><div class="rounded-xl bg-emerald-50 p-3"><p class="text-xs text-emerald-700">已有结论</p><p class="mt-1 text-2xl font-semibold text-emerald-950">{{ completedTests }}</p></div><div class="rounded-xl bg-amber-50 p-3"><p class="text-xs text-amber-700">累计样本</p><p class="mt-1 text-2xl font-semibold text-amber-950">{{ totalSamples }}</p></div><div class="rounded-xl bg-slate-100 p-3"><p class="text-xs text-slate-500">判定门槛</p><p class="mt-1 text-lg font-semibold text-slate-900">每组 10 条</p></div></div>
    </section>

    <section class="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"><div class="flex items-center gap-3"><div class="flex h-9 w-9 items-center justify-center rounded-lg bg-violet-50 text-violet-700"><BarChart3 class="h-5 w-5" /></div><div><h2 class="font-semibold text-slate-900">转化漏斗</h2><p class="text-xs text-slate-500">系统按两份简历关联的投递状态统计：投递 → 查看 → 面试 → Offer。</p></div></div><div class="mt-5 grid gap-4 md:grid-cols-3"><div class="flex gap-3"><span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-violet-700 text-xs font-bold text-white">1</span><p class="text-sm leading-5 text-slate-600"><b class="text-slate-900">创建两份不同版本</b><br>定制化引擎保存的版本可直接参与测试。</p></div><div class="flex gap-3"><span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-violet-700 text-xs font-bold text-white">2</span><p class="text-sm leading-5 text-slate-600"><b class="text-slate-900">投递时关联版本</b><br>从投递管理更新状态后，点击同步即可更新数据。</p></div><div class="flex gap-3"><span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-violet-700 text-xs font-bold text-white">3</span><p class="text-sm leading-5 text-slate-600"><b class="text-slate-900">达到样本再判断</b><br>每组至少 10 条、面试率差异至少 5 个百分点。</p></div></div></section>

    <div v-if="store.loading.abTest" class="flex min-h-72 items-center justify-center rounded-2xl border border-slate-200 bg-white"><Loader2 class="h-7 w-7 animate-spin text-violet-700" /></div>
    <section v-else-if="store.abTests.length === 0" class="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-14 text-center shadow-sm"><div class="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-violet-50 text-violet-700"><FlaskConical class="h-7 w-7" /></div><h2 class="mt-5 text-lg font-semibold text-slate-900">开始比较两个简历版本</h2><p class="mx-auto mt-2 max-w-lg text-sm leading-6 text-slate-500">选取两份不同简历，持续记录手动投递结果。样本不足时系统只展示趋势，不会给出胜者结论。</p><button class="mt-6 inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-700 disabled:cursor-not-allowed disabled:bg-slate-300" :disabled="!hasResumes" @click="showForm = true"><Sparkles class="h-4 w-4" /> 创建第一组测试</button><p v-if="!hasResumes" class="mt-3 text-xs text-amber-700">至少需要两份不同简历才能创建测试。</p></section>

    <section v-else class="space-y-4"><div class="flex items-end justify-between"><div><h2 class="text-lg font-semibold text-slate-900">测试工作区</h2><p class="mt-1 text-sm text-slate-500">同步会覆盖手动统计值，以投递管理记录为准。</p></div></div><article v-for="test in store.abTests" :key="test.id" class="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm"><div class="flex flex-col gap-4 border-b border-slate-100 p-5 lg:flex-row lg:items-start lg:justify-between"><div><div class="flex flex-wrap items-center gap-2"><h3 class="text-lg font-semibold text-slate-900">{{ test.testName }}</h3><span v-if="test.winner === 'A' || test.winner === 'B'" class="inline-flex items-center gap-1 rounded-full bg-amber-100 px-2.5 py-1 text-xs font-semibold text-amber-800"><Trophy class="h-3.5 w-3.5" /> {{ test.winner }} 版本领先</span><span v-else-if="test.winner === 'inconclusive'" class="rounded-full bg-slate-100 px-2.5 py-1 text-xs font-semibold text-slate-600">差异不显著</span><span v-else class="rounded-full bg-violet-50 px-2.5 py-1 text-xs font-semibold text-violet-700">采样中</span></div><p class="mt-2 text-sm text-slate-500">{{ conclusion(test) }}</p></div><div class="flex items-center gap-3"><span v-if="test.lastSyncedAt" class="text-xs text-slate-400">同步于 {{ new Date(test.lastSyncedAt).toLocaleString('zh-CN') }}</span><button class="inline-flex items-center gap-1.5 rounded-xl border border-violet-200 bg-violet-50 px-3 py-2 text-xs font-semibold text-violet-800 hover:bg-violet-100 disabled:opacity-50" :disabled="syncingTestId === test.id" @click="syncFromApplications(test)"><Loader2 v-if="syncingTestId === test.id" class="h-3.5 w-3.5 animate-spin" /><RefreshCw v-else class="h-3.5 w-3.5" /> 同步投递记录</button><button class="rounded-lg p-2 text-slate-400 hover:bg-rose-50 hover:text-rose-600" aria-label="删除测试" @click="store.deleteABTest(test.id)"><Trash2 class="h-4 w-4" /></button></div></div>
      <div class="grid divide-y divide-slate-100 lg:grid-cols-2 lg:divide-x lg:divide-y-0"><section v-for="key in ['a', 'b'] as const" :key="key" class="p-5"><div class="flex items-start justify-between"><div><p class="text-xs font-semibold tracking-wider text-slate-400">VARIANT {{ key.toUpperCase() }}</p><h4 class="mt-1 font-semibold text-slate-900">{{ key === 'a' ? test.variantA.label : test.variantB.label }}</h4><p class="mt-1 text-xs text-slate-500">{{ getResumeTitle(key === 'a' ? test.variantA.resumeId : test.variantB.resumeId) }}</p></div><span class="rounded-lg px-2 py-1 text-xs font-bold" :class="key === 'a' ? 'bg-cyan-50 text-cyan-800' : 'bg-violet-50 text-violet-800'">{{ key.toUpperCase() }}</span></div><p class="mt-3 min-h-5 text-xs text-slate-500">{{ key === 'a' ? test.variantA.changes : test.variantB.changes || '未填写版本改动说明' }}</p><div class="mt-5 grid grid-cols-4 gap-2"><div class="rounded-lg bg-slate-50 p-2 text-center"><p class="text-[11px] text-slate-400">投递</p><p class="mt-1 text-base font-semibold text-slate-900">{{ test.stats[key].sent }}</p></div><div class="rounded-lg bg-slate-50 p-2 text-center"><p class="text-[11px] text-slate-400">查看</p><p class="mt-1 text-base font-semibold text-slate-900">{{ metrics(test, key).viewRate }}%</p></div><div class="rounded-lg bg-slate-50 p-2 text-center"><p class="text-[11px] text-slate-400">面试</p><p class="mt-1 text-base font-semibold text-slate-900">{{ metrics(test, key).interviewRate }}%</p></div><div class="rounded-lg bg-slate-50 p-2 text-center"><p class="text-[11px] text-slate-400">Offer</p><p class="mt-1 text-base font-semibold text-slate-900">{{ metrics(test, key).offerRate }}%</p></div></div><div class="mt-4"><div class="flex justify-between text-xs text-slate-500"><span>样本进度</span><span>{{ test.stats[key].sent }} / 10</span></div><div class="mt-1.5 h-2 overflow-hidden rounded-full bg-slate-100"><div class="h-full rounded-full transition-all" :class="key === 'a' ? 'bg-cyan-500' : 'bg-violet-500'" :style="{ width: `${completion(test, key)}%` }"></div></div></div><div class="mt-4 grid grid-cols-4 gap-1.5"><button class="rounded-lg bg-slate-100 py-1.5 text-xs text-slate-600 hover:bg-slate-200" @click="record(test, key.toUpperCase() as 'A' | 'B', 'sent')">+ 投递</button><button class="rounded-lg bg-cyan-50 py-1.5 text-xs text-cyan-700 hover:bg-cyan-100" @click="record(test, key.toUpperCase() as 'A' | 'B', 'viewed')">+ 查看</button><button class="rounded-lg bg-emerald-50 py-1.5 text-xs text-emerald-700 hover:bg-emerald-100" @click="record(test, key.toUpperCase() as 'A' | 'B', 'interviewed')">+ 面试</button><button class="rounded-lg bg-amber-50 py-1.5 text-xs text-amber-700 hover:bg-amber-100" @click="record(test, key.toUpperCase() as 'A' | 'B', 'offered')">+ Offer</button></div></section></div></article></section>

    <teleport to="body"><div v-if="showForm" class="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/45 p-4" @click.self="showForm = false"><div class="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white p-6 shadow-2xl"><div class="flex items-start justify-between"><div><p class="text-xs font-semibold tracking-wider text-violet-700">NEW EXPERIMENT</p><h2 class="mt-1 text-xl font-bold text-slate-900">新建简历 A/B 测试</h2><p class="mt-1 text-sm text-slate-500">仅比较两份不同的独立简历版本。</p></div><button class="rounded-lg p-2 text-slate-400 hover:bg-slate-100" aria-label="关闭" @click="showForm = false"><X class="h-5 w-5" /></button></div><div class="mt-6 space-y-4"><label class="block"><span class="mb-1.5 block text-sm font-medium text-slate-700">测试名称 <b class="text-rose-600">*</b></span><input v-model="form.testName" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-violet-500 focus:ring-2 focus:ring-violet-100" placeholder="例如：摘要版本测试" /></label><div class="grid gap-4 md:grid-cols-2"><section class="rounded-xl border border-cyan-200 bg-cyan-50/40 p-4"><p class="text-sm font-semibold text-cyan-900">A 版本</p><select v-model="form.variantA.resumeId" class="mt-3 w-full rounded-xl border border-cyan-200 bg-white px-3 py-2.5 text-sm outline-none focus:ring-2 focus:ring-cyan-100"><option value="">选择简历</option><option v-for="resume in store.resumes" :key="resume.id" :value="resume.id">{{ resume.title }}</option></select><input v-model="form.variantA.label" class="mt-2 w-full rounded-xl border border-cyan-200 bg-white px-3 py-2.5 text-sm outline-none focus:ring-2 focus:ring-cyan-100" placeholder="版本标签" /><input v-model="form.variantA.changes" class="mt-2 w-full rounded-xl border border-cyan-200 bg-white px-3 py-2.5 text-sm outline-none focus:ring-2 focus:ring-cyan-100" placeholder="本次改动说明" /></section><section class="rounded-xl border border-violet-200 bg-violet-50/40 p-4"><p class="text-sm font-semibold text-violet-900">B 版本</p><select v-model="form.variantB.resumeId" class="mt-3 w-full rounded-xl border border-violet-200 bg-white px-3 py-2.5 text-sm outline-none focus:ring-2 focus:ring-violet-100"><option value="">选择简历</option><option v-for="resume in store.resumes" :key="resume.id" :value="resume.id">{{ resume.title }}</option></select><input v-model="form.variantB.label" class="mt-2 w-full rounded-xl border border-violet-200 bg-white px-3 py-2.5 text-sm outline-none focus:ring-2 focus:ring-violet-100" placeholder="版本标签" /><input v-model="form.variantB.changes" class="mt-2 w-full rounded-xl border border-violet-200 bg-white px-3 py-2.5 text-sm outline-none focus:ring-2 focus:ring-violet-100" placeholder="本次改动说明" /></section></div><p v-if="form.variantA.resumeId && form.variantA.resumeId === form.variantB.resumeId" class="rounded-lg bg-rose-50 p-3 text-xs text-rose-700">A、B 必须选择两份不同的简历。</p></div><div class="mt-6 flex flex-col-reverse gap-3 sm:flex-row sm:justify-end"><button class="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-medium text-slate-600 hover:bg-slate-50" @click="showForm = false">取消</button><button class="rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-700 disabled:cursor-not-allowed disabled:bg-slate-300" :disabled="!form.testName || !form.variantA.resumeId || !form.variantB.resumeId || form.variantA.resumeId === form.variantB.resumeId" @click="submitCreate">创建测试</button></div></div></div></teleport>
  </div>
</template>

<style scoped>
.workflow-page > section { border-radius: 0.5rem; box-shadow: none; }
.workflow-page > section:first-child button { background: #0f766e !important; }
.workflow-page [class*='text-violet'] { color: #0f766e !important; }
.workflow-page [class*='bg-violet'] { background-color: #f0fdfa; }
.workflow-page [class*='border-violet'] { border-color: #99f6e4; }
.workflow-page [class*='bg-slate-900'] { background-color: #0f766e; }
</style>
