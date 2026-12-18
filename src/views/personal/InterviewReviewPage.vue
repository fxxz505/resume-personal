<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { roundsOf } from '@/utils/interviewRounds'
import { kanbanStatusConfig } from '@/constants/kanbanConfig'
import { useToast } from '@/composables/useToast'
import { useAppStore } from '@/stores/app'
import type { InterviewReview, InterviewReviewQuestion } from '@/types'
import { AlertTriangle, ArrowRight, BrainCircuit, CheckCircle2, ClipboardList, Lightbulb, Loader2, Plus, Sparkles, Star, Trash2, X } from 'lucide-vue-next'

const store = useAppStore()
const route = useRoute()
const router = useRouter()
const toast = useToast()
function localDay(date = new Date()) {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 10)
}
const showForm = ref(false)
const editing = ref<InterviewReview | null>(null)
const saving = ref(false)
const selectedReview = ref<InterviewReview | null>(null)
const analysis = ref<{ strengths: string[]; weaknesses: string[]; suggestions: string[]; missedPoints: string[] } | null>(null)
const analyzing = ref(false)
const selectedApplicationId = ref('')
const newReview = ref({ applicationId: undefined as string | undefined, company: '', position: '', interviewDate: localDay(), round: 1, roundName: '第一轮', interviewer: '', interviewType: 'technical' as InterviewReview['interviewType'], questions: [] as InterviewReviewQuestion[], overallRating: 3, selfReflection: '', improvementNotes: '', outcome: 'pending' as InterviewReview['outcome'] })
const newQuestion = ref({ question: '', myAnswer: '', selfScore: 3, tags: '', improvement: '' })

const linkedApplications = computed(() => store.applications.filter((application) => application.currentStatus === 'interviewing' || application.currentStatus === 'offer' || roundsOf(application).length > 0))
const linkedApplication = computed(() => selectedReview.value?.applicationId ? store.applications.find((application) => application.id === selectedReview.value?.applicationId) : undefined)
const passedCount = computed(() => store.interviewReviews.filter((review) => review.outcome === 'passed').length)
const averageRating = computed(() => store.interviewReviews.length ? (store.interviewReviews.reduce((total, review) => total + review.overallRating, 0) / store.interviewReviews.length).toFixed(1) : '—')
const questionCount = computed(() => store.interviewReviews.reduce((total, review) => total + review.questions.length, 0))

const interviewTypes = [{ value: 'technical', label: '技术面' }, { value: 'behavioral', label: '行为面' }, { value: 'hr', label: 'HR 面' }, { value: 'manager', label: '经理面' }, { value: 'boss', label: 'Boss 面' }]
const outcomes = [{ value: 'pending', label: '待定' }, { value: 'passed', label: '通过' }, { value: 'failed', label: '未通过' }]
const outcomeConfig = { passed: { label: '通过', class: 'bg-emerald-50 text-emerald-700' }, failed: { label: '未通过', class: 'bg-rose-50 text-rose-700' }, pending: { label: '待定', class: 'bg-slate-100 text-slate-600' } }

function resetForm() {
  editing.value = null
  newQuestion.value = { question: '', myAnswer: '', selfScore: 3, tags: '', improvement: '' }
  selectedApplicationId.value = ''
  newReview.value = { applicationId: undefined, company: '', position: '', interviewDate: localDay(), round: 1, roundName: '第一轮', interviewer: '', interviewType: 'technical', questions: [], overallRating: 3, selfReflection: '', improvementNotes: '', outcome: 'pending' }
}

