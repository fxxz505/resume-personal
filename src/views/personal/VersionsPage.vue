<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { useAppStore } from '@/stores/app'
import { useToast } from '@/composables/useToast'
import { GitBranch, Plus, X, Loader2, RotateCcw, Trash2, Clock, Save, GitCompare } from 'lucide-vue-next'

const store = useAppStore()
const toast = useToast()

const selectedResumeId = ref('')
const showCreateForm = ref(false)
const creating = ref(false)
const newVersion = ref({ label: '', note: '' })
const comparingVersion = ref<any | null>(null)

const hasResumes = computed(() => store.resumes.length > 0)

const currentResume = computed(() => store.resumes.find((r) => r.id === selectedResumeId.value))

watch(selectedResumeId, async (id) => {
  if (id) {
    await store.fetchVersions(id)
  }
})

async function openCreateForm() {
  if (!selectedResumeId.value) {
    toast.warning('请先选择简历')
    return
  }
  newVersion.value = { label: `v${store.resumeVersions.length + 1}`, note: '' }
  showCreateForm.value = true
}

async function submitCreate() {
  if (!newVersion.value.label.trim()) return
  creating.value = true
  try {
    await store.createVersion(selectedResumeId.value, newVersion.value.label, newVersion.value.note || undefined)
    showCreateForm.value = false
  } catch (e) {
    // 错误已由 store 处理
  } finally {
    creating.value = false
  }
}

async function rollback(versionId: string) {
  if (!confirm('确定要回滚到此版本吗？当前简历内容将被覆盖。')) return
  await store.rollbackVersion(selectedResumeId.value, versionId)
}

function compareVersion(version: any) {
  comparingVersion.value = version
}

const versionDiff = computed(() => {
  if (!comparingVersion.value || !currentResume.value) return []
  const current = JSON.stringify(currentResume.value.content)
  const previous = JSON.stringify(comparingVersion.value.content)
  const fields = [
    ['个人简介', currentResume.value.content.basicInfo.summary, comparingVersion.value.content.basicInfo.summary],
    ['技术技能', currentResume.value.content.skills.technical.join('、'), comparingVersion.value.content.skills.technical.join('、')],
    ['工作经历', currentResume.value.content.experience.flatMap(item => item.bullets).join('\n'), comparingVersion.value.content.experience.flatMap((item: any) => item.bullets).join('\n')],
    ['项目经历', currentResume.value.content.projects.map(item => `${item.description}\n${item.result}`).join('\n'), comparingVersion.value.content.projects.map((item: any) => `${item.description}\n${item.result}`).join('\n')],
  ]
  return fields.filter(([, now, before]) => now !== before).map(([label, now, before]) => ({ label, now, before, changed: current !== previous }))
})
</script>

