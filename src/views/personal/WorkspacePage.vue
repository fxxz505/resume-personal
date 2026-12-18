<script setup lang="ts">
import { ref, computed, watch, nextTick, onBeforeUnmount } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import EntryActions from '@/components/EntryActions.vue'
import { useAppStore } from '@/stores/app'
import { useToast } from '@/composables/useToast'
import {
  ArrowRight, FilePlus2, FileText, Plus, Sparkles, Save, Wand2, Code2, Eye, Download, Upload,
  Check, X, Lightbulb, Clock, Loader2, Trash2, Undo2, Redo2, GitCompare, Copy, AlertTriangle, ArrowUp, ArrowDown, RotateCcw
} from 'lucide-vue-next'
import type { ResumeTemplate, Suggestion, SuggestionFieldDraft, ResumeContent, ResumeSectionKey } from '@/types'
import { api, extractTextWithOcr, reparseResumeText } from '@/api'
import { printPreviewAsPdf, resumeWebLink } from '@/utils/resumePdf'
import { getSuggestionTargetLabel, normalizeSuggestionSection } from '@/utils/suggestionTarget'
import { groupTechnicalSkills } from '@/utils/skillGroups'
import { buildWordDiff, findUnverifiedResumeClaims } from '@/utils/aiReview'
import { hasExcessiveContentLoss } from '@/utils/aiContentRetention'
import { getItem, removeItem, setItem, STORAGE_KEYS } from '@/api/localDb'
import ResumeImportReviewDialog from '@/components/ResumeImportReviewDialog.vue'

import { compareContent } from '@/utils/versionDiff'
import { reviewCopy } from '@/utils/reviewCopy'
import { reviewResume } from '@/utils/resumeReview'
import { sampleResume } from '@/utils/sampleResume'

const store = useAppStore()
const toast = useToast()
const route = useRoute()
const router = useRouter()

// Each route gets its own editor instance. A demo never selects a stored resume.
const sampling = route.name === 'demo'
const submitted = route.name === 'submission'
const readOnly = sampling || submitted
const application = submitted ? store.applications.find(item => item.id === route.params.applicationId) : undefined
const snapshot = application?.submittedResume
const sourceResume = computed(() => snapshot && store.resumes.find(item => item.id === snapshot.id))
const differences = computed(() => {
  const current = sourceResume.value
  if (!current || !snapshot) return []
  const fields = compareContent(current.content, snapshot.content)
  if (current.templateId !== snapshot.templateId) {
    const title = (id: string) => store.templates.find(t => t.id === id)?.name || id || '默认'
    fields.unshift({ label: '模板', current: title(current.templateId), target: title(snapshot.templateId) })
  }
  return fields
})
const activeTab = ref<'edit' | 'preview'>(readOnly ? 'preview' : 'edit')
const selectedResumeId = ref('')
const resumePreview = ref<HTMLElement | null>(null)
const resumeFileInput = ref<HTMLInputElement | null>(null)
const uploadingResume = ref(false)
const reparsingResume = ref(false)
const importDraft = ref<{ file: File; content: ResumeContent; sourceText: string; warning: string } | null>(null)
const selectedResume = computed(() => store.resumes.find(r => r.id === selectedResumeId.value))

/** 当前简历对应的模板配置（用于预览模式渲染） */
const sampleStyle = computed({
  get: () => store.templates.find(t => t.id === route.query.template)?.id ?? 'tpl-business-classic',
  set: (template: string) => { void router.replace({ name: 'demo', query: { template } }) },
})
function cycleTemplate(step: number) {
  const templates = store.templates
  const index = templates.findIndex(t => t.id === sampleStyle.value)
  if (templates.length) sampleStyle.value = templates[(index + step + templates.length) % templates.length].id
}
const currentTemplate = computed<ResumeTemplate | null>(() => {
  const resume = selectedResume.value
  if (submitted) return store.templates.find(t => t.id === snapshot?.templateId) || null
  if (sampling) return store.templates.find(t => t.id === sampleStyle.value) || null
  if (!resume || !resume.templateId) return null
  return store.templates.find(t => t.id === resume.templateId) || null
})

/** 默认模板配置（无模板时使用） */
const defaultTemplateConfig = {
  primaryColor: '#4f46e5',
  fontFamily: 'system-ui, -apple-system, sans-serif',
  layout: 'single-column' as const,
  headerStyle: 'left' as const,
  showPhoto: false,
}

/** 实际生效的模板配置。正文始终使用单栏，避免打印时窄栏断词。 */
const templateConfig = computed(() => {
  const tpl = currentTemplate.value
  if (!tpl) return defaultTemplateConfig
  return { ...defaultTemplateConfig, ...tpl.config, layout: 'single-column' as const }
})

/** 将模板色预先混合成 HEX，避免 html2canvas 无法解析现代 CSS 颜色函数。 */
function blendHexWithWhite(hex: string, ratio: number) {
  const normalized = /^#[\da-f]{6}$/i.test(hex) ? hex.slice(1) : '4f46e5'
  const channels = [0, 2, 4].map(offset => parseInt(normalized.slice(offset, offset + 2), 16))
  const mixed = channels.map(channel => Math.round(channel * ratio + 255 * (1 - ratio)))
  return `#${mixed.map(channel => channel.toString(16).padStart(2, '0')).join('')}`
}

/** 预览模式根容器样式：应用主题色与字体 */
const previewStyle = computed(() => ({
  '--tpl-primary': templateConfig.value.primaryColor,
  '--tpl-primary-soft': blendHexWithWhite(templateConfig.value.primaryColor, 0.12),
  '--tpl-primary-border': blendHexWithWhite(templateConfig.value.primaryColor, 0.28),
  fontFamily: templateConfig.value.fontFamily,
}))

/** 预览模式布局类 */
const layoutClass = computed(() => {
  const templateId = currentTemplate.value?.id
  if (templateId === 'tpl-business-classic') return 'tpl-layout-business'
  if (templateId === 'tpl-creative-banner') return 'tpl-layout-creative'
  if (templateId === 'tpl-academic-formal') return 'tpl-layout-academic'
  if (templateId === 'tpl-ats-single-column') return 'tpl-layout-ats'
  if (templateId === 'tpl-modern-sidebar') return 'tpl-layout-modern-sidebar'
  if (templateId === 'tpl-timeline-classic') return 'tpl-layout-timeline'
  if (templateId === 'tpl-executive-formal') return 'tpl-layout-executive'
  if (templateId === 'tpl-consulting-brief') return 'tpl-layout-consulting'
  if (templateId === 'tpl-product-editorial') return 'tpl-layout-product'
  if (templateId === 'tpl-campus-fresh') return 'tpl-layout-campus'
  return 'tpl-layout-single-column'
})

/** 预览模式头部样式类 */
const headerClass = computed(() => {
  switch (templateConfig.value.headerStyle) {
    case 'centered': return 'tpl-header-centered'
    case 'banner': return 'tpl-header-banner'
    default: return 'tpl-header-left'
  }
})

/** 简历内容的默认结构，确保模板中访问的字段都有默认值 */
const defaultContent = () => ({
  basicInfo: { name: '', phone: '', email: '', location: '', summary: '', links: [] as string[] },
  education: [] as any[],
  experience: [] as any[],
  projects: [] as any[],
  skills: { technical: [] as string[], soft: [] as string[] },
  certifications: [] as string[],
  languages: [] as string[],
  sectionOrder: ['education', 'experience', 'projects', 'skills'] as ResumeSectionKey[],
})

const defaultSectionOrder: ResumeSectionKey[] = ['education', 'experience', 'projects', 'skills']
const sectionLabels: Record<ResumeSectionKey, string> = {
  education: '教育背景',
  experience: '工作经历',
  projects: '项目经历',
  skills: '技能与证书',
}

const editContent = ref<any>(snapshot ? mergeContent(cloneContent(snapshot.content)) : sampling ? mergeContent(cloneContent(sampleResume)) : defaultContent())
const privatePreview = ref(false)
const hiddenTerms = ref('')
const reviewResult = computed(() => reviewCopy(editContent.value, hiddenTerms.value))
const previewContent = computed(() => privatePreview.value ? reviewResult.value.copy : editContent.value)
watch(selectedResumeId, () => { hiddenTerms.value = '' })
watch([activeTab, selectedResumeId], () => { privatePreview.value = false })
const groupedTechnicalSkills = computed(() => groupTechnicalSkills(previewContent.value.skills?.technical || []))
const savedContentSnapshot = ref('')
const conflict = ref('')
let originalBody = ''
let expectedDraft: string | undefined
const recoveredDraft = ref(false)
const draftState = ref<'pending' | 'stored' | 'error'>('pending')
const draftTime = ref('')
const draftStatus = computed(() => {
  if (conflict.value) return '已暂停保存'
  if (!hasUnsavedChanges.value) return '已保存'
  if (draftState.value === 'error') return '暂存失败，请保存'
  if (draftState.value === 'stored') return `草稿已暂存 ${draftTime.value}`
  return '尚未保存'
})
const history = ref<any[]>([])
const historyIndex = ref(-1)
let draftTimer: ReturnType<typeof setTimeout> | null = null
let historyTimer: ReturnType<typeof setTimeout> | null = null
let applyingHistory = false
const hasUnsavedChanges = computed(() => Boolean(selectedResumeId.value) && JSON.stringify(editContent.value) !== savedContentSnapshot.value)
const pendingEdit = computed(() => historyIndex.value >= 0 && JSON.stringify(editContent.value) !== JSON.stringify(history.value[historyIndex.value]))
const canUndoEdit = computed(() => historyIndex.value > 0 || pendingEdit.value)
const canRedoEdit = computed(() => !pendingEdit.value && historyIndex.value >= 0 && historyIndex.value < history.value.length - 1)

/** 合并简历内容与默认结构，确保所有字段存在 */
function mergeContent(content: any): any {
  const base = defaultContent()
  if (!content || typeof content !== 'object') return base
  return {
    basicInfo: { ...base.basicInfo, ...(content.basicInfo || {}), links: Array.isArray(content.basicInfo?.links) ? content.basicInfo.links : [] },
    education: Array.isArray(content.education) ? content.education.map((item: any) => ({ ...item, startDate: normalizeMonth(item.startDate), endDate: normalizeMonth(item.endDate) })) : base.education,
    experience: Array.isArray(content.experience) ? content.experience.map((item: any) => ({ ...item, startDate: normalizeMonth(item.startDate), endDate: normalizeMonth(item.endDate) })) : base.experience,
    projects: Array.isArray(content.projects) ? content.projects : base.projects,
    skills: content.skills || base.skills,
    certifications: Array.isArray(content.certifications) ? content.certifications : base.certifications,
    languages: Array.isArray(content.languages) ? content.languages : base.languages,
    sectionOrder: normalizeSectionOrder(content.sectionOrder),
  }
}

function normalizeSectionOrder(value: unknown): ResumeSectionKey[] {
  const items = Array.isArray(value) ? value.filter((item): item is ResumeSectionKey => defaultSectionOrder.includes(item as ResumeSectionKey)) : []
  return [...items, ...defaultSectionOrder.filter(item => !items.includes(item))]
}

const orderedPreviewSections = computed(() => normalizeSectionOrder(editContent.value.sectionOrder))

function movePreviewSection(section: ResumeSectionKey, direction: -1 | 1) {
  const order = normalizeSectionOrder(editContent.value.sectionOrder)
  const currentIndex = order.indexOf(section)
  const nextIndex = currentIndex + direction
  if (currentIndex < 0 || nextIndex < 0 || nextIndex >= order.length) return
  ;[order[currentIndex], order[nextIndex]] = [order[nextIndex], order[currentIndex]]
  editContent.value.sectionOrder = order
}

function restoreDefaultSectionOrder() {
  editContent.value.sectionOrder = [...defaultSectionOrder]
  toast.success('已恢复默认区块顺序')
}

function normalizeMonth(value: unknown) {
  const text = String(value || '').trim()
  if (!text || text === '至今') return text
  const match = text.match(/^(\d{4})[.年/-](\d{1,2})(?:月)?$/)
  return match ? `${match[1]}-${match[2].padStart(2, '0')}` : text
}

function cloneContent(content: any) {
  return JSON.parse(JSON.stringify(content))
}

function workspaceDrafts() {
  return getItem<Record<string, { content: ResumeContent; savedAt: string }>>(STORAGE_KEYS.workspaceDrafts, {})
}

// Check synchronously too: the storage event can arrive after a keyboard shortcut.
function canWrite(id = selectedResumeId.value, draft = workspaceDrafts()[id]) {
  if (readOnly || !id) return false
  const current = api.resumes.readLocal(id)
  if (!current) conflict.value = '原简历已被删除'
  else if (JSON.stringify(current.content) !== originalBody) conflict.value = '其他页面已更新简历'
  else if (JSON.stringify(draft) !== expectedDraft) conflict.value = '其他页面已更改草稿'
  else conflict.value = ''
  return !conflict.value
}

function checkStorage(event: StorageEvent) {
  if (event.key === null || event.key === STORAGE_KEYS.resumes || event.key === STORAGE_KEYS.workspaceDrafts) canWrite()
}

function resetEditHistory(content: any) {
  if (draftTimer) clearTimeout(draftTimer)
  if (historyTimer) clearTimeout(historyTimer)
  history.value = [cloneContent(content)]
  historyIndex.value = 0
}

function loadResumeEditor(resume: any) {
  const persisted = mergeContent(cloneContent(resume.content || {}))
  const draft = workspaceDrafts()[resume.id]
  originalBody = JSON.stringify(resume.content)
  expectedDraft = JSON.stringify(draft)
  canWrite(resume.id, draft)
  const draftContent = draft?.content ? mergeContent(draft.content) : null
  draftTime.value = draft?.savedAt ? formatTime(draft.savedAt) : ''
  draftState.value = draft ? 'stored' : 'pending'
  recoveredDraft.value = Boolean(draftContent && JSON.stringify(draftContent) !== JSON.stringify(persisted))
  applyingHistory = true
  editContent.value = draftContent || persisted
  savedContentSnapshot.value = JSON.stringify(persisted)
  resetEditHistory(editContent.value)
  nextTick(() => { applyingHistory = false })
}

function acceptPersistedResume(resume: any) {
  const content = mergeContent(cloneContent(resume.content || {}))
  applyingHistory = true
  editContent.value = content
  savedContentSnapshot.value = JSON.stringify(content)
  originalBody = JSON.stringify(resume.content)
  clearWorkspaceDraft(resume.id)
  resetEditHistory(content)
  nextTick(() => { applyingHistory = false })
}

function formatTime(value: string) {
  return new Date(value).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
}

function persistWorkspaceDraftFor(resumeId: string, content: ResumeContent) {
  if (!resumeId) return
  const drafts = workspaceDrafts()
  if (!canWrite(resumeId, drafts[resumeId])) return false
  drafts[resumeId] = { content: cloneContent(content), savedAt: new Date().toISOString() }
  try {
    setItem(STORAGE_KEYS.workspaceDrafts, drafts)
    expectedDraft = JSON.stringify(drafts[resumeId])
    draftTime.value = formatTime(drafts[resumeId].savedAt)
    draftState.value = 'stored'
    return true
  } catch {
    draftState.value = 'error'
    return false
  }
}

