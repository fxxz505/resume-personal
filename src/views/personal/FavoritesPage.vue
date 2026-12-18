<script setup lang="ts">
import { ref, computed } from 'vue'
import { useAppStore } from '@/stores/app'
import { useToast } from '@/composables/useToast'
import { displayJobSalary, displayJobSource } from '@/utils/jobPresentation'
import { wasSubmitted } from '@/utils/analyticsContext'
import { jobsApi } from '@/api'
import type { JobListing } from '@/types'
import {
  Heart, ExternalLink, ClipboardList, Trash2, MapPin, Briefcase, GraduationCap,
  Users, Calendar, Star, TrendingUp, X, Plus, Loader2,
} from 'lucide-vue-next'

const store = useAppStore()
const toast = useToast()

/** 已收藏的职位列表 */
const favoriteJobs = computed(() => {
  return store.jobs.filter((j) => store.favoriteJobIds.has(j.id))
})

/** 已投递的职位ID集合 */
const appliedJobIds = computed(() => new Set(store.applications.filter(wasSubmitted).map(a => a.jobId)))
const pendingJobIds = computed(() => new Set(store.applications.filter(a => a.currentStatus === 'pending').map(a => a.jobId)))

const _recordingJobId = ref<string | null>(null)
const selectedFavorite = ref<JobListing | null>(null)

function openFavoriteDetail(job: JobListing) {
  selectedFavorite.value = job
}

/** 取消收藏 */
async function removeFavorite(jobId: string) {
  await store.favoriteJob(jobId)
}

const form = ref<HTMLDialogElement>()
const submission = ref<HTMLDialogElement>()
const emptyJob = () => ({ company: '', position: '', location: '', salaryText: '', jobDescription: '', jobUrl: '' })
const draft = ref(emptyJob())
const formError = ref('')
const resumeId = ref('')
function saveJob() {
  try {
    const job = jobsApi.saveFavorite(draft.value)
    store.jobs.unshift(job)
    store.favoriteJobIds.add(job.id)
    draft.value = emptyJob()
    formError.value = ''
    form.value?.close()
    toast.success('职位已收藏')
  } catch (e) { formError.value = (e as Error).message }
}
function recordApplication(id: string) {
  selectedFavorite.value = store.jobs.find(job => job.id === id) || null
  resumeId.value = ''
  submission.value?.showModal()
}
async function confirmApplication() {
  if (!selectedFavorite.value || _recordingJobId.value) return
  _recordingJobId.value = selectedFavorite.value.id
  try {
    await store.applyToJob(selectedFavorite.value.id, resumeId.value || undefined)
    submission.value?.close()
    selectedFavorite.value = null
  } catch { /* store displays the error */ }
  finally { _recordingJobId.value = null }
}

/** 打开职位原帖 */
function openJobUrl(url?: string) {
  if (url && /^https?:\/\//i.test(url)) {
    window.open(url, '_blank', 'noopener,noreferrer')
    toast.info('已打开招聘平台，请手动投递。投递完成后可点击"记录投递"按钮')
  } else {
    toast.warning('该职位暂无原帖链接')
  }
}

const platformLabels: Record<string, string> = {
  boss: 'BOSS直聘', lagou: '拉勾', liepin: '猎聘', zhilian: '智联',
}

const platformColors: Record<string, string> = {
  boss: 'bg-blue-50 text-blue-600',
  lagou: 'bg-green-50 text-green-600',
  liepin: 'bg-orange-50 text-orange-600',
  zhilian: 'bg-purple-50 text-purple-600',
}

function displayPlatform(platform: string) {
  return displayJobSource(platform)
}

function displaySalary(job: { salaryText?: string; salaryMin: number; salaryMax: number }) {
  return displayJobSalary(job.salaryText, job.salaryMin, job.salaryMax)
}
</script>