const scheduledRounds = computed(() => {
  const app = linkedApplications.value.find(item => item.id === selectedApplicationId.value)
  return app ? roundsOf(app) : []
})
function applyRound(round: number) {
  newReview.value.round = round
  newReview.value.roundName = `第 ${round} 轮`
  const appointment = scheduledRounds.value[round - 1]
  if (appointment && Number.isFinite(Date.parse(appointment.interviewDate))) {
    newReview.value.interviewDate = localDay(new Date(appointment.interviewDate))
  }
}
function applyApplication() {
  const application = linkedApplications.value.find(item => item.id === selectedApplicationId.value)
  newReview.value.applicationId = application?.id
  if (!application) return
  newReview.value.company = application.company
  newReview.value.position = application.position
  applyRound(scheduledRounds.value.length || 1)
}
function openScheduledReview() {
  const { applicationId, round } = route.query
  if (typeof applicationId !== 'string' || typeof round !== 'string') return
  const number = Number(round)
  const existing = store.interviewReviews.find(item => item.applicationId === applicationId && item.round === number)
  if (existing) viewDetail(existing)
  else {
    selectedApplicationId.value = applicationId
    if (!Number.isInteger(number) || !scheduledRounds.value[number - 1]) {
      selectedApplicationId.value = ''
      toast.error('未找到对应面试，请从面试管理重新选择')
      return
    }
    applyApplication()
    applyRound(number)
    showForm.value = true
  }
  void router.replace({ name: 'interview-review' })
}
openScheduledReview()

function addQuestion() {
  if (!newQuestion.value.question.trim()) return
  newReview.value.questions.push({ id: `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 6)}`, question: newQuestion.value.question.trim(), myAnswer: newQuestion.value.myAnswer.trim(), selfScore: newQuestion.value.selfScore, tags: newQuestion.value.tags.split(/[,，\s]+/).filter(Boolean), improvement: newQuestion.value.improvement.trim() || undefined })
  newQuestion.value = { question: '', myAnswer: '', selfScore: 3, tags: '', improvement: '' }
}

function removeQuestion(index: number) { newReview.value.questions.splice(index, 1) }

function editReview(review: InterviewReview) {
  resetForm()
  editing.value = review
  selectedApplicationId.value = review.applicationId || ''
  Object.assign(newReview.value, JSON.parse(JSON.stringify(review)))
  selectedReview.value = null
  showForm.value = true
}
function cancelForm() {
  if (saving.value) return
  selectedReview.value = editing.value
  showForm.value = false
  resetForm()
}
async function submitCreate() {
  const data = newReview.value
  if (saving.value || store.loading.submitting || !data.company.trim() || !data.position.trim()) return
  if (!data.interviewDate || !Number.isInteger(data.round) || data.round < 1) return toast.error('请填写面试日期和有效轮次')
  if (data.questions.some(item => !item.question.trim())) return toast.error('题目不能为空')
  if (newQuestion.value.question.trim()) addQuestion()
  else if (newQuestion.value.myAnswer.trim() || newQuestion.value.tags.trim() || newQuestion.value.improvement.trim()) {
    return toast.error('请补充题目后再保存回答')
  }
  saving.value = true
  try {
    const saved = editing.value ? await store.updateInterviewReview(editing.value.id, data) : await store.createInterviewReview(data)
    if (!saved) return
    showForm.value = false
    resetForm()
    viewDetail(saved)
  } catch { /* Store displays the error and the form stays open. */ }
  finally { saving.value = false }
}

function viewDetail(review: InterviewReview) { selectedReview.value = review; analysis.value = null }

async function runAnalysis() {
  if (!selectedReview.value) return
  analyzing.value = true
  const id = selectedReview.value.id
  try {
    const result = await store.analyzeInterviewReview(id)
    if (selectedReview.value?.id === id) analysis.value = result
  } finally { analyzing.value = false }
}

async function updateOutcome(outcome: InterviewReview['outcome']) {
  if (!selectedReview.value) return
  const updated = await store.updateInterviewReview(selectedReview.value.id, { outcome })
  if (updated && selectedReview.value?.id === updated.id) selectedReview.value = updated
}

function ratingStars(rating: number) { return '★'.repeat(rating) + '☆'.repeat(5 - rating) }
</script>