function persistWorkspaceDraft() {
  if (!selectedResumeId.value) return
  if (!hasUnsavedChanges.value) return
  return persistWorkspaceDraftFor(selectedResumeId.value, editContent.value)
}

function clearWorkspaceDraft(resumeId = selectedResumeId.value) {
  if (!resumeId) return
  const drafts = workspaceDrafts()
  if (!canWrite(resumeId, drafts[resumeId]) || !drafts[resumeId]) return
  delete drafts[resumeId]
  if (Object.keys(drafts).length) setItem(STORAGE_KEYS.workspaceDrafts, drafts)
  else removeItem(STORAGE_KEYS.workspaceDrafts)
  expectedDraft = undefined
  recoveredDraft.value = false
}

function discardRecoveredDraft() {
  if (!canWrite()) return toast.error('请先处理简历冲突')
  const resume = selectedResume.value
  if (!resume || !window.confirm('放弃当前草稿并恢复到上次保存的内容？')) return
  clearWorkspaceDraft(resume.id)
  loadResumeEditor({ ...resume, content: resume.content })
}

function applyHistorySnapshot(index: number) {
  const snapshot = history.value[index]
  if (!snapshot) return
  applyingHistory = true
  if (historyTimer) clearTimeout(historyTimer)
  if (draftTimer) clearTimeout(draftTimer)
  structureRevision++
  assistantTargetKey.value = 'basicInfo.summary'
  historyIndex.value = index
  editContent.value = cloneContent(snapshot)
  if (hasUnsavedChanges.value) persistWorkspaceDraft()
  else clearWorkspaceDraft()
  nextTick(() => { applyingHistory = false })
}

function recordEdit() {
  if (!pendingEdit.value) return
  history.value = [...history.value.slice(0, historyIndex.value + 1), cloneContent(editContent.value)].slice(-50)
  historyIndex.value = history.value.length - 1
}

function undoEdit() {
  recordEdit()
  if (canUndoEdit.value) applyHistorySnapshot(historyIndex.value - 1)
}

function redoEdit() {
  if (canRedoEdit.value) applyHistorySnapshot(historyIndex.value + 1)
}

watch(editContent, () => {
  if (applyingHistory || !selectedResumeId.value) return
  if (draftTimer) clearTimeout(draftTimer)
  draftState.value = 'pending'
  if (hasUnsavedChanges.value) draftTimer = setTimeout(persistWorkspaceDraft, 600)
  else clearWorkspaceDraft()
  if (historyTimer) clearTimeout(historyTimer)
  historyTimer = setTimeout(recordEdit, 350)
}, { deep: true })

// 监听 resumes 加载完成后，自动选中第一份简历
watch(() => store.resumes, (resumes) => {
  if (!readOnly && resumes.length > 0 && !selectedResumeId.value) {
    const requested = typeof route.query.resumeId === 'string' ? route.query.resumeId : ''
    const resume = resumes.find(item => item.id === requested) || resumes.find(item => item.id === store.currentResume?.id) || resumes[0]
    selectedResumeId.value = resume.id
    loadResumeEditor(resume)
    store.setCurrentResume(resume)
  }
}, { immediate: true })

watch(() => route.query.resumeId, (resumeId) => {
  if (readOnly || route.name !== 'workspace' || typeof resumeId !== 'string' || resumeId === selectedResumeId.value) return
  const resume = store.resumes.find(item => item.id === resumeId)
  if (resume) selectedResumeId.value = resume.id
})

// 切换简历时更新编辑内容
let revertingSelection = false
watch(selectedResumeId, (newId, oldId) => {
  if (revertingSelection) {
    revertingSelection = false
    return
  }
  if (oldId && hasUnsavedChanges.value && !persistWorkspaceDraftFor(oldId, editContent.value)) {
    revertingSelection = true
    selectedResumeId.value = oldId
    toast.error('草稿暂存失败，请先保存当前简历')
    return
  }
  fieldOptimizationDraft.value = null
  selectedSuggestion.value = null
  store.analysis = null
  if (store.lastSuggestionUndo?.resumeId !== newId) store.lastSuggestionUndo = null
  const resume = store.resumes.find(r => r.id === newId)
  if (resume) {
    loadResumeEditor(resume)
    store.setCurrentResume(resume)
  }
})

function protectUnsavedChanges(event: BeforeUnloadEvent) {
  if (!hasUnsavedChanges.value) return
  persistWorkspaceDraft()
  event.preventDefault()
  event.returnValue = ''
}

function saveShortcut(event: KeyboardEvent) {
  if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== 's' || event.isComposing || !selectedResumeId.value) return
  event.preventDefault()
  if (!store.loading.submitting && !document.querySelector('[role=dialog], dialog[open]')) void saveResume()
}
window.addEventListener('storage', checkStorage)
window.addEventListener('keydown', saveShortcut)
window.addEventListener('beforeunload', protectUnsavedChanges)
onBeforeRouteLeave(() => {
  if (!hasUnsavedChanges.value) return true
  if (!persistWorkspaceDraft()) return window.confirm('草稿暂存失败，离开将丢失修改。仍要离开吗？')
  return window.confirm('当前简历还有未保存修改，草稿已暂存在本地。仍要离开工作台吗？')
})
onBeforeUnmount(() => {
  if (draftTimer) clearTimeout(draftTimer)
  if (historyTimer) clearTimeout(historyTimer)
  persistWorkspaceDraft()
  window.removeEventListener('storage', checkStorage)
  window.removeEventListener('keydown', saveShortcut)
  window.removeEventListener('beforeunload', protectUnsavedChanges)
})

const aiPanelOpen = ref(false)
const editorScroll = ref<HTMLElement | null>(null)
watch(activeTab, () => editorScroll.value?.scrollTo(0, 0))
const editorSections = ['基本信息', '工作经历', '教育背景', '项目经历', '技能与证书']
function jumpToSection(index: number) {
  const heading = document.getElementById(`editor-section-${index}`)
  heading?.focus({ preventScroll: true })
  heading?.scrollIntoView({ block: 'start' })
}
function cleanList(fields: Record<string, string[]>, key: string) {
  const lines = fields[key]
  const cleaned = lines.map(line => line.trim()).filter(Boolean)
  if (lines.length !== cleaned.length || lines.some((line, index) => line !== cleaned[index])) fields[key] = cleaned
}
function cleanEditorLists() {
  cleanList(editContent.value.basicInfo, 'links')
  for (const { key } of extraFields) cleanList(editContent.value, key)
}
const extraFields = [
  { key: 'certifications', label: '证书', example: '例如：软件设计师（中级）' },
  { key: 'languages', label: '语言能力', example: '例如：英语 · 可作为工作语言' },
] as const
const moreTools = ref(false)
const creating = ref(false)
async function copySample() {
  if (creating.value) return
  creating.value = true
  try {
    const resume = await store.createResume({
      title: '示例简历 · 请替换为真实经历', templateId: sampleStyle.value,
      content: cloneContent(editContent.value),
    })
    await router.replace({ name: 'workspace', query: { resumeId: resume.id } })
  } catch { toast.error('无法创建副本，请检查本地存储空间') }
  finally { creating.value = false }
}

function loadLatest() {
  const latest = api.resumes.readLocal(selectedResumeId.value)
  if (!latest) return canWrite()
  if (hasUnsavedChanges.value && !window.confirm('放弃本页修改，载入最新简历和草稿？')) return
  const index = store.resumes.findIndex(item => item.id === latest.id)
  store.resumes[index] = latest
  store.setCurrentResume(latest)
  fieldOptimizationDraft.value = null
  selectedSuggestion.value = null
  store.analysis = null
  store.lastSuggestionUndo = null
  loadResumeEditor(latest)
}

async function keepLocalCopy() {
  const source = selectedResume.value
  if (!source || creating.value) return
  creating.value = true
  try {
    const copy = await store.createResume({
      title: `${source.title} · 副本`, templateId: source.templateId,
      targetIndustry: source.targetIndustry, targetPosition: source.targetPosition,
      content: cloneContent(editContent.value),
    })
    // The copy now owns this buffer. Never flush it back to the old draft on selection change.
    savedContentSnapshot.value = JSON.stringify(editContent.value)
    selectedResumeId.value = copy.id
    await nextTick()
    await router.replace({ name: 'workspace', query: { resumeId: copy.id } })
    const latest = api.resumes.readLocal(source.id)
    const index = store.resumes.findIndex(row => row.id === source.id)
    if (index >= 0) store.resumes.splice(index, 1, ...(latest ? [latest] : []))
  } catch { toast.error('无法创建副本，请检查本地存储空间') }
  finally { creating.value = false }
}

async function startBlank() {
  if (creating.value) return
  creating.value = true
  try {
    const resume = await store.createResume({ title: '我的简历', content: defaultContent() })
    selectedResumeId.value = resume.id
    activeTab.value = 'edit'
  } catch { toast.error('创建失败，请检查本地存储空间') }
  finally { creating.value = false }
}
const aiInput = ref('')
const aiLoading = ref(false)
const aiAssistantResult = ref('')
const aiAssistantResultTitle = ref('')
const assistantAction = ref<'rewrite' | 'compress' | 'expand'>('rewrite')
const assistantActions = [
  { value: 'rewrite', label: '美化简历', hint: '职业化措辞，突出贡献，保留原有事实' },
  { value: 'compress', label: '精简内容', hint: '减少冗余，保留关键贡献' },
  { value: 'expand', label: '补全信息', hint: '补充可验证的职责与结果框架' },
] as const
const assistantPromptTemplates = [
  '美化简历措辞，使用强行动动词，突出个人贡献',
  '按“技术/方法 + 实现功能 + 个人贡献”写成 3-5 条，补全已知实现细节',
  '分点改写，每点突出一个职责或成果，不编造数据',
  '保留真实技术栈，突出技术决策和个人贡献',
  '精简为 3 条，每条不超过 35 字，去掉重复表述',
  '面向前端岗位，突出性能、交互和协作贡献',
]
type EditableAiTarget = {
  key: string
  label: string
  section: string
  getValue: () => string
  setValue: (content: ResumeContent, value: string) => void
}
const assistantTargetKey = ref('basicInfo.summary')
const fieldOptimizationDraft = ref<{ target: EditableAiTarget; action: typeof assistantAction.value; before: string; after: string; instruction: string } | null>(null)
const fieldOptimizing = ref(false)
const fieldApplying = ref(false)
const fieldClaimsConfirmed = ref(false)
watch(() => fieldOptimizationDraft.value?.after, () => { fieldClaimsConfirmed.value = false }, { flush: 'sync' })
const fieldOptimizationDiff = computed(() => fieldOptimizationDraft.value
  ? buildWordDiff(fieldOptimizationDraft.value.before, fieldOptimizationDraft.value.after)
  : [])
const fieldClaimRisks = computed(() => fieldOptimizationDraft.value
  ? findUnverifiedResumeClaims(fieldOptimizationDraft.value.before, fieldOptimizationDraft.value.after)
  : [])

const editableAiTargets = computed<EditableAiTarget[]>(() => {
  const targets: EditableAiTarget[] = [{
    key: 'basicInfo.summary', label: '个人简介', section: '个人简介',
    getValue: () => editContent.value.basicInfo.summary || '',
    setValue: (content, value) => { content.basicInfo.summary = value },
  }]
  editContent.value.experience.forEach((experience: any, experienceIndex: number) => {
    const bullets = Array.isArray(experience.bullets) ? experience.bullets : []
    bullets.forEach((_bullet: string, bulletIndex: number) => targets.push({
      key: `experience.${experienceIndex}.bullets.${bulletIndex}`,
      label: `工作经历 ${experienceIndex + 1} / 第 ${bulletIndex + 1} 条`,
      section: '工作经历',
      getValue: () => editContent.value.experience[experienceIndex]?.bullets?.[bulletIndex] || '',
      setValue: (content, value) => { content.experience[experienceIndex].bullets[bulletIndex] = value },
    }))
  })
  editContent.value.projects.forEach((_project: any, projectIndex: number) => {
    targets.push({
      key: `projects.${projectIndex}.description`, label: `项目 ${projectIndex + 1} / 项目描述`, section: '项目描述',
      getValue: () => editContent.value.projects[projectIndex]?.description || '',
      setValue: (content, value) => { content.projects[projectIndex].description = value },
    }, {
      key: `projects.${projectIndex}.result`, label: `项目 ${projectIndex + 1} / 项目成果`, section: '项目成果',
      getValue: () => editContent.value.projects[projectIndex]?.result || '',
      setValue: (content, value) => { content.projects[projectIndex].result = value },
    })
  })
  return targets
})

const selectedAssistantTarget = computed(() => editableAiTargets.value.find(target => target.key === assistantTargetKey.value) || editableAiTargets.value[0])

function applyAssistantPrompt(prompt: string) {
  aiInput.value = prompt
}

function splitResumePoints(value: string): string[] {
  return String(value || '')
    .split(/\r?\n+/)
    .map(line => line.replace(/^\s*(?:[-*+]|[•·]|\d+[.)、．])\s*/, '').trim())
    .filter(Boolean)
}

function formatAiDraft(target: EditableAiTarget, value: string): string {
  const text = String(value || '').trim()
  if (!/项目|工作|经历|描述|成果/.test(target.section)) return text
  const points = splitResumePoints(text)
  if (points.length > 1) return points.map(point => `- ${point}`).join('\n')
  const sentences = text.split(/(?<=[。；;！!?])\s*/).map(item => item.trim()).filter(Boolean)
  return sentences.length > 1 ? sentences.map(item => `- ${item}`).join('\n') : text
}

function buildAssistantContext(target: EditableAiTarget): string {
  const projectMatch = target.key.match(/^projects\.(\d+)\./)
  if (!projectMatch) return ''
  const project = editContent.value.projects[Number(projectMatch[1])]
  if (!project) return ''
  const facts = [
    project.name ? `项目名称：${project.name}` : '',
    project.role ? `项目角色：${project.role}` : '',
    project.techStack?.length ? `技术栈：${project.techStack.join('、')}` : '',
    project.result ? `已知成果：${project.result}` : '',
  ].filter(Boolean)
  return facts.length ? `\n\n项目已知事实（必须优先使用，不得虚构）：\n${facts.join('\n')}` : ''
}

function findEditableAiTarget(key: string) {
  return editableAiTargets.value.find(target => target.key === key)
}

async function openFieldOptimization(target: EditableAiTarget, instruction = '') {
  await runAssistantAction(target, 'rewrite', instruction)
}

