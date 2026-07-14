<script setup lang="ts">
import { ref, computed } from 'vue'
import { useAppStore } from '@/stores/app'
import { useToast } from '@/composables/useToast'
import type { Application } from '@/types'
import {
  Calendar, Clock, MapPin, ChevronLeft, ChevronRight, Plus, X, Loader2,
  Video, Phone, Building, Edit3, Save, Info,
} from 'lucide-vue-next'

const store = useAppStore()
const toast = useToast()

// 日历当前月份
const currentMonth = ref(new Date())

/** 所有有面试的投递记录 */
const interviewApps = computed(() => {
  return store.applications.filter(
    (a) => a.interviewDate && (a.currentStatus === 'interviewing' || a.currentStatus === 'offer'),
  )
})

/** 即将到来的面试（按时间排序） */
const upcomingInterviews = computed(() => {
  const now = new Date()
  return interviewApps.value
    .filter((a) => new Date(a.interviewDate!) >= now)
    .sort((a, b) => new Date(a.interviewDate!).getTime() - new Date(b.interviewDate!).getTime())
})

/** 已完成的面试 */
const pastInterviews = computed(() => {
  const now = new Date()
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

  const days: { date: Date; isCurrentMonth: boolean; interviews: Application[] }[] = []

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

function getInterviewsForDate(date: Date): Application[] {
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
  const today = new Date()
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

function openEditForm(app: Application) {
  editingApp.value = app
  const dt = app.interviewDate ? new Date(app.interviewDate) : new Date()
  editForm.value = {
    interviewDate: dt.toISOString().slice(0, 10),
    interviewTime: dt.toTimeString().slice(0, 5),
    interviewType: 'onsite',
    location: app.location || '',
    notes: app.notes || '',
  }
  showEditForm.value = true
}

async function saveInterview() {
  if (!editingApp.value) return
  const datetime = new Date(`${editForm.value.interviewDate}T${editForm.value.interviewTime}:00`)
  await store.updateApplicationStatus(editingApp.value.id, 'interviewing')
  // 更新面试信息（通过 updateApplicationStatus 之外的途径）
  // 由于本地版 API update 支持任意字段，这里直接调用 store 的方法
  try {
    // 通过 store 内部方法更新（这里简化处理，直接更新 notes 和 interviewDate）
    const { api } = await import('@/api')
    await api.tracking.update(editingApp.value.id, {
      interviewDate: datetime.toISOString(),
      notes: editForm.value.notes ? `[面试-${editForm.value.interviewType}] ${editForm.value.location} | ${editForm.value.notes}` : `[面试-${editForm.value.interviewType}] ${editForm.value.location}`,
    } as any)
    // 刷新列表
    await store.fetchApplications()
    toast.success('面试信息已保存')
    showEditForm.value = false
  } catch (e) {
    toast.error('保存失败')
  }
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
  <div class="mx-auto max-w-6xl p-6 font-mono">
    <!-- 标题 -->
    <div class="mb-6">
      <h1 class="flex items-center gap-2 text-lg font-bold text-gray-800">
        <Calendar class="h-5 w-5 text-personal-600" /> 面试管理
      </h1>
      <p class="mt-1 text-xs text-gray-400">日历视图管理面试安排 · 共 {{ interviewApps.length }} 场面试</p>
    </div>

    <!-- 合规提示 -->
    <div class="mb-4 flex items-start gap-2 rounded-lg border border-blue-200 bg-blue-50 p-3">
      <Info class="mt-0.5 h-4 w-4 shrink-0 text-blue-500" />
      <div class="text-xs leading-relaxed text-blue-700">
        <p class="font-medium">使用提示</p>
        <p class="mt-0.5">面试信息由你手动维护，系统不会自动获取招聘平台的面试通知。请在收到面试邀请后，到对应投递记录中补充面试时间与地点。</p>
      </div>
    </div>

    <div class="grid grid-cols-12 gap-4">
      <!-- 日历视图 -->
      <div class="col-span-8">
        <div class="rounded-lg border border-gray-200 bg-white p-4">
          <!-- 日历头部 -->
          <div class="mb-4 flex items-center justify-between">
            <h2 class="text-sm font-semibold text-gray-800">
              {{ currentMonth.getFullYear() }}年 {{ monthLabels[currentMonth.getMonth()] }}
            </h2>
            <div class="flex items-center gap-1">
              <button class="rounded p-1 text-gray-400 hover:bg-gray-100 hover:text-gray-600" @click="prevMonth">
                <ChevronLeft class="h-4 w-4" />
              </button>
              <button class="rounded px-2 py-1 text-[10px] text-gray-500 hover:bg-gray-100" @click="goToday">今天</button>
              <button class="rounded p-1 text-gray-400 hover:bg-gray-100 hover:text-gray-600" @click="nextMonth">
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
              class="relative min-h-[64px] rounded border p-1 text-[10px]"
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
                <div
                  v-for="iv in day.interviews"
                  :key="iv.id"
                  class="cursor-pointer truncate rounded bg-personal-50 px-1 py-0.5 text-[9px] text-personal-700 hover:bg-personal-100"
                  :title="`${iv.company} - ${iv.position}`"
                  @click="openEditForm(iv)"
                >
                  {{ new Date(iv.interviewDate!).toTimeString().slice(0, 5) }} {{ iv.company }}
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 即将到来的面试 -->
      <div class="col-span-4 space-y-3">
        <div>
          <h3 class="mb-2 flex items-center gap-1 text-xs font-semibold text-gray-700">
            <Clock class="h-3 w-3 text-personal-600" /> 即将到来 ({{ upcomingInterviews.length }})
          </h3>
          <div class="space-y-2">
            <div
              v-for="app in upcomingInterviews.slice(0, 5)"
              :key="app.id"
              class="cursor-pointer rounded-lg border border-gray-200 bg-white p-2.5 transition hover:border-personal-300"
              @click="openEditForm(app)"
            >
              <div class="flex items-start justify-between">
                <div class="flex-1">
                  <p class="text-xs font-semibold text-gray-800">{{ app.company }}</p>
                  <p class="text-[10px] text-gray-500">{{ app.position }}</p>
                </div>
                <span class="rounded bg-personal-50 px-1 py-0.5 text-[9px] font-medium text-personal-700">
                  {{ new Date(app.interviewDate!).toLocaleDateString('zh-CN', { month: 'short', day: 'numeric' }) }}
                </span>
              </div>
              <p class="mt-1 flex items-center gap-1 text-[10px] text-gray-400">
                <Clock class="h-2.5 w-2.5" /> {{ new Date(app.interviewDate!).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }) }}
              </p>
            </div>
            <div v-if="upcomingInterviews.length === 0" class="rounded-lg border border-dashed border-gray-200 p-4 text-center text-[10px] text-gray-300">
              暂无即将到来的面试
            </div>
          </div>
        </div>

        <div>
          <h3 class="mb-2 flex items-center gap-1 text-xs font-semibold text-gray-700">
            <Clock class="h-3 w-3 text-gray-400" /> 已完成 ({{ pastInterviews.length }})
          </h3>
          <div class="space-y-2">
            <div
              v-for="app in pastInterviews.slice(0, 5)"
              :key="app.id"
              class="cursor-pointer rounded-lg border border-gray-100 bg-gray-50 p-2.5 opacity-75 transition hover:opacity-100"
              @click="openEditForm(app)"
            >
              <div class="flex items-start justify-between">
                <div class="flex-1">
                  <p class="text-xs font-semibold text-gray-600">{{ app.company }}</p>
                  <p class="text-[10px] text-gray-400">{{ app.position }}</p>
                </div>
                <span class="rounded bg-gray-100 px-1 py-0.5 text-[9px] text-gray-500">
                  {{ new Date(app.interviewDate!).toLocaleDateString('zh-CN', { month: 'short', day: 'numeric' }) }}
                </span>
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
      <div v-if="showEditForm && editingApp" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" @click.self="showEditForm = false">
        <div class="w-full max-w-md rounded-lg bg-white p-5 shadow-2xl animate-scale-in">
          <div class="flex items-start justify-between">
            <div>
              <h2 class="text-base font-bold text-gray-800">编辑面试信息</h2>
              <p class="mt-0.5 text-xs text-gray-500">{{ editingApp.company }} - {{ editingApp.position }}</p>
            </div>
            <button class="text-gray-400 hover:text-gray-600" @click="showEditForm = false">
              <X class="h-4 w-4" />
            </button>
          </div>

          <div class="mt-4 space-y-3">
            <div class="grid grid-cols-2 gap-3">
              <div>
                <label class="mb-1 block text-xs font-medium text-gray-700">面试日期</label>
                <input v-model="editForm.interviewDate" type="date" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" />
              </div>
              <div>
                <label class="mb-1 block text-xs font-medium text-gray-700">面试时间</label>
                <input v-model="editForm.interviewTime" type="time" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" />
              </div>
            </div>

            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">面试形式</label>
              <div class="grid grid-cols-3 gap-2">
                <button
                  v-for="(label, key) in interviewTypeLabels"
                  :key="key"
                  class="flex items-center justify-center gap-1 rounded-md border px-2 py-1.5 text-xs transition"
                  :class="editForm.interviewType === key ? 'border-personal-500 bg-personal-50 text-personal-700' : 'border-gray-200 text-gray-500 hover:bg-gray-50'"
                  @click="editForm.interviewType = key as any"
                >
                  <component :is="interviewTypeIcons[key]" class="h-3 w-3" /> {{ label }}
                </button>
              </div>
            </div>

            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">面试地点/链接</label>
              <input v-model="editForm.location" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：北京市朝阳区xx大厦 / 腾讯会议链接" />
            </div>

            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">备注</label>
              <textarea v-model="editForm.notes" class="h-20 w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：面试官姓名、需准备的材料等"></textarea>
            </div>
          </div>

          <div class="mt-5 flex gap-2">
            <button class="flex-1 rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50" @click="showEditForm = false">取消</button>
            <button class="flex flex-1 items-center justify-center gap-1 rounded bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800" @click="saveInterview">
              <Save class="h-3 w-3" /> 保存
            </button>
          </div>
        </div>
      </div>
    </teleport>
  </div>
</template>
