<script setup lang="ts">
import { ref, computed, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useFollowUps } from '@/composables/useFollowUps'
import { useAppStore } from '@/stores/app'
import { useToast } from '@/composables/useToast'
import { roundsOf } from '@/utils/interviewRounds'
import type { Application } from '@/types'
import {
  Calendar, Clock, ChevronLeft, ChevronRight, Plus, X,
  Video, Phone, Building, Save,
} from 'lucide-vue-next'

const store = useAppStore()
const toast = useToast()
const route = useRoute()
const router = useRouter()
const { now: clock } = useFollowUps()
const candidates = computed(() => store.applications.filter(app => ['applied', 'viewed', 'interviewing'].includes(app.currentStatus) || app.interviewDate))

// 日历当前月份
const currentMonth = ref(new Date())

/** 所有有面试的投递记录 */
const interviewApps = computed(() => store.applications.flatMap(app =>
  roundsOf(app).map((item, round) => ({ ...app, ...item, interviewDetails: item.interviewDetails, round }))
    .filter(item => Number.isFinite(Date.parse(item.interviewDate))),
))
type Appointment = typeof interviewApps.value[number]
function editRound(item: Appointment) {
  const source = store.applications.find(app => app.id === item.id)
  if (source) openEditForm(source, item.round)
}

/** 即将到来的面试（按时间排序） */
const upcomingInterviews = computed(() => {
  const now = new Date(clock.value)
  return interviewApps.value
    .filter((a) => new Date(a.interviewDate!) >= now)
    .sort((a, b) => new Date(a.interviewDate!).getTime() - new Date(b.interviewDate!).getTime())
})

/** 已完成的面试 */
const pastInterviews = computed(() => {
  const now = new Date(clock.value)
  return interviewApps.value
    .filter((a) => new Date(a.interviewDate!) < now)
    .sort((a, b) => new Date(b.interviewDate!).getTime() - new Date(a.interviewDate!).getTime())
})

// 日历相关
const weekDays = ['日', '一', '二', '三', '四', '五', '六']
const monthLabels = ['一月', '二月', '三月', '四月', '五月', '六月', '七月', '八月', '九月', '十月', '十一月', '十二月']

/** 当前月份的日历网格 */
const calendarDays = computed(() => {
  const year = currentMonth.value.getFullYear()
  const month = currentMonth.value.getMonth()
  const firstDay = new Date(year, month, 1)
  const lastDay = new Date(year, month + 1, 0)
  const startWeekday = firstDay.getDay()
  const daysInMonth = lastDay.getDate()

  const days: { date: Date; isCurrentMonth: boolean; interviews: Appointment[] }[] = []

  // 上月填充
  for (let i = startWeekday - 1; i >= 0; i--) {
    const d = new Date(year, month, -i)
    days.push({ date: d, isCurrentMonth: false, interviews: getInterviewsForDate(d) })
  }
  // 当月
  for (let i = 1; i <= daysInMonth; i++) {
    const d = new Date(year, month, i)
    days.push({ date: d, isCurrentMonth: true, interviews: getInterviewsForDate(d) })
  }
  // 下月填充至 6 行
  const remaining = 42 - days.length
  for (let i = 1; i <= remaining; i++) {
    const d = new Date(year, month + 1, i)
    days.push({ date: d, isCurrentMonth: false, interviews: getInterviewsForDate(d) })
  }
  return days
})

function getInterviewsForDate(date: Date): Appointment[] {
  return interviewApps.value.filter((a) => {
    const d = new Date(a.interviewDate!)
    return d.getFullYear() === date.getFullYear() &&
           d.getMonth() === date.getMonth() &&
           d.getDate() === date.getDate()
  })
}

function prevMonth() {
  currentMonth.value = new Date(currentMonth.value.getFullYear(), currentMonth.value.getMonth() - 1, 1)
}