async function runAssistantAction(
  target: EditableAiTarget,
  action: 'rewrite' | 'compress' | 'expand' = assistantAction.value,
  instruction = '',
) {
  if (fieldOptimizing.value || fieldApplying.value) return
  const sourceRevision = structureRevision
  const previousDraft = fieldOptimizationDraft.value
  const sourceId = selectedResumeId.value
  const before = target.getValue().trim()
  if (!before) return toast.error(`请先填写${target.label}，再使用 AI 优化。`)
  const labels = { rewrite: '优化表达', compress: '精简内容', expand: '补全信息' }
  fieldOptimizing.value = true
  try {
    const context = buildAssistantContext(target)
    const source = `${before}${context}`
    const after = action === 'expand'
      ? await store.expandSection(target.section, source, instruction)
      : action === 'compress'
        ? await store.compressSection(target.section, source, instruction)
        : await store.rewriteSection(target.section, source, instruction)
    if (previousDraft !== fieldOptimizationDraft.value) return
    if (sourceRevision !== structureRevision || sourceId !== selectedResumeId.value || context !== buildAssistantContext(target) || findEditableAiTarget(target.key)?.getValue().trim() !== before) {
      toast.error('简历或原文已变更，请重新生成建议')
      return
    }
    const formattedAfter = formatAiDraft(target, after)
    const normalize = (value: string) => value.replace(/[\s\-•·，。；;、]/g, '')
    if (normalize(formattedAfter) === normalize(before)) {
      toast.error('AI 返回结果与原文没有实质变化，请使用提示词说明需要突出或精简的内容。')
      return
    }
    if (action !== 'compress' && hasExcessiveContentLoss(before, formattedAfter)) {
      toast.error('AI 草稿遗漏了较多原有内容，已阻止应用。请重新生成，要求保留全部职责、技术和成果。')
      return
    }
    fieldOptimizationDraft.value = { target, action, before, after: formattedAfter, instruction }
    fieldClaimsConfirmed.value = false
    showAssistantResult(`${target.label}：${labels[action]}`, formattedAfter)
  } catch (e: any) {
    toast.error(e?.message || `${labels[action]}失败`)
  } finally {
    fieldOptimizing.value = false
  }
}

async function rerunFieldOptimization() {
  const draft = fieldOptimizationDraft.value
  if (!draft) return
  await runAssistantAction(draft.target, draft.action, draft.instruction)
}

async function confirmFieldOptimization() {
  if (!canWrite()) return toast.error('请先处理简历冲突')
  const draft = fieldOptimizationDraft.value
  if (!draft || !selectedResume.value || fieldApplying.value || fieldOptimizing.value || !draft.after.trim()) return
  if (findEditableAiTarget(draft.target.key)?.getValue().trim() !== draft.before) return toast.error('原文已变更，请重新生成建议')
  if (fieldClaimRisks.value.length && !fieldClaimsConfirmed.value) return toast.error('请先核对 AI 新增的数字、技术或资质。')
  fieldApplying.value = true
  try {
    const before = cloneContent(editContent.value)
    const after = cloneContent(before)
    draft.target.setValue(after, draft.after.trim())
    const updated = store.applyFieldEdit(selectedResume.value, before, after, draft.target.label)
    acceptPersistedResume(updated)
    fieldOptimizationDraft.value = null
    toast.success(`已应用到${draft.target.label}，可在版本管理中回滚。`)
  } catch (e: any) {
    toast.error(e?.name === 'QuotaExceededError' ? '存储空间不足，原文和建议已保留，请释放空间后重试。' : e?.message || '应用 AI 优化失败')
  } finally {
    fieldApplying.value = false
  }
}

function showAssistantResult(title: string, result: string) {
  const text = result.trim()
  if (!text) return
  aiAssistantResultTitle.value = title
  aiAssistantResult.value = text
}

async function copyAssistantResult() {
  if (!aiAssistantResult.value) return
  try {
    await navigator.clipboard.writeText(aiAssistantResult.value)
    toast.success('已复制 AI 输出')
  } catch {
    toast.error('复制失败，请手动选择文本复制')
  }
}

/** 发送 AI 指令，调用真实 AI 重写接口 */
async function sendAiCommand() {
  if (!aiInput.value.trim() || !selectedResumeId.value) return
  const target = selectedAssistantTarget.value
  if (!target) return toast.error('当前简历没有可优化的字段。')
  await runAssistantAction(target, assistantAction.value, aiInput.value)
  aiInput.value = ''
}

async function quickRunAssistantAction(action: 'rewrite' | 'compress' | 'expand') {
  if (!selectedResumeId.value || !selectedAssistantTarget.value) return
  assistantAction.value = action
  await runAssistantAction(selectedAssistantTarget.value, action)
}

/** 快捷指令：AI 分析简历 */
async function quickAnalyze() {
  if (!canWrite()) return toast.error('请先处理简历冲突')
  if (!selectedResumeId.value) return
  aiLoading.value = true
  try {
    const updated = await store.updateResume(selectedResumeId.value, { content: editContent.value })
    acceptPersistedResume(updated)
    store.setCurrentResume(updated)
    await store.startAnalysis(selectedResumeId.value)
    toast.success('AI 分析完成，请查看建议')
  } catch (e: any) {
    toast.error(e?.message || '分析失败')
  } finally {
    aiLoading.value = false
  }
}

const selectedSuggestion = ref<Suggestion | null>(null)
const suggestionDraftLines = ref<string[]>([])
const suggestionFieldDraft = ref<SuggestionFieldDraft | null>(null)
const refinementInstruction = ref('')
const refiningSuggestion = ref(false)
const applyingSuggestion = ref(false)
const suggestionClaimsConfirmed = ref(false)

const suggestionTargetSection = computed(() => normalizeSuggestionSection(selectedSuggestion.value?.section))
const suggestionTargetLabel = computed(() => getSuggestionTargetLabel(selectedSuggestion.value?.section))
const suggestionDraftText = computed(() => {
  const value = suggestionFieldDraft.value?.value
  return Array.isArray(value) ? value.join('\n') : String(value || '')
})
watch(suggestionDraftText, () => { suggestionClaimsConfirmed.value = false }, { flush: 'sync' })
const suggestionDiff = computed(() => buildWordDiff(suggestionCurrentValue(), suggestionDraftText.value))
const suggestionClaimRisks = computed(() => findUnverifiedResumeClaims(suggestionCurrentValue(), suggestionDraftText.value))

/** Read the actual current field so the comparison never relies on a stale AI-returned original. */
function suggestionCurrentValue(suggestion = selectedSuggestion.value): string {
  if (!suggestion) return ''
  const section = normalizeSuggestionSection(suggestion.section)
  if (!section) return suggestion.original || ''
  if (section === 'basicInfo.summary') return editContent.value.basicInfo.summary || ''
  if (section === 'basicInfo.email') return editContent.value.basicInfo.email || ''
  if (section === 'skills.technical') return (editContent.value.skills.technical || []).join('\n')
  const experienceIndex = Number(section.match(/^experience\[(\d+)]/)?.[1])
  if (Number.isInteger(experienceIndex) && editContent.value.experience[experienceIndex]) return (editContent.value.experience[experienceIndex].bullets || []).join('\n')
  const projectIndex = Number(section.match(/^projects\[(\d+)]/)?.[1])
  if (Number.isInteger(projectIndex) && editContent.value.projects[projectIndex]) return editContent.value.projects[projectIndex].description || ''
  return suggestion.original || ''
}

/** Show the before/after text and let the user edit long suggestions before applying them. */
function openSuggestionPreview(suggestion: Suggestion) {
  selectedSuggestion.value = suggestion
  suggestionDraftLines.value = suggestion.suggested.split('\n').filter(Boolean)
  if (!suggestionDraftLines.value.length) suggestionDraftLines.value = ['']
  const section = normalizeSuggestionSection(suggestion.section)
  if (section === 'basicInfo.summary') suggestionFieldDraft.value = { field: 'summary', label: '个人简介', value: suggestion.suggested }
  else if (section === 'skills.technical') suggestionFieldDraft.value = { field: 'technicalSkills', label: '技术技能', value: suggestion.suggested.split(/[，,、\n]+/).filter(Boolean) }
  else if (section.startsWith('experience[')) suggestionFieldDraft.value = { field: 'experienceBullets', label: '工作经历要点', value: [...suggestionDraftLines.value] }
  else if (section.startsWith('projects[')) suggestionFieldDraft.value = { field: 'projectDescription', label: '项目描述', value: suggestion.suggested }
  else if (section === 'basicInfo.email') suggestionFieldDraft.value = { field: 'email', label: '邮箱', value: suggestion.suggested }
  else suggestionFieldDraft.value = null
  refinementInstruction.value = ''
  suggestionClaimsConfirmed.value = false
}

function addSuggestionDraftLine() {
  suggestionDraftLines.value.push('')
  if (suggestionFieldDraft.value && Array.isArray(suggestionFieldDraft.value.value)) suggestionFieldDraft.value.value = suggestionDraftLines.value
}

function removeSuggestionDraftLine(index: number) {
  if (suggestionDraftLines.value.length === 1) return
  suggestionDraftLines.value.splice(index, 1)
  if (suggestionFieldDraft.value && Array.isArray(suggestionFieldDraft.value.value)) suggestionFieldDraft.value.value = suggestionDraftLines.value
}

/** Confirm the reviewed suggestion. Store snapshots the original before persistence. */
async function applySuggestion(suggestionId: string) {
  if (!canWrite()) return toast.error('请先处理简历冲突')
  const suggestion = selectedSuggestion.value
  if (!suggestion || applyingSuggestion.value) return
  if (!suggestionTargetSection.value || !suggestionFieldDraft.value) {
    return toast.error('Unable to identify the resume field for this suggestion. Please generate a new suggestion and try again.')
  }
  const edited = suggestionDraftLines.value.map(line => line.trim()).filter(Boolean).join('\n')
  if (!edited) return toast.error('请至少保留一条建议内容')
  const fieldValue = suggestionFieldDraft.value?.value
  const editedValue = Array.isArray(fieldValue) ? suggestionDraftLines.value.map(item => item.trim()).filter(Boolean).join('\n') : String(fieldValue || edited).trim()
  if (suggestionClaimRisks.value.length && !suggestionClaimsConfirmed.value) return toast.error('请先核对 AI 新增的数字、技术或资质。')
  applyingSuggestion.value = true
  try {
    const updated = await store.applySuggestion(suggestionId, editedValue)
    acceptPersistedResume(updated)
    store.setCurrentResume(updated)
    selectedSuggestion.value = null
    toast.success('已采纳建议')
  } catch (e: any) {
    toast.error(e?.message || '操作失败')
  } finally {
    applyingSuggestion.value = false
  }
}

/** Ask AI for another revision, but keep it as an editable draft until the user confirms application. */
async function refineSuggestionWithAi() {
  const suggestion = selectedSuggestion.value
  if (!suggestion || !suggestionFieldDraft.value) return
  const fieldValue = suggestionFieldDraft.value.value
  const source = Array.isArray(fieldValue) ? fieldValue.join('\n') : String(fieldValue || '').trim()
  if (!source) return toast.error('请先保留需要修改的内容')
  refiningSuggestion.value = true
  try {
    const rewritten = await store.rewriteSection(suggestionFieldDraft.value.label, source, refinementInstruction.value)
    if (Array.isArray(fieldValue)) {
      const lines = rewritten.split('\n').map(line => line.trim()).filter(Boolean)
      suggestionDraftLines.value = lines.length ? lines : suggestionDraftLines.value
      suggestionFieldDraft.value.value = suggestionDraftLines.value
    } else {
      suggestionFieldDraft.value.value = rewritten
    }
    suggestionClaimsConfirmed.value = false
    refinementInstruction.value = ''
    toast.success('AI 已生成新草稿，请检查后确认应用')
  } catch (e: any) {
    toast.error(e?.message || 'AI 再次修改失败')
  } finally {
    refiningSuggestion.value = false
  }
}

async function undoLastSuggestion() {
  if (!canWrite()) return toast.error('请先处理简历冲突')
  try {
    const updated = await store.undoLastSuggestion()
    acceptPersistedResume(updated)
    store.setCurrentResume(updated)
  } catch (e: any) {
    toast.error(e?.message || '撤销失败')
  }
}

/** 忽略 AI 建议 */
async function ignoreSuggestion(suggestionId: string) {
  try {
    await store.ignoreSuggestion(suggestionId)
    toast.success('已忽略建议')
  } catch (e: any) {
    toast.error(e?.message || '操作失败')
  }
}

const entryFields = {
  experience: ['exp', 'company'], education: ['edu', 'school'], projects: ['proj', 'name'],
} as const
type EntryGroup = keyof typeof entryFields
let structureRevision = 0
const deletion = ref<{ group: EntryGroup; index: number; snapshot: ResumeContent }>()
const restorableGroup = computed(() => {
  const last = deletion.value
  return last && last.snapshot === history.value[historyIndex.value] && !pendingEdit.value ? last.group : null
})
function restoreDeletion() {
  if (!restorableGroup.value || !deletion.value) return
  const { group, index } = deletion.value
  undoEdit()
  focusEntry(group, index)
}

// Keep the last keystrokes and each structural change in separate undo steps.
function changeStructure(change: () => void) {
  recordEdit()
  change()
  recordEdit()
  structureRevision++
  assistantTargetKey.value = 'basicInfo.summary'
}
function focusEntry(group: EntryGroup, index: number) {
  const [prefix, field] = entryFields[group]
  nextTick(() => {
    const input = document.getElementById(`${prefix}-${index}-${field}`)
    input?.focus({ preventScroll: true })
    input?.scrollIntoView({ block: 'center' })
  })
}
function moveEntry(group: EntryGroup, index: number, step: -1 | 1) {
  const entries = editContent.value[group]
  const target = index + step
  if (!entries[index] || !entries[target]) return
  changeStructure(() => entries.splice(target, 0, ...entries.splice(index, 1)))
  focusEntry(group, target)
}
function removeEntry(group: EntryGroup, index: number) {
  changeStructure(() => editContent.value[group].splice(index, 1))
  deletion.value = { group, index, snapshot: history.value[historyIndex.value] }
  nextTick(() => document.getElementById('restore-entry')?.focus())
}
function addEntry(group: EntryGroup) {
  const empty = {
    experience: { company: '', position: '', startDate: '', endDate: '', bullets: [''] },
    education: { school: '', major: '', degree: '', startDate: '', endDate: '', gpa: '' },
    projects: { name: '', role: '', description: '', result: '' },
  }
  const entries = editContent.value[group]
  changeStructure(() => entries.push(empty[group]))
  focusEntry(group, entries.length - 1)
}

/** 为指定工作经历添加一条 bullet */
function addBullet(expIdx: number) {
  if (!Array.isArray(editContent.value.experience[expIdx].bullets)) {
    editContent.value.experience[expIdx].bullets = []
  }
  changeStructure(() => editContent.value.experience[expIdx].bullets.push(''))
}

/** 删除指定工作经历的某条 bullet */
function removeBullet(expIdx: number, bulletIdx: number) {
  changeStructure(() => editContent.value.experience[expIdx].bullets.splice(bulletIdx, 1))
}

/** 技能编辑相关状态 */
const newTechnicalSkill = ref('')
const newSoftSkill = ref('')

/** 添加技术技能 */
function addTechnicalSkill() {
  const v = newTechnicalSkill.value.trim()
  if (!v) return
  editContent.value.skills.technical.push(v)
  newTechnicalSkill.value = ''
}

/** 删除技术技能 */
function removeTechnicalSkill(idx: number) {
  editContent.value.skills.technical.splice(idx, 1)
}

/** 添加软技能 */
function addSoftSkill() {
  const v = newSoftSkill.value.trim()
  if (!v) return
  editContent.value.skills.soft.push(v)
  newSoftSkill.value = ''
}

/** 删除软技能 */
function removeSoftSkill(idx: number) {
  editContent.value.skills.soft.splice(idx, 1)
}

function chooseResumeFile() {
  resumeFileInput.value?.click()
}


async function uploadResume(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  uploadingResume.value = true
  try {
    const draft = await api.resumes.prepareImport(file)
    importDraft.value = { file, content: draft.data.content, sourceText: draft.data.sourceText, warning: draft.data.warning }
  } catch (e: any) {
    toast.error(e?.message || '简历导入失败')
  } finally {
    uploadingResume.value = false
    input.value = ''
  }
}