<template>
  <div class="mx-auto max-w-6xl p-6 font-mono">
    <!-- 标题 -->
    <div class="mb-6">
      <h1 class="flex items-center gap-2 text-lg font-bold text-gray-800">
        <Heart class="h-5 w-5 text-personal-600" /> 职位收藏
      </h1>
      <p class="mt-1 text-xs text-gray-400">管理你收藏的心仪职位 · 共 {{ favoriteJobs.length }} 个</p>
    </div>

    <button class="mb-5 inline-flex items-center gap-2 rounded-lg bg-personal-700 px-4 py-2 text-sm text-white" @click="form?.showModal()"><Plus class="h-4 w-4"/>收藏职位</button>
    <dialog ref="form" class="job-modal" aria-label="收藏职位">
      <form @submit.prevent="saveJob" @input="formError = ''">
        <h2>收藏职位</h2>
        <label>公司名称<input required v-model.trim="draft.company" maxlength="120" autofocus /></label>
        <label>职位名称<input required v-model.trim="draft.position" maxlength="120" /></label>
        <div class="flex gap-3"><label>地点<input v-model.trim="draft.location" maxlength="80" /></label><label>薪资<input v-model.trim="draft.salaryText" maxlength="60" placeholder="如 15-25K" /></label></div>
        <label>职位链接<input type="url" v-model.trim="draft.jobUrl" placeholder="https://" /></label>
        <label>职位描述（JD）<textarea v-model.trim="draft.jobDescription" rows="5" maxlength="20000" placeholder="粘贴岗位职责和要求" /></label>
        <p v-if="formError" role="alert" class="text-red-700">{{ formError }}</p>
        <footer><button type="button" @click="form?.close()">取消</button><button type="submit">保存收藏</button></footer>
      </form>
    </dialog>
    <dialog ref="submission" class="job-modal" aria-label="记录投递">
      <form @submit.prevent="confirmApplication">
        <h2>记录投递</h2>
        <p>{{ selectedFavorite?.company }} · {{ selectedFavorite?.position }}</p>
        <label>实际投递的简历<select v-model="resumeId"><option value="">不关联简历</option><option v-for="resume in store.resumes" :key="resume.id" :value="resume.id">{{ resume.title }}</option></select></label>
        <p>仅记录已完成的投递。选中简历后会保留最近保存的版本和职位描述。</p>
        <footer><button type="button" @click="submission?.close()">取消</button><button type="submit" :disabled="!!_recordingJobId">确认已投递</button></footer>
      </form>
    </dialog>

    <!-- 加载状态 -->
    <div v-if="store.loading.jobs" class="flex justify-center py-16">
      <Loader2 class="h-6 w-6 animate-spin text-personal-500" />
    </div>

    <template v-else>
      <!-- 空状态 -->
      <div v-if="favoriteJobs.length === 0" class="flex flex-col items-center justify-center py-20 text-gray-500">
        <Heart class="h-12 w-12" />
        <p class="mt-3 text-sm">还没有收藏的职位</p>
        <p class="mt-1 max-w-md text-center text-xs leading-5">点击「收藏职位」粘贴岗位描述，或使用浏览器插件采集。</p>
      </div>

      <!-- 收藏职位列表 -->
      <div v-else class="space-y-3">
        <div
          v-for="job in favoriteJobs"
          :key="job.id"
          class="cursor-pointer rounded-lg border border-gray-200 bg-white p-4 transition hover:border-personal-300 hover:shadow-sm"
          @click="openFavoriteDetail(job)"
        >
          <!-- 头部 -->
          <div class="flex items-start justify-between">
            <div class="flex-1">
              <div class="flex items-center gap-2">
                <h3 class="text-sm font-semibold text-gray-800"><button @click.stop="openFavoriteDetail(job)">{{ job.position }}</button></h3>
                <span class="rounded px-1.5 py-0.5 text-xs font-medium" :class="platformColors[job.platform] || 'bg-teal-50 text-teal-700'">
                  {{ displayPlatform(job.platform) }}
                </span>
                <span v-if="appliedJobIds.has(job.id)" class="rounded bg-green-50 px-1.5 py-0.5 text-xs font-medium text-green-600">
                  已投递
                </span>
              </div>
              <p class="mt-1 text-xs text-gray-500">{{ [job.company, job.companySize, job.companyStage].filter(Boolean).join(' · ') }}</p>
            </div>
            <div class="text-right">
              <p class="text-sm font-bold text-personal-600">{{ displaySalary(job) }}</p>
              <p v-if="job.matchScore" class="text-xs text-gray-400">{{ job.matchScore }}% 匹配</p>
            </div>
          </div>

          <!-- 标签信息 -->
          <div class="mt-3 flex flex-wrap items-center gap-3 text-xs text-gray-500">
            <span v-if="job.location" class="flex items-center gap-1">
              <MapPin class="h-3 w-3" /> {{ job.location }}
            </span>
            <span v-if="job.experienceReq" class="flex items-center gap-1">
              <Briefcase class="h-3 w-3" /> {{ job.experienceReq }}
            </span>
            <span v-if="job.educationReq" class="flex items-center gap-1">
              <GraduationCap class="h-3 w-3" /> {{ job.educationReq }}
            </span>
            <span v-if="job.companySize" class="flex items-center gap-1">
              <Users class="h-3 w-3" /> {{ job.companySize }}
            </span>
            <span class="flex items-center gap-1">
              <Calendar class="h-3 w-3" /> {{ new Date(job.publishedAt).toLocaleDateString('zh-CN') }}
            </span>
            <span v-if="job.hrActive" class="flex items-center gap-1 text-green-600">
              <span class="h-1.5 w-1.5 rounded-full bg-green-500"></span> HR活跃
            </span>
          </div>

          <!-- 职位描述 -->
          <p v-if="job.jobDescription" class="mt-3 line-clamp-2 text-xs leading-5 text-gray-600">{{ job.jobDescription }}</p>

          <!-- 技能匹配 -->
          <div v-if="job.matchedSkills.length > 0" class="mt-2 flex flex-wrap gap-1">
            <span class="rounded bg-green-50 px-1.5 py-0.5 text-xs text-green-600" v-for="skill in job.matchedSkills" :key="skill">
              {{ skill }}
            </span>
          </div>

          <!-- 操作按钮 -->
          <div class="mt-3 flex flex-wrap items-center gap-2 border-t border-gray-100 pt-3">
            <button
              class="flex items-center gap-1 rounded border border-gray-200 px-2.5 py-1 text-xs text-gray-600 transition hover:bg-gray-50"
              v-if="job.jobUrl"
              @click.stop="openJobUrl(job.jobUrl)"
            >
              <ExternalLink class="h-3 w-3" /> 查看原帖
            </button>
            <router-link :to="{ name: 'customization', query: { jobId: job.id } }" class="rounded border px-2 py-1 text-xs text-personal-700" @click.stop>定制简历</router-link>
            <router-link v-if="pendingJobIds.has(job.id)" to="/tracking" class="text-xs text-personal-700" @click.stop>待投递 · 去管理</router-link>
            <button
              v-else-if="!appliedJobIds.has(job.id)"
              class="flex items-center gap-1 rounded bg-personal-700 px-2.5 py-1 text-xs font-medium text-white transition hover:bg-personal-800 disabled:opacity-50"
              :disabled="_recordingJobId === job.id"
              @click.stop="recordApplication(job.id)"
            >
              <Loader2 v-if="_recordingJobId === job.id" class="h-3 w-3 animate-spin" />
              <ClipboardList v-else class="h-3 w-3" /> 记录投递
            </button>
            <button
              class="flex items-center gap-1 rounded border border-red-200 px-2.5 py-1 text-xs text-red-500 transition hover:bg-red-50"
              @click.stop="removeFavorite(job.id)"
            >
              <Trash2 class="h-3 w-3" /> 取消收藏
            </button>
          </div>
        </div>
      </div>
    </template>

    <teleport to="body">
      <div v-if="selectedFavorite" class="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/35 p-4" @click.self="selectedFavorite = null">
        <div role="dialog" aria-modal="true" aria-labelledby="favorite-detail-title" class="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-xl bg-white p-5 shadow-2xl">
          <div class="flex items-start justify-between gap-4">
            <div class="min-w-0">
              <h2 id="favorite-detail-title" class="truncate text-lg font-bold text-gray-800">{{ selectedFavorite.position }}</h2>
              <p class="mt-1 text-sm text-gray-500">{{ selectedFavorite.company || '待补充公司' }} · {{ selectedFavorite.location || '地点待确认' }}</p>
            </div>
            <button class="rounded p-1 text-gray-400 hover:bg-gray-100 hover:text-gray-700" aria-label="关闭职位详情" @click="selectedFavorite = null"><X class="h-5 w-5" /></button>
          </div>

          <div class="mt-5 grid gap-3 sm:grid-cols-2">
            <div class="rounded-lg bg-gray-50 p-3"><p class="text-xs text-gray-400">薪资</p><p class="mt-1 text-sm font-semibold text-personal-700">{{ displaySalary(selectedFavorite) }}</p></div>
            <div class="rounded-lg bg-gray-50 p-3"><p class="text-xs text-gray-400">来源</p><p class="mt-1 break-all text-sm font-semibold text-gray-700">{{ displayPlatform(selectedFavorite.platform) }}</p></div>
            <div class="rounded-lg bg-gray-50 p-3"><p class="text-xs text-gray-400">经验要求</p><p class="mt-1 text-sm text-gray-700">{{ selectedFavorite.experienceReq || '未采集' }}</p></div>
            <div class="rounded-lg bg-gray-50 p-3"><p class="text-xs text-gray-400">学历要求</p><p class="mt-1 text-sm text-gray-700">{{ selectedFavorite.educationReq || '未采集' }}</p></div>
          </div>

          <section class="mt-5 border-t border-gray-100 pt-4">
            <div class="mb-2 flex items-center justify-between"><h3 class="text-sm font-semibold text-gray-800">职位描述</h3><a v-if="selectedFavorite.jobUrl && /^https?:/.test(selectedFavorite.jobUrl)" :href="selectedFavorite.jobUrl" target="_blank" rel="noopener noreferrer" class="inline-flex items-center gap-1 text-xs font-medium text-personal-700 hover:underline"><ExternalLink class="h-3 w-3" /> 打开原职位页</a></div>
            <p v-if="selectedFavorite.jobDescription" class="max-h-64 overflow-y-auto whitespace-pre-wrap rounded-lg bg-gray-50 p-3 text-sm leading-6 text-gray-700">{{ selectedFavorite.jobDescription }}</p>
            <p v-else class="rounded-lg bg-gray-50 p-3 text-sm text-gray-400">该职位没有可用的描述内容。</p>
          </section>

          <div class="mt-5 flex flex-wrap justify-end gap-2 border-t border-gray-100 pt-4">
            <button v-if="!appliedJobIds.has(selectedFavorite.id) && !pendingJobIds.has(selectedFavorite.id)" class="inline-flex items-center gap-1 rounded-md bg-personal-700 px-3 py-2 text-xs font-medium text-white hover:bg-personal-800 disabled:opacity-50" :disabled="_recordingJobId === selectedFavorite.id" @click="recordApplication(selectedFavorite.id)"><Loader2 v-if="_recordingJobId === selectedFavorite.id" class="h-3 w-3 animate-spin" /><ClipboardList v-else class="h-3 w-3" /> 记录投递</button>
            <button class="rounded-md border border-gray-200 px-3 py-2 text-xs text-gray-600 hover:bg-gray-50" @click="selectedFavorite = null">关闭</button>
          </div>
        </div>
      </div>
    </teleport>
  </div>
</template>

<style scoped>
.job-modal{margin:auto;width:min(480px,94vw);max-height:90dvh;overflow:auto;border-radius:18px;padding:24px;color:#314552;font-size:14px}
.job-modal::backdrop{background:#12263766}
.job-modal form,.job-modal label{display:grid;gap:14px;min-width:0}
.job-modal label{gap:6px;flex:1}
.job-modal h2{font-size:20px;font-weight:700}
.job-modal :is(input,textarea,select){width:100%;min-width:0;border:1px solid #d2dce0;border-radius:8px;padding:10px;background:white}
.job-modal footer{display:flex;justify-content:flex-end;gap:10px}
.job-modal button{padding:9px 18px;border-radius:8px}
.job-modal button[type=submit]{background:#096956;color:white}
</style>