function nextMonth() {
  currentMonth.value = new Date(currentMonth.value.getFullYear(), currentMonth.value.getMonth() + 1, 1)
}

function goToday() {
  currentMonth.value = new Date()
}

function isToday(date: Date) {
  const today = new Date(clock.value)
  return date.getFullYear() === today.getFullYear() &&
         date.getMonth() === today.getMonth() &&
         date.getDate() === today.getDate()
}

// 编辑弹窗
const showEditForm = ref(false)
const editingApp = ref<Application | null>(null)
const editForm = ref({
  interviewDate: '',
  interviewTime: '',
  interviewType: 'onsite' as 'onsite' | 'video' | 'phone',
  location: '',
  notes: '',
})

const saving = ref(false)
const error = ref('')
const editor = ref<HTMLDialogElement>()
function localDate(dt: Date) {
  return [dt.getFullYear(), String(dt.getMonth() + 1).padStart(2, '0'), String(dt.getDate()).padStart(2, '0')].join('-')
}
const roundIndex = ref(0)
const rounds = computed(() => editingApp.value ? roundsOf(editingApp.value) : [])
function openEditForm(app: Application, index = Math.max(0, roundsOf(app).length - 1)) {
  roundIndex.value = index
  const appointment = roundsOf(app)[index]
  editingApp.value = app
  error.value = ''
  const dt = appointment && Number.isFinite(Date.parse(appointment.interviewDate))
    ? new Date(appointment.interviewDate) : new Date(Date.now() + 3600000)
  // Former versions packed the format, location and notes into one string.
  const legacy = (index === 0 && appointment ? app.notes : undefined)?.match(/^\[面试-(onsite|video|phone)\] (.*?)(?: \| ([\s\S]*))?$/)
  const details = appointment?.interviewDetails
  editForm.value = {
    interviewDate: localDate(dt), interviewTime: dt.toTimeString().slice(0, 5),
    interviewType: details?.format ?? (legacy?.[1] as typeof editForm.value.interviewType) ?? 'onsite',
    location: details?.location ?? legacy?.[2] ?? app.location ?? '',
    notes: details?.notes ?? legacy?.[3] ?? '',
  }
  showEditForm.value = true
  nextTick(() => { if (!editor.value?.open) editor.value?.showModal() })
}
function closeEditor() {
  editor.value?.close()
  showEditForm.value = false
  if (route.query.applicationId) void router.replace({ name: 'interview' })
}
watch(() => route.query.applicationId, id => {
  if (!id) return
  const app = candidates.value.find(item => item.id === id)
  if (app) {
    const index = Number(route.query.round)
    openEditForm(app, Number.isInteger(index) && index >= 0 && index <= roundsOf(app).length ? index : undefined)
  }
  else toast.error('该投递暂时无法安排面试')
}, { immediate: true })
async function saveInterview() {
  if (!editingApp.value || saving.value) return
  const form = editForm.value
  const dt = new Date(`${form.interviewDate}T${form.interviewTime}:00`)
  if (!Number.isFinite(dt.getTime()) || localDate(dt) !== form.interviewDate || dt.toTimeString().slice(0, 5) !== form.interviewTime) {
    error.value = '请填写有效的本地日期和时间'
    return
  }
  saving.value = true
  try {
    await store.scheduleInterview(editingApp.value, roundIndex.value, dt.toISOString(), {
      format: form.interviewType, location: form.location.trim(), notes: form.notes.trim(),
    })
    currentMonth.value = dt
    closeEditor()
    toast.success('面试信息已保存')
  } catch (e) {
    error.value = e instanceof Error && /^(投递记录已变更|该岗位已有)/.test(e.message) ? e.message : '面试未保存，输入已保留。请检查本地存储空间后重试。'
  } finally { saving.value = false }
}

const interviewTypeIcons: Record<string, any> = {
  onsite: Building,
  video: Video,
  phone: Phone,
}

const interviewTypeLabels: Record<string, string> = {
  onsite: '现场面试',
  video: '视频面试',
  phone: '电话面试',
}
</script>