<template>
  <div class="workflow-page mx-auto max-w-7xl space-y-5 p-4 sm:p-6">
    <section class="overflow-hidden rounded-2xl bg-emerald-950 px-5 py-6 text-white shadow-sm sm:px-7 sm:py-8"><div class="flex flex-col gap-6 lg:flex-row lg:items-end lg:justify-between"><div class="max-w-2xl"><div class="mb-3 flex items-center gap-2 text-xs font-semibold tracking-[0.18em] text-emerald-300"><ClipboardList class="h-4 w-4" /> INTERVIEW JOURNAL</div><h1 class="text-2xl font-bold tracking-tight sm:text-3xl">面试复盘</h1><p class="mt-3 text-sm leading-6 text-emerald-100/80">记录真实问题、自己的回答和下一次行动。AI 仅在点击分析后使用你已保存的复盘内容。</p></div><button class="inline-flex items-center justify-center gap-2 rounded-xl bg-emerald-300 px-4 py-2.5 text-sm font-semibold text-emerald-950 hover:bg-emerald-200" @click="showForm = true"><Plus class="h-4 w-4" /> 新建复盘</button></div><div class="mt-7 grid grid-cols-2 gap-px overflow-hidden rounded-xl bg-emerald-800 sm:grid-cols-4"><div class="bg-emerald-950/70 p-3"><p class="text-xs text-emerald-200/70">复盘记录</p><p class="mt-1 text-xl font-semibold">{{ store.interviewReviews.length }}</p></div><div class="bg-emerald-950/70 p-3"><p class="text-xs text-emerald-200/70">通过记录</p><p class="mt-1 text-xl font-semibold">{{ passedCount }}</p></div><div class="bg-emerald-950/70 p-3"><p class="text-xs text-emerald-200/70">平均自评</p><p class="mt-1 text-xl font-semibold">{{ averageRating }}<span class="text-sm text-emerald-300"> / 5</span></p></div><div class="bg-emerald-950/70 p-3"><p class="text-xs text-emerald-200/70">已记录问题</p><p class="mt-1 text-xl font-semibold">{{ questionCount }}</p></div></div></section>

    <section class="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"><div class="flex items-center gap-3"><div class="flex h-9 w-9 items-center justify-center rounded-lg bg-emerald-50 text-emerald-700"><BrainCircuit class="h-5 w-5" /></div><div><h2 class="font-semibold text-slate-900">复盘清单</h2><p class="text-xs text-slate-500">复盘越具体，下一次准备越有效。</p></div></div><div class="mt-5 grid gap-4 md:grid-cols-3"><div class="flex gap-3"><span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-emerald-700 text-xs font-bold text-white">1</span><p class="text-sm leading-5 text-slate-600"><b class="text-slate-900">关联投递记录</b><br>自动带入公司、岗位和面试日期。</p></div><div class="flex gap-3"><span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-emerald-700 text-xs font-bold text-white">2</span><p class="text-sm leading-5 text-slate-600"><b class="text-slate-900">记录问题与答案</b><br>给每题自评、标签和可执行的改进点。</p></div><div class="flex gap-3"><span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-emerald-700 text-xs font-bold text-white">3</span><p class="text-sm leading-5 text-slate-600"><b class="text-slate-900">点击 AI 生成复盘</b><br>不会在保存时自动调用 AI。</p></div></div></section>

    <div v-if="store.loading.review" class="flex min-h-72 items-center justify-center rounded-2xl border border-slate-200 bg-white"><Loader2 class="h-7 w-7 animate-spin text-emerald-700" /></div>
    <section v-else-if="store.interviewReviews.length === 0" class="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-14 text-center shadow-sm"><div class="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-emerald-50 text-emerald-700"><ClipboardList class="h-7 w-7" /></div><h2 class="mt-5 text-lg font-semibold text-slate-900">把刚结束的面试变成下一次的准备</h2><p class="mx-auto mt-2 max-w-lg text-sm leading-6 text-slate-500">优先记录题目、你当时的回答和遗漏点。单轮结果不会改变岗位投递状态。</p><button class="mt-6 inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-700" @click="showForm = true"><Plus class="h-4 w-4" /> 创建第一条复盘</button></section>

    <section v-else class="space-y-4"><div><h2 class="text-lg font-semibold text-slate-900">复盘记录</h2><p class="mt-1 text-sm text-slate-500">按最新记录排序，点击查看完整问题与改进建议。</p></div><div class="grid gap-4 xl:grid-cols-2"><article v-for="review in store.interviewReviews" :key="review.id" class="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:-translate-y-0.5 hover:border-emerald-300 hover:shadow-md"><div class="flex items-start justify-between gap-3"><button class="min-w-0 text-left" @click="viewDetail(review)"><div class="flex flex-wrap items-center gap-2"><h3 class="truncate text-base font-semibold text-slate-900">{{ review.company }} / {{ review.position }}</h3><span class="rounded-full px-2 py-0.5 text-xs font-semibold" :class="outcomeConfig[review.outcome || 'pending'].class">{{ outcomeConfig[review.outcome || 'pending'].label }}</span></div><p class="mt-2 text-xs text-slate-500">{{ review.interviewDate }} · 第 {{ review.round }} 轮 · {{ interviewTypes.find((type) => type.value === review.interviewType)?.label }}</p></button><button class="rounded-lg p-2 text-slate-400 hover:bg-rose-50 hover:text-rose-600" aria-label="删除复盘" @click="store.deleteInterviewReview(review.id)"><Trash2 class="h-4 w-4" /></button></div><div class="mt-4 grid grid-cols-3 divide-x divide-slate-100 rounded-xl bg-slate-50 px-1 py-3 text-center"><div><p class="text-[11px] text-slate-400">问题数量</p><p class="mt-1 font-semibold text-slate-900">{{ review.questions.length }}</p></div><div><p class="text-[11px] text-slate-400">自我评分</p><p class="mt-1 text-sm font-semibold text-amber-600">{{ ratingStars(review.overallRating) }}</p></div><div><p class="text-[11px] text-slate-400">投递关联</p><p class="mt-1 font-semibold text-slate-900">{{ review.applicationId ? '已关联' : '未关联' }}</p></div></div><p class="mt-4 line-clamp-2 min-h-10 text-sm leading-5 text-slate-600">{{ review.improvementNotes || review.selfReflection || '暂未填写反思与改进笔记。' }}</p><button class="mt-4 inline-flex items-center gap-1.5 text-sm font-medium text-emerald-700 hover:text-emerald-900" @click="viewDetail(review)">查看复盘 <ArrowRight class="h-4 w-4" /></button></article></div></section>

    <teleport to="body"><div v-if="showForm" role="dialog" aria-modal="true" :aria-label="editing ? '编辑复盘' : '新建面试复盘'" class="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/45 p-4" @click.self="cancelForm"><div class="max-h-[92dvh] w-full max-w-3xl overflow-y-auto rounded-xl bg-white p-4 sm:p-6 shadow-2xl"><div class="flex items-start justify-between"><div><p class="text-xs font-semibold tracking-wider text-emerald-700">面试复盘</p><h2 class="mt-1 text-xl font-bold text-slate-900">{{ editing ? '编辑复盘' : '新建面试复盘' }}</h2><p class="mt-1 text-sm text-slate-500">先记录事实，再写下你的判断和下一次行动。</p></div><button class="rounded-lg p-2 text-slate-400 hover:bg-slate-100" aria-label="关闭" @click="cancelForm"><X class="h-5 w-5" /></button></div><div class="mt-6 space-y-5"><section class="rounded-xl bg-emerald-50 p-4"><label><span class="mb-1.5 block text-sm font-medium text-emerald-900">关联投递记录（可选）</span><select v-model="selectedApplicationId" :disabled="!!editing" class="w-full rounded-xl border border-emerald-200 bg-white px-3 py-2.5 text-sm outline-none focus:ring-2 focus:ring-emerald-100" @change="applyApplication"><option value="">不关联，手动填写</option><option v-for="application in linkedApplications" :key="application.id" :value="application.id">{{ application.company }} - {{ application.position }}</option></select></label><p class="mt-2 text-xs leading-5 text-emerald-800">选择轮次后带入本地面试日期。本轮结果仅用于复盘，岗位进度请在投递管理中更新。</p></section><div class="grid gap-4 sm:grid-cols-2"><label><span class="mb-1.5 block text-sm font-medium text-slate-700">公司 <b class="text-rose-600">*</b></span><input v-model="newReview.company" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-100" /></label><label><span class="mb-1.5 block text-sm font-medium text-slate-700">岗位 <b class="text-rose-600">*</b></span><input v-model="newReview.position" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-emerald-500 focus:ring-2 focus:ring-emerald-100" /></label></div><div class="grid gap-4 sm:grid-cols-4"><label><span class="mb-1.5 block text-sm font-medium text-slate-700">面试日期</span><input v-model="newReview.interviewDate" type="date" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-emerald-500" /></label><label><span class="mb-1.5 block text-sm font-medium text-slate-700">轮次</span><select v-if="scheduledRounds.length && !editing" aria-label="面试轮次" :value="newReview.round" class="w-full rounded-xl border px-3 py-2.5 text-sm" @change="applyRound(Number(($event.target as HTMLSelectElement).value))">
  <option v-for="(_, i) in scheduledRounds" :key="i" :value="i + 1">第 {{ i + 1 }} 轮</option>
