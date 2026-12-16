<script setup lang="ts">
import { computed } from 'vue'
import { AlertTriangle, Check, Loader2, Plus, RefreshCw, Trash2, X } from 'lucide-vue-next'
import type { ResumeContent } from '@/types'

const props = defineProps<{ content: ResumeContent; sourceText: string; warning?: string; saving: boolean; reparsing?: boolean; canOcr?: boolean }>()
const emit = defineEmits<{ close: []; confirm: []; reparse: [mode: 'local' | 'ai' | 'ocr'] }>()

const summary = computed(() => [
  { label: '教育', value: props.content.education.length },
  { label: '工作', value: props.content.experience.length },
  { label: '项目', value: props.content.projects.length },
  { label: '技能', value: props.content.skills.technical.length },
  { label: '奖项', value: props.content.certifications?.length || 0 },
])

const duplicateCount = computed(() => {
  const normalized = [
    ...props.content.education.map(item => `education:${item.school}|${item.major}`),
    ...props.content.experience.map(item => `experience:${item.company}|${item.position}|${item.startDate}`),
    ...props.content.projects.map(item => `project:${item.name}|${item.role}`),
    ...props.content.skills.technical.map(item => `skill:${item}`),
    ...(props.content.certifications || []).map(item => `certification:${item}`),
  ].map(item => item.toLowerCase().replace(/\s+/g, ''))
  return normalized.length - new Set(normalized).size
})
const confidenceHints = computed(() => [
  !props.content.basicInfo.name.trim() ? '姓名' : '',
  props.content.education.some(item => !item.school.trim()) ? '教育学校' : '',
  props.content.experience.some(item => !item.company.trim() || !item.position.trim()) ? '工作单位或职位' : '',
  props.content.projects.some(item => !item.name.trim()) ? '项目名称' : '',
].filter(Boolean))

function updateList(field: 'technical' | 'soft' | 'certifications' | 'languages', value: string) {
  const items = value.split('\n').map(item => item.trim()).filter(Boolean)
  if (field === 'technical' || field === 'soft') props.content.skills[field] = items
  else props.content[field] = items
}

function addEducation() {
  props.content.education.push({ school: '', major: '', degree: '', startDate: '', endDate: '' })
}

function addExperience() {
  props.content.experience.push({ company: '', position: '', startDate: '', endDate: '', bullets: [''] })
}

function addProject() {
  props.content.projects.push({ name: '', role: '', description: '', result: '' })
}

function moveExperienceToProject(index: number) {
  const [item] = props.content.experience.splice(index, 1)
  if (!item) return
  props.content.projects.push({
    name: item.company || item.position,
    role: item.position,
    description: item.bullets.join('\n'),
    result: '',
  })
}

function moveProjectToExperience(index: number) {
  const [item] = props.content.projects.splice(index, 1)
  if (!item) return
  props.content.experience.push({
    company: item.name,
    position: item.role,
    startDate: '',
    endDate: '',
    bullets: [item.description, item.result].filter(Boolean),
  })
}

function uniqueBy<T>(items: T[], key: (item: T) => string): T[] {
  const seen = new Set<string>()
  return items.filter(item => {
    const normalized = key(item).toLowerCase().replace(/\s+/g, '')
    if (!normalized || seen.has(normalized)) return false
    seen.add(normalized)
    return true
  })
}

function mergeDuplicates() {
  props.content.education = uniqueBy(props.content.education, item => `${item.school}|${item.major}`)
  props.content.experience = uniqueBy(props.content.experience, item => `${item.company}|${item.position}|${item.startDate}`)
  props.content.projects = uniqueBy(props.content.projects, item => `${item.name}|${item.role}`)
  props.content.skills.technical = uniqueBy(props.content.skills.technical, item => item)
  props.content.skills.soft = uniqueBy(props.content.skills.soft, item => item)
  props.content.certifications = uniqueBy(props.content.certifications || [], item => item)
  props.content.languages = uniqueBy(props.content.languages || [], item => item)
}
</script>

