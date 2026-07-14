<script setup lang="ts">
import { ref, computed } from 'vue'
import { useAppStore } from '@/stores/app'
import { useToast } from '@/composables/useToast'
import type { CoverLetter } from '@/types'
import {
  Mail, Plus, X, Loader2, Trash2, Save, Copy, Download, FileText, Sparkles, Info,
} from 'lucide-vue-next'

const store = useAppStore()
const toast = useToast()

// 生成表单
const showGenForm = ref(false)
const generating = ref(false)
const genForm = ref({
  resumeId: '',
  companyName: '',
  position: '',
  jobDescription: '',
  tone: 'professional' as CoverLetter['tone'],
})

const toneOptions: { value: CoverLetter['tone']; label: string; desc: string }[] = [
  { value: 'professional', label: '专业严谨', desc: '正式商务语气，适合传统行业' },
  { value: 'enthusiastic', label: '热情积极', desc: '表达强烈兴趣，适合初创公司' },
  { value: 'concise', label: '简洁直接', desc: '突出重点，适合外企或高管岗位' },
  { value: 'creative', label: '富有创意', desc: '个性化表达，适合创意行业' },
]

// 详情/编辑
const selectedLetter = ref<CoverLetter | null>(null)
const editingContent = ref('')
const isEditing = ref(false)
const saving = ref(false)

const hasResumes = computed(() => store.resumes.length > 0)

function openGenForm() {
  if (!hasResumes.value) {
    toast.warning('请先创建或上传简历，才能生成求职信')
    return
  }
  // 默认选中第一份简历
  genForm.value.resumeId = store.resumes[0]?.id || ''
  showGenForm.value = true
}

async function submitGenerate() {
  if (!genForm.value.resumeId || !genForm.value.companyName || !genForm.value.position) {
    toast.warning('请填写简历、公司名称和职位')
    return
  }
  generating.value = true
  try {
    const letter = await store.generateCoverLetter({
      resumeId: genForm.value.resumeId,
      companyName: genForm.value.companyName,
      position: genForm.value.position,
      jobDescription: genForm.value.jobDescription || undefined,
      tone: genForm.value.tone,
    })
    showGenForm.value = false
    // 重置表单
    genForm.value = {
      resumeId: store.resumes[0]?.id || '',
      companyName: '',
      position: '',
      jobDescription: '',
      tone: 'professional',
    }
    // 打开新生成的求职信
    openLetter(letter)
  } catch (e) {
    // 错误已由 store 处理
  } finally {
    generating.value = false
  }
}

function openLetter(letter: CoverLetter) {
  selectedLetter.value = letter
  editingContent.value = letter.content
  isEditing.value = false
}

function startEdit() {
  isEditing.value = true
  editingContent.value = selectedLetter.value?.content || ''
}

function cancelEdit() {
  isEditing.value = false
  editingContent.value = selectedLetter.value?.content || ''
}

async function saveEdit() {
  if (!selectedLetter.value) return
  saving.value = true
  try {
    const updated = await store.updateCoverLetter(selectedLetter.value.id, { content: editingContent.value })
    selectedLetter.value = updated
    isEditing.value = false
  } catch (e) {
    // 错误已由 store 处理
  } finally {
    saving.value = false
  }
}

async function removeLetter(id: string) {
  if (!confirm('确定要删除这封求职信吗？此操作不可撤销。')) return
  await store.deleteCoverLetter(id)
  if (selectedLetter.value?.id === id) {
    selectedLetter.value = null
  }
}

function copyContent(content: string) {
  navigator.clipboard.writeText(content).then(() => {
    toast.success('已复制到剪贴板')
  }).catch(() => {
    toast.error('复制失败，请手动选择文本复制')
  })
}