</select><input v-else :disabled="!!editing && !!editing.applicationId" v-model.number="newReview.round" type="number" min="1" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-emerald-500" /></label><label><span class="mb-1.5 block text-sm font-medium text-slate-700">轮次名称</span><input v-model="newReview.roundName" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-emerald-500" /></label><label><span class="mb-1.5 block text-sm font-medium text-slate-700">面试官</span><input v-model="newReview.interviewer" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-emerald-500" placeholder="可选" /></label></div><div class="grid gap-4 sm:grid-cols-2"><label><span class="mb-1.5 block text-sm font-medium text-slate-700">面试类型</span><select v-model="newReview.interviewType" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-emerald-500"><option v-for="type in interviewTypes" :key="type.value" :value="type.value">{{ type.label }}</option></select></label><label><span class="mb-1.5 block text-sm font-medium text-slate-700">本轮结果</span><select v-model="newReview.outcome" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-emerald-500"><option v-for="outcome in outcomes" :key="outcome.value" :value="outcome.value">{{ outcome.label }}</option></select></label></div><section class="rounded-xl border border-slate-200 p-4"><div class="flex items-center justify-between"><div><h3 class="font-semibold text-slate-900">面试问题</h3><p class="mt-1 text-xs text-slate-500">记录越具体，AI 分析越有参考价值。</p></div><span class="rounded-full bg-slate-100 px-2 py-1 text-xs text-slate-600">{{ newReview.questions.length }} 题</span></div><div v-if="newReview.questions.length" class="mt-4 space-y-2"><div v-for="(question, index) in newReview.questions" :key="question.id" class="rounded-lg bg-slate-50 p-3"><div class="flex justify-between gap-3"><p class="text-sm font-medium text-slate-800">{{ index + 1 }}. {{ question.question }}</p><button class="text-rose-500 hover:text-rose-700" aria-label="删除问题" @click="removeQuestion(index)"><X class="h-4 w-4" /></button></div><details class="mt-2 text-sm">
  <summary class="cursor-pointer text-personal-700">修改题目与回答</summary>
  <label class="mt-2 block">题目<input v-model.trim="question.question" class="block w-full rounded border p-2" /></label>
  <label class="mt-2 block">我的回答<textarea v-model="question.myAnswer" class="block w-full rounded border p-2" /></label>
  <label class="mt-2 block">标签<input :value="question.tags.join('，')" class="block w-full rounded border p-2" @change="question.tags = ($event.target as HTMLInputElement).value.split(/[,，\s]+/).filter(Boolean)" /></label>
  <label class="mt-2 block">下次改进<input v-model="question.improvement" class="block w-full rounded border p-2" /></label>
  <label class="mt-2 block">自评<select v-model.number="question.selfScore" class="ml-2 rounded border p-2"><option v-for="score in 5" :key="score" :value="score">{{ score }} / 5</option></select></label>