<template>
  <div class="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/35 p-4" role="dialog" aria-modal="true" aria-label="确认导入简历">
    <div class="max-h-[90vh] w-full max-w-5xl overflow-auto rounded-xl border border-gray-200 bg-white shadow-xl">
      <div class="sticky top-0 z-10 flex items-start justify-between border-b border-gray-100 bg-white px-5 py-4">
        <div><h2 class="text-sm font-semibold text-gray-900">确认导入简历</h2><p class="mt-1 text-xs text-gray-500">识别结果不会直接保存，请先核对、补充或删除错误条目。</p></div>
        <button class="rounded p-1 text-gray-400 hover:bg-gray-100" aria-label="关闭导入复核" @click="emit('close')"><X class="h-4 w-4" /></button>
      </div>
      <div class="space-y-4 p-5">
        <section class="rounded-lg border border-personal-100 bg-personal-50/50 p-3">
          <div class="flex flex-wrap items-center justify-between gap-3"><div><h3 class="text-xs font-semibold text-personal-800">导入识别概览</h3><p class="mt-1 text-[10px] text-personal-700">PDF 多栏和扫描件可能存在漏项，请在保存前逐项核对。</p></div><div class="flex flex-wrap items-center gap-1.5"><span v-for="item in summary" :key="item.label" class="rounded bg-white px-2 py-1 text-[10px] text-personal-700">{{ item.label }} {{ item.value }}</span><button v-if="duplicateCount" class="rounded border border-amber-200 bg-amber-50 px-2 py-1 text-[10px] font-medium text-amber-800 hover:bg-amber-100" @click="mergeDuplicates">合并重复项（{{ duplicateCount }}）</button></div></div>
        </section>
        <p v-if="warning" role="alert" class="rounded bg-amber-50 p-3 text-xs text-amber-900">{{ warning }}</p>
        <section class="rounded-lg border border-gray-200 bg-gray-50 p-3"><div class="flex flex-wrap items-center justify-between gap-3"><div><h3 class="text-xs font-semibold text-gray-800">重新识别</h3><p class="mt-1 text-[10px] text-gray-500">复用当前文件，无需再次上传；重新识别后仍可继续人工修改。</p></div><div class="flex flex-wrap gap-2"><button class="rounded border border-gray-200 bg-white px-2.5 py-1.5 text-[10px] text-gray-700 hover:bg-gray-100 disabled:opacity-50" :disabled="reparsing" @click="emit('reparse', 'local')"><RefreshCw class="mr-1 inline h-3 w-3" />本地规则</button><button class="rounded border border-personal-200 bg-white px-2.5 py-1.5 text-[10px] text-personal-700 hover:bg-personal-50 disabled:opacity-50" :disabled="reparsing" @click="emit('reparse', 'ai')"><RefreshCw class="mr-1 inline h-3 w-3" />AI 结构化</button><button v-if="canOcr" class="rounded border border-amber-200 bg-white px-2.5 py-1.5 text-[10px] text-amber-800 hover:bg-amber-50 disabled:opacity-50" :disabled="reparsing" @click="emit('reparse', 'ocr')"><RefreshCw class="mr-1 inline h-3 w-3" />OCR 重识别（仅前三页）</button></div></div><p v-if="reparsing" class="mt-2 flex items-center gap-1 text-[10px] text-personal-700"><Loader2 class="h-3 w-3 animate-spin" /> 正在重新识别，请稍候…</p></section>
        <section v-if="confidenceHints.length" class="rounded-lg border border-amber-200 bg-amber-50 p-3"><p class="flex items-center gap-1 text-xs font-semibold text-amber-900"><AlertTriangle class="h-3.5 w-3.5" /> 识别置信度较低</p><p class="mt-1 text-[10px] leading-5 text-amber-800">以下字段缺少稳定标题或关键值，请重点核对：{{ confidenceHints.join('、') }}。</p></section>

        <div class="grid gap-3 sm:grid-cols-2"><label class="text-xs text-gray-700">姓名<input v-model="content.basicInfo.name" class="mt-1 w-full rounded border border-gray-200 px-3 py-2 text-sm" /></label><label class="text-xs text-gray-700">电话<input v-model="content.basicInfo.phone" class="mt-1 w-full rounded border border-gray-200 px-3 py-2 text-sm" /></label><label class="text-xs text-gray-700">邮箱<input v-model="content.basicInfo.email" class="mt-1 w-full rounded border border-gray-200 px-3 py-2 text-sm" /></label><label class="text-xs text-gray-700">所在地<input v-model="content.basicInfo.location" class="mt-1 w-full rounded border border-gray-200 px-3 py-2 text-sm" /></label></div>
        <label class="block text-xs text-gray-700">个人简介<textarea v-model="content.basicInfo.summary" rows="3" class="mt-1 w-full rounded border border-gray-200 px-3 py-2 text-sm" /></label>

        <details open class="rounded border border-gray-200 p-3"><summary class="cursor-pointer text-xs font-medium text-gray-700">教育背景（{{ content.education.length }}）</summary><div v-for="(item, index) in content.education" :key="index" class="mt-2 border-t border-gray-100 pt-2"><div class="grid gap-2 sm:grid-cols-5"><input v-model="item.school" placeholder="学校" class="rounded border border-gray-200 px-2 py-1.5 text-xs" /><input v-model="item.major" placeholder="专业" class="rounded border border-gray-200 px-2 py-1.5 text-xs" /><input v-model="item.degree" placeholder="学历" class="rounded border border-gray-200 px-2 py-1.5 text-xs" /><input v-model="item.startDate" placeholder="开始时间" class="rounded border border-gray-200 px-2 py-1.5 text-xs" /><div class="flex gap-1"><input v-model="item.endDate" placeholder="结束时间" class="min-w-0 flex-1 rounded border border-gray-200 px-2 py-1.5 text-xs" /><button class="text-gray-400 hover:text-red-600" aria-label="删除教育背景" @click="content.education.splice(index, 1)"><Trash2 class="h-3.5 w-3.5" /></button></div></div></div><button class="mt-3 inline-flex items-center gap-1 text-xs text-personal-700 hover:underline" @click="addEducation"><Plus class="h-3 w-3" /> 补充教育背景</button></details>

        <details open class="rounded border border-gray-200 p-3"><summary class="cursor-pointer text-xs font-medium text-gray-700">工作经历（{{ content.experience.length }}）</summary><div v-for="(item, index) in content.experience" :key="index" class="mt-2 space-y-2 border-t border-gray-100 pt-2"><div class="flex justify-end"><button class="text-[10px] text-personal-700 hover:underline" @click="moveExperienceToProject(index)">移动到项目经历</button></div><div class="grid gap-2 sm:grid-cols-4"><input v-model="item.company" placeholder="公司" class="rounded border border-gray-200 px-2 py-1.5 text-xs" /><input v-model="item.position" placeholder="职位" class="rounded border border-gray-200 px-2 py-1.5 text-xs" /><input v-model="item.startDate" placeholder="开始时间" class="rounded border border-gray-200 px-2 py-1.5 text-xs" /><div class="flex gap-1"><input v-model="item.endDate" placeholder="结束时间" class="min-w-0 flex-1 rounded border border-gray-200 px-2 py-1.5 text-xs" /><button class="text-gray-400 hover:text-red-600" aria-label="删除工作经历" @click="content.experience.splice(index, 1)"><Trash2 class="h-3.5 w-3.5" /></button></div></div><textarea :value="item.bullets.join('\n')" @input="item.bullets = ($event.target as HTMLTextAreaElement).value.split('\n').map(line => line.trim()).filter(Boolean)" rows="3" class="w-full rounded border border-gray-200 px-2 py-1.5 text-xs leading-5" placeholder="每行一条工作职责或成果" /></div><button class="mt-3 inline-flex items-center gap-1 text-xs text-personal-700 hover:underline" @click="addExperience"><Plus class="h-3 w-3" /> 补充工作经历</button></details>

        <details open class="rounded border border-gray-200 p-3"><summary class="cursor-pointer text-xs font-medium text-gray-700">项目经历（{{ content.projects.length }}）</summary><div v-for="(item, index) in content.projects" :key="index" class="mt-2 grid gap-2 border-t border-gray-100 pt-2"><div class="flex justify-end"><button class="text-[10px] text-personal-700 hover:underline" @click="moveProjectToExperience(index)">移动到工作经历</button></div><div class="grid gap-2 sm:grid-cols-2"><input v-model="item.name" placeholder="项目名称" class="rounded border border-gray-200 px-2 py-1.5 text-xs" /><div class="flex gap-1"><input v-model="item.role" placeholder="角色" class="min-w-0 flex-1 rounded border border-gray-200 px-2 py-1.5 text-xs" /><button class="text-gray-400 hover:text-red-600" aria-label="删除项目经历" @click="content.projects.splice(index, 1)"><Trash2 class="h-3.5 w-3.5" /></button></div></div><textarea v-model="item.description" rows="3" placeholder="项目描述 / 职责" class="w-full rounded border border-gray-200 px-2 py-1.5 text-xs leading-5" /><textarea v-model="item.result" rows="2" placeholder="项目成果" class="w-full rounded border border-gray-200 px-2 py-1.5 text-xs leading-5" /></div><button class="mt-3 inline-flex items-center gap-1 text-xs text-personal-700 hover:underline" @click="addProject"><Plus class="h-3 w-3" /> 补充项目经历</button></details>

        <div class="grid gap-3 sm:grid-cols-2"><label class="text-xs text-gray-700">专业技能（每行一条）<textarea :value="content.skills.technical.join('\n')" @input="updateList('technical', ($event.target as HTMLTextAreaElement).value)" rows="5" class="mt-1 w-full rounded border border-gray-200 px-3 py-2 text-xs leading-5" /></label><label class="text-xs text-gray-700">个人优势（每行一条）<textarea :value="content.skills.soft.join('\n')" @input="updateList('soft', ($event.target as HTMLTextAreaElement).value)" rows="5" class="mt-1 w-full rounded border border-gray-200 px-3 py-2 text-xs leading-5" /></label><label class="text-xs text-gray-700">奖项 / 证书（每行一条）<textarea :value="(content.certifications || []).join('\n')" @input="updateList('certifications', ($event.target as HTMLTextAreaElement).value)" rows="4" class="mt-1 w-full rounded border border-gray-200 px-3 py-2 text-xs leading-5" /></label><label class="text-xs text-gray-700">语言能力（每行一条）<textarea :value="(content.languages || []).join('\n')" @input="updateList('languages', ($event.target as HTMLTextAreaElement).value)" rows="4" class="mt-1 w-full rounded border border-gray-200 px-3 py-2 text-xs leading-5" /></label></div>
        <details class="rounded border border-gray-200 p-3"><summary class="cursor-pointer text-xs font-medium text-gray-700">查看识别原文</summary><pre class="mt-3 max-h-48 overflow-auto whitespace-pre-wrap text-[11px] leading-5 text-gray-600">{{ sourceText }}</pre></details>
      </div>
      <div class="sticky bottom-0 flex justify-end gap-2 border-t border-gray-100 bg-white px-5 py-4"><button class="btn-personal-outline text-xs" @click="emit('close')">取消</button><button class="btn-personal text-xs" :disabled="saving" @click="emit('confirm')"><Loader2 v-if="saving" class="h-3.5 w-3.5 animate-spin" /><Check v-else class="h-3.5 w-3.5" /> 确认并保存</button></div>
    </div>
  </div>
</template>
