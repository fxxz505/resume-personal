<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { useFollowUps, type Period } from '@/composables/useFollowUps'
import { useRouter, useRoute } from 'vue-router'
import { roundsOf } from '@/utils/interviewRounds'
import { resumeWebLink } from '@/utils/resumePdf'
import { wasSubmitted } from '@/utils/analyticsContext'
import { useAppStore } from '@/stores/app'
import { kanbanStatusConfig } from '@/constants/kanbanConfig'
import { displayJobSource } from '@/utils/jobPresentation'
import type { ApplicationStatus, Application, ApplicationReminder } from '@/types'
import {
  Plus, MapPin, Calendar, Clock, ChevronRight, X, Filter, List, Loader2, Trash2, ExternalLink, Bell, Check
} from 'lucide-vue-next'

const store = useAppStore()
const router = useRouter()
const chosenResume = ref('')

async function restoreSubmittedCopy() {
  const saved = selectedApp.value?.submittedResume
  if (!saved || store.loading.submitting) return
  const copy = await store.createResume({ ...saved, title: `${saved.title} · 投递副本` })
  await router.push({ name: 'workspace', query: { resumeId: copy.id } })
}
const viewMode = ref<'list' | 'timeline'>('list')

const filterStatus = ref<ApplicationStatus | 'all'>('all')
const query = ref('')
const followOptions = [
  { key: 'late', label: '已逾期' }, { key: 'today', label: '今天' }, { key: 'later', label: '后续' },
] as const
const period = ref<Period | null>(null)
const { tasks, tick, now, bucket } = useFollowUps()
function nextTask(id: string, filter = period.value) {
  return tasks.value.get(id)?.find(item => !filter || bucket(Date.parse(item.remindAt)) === filter)
}
function taskLabel(id: string) {
  const item = nextTask(id)
  if (!item) return ''
  const date = new Date(item.remindAt)
  const when = bucket(date.getTime())
  const time = date.toLocaleString('zh-CN', { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit', hour12: false })
  return `${when === 'late' ? '已逾期 · ' : when === 'today' ? '今天 · ' : ''}${time} · ${item.title}`
}
const hasFilters = computed(() => !!period.value || filterStatus.value !== 'all' || !!query.value.trim())
const matchingApps = computed(() => {
  const terms = query.value.trim().toLowerCase().split(/\s+/).filter(Boolean)
  return store.applications.filter(app => {
    if (filterStatus.value !== 'all' && app.currentStatus !== filterStatus.value) return false
    const text = `${app.position} ${displayApplicationMeta(app)}`.toLowerCase()
    return terms.every(term => text.includes(term))
  })
})

const followCounts = computed(() => followOptions.map(opt => ({
  ...opt, count: matchingApps.value.filter(app => nextTask(app.id, opt.key)).length,
})))
const filteredApps = computed(() => !period.value ? matchingApps.value : matchingApps.value
  .filter(app => nextTask(app.id))
  .sort((a, b) => Date.parse(nextTask(a.id)!.remindAt) - Date.parse(nextTask(b.id)!.remindAt)))

const statusOptions = [
  { value: 'all', label: '全部' },
  { value: 'pending', label: '待投递' },
  { value: 'applied', label: '已投递' },
  { value: 'viewed', label: '已查看' },
  { value: 'interviewing', label: '面试中' },
  { value: 'offer', label: 'Offer' },
  { value: 'rejected', label: '已拒绝' },
  { value: 'expired', label: '已过期' },
]

const selectedApp = ref<Application | null>(null)
const showDetail = ref(false)
const showReminderForm = ref(false)
const reminder = ref({ title: '跟进 HR', note: '', remindAt: '' })
const editingReminder = ref('')
const savingReminder = ref(false)
const reminderError = ref('')
function resetReminder() {
  editingReminder.value = ''
  showReminderForm.value = false
  reminderError.value = ''
  reminder.value = { title: '跟进 HR', note: '', remindAt: '' }
}
function editReminder(item: ApplicationReminder) {
  resetReminder()
  const time = new Date(item.remindAt)
  const local = new Date(time.getTime() - time.getTimezoneOffset() * 60000)
  reminder.value = { title: item.title, note: item.note || '', remindAt: local.toISOString().slice(0, 16) }
  editingReminder.value = item.id
  showReminderForm.value = true
}
const appReminders = computed(() => selectedApp.value
  ? store.reminders.filter(item => item.applicationId === selectedApp.value!.id)
  : [])

function openDetail(app: Application) {
  resetReminder()
  chosenResume.value = app.resumeId || ''
  selectedApp.value = app
  showDetail.value = true
}

const route = useRoute()
watch(() => store.applications.find(app => app.id === route.query.applicationId)?.id, id => {
  const linked = store.applications.find(app => app.id === id)
  if (linked) openDetail(linked)
}, { immediate: true })

const showAddForm = ref(false)
const editingId = ref('')
const formError = ref('')
function jobFields(app?: Application) {
  return {
    company: app?.company ?? '', position: app?.position ?? '', location: app?.location ?? '',
    salaryRange: app?.salaryRange ?? '', channel: app?.channel ?? 'manual',
    jobDescription: app?.jobDescription ?? '', jobUrl: app?.jobUrl ?? '',
  }
}
const newApp = ref(jobFields())
function openForm(app?: Application) {
  editingId.value = app?.id ?? ''
  newApp.value = jobFields(app)
  formError.value = ''
  showDetail.value = false
  showAddForm.value = true
}
function closeForm() {
  showAddForm.value = false
  showDetail.value = Boolean(editingId.value)
}
async function submitAddApp() {
  if (!newApp.value.company || !newApp.value.position || store.loading.submitting) return
  if (newApp.value.jobUrl && !resumeWebLink(newApp.value.jobUrl)) {
    formError.value = '请填写以 https:// 或 http:// 开头且不含账号密码的职位链接'
    return
  }
  try {
    if (editingId.value) selectedApp.value = await store.editApplication(editingId.value, newApp.value)
    else await store.addApplication({ ...newApp.value, currentStatus: 'pending' })
    closeForm()
  } catch {
    formError.value = '未能保存，输入已保留。请检查记录是否存在及本地存储空间。'
  }
}

// 详情弹窗中可切换的状态列表
const detailStatusOptions: ApplicationStatus[] = [
  'pending', 'applied', 'viewed', 'interviewing', 'offer', 'rejected', 'expired',
]

// 切换投递状态
async function changeStatus(appId: string, status: ApplicationStatus) {
  await store.updateApplicationStatus(appId, status, 'manual', chosenResume.value)
  // 同步刷新当前选中项
  if (selectedApp.value && selectedApp.value.id === appId) {
    const updated = store.applications.find(a => a.id === appId)
    if (updated) selectedApp.value = updated
  }
}

// 删除投递记录（带确认）
async function removeApplication(appId: string) {
  if (!confirm('确定要删除这条投递记录吗？此操作不可撤销。')) return
  await store.deleteApplication(appId)
  // 如果删除的是当前详情项，关闭弹窗
  if (selectedApp.value && selectedApp.value.id === appId) {
    showDetail.value = false
    selectedApp.value = null
  }
}

async function createReminder() {
  if (!selectedApp.value || savingReminder.value) return
  const date = new Date(reminder.value.remindAt)
  if (!reminder.value.title.trim() || !Number.isFinite(date.getTime())) {
    reminderError.value = '请填写提醒标题和有效时间'
    return
  }
  const data = { title: reminder.value.title.trim(), note: reminder.value.note.trim(), remindAt: date.toISOString() }
  savingReminder.value = true
  try {
    if (editingReminder.value) await store.updateReminder(editingReminder.value, data)
    else await store.addReminder(selectedApp.value.id, data)
    resetReminder()
    tick()
  } catch {
    reminderError.value = '提醒未保存，请检查本地存储空间后重试'
  } finally { savingReminder.value = false }
}

async function toggleReminder(item: ApplicationReminder) {
  try {
    await store.updateReminder(item.id, { status: item.status === 'completed' ? 'pending' : 'completed' })
    resetReminder()
    tick()
  } catch { reminderError.value = '提醒状态未更新，请重试' }
}

// 打开职位链接
function openJobUrl(url?: string) {
  const safe = resumeWebLink(url)
  if (safe) window.open(safe, '_blank', 'noopener,noreferrer')
}

const channelLabels: Record<string, string> = {
  boss: 'BOSS直聘', referral: '内推', lagou: '拉勾', liepin: '猎聘', zhilian: '智联',
}

// 时间线视图数据
function displayApplicationSource(app: Application) {
  return channelLabels[app.channel] || displayJobSource(app.channel) || '\u624b\u52a8\u5f55\u5165'
}

function displayApplicationSalary(app: Application) {
  return app.salaryRange?.trim() || '\u85aa\u8d44\u9762\u8bae'
}

function displayApplicationMeta(app: Application) {
  return [app.company, app.location, displayApplicationSource(app)].filter(Boolean).join(' · ')
}

function exportList() {
  const rows = [['公司', '职位', '城市', '薪资范围', '渠道', '状态', '投递日期', '下次跟进（本地时间）']]
  const list = viewMode.value === 'timeline' ? timelineApps.value : filteredApps.value
  for (const app of list) {
    const task = nextTask(app.id)
    rows.push([app.company, app.position, app.location, app.salaryRange, displayApplicationSource(app),
      kanbanStatusConfig[app.currentStatus]?.title || app.currentStatus, wasSubmitted(app) ? app.appliedDate : '',
      task ? new Date(task.remindAt).toLocaleString('zh-CN', { hour12: false }) : ''])
  }
  function cell(value: string) {
    const text = String(value ?? '').replace(/[\r\n\t]+/g, ' ')
    const prefix = /^\s*[=+@-]/.test(text) ? "'" : ''
    return `"${prefix}${text.replace(/"/g, '""')}"`
  }
  const csv = rows.map(row => row.map(cell).join(',')).join('\r\n')
  const anchor = document.createElement('a')
  anchor.href = URL.createObjectURL(new Blob(['\uFEFF', csv], { type: 'text/csv;charset=utf-8' }))
  anchor.download = `投递清单-${list.length}条.csv`
  anchor.click()
  setTimeout(() => URL.revokeObjectURL(anchor.href), 10000)
}

const timelineApps = computed(() => [...filteredApps.value].sort((a, b) => new Date(b.appliedDate).getTime() - new Date(a.appliedDate).getTime()))
</script>

<template>
  <div class="mx-auto max-w-5xl p-6">
    <!-- 标题 -->
    <div class="mb-6 flex items-center justify-between">
      <div>
        <h1 class="text-lg font-bold text-gray-800">投递管理</h1>
        <p class="mt-1 text-xs text-gray-400">追踪所有求职投递 · {{ store.applicationCount }} 条记录</p>
      </div>
      <div class="flex items-center gap-2">
        <div class="flex rounded-md border border-gray-200">
          <button class="flex items-center gap-1 px-3 py-1.5 text-xs transition" :class="viewMode === 'list' ? 'bg-personal-700 text-white' : 'text-gray-500 hover:bg-gray-50'" @click="viewMode = 'list'">
            <List class="h-3 w-3" /> 列表
          </button>
          <button class="flex items-center gap-1 px-3 py-1.5 text-xs transition" :class="viewMode === 'timeline' ? 'bg-personal-700 text-white' : 'text-gray-500 hover:bg-gray-50'" @click="viewMode = 'timeline'">
            <Clock class="h-3 w-3" /> 时间线
          </button>
        </div>
        <button class="rounded-md border px-2 py-1.5 text-xs text-personal-700 disabled:opacity-40" :disabled="!filteredApps.length" title="仅导出当前筛选结果" @click="exportList">导出 CSV</button>
        <button class="flex items-center gap-1 rounded-md bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800" @click="openForm()">
          <Plus class="h-3 w-3" /> 添加
        </button>
      </div>
    </div>

    <!-- 筛选器 -->
    <div class="mb-3 flex items-center gap-3 text-xs">
      <input v-model="query" type="search" aria-label="搜索投递记录" placeholder="搜索公司、岗位、地点或渠道"
        class="min-w-0 flex-1 rounded-md border border-gray-200 px-3 py-2 focus:border-personal-500" />
      <span role="status" class="text-gray-500">{{ filteredApps.length }} 条</span>
      <button v-if="hasFilters" class="text-personal-700 hover:underline" @click="query = ''; filterStatus = 'all'; period = null">清除筛选</button>
    </div>
    <div class="mb-4 flex items-center gap-2 overflow-x-auto scrollbar-thin">
      <Filter class="h-3 w-3 shrink-0 text-gray-400" />
      <button
        v-for="opt in statusOptions"
        :key="opt.value"
        class="shrink-0 rounded-full px-3 py-1 text-xs font-medium transition"
        :class="filterStatus === opt.value ? 'bg-personal-700 text-white' : 'bg-gray-100 text-gray-500 hover:bg-gray-200'"
        :aria-pressed="filterStatus === opt.value"
        @click="filterStatus = opt.value as ApplicationStatus | 'all'"
      >
        {{ opt.label }}
      </button>
    </div>

    <div v-if="tasks.size || period" class="follow-strip" role="group" aria-label="按跟进时间筛选岗位">
      <span><Bell :size="15" /> 跟进</span>
      <button v-for="opt in followCounts" :key="opt.key" :aria-pressed="period === opt.key"
        @click="period = period === opt.key ? null : opt.key">
        {{ opt.label }} <b>{{ opt.count }}</b>
      </button>
    </div>

    <!-- 加载状态 -->
    <div v-if="store.loading.applications" class="flex justify-center py-16">
      <Loader2 class="h-6 w-6 animate-spin text-personal-500" />
    </div>

    <template v-else>

    <!-- 列表视图 -->
    <div v-if="!filteredApps.length" class="flex flex-col items-center justify-center py-16 text-gray-500">
      <List class="h-10 w-10" />
      <p class="mt-2 text-xs">{{ hasFilters ? '没有符合筛选条件的投递记录' : '暂无投递记录' }}</p>
    </div>
    <div v-else-if="viewMode === 'list'" class="space-y-2">
      <div
        v-for="app in filteredApps"
        :key="app.id"
        class="grid cursor-pointer gap-3 rounded-lg border border-gray-200 bg-white p-4 transition hover:border-personal-300 hover:shadow-sm lg:grid-cols-12 lg:items-center"
        @click="openDetail(app)"
      >
        <div class="min-w-0 lg:col-span-6">
          <div class="flex min-w-0 items-center gap-2">
            <h3 class="truncate text-sm font-semibold text-gray-800"><button class="max-w-full truncate text-left" @click.stop="openDetail(app)">{{ app.position }}</button></h3>
            <span class="rounded px-1.5 py-0.5 text-[10px] font-medium" :class="kanbanStatusConfig[app.currentStatus].bgColor + ' ' + kanbanStatusConfig[app.currentStatus].color">
              {{ kanbanStatusConfig[app.currentStatus].title }}
            </span>
          </div>
          <p class="mt-0.5 truncate text-xs text-gray-400">{{ displayApplicationMeta(app) }}</p>
          <p v-if="nextTask(app.id)" class="next-task" :class="{ late: Date.parse(nextTask(app.id)!.remindAt) < now }"><Bell :size="13"/>{{ taskLabel(app.id) }}</p>
        </div>

        <div class="grid min-w-0 grid-cols-3 gap-3 text-xs text-gray-400 lg:col-span-5">
          <div class="text-right">
            <p class="text-[10px]">薪资</p>
            <p class="truncate font-medium text-personal-600">{{ displayApplicationSalary(app) }}</p>
          </div>
          <div class="text-right">
            <p class="text-[10px]">匹配度</p>
            <p class="font-medium" :class="app.matchScore && app.matchScore >= 85 ? 'text-green-600' : 'text-amber-600'">{{ app.matchScore == null ? '—' : `${app.matchScore}%` }}</p>
          </div>
          <div class="text-right">
            <p class="text-[10px]">投递日期</p>
            <p class="text-gray-600">{{ app.appliedDate }}</p>
          </div>
        </div>

        <!-- 删除按钮（阻止冒泡，避免触发详情弹窗） -->
        <button
          class="justify-self-end rounded p-1 text-gray-300 transition hover:bg-red-50 hover:text-red-500 lg:col-span-1"
          title="删除"
          @click.stop="removeApplication(app.id)"
        >
          <Trash2 class="h-4 w-4" />
        </button>

        <ChevronRight class="hidden h-4 w-4 text-gray-300" />
      </div>

    </div>

    <!-- 时间线视图 -->
    <div v-else class="relative">
      <div class="absolute left-4 top-0 h-full w-px bg-gray-200"></div>
      <div class="space-y-4">
        <div v-for="app in timelineApps" :key="app.id" class="relative flex gap-4">
          <div class="relative z-10 flex h-8 w-8 shrink-0 items-center justify-center rounded-full border-2 border-white" :class="kanbanStatusConfig[app.currentStatus].color.replace('text-', 'bg-')">
            <span class="text-[10px] font-bold text-white">{{ app.appliedDate.slice(8) }}</span>
          </div>
          <div class="flex-1 cursor-pointer rounded-lg border border-gray-200 bg-white p-3 transition hover:border-personal-300 hover:shadow-sm" @click="openDetail(app)">
            <div class="flex items-center justify-between">
              <div>
                <h3 class="text-sm font-semibold text-gray-800">{{ app.position }} @ {{ app.company }}</h3>
                <p class="mt-0.5 text-xs text-gray-400">{{ [app.location, displayApplicationSalary(app), displayApplicationSource(app)].filter(Boolean).join(' / ') }}</p>
          <p v-if="nextTask(app.id)" class="next-task" :class="{ late: Date.parse(nextTask(app.id)!.remindAt) < now }"><Bell :size="13"/>{{ taskLabel(app.id) }}</p>
              </div>
              <div class="flex items-center gap-2">
                <span class="rounded px-2 py-0.5 text-[10px] font-medium" :class="kanbanStatusConfig[app.currentStatus].bgColor + ' ' + kanbanStatusConfig[app.currentStatus].color">
                  {{ kanbanStatusConfig[app.currentStatus].title }}
                </span>
                <!-- 删除按钮（阻止冒泡） -->
                <button
                  class="rounded p-1 text-gray-300 transition hover:bg-red-50 hover:text-red-500"
                  title="删除"
                  @click.stop="removeApplication(app.id)"
                >
                  <Trash2 class="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
            <!-- 状态历史 -->
            <div class="mt-2 flex flex-wrap gap-1.5">
              <span v-for="(hist, i) in app.statusHistory" :key="i" class="flex items-center gap-1 text-[10px] text-gray-400">
                <Clock class="h-2 w-2" />
                {{ kanbanStatusConfig[hist.toStatus].title }}
                <span class="text-gray-300">{{ new Date(hist.changedAt).toLocaleDateString('zh-CN', { month: 'short', day: 'numeric' }) }}</span>
                <span v-if="i < app.statusHistory.length - 1" class="text-gray-300">→</span>
              </span>
            </div>
          </div>
        </div>
      </div>
    </div>
    </template>

    <!-- 详情弹窗 -->
    <teleport to="body">
      <div v-if="showDetail && selectedApp" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" @click.self="showDetail = false">
        <div role="dialog" aria-modal="true" aria-labelledby="application-detail-title" class="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-lg bg-white p-5 shadow-2xl animate-scale-in">
          <div class="flex items-start justify-between">
            <div>
              <h2 id="application-detail-title" class="text-base font-bold text-gray-800">{{ selectedApp.position }}</h2>
              <p class="mt-0.5 text-xs text-gray-500">{{ selectedApp.company }} · {{ selectedApp.location }}</p>
            </div>
            <button class="ml-auto mr-3 shrink-0 p-2 text-sm text-personal-700" @click="openForm(selectedApp)">编辑岗位</button>
            <button aria-label="关闭详情" class="p-2 text-gray-400 hover:text-gray-600" @click="showDetail = false">
              <X class="h-4 w-4" />
            </button>
          </div>

          <div class="mt-4 grid grid-cols-2 gap-2 text-xs">
            <div class="rounded bg-gray-50 p-2">
              <p class="text-gray-400">薪资</p>
              <p class="font-medium text-personal-600">{{ displayApplicationSalary(selectedApp) }}</p>
            </div>
            <div class="rounded bg-gray-50 p-2">
              <p class="text-gray-400">渠道</p>
              <p class="font-medium text-gray-700">{{ displayApplicationSource(selectedApp) }}</p>
            </div>
            <div class="rounded bg-gray-50 p-2">
              <p class="text-gray-400">投递日期</p>
              <p class="font-medium text-gray-700">{{ wasSubmitted(selectedApp) ? selectedApp.appliedDate : '尚未投递' }}</p>
            </div>
            <div class="rounded bg-gray-50 p-2">
              <p class="text-gray-400">匹配度</p>
              <p class="font-medium" :class="selectedApp.matchScore && selectedApp.matchScore >= 85 ? 'text-green-600' : 'text-amber-600'">{{ selectedApp.matchScore == null ? '—' : `${selectedApp.matchScore}%` }}</p>
            </div>
          </div>

          <section class="mt-4 border-t border-gray-100 pt-4">
            <div class="mb-2 flex items-center justify-between">
              <p class="text-xs font-medium text-gray-700">职位详情</p>
              <a
                v-if="resumeWebLink(selectedApp.jobUrl)"
                :href="resumeWebLink(selectedApp.jobUrl)"
                target="_blank"
                rel="noopener noreferrer"
                class="inline-flex items-center gap-1 text-xs text-personal-700 hover:underline"
                @click.stop
              >
                <ExternalLink class="h-3 w-3" /> 打开原职位
              </a>
            </div>
            <p v-if="selectedApp.jobDescription" class="max-h-44 overflow-y-auto whitespace-pre-wrap rounded-md bg-gray-50 p-3 text-xs leading-5 text-gray-600">{{ selectedApp.jobDescription }}</p>
            <p v-else class="rounded-md bg-gray-50 p-3 text-xs text-gray-400">尚未填写职位描述</p>
          </section>

          <router-link v-if="selectedApp.interviewDate || ['applied', 'viewed', 'interviewing'].includes(selectedApp.currentStatus)" class="mt-3 inline-flex rounded-md border px-3 py-2 text-sm text-personal-700" :to="{ name: 'interview', query: { applicationId: selectedApp.id } }">{{ selectedApp.interviewDate ? '编辑面试安排' : '安排面试' }}</router-link>
          <router-link v-for="(round, index) in roundsOf(selectedApp)" :key="index"
            :to="{ name: 'interview', query: { applicationId: selectedApp.id, round: index } }"
            class="mt-2 flex items-center gap-2 rounded bg-personal-50 p-2 text-xs text-personal-700">
            <Calendar class="h-4 w-4" /> 第 {{ index + 1 }} 轮 · {{ new Date(round.interviewDate).toLocaleString('zh-CN') }}
          </router-link>

          <section class="mt-4 border-t border-gray-100 pt-4" aria-labelledby="reminders-title">
            <div class="mb-2 flex items-center justify-between">
              <p id="reminders-title" class="text-xs font-medium text-gray-700">跟进提醒</p>
              <button class="flex items-center gap-1 text-xs text-personal-700 hover:underline" @click="showReminderForm ? resetReminder() : showReminderForm = true"><Bell class="h-3 w-3" /> {{ showReminderForm ? '取消' : '新建' }}</button>
            </div>
            <form v-if="showReminderForm" class="mb-3 space-y-2 border border-personal-100 bg-personal-50 p-3" @submit.prevent="createReminder">
              <input v-model="reminder.title" aria-label="提醒标题" class="w-full border border-gray-200 px-2 py-1.5 text-xs" placeholder="提醒标题" />
              <input v-model="reminder.remindAt" aria-label="提醒时间" type="datetime-local" class="w-full border border-gray-200 px-2 py-1.5 text-xs" />
              <input v-model="reminder.note" aria-label="提醒备注" class="w-full border border-gray-200 px-2 py-1.5 text-xs" placeholder="备注（可选）" />
              <button class="rounded bg-personal-700 px-3 py-2 text-xs text-white" :disabled="savingReminder">保存提醒</button>
            </form>
            <p v-if="appReminders.length === 0" class="text-xs text-gray-400">尚无提醒</p>
            <p v-if="reminderError" role="alert" class="py-2 text-xs text-red-700">{{ reminderError }}</p>
            <div v-for="item in appReminders" :key="item.id" class="reminder-row">
              <div class="min-w-0 flex-1">
                <strong :class="{ 'line-through text-gray-500': item.status === 'completed' }">{{ item.title }}</strong>
                <p>{{ new Date(item.remindAt).toLocaleString('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }) }}</p>
                <p v-if="item.note">{{ item.note }}</p>
              </div>
              <button v-if="item.status === 'pending'" :disabled="showReminderForm" @click="editReminder(item)">改期</button>
              <button v-if="item.status !== 'cancelled'" :disabled="showReminderForm" @click="toggleReminder(item)">{{ item.status === 'pending' ? '完成提醒' : '撤销完成' }}</button>
            </div>
          </section>

          <section class="mt-4 rounded-md border border-gray-200 p-3 text-xs">
            <h3 class="mb-2 font-semibold text-gray-800">投递版本</h3>
            <template v-if="selectedApp.submittedResume">
              <p>{{ selectedApp.submittedResume.title }} · {{ wasSubmitted(selectedApp) ? selectedApp.appliedDate : '尚未投递' }}</p>
              <p class="mt-1 text-gray-500">已保存投递时的正文与模板。修改或删除原简历不会改变此快照。</p>
              <router-link class="mr-4 mt-2 inline-block rounded-md bg-personal-700 px-3 py-2 text-white" :to="{ name: 'submission', params: { applicationId: selectedApp.id } }">查看投递快照</router-link>
              <button class="mt-2 text-personal-700 hover:underline" :disabled="store.loading.submitting" @click="restoreSubmittedCopy">创建副本并在工作台查看</button>
            </template>
            <p v-else-if="wasSubmitted(selectedApp)" class="text-gray-500">版本未知 · 这次投递未保存简历快照</p>
            <template v-else>
              <select v-model="chosenResume" aria-label="选择投递简历" class="w-full rounded border border-gray-200 p-2">
                <option value="">外部简历或版本未知</option>
                <option v-for="resume in store.resumes" :key="resume.id" :value="resume.id">{{ resume.title }}</option>
              </select>
              <p class="mt-2 text-gray-500">首次标记已投递或后续进度时，保存所选简历的已保存版本，不含未保存草稿。</p>
            </template>
          </section>
          <!-- 状态变更按钮 -->
          <div class="mt-4">
            <p class="mb-2 text-xs font-medium text-gray-700">变更状态</p>
            <div class="flex flex-wrap gap-1.5" role="group" aria-label="Manual application status">
              <button
                v-for="status in detailStatusOptions"
                :disabled="status === selectedApp.currentStatus || (status === 'pending' && wasSubmitted(selectedApp))"
                :key="status"
                class="rounded px-2 py-1 text-[10px] font-medium transition"
                :class="selectedApp.currentStatus === status
                  ? kanbanStatusConfig[status].bgColor + ' ' + kanbanStatusConfig[status].color + ' ring-1 ring-current'
                  : 'bg-gray-50 text-gray-500 hover:bg-gray-100'"
                @click="changeStatus(selectedApp.id, status)"
              >
                {{ kanbanStatusConfig[status].title }}
              </button>
            </div>
          </div>

          <!-- 状态历史 -->
          <div class="mt-4">
            <p class="mb-2 text-xs font-medium text-gray-700">状态变更历史</p>
            <div class="space-y-2">
              <div v-for="(hist, idx) in selectedApp.statusHistory" :key="idx" class="flex gap-2 text-xs">
                <div class="flex flex-col items-center">
                  <div class="h-2 w-2 rounded-full bg-personal-500"></div>
                  <div v-if="idx < selectedApp.statusHistory.length - 1" class="h-4 w-px bg-gray-200"></div>
                </div>
                <div>
                  <span class="font-medium text-gray-700">{{ kanbanStatusConfig[hist.toStatus].title }}</span>
                  <span class="ml-2 text-gray-400">{{ new Date(hist.changedAt).toLocaleString('zh-CN', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' }) }}</span>
                  <p v-if="hist.note" class="text-gray-400">{{ hist.note }}</p>
                </div>
              </div>
            </div>
          </div>

          <div class="mt-4 flex gap-2">
            <button
              class="flex flex-1 items-center justify-center gap-1 rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50 disabled:opacity-50 disabled:cursor-not-allowed"
              :disabled="!resumeWebLink(selectedApp.jobUrl)"
              @click="openJobUrl(selectedApp.jobUrl)"
            >
              <ExternalLink class="h-3 w-3" /> 查看职位
            </button>
            <button
              class="flex items-center justify-center gap-1 rounded border border-red-200 px-3 py-1.5 text-xs text-red-500 hover:bg-red-50"
              @click="removeApplication(selectedApp.id)"
            >
              <Trash2 class="h-3 w-3" /> 删除
            </button>
            <button class="flex-1 rounded bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800" @click="showDetail = false">关闭</button>
          </div>
        </div>
      </div>
    </teleport>

    <!-- 添加投递弹窗 -->
    <teleport to="body">
      <div v-if="showAddForm" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" @click.self="closeForm">
        <div role="dialog" aria-modal="true" aria-labelledby="job-heading" @keydown.esc="closeForm" class="max-h-[90dvh] overflow-auto w-full max-w-md rounded-lg bg-white p-5 shadow-2xl animate-scale-in">
          <div class="flex items-start justify-between">
            <h2 id="job-heading" class="text-base font-bold text-gray-800">{{ editingId ? '编辑岗位' : '添加投递记录' }}</h2>
            <button class="text-gray-400 hover:text-gray-600" @click="closeForm">
              <X class="h-4 w-4" />
            </button>
          </div>
          <div class="mt-4 space-y-3">
            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700" for="job-company">公司名称 *</label>
              <input v-model.trim="newApp.company" id="job-company" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：字节跳动" />
            </div>
            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700" for="job-position">职位 *</label>
              <input v-model.trim="newApp.position" id="job-position" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：高级产品经理" />
            </div>
            <div class="grid grid-cols-2 gap-3">
              <div>
                <label class="mb-1 block text-xs font-medium text-gray-700" for="job-location">城市</label>
                <input v-model="newApp.location" id="job-location" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="北京" />
              </div>
              <div>
                <label class="mb-1 block text-xs font-medium text-gray-700" for="job-salaryRange">薪资范围</label>
                <input v-model="newApp.salaryRange" id="job-salaryRange" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="25-40K" />
              </div>
            </div>
            <label class="block text-xs text-gray-600">职位链接
              <input v-model.trim="newApp.jobUrl" type="url" placeholder="https://" class="mt-1 w-full rounded-md border border-gray-200 p-2 text-sm" />
            </label>
            <label class="block text-xs text-gray-600">职位描述（JD）
              <textarea v-model.trim="newApp.jobDescription" rows="3" maxlength="20000" placeholder="粘贴岗位职责和要求" class="mt-1 w-full rounded-md border border-gray-200 p-3 text-sm" />
            </label>
            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700" for="job-channel">投递渠道</label>
              <select v-model="newApp.channel" id="job-channel" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none">
                <option value="manual">手动录入</option>
                <option v-if="newApp.channel !== 'manual' && !channelLabels[newApp.channel]" :value="newApp.channel">{{ displayJobSource(newApp.channel) }}</option>
                <option value="boss">BOSS直聘</option>
                <option value="referral">内推</option>
                <option value="lagou">拉勾</option>
                <option value="liepin">猎聘</option>
                <option value="zhilian">智联</option>
              </select>
            </div>
          </div>
          <p v-if="formError" role="alert" class="mt-3 text-sm text-red-700">{{ formError }}</p>
          <div class="mt-5 flex gap-2">
            <button class="flex-1 rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50" @click="closeForm">取消</button>
            <button class="flex-1 rounded bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800" :disabled="store.loading.submitting || !newApp.company || !newApp.position" :class="{ 'opacity-50 cursor-not-allowed': store.loading.submitting || !newApp.company || !newApp.position }" @click="submitAddApp">
              <Loader2 v-if="store.loading.submitting" class="h-3 w-3 animate-spin" />
              {{ editingId ? '保存岗位' : '确认添加' }}
            </button>
          </div>
        </div>
      </div>
    </teleport>
  </div>
</template>

<style scoped>
.follow-strip, .follow-strip span, .follow-strip button, .next-task, .reminder-row { display: flex; align-items: center; gap: 7px; }
.follow-strip { margin-bottom: 16px; padding: 6px 10px; border-block: 1px solid #dae5e4; color: #415b5a; font-size: 13px; flex-wrap: wrap; }
.follow-strip button, .reminder-row button { padding: 7px 10px; border-radius: 6px; color: #15655b; }
.follow-strip button:hover, .reminder-row button:hover { background: #e4f1ee; }
.follow-strip button[aria-pressed=true] { background: #155e55; color: white; }
.next-task { margin-top: 7px; font-size: 13px; color: #13665b; overflow-wrap: anywhere; }
.next-task.late { color: #a34613; }
.next-task svg { flex: none; }
.reminder-row { padding: 10px 0; border-top: 1px solid #e6eeec; font-size: 13px; overflow-wrap: anywhere; }
.reminder-row p { color: #52646a; }
.reminder-row button:disabled { opacity: .45; }
@media(max-width: 520px) {
  .follow-strip { gap: 3px; padding-inline: 0; justify-content: space-between; }
  .follow-strip button, .reminder-row button { padding-inline: 5px; }
}
</style>