</details></div></div><div class="mt-4 rounded-xl border border-dashed border-slate-300 p-3"><input v-model="newQuestion.question" class="w-full rounded-lg border border-slate-200 px-3 py-2 text-sm outline-none focus:border-emerald-500" placeholder="面试官问了什么？" /><textarea v-model="newQuestion.myAnswer" class="mt-2 h-20 w-full rounded-lg border border-slate-200 px-3 py-2 text-sm outline-none focus:border-emerald-500" placeholder="你当时如何回答？"></textarea><div class="mt-2 grid gap-2 sm:grid-cols-3"><input v-model="newQuestion.tags" class="rounded-lg border border-slate-200 px-3 py-2 text-sm outline-none focus:border-emerald-500" placeholder="标签（逗号分隔）" /><select v-model.number="newQuestion.selfScore" class="rounded-lg border border-slate-200 px-3 py-2 text-sm outline-none focus:border-emerald-500"><option v-for="score in [1, 2, 3, 4, 5]" :key="score" :value="score">自评 {{ score }} / 5</option></select><button class="rounded-lg bg-emerald-700 px-3 py-2 text-sm font-medium text-white hover:bg-emerald-800" @click="addQuestion">加入问题清单</button></div><input v-model="newQuestion.improvement" class="mt-2 w-full rounded-lg border border-slate-200 px-3 py-2 text-sm outline-none focus:border-emerald-500" placeholder="下次改进方式（可选）" /></div></section><div class="grid gap-4 sm:grid-cols-2"><label><span class="mb-1.5 block text-sm font-medium text-slate-700">整体自评</span><select v-model.number="newReview.overallRating" class="w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-emerald-500"><option v-for="score in [1, 2, 3, 4, 5]" :key="score" :value="score">{{ score }} / 5</option></select></label><div></div></div><label class="block"><span class="mb-1.5 block text-sm font-medium text-slate-700">自我反思</span><textarea v-model="newReview.selfReflection" class="h-20 w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-emerald-500" placeholder="哪些地方做得好？哪些地方没有展开？"></textarea></label><label class="block"><span class="mb-1.5 block text-sm font-medium text-slate-700">下一次行动</span><textarea v-model="newReview.improvementNotes" class="h-20 w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm outline-none focus:border-emerald-500" placeholder="列出下一次面试前可以完成的具体动作。"></textarea></label></div><div class="mt-6 flex flex-col-reverse gap-3 sm:flex-row sm:justify-end"><button class="rounded-xl border border-slate-200 px-4 py-2.5 text-sm font-medium text-slate-600 hover:bg-slate-50" @click="cancelForm">取消</button><button class="rounded-xl bg-slate-900 px-4 py-2.5 text-sm font-semibold text-white hover:bg-slate-700 disabled:cursor-not-allowed disabled:bg-slate-300" :disabled="saving || store.loading.submitting || !newReview.company.trim() || !newReview.position.trim()" @click="submitCreate">保存复盘</button></div></div></div></teleport>

    <teleport to="body"><div v-if="selectedReview" role="dialog" aria-modal="true" aria-label="复盘详情" class="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/45 p-4" @click.self="selectedReview = null"><div class="max-h-[92dvh] w-full max-w-3xl overflow-y-auto rounded-xl bg-white p-4 sm:p-6 shadow-2xl"><div class="flex items-start justify-between gap-3"><div><p class="text-xs font-semibold tracking-wider text-emerald-700">面试复盘</p><h2 class="mt-1 text-xl font-bold text-slate-900">{{ selectedReview.company }} / {{ selectedReview.position }}</h2><p class="mt-1 text-sm text-slate-500">{{ selectedReview.interviewDate }} · 第 {{ selectedReview.round }} 轮 · {{ interviewTypes.find((type) => type.value === selectedReview.interviewType)?.label }}</p></div><button class="rounded-lg p-2 text-slate-400 hover:bg-slate-100" aria-label="关闭" @click="selectedReview = null"><X class="h-5 w-5" /></button></div><dl class="journal-stats">
  <div><dt>整体自评</dt><dd>{{ selectedReview.overallRating }} / 5</dd></div>
  <div><dt>本轮结果</dt><dd>{{ outcomeConfig[selectedReview.outcome || 'pending'].label }}</dd></div>
  <div><dt>记录问题</dt><dd>{{ selectedReview.questions.length }} 题</dd></div>