async function confirmImportDraft() {
  if (!importDraft.value) return
  uploadingResume.value = true
  try {
    // Legacy direct import path: store.uploadResume(file). Review confirmation now persists via createResume.
    const resume = await store.createResume({ title: importDraft.value.file.name.replace(/\.(pdf|docx)$/i, ''), content: importDraft.value.content, source: 'upload' })
    selectedResumeId.value = resume.id
    activeTab.value = 'edit'
    importDraft.value = null
    toast.success('简历已确认导入，可继续补充和编辑内容')
  } catch (e: any) {
    toast.error(e?.message || '简历导入失败')
  } finally {
    uploadingResume.value = false
  }
}

async function reparseImportDraft(mode: 'local' | 'ai' | 'ocr') {
  if (!importDraft.value || reparsingResume.value) return
  reparsingResume.value = true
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
    toast.success(mode === 'ocr' ? 'OCR 重新识别完成' : mode === 'ai' ? 'AI 重新识别完成' : '本地规则重新识别完成')
  } catch (e: any) {
    toast.error(e?.message || '重新识别失败')
  } finally {
    reparsingResume.value = false
  }
}

async function saveResume() {
  if (!canWrite()) return toast.error('请先处理简历冲突')
  if (!selectedResumeId.value) return
  try {
    cleanEditorLists()
    const updated = await store.updateResume(selectedResumeId.value, { content: editContent.value }, false)
    acceptPersistedResume(updated)
    store.setCurrentResume(updated)
  } catch (e: any) {
    toast.error(e?.message || '保存失败')
  }
}

const reviewIssues = computed(() => reviewResume(editContent.value))
const reviewing = ref(false)
const reviewHeading = ref<HTMLButtonElement | null>(null)
watch(selectedResumeId, () => { reviewing.value = false })
async function fixIssue(field: string) {
  activeTab.value = 'edit'
  reviewing.value = false
  await nextTick()
  const control = document.getElementById(field)
  control?.focus({ preventScroll: true })
  control?.scrollIntoView({ block: 'center' })
}
async function printSnapshot() {
  if (!snapshot || !resumePreview.value || printing.value) return
  printing.value = true
  try {
    await printPreviewAsPdf(resumePreview.value, snapshot)
  } catch (error) {
    toast.error(error instanceof Error ? error.message : '打印失败')
  } finally {
    printing.value = false
  }
}
async function printReviewCopy() {
  if (printing.value || !selectedResume.value || !privatePreview.value) return
  printing.value = true
  try {
    await nextTick()
    const element = resumePreview.value
    if (!privatePreview.value || !element?.hasAttribute('data-review-copy')) throw new Error('请重新确认点评版预览')
    await printPreviewAsPdf(element, { ...selectedResume.value, title: '简历点评版', content: previewContent.value })
  } catch (e: any) {
    toast.error(e?.message || '点评版导出失败')
  } finally {
    printing.value = false
  }
}
async function requestPrint() {
  if (privatePreview.value) return printReviewCopy()
  if (!reviewIssues.value.length) return printResume()
  activeTab.value = 'preview'
  reviewing.value = true
  await nextTick()
  editorScroll.value?.scrollTo(0, 0)
  reviewHeading.value?.focus({ preventScroll: true })
}
const printing = ref(false)
async function printResume() {
  if (!canWrite()) return toast.error('请先处理简历冲突')
  if (!selectedResumeId.value || printing.value) return
  if (!editContent.value.basicInfo.name?.trim()) return toast.error('请先填写姓名，再导出简历')
  cleanEditorLists()
  printing.value = true
  try {
    const resume = await store.updateResume(selectedResumeId.value, { content: editContent.value }, false)
    acceptPersistedResume(resume)
    store.setCurrentResume(resume)
    activeTab.value = 'preview'
    await nextTick()
    if (!resumePreview.value) throw new Error('预览尚未准备完成')
    await printPreviewAsPdf(resumePreview.value, resume)
    toast.success('已打开系统打印窗口，请选择“另存为 PDF”')
  } catch (e: any) {
    toast.error(e?.message || '导出失败')
  } finally {
    printing.value = false
  }
}

async function changeTemplate(templateId: string) {
  if (!canWrite()) return toast.error('请先处理简历冲突')
  if (!selectedResumeId.value || !selectedResume.value) return
  const id = selectedResumeId.value
  const resume = await store.applyTemplate(id, templateId)
  if (selectedResumeId.value === id) store.setCurrentResume(resume)
}

/** AI 分析建议列表（来自真实 API） */
const suggestions = computed(() => store.analysis?.suggestions || [])

/** 模型信息（来自真实配置） */
const modelInfo = computed(() => {
  const cfg = store.modelConfig
  if (!cfg) return '未配置模型'
  return `${cfg.modelName || cfg.provider} · 温度: ${cfg.temperature ?? 0.7}`
})

const stats = computed(() => [
  { label: '简历数', value: store.resumeCount },
  { label: '投递数', value: store.applicationCount },
  { label: '面试中', value: store.interviewingCount },
  { label: 'Offer', value: store.offerCount },
])
</script>

