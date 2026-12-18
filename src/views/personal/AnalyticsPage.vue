<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useFollowUps } from '@/composables/useFollowUps'
import { useAppStore } from '@/stores/app'
import VChart from 'vue-echarts'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart, LineChart, PieChart, ScatterChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent, TitleComponent, DataZoomComponent } from 'echarts/components'
import { BarChart3, TrendingUp, Target, Percent, Activity, Download, Loader2, Bell, Check, Sparkles, AlertCircle } from 'lucide-vue-next'

use([CanvasRenderer, BarChart, LineChart, PieChart, ScatterChart, GridComponent, TooltipComponent, LegendComponent, TitleComponent, DataZoomComponent])

const store = useAppStore()
const d = computed(() => store.dashboardData)
const notificationState = ref(typeof Notification === 'undefined' ? 'unsupported' : Notification.permission)
const { tasks, bucket } = useFollowUps()
const companies = computed(() => new Map(store.applications.map(app => [app.id, app.company])))
const dueReminders = computed(() => [...tasks.value.values()].flat()
  .filter(item => bucket(Date.parse(item.remindAt)) !== 'later')
  .sort((a, b) => Date.parse(a.remindAt) - Date.parse(b.remindAt)))
const overdueReminders = computed(() => dueReminders.value.filter(item => bucket(Date.parse(item.remindAt)) === 'late'))
const todayReminders = computed(() => dueReminders.value.filter(item => bucket(Date.parse(item.remindAt)) === 'today'))

async function enableNotifications() {
  if (typeof Notification === 'undefined') return
  notificationState.value = await Notification.requestPermission()
  if (notificationState.value === 'granted') {
    for (const reminder of overdueReminders.value) {
      new Notification(`ResumePro 提醒：${reminder.title}`, { body: reminder.note || '请及时处理这条手动创建的跟进提醒。' })
    }
  }
}

async function completeReminder(id: string) {
  await store.updateReminder(id, { status: 'completed' })
}

async function generateAiAnalysis() {
  await store.analyzeAnalytics()
}

onMounted(async () => {
  await Promise.all([store.fetchReminders(), store.fetchDashboard()])
})

// 安全访问辅助函数
const safeArr = (val: any) => Array.isArray(val) ? val : []

// 状态中文映射
const statusLabels: Record<string, string> = {
  pending: '待投递', applied: '已投递', viewed: '已查看',
  interviewing: '面试中', offer: 'Offer', rejected: '已拒绝',
}
const statusColors: Record<string, string> = {
  pending: '#94a3b8', applied: '#3b82f6', viewed: '#06b6d4',
  interviewing: '#f59e0b', offer: '#10b981', rejected: '#ef4444',
}

// 渠道中文映射
const channelNameMap: Record<string, string> = {
  boss: 'BOSS直聘', referral: '内推', lagou: '拉勾', liepin: '猎聘', zhilian: '智联', manual: '手动',
}

const stats = computed(() => {
  if (!d.value?.summary) return []
  const s = d.value.summary
  const cr = s.conversionRate || {}
  return [
    { label: '总投递', value: s.totalApplications ?? 0, icon: Target, color: 'personal' },
    { label: '面试数', value: s.totalInterviews ?? 0, icon: Activity, color: 'blue' },
    { label: 'Offer', value: s.totalOffers ?? 0, icon: TrendingUp, color: 'green' },
    { label: '面试率', value: ((cr.interviewRate ?? 0) * 100).toFixed(1) + '%', icon: Percent, color: 'amber' },
  ]
})

const colorMap: Record<string, string> = {
  personal: 'text-personal-600 bg-personal-50',
  blue: 'text-blue-600 bg-blue-50',
  green: 'text-green-600 bg-green-50',
  amber: 'text-amber-600 bg-amber-50',
}

// 状态分布饼图 — 从 statusDistribution 动态生成
const statusOption = computed(() => {
  if (!d.value) return {}
  const dist = safeArr(d.value.statusDistribution)
  return {
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    legend: { bottom: 0, left: 'center', textStyle: { fontSize: 10 } },
    series: [{
      type: 'pie', radius: ['35%', '65%'], center: ['50%', '45%'],
      label: { fontSize: 10 },
      data: dist.map((s: any) => ({
        value: s.count ?? 0,
        name: statusLabels[s.status] || s.status,
        itemStyle: { color: statusColors[s.status] || '#94a3b8' },
      })),
    }],
  }
})