<template>
  <div class="mx-auto max-w-6xl p-6">
    <!-- 标题 -->
    <div class="mb-6">
      <h1 class="flex items-center gap-2 text-lg font-bold text-gray-800">
        <Calendar class="h-5 w-5 text-personal-600" /> 面试管理
      </h1>
      <p class="mt-1 text-xs text-gray-400">日历视图管理面试安排 · 共 {{ interviewApps.length }} 场面试</p>
    </div>

    <div class="mb-5 flex flex-wrap items-center gap-3 text-sm">
      <button v-if="candidates.length" class="btn-personal" @click="openEditForm(candidates.find(app => !app.interviewDate) || candidates[0])"><Plus :size="16"/> 安排面试</button>
      <router-link v-else to="/tracking" class="btn-personal">前往投递管理</router-link>
      <span class="text-gray-500">{{ candidates.length ? '按本地时间显示，点击日程可改期。' : '先将岗位标记为已投递，再安排面试。' }}</span>
    </div>

    <div class="grid lg:grid-cols-12 gap-4">
      <!-- 日历视图 -->
      <div class="min-w-0 lg:col-span-8">
        <div class="rounded-lg border border-gray-200 bg-white p-4">
          <!-- 日历头部 -->
          <div class="mb-4 flex items-center justify-between">
            <h2 class="text-sm font-semibold text-gray-800">
              {{ currentMonth.getFullYear() }}年 {{ monthLabels[currentMonth.getMonth()] }}
            </h2>
            <div class="flex items-center gap-1">
              <button class="rounded p-1 text-gray-400 hover:bg-gray-100 hover:text-gray-600" aria-label="上个月" @click="prevMonth">
                <ChevronLeft class="h-4 w-4" />
              </button>
              <button class="rounded px-2 py-1 text-[10px] text-gray-500 hover:bg-gray-100" @click="goToday">今天</button>
              <button class="rounded p-1 text-gray-400 hover:bg-gray-100 hover:text-gray-600" aria-label="下个月" @click="nextMonth">
                <ChevronRight class="h-4 w-4" />
              </button>
            </div>
          </div>

          <!-- 星期表头 -->
          <div class="grid grid-cols-7 gap-1 mb-1">
            <div v-for="day in weekDays" :key="day" class="text-center text-[10px] font-medium text-gray-400 py-1">
              {{ day }}
            </div>
          </div>

          <!-- 日历网格 -->
          <div class="grid grid-cols-7 gap-1">
            <div
              v-for="(day, i) in calendarDays"
              :key="i"
              class="relative min-w-0 min-h-[46px] sm:min-h-[64px] rounded border px-0 py-1 sm:px-1 text-[10px]"
              :class="[
                day.isCurrentMonth ? 'bg-white border-gray-100' : 'bg-gray-50 border-gray-100 text-gray-300',
                isToday(day.date) ? 'ring-1 ring-personal-400' : '',
              ]"
            >
              <span
                class="inline-block h-4 w-4 text-center leading-4"
                :class="isToday(day.date) ? 'rounded-full bg-personal-600 text-white' : ''"
              >
                {{ day.date.getDate() }}
              </span>
              <!-- 面试标记 -->
              <div class="mt-1 space-y-0.5">
                <button
                  v-for="iv in day.interviews"
                  :key="`${iv.id}-${iv.round}`"
                  class="block w-full cursor-pointer truncate rounded bg-personal-50 px-0 sm:px-1 py-0.5 text-[9px] text-personal-700 hover:bg-personal-100"
                  :title="`${iv.company} - ${iv.position}`"
                  :aria-label="`${iv.company} ${iv.position} 第 ${iv.round + 1} 轮 ${new Date(iv.interviewDate!).toLocaleString('zh-CN')}`"
                  @click="editRound(iv)"
                >
                  {{ new Date(iv.interviewDate!).toTimeString().slice(0, 5) }}<span class="hidden sm:inline"> {{ iv.company }}</span>
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 即将到来的面试 -->
      <div class="min-w-0 lg:col-span-4 space-y-3">
        <div>
          <h3 class="mb-2 flex items-center gap-1 text-xs font-semibold text-gray-700">
            <Clock class="h-3 w-3 text-personal-600" /> 即将到来 ({{ upcomingInterviews.length }})
          </h3>
          <div class="space-y-2">
            <div
              v-for="app in upcomingInterviews"
              :key="`${app.id}-${app.round}`"
              class="cursor-pointer rounded-lg border border-gray-200 bg-white p-2.5 transition hover:border-personal-300"
              role="button" tabindex="0" @keydown.enter="editRound(app)" @keydown.space.prevent="editRound(app)" @click="editRound(app)"
            >
              <div class="flex items-start justify-between">
                <div class="flex-1">
                  <p class="text-xs font-semibold text-gray-800">{{ app.company }}</p>
                  <p class="text-[10px] text-gray-500">{{ app.position }} · 第 {{ app.round + 1 }} 轮</p>
                </div>
                <span class="rounded bg-personal-50 px-1 py-0.5 text-[9px] font-medium text-personal-700">
                  {{ new Date(app.interviewDate!).toLocaleDateString('zh-CN', { month: 'short', day: 'numeric' }) }}
                </span>
              </div>
              <p class="mt-1 flex items-center gap-1 text-[10px] text-gray-400">
                <Clock class="h-2.5 w-2.5" /> {{ new Date(app.interviewDate!).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }) }}
              </p>
              <p v-if="app.interviewDetails" class="mt-1 break-all text-xs text-personal-700">{{ interviewTypeLabels[app.interviewDetails.format] }}<span v-if="app.interviewDetails.location"> · {{ app.interviewDetails.location }}</span></p>
            </div>
            <div v-if="upcomingInterviews.length === 0" class="rounded-lg border border-dashed border-gray-200 p-4 text-center text-[10px] text-gray-300">
              暂无即将到来的面试
            </div>
          </div>
        </div>

        <div>
          <h3 class="mb-2 flex items-center gap-1 text-xs font-semibold text-gray-700">
            <Clock class="h-3 w-3 text-gray-400" /> 历史面试 ({{ pastInterviews.length }})
          </h3>
          <div class="space-y-2">
            <div
              v-for="app in pastInterviews"
              :key="`${app.id}-${app.round}`"
              class="rounded-lg border border-gray-200 bg-white p-3 text-sm"
            >
              <p class="break-words font-semibold">{{ app.company }} · {{ app.position }}</p>
              <p class="mt-1 text-xs text-gray-600">第 {{ app.round + 1 }} 轮 · {{ new Date(app.interviewDate).toLocaleString('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }) }}</p>
              <div class="mt-2 flex items-center justify-between">
                <button class="p-2 text-gray-600" @click="editRound(app)">编辑安排</button>
                <router-link class="rounded-md bg-personal-50 px-3 py-2 font-medium text-personal-700"
                  :to="{ name: 'interview-review', query: { applicationId: app.id, round: app.round + 1 } }">
                  {{ store.interviewReviews.some(item => item.applicationId === app.id && item.round === app.round + 1) ? '查看' : '记录' }}第 {{ app.round + 1 }} 轮复盘
                </router-link>
              </div>
            </div>
            <div v-if="pastInterviews.length === 0" class="rounded-lg border border-dashed border-gray-200 p-4 text-center text-[10px] text-gray-300">
              暂无历史面试
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- 编辑面试弹窗 -->
    <teleport to="body">
      <dialog v-if="showEditForm && editingApp" ref="editor" aria-labelledby="schedule-title" class="m-auto max-h-[90dvh] w-[94vw] max-w-md rounded-xl bg-white p-5 shadow-xl backdrop:bg-black/40" @cancel.prevent="closeEditor">
          <div class="flex items-start justify-between">
            <div>
              <h2 id="schedule-title" class="text-base font-bold text-gray-800">{{ rounds[roundIndex] ? '编辑面试信息' : '安排面试' }}</h2>
              <p class="mt-0.5 text-xs text-gray-500">{{ editingApp.company }} - {{ editingApp.position }}</p>
            </div>
            <button aria-label="关闭面试安排" class="text-gray-400 hover:text-gray-600" @click="closeEditor">
              <X class="h-4 w-4" />
            </button>
          </div>

          <div class="mt-4 space-y-3">
            <select aria-label="面试岗位" :value="editingApp.id" class="w-full rounded-md border p-2 text-sm" @change="openEditForm(candidates.find(app => app.id === ($event.target as HTMLSelectElement).value)!)">
              <option v-for="app in candidates" :key="app.id" :value="app.id">{{ app.company }} · {{ app.position }}{{ app.interviewDate ? '（已安排）' : '' }}</option>
            </select>
            <div v-if="rounds.length" class="flex flex-wrap gap-2" role="group" aria-label="面试轮次">
              <button v-for="(_, index) in rounds" :key="index" :aria-pressed="roundIndex === index"
                class="rounded-md border px-3 py-2 text-sm aria-pressed:bg-personal-700 aria-pressed:text-white"
                @click="index !== roundIndex && openEditForm(editingApp, index)">第 {{ index + 1 }} 轮</button>
              <button class="rounded-md border px-3 py-2 text-sm text-personal-700" :disabled="roundIndex === rounds.length"
                @click="openEditForm(editingApp, rounds.length)">新增第 {{ rounds.length + 1 }} 轮</button>
            </div>
            <p v-if="['viewed','applied'].includes(editingApp.currentStatus)" class="text-xs text-gray-500">保存后投递状态将更新为“面试中”。</p>
            <div class="grid grid-cols-2 gap-3">
              <div>
                <label class="mb-1 block text-xs font-medium text-gray-700">面试日期</label>
                <input aria-label="面试日期" v-model="editForm.interviewDate" type="date" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" />
              </div>
              <div>
                <label class="mb-1 block text-xs font-medium text-gray-700">面试时间</label>
                <input aria-label="面试时间" v-model="editForm.interviewTime" type="time" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" />
              </div>
            </div>

            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">面试形式</label>
              <div class="grid grid-cols-3 gap-2">
                <button
                  v-for="(label, key) in interviewTypeLabels"
                  :key="key"
                  class="flex items-center justify-center gap-1 rounded-md border px-2 py-1.5 text-xs transition"
                  :aria-pressed="editForm.interviewType === key" :class="editForm.interviewType === key ? 'border-personal-500 bg-personal-50 text-personal-700' : 'border-gray-200 text-gray-500 hover:bg-gray-50'"
                  @click="editForm.interviewType = key as any"
                >
                  <component :is="interviewTypeIcons[key]" class="h-3 w-3" /> {{ label }}
                </button>
              </div>
            </div>

            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">面试地点/链接</label>
              <input aria-label="面试地点/链接" v-model="editForm.location" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：北京市朝阳区xx大厦 / 腾讯会议链接" />
            </div>

            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">备注</label>
              <textarea aria-label="备注" v-model="editForm.notes" class="h-20 w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：面试官姓名、需准备的材料等"></textarea>
            </div>
          </div>

          <p v-if="error" role="alert" class="mt-3 text-sm text-red-700">{{ error }}</p>
          <div class="mt-5 flex gap-2">
            <button class="flex-1 rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50" @click="closeEditor">取消</button>
            <button class="flex flex-1 items-center justify-center gap-1 rounded bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800" :disabled="saving" @click="saveInterview">
              <Save class="h-3 w-3" /> 保存
            </button>
          </div>
      </dialog>
    </teleport>
  </div>
</template>