<template>
  <div class="flex h-full flex-col bg-gray-50">
        <input ref="resumeFileInput" type="file" accept="application/pdf,.pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document,.docx" class="hidden" @change="uploadResume" />
    <div v-if="selectedResume" class="edit-tools" :class="{ expanded: moreTools }">
      <div class="flex items-center gap-3">
        <select aria-label="当前简历" v-model="selectedResumeId" class="rounded-md border border-gray-200 px-3 py-1 text-xs font-medium text-gray-700 focus:border-personal-500 focus:outline-none">
          <option v-for="r in store.resumes" :key="r.id" :value="r.id">{{ r.title }}</option>
        </select>
        <select
          v-if="selectedResume"
          :value="selectedResume.templateId"
          aria-label="选择简历风格"
          class="max-w-44 rounded-md border border-gray-200 bg-white px-3 py-1 text-xs font-medium text-gray-700 focus:border-personal-500 focus:outline-none"
          @change="changeTemplate(($event.target as HTMLSelectElement).value)"
        >
          <option v-for="template in store.templates" :key="template.id" :value="template.id">{{ template.name }}</option>
        </select>
        <button class="flex items-center gap-1 rounded-md bg-personal-700 px-3 py-1 text-xs font-medium text-white hover:bg-personal-800" @click="router.push('/quick-create')">
          <Plus class="h-3 w-3" /> 快速创建
        </button>
        <button class="flex items-center gap-1 rounded-md border border-personal-200 px-3 py-1 text-xs font-medium text-personal-700 hover:bg-personal-50 disabled:opacity-50" :disabled="uploadingResume" @click="chooseResumeFile">
          <Loader2 v-if="uploadingResume" class="h-3 w-3 animate-spin" />
          <Upload v-else class="h-3 w-3" /> {{ uploadingResume ? '导入中...' : '导入文件' }}
        </button>
        <button class="more-tools" :aria-expanded="moreTools" @click="moreTools = !moreTools">{{ moreTools ? '收起' : '更多' }}</button>
        <!-- Legacy PDF-only contract: accept="application/pdf,.pdf". DOCX is now supported too. -->

        <div class="flex rounded-md border border-gray-200">
          <button class="flex items-center gap-1 px-3 py-1 text-xs font-medium transition" :class="activeTab === 'edit' ? 'bg-personal-700 text-white' : 'text-gray-500 hover:bg-gray-50'" @click="activeTab = 'edit'">
            <Code2 class="h-3 w-3" /> 编辑
          </button>
          <button class="flex items-center gap-1 px-3 py-1 text-xs font-medium transition" :class="activeTab === 'preview' ? 'bg-personal-700 text-white' : 'text-gray-500 hover:bg-gray-50'" @click="activeTab = 'preview'">
            <Eye class="h-3 w-3" /> 预览
          </button>
        </div>
      </div>
      <div class="flex items-center gap-2">
        <span role="status" class="text-xs" :class="!hasUnsavedChanges ? 'text-gray-500' : draftState === 'error' ? 'text-red-700' : 'text-amber-700'">{{ draftStatus }}</span>
        <button class="rounded-md border border-gray-200 p-1.5 text-gray-500 hover:bg-gray-50 disabled:opacity-30" :disabled="!canUndoEdit" aria-label="撤销编辑" @click="undoEdit"><Undo2 class="h-3.5 w-3.5" /></button>
        <button class="rounded-md border border-gray-200 p-1.5 text-gray-500 hover:bg-gray-50 disabled:opacity-30" :disabled="!canRedoEdit" aria-label="重做编辑" @click="redoEdit"><Redo2 class="h-3.5 w-3.5" /></button>
        <button class="flex items-center gap-1 rounded-md border border-gray-200 px-3 py-1 text-xs text-gray-600 hover:bg-gray-50 disabled:opacity-50" :disabled="store.loading.submitting || !selectedResumeId" title="保存 (Ctrl / ⌘ + S)" aria-keyshortcuts="Control+s Meta+s" @click="saveResume">
          <Loader2 v-if="store.loading.submitting" class="h-3 w-3 animate-spin" />
          <Save v-else class="h-3 w-3" /> 保存
        </button>
        <button class="flex items-center gap-1 rounded-md border border-gray-200 px-3 py-1 text-xs text-gray-600 hover:bg-gray-50 disabled:opacity-50" :disabled="!selectedResumeId || printing" :title="privatePreview ? '不保存修改，直接打印点评版' : '检查简历，确认后保存并打开系统打印窗口'" @click="requestPrint">
          <Download class="h-3 w-3" /> {{ privatePreview ? '导出点评版 PDF' : '打印 / 导出 PDF' }}
        </button>
        <button class="flex items-center gap-1 rounded-md bg-personal-700 px-3 py-1 text-xs font-medium text-white hover:bg-personal-800 disabled:opacity-50" :disabled="!selectedResumeId || aiLoading" @click="aiPanelOpen = !aiPanelOpen">
          <Loader2 v-if="aiLoading" class="h-3 w-3 animate-spin" />
          <Sparkles v-else class="h-3 w-3" /> AI 助手
        </button>
      </div>
    </div>

    <div v-if="submitted" class="submission-tools flex flex-wrap items-center gap-3 border-b bg-white px-4 py-3 text-sm">
      <router-link to="/tracking" class="text-personal-700">← 投递管理</router-link>
      <div v-if="snapshot && application" class="min-w-0 flex-1">
        <h1 class="truncate font-semibold">{{ application.company }} · {{ application.position }}</h1>
        <p class="truncate text-xs text-gray-500">只读 · {{ application.appliedDate }} · {{ snapshot.title }}</p>
      </div>
      <button v-if="snapshot" class="btn-personal" :disabled="printing" @click="printSnapshot">打印快照</button>
      <p v-else>未找到投递快照，请返回投递管理核对记录。</p>
    </div>
    <div v-if="sampling" class="sample-tools">
      <button :disabled="creating" @click="router.push('/')">← 返回</button>
      <span>虚构示例 · 复制后请替换为真实经历</span>
      <div class="template-picker">
        <button aria-label="上一个模板" @click="cycleTemplate(-1)">‹</button>
        <select v-model="sampleStyle" aria-label="示例模板">
        <option v-for="item in store.templates" :key="item.id" :value="item.id">{{ item.name }}</option>
        </select>
        <button aria-label="下一个模板" @click="cycleTemplate(1)">›</button>
      </div>
      <button class="sample-copy" :disabled="creating" @click="copySample">复制并编辑</button>
    </div>
    <div v-if="conflict" role="alert" class="flex flex-wrap items-center gap-3 border-b border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-950">
      <div class="min-w-0 flex-1 basis-52">
        <strong>{{ conflict }}</strong>
        <p class="text-xs">已暂停保存。本页修改仅保留在当前窗口，关闭前请另存。</p>
      </div>
      <button v-if="conflict !== '原简历已被删除'" class="underline underline-offset-4" @click="loadLatest">载入最新内容</button>
      <button class="btn-personal" :disabled="creating" @click="keepLocalCopy">另存为副本</button>
    </div>
    <!-- 主体区域 -->
    <div class="flex flex-1 overflow-hidden">
      <!-- 编辑/预览区 -->
      <div class="flex-1 overflow-auto scrollbar-thin" ref="editorScroll">
        <!-- 加载状态 -->
        <div v-if="store.loading.resumes" class="flex h-full items-center justify-center">
          <Loader2 class="h-6 w-6 animate-spin text-personal-500" />
        </div>
        <div v-else-if="!selectedResume && !readOnly" class="onboard">
          <div class="start-banner">
            <div class="start-copy">
              <span class="start-eyebrow">简历工作台</span>
              <h1>从一份简历开始</h1>
              <p>分步填写个人经历，或导入已有简历。<br>在本地编辑、预览并导出 PDF，无需配置 AI。</p>
              <div class="start-actions">
                <button class="primary-start" @click="router.push('/quick-create')">快速创建简历 <ArrowRight :size="18"/></button>
                <button class="sample-start" :disabled="creating || uploadingResume" @click="router.push('/demo')">查看示例</button>
              </div>
            </div>
            <div class="sheet-art" aria-hidden="true">
              <div class="back-sheet"></div><div class="paper"><i></i><b></b><em></em><strong></strong><em></em><em></em><em></em><strong></strong><em></em><em></em><em></em></div>
              <div class="stamp"><Check :size="30" :stroke-width="3"/></div>
            </div>
          </div>
          <h2>其他开始方式</h2>
          <div class="start-rows">
            <button :disabled="uploadingResume" @click="chooseResumeFile"><Upload/><span><b>{{ uploadingResume ? '正在解析…' : '导入已有简历' }}</b><small>PDF 或 DOCX，最多 10 MB，确认后保存</small></span><ArrowRight/></button>
            <button :disabled="creating" @click="startBlank"><FilePlus2/><span><b>新建空白简历</b><small>直接打开编辑器，自由填写各个模块</small></span><ArrowRight/></button>
            <button @click="router.push('/data')"><FileText/><span><b>从备份恢复</b><small>导入此前导出的 ResumePro 数据文件</small></span><ArrowRight/></button>
          </div>
        </div>
        <!-- 编辑模式 -->
        <div v-else-if="activeTab === 'edit'" class="editor mx-auto max-w-3xl p-6">
          <nav class="section-links" aria-label="简历编辑分区">
            <button v-for="(label, index) in editorSections" :key="label" :aria-controls="`editor-section-${index}`" @click="jumpToSection(index)">{{ label }}</button>
          </nav>
          <div v-if="recoveredDraft && !conflict" class="mb-4 flex items-start justify-between gap-3 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-xs text-amber-900"><div><p class="font-semibold">已恢复上次未保存草稿</p><p class="mt-1 text-amber-700">草稿仍只保存在当前浏览器，点击保存后会写入正式简历。</p></div><button class="shrink-0 underline hover:text-amber-950" @click="discardRecoveredDraft">放弃草稿</button></div>
          <details class="mb-5 rounded-lg border border-gray-200 bg-white p-4"><summary class="cursor-pointer text-sm font-medium">调整简历区块顺序</summary>
            <div class="flex items-center justify-between gap-3"><div><h3 class="text-sm font-semibold text-gray-800">简历区块顺序</h3><p class="mt-1 text-xs text-gray-500">调整后会同步预览和 PDF 导出；点击保存后长期保留。</p></div><button class="inline-flex shrink-0 items-center gap-1 rounded-md border border-personal-200 bg-white px-2 py-1.5 text-xs text-personal-700 hover:bg-personal-50" @click="restoreDefaultSectionOrder"><RotateCcw class="h-3.5 w-3.5" /> 恢复默认</button></div>
            <ol class="mt-3 space-y-1.5" aria-label="简历区块顺序">
              <li v-for="(section, index) in orderedPreviewSections" :key="section" class="flex items-center justify-between rounded-md border border-gray-200 bg-white px-3 py-2 text-sm text-gray-700"><span><span class="mr-2 text-xs text-gray-400">{{ index + 1 }}</span>{{ sectionLabels[section] }}</span><span class="flex gap-1"><button class="rounded p-1 text-gray-500 hover:bg-gray-100 disabled:opacity-30" :disabled="index === 0" :aria-label="`上移${sectionLabels[section]}`" @click="movePreviewSection(section, -1)"><ArrowUp class="h-3.5 w-3.5" /></button><button class="rounded p-1 text-gray-500 hover:bg-gray-100 disabled:opacity-30" :disabled="index === orderedPreviewSections.length - 1" :aria-label="`下移${sectionLabels[section]}`" @click="movePreviewSection(section, 1)"><ArrowDown class="h-3.5 w-3.5" /></button></span></li>
            </ol>
          </details>
          <!-- 基本信息 -->
          <div class="mb-6">
            <div class="mb-2 flex items-center gap-2">
              <FileText class="h-4 w-4 text-personal-600" />
              <h3 id="editor-section-0" tabindex="-1" class="text-sm font-bold text-gray-800">基本信息</h3>
            </div>
            <div class="basic-fields grid grid-cols-2 gap-4">
              <div>
                <label for="basic-name" class="text-xs text-gray-600">姓名</label>
                <input id="basic-name" placeholder="你的姓名" v-model="editContent.basicInfo.name" class="w-full border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none" />
              </div>
              <div>
                <label for="basic-phone" class="text-xs text-gray-600">联系电话</label>
                <input id="basic-phone" placeholder="手机号码" v-model="editContent.basicInfo.phone" class="w-full border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none" />
              </div>
              <div>
                <label for="basic-email" class="text-xs text-gray-600">邮箱</label>
                <input id="basic-email" placeholder="name@example.com" v-model="editContent.basicInfo.email" class="w-full border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none" />
              </div>
              <div>
                <label for="basic-location" class="text-xs text-gray-600">所在城市</label>
                <input id="basic-location" placeholder="如：上海" v-model="editContent.basicInfo.location" class="w-full border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none" />
              </div>
              <div class="col-span-2">
                <label for="basic-links" class="text-xs text-gray-600">个人网站或作品集 · 每行一个链接</label>
                <textarea id="basic-links" rows="1" class="w-full" placeholder="https://github.com/…"
                  :value="editContent.basicInfo.links.join('\n')"
                  @input="editContent.basicInfo.links = ($event.target as HTMLTextAreaElement).value.split('\n')"
                  @blur="cleanList(editContent.basicInfo, 'links')" />
              </div>
              <div class="col-span-2">
                <div class="flex items-center justify-between">
                  <label for="basic-summary" class="text-xs text-gray-600">个人简介</label>
                  <button class="inline-flex items-center gap-1 text-[10px] font-medium text-personal-700 hover:underline disabled:opacity-50" :disabled="fieldOptimizing || !editContent.basicInfo.summary.trim()" @click="openFieldOptimization(findEditableAiTarget('basicInfo.summary')!)"><Wand2 class="h-3 w-3" /> 单独 AI 优化</button>
                </div>
                <textarea id="basic-summary" placeholder="简要介绍你的专业方向、核心技能和代表成果" v-model="editContent.basicInfo.summary" rows="2" class="w-full border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none"></textarea>
              </div>
            </div>
          </div>

          <!-- 工作经历 -->
          <div class="mb-6">
            <div class="mb-2 flex items-center justify-between">
              <div class="flex items-center gap-2">
                <FileText class="h-4 w-4 text-personal-600" />
                <h3 id="editor-section-1" tabindex="-1" class="text-sm font-bold text-gray-800">工作经历</h3>
              </div>
              <button v-if="restorableGroup === 'experience'" id="restore-entry" class="ml-auto mr-3 flex items-center gap-1 rounded-md bg-personal-50 px-3 py-2 text-xs text-personal-700" @click="restoreDeletion">
                <Undo2 :size="15" /> 撤销删除
              </button>
              <button class="flex items-center gap-1 text-xs text-personal-600 hover:underline" id="add-experience" aria-label="添加工作经历" @click="addEntry('experience')">
                <Plus class="h-3 w-3" /> 添加
              </button>
            </div>
            <div v-for="(exp, idx) in editContent.experience" :key="idx" class="mb-3 rounded-lg border border-gray-200 bg-white p-4">
              <EntryActions label="工作经历" :index="Number(idx)" :count="editContent.experience.length"
                @move="moveEntry('experience', Number(idx), $event)" @remove="removeEntry('experience', Number(idx))" />
              <div class="mb-2 grid grid-cols-2 gap-3">
                <input :id="`exp-${idx}-company`" v-model="exp.company" placeholder="公司名称" class="border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none" />
                <input :id="`exp-${idx}-position`" v-model="exp.position" placeholder="职位" class="border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none" />
              </div>
              <div class="grid grid-cols-2 gap-3">
                <input :id="`exp-${idx}-startDate`" v-model="exp.startDate" type="month" aria-label="工作开始月份" class="border-b border-gray-100 py-1 text-xs focus:border-personal-500 focus:outline-none" />
                <div class="flex items-center gap-1"><input :id="`exp-${idx}-endDate`" v-model="exp.endDate" :type="exp.endDate === '至今' ? 'text' : 'month'" aria-label="工作结束月份" placeholder="至今" class="min-w-0 flex-1 border-b border-gray-100 py-1 text-xs focus:border-personal-500 focus:outline-none" /><button class="text-[10px] text-personal-700 hover:underline" @click="exp.endDate = exp.endDate === '至今' ? '' : '至今'">{{ exp.endDate === '至今' ? '选择月份' : '至今' }}</button></div>
              </div>
              <div class="mt-3">
                <div class="mb-1 flex items-center justify-between">
                  <label class="text-[10px] text-gray-400">工作内容（多条）</label>
                  <button class="flex items-center gap-1 text-[10px] text-personal-600 hover:underline" @click="addBullet(Number(idx))">
                    <Plus class="h-2.5 w-2.5" /> 添加一条
                  </button>
                </div>
                <div v-for="(b, bi) in exp.bullets" :key="bi" class="mb-1.5 flex items-start gap-2">
                  <textarea :id="`exp-${idx}-bullet-${bi}`" v-model="exp.bullets[bi]" rows="1" placeholder="描述一条工作内容/成果" class="flex-1 border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none"></textarea>
                  <button class="mt-1 text-personal-500 hover:text-personal-800 disabled:opacity-30" :disabled="fieldOptimizing || !String(exp.bullets[bi] || '').trim()" aria-label="单独优化该条工作经历" @click="openFieldOptimization(findEditableAiTarget(`experience.${idx}.bullets.${bi}`)!)"><Wand2 class="h-3 w-3" /></button>
                  <button class="mt-1 text-gray-300 hover:text-red-500" @click="removeBullet(Number(idx), Number(bi))">
                    <X class="h-3 w-3" />
                  </button>
                </div>
                <div v-if="!exp.bullets || exp.bullets.length === 0" class="text-[10px] text-gray-300">暂无工作内容，点击"添加一条"</div>
              </div>
            </div>
            <div v-if="editContent.experience.length === 0" class="rounded-lg border border-dashed border-gray-200 p-4 text-center text-xs text-gray-400">
              暂无工作经历，点击"添加"按钮新增
            </div>
          </div>

          <!-- 教育背景 -->
          <div class="mb-6">
            <div class="mb-2 flex items-center justify-between">
              <div class="flex items-center gap-2">
                <FileText class="h-4 w-4 text-personal-600" />
                <h3 id="editor-section-2" tabindex="-1" class="text-sm font-bold text-gray-800">教育背景</h3>
              </div>
              <button v-if="restorableGroup === 'education'" id="restore-entry" class="ml-auto mr-3 flex items-center gap-1 rounded-md bg-personal-50 px-3 py-2 text-xs text-personal-700" @click="restoreDeletion">
                <Undo2 :size="15" /> 撤销删除
              </button>
              <button class="flex items-center gap-1 text-xs text-personal-600 hover:underline" id="add-education" aria-label="添加教育背景" @click="addEntry('education')">
                <Plus class="h-3 w-3" /> 添加
              </button>
            </div>
            <div v-for="(edu, idx) in editContent.education" :key="idx" class="mb-3 rounded-lg border border-gray-200 bg-white p-4">
              <EntryActions label="教育背景" :index="Number(idx)" :count="editContent.education.length"
                @move="moveEntry('education', Number(idx), $event)" @remove="removeEntry('education', Number(idx))" />
              <div class="mb-2 grid grid-cols-2 gap-3">
                <input :id="`edu-${idx}-school`" v-model="edu.school" placeholder="学校名称" class="border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none" />
                <input v-model="edu.major" placeholder="专业" class="border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none" />
              </div>
              <div class="grid grid-cols-3 gap-3">
                <input v-model="edu.degree" placeholder="学位 如 本科" class="border-b border-gray-100 py-1 text-xs focus:border-personal-500 focus:outline-none" />
                <input :id="`edu-${idx}-startDate`" v-model="edu.startDate" type="month" aria-label="教育开始月份" class="border-b border-gray-100 py-1 text-xs focus:border-personal-500 focus:outline-none" />
                <input :id="`edu-${idx}-endDate`" v-model="edu.endDate" type="month" aria-label="教育结束月份" class="border-b border-gray-100 py-1 text-xs focus:border-personal-500 focus:outline-none" />
              </div>
              <div class="mt-2">
                <input v-model="edu.gpa" placeholder="GPA（选填）如 3.8/4.0" class="w-full border-b border-gray-100 py-1 text-xs focus:border-personal-500 focus:outline-none" />
              </div>
            </div>
            <div v-if="editContent.education.length === 0" class="rounded-lg border border-dashed border-gray-200 p-4 text-center text-xs text-gray-400">
              暂无教育背景，点击"添加"按钮新增
            </div>
          </div>

          <!-- 项目经历 -->
          <div class="mb-6">
            <div class="mb-2 flex items-center justify-between">
              <div class="flex items-center gap-2">
                <FileText class="h-4 w-4 text-personal-600" />
                <h3 id="editor-section-3" tabindex="-1" class="text-sm font-bold text-gray-800">项目经历</h3>
              </div>
              <button v-if="restorableGroup === 'projects'" id="restore-entry" class="ml-auto mr-3 flex items-center gap-1 rounded-md bg-personal-50 px-3 py-2 text-xs text-personal-700" @click="restoreDeletion">
                <Undo2 :size="15" /> 撤销删除
              </button>
              <button class="flex items-center gap-1 text-xs text-personal-600 hover:underline" id="add-projects" aria-label="添加项目经历" @click="addEntry('projects')">
                <Plus class="h-3 w-3" /> 添加
              </button>
            </div>
            <div v-for="(proj, idx) in editContent.projects" :key="idx" class="mb-3 rounded-lg border border-gray-200 bg-white p-4">
              <EntryActions label="项目经历" :index="Number(idx)" :count="editContent.projects.length"
                @move="moveEntry('projects', Number(idx), $event)" @remove="removeEntry('projects', Number(idx))" />
              <div class="mb-2 grid grid-cols-2 gap-3">
                <input :id="`proj-${idx}-name`" v-model="proj.name" placeholder="项目名称" class="border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none" />
                <input v-model="proj.role" placeholder="担任角色 如 前端负责人" class="border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none" />
              </div>
              <div class="mt-2">
                <div class="flex items-center justify-between"><label class="text-[10px] text-gray-400">项目描述</label><button class="inline-flex items-center gap-1 text-[10px] font-medium text-personal-700 hover:underline disabled:opacity-30" :disabled="fieldOptimizing || !String(proj.description || '').trim()" @click="openFieldOptimization(findEditableAiTarget(`projects.${idx}.description`)!)"><Wand2 class="h-3 w-3" /> 单独 AI 优化</button></div>
                <textarea :id="`proj-${idx}-description`" v-model="proj.description" rows="2" placeholder="项目内容、技术栈、职责等" class="w-full border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none"></textarea>
              </div>
              <div class="mt-2">
                <div class="flex items-center justify-between"><label class="text-[10px] text-gray-400">项目成果</label><button class="inline-flex items-center gap-1 text-[10px] font-medium text-personal-700 hover:underline disabled:opacity-30" :disabled="fieldOptimizing || !String(proj.result || '').trim()" @click="openFieldOptimization(findEditableAiTarget(`projects.${idx}.result`)!)"><Wand2 class="h-3 w-3" /> 单独 AI 优化</button></div>
                <textarea :id="`proj-${idx}-result`" v-model="proj.result" rows="1" placeholder="量化成果 如 性能提升 40%" class="w-full border-b border-gray-100 py-1 text-sm focus:border-personal-500 focus:outline-none"></textarea>
              </div>
              <label class="mt-3 block text-xs text-gray-600">项目链接（选填）
                <input :id="`proj-${idx}-link`" v-model.trim="proj.link" type="url" class="mt-1 w-full" placeholder="https://example.com/project" />
              </label>
            </div>
            <div v-if="editContent.projects.length === 0" class="rounded-lg border border-dashed border-gray-200 p-4 text-center text-xs text-gray-400">
              暂无项目经历，点击"添加"按钮新增
            </div>
          </div>

          <!-- 技能 -->
          <div class="mb-6">
            <div class="mb-2 flex items-center gap-2">
              <FileText class="h-4 w-4 text-personal-600" />
              <h3 id="editor-section-4" tabindex="-1" class="text-sm font-bold text-gray-800">技能与证书</h3>
            </div>
            <div>
              <label class="text-xs font-medium text-gray-700" for="skill-technical">专业技能</label>
              <div class="mt-1 flex flex-wrap gap-1.5">
                <span v-for="(s, i) in editContent.skills.technical" :key="i" class="flex items-center gap-1 rounded bg-personal-50 px-2 py-0.5 text-xs text-personal-700">
                  {{ s }}
                  <button class="text-personal-400 hover:text-red-500" :aria-label="`移除${s}`" @click="removeTechnicalSkill(Number(i))">
                    <X class="h-2.5 w-2.5" />
                  </button>
                </span>
              </div>
              <div class="mt-2 flex gap-1.5">
                <input id="skill-technical" v-model="newTechnicalSkill" placeholder="输入技术技能后回车添加" class="flex-1 border-b border-gray-100 py-1 text-xs focus:border-personal-500 focus:outline-none" @keydown.enter.prevent="addTechnicalSkill" />
                <button class="flex items-center gap-1 rounded bg-personal-50 px-2 py-1 text-[10px] text-personal-700 hover:bg-personal-100" @click="addTechnicalSkill">
                  <Plus class="h-2.5 w-2.5" /> 添加
                </button>
              </div>
              <label class="mt-3 block text-xs font-medium text-gray-700" for="skill-soft">个人优势</label>
              <div class="mt-1 flex flex-wrap gap-1.5">
                <span v-for="(s, i) in editContent.skills.soft" :key="i" class="flex items-center gap-1 rounded bg-purple-50 px-2 py-0.5 text-xs text-purple-700">
                  {{ s }}
                  <button class="text-purple-400 hover:text-red-500" :aria-label="`移除${s}`" @click="removeSoftSkill(Number(i))">
                    <X class="h-2.5 w-2.5" />
                  </button>
                </span>
              </div>
              <div class="mt-2 flex gap-1.5">
                <input id="skill-soft" v-model="newSoftSkill" placeholder="输入软技能后回车添加" class="flex-1 border-b border-gray-100 py-1 text-xs focus:border-personal-500 focus:outline-none" @keydown.enter.prevent="addSoftSkill" />
                <button class="flex items-center gap-1 rounded bg-purple-50 px-2 py-1 text-[10px] text-purple-700 hover:bg-purple-100" @click="addSoftSkill">
                  <Plus class="h-2.5 w-2.5" /> 添加
                </button>
              </div>
            </div>
            <div class="mt-5 grid grid-cols-2 gap-4">
              <label v-for="field in extraFields" :key="field.key" class="text-xs font-medium text-gray-700">
                {{ field.label }} <span class="font-normal text-gray-500">每行一项</span>
                <textarea class="mt-2 w-full rounded-md border border-gray-200 p-2 font-normal" rows="3"
                  :placeholder="field.example" :value="editContent[field.key].join('\n')"
                  @input="editContent[field.key] = ($event.target as HTMLTextAreaElement).value.split('\n')"
                  @blur="cleanList(editContent, field.key)" />
              </label>
            </div>
          </div>
        </div>

        <!-- 预览模式：根据模板配置渲染（主题色、字体、布局、头部样式等） -->
        <div v-if="selectedResume || sampling || snapshot" v-show="activeTab === 'preview'">
          <section v-if="snapshot" class="preflight mx-auto max-w-3xl py-3 text-sm" aria-label="投递版本差异">
            <p v-if="!currentTemplate" class="text-amber-800">原模板不可用，当前使用默认排版。</p>
            <p v-if="!sourceResume" class="text-gray-600">原简历已不在简历库，以下为投递时的内容。</p>
            <details v-else-if="differences.length">
              <summary class="cursor-pointer font-semibold text-personal-700">与当前已保存版本有 {{ differences.length }} 处差异</summary>
              <p class="my-2 text-xs text-gray-500">按字段和条目顺序对比，不含未保存草稿。</p>
              <div v-for="diff in differences" :key="diff.label" class="border-t py-3">
                <strong>{{ diff.label }}</strong>
                <div class="mt-2 grid gap-3 whitespace-pre-wrap break-words sm:grid-cols-2">
                  <p class="min-w-0"><span class="block text-xs text-personal-700">投递时</span>{{ diff.target || '未填写' }}</p>
                  <p class="min-w-0"><span class="block text-xs text-gray-500">当前已保存</span>{{ diff.current || '未填写' }}</p>
                </div>
              </div>
            </details>
            <p v-else>正文和模板与当前已保存版本一致。</p>
          </section>
          <section v-if="!readOnly" class="preflight mx-auto max-w-3xl" aria-label="投递前检查">
            <label class="review-privacy">
              <input v-model="privatePreview" type="checkbox" :disabled="printing" />
              隐私点评版
              <span>{{ privatePreview ? '仅导出副本，不保存修改' : '隐藏身份信息后分享' }}</span>
            </label>
            <div v-if="privatePreview" class="pb-3 text-xs leading-5 text-gray-600">
              <p>已隐藏联系栏，并替换姓名、公司、学校和项目名。请核对正文中的其他身份线索。</p>
              <label for="hidden-terms" class="mt-2 block font-semibold text-gray-800">额外隐藏的文字 <span class="font-normal">· 每行一项，忽略英文大小写</span></label>
              <textarea id="hidden-terms" v-model="hiddenTerms" :disabled="printing" autocomplete="off" spellcheck="false" rows="2"
                aria-describedby="hidden-status" placeholder="例如客户名称、内部代号或别名"
                class="mt-1 block w-full rounded-md border border-gray-300 px-3 py-2 text-sm focus:outline-personal-700" />
              <div class="mt-1 flex items-center justify-between gap-3">
                <span id="hidden-status" role="status">
                  <template v-if="reviewResult.count">已匹配 {{ reviewResult.count - reviewResult.missing.length }} / {{ reviewResult.count }} 项 · </template>
                  仅本次使用，切换简历或离开工作台后清空
                </span>
                <button v-if="hiddenTerms" class="shrink-0 p-2 text-personal-700" @click="hiddenTerms = ''">清空</button>
              </div>
              <p v-if="reviewResult.missing.length" class="break-all text-amber-800">未找到，请检查拼写：{{ reviewResult.missing.join('、') }}</p>
            </div>
            <template v-else>
            <button ref="reviewHeading" class="review-title" :aria-expanded="reviewing" aria-controls="review-list" @click="reviewing = !reviewing">
              <AlertTriangle v-if="reviewIssues.length" :size="16" class="text-amber-700" />
              <Check v-else :size="16" class="text-personal-700" />
              投递前检查 · {{ reviewIssues.length ? `${reviewIssues.length} 项待核对` : '未发现常见问题' }}
              <span>{{ reviewing ? '收起' : '展开' }}</span>
            </button>
            <div v-show="reviewing" id="review-list">
              <button v-if="reviewIssues.length && editContent.basicInfo.name?.trim()" class="review-continue" :disabled="printing" @click="printResume">仍然导出 PDF</button>
              <p class="text-xs text-gray-500">仅在本机检查常见填写问题。请自行核实经历和成果。</p>
              <button v-for="issue in reviewIssues" :key="issue.field" class="review-row" @click="fixIssue(issue.field)">
                <strong>{{ issue.label }}</strong><span>{{ issue.message }}</span><ArrowRight :size="15" />
              </button>
            </div>
            </template>
          </section>
        <div ref="resumePreview" :data-review-copy="privatePreview || undefined" class="mx-auto max-w-3xl bg-white p-10 shadow-sm tpl-resume" :class="layoutClass" :style="previewStyle">
          <!-- 头部：姓名 + 联系方式 + 个人简介 -->
          <header class="tpl-identity-card" :class="headerClass">
            <div class="tpl-name-panel">
              <p class="tpl-name-label">个人简历</p>
              <h1 class="tpl-name">{{ previewContent.basicInfo.name || '未填写姓名' }}</h1>
            </div>
            <dl v-if="!privatePreview" class="tpl-contact-grid" aria-label="个人联系信息">
              <div v-if="previewContent.basicInfo.phone"><dt>电话</dt><dd>{{ previewContent.basicInfo.phone }}</dd></div>
              <div v-if="previewContent.basicInfo.email"><dt>邮箱</dt><dd>{{ previewContent.basicInfo.email }}</dd></div>
              <div v-if="previewContent.basicInfo.location"><dt>所在地</dt><dd>{{ previewContent.basicInfo.location }}</dd></div>
              <div v-for="link in previewContent.basicInfo.links" :key="link"><dt>链接</dt><dd><a v-if="resumeWebLink(link)" :href="resumeWebLink(link)" target="_blank" rel="noopener noreferrer">{{ link }}</a><template v-else>{{ link }}</template></dd></div>
              <div v-if="!previewContent.basicInfo.phone && !previewContent.basicInfo.email && !previewContent.basicInfo.location && !previewContent.basicInfo.links?.length" class="tpl-contact-empty">请在编辑区补充电话、邮箱和所在地</div>
            </dl>
            <div v-if="!privatePreview && templateConfig.showPhoto" class="tpl-photo-slot" aria-label="证件照预留位置"><span>证件照</span></div>
          </header>
          <p v-if="previewContent.basicInfo.summary" class="tpl-summary">{{ previewContent.basicInfo.summary }}</p>

          <!-- 正文统一使用单栏，确保打印和 ATS 阅读顺序稳定。 -->
          <div class="tpl-body">
            <div class="tpl-main">
              <template v-for="section in orderedPreviewSections" :key="section">
              <!-- 教育背景 -->
              <div v-if="section === 'education' && previewContent.education.length > 0" class="mt-6 tpl-section">
                <h2 class="mb-3 tpl-section-title text-lg font-bold text-gray-800">教育背景</h2>
                <div v-for="(edu, idx) in previewContent.education" :key="idx" class="tpl-entry mb-3">
                  <div class="flex items-center justify-between">
                    <h3 class="font-semibold text-gray-800">{{ edu.school }} · {{ edu.major }}</h3>
                    <span class="text-xs text-gray-400">{{ edu.startDate }} - {{ edu.endDate }}</span>
                  </div>
                  <p class="mt-0.5 text-sm text-gray-500">
                    {{ edu.degree }}<template v-if="edu.gpa"> · GPA: {{ edu.gpa }}</template>
                  </p>
                  <p v-if="edu.courses?.length" class="mt-1 text-xs text-gray-500">核心课程：{{ edu.courses.join('、') }}</p>
                  <p v-if="edu.honors" class="mt-1 text-xs text-gray-500">荣誉：{{ edu.honors }}</p>
                </div>
              </div>

              <!-- 工作经历 -->
              <div v-if="section === 'experience' && previewContent.experience.length > 0" class="mt-6 tpl-section">
                <h2 class="mb-3 tpl-section-title text-lg font-bold text-gray-800">工作经历</h2>
                <div v-for="(exp, idx) in previewContent.experience" :key="idx" class="tpl-entry mb-4">
                  <div class="flex items-center justify-between">
                    <h3 class="font-semibold text-gray-800">{{ exp.company }} · {{ exp.position }}</h3>
                    <span class="text-xs text-gray-400">{{ exp.startDate }} - {{ exp.endDate }}</span>
                  </div>
                  <ul class="mt-1 ml-4 list-disc text-sm text-gray-600">
                    <li v-for="(b, i) in exp.bullets" :key="i">{{ b }}</li>
                  </ul>
                </div>
              </div>

              <!-- 项目经历 -->
              <div v-if="section === 'projects' && previewContent.projects.length > 0" class="mt-6 tpl-section">
                <h2 class="mb-3 tpl-section-title text-lg font-bold text-gray-800">项目经历</h2>
                <div v-for="(proj, idx) in previewContent.projects" :key="idx" class="tpl-entry mb-4">
                  <div class="flex items-center justify-between">
                    <h3 class="font-semibold text-gray-800">{{ proj.name }}<template v-if="proj.role"> · {{ proj.role }}</template></h3>
                  </div>
                  <ul v-if="proj.description" class="mt-2 space-y-1 text-sm leading-6 text-gray-600">
                    <li v-for="(point, pointIndex) in splitResumePoints(proj.description)" :key="pointIndex" class="flex gap-2"><span class="mt-2 h-1 w-1 shrink-0 rounded-full bg-personal-500" /> <span>{{ point }}</span></li>
                  </ul>
                  <p v-if="proj.techStack?.length" class="mt-1 text-xs text-gray-500">技术：{{ proj.techStack.join('、') }}</p>
                  <p v-if="proj.link" class="mt-1 break-all text-xs text-gray-500"><a v-if="resumeWebLink(proj.link)" :href="resumeWebLink(proj.link)" target="_blank" rel="noopener noreferrer">{{ proj.link }}</a><template v-else>{{ proj.link }}</template></p>
                  <ul v-if="proj.result" class="mt-1 space-y-1 text-sm tpl-text-primary"><li v-for="(point, pointIndex) in splitResumePoints(proj.result)" :key="pointIndex" class="flex gap-2"><span class="mt-2 h-1 w-1 shrink-0 rounded-full bg-personal-500" /> <span>{{ point }}</span></li></ul>
                </div>
              </div>
              <div v-if="section === 'skills' && (previewContent.skills.technical.length > 0 || previewContent.skills.soft.length > 0 || previewContent.certifications?.length || previewContent.languages?.length)" class="mt-6 tpl-section">
                <h2 class="mb-3 tpl-section-title text-lg font-bold text-gray-800">技能</h2>
                <div class="tpl-skill-groups">
                  <p v-if="previewContent.skills.technical.length" class="tpl-skill-label">专业技能</p>
                  <dl v-if="groupedTechnicalSkills.length" class="tpl-skill-list"><div v-for="group in groupedTechnicalSkills" :key="group.label" class="tpl-skill-row"><dt>{{ group.label }}</dt><dd>{{ group.skills.join('、') }}</dd></div></dl>
                  <p v-if="previewContent.skills.soft.length" class="tpl-skill-label mt-3">个人优势</p>
                  <p class="tpl-skill-text text-sm leading-6">{{ previewContent.skills.soft.join(' ｜ ') }}</p>
                  <div v-if="previewContent.certifications?.length || previewContent.languages?.length" class="mt-4 space-y-2 text-sm text-gray-600">
                    <p v-if="previewContent.certifications?.length"><span class="font-medium text-gray-700">证书：</span>{{ previewContent.certifications.join('、') }}</p>
                    <p v-if="previewContent.languages?.length"><span class="font-medium text-gray-700">语言能力：</span>{{ previewContent.languages.join('、') }}</p>
                  </div>
                </div>
              </div>
              </template>
            </div>

          </div>

          <!-- 空简历提示 -->
          <div
            v-if="!editContent.basicInfo.name
              && editContent.education.length === 0
              && editContent.experience.length === 0
              && editContent.projects.length === 0
              && editContent.skills.technical.length === 0
              && editContent.skills.soft.length === 0"
            class="py-12 text-center text-sm text-gray-400"
          >
            该简历暂无内容，请切换到编辑模式填写
          </div>
        </div>
      </div>

      </div>
      <!-- AI 辅助面板 -->
      <div v-if="selectedResume && aiPanelOpen" class="assistant-drawer flex w-80 shrink-0 flex-col border-l border-gray-200 bg-white">
        <div class="flex items-center justify-between border-b border-gray-200 px-4 py-2">
          <div class="flex items-center gap-2">
            <div class="flex h-6 w-6 items-center justify-center rounded bg-gradient-to-br from-personal-500 to-personal-700">
              <Sparkles class="h-3 w-3 text-white" />
            </div>
            <span class="text-xs font-bold text-gray-700">AI 助手</span>
          </div>
          <button aria-label="关闭 AI 助手" class="text-gray-400 hover:text-gray-600" @click="aiPanelOpen = false">
            <X class="h-4 w-4" />
          </button>
        </div>

        <!-- Guided field workflow keeps every AI action reviewable and reversible. -->
        <div class="border-b border-gray-100 p-3">
          <div class="flex items-center gap-2">
            <select v-model="assistantTargetKey" aria-label="AI 选择当前字段" class="min-w-0 flex-1 rounded-md border border-gray-200 bg-white px-2 py-1.5 text-xs text-gray-700 outline-none focus:border-personal-500">
              <option v-for="target in editableAiTargets" :key="target.key" :value="target.key">{{ target.label }}</option>
            </select>
            <button class="shrink-0 rounded-md border border-gray-200 px-2 py-1.5 text-[10px] font-medium text-gray-600 hover:bg-gray-50 disabled:opacity-50" :disabled="aiLoading || !selectedResumeId" @click="quickAnalyze"><Lightbulb class="inline h-3 w-3" /> 分析</button>
          </div>
          <div class="mt-2 flex gap-1.5" role="group" aria-label="AI 操作">
            <button v-for="action in assistantActions" :key="action.value" class="flex-1 rounded-md border px-1.5 py-1.5 text-[10px] font-medium transition" :class="assistantAction === action.value ? 'border-personal-600 bg-personal-700 text-white' : 'border-gray-200 bg-white text-gray-600 hover:border-personal-300 hover:bg-personal-50'" :disabled="fieldOptimizing || !selectedResumeId" @click="assistantAction = action.value">{{ action.label }}</button>
          </div>
          <button class="mt-2 inline-flex w-full items-center justify-center gap-1 rounded-md bg-personal-700 px-2 py-2 text-[10px] font-medium text-white hover:bg-personal-800 disabled:opacity-50" :disabled="fieldOptimizing || !selectedResumeId" @click="quickRunAssistantAction(assistantAction)"><Loader2 v-if="fieldOptimizing" class="h-3 w-3 animate-spin" /><Wand2 v-else class="h-3 w-3" /> 生成草稿</button>
        </div>

        <div v-if="aiAssistantResult" class="border-b border-personal-100 bg-personal-50/60 px-3 py-2">
          <div class="flex items-center justify-between gap-2">
            <p class="text-[10px] font-semibold text-personal-800">{{ aiAssistantResultTitle }}</p>
            <button class="inline-flex shrink-0 items-center gap-1 rounded border border-personal-200 bg-white px-2 py-1 text-[10px] text-personal-700 hover:bg-personal-100" @click="copyAssistantResult"><Copy class="h-3 w-3" /> 复制</button>
          </div>
          <p class="mt-1 max-h-20 overflow-auto whitespace-pre-wrap text-[11px] leading-4 text-gray-700">{{ aiAssistantResult }}</p>
        </div>

        <!-- AI 建议列表（来自真实 API） -->
        <div class="flex-1 space-y-3 overflow-auto p-3 scrollbar-thin">
          <div v-if="aiLoading || fieldOptimizing" class="flex items-center justify-center py-4">
            <Loader2 class="h-4 w-4 animate-spin text-personal-500" />
            <span class="ml-2 text-xs text-gray-400">AI 分析中...</span>
          </div>
          <div v-else-if="suggestions.length === 0" class="py-4 text-center text-xs text-gray-400">
            点击"快捷指令"或"AI 优化"按钮获取建议
          </div>
          <button v-if="store.lastSuggestionUndo" class="flex w-full items-center justify-center gap-1 rounded-md border border-amber-200 bg-amber-50 px-2 py-1.5 text-[10px] font-medium text-amber-800 hover:bg-amber-100" @click="undoLastSuggestion">
            <Undo2 class="h-3 w-3" /> 撤销最近采纳
          </button>
          <div v-for="sug in suggestions" :key="sug.id" class="rounded-lg bg-personal-50 p-3">
            <div class="flex items-center justify-between">
              <p class="text-[10px] font-medium text-personal-700">{{ sug.type || 'AI 建议' }}</p>
              <span v-if="sug.severity" class="rounded bg-personal-100 px-1.5 py-0.5 text-[9px] text-personal-700">{{ sug.severity }}</span>
            </div>
            <p class="mt-1 text-xs text-gray-600">{{ sug.reason }}</p>
            <div v-if="sug.suggested" class="mt-1 whitespace-pre-wrap rounded bg-white p-2 text-xs text-gray-500">{{ sug.suggested }}</div>
            <div class="mt-2 flex gap-2">
              <button class="inline-flex items-center gap-1 rounded bg-personal-600 px-2 py-0.5 text-[10px] text-white hover:bg-personal-700" @click="openSuggestionPreview(sug)"><GitCompare class="h-3 w-3" /> 对比后采纳</button>
              <button class="rounded bg-gray-200 px-2 py-0.5 text-[10px] text-gray-500 hover:bg-gray-300" @click="ignoreSuggestion(sug.id)">忽略</button>
            </div>
          </div>
        </div>

        <!-- 输入框 -->
        <div class="border-t border-gray-200 p-3">
          <div class="mb-2 flex flex-wrap gap-1" aria-label="常用提示词">
            <button v-for="prompt in assistantPromptTemplates" :key="prompt" class="rounded-full border border-personal-100 bg-personal-50 px-2 py-1 text-[9px] text-personal-700 hover:border-personal-300 hover:bg-personal-100" @click="applyAssistantPrompt(prompt)">{{ prompt }}</button>
          </div>
          <div class="flex items-end gap-2">
            <textarea
              v-model="aiInput"
              @keydown.ctrl.enter.prevent="sendAiCommand"
              :placeholder="`补充要求（可选）：如何${assistantActions.find(item => item.value === assistantAction)?.label || '优化'}${selectedAssistantTarget?.label || '当前字段'}？`"
              :disabled="aiLoading || fieldOptimizing"
              rows="2"
              class="flex-1 resize-none rounded-md border border-gray-200 px-3 py-2 text-xs leading-5 focus:border-personal-500 focus:outline-none disabled:opacity-50"
            />
            <button class="rounded-md bg-personal-700 px-3 py-2 text-xs text-white hover:bg-personal-800 disabled:opacity-50" :disabled="aiLoading || fieldOptimizing || !aiInput.trim()" @click="sendAiCommand">
              <Loader2 v-if="fieldOptimizing" class="h-3 w-3 animate-spin" />
              <span v-else>发送</span>
            </button>
          </div>
          <p class="mt-1.5 flex items-center gap-1 text-[9px] text-gray-400">
            <Clock class="h-2 w-2" /> 点击提示词可填入要求 · Ctrl + Enter 生成草稿
          </p>
        </div>
      </div>

    </div>

    <div v-if="selectedSuggestion" class="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/35 p-4" role="dialog" aria-modal="true" aria-label="确认采纳 AI 建议">
      <div class="max-h-[88vh] w-full max-w-4xl overflow-auto rounded-xl border border-gray-200 bg-white shadow-xl">
        <div class="flex items-start justify-between border-b border-gray-100 px-5 py-4">
          <div><h2 class="text-sm font-semibold text-gray-900">确认应用建议</h2><p class="mt-1 text-xs text-gray-500">应用前会自动保存版本快照；建议按条编辑后再确认。</p></div>
          <button class="rounded p-1 text-gray-400 hover:bg-gray-100 hover:text-gray-700" aria-label="关闭建议对比" @click="selectedSuggestion = null"><X class="h-4 w-4" /></button>
        </div>
        <div class="grid gap-4 p-5 md:grid-cols-2">
          <section class="rounded-lg border border-gray-200 bg-gray-50 p-4"><h3 class="text-xs font-semibold text-gray-700">应用前</h3><p class="mt-2 whitespace-pre-wrap text-sm leading-6 text-gray-600">{{ suggestionCurrentValue() || '此建议会新增内容，没有可替换的原文。' }}</p><div v-if="suggestionDiff.length" class="mt-4 border-t border-gray-200 pt-3"><p class="text-[10px] font-semibold text-gray-500">词语级变化</p><p class="mt-2 whitespace-pre-wrap text-sm leading-6"><span v-for="(segment, index) in suggestionDiff" :key="index" :class="segment.type === 'added' ? 'rounded bg-emerald-100 text-emerald-900' : segment.type === 'removed' ? 'rounded bg-rose-100 text-rose-700 line-through' : 'text-gray-500'">{{ segment.text }}</span></p></div></section>
          <section class="rounded-lg border border-personal-200 bg-personal-50/40 p-4"><div class="flex items-center justify-between"><div><h3 class="text-xs font-semibold text-personal-800">应用后（字段级编辑）</h3><p class="mt-1 text-[10px] text-personal-700">将更新：{{ suggestionTargetLabel }}</p></div><button v-if="suggestionFieldDraft?.field === 'experienceBullets'" class="text-xs font-medium text-personal-700 hover:text-personal-900" @click="addSuggestionDraftLine">添加一条</button></div><p v-if="!suggestionTargetSection || !suggestionFieldDraft" class="mt-3 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-xs leading-5 text-amber-800">该建议没有可安全应用的字段。请重新生成建议，避免误改简历内容。</p><label v-else-if="!Array.isArray(suggestionFieldDraft.value)" class="mt-2 block text-[10px] text-personal-800">{{ suggestionFieldDraft.label }}<textarea v-if="suggestionFieldDraft.field !== 'email'" v-model="suggestionFieldDraft.value as string" rows="5" class="mt-1 w-full rounded-md border border-personal-200 bg-white px-3 py-2 text-sm text-gray-700 outline-none focus:border-personal-600 focus:ring-1 focus:ring-personal-600" /><input v-else v-model="suggestionFieldDraft.value as string" type="email" class="mt-1 w-full rounded-md border border-personal-200 bg-white px-3 py-2 text-sm text-gray-700 outline-none focus:border-personal-600 focus:ring-1 focus:ring-personal-600" /></label><div v-else class="mt-2 space-y-2"><div v-for="(_, index) in suggestionDraftLines" :key="index" class="flex gap-2"><textarea v-model="suggestionDraftLines[index]" rows="2" class="min-w-0 flex-1 rounded-md border border-personal-200 bg-white px-3 py-2 text-sm text-gray-700 outline-none focus:border-personal-600 focus:ring-1 focus:ring-personal-600" :aria-label="`建议第 ${index + 1} 条`" /><button class="rounded p-1 text-gray-400 hover:bg-white hover:text-red-600 disabled:opacity-30" :disabled="suggestionDraftLines.length === 1" :aria-label="`删除第 ${index + 1} 条建议`" @click="removeSuggestionDraftLine(index)"><Trash2 class="h-4 w-4" /></button></div></div><div v-if="suggestionFieldDraft" class="mt-3 border-t border-personal-100 pt-3">
  <label class="block text-[10px] font-medium text-personal-800">不满意？告诉 AI 这条内容需要怎样调整
    <input v-model="refinementInstruction" class="mt-1 w-full rounded-md border border-personal-200 bg-white px-3 py-2 text-xs text-gray-700 outline-none focus:border-personal-600" placeholder="例如：更简洁、突出技术决策、保留原有事实" />
  </label>
  <div class="mt-2 flex flex-wrap gap-2">
    <button class="rounded border border-personal-200 bg-white px-2.5 py-1.5 text-xs font-medium text-personal-700 hover:bg-personal-100 disabled:opacity-50" :disabled="refiningSuggestion || applyingSuggestion || !suggestionFieldDraft" @click="refineSuggestionWithAi">
      <Loader2 v-if="refiningSuggestion" class="h-3 w-3 animate-spin" /><Wand2 v-else class="h-3 w-3" /> AI 再次修改
    </button>
    <button id="confirm-apply-suggestion" class="rounded bg-personal-700 px-2.5 py-1.5 text-xs font-medium text-white hover:bg-personal-800 disabled:opacity-50" :disabled="applyingSuggestion || refiningSuggestion || !suggestionTargetSection || !suggestionFieldDraft || (suggestionClaimRisks.length > 0 && !suggestionClaimsConfirmed)" @click="applySuggestion(selectedSuggestion.id)">
      <Loader2 v-if="applyingSuggestion" class="h-3 w-3 animate-spin" /><Check v-else class="h-3 w-3" /> 确认应用 {{ suggestionTargetLabel }}
    </button>
  </div>