// 渠道效果柱状图 — 从 channelEffectiveness 动态生成
const channelOption = computed(() => {
  if (!d.value) return {}
  const channels = safeArr(d.value.channelEffectiveness)
  const calcRate = (c: any) => c.count > 0 ? Number(((c.interviews ?? 0) / c.count * 100).toFixed(1)) : 0
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: '3%', right: '4%', top: 10, containLabel: true },
    xAxis: {
      type: 'category',
      data: channels.map((c: any) => channelNameMap[c.channel] || c.channel),
      axisLabel: { fontSize: 10, rotate: 15 },
    },
    yAxis: [
      { type: 'value', name: '投递', axisLabel: { fontSize: 10 } },
      { type: 'value', name: '面试率', axisLabel: { fontSize: 10, formatter: '{value}%' } },
    ],
    series: [
      { name: '投递数', type: 'bar', data: channels.map((c: any) => c.count ?? 0), itemStyle: { color: '#0f766e', borderRadius: [3, 3, 0, 0] }, barWidth: '40%' },
      { name: '面试率', type: 'line', yAxisIndex: 1, data: channels.map((c: any) => calcRate(c)), itemStyle: { color: '#f59e0b' }, lineStyle: { width: 2 } },
    ],
  }
})

// 周趋势 — 从 weeklyTrend 动态生成（后端只有 count 字段）
const trendOption = computed(() => {
  if (!d.value) return {}
  const trend = safeArr(d.value.weeklyTrend)
  return {
    tooltip: { trigger: 'axis' },
    legend: { data: ['投递数'], bottom: 0, textStyle: { fontSize: 10 } },
    grid: { left: '3%', right: '4%', top: 10, containLabel: true },
    xAxis: { type: 'category', data: trend.map((w: any) => w.week), boundaryGap: false, axisLabel: { fontSize: 10 } },
    yAxis: { type: 'value', axisLabel: { fontSize: 10 } },
    series: [
      { name: '投递数', type: 'line', smooth: true, data: trend.map((w: any) => w.count ?? 0), areaStyle: { color: 'rgba(15,118,110,0.15)' }, lineStyle: { color: '#0f766e', width: 2 }, itemStyle: { color: '#0f766e' } },
    ],
  }
})

// 渠道面试数对比 — 替代原薪资分布（后端无薪资数据）
const salaryOption = computed(() => {
  if (!d.value) return {}
  const channels = safeArr(d.value.channelEffectiveness)
  return {
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: '3%', right: '4%', top: 10, containLabel: true },
    xAxis: {
      type: 'category',
      data: channels.map((c: any) => channelNameMap[c.channel] || c.channel),
      axisLabel: { fontSize: 10, rotate: 15 },
    },
    yAxis: { type: 'value', axisLabel: { fontSize: 10 } },
    series: [{
      name: '面试数',
      type: 'bar',
      data: channels.map((c: any) => c.interviews ?? 0),
      itemStyle: { borderRadius: [4, 4, 0, 0], color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: '#0f766e' }, { offset: 1, color: '#5eead4' }] } },
      barWidth: '50%',
    }],
  }
})

// 渠道 Offer 数分布 — 替代原类别分布（后端无类别数据）
const categoryOption = computed(() => {
  if (!d.value) return {}
  const channels = safeArr(d.value.channelEffectiveness)
  return {
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, left: 'center', textStyle: { fontSize: 10 } },
    series: [{
      type: 'pie', radius: '60%', center: ['50%', '45%'],
      label: { fontSize: 10 },
      data: channels.map((c: any, i: number) => ({
        value: c.offers ?? 0,
        name: channelNameMap[c.channel] || c.channel,
        itemStyle: { color: ['#0f766e', '#14b8a6', '#2dd4bf', '#5eead4', '#f59e0b', '#3b82f6'][i % 6] },
      })),
    }],
  }
})

// 根据仪表盘数据动态生成 AI 洞察
const insights = computed<string[]>(() => {
  if (!d.value) return ['暂无足够数据生成洞察']
  const result: string[] = []
  const summary = d.value.summary

  // 投递数据洞察
  if (summary && (summary.totalApplications ?? 0) > 0) {
    const cr = summary.conversionRate || {}
    const interviewRate = ((cr.interviewRate ?? 0) * 100).toFixed(1)
    result.push(`共投递 ${summary.totalApplications} 次，面试率 ${interviewRate}%`)
  }

  // 渠道效果洞察 — 找面试数最多的渠道
  const channels = safeArr(d.value.channelEffectiveness)
  if (channels.length > 0) {
    const withRate = channels.map((c: any) => ({
      ...c,
      rate: c.count > 0 ? (c.interviews ?? 0) / c.count : 0,
    }))
    const best = [...withRate].sort((a: any, b: any) => b.rate - a.rate)[0]
    if (best && best.rate > 0) {
      const name = channelNameMap[best.channel] || best.channel
      const rate = (best.rate * 100).toFixed(1)
      result.push(`表现最好的渠道：${name}（面试率 ${rate}%），建议优先使用该渠道投递`)
    }
  }

  // 状态分布洞察
  const dist = safeArr(d.value.statusDistribution)
  if (dist.length > 0) {
    const interviewing = dist.find((s: any) => s.status === 'interviewing')?.count ?? 0
    const offers = dist.find((s: any) => s.status === 'offer')?.count ?? 0
    if (interviewing > 0 || offers > 0) {
      result.push(`当前有 ${interviewing} 场面试进行中，已获得 ${offers} 个 Offer`)
    }
  }

  return result.length > 0 ? result : ['暂无足够数据生成洞察']
})