<template>
  <div class="mx-auto max-w-4xl p-6 font-mono">
    <div class="mb-6 flex items-center justify-between">
      <div>
        <h1 class="flex items-center gap-2 text-lg font-bold text-gray-800">
          <GitBranch class="h-5 w-5 text-personal-600" /> 简历版本管理
        </h1>
        <p class="mt-1 text-xs text-gray-400">保存版本快照 · 随时回滚 · 多版本对比投递</p>
      </div>
      <button
        v-if="selectedResumeId"
        class="flex items-center gap-1 rounded-md bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800"
        @click="openCreateForm"
      >
        <Plus class="h-3 w-3" /> 保存版本
      </button>
    </div>

    <!-- 简历选择 -->
    <div class="mb-4 rounded-lg border border-gray-200 bg-white p-4">
      <label class="mb-2 block text-xs font-medium text-gray-700">选择简历</label>
      <select v-model="selectedResumeId" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none">
        <option value="">请选择简历...</option>
        <option v-for="r in store.resumes" :key="r.id" :value="r.id">{{ r.title }}（{{ r.targetPosition }}）</option>
      </select>
    </div>

    <!-- 空状态 -->
    <div v-if="!hasResumes" class="flex flex-col items-center justify-center py-20 text-gray-300">
      <GitBranch class="h-12 w-12" />
      <p class="mt-3 text-sm">请先创建简历</p>
    </div>

    <div v-else-if="!selectedResumeId" class="flex flex-col items-center justify-center py-20 text-gray-300">
      <Clock class="h-12 w-12" />
      <p class="mt-3 text-sm">选择简历查看版本历史</p>
    </div>

    <!-- 加载状态 -->
    <div v-else-if="store.loading.versions" class="flex justify-center py-16">
      <Loader2 class="h-6 w-6 animate-spin text-personal-500" />
    </div>

    <template v-else>
      <!-- 当前版本信息 -->
      <div v-if="currentResume" class="mb-4 rounded-lg border border-personal-200 bg-personal-50 p-4">
        <div class="flex items-center gap-2">
          <div class="rounded-full bg-personal-600 px-2 py-0.5 text-[10px] font-medium text-white">当前版本</div>
          <p class="text-sm font-semibold text-gray-800">{{ currentResume.title }}</p>
        </div>
        <div class="mt-2 flex items-center gap-4 text-[10px] text-gray-500">
          <span>评分：{{ currentResume.overallScore }}</span>
          <span>更新：{{ new Date(currentResume.updatedAt).toLocaleString('zh-CN') }}</span>
        </div>
      </div>

      <!-- 版本列表 -->
      <div v-if="store.resumeVersions.length > 0" class="space-y-2">
        <h3 class="text-xs font-semibold text-gray-700">历史版本 ({{ store.resumeVersions.length }})</h3>
        <div
          v-for="(version, idx) in store.resumeVersions"
          :key="version.id"
          class="rounded-lg border border-gray-200 bg-white p-3"
        >
          <div class="flex items-start justify-between">
            <div class="flex items-start gap-3">
              <!-- 时间线 -->
              <div class="flex flex-col items-center">
                <div class="h-3 w-3 rounded-full border-2" :class="idx === 0 ? 'border-personal-500 bg-personal-500' : 'border-gray-300 bg-white'"></div>
                <div v-if="idx < store.resumeVersions.length - 1" class="h-full w-0.5 bg-gray-200"></div>
              </div>
              <div class="flex-1">
                <div class="flex items-center gap-2">
                  <p class="text-sm font-semibold text-gray-800">{{ version.versionLabel }}</p>
                  <span class="rounded bg-gray-100 px-1.5 py-0.5 text-[9px] text-gray-500">评分 {{ version.overallScore }}</span>
                </div>
                <p class="mt-0.5 flex items-center gap-1 text-[10px] text-gray-400">
                  <Clock class="h-2.5 w-2.5" /> {{ new Date(version.createdAt).toLocaleString('zh-CN') }}
                </p>
                <p v-if="version.note" class="mt-1 text-[10px] text-gray-600">{{ version.note }}</p>
              </div>
            </div>
            <div class="flex items-center gap-1">
              <button class="flex items-center gap-1 rounded border border-personal-200 px-2 py-1 text-[10px] text-personal-700 hover:bg-personal-50" @click="compareVersion(version)"><GitCompare class="h-2.5 w-2.5" /> 对比</button>
              <button
                class="flex items-center gap-1 rounded border border-gray-200 px-2 py-1 text-[10px] text-gray-600 hover:bg-gray-50"
                @click="rollback(version.id)"
              >
                <RotateCcw class="h-2.5 w-2.5" /> 回滚
              </button>
              <button
                class="rounded p-1 text-gray-400 hover:bg-red-50 hover:text-red-500"
                @click="store.deleteVersion(version.id)"
              >
                <Trash2 class="h-3 w-3" />
              </button>
            </div>
          </div>
        </div>
      </div>

      <div v-else class="rounded-lg border border-dashed border-gray-200 py-12 text-center text-xs text-gray-300">
        暂无历史版本，点击右上角"保存版本"创建第一个快照
      </div>
    </template>

    <!-- 创建版本弹窗 -->
    <teleport to="body">
      <div v-if="comparingVersion" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" @click.self="comparingVersion = null">
        <div class="max-h-[85vh] w-full max-w-4xl overflow-auto rounded-lg bg-white p-5 shadow-2xl"><div class="flex items-start justify-between"><div><h2 class="text-base font-bold text-gray-800">版本差异：{{ comparingVersion.versionLabel }}</h2><p class="mt-1 text-xs text-gray-500">左侧为历史快照，右侧为当前简历；仅显示有变化的字段。</p></div><button class="text-gray-400 hover:text-gray-600" @click="comparingVersion = null"><X class="h-4 w-4" /></button></div><div v-if="versionDiff.length" class="mt-4 space-y-3"><section v-for="item in versionDiff" :key="item.label" class="rounded border border-gray-200"><h3 class="border-b border-gray-100 bg-gray-50 px-3 py-2 text-xs font-semibold text-gray-700">{{ item.label }}</h3><div class="grid divide-x divide-gray-100 md:grid-cols-2"><div class="p-3"><p class="text-[10px] text-gray-400">历史版本</p><p class="mt-1 whitespace-pre-wrap text-xs leading-5 text-gray-600">{{ item.before || '空' }}</p></div><div class="p-3"><p class="text-[10px] text-personal-600">当前版本</p><p class="mt-1 whitespace-pre-wrap text-xs leading-5 text-gray-800">{{ item.now || '空' }}</p></div></div></section></div><p v-else class="mt-6 py-8 text-center text-xs text-gray-400">当前简历与该快照内容相同。</p></div>
      </div>
      <div v-if="showCreateForm" class="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" @click.self="showCreateForm = false">
        <div class="w-full max-w-sm rounded-lg bg-white p-5 shadow-2xl animate-scale-in">
          <div class="flex items-start justify-between">
            <h2 class="text-base font-bold text-gray-800">保存版本快照</h2>
            <button class="text-gray-400 hover:text-gray-600" @click="showCreateForm = false"><X class="h-4 w-4" /></button>
          </div>
          <div class="mt-4 space-y-3">
            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">版本标签 *</label>
              <input v-model="newVersion.label" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：投互联网版、投国企版" />
            </div>
            <div>
              <label class="mb-1 block text-xs font-medium text-gray-700">备注（可选）</label>
              <textarea v-model="newVersion.note" class="h-16 w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" placeholder="如：针对字节跳动调整了项目描述"></textarea>
            </div>
          </div>
          <div class="mt-5 flex gap-2">
            <button class="flex-1 rounded border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50" @click="showCreateForm = false">取消</button>
            <button class="flex flex-1 items-center justify-center gap-1 rounded bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800 disabled:opacity-50" :disabled="creating || !newVersion.label.trim()" @click="submitCreate">
              <Loader2 v-if="creating" class="h-3 w-3 animate-spin" />
              <Save v-else class="h-3 w-3" />
              保存
            </button>
          </div>
        </div>
      </div>
    </teleport>
  </div>
</template>