</div><div v-if="suggestionClaimRisks.length" class="mt-3 rounded-md border border-amber-200 bg-amber-50 p-3"><p class="flex items-center gap-1 text-xs font-semibold text-amber-900"><AlertTriangle class="h-3.5 w-3.5" /> AI 新增事实核对</p><ul class="mt-2 space-y-1 text-[11px] leading-5 text-amber-800"><li v-for="risk in suggestionClaimRisks" :key="`${risk.category}-${risk.value}`">• {{ risk.message }}</li></ul><label class="mt-2 flex items-start gap-2 text-[11px] font-medium text-amber-900"><input v-model="suggestionClaimsConfirmed" type="checkbox" class="mt-0.5" /> 已核对新增事实，确认内容真实且可证明</label></div></section>
        </div>
        <div class="flex items-center justify-end gap-2 border-t border-gray-100 px-5 py-4"><button class="btn-personal-outline text-xs" :disabled="applyingSuggestion" @click="selectedSuggestion = null">取消</button><button class="btn-personal text-xs" :disabled="applyingSuggestion || refiningSuggestion || !suggestionTargetSection || !suggestionFieldDraft || (suggestionClaimRisks.length > 0 && !suggestionClaimsConfirmed)" @click="applySuggestion(selectedSuggestion.id)"><Loader2 v-if="applyingSuggestion" class="h-3.5 w-3.5 animate-spin" /><Check v-else class="h-3.5 w-3.5" /> 保存快照并采纳 {{ suggestionTargetLabel }}</button></div>
      </div>
    </div>
    <div v-if="fieldOptimizationDraft" class="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/35 p-4" role="dialog" aria-modal="true" aria-label="确认单项 AI 优化">
      <div class="max-h-[88vh] w-full max-w-4xl overflow-auto rounded-xl border border-gray-200 bg-white shadow-xl">
        <div class="flex items-start justify-between border-b border-gray-100 px-5 py-4">
          <div><h2 class="text-sm font-semibold text-gray-900">单项 AI 优化对比</h2><p class="mt-1 text-xs text-gray-500">目标字段：{{ fieldOptimizationDraft.target.label }}。应用前会自动创建版本快照。</p></div>
          <button class="rounded p-1 text-gray-400 hover:bg-gray-100" aria-label="关闭单项优化对比" @click="fieldOptimizationDraft = null"><X class="h-4 w-4" /></button>
        </div>
        <div class="grid gap-4 p-5 md:grid-cols-2">
          <section class="rounded-lg border border-gray-200 bg-gray-50 p-4"><h3 class="text-xs font-semibold text-gray-700">应用前</h3><p class="mt-2 whitespace-pre-wrap text-sm leading-6 text-gray-600">{{ fieldOptimizationDraft.before }}</p></section>
          <section class="rounded-lg border border-personal-200 bg-personal-50/40 p-4"><h3 class="text-xs font-semibold text-personal-800">应用后（可编辑）</h3><textarea v-model="fieldOptimizationDraft.after" aria-label="修改后的内容" :disabled="fieldOptimizing || fieldApplying" rows="9" class="mt-2 w-full rounded-md border border-personal-200 bg-white px-3 py-2 text-sm leading-6 text-gray-700 outline-none focus:border-personal-600" /><div v-if="fieldOptimizationDiff.length" class="mt-3 border-t border-personal-100 pt-3"><p class="text-[10px] font-semibold text-personal-700">词语级变化</p><p class="mt-2 whitespace-pre-wrap text-sm leading-6"><span v-for="(segment, index) in fieldOptimizationDiff" :key="index" :class="segment.type === 'added' ? 'rounded bg-emerald-100 text-emerald-900' : segment.type === 'removed' ? 'rounded bg-rose-100 text-rose-700 line-through' : 'text-gray-500'">{{ segment.text }}</span></p></div><div v-if="fieldClaimRisks.length" class="mt-3 rounded-md border border-amber-200 bg-amber-50 p-3"><p class="flex items-center gap-1 text-xs font-semibold text-amber-900"><AlertTriangle class="h-3.5 w-3.5" /> AI 新增事实核对</p><ul class="mt-2 space-y-1 text-[11px] leading-5 text-amber-800"><li v-for="risk in fieldClaimRisks" :key="`${risk.category}-${risk.value}`">• {{ risk.message }}</li></ul><label class="mt-2 flex items-start gap-2 text-[11px] font-medium text-amber-900"><input v-model="fieldClaimsConfirmed" type="checkbox" class="mt-0.5" /> 已核对新增事实，确认内容真实且可证明</label></div></section>
        </div>
        <div class="border-t border-gray-100 px-5 py-4">
          <label class="block text-xs text-gray-600">不满意？补充要求后再次生成<input v-model="fieldOptimizationDraft.instruction" :disabled="fieldOptimizing || fieldApplying" class="mt-1 w-full rounded-md border border-gray-200 px-3 py-2 text-xs outline-none focus:border-personal-500" placeholder="例如：更精简，突出技术决策，不添加未经证实的数据" /></label>
          <div class="mt-3 flex justify-end gap-2"><button class="btn-personal-outline text-xs" :disabled="fieldOptimizing || fieldApplying" @click="rerunFieldOptimization"><Loader2 v-if="fieldOptimizing" class="h-3.5 w-3.5 animate-spin" /><Wand2 v-else class="h-3.5 w-3.5" /> AI 再次优化</button><button class="btn-personal text-xs" :disabled="fieldOptimizing || fieldApplying || !fieldOptimizationDraft.after.trim() || (fieldClaimRisks.length > 0 && !fieldClaimsConfirmed)" @click="confirmFieldOptimization"><Loader2 v-if="fieldApplying" class="h-3.5 w-3.5 animate-spin" /><Check v-else class="h-3.5 w-3.5" /> 创建快照并应用</button></div>
        </div>
      </div>
    </div>
    <ResumeImportReviewDialog v-if="importDraft" :content="importDraft.content" :source-text="importDraft.sourceText" :warning="importDraft.warning" :saving="uploadingResume" :reparsing="reparsingResume" :can-ocr="importDraft.file.type === 'application/pdf' || /\.pdf$/i.test(importDraft.file.name)" @close="importDraft = null" @confirm="confirmImportDraft" @reparse="reparseImportDraft" />
  </div>