// 导出报告为 JSON 文件
function exportReport() {
  if (!d.value) return
  const blob = new Blob([JSON.stringify(d.value, null, 2)], { type: 'application/json' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `analytics-report-${new Date().toISOString().slice(0, 10)}.json`
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}
</script>

<template>
  <div class="mx-auto max-w-6xl p-6 font-mono">
    <!-- 标题 -->
    <div class="mb-6 flex items-center justify-between">
      <div>
        <h1 class="flex items-center gap-2 text-lg font-bold text-gray-800">
          <BarChart3 class="h-5 w-5 text-personal-600" /> 数据分析
        </h1>
        <p class="mt-1 text-xs text-gray-400">深度洞察求职数据 · 优化投递策略</p>
      </div>
      <button class="flex items-center gap-1 rounded-md bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800 disabled:cursor-not-allowed disabled:opacity-50" :disabled="store.loading.analyticsInsight" @click="generateAiAnalysis">
        <Loader2 v-if="store.loading.analyticsInsight" class="h-3 w-3 animate-spin" />
        <Sparkles v-else class="h-3 w-3" />
        {{ store.loading.analyticsInsight ? '分析中...' : '生成 AI 分析' }}
      </button>
      <button class="flex items-center gap-1 rounded-md border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50" @click="exportReport">
        <Download class="h-3 w-3" /> 导出报告
      </button>
    </div>

    <!-- 加载状态 -->
    <div v-if="store.loading.dashboard || !d" class="flex justify-center py-24">
      <Loader2 class="h-6 w-6 animate-spin text-personal-500" />
    </div>

    <template v-else>
    <p class="mb-4 text-xs text-gray-500">转化率按实际投递记录计算，待投递不计入。每份投递按历史最高进度统计一次，面试后被拒仍计入面试数。</p>
    <section class="mb-6 rounded-lg border border-amber-200 bg-amber-50 p-4">
      <div class="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 class="flex items-center gap-2 text-sm font-bold text-amber-900"><Bell class="h-4 w-4" /> 今日待办提醒</h2>
          <p class="mt-1 text-xs text-amber-800">包含已逾期和今天剩余的提醒，按跟进时间排序。</p>
        </div>
        <button v-if="notificationState === 'default'" class="rounded border border-amber-300 bg-white px-3 py-1.5 text-xs text-amber-800 hover:bg-amber-100" @click="enableNotifications">开启浏览器提醒</button>
        <span v-else-if="notificationState === 'granted'" class="text-xs text-emerald-700">浏览器提醒已授权</span>
        <span v-else-if="notificationState === 'denied'" class="text-xs text-gray-500">浏览器提醒已被拒绝</span>
      </div>
      <div class="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-3">
        <div class="rounded bg-white/80 p-3"><p class="text-xl font-bold text-amber-800">{{ todayReminders.length }}</p><p class="text-[10px] text-gray-500">今天剩余</p></div>
        <div class="rounded bg-white/80 p-3"><p class="text-xl font-bold text-red-600">{{ overdueReminders.length }}</p><p class="text-[10px] text-gray-500">已经逾期</p></div>
        <div class="rounded bg-white/80 p-3"><p class="text-xl font-bold text-gray-700">{{ dueReminders.length }}</p><p class="text-[10px] text-gray-500">待处理合计</p></div>
      </div>
      <div v-if="dueReminders.length" class="mt-3 space-y-2">
        <div v-for="item in dueReminders" :key="item.id" class="flex items-center justify-between gap-3 rounded bg-white px-3 py-2 text-xs">
          <div><p class="font-medium text-gray-800">{{ companies.get(item.applicationId) }} · {{ item.title }}</p><p class="mt-0.5 text-gray-500">{{ new Date(item.remindAt).toLocaleString('zh-CN') }}{{ item.note ? ` · ${item.note}` : '' }}</p></div>
          <button class="flex shrink-0 items-center gap-1 text-personal-700 hover:underline" @click="completeReminder(item.id)"><Check class="h-3 w-3" /> 完成</button>
        </div>
      </div>
      <p v-else class="mt-3 text-xs text-gray-500">没有到期提醒。</p>
    </section>
    <!-- 统计卡片 -->
    <div class="mb-6 grid grid-cols-4 gap-3">
      <div v-for="s in stats" :key="s.label" class="rounded-lg border border-gray-200 bg-white p-3">
        <div class="flex items-center justify-between">
          <div class="flex h-8 w-8 items-center justify-center rounded-lg" :class="colorMap[s.color]">
            <component :is="s.icon" class="h-4 w-4" />
          </div>
        </div>
        <p class="mt-2 text-xl font-bold text-gray-800">{{ s.value }}</p>
        <p class="text-[10px] text-gray-400">{{ s.label }}</p>
      </div>
    </div>

    <!-- 图表网格 -->
    <div class="grid grid-cols-2 gap-4">
      <!-- 状态分布 -->
      <div class="rounded-lg border border-gray-200 bg-white p-4">
        <h3 class="mb-2 text-xs font-bold text-gray-700">投递状态分布</h3>
        <v-chart :option="statusOption" autoresize style="height: 220px" />
      </div>

      <!-- 渠道效果 -->
      <div class="rounded-lg border border-gray-200 bg-white p-4">
        <h3 class="mb-2 text-xs font-bold text-gray-700">渠道效果分析</h3>
        <v-chart :option="channelOption" autoresize style="height: 220px" />
      </div>

      <!-- 周趋势 -->
      <div class="rounded-lg border border-gray-200 bg-white p-4">
        <h3 class="mb-2 text-xs font-bold text-gray-700">投递趋势 (近5周)</h3>
        <v-chart :option="trendOption" autoresize style="height: 220px" />
      </div>

      <!-- 渠道面试数 -->
      <div class="rounded-lg border border-gray-200 bg-white p-4">
        <h3 class="mb-2 text-xs font-bold text-gray-700">渠道面试数对比</h3>
        <v-chart :option="salaryOption" autoresize style="height: 220px" />
      </div>

      <!-- 渠道 Offer 分布 -->
      <div class="col-span-2 rounded-lg border border-gray-200 bg-white p-4">
        <h3 class="mb-2 text-xs font-bold text-gray-700">渠道 Offer 分布</h3>
        <v-chart :option="categoryOption" autoresize style="height: 220px" />
      </div>
    </div>

    <!-- 数据洞察 -->
    <div class="mt-6 rounded-lg border border-personal-200 bg-personal-50/50 p-4">
      <h3 class="mb-3 flex items-center gap-2 text-xs font-bold text-personal-700">
        <TrendingUp class="h-4 w-4" /> AI 数据洞察
      </h3>
      <div v-if="store.analyticsInsight" class="space-y-4 text-xs text-gray-600">
        <p class="rounded-md bg-white p-3 leading-relaxed text-gray-700">{{ store.analyticsInsight.overview }}</p>
        <div v-if="store.analyticsInsight.insights.length">
          <p class="mb-2 font-bold text-personal-700">关键洞察</p>
          <div class="space-y-2"><div v-for="(insight, i) in store.analyticsInsight.insights" :key="`ai-${i}`" class="flex items-start gap-2"><span class="mt-0.5 text-personal-600">●</span><p>{{ insight }}</p></div></div>
        </div>
        <div v-if="store.analyticsInsight.actions.length">
          <p class="mb-2 font-bold text-personal-700">下一步行动</p>
          <ol class="space-y-2"><li v-for="(action, i) in store.analyticsInsight.actions" :key="`action-${i}`" class="flex gap-2"><span class="font-bold text-personal-700">{{ i + 1 }}.</span><p>{{ action }}</p></li></ol>
        </div>
        <div v-if="store.analyticsInsight.dataQuality.length" class="rounded-md border border-amber-200 bg-amber-50 p-3 text-amber-800"><p class="mb-1 flex items-center gap-1 font-bold"><AlertCircle class="h-3 w-3" /> 建议补充的数据</p><p v-for="item in store.analyticsInsight.dataQuality" :key="item">{{ item }}</p></div>
      </div>
      <div v-else class="rounded-md border border-dashed border-personal-200 bg-white/60 p-4 text-xs text-gray-500">
        AI 分析尚未生成。点击右上角“生成 AI 分析”后，系统才会将投递管理与面试复盘中的本地数据汇总并发送给已配置的模型。
      </div>
      <div v-if="store.analyticsInsight" class="mt-4 border-t border-personal-100 pt-3">
      <p class="mb-2 text-[10px] font-bold text-gray-500">本地规则提示</p>
      <div class="space-y-2 text-xs text-gray-600">
        <div v-for="(insight, i) in insights" :key="i" class="flex items-start gap-2">
          <span class="mt-0.5 text-personal-600">▸</span>
          <p>{{ insight }}</p>
        </div>
      </div>
      </div>
    </div>
    </template>
  </div>
</template>