</dl>
<div v-if="linkedApplication" class="mt-3 flex flex-wrap items-center justify-between gap-2 text-sm text-gray-600">
  <span>投递状态：{{ kanbanStatusConfig[linkedApplication.currentStatus]?.title || linkedApplication.currentStatus }}</span>
  <router-link v-if="linkedApplication.submittedResume" class="text-personal-700 underline" :to="{ name: 'submission', params: { applicationId: linkedApplication.id } }">查看投递快照</router-link>
</div>
<div class="mt-4 flex flex-wrap gap-2"><button class="btn-personal" @click="editReview(selectedReview)">编辑复盘</button><button class="rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs font-semibold text-emerald-800 hover:bg-emerald-100" @click="updateOutcome('passed')">标为通过</button><button class="rounded-xl border border-rose-200 bg-rose-50 px-3 py-2 text-xs font-semibold text-rose-800 hover:bg-rose-100" @click="updateOutcome('failed')">标为未通过</button><button class="rounded-xl border border-slate-200 px-3 py-2 text-xs font-semibold text-slate-600 hover:bg-slate-50" @click="updateOutcome('pending')">设为待定</button><button class="ml-auto inline-flex items-center gap-1.5 rounded-xl bg-slate-900 px-3 py-2 text-xs font-semibold text-white hover:bg-slate-700 disabled:opacity-60" :disabled="analyzing" @click="runAnalysis"><Loader2 v-if="analyzing" class="h-3.5 w-3.5 animate-spin" /><Sparkles v-else class="h-3.5 w-3.5" />{{ analyzing ? '正在分析…' : '生成 AI 复盘' }}</button></div><section class="mt-6"><h3 class="font-semibold text-slate-900">问题与回答</h3><div v-if="selectedReview.questions.length" class="mt-3 space-y-3"><article v-for="(question, index) in selectedReview.questions" :key="question.id" class="rounded-xl border border-slate-200 p-4"><div class="flex gap-3"><span class="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-slate-900 text-xs font-bold text-white">{{ index + 1 }}</span><div class="min-w-0 flex-1"><p class="font-medium text-slate-800">{{ question.question }}</p><p class="mt-2 text-sm leading-6 text-slate-600"><b class="text-slate-800">我的回答：</b>{{ question.myAnswer || '未记录' }}</p><p v-if="question.improvement" class="mt-2 text-sm leading-6 text-emerald-800"><b>下次改进：</b>{{ question.improvement }}</p></div><span class="h-fit rounded bg-amber-50 px-2 py-1 text-xs font-semibold text-amber-700">{{ question.selfScore }}/5</span></div></article></div><p v-else class="mt-3 rounded-xl bg-slate-50 p-4 text-sm text-slate-500">未记录具体问题，建议下次补充题目和自己的回答。</p></section><section v-if="selectedReview.selfReflection || selectedReview.improvementNotes" class="mt-6 grid gap-4 sm:grid-cols-2"><div v-if="selectedReview.selfReflection" class="rounded-xl bg-slate-50 p-4"><h3 class="font-semibold text-slate-900">自我反思</h3><p class="mt-2 text-sm leading-6 text-slate-600">{{ selectedReview.selfReflection }}</p></div><div v-if="selectedReview.improvementNotes" class="rounded-xl bg-emerald-50 p-4"><h3 class="font-semibold text-emerald-900">下一次行动</h3><p class="mt-2 text-sm leading-6 text-emerald-800">{{ selectedReview.improvementNotes }}</p></div></section><section v-if="analysis" class="mt-6"><div class="flex items-center gap-2"><Sparkles class="h-4 w-4 text-violet-700" /><h3 class="font-semibold text-slate-900">AI 复盘结果</h3></div><div class="mt-3 grid gap-3 sm:grid-cols-2"><div v-if="analysis.strengths.length" class="rounded-xl border border-emerald-200 bg-emerald-50 p-4"><p class="flex items-center gap-1.5 text-sm font-semibold text-emerald-800"><CheckCircle2 class="h-4 w-4" /> 亮点</p><ul class="mt-2 space-y-1 text-sm text-emerald-800"><li v-for="item in analysis.strengths" :key="item">• {{ item }}</li></ul></div><div v-if="analysis.weaknesses.length" class="rounded-xl border border-rose-200 bg-rose-50 p-4"><p class="flex items-center gap-1.5 text-sm font-semibold text-rose-800"><AlertTriangle class="h-4 w-4" /> 不足</p><ul class="mt-2 space-y-1 text-sm text-rose-800"><li v-for="item in analysis.weaknesses" :key="item">• {{ item }}</li></ul></div><div v-if="analysis.suggestions.length" class="rounded-xl border border-violet-200 bg-violet-50 p-4"><p class="flex items-center gap-1.5 text-sm font-semibold text-violet-800"><Lightbulb class="h-4 w-4" /> 建议</p><ul class="mt-2 space-y-1 text-sm text-violet-800"><li v-for="item in analysis.suggestions" :key="item">• {{ item }}</li></ul></div><div v-if="analysis.missedPoints.length" class="rounded-xl border border-amber-200 bg-amber-50 p-4"><p class="flex items-center gap-1.5 text-sm font-semibold text-amber-800"><AlertTriangle class="h-4 w-4" /> 遗漏点</p><ul class="mt-2 space-y-1 text-sm text-amber-800"><li v-for="item in analysis.missedPoints" :key="item">• {{ item }}</li></ul></div></div></section></div></div></teleport>
  </div>
