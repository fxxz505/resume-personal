<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Check, Copy, FilePlus2, FileText, FolderOpen, Import, Loader2,
  Pencil, Search, Star, Trash2, Upload, X,
} from 'lucide-vue-next'
import { useAppStore } from '@/stores/app'
import { useToast } from '@/composables/useToast'
import { api, extractTextWithOcr, reparseResumeText } from '@/api'
import ResumeImportReviewDialog from '@/components/ResumeImportReviewDialog.vue'
import type { Resume, ResumeContent } from '@/types'

const router = useRouter()
const store = useAppStore()
const toast = useToast()
const query = ref('')
const sourceFilter = ref<'all' | Resume['source']>('all')
const fileInput = ref<HTMLInputElement | null>(null)
const importing = ref(false)
const reparsing = ref(false)
const importDraft = ref<{ file: File; content: ResumeContent; sourceText: string; warning: string } | null>(null)
const dialog = reactive<{ mode: 'rename' | 'delete' | ''; resume: Resume | null; value: string }>({ mode: '', resume: null, value: '' })

const sourceLabels: Record<Resume['source'], string> = {
  upload: '文件导入',
  qa_created: '快速创建',
  ai_generated: 'AI 生成',
}

const filteredResumes = computed(() => {
  const keyword = query.value.trim().toLowerCase()
  return [...store.resumes]
    .filter(resume => sourceFilter.value === 'all' || resume.source === sourceFilter.value)
    .filter(resume => !keyword || [resume.title, resume.targetPosition, resume.targetIndustry, resume.content.basicInfo.name].some(value => value?.toLowerCase().includes(keyword)))
    .sort((a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime())
})

const statistics = computed(() => ({
  total: store.resumes.length,
  created: store.resumes.filter(item => item.source === 'qa_created').length,
  imported: store.resumes.filter(item => item.source === 'upload').length,
  ai: store.resumes.filter(item => item.source === 'ai_generated').length,
}))

function formatDate(value: string) {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '未知时间' : date.toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' })
}

function completion(resume: Resume) {
  const content = resume.content
  const checks = [
    content.basicInfo.name, content.basicInfo.phone, content.basicInfo.email,
    content.basicInfo.summary, content.education.length, content.experience.length || content.projects.length,
    content.skills.technical.length,
  ]
  return Math.round(checks.filter(Boolean).length / checks.length * 100)
}

function contentCount(resume: Resume) {
  return resume.content.education.length + resume.content.experience.length + resume.content.projects.length
}

function openWorkspace(resume: Resume) {
  store.setCurrentResume(resume)
  void router.push({ path: '/', query: { resumeId: resume.id } })
}

function setAsCurrent(resume: Resume) {
  store.setCurrentResume(resume)
  toast.success(`已将“${resume.title}”设为当前简历`)
}

async function duplicateResume(resume: Resume) {
  const copyResume = await store.createResume({
    title: `${resume.title} - 副本`,
    targetIndustry: resume.targetIndustry,
    targetPosition: resume.targetPosition,
    templateId: resume.templateId,
    content: JSON.parse(JSON.stringify(resume.content)),
    source: resume.source,
  })
  toast.success('简历副本已创建')
  setAsCurrent(copyResume)
}

function openRename(resume: Resume) {
  dialog.mode = 'rename'
  dialog.resume = resume
  dialog.value = resume.title
}

function openDelete(resume: Resume) {
  dialog.mode = 'delete'
  dialog.resume = resume
  dialog.value = ''
}

function closeDialog() {
  dialog.mode = ''
  dialog.resume = null
  dialog.value = ''
}

async function confirmDialog() {
  if (!dialog.resume) return
  if (dialog.mode === 'rename') {
    const title = dialog.value.trim()
    if (!title) return toast.warning('请输入简历名称')
    await store.updateResume(dialog.resume.id, { title })
  } else if (dialog.mode === 'delete') {
    await store.deleteResume(dialog.resume.id)
  }
  closeDialog()
}

function chooseImport() {
  fileInput.value?.click()
}

async function prepareImport(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  importing.value = true
  try {
    const draft = await api.resumes.prepareImport(file)
    importDraft.value = { file, content: draft.data.content, sourceText: draft.data.sourceText, warning: draft.data.warning }
  } catch (error: any) {
    toast.error(error?.message || '简历导入失败')
  } finally {
    importing.value = false
    input.value = ''
  }
}

async function confirmImport() {
  if (!importDraft.value) return
  importing.value = true
  try {
    const resume = await store.createResume({
      title: importDraft.value.file.name.replace(/\.(pdf|docx)$/i, '').trim() || '导入的简历',
      content: importDraft.value.content,
      source: 'upload',
    })
    store.setCurrentResume(resume)
    importDraft.value = null
    toast.success('简历已导入并加入管理列表')
  } catch (error: any) {
    toast.error(error?.message || '保存导入简历失败')
  } finally {
    importing.value = false
  }
}

async function reparseImport(mode: 'local' | 'ai' | 'ocr') {
  if (!importDraft.value || reparsing.value) return
  reparsing.value = true
  try {
    const draft = importDraft.value
    let { sourceText, warning } = draft
    if (mode === 'ocr') {
      const scan = await extractTextWithOcr(draft.file)
      if (!scan.text) throw new Error(`${scan.warning}未识别到文字，已保留原稿。`)
      sourceText = scan.text
      warning = scan.warning
    }
    const content = await reparseResumeText(sourceText, mode === 'ai' ? 'ai' : 'local')
    if (importDraft.value !== draft) return
    importDraft.value = { ...draft, sourceText, content, warning }
    toast.success('重新识别完成，请继续核对')
  } catch (error: any) {
    toast.error(error?.message || '重新识别失败')
  } finally {
    reparsing.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-7xl space-y-5 p-4 sm:p-6">
    <section class="flex flex-col gap-4 border-b border-gray-200 pb-5 sm:flex-row sm:items-end sm:justify-between">
      <div>
        <p class="text-xs font-semibold tracking-[0.14em] text-personal-700">RESUME LIBRARY</p>
        <h1 class="mt-1 text-2xl font-bold tracking-tight text-gray-900">简历管理</h1>
        <p class="mt-2 max-w-2xl text-sm leading-6 text-gray-500">统一管理快速创建、AI 生成和 PDF / DOCX 导入的简历。所有内容仅保存在当前浏览器本地。</p>
      </div>
      <div class="flex flex-wrap gap-2">
        <button class="btn-personal-outline text-xs" :disabled="importing" @click="chooseImport"><Loader2 v-if="importing" class="h-4 w-4 animate-spin" /><Upload v-else class="h-4 w-4" /> 导入简历</button>
        <button class="btn-personal text-xs" @click="router.push('/quick-create')"><FilePlus2 class="h-4 w-4" /> 快速创建简历</button>
        <input ref="fileInput" class="hidden" type="file" accept=".pdf,.docx" @change="prepareImport" />
      </div>
    </section>

    <section class="grid grid-cols-2 gap-3 lg:grid-cols-4">
      <div v-for="item in [{ label: '全部简历', value: statistics.total }, { label: '快速创建', value: statistics.created }, { label: '文件导入', value: statistics.imported }, { label: 'AI 生成', value: statistics.ai }]" :key="item.label" class="rounded-lg border border-gray-200 bg-white p-4">
        <p class="text-2xl font-bold text-gray-900">{{ item.value }}</p><p class="mt-1 text-xs text-gray-500">{{ item.label }}</p>
      </div>
    </section>

    <section class="flex flex-col gap-3 rounded-lg border border-gray-200 bg-white p-3 sm:flex-row sm:items-center">
      <label class="relative flex-1"><Search class="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" /><input v-model="query" class="w-full rounded-md border border-gray-200 py-2 pl-9 pr-3 text-sm outline-none focus:border-personal-500 focus:ring-2 focus:ring-personal-100" placeholder="搜索简历名称、姓名、行业或目标岗位" /></label>
      <select v-model="sourceFilter" class="rounded-md border border-gray-200 bg-white px-3 py-2 text-sm text-gray-700 outline-none focus:border-personal-500">
        <option value="all">全部来源</option><option value="qa_created">快速创建</option><option value="upload">文件导入</option><option value="ai_generated">AI 生成</option>
      </select>
    </section>

    <section v-if="store.loading.resumes" class="flex min-h-64 items-center justify-center rounded-lg border border-gray-200 bg-white"><Loader2 class="h-6 w-6 animate-spin text-personal-600" /></section>
    <section v-else-if="store.resumes.length === 0" class="rounded-lg border border-dashed border-gray-300 bg-white px-6 py-16 text-center">
      <FolderOpen class="mx-auto h-10 w-10 text-gray-300" /><h2 class="mt-4 font-semibold text-gray-900">还没有简历</h2><p class="mt-2 text-sm text-gray-500">通过问答快速创建，或导入已有 PDF / DOCX 简历。</p><div class="mt-5 flex justify-center gap-2"><button class="btn-personal-outline text-xs" @click="chooseImport"><Import class="h-4 w-4" /> 导入</button><button class="btn-personal text-xs" @click="router.push('/quick-create')"><FilePlus2 class="h-4 w-4" /> 快速创建</button></div>
    </section>
    <section v-else-if="filteredResumes.length === 0" class="rounded-lg border border-gray-200 bg-white px-6 py-14 text-center"><Search class="mx-auto h-8 w-8 text-gray-300" /><p class="mt-3 text-sm font-medium text-gray-700">没有匹配的简历</p><button class="mt-3 text-xs text-personal-700 hover:underline" @click="query = ''; sourceFilter = 'all'">清除筛选</button></section>

    <section v-else class="overflow-hidden rounded-lg border border-gray-200 bg-white">
      <article v-for="resume in filteredResumes" :key="resume.id" class="border-b border-gray-100 p-4 last:border-b-0 hover:bg-gray-50/70">
        <div class="flex flex-col gap-4 lg:flex-row lg:items-center">
          <button class="flex min-w-0 flex-1 items-start gap-3 text-left" @click="openWorkspace(resume)">
            <span class="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-personal-50 text-personal-700"><FileText class="h-5 w-5" /></span>
            <span class="min-w-0"><span class="flex flex-wrap items-center gap-2"><b class="truncate text-sm text-gray-900">{{ resume.title || '未命名简历' }}</b><span v-if="store.currentResume?.id === resume.id" class="inline-flex items-center gap-1 rounded bg-amber-50 px-2 py-0.5 text-[10px] font-medium text-amber-800"><Star class="h-3 w-3 fill-current" /> 当前</span><span class="rounded bg-gray-100 px-2 py-0.5 text-[10px] text-gray-600">{{ sourceLabels[resume.source] }}</span></span><span class="mt-1 block truncate text-xs text-gray-500">{{ resume.content.basicInfo.name || '未填写姓名' }} · {{ resume.targetPosition || '未设置目标岗位' }}</span><span class="mt-1 block text-[10px] text-gray-400">更新于 {{ formatDate(resume.updatedAt) }}</span></span>
          </button>
          <div class="grid grid-cols-3 gap-2 text-center lg:w-64"><div><p class="text-sm font-semibold text-gray-800">{{ completion(resume) }}%</p><p class="text-[10px] text-gray-400">完整度</p></div><div><p class="text-sm font-semibold text-gray-800">{{ contentCount(resume) }}</p><p class="text-[10px] text-gray-400">经历条目</p></div><div><p class="text-sm font-semibold text-gray-800">{{ resume.content.skills.technical.length }}</p><p class="text-[10px] text-gray-400">专业技能</p></div></div>
          <div class="flex flex-wrap items-center gap-1.5 lg:justify-end">
            <button class="rounded-md border border-gray-200 px-2.5 py-1.5 text-xs text-gray-700 hover:bg-white" @click="openWorkspace(resume)"><Pencil class="mr-1 inline h-3.5 w-3.5" />编辑</button>
            <button v-if="store.currentResume?.id !== resume.id" class="rounded-md border border-gray-200 px-2.5 py-1.5 text-xs text-gray-700 hover:bg-white" @click="setAsCurrent(resume)"><Star class="mr-1 inline h-3.5 w-3.5" />设为当前简历</button>
            <button class="rounded-md p-2 text-gray-500 hover:bg-gray-100" title="复制" aria-label="复制简历" @click="duplicateResume(resume)"><Copy class="h-4 w-4" /></button>
            <button class="rounded-md p-2 text-gray-500 hover:bg-gray-100" title="重命名" aria-label="重命名简历" @click="openRename(resume)"><FileText class="h-4 w-4" /></button>
            <button class="rounded-md p-2 text-gray-400 hover:bg-red-50 hover:text-red-600" title="删除" aria-label="删除简历" @click="openDelete(resume)"><Trash2 class="h-4 w-4" /></button>
          </div>
        </div>
      </article>
    </section>

    <teleport to="body"><div v-if="dialog.mode" class="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/40 p-4" role="dialog" aria-modal="true" :aria-label="dialog.mode === 'rename' ? '重命名简历' : '删除简历'" @click.self="closeDialog"><div class="w-full max-w-md rounded-xl bg-white p-5 shadow-xl"><div class="flex items-start justify-between"><div><h2 class="font-semibold text-gray-900">{{ dialog.mode === 'rename' ? '重命名简历' : '删除简历' }}</h2><p class="mt-1 text-xs leading-5 text-gray-500">{{ dialog.mode === 'rename' ? '名称会同步显示在工作台和所有简历选择器中。' : `“${dialog.resume?.title}”删除后无法恢复，相关历史版本不会作为正式简历保留。` }}</p></div><button class="rounded p-1 text-gray-400 hover:bg-gray-100" aria-label="关闭" @click="closeDialog"><X class="h-4 w-4" /></button></div><input v-if="dialog.mode === 'rename'" v-model="dialog.value" class="mt-4 w-full rounded-md border border-gray-200 px-3 py-2 text-sm outline-none focus:border-personal-500" maxlength="80" @keydown.enter="confirmDialog" /><div class="mt-5 flex justify-end gap-2"><button class="btn-personal-outline text-xs" @click="closeDialog">取消</button><button :class="dialog.mode === 'delete' ? 'inline-flex items-center gap-2 rounded-lg bg-red-600 px-4 py-2 text-xs font-medium text-white hover:bg-red-700' : 'btn-personal text-xs'" @click="confirmDialog"><Trash2 v-if="dialog.mode === 'delete'" class="h-3.5 w-3.5" /><Check v-else class="h-3.5 w-3.5" />{{ dialog.mode === 'delete' ? '确认删除' : '保存名称' }}</button></div></div></div></teleport>

    <ResumeImportReviewDialog v-if="importDraft" :content="importDraft.content" :source-text="importDraft.sourceText" :warning="importDraft.warning" :saving="importing" :reparsing="reparsing" :can-ocr="importDraft.file.type === 'application/pdf' || /\.pdf$/i.test(importDraft.file.name)" @close="importDraft = null" @confirm="confirmImport" @reparse="reparseImport" />
  </div>
</template>