</template>

<style scoped>
.review-privacy { display: flex; align-items: center; gap: 9px; min-height: 46px; cursor: pointer; font-size: 14px; font-weight: 600; }
.review-privacy input { width: 17px; height: 17px; accent-color: #14685f; }
.review-privacy span { margin-left: auto; color: #536767; font-size: 12px; font-weight: 400; }
.review-privacy + .review-title { border-top: 1px solid #edf0f1; }
[data-review-copy] .tpl-name-panel { grid-column: 1 / -1; }
.preflight { padding-inline: 20px; background: white; margin-block: 12px; border-block: 1px solid #e1e7e8; }
.review-title, .review-row { display: flex; align-items: center; gap: 10px; width: 100%; text-align: left; min-height: 44px; font-size: 14px; }
.review-title { font-weight: 600; }
.review-title span, .review-row svg { margin-left: auto; color: #14685f; font-size: 13px; flex: none; }
#review-list { padding-bottom: 12px; }
#review-list p { margin: 0 0 10px; }
.review-row { border-top: 1px solid #edf0f1; color: #465664; padding: 9px 0; font-size: 13px; }
.review-row strong { flex: 0 0 8em; color: #253643; font-weight: 500; }
.review-row:hover { background: #f3faf8; }
.review-continue { display: block; margin: 0 0 10px auto; padding: 9px 14px; background: #14685f; color: white; border-radius: 7px; font-size: 13px; }
.editor :is(input,textarea):focus { outline: 2px solid #14766a; outline-offset: 2px; }

/* ===== 模板配置驱动的预览样式 ===== */
/* 主题色变量由 previewStyle 通过 --tpl-primary 注入 */

/* 主题色相关 */
.tpl-text-primary {
  color: var(--tpl-primary);
}
.tpl-bg-primary {
  background-color: var(--tpl-primary);
}

/* 头部分隔线（默认左对齐） */
.tpl-identity-card:not(:has(.tpl-photo-slot)) { grid-template-columns: minmax(8rem, 0.9fr) minmax(0, 2fr); }
.tpl-identity-card { display: grid; grid-template-columns: minmax(8rem, 0.9fr) minmax(0, 2fr) 5.4rem; align-items: center; gap: 1.25rem; min-height: 7.25rem; padding: 0 0 1rem; border-bottom: 2px solid var(--tpl-primary); }
.tpl-name-panel { align-self: stretch; display: flex; flex-direction: column; justify-content: center; border-right: 1px solid #e5e7eb; }
.tpl-name-label { margin: 0 0 0.45rem; color: var(--tpl-primary); font-size: 0.68rem; font-weight: 700; letter-spacing: 0.16em; }
.tpl-name { margin: 0; color: #111827; font-size: 2rem; font-weight: 800; letter-spacing: 0.08em; line-height: 1.1; }
.tpl-contact-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0.55rem 1rem; margin: 0; font-size: 0.78rem; }
.tpl-contact-grid > div { display: flex; min-width: 0; gap: 0.45rem; }
.tpl-contact-grid dt { flex: 0 0 auto; color: #6b7280; font-weight: 600; }
.tpl-contact-grid dd { min-width: 0; margin: 0; color: #374151; overflow-wrap: anywhere; }
.tpl-resume a { color: inherit; text-decoration: underline; text-underline-offset: 3px; overflow-wrap: anywhere; }
.tpl-contact-empty { grid-column: 1 / -1; color: #9ca3af; }
.tpl-photo-slot { display: flex; width: 5.4rem; height: 6.6rem; align-items: center; justify-content: center; border: 1px solid #9ca3af; background: #fafafa; color: #6b7280; font-size: 0.7rem; letter-spacing: 0.12em; }
.tpl-summary { margin: 0.9rem 0 0; color: #374151; font-size: 0.92rem; line-height: 1.65; }

.tpl-header {
  border-bottom: 2px solid var(--tpl-primary);
}
/* 居中头部 */
.tpl-header-centered {
  text-align: center;
  border-bottom: 2px solid var(--tpl-primary);
}
.tpl-header-centered .tpl-header-main {
  justify-content: center;
}
/* 横幅头部 */
.tpl-header-banner {
  background-color: var(--tpl-primary);
  padding: 1rem 1.5rem;
  margin: -2.5rem -2.5rem 1.5rem -2.5rem;
  border-bottom: none;
}
.tpl-header-banner .tpl-name {
  color: #fff;
}
.tpl-header-banner p {
  color: rgba(255, 255, 255, 0.85);
}

/* 区块标题下划线 */
.tpl-section-title {
  border-bottom: 1px solid var(--tpl-primary);
  display: inline-block;
  padding-bottom: 2px;
}
.tpl-skill-label {
  margin-bottom: 0.45rem;
  color: #6b7280;
  font-size: 0.7rem;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}
.tpl-skill-text {
  color: #374151;
  word-break: break-word;
}
.tpl-skill-list { margin: 0; }
.tpl-skill-row { display: grid; grid-template-columns: 5.8rem minmax(0, 1fr); gap: 0.75rem; padding: 0.3rem 0; border-bottom: 1px solid #f1f5f9; font-size: 0.88rem; line-height: 1.65; }
.tpl-skill-row:last-child { border-bottom: 0; }
.tpl-skill-row dt { color: #475569; font-weight: 700; }
.tpl-skill-row dd { margin: 0; color: #374151; word-break: break-word; }
.tpl-section,
.tpl-header,
.tpl-main > div {
  break-inside: avoid;
  page-break-inside: avoid;
}
.tpl-layout-business {
  padding: 3rem;
  color: #172033;
}
.tpl-layout-business .tpl-header {
  border-bottom-width: 1px;
  letter-spacing: 0.01em;
}
.tpl-layout-business .tpl-identity-card { border-bottom-width: 1px; }
.tpl-layout-business .tpl-name { font-family: Georgia, 'Times New Roman', serif; }
.tpl-layout-business .tpl-section-title {
  border-bottom: 0;
  font-family: Georgia, 'Times New Roman', serif;
  letter-spacing: 0.04em;
}
.tpl-layout-creative {
  overflow: hidden;
  padding: 2.7rem;
}
.tpl-layout-creative .tpl-header-banner {
  margin: -2.7rem -2.7rem 1.8rem;
  padding: 2.25rem 2.7rem 1.9rem;
}
.tpl-layout-creative .tpl-identity-card { margin: -2.7rem -2.7rem 1.8rem; padding: 1.9rem 2.7rem; background: var(--tpl-primary); border: 0; }
.tpl-layout-creative .tpl-name-panel { border-color: rgba(255, 255, 255, 0.35); }
.tpl-layout-creative .tpl-name-label, .tpl-layout-creative .tpl-name, .tpl-layout-creative .tpl-contact-grid dt, .tpl-layout-creative .tpl-contact-grid dd { color: #fff; }
.tpl-layout-creative .tpl-photo-slot { border-color: rgba(255, 255, 255, 0.65); background: transparent; color: #fff; }
.tpl-layout-creative .tpl-section-title {
  border-bottom-width: 2px;
  letter-spacing: 0.02em;
}
.tpl-layout-creative .tpl-main > .tpl-section {
  padding-left: 0.25rem;
}
.tpl-layout-academic {
  padding: 3.25rem 3.5rem;
  color: #1f2937;
}
.tpl-layout-academic .tpl-header {
  border-bottom: 3px double var(--tpl-primary);
  text-align: center;
}
.tpl-layout-academic .tpl-identity-card { border-bottom: 3px double var(--tpl-primary); }
.tpl-layout-academic .tpl-name-panel { border-right: 0; }
.tpl-layout-academic .tpl-header-main {
  justify-content: center;
}
.tpl-layout-academic .tpl-section-title {
  display: block;
  border-bottom: 1px solid #9ca3af;
  padding-bottom: 0.3rem;
  font-family: Georgia, 'Times New Roman', serif;
  letter-spacing: 0.08em;
}
.tpl-layout-ats {
  padding: 2.5rem 2.75rem;
  color: #111827;
  font-size: 0.94rem;
}
.tpl-layout-ats .tpl-header,
.tpl-layout-ats .tpl-section-title {
  border-color: #111827;
}
.tpl-layout-ats .tpl-section-title {
  display: block;
  font-size: 1rem;
  letter-spacing: 0.04em;
  text-transform: uppercase;
}
.tpl-layout-ats .tpl-identity-card { border-color: #111827; }
.tpl-layout-ats .tpl-photo-slot { border-color: #111827; background: #fff; }
.tpl-layout-modern-sidebar {
  padding: 2.75rem;
}
.tpl-layout-modern-sidebar .tpl-section-title {
  border-bottom-width: 2px;
}
.tpl-layout-timeline {
  padding: 3rem 3.25rem;
}
.tpl-layout-timeline .tpl-main {
  border-left: 1px solid var(--tpl-primary-border);
  padding-left: 1.4rem;
}
.tpl-layout-timeline .tpl-main > .tpl-section {
  position: relative;
}
.tpl-layout-timeline .tpl-main > .tpl-section::before {
  position: absolute;
  top: 0.3rem;
  left: -1.75rem;
  width: 0.65rem;
  height: 0.65rem;
  border: 2px solid var(--tpl-primary);
  border-radius: 50%;
  background: #fff;
  content: '';
}
.tpl-layout-executive {
  padding: 3.2rem 3.4rem;
  color: #1e293b;
}
.tpl-layout-executive .tpl-header { border-bottom: 3px double var(--tpl-primary); }
.tpl-layout-executive .tpl-identity-card { border-bottom: 3px double var(--tpl-primary); }
.tpl-layout-executive .tpl-section-title {
  display: block;
  border-bottom: 0;
  color: var(--tpl-primary);
  font-family: Georgia, 'Times New Roman', serif;
  font-variant: small-caps;
  letter-spacing: 0.08em;
}
.tpl-layout-executive .tpl-section { border-bottom: 1px solid #e2e8f0; padding-bottom: 0.85rem; }
.tpl-layout-consulting {
  padding: 2.7rem 3rem;
  color: #172033;
}
.tpl-layout-consulting .tpl-header { border-bottom: 4px solid var(--tpl-primary); }
.tpl-layout-consulting .tpl-identity-card { border-bottom: 4px solid var(--tpl-primary); }
.tpl-layout-consulting .tpl-section-title {
  border: 0;
  background: var(--tpl-primary-soft);
  color: var(--tpl-primary);
  padding: 0.22rem 0.55rem;
  letter-spacing: 0.06em;
  text-transform: uppercase;
}
.tpl-layout-consulting .tpl-main > .tpl-section { border-left: 3px solid var(--tpl-primary-border); padding-left: 1rem; }
.tpl-layout-product {
  overflow: hidden;
  padding: 2.7rem 3rem;
}
.tpl-layout-product .tpl-header-banner { margin: -2.7rem -3rem 1.8rem; padding: 2.1rem 3rem 1.75rem; }
.tpl-layout-product .tpl-identity-card { margin: -2.7rem -3rem 1.8rem; padding: 1.8rem 3rem; background: var(--tpl-primary); border: 0; }
.tpl-layout-product .tpl-name-label, .tpl-layout-product .tpl-name, .tpl-layout-product .tpl-contact-grid dt, .tpl-layout-product .tpl-contact-grid dd { color: #fff; }
.tpl-layout-product .tpl-photo-slot { border-color: rgba(255, 255, 255, 0.65); background: transparent; color: #fff; }
.tpl-layout-product .tpl-section-title { border-bottom-width: 3px; letter-spacing: 0.03em; }
.tpl-layout-product .tpl-main > .tpl-section { border-bottom: 1px solid var(--tpl-primary-border); padding-bottom: 0.85rem; }
.tpl-layout-campus {
  padding: 2.7rem 3rem;
  color: #1e3a5f;
}
.tpl-layout-campus .tpl-header { border-bottom: 2px solid var(--tpl-primary); }
.tpl-layout-campus .tpl-identity-card { border-bottom: 2px solid var(--tpl-primary); }
.tpl-layout-campus .tpl-section-title { border: 0; color: var(--tpl-primary); letter-spacing: 0.03em; }
.tpl-layout-campus .tpl-main > .tpl-section { border: 1px solid var(--tpl-primary-border); border-radius: 0.4rem; padding: 0.9rem 1rem; }
.tpl-layout-campus .tpl-main > .tpl-section + .tpl-section { margin-top: 1rem; }
.tpl-layout-single-column .tpl-section-title {
  font-weight: 800;
}
@media screen and (max-width: 740px) {
  .tpl-layout-creative .tpl-identity-card,
  .tpl-layout-product .tpl-identity-card { margin: -20px -20px 1.25rem; padding: 20px; }
  .tpl-section .justify-between { flex-wrap: wrap; gap: 4px 12px; }

  .tpl-identity-card:not(:has(.tpl-photo-slot)) { grid-template-columns: minmax(0, 1fr); min-height: auto; }
  .tpl-identity-card { grid-template-columns: 1fr 4.6rem; gap: 0.9rem; }
  .tpl-name-panel { border-right: 0; }
  .tpl-contact-grid { grid-column: 1 / -1; grid-row: 2; }
  .tpl-photo-slot { grid-column: 2; grid-row: 1; width: 4.6rem; height: 5.6rem; }
}
</style>