</template>

<style scoped>
.journal-stats { display: grid; grid-template-columns: repeat(3, 1fr); padding-block: 14px; margin-top: 18px; border-block: 1px solid #e2e8f0; }
.journal-stats dt { color: #536767; font-size: 12px; }
.journal-stats dd { margin-top: 4px; font-size: 15px; font-weight: 600; }
[role=dialog] { overflow-wrap: anywhere; }
[role=dialog] :is(input, select, textarea) { min-width: 0; max-width: 100%; }
@media (max-width: 600px) {
  [role=dialog] { padding: 0; }
  [role=dialog] > div { height: 100dvh; max-height: 100dvh; border-radius: 0; padding-bottom: max(20px, env(safe-area-inset-bottom)); }
}

.workflow-page > section { border-radius: 0.5rem; box-shadow: none; }
.workflow-page > section:first-child { background: #fff; border: 1px solid #e5e7eb; color: #111827; }
.workflow-page > section:first-child h1 { color: #111827 !important; }
.workflow-page > section:first-child p { color: #6b7280 !important; }
.workflow-page > section:first-child button { background: #0f766e !important; color: #fff !important; }
.workflow-page > section:first-child [class*='bg-emerald-950'],
.workflow-page > section:first-child [class*='bg-emerald-800'] { background: #f9fafb !important; }
.workflow-page > section:first-child [class*='text-emerald'] { color: #0f766e !important; }
.workflow-page [class*='text-emerald'] { color: #0f766e; }
.workflow-page [class*='bg-emerald'] { background-color: #f0fdfa; }
.workflow-page [class*='border-emerald'] { border-color: #99f6e4; }
</style>