function downloadContent(letter: CoverLetter) {
  const blob = new Blob([letter.content], { type: 'text/plain;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `${letter.companyName}-${letter.position}-求职信.txt`
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
  toast.success('已下载求职信')
}

const toneLabels: Record<string, string> = {
  professional: '专业严谨',
  enthusiastic: '热情积极',
  concise: '简洁直接',
  creative: '富有创意',
}

const toneColors: Record<string, string> = {
  professional: 'bg-blue-50 text-blue-600',
  enthusiastic: 'bg-orange-50 text-orange-600',
  concise: 'bg-gray-100 text-gray-600',
  creative: 'bg-purple-50 text-purple-600',
}
</script>

<template>
  <div class="mx-auto max-w-6xl p-6 font-mono">
    <!-- 标题 -->
    <div class="mb-6 flex items-center justify-between">
      <div>
        <h1 class="flex items-center gap-2 text-lg font-bold text-gray-800">
          <Mail class="h-5 w-5 text-personal-600" /> 求职信生成
        </h1>
        <p class="mt-1 text-xs text-gray-400">AI 驱动 · 基于简历与岗位自动生成个性化求职信</p>
      </div>
      <button
        class="flex items-center gap-1 rounded-md bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800"
        @click="openGenForm"
      >
        <Plus class="h-3 w-3" /> 生成求职信
      </button>
    </div>

    <!-- 合规提示 -->
    <div class="mb-4 flex items-start gap-2 rounded-lg border border-blue-200 bg-blue-50 p-3">
      <Info class="mt-0.5 h-4 w-4 shrink-0 text-blue-500" />
      <div class="text-xs leading-relaxed text-blue-700">
        <p class="font-medium">使用提示</p>
        <p class="mt-0.5">求职信由系统根据你的简历与目标岗位信息自动生成，建议生成后根据个人情况微调。求职信可复制后粘贴到招聘平台的投递表单中。</p>
      </div>
    </div>

    <!-- 加载状态 -->
    <div v-if="store.loading.coverLetters" class="flex justify-center py-16">
      <Loader2 class="h-6 w-6 animate-spin text-personal-500" />
    </div>

    <template v-else>
      <!-- 空状态 -->
      <div v-if="store.coverLetters.length === 0" class="flex flex-col items-center justify-center py-20 text-gray-300">
        <Mail class="h-12 w-12" />
        <p class="mt-3 text-sm">还没有求职信</p>
        <p class="mt-1 text-xs">点击右上角"生成求职信"开始</p>
      </div>

      <!-- 求职信列表 -->
      <div v-else class="grid grid-cols-12 gap-4">
        <!-- 列表 -->
        <div class="col-span-4 space-y-2">
          <div
            v-for="letter in store.coverLetters"
            :key="letter.id"
            class="cursor-pointer rounded-lg border bg-white p-3 transition hover:border-personal-300 hover:shadow-sm"
            :class="selectedLetter?.id === letter.id ? 'border-personal-500 ring-1 ring-personal-200' : 'border-gray-200'"
            @click="openLetter(letter)"
          >
            <div class="flex items-start justify-between">
              <div class="flex-1">
                <h3 class="text-sm font-semibold text-gray-800">{{ letter.companyName }}</h3>
                <p class="mt-0.5 text-xs text-gray-500">{{ letter.position }}</p>
              </div>
              <span class="rounded px-1.5 py-0.5 text-[10px] font-medium" :class="toneColors[letter.tone]">
                {{ toneLabels[letter.tone] }}
              </span>
            </div>
            <p class="mt-2 line-clamp-2 text-[10px] text-gray-400">{{ letter.content.slice(0, 80) }}...</p>
            <div class="mt-2 flex items-center justify-between text-[10px] text-gray-400">
              <span>{{ new Date(letter.updatedAt).toLocaleDateString('zh-CN') }}</span>
              <button
                class="rounded p-1 text-gray-300 transition hover:bg-red-50 hover:text-red-500"
                title="删除"
                @click.stop="removeLetter(letter.id)"
              >
                <Trash2 class="h-3 w-3" />
              </button>
            </div>
          </div>
        </div>

        <!-- 详情/编辑 -->
        <div class="col-span-8">
          <div v-if="!selectedLetter" class="flex h-64 items-center justify-center rounded-lg border border-dashed border-gray-200 text-gray-300">
            <div class="text-center">
              <FileText class="mx-auto h-10 w-10" />
              <p class="mt-2 text-xs">选择左侧求职信查看详情</p>
            </div>
          </div>
          <div v-else class="rounded-lg border border-gray-200 bg-white p-5">
            <!-- 头部信息 -->
            <div class="mb-4 flex items-start justify-between border-b border-gray-100 pb-3">
              <div>
                <h2 class="text-base font-bold text-gray-800">{{ selectedLetter.companyName }} - {{ selectedLetter.position }}</h2>
                <div class="mt-1 flex items-center gap-2 text-xs text-gray-400">
                  <span class="rounded px-1.5 py-0.5" :class="toneColors[selectedLetter.tone]">{{ toneLabels[selectedLetter.tone] }}</span>
                  <span>更新于 {{ new Date(selectedLetter.updatedAt).toLocaleString('zh-CN') }}</span>
                </div>
              </div>
              <button class="text-gray-400 hover:text-gray-600" @click="selectedLetter = null">
                <X class="h-4 w-4" />
              </button>
            </div>

            <!-- 关联简历 -->
            <div v-if="selectedLetter.resumeId" class="mb-3 flex items-center gap-2 text-xs text-gray-500">
              <Sparkles class="h-3 w-3 text-personal-500" />
              基于简历：{{ store.resumes.find(r => r.id === selectedLetter?.resumeId)?.title || '已删除的简历' }}
            </div>

            <!-- 内容区 -->
            <div v-if="!isEditing" class="rounded bg-gray-50 p-4">
              <pre class="whitespace-pre-wrap font-mono text-xs leading-relaxed text-gray-700">{{ selectedLetter.content }}</pre>
            </div>
            <div v-else>
              <textarea
                v-model="editingContent"
                class="h-96 w-full rounded border border-gray-200 p-3 font-mono text-xs leading-relaxed focus:border-personal-500 focus:outline-none"
                placeholder="编辑求职信内容..."
              ></textarea>
            </div>

            <!-- 操作按钮 -->
            <div class="mt-4 flex flex-wrap gap-2">
              <template v-if="!isEditing">
                <button
                  class="flex items-center gap-1 rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50"
                  @click="startEdit"
                >
                  <Save class="h-3 w-3" /> 编辑
                </button>
                <button
                  class="flex items-center gap-1 rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50"
                  @click="copyContent(selectedLetter.content)"
                >
                  <Copy class="h-3 w-3" /> 复制
                </button>
                <button
                  class="flex items-center gap-1 rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50"
                  @click="downloadContent(selectedLetter)"
                >
                  <Download class="h-3 w-3" /> 下载
                </button>
              </template>
              <template v-else>
                <button
                  class="flex items-center gap-1 rounded bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800 disabled:opacity-50"
                  :disabled="saving"
                  @click="saveEdit"
                >
                  <Loader2 v-if="saving" class="h-3 w-3 animate-spin" />
                  <Save v-else class="h-3 w-3" /> 保存
                </button>
                <button
                  class="flex items-center gap-1 rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50"
                  @click="cancelEdit"
                >
                  取消
                </button>
              </template>
            </div>
          </div>
        </div>
      </div>
    </template>

    <!-- 生成求职信弹窗 -->
    <teleport to="body">
      <div v-if="showGenForm" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" @click.self="showGenForm = false">
        <div class="w-full max-w-lg rounded-lg bg-white p-5 shadow-2xl animate-scale-in">
          <div class="flex items-start justify-between">
            <div>
              <h2 class="text-base font-bold text-gray-800">生成求职信</h2>
              <p class="mt-0.5 text-xs text-gray-500">系统将基于你的简历与岗位信息自动生成</p>
            </div>
            <button class="text-gray-400 hover:text-gray-600" @click="showGenForm = false">
              <X class="h-4 w-4" />
            </button>
          </div>

          <div class="mt-4 space-y-3">
            <!-- 选择简历 -->
            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">基于简历 *</label>
              <select v-model="genForm.resumeId" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none">
                <option v-for="r in store.resumes" :key="r.id" :value="r.id">{{ r.title }}</option>
              </select>
            </div>

            <!-- 公司与职位 -->
            <div class="grid grid-cols-2 gap-3">
              <div>
                <label class="mb-1 block text-xs font-medium text-gray-700">公司名称 *</label>
                <input v-model="genForm.companyName" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：字节跳动" />
              </div>
              <div>
                <label class="mb-1 block text-xs font-medium text-gray-700">应聘职位 *</label>
                <input v-model="genForm.position" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：高级前端工程师" />
              </div>
            </div>

            <!-- 岗位描述 -->
            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">岗位描述（可选）</label>
              <textarea
                v-model="genForm.jobDescription"
                class="h-24 w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none"
                placeholder="粘贴岗位 JD，系统会根据 JD 关键词优化求职信内容..."
              ></textarea>
            </div>

            <!-- 语气选择 -->
            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">语气风格</label>
              <div class="grid grid-cols-2 gap-2">
                <button
                  v-for="opt in toneOptions"
                  :key="opt.value"
                  class="rounded-md border p-2 text-left transition"
                  :class="genForm.tone === opt.value ? 'border-personal-500 bg-personal-50 ring-1 ring-personal-200' : 'border-gray-200 hover:bg-gray-50'"
                  @click="genForm.tone = opt.value"
                >
                  <p class="text-xs font-medium text-gray-700">{{ opt.label }}</p>
                  <p class="mt-0.5 text-[10px] text-gray-400">{{ opt.desc }}</p>
                </button>
              </div>
            </div>
          </div>

          <div class="mt-5 flex gap-2">
            <button class="flex-1 rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50" @click="showGenForm = false">取消</button>
            <button
              class="flex flex-1 items-center justify-center gap-1 rounded bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800 disabled:opacity-50"
              :disabled="generating || !genForm.resumeId || !genForm.companyName || !genForm.position"
              @click="submitGenerate"
            >
              <Loader2 v-if="generating" class="h-3 w-3 animate-spin" />
              <Sparkles v-else class="h-3 w-3" />
              {{ generating ? '生成中...' : '生成求职信' }}
            </button>
          </div>
        </div>
      </div>
    </teleport>
  </div>
</template>
