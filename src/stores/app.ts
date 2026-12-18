import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { api, ApiError, isModelConfigComplete } from '@/api'
import type {
  Resume, AnalysisResult, Application, JobListing,
  ModelConfig, ApiKey, ApplicationStatus, CoverLetter,
  ResumeTemplate, ResumeVersion, ATSCheckResult,
  ResumeCustomization, ABTestVariant, InterviewReview, ApplicationReminder, ResumeContent, AnalyticsInsight,
  Suggestion, QuickResumeInput,
} from '@/types'
import { useToast } from '@/composables/useToast'
import { initSampleData, getItem, setItem, STORAGE_KEYS } from '@/api/localDb'

export interface ChatMessage {
  role: 'user' | 'assistant' | 'system'
  content: string
  timestamp: string
}

export const useAppStore = defineStore('app', () => {
  const toast = useToast()

  // ========== State ==========
  const resumes = ref<Resume[]>([])
  const currentResume = ref<Resume | null>(null)
  const analysis = ref<AnalysisResult | null>(null)

  const applications = ref<Application[]>([])
  const reminders = ref<ApplicationReminder[]>([])
  const dueReminders = ref<ApplicationReminder[]>([])
  const jobs = ref<JobListing[]>([])
  const favoriteJobIds = ref<Set<string>>(new Set())
  const coverLetters = ref<CoverLetter[]>([])
  const templates = ref<ResumeTemplate[]>([])
  const resumeVersions = ref<ResumeVersion[]>([])
  const lastSuggestionUndo = ref<{ resumeId: string; versionId: string; suggestionId: string } | null>(null)
  const atsResult = ref<ATSCheckResult | null>(null)
  // 新增功能状态
  const customizations = ref<ResumeCustomization[]>([])
  const abTests = ref<ABTestVariant[]>([])
  const interviewReviews = ref<InterviewReview[]>([])

  const modelConfig = ref<ModelConfig | null>(null)
  const apiKeys = ref<ApiKey[]>([])
  const availableModels = ref<string[]>([])
  const dashboardData = ref<any>(null)
  const analyticsInsight = ref<AnalyticsInsight | null>(null)

  // 对话消息状态
  const chatMessages = ref<ChatMessage[]>([])
  const chatLoading = ref(false)
  const chatConversationId = ref<string | null>(null)
  let chatAbortController: AbortController | null = null

  // 认证状态
  const userInfo = ref<{ id: string; name: string; edition: string } | null>(null)

  // 加载状态
  const loading = ref({
    resumes: false,
    analysis: false,
    applications: false,
    jobs: false,
    modelConfig: false,
    apiKeys: false,
    dashboard: false,
    analyticsInsight: false,
    coverLetters: false,
    templates: false,
    versions: false,
    ats: false,
    customization: false,
    abTest: false,
    review: false,
    submitting: false,
    fetchModels: false,
  })

  // 错误状态
  const error = ref<string | null>(null)


  // ========== Computed ==========
  const resumeCount = computed(() => resumes.value.length)
  const applicationCount = computed(() => applications.value.length)
  const interviewingCount = computed(() =>
    applications.value.filter((a) => a.currentStatus === 'interviewing').length,
  )
  const offerCount = computed(() =>
    applications.value.filter((a) => a.currentStatus === 'offer').length,
  )
  const isModelConfigured = computed(() => isModelConfigComplete(modelConfig.value))

  const applicationsByStatus = computed(() => {
    const groups: Record<string, Application[]> = {}
    applications.value.forEach((app) => {
      if (!groups[app.currentStatus]) groups[app.currentStatus] = []
      groups[app.currentStatus].push(app)
    })
    return groups
  })

  // ========== Actions ==========

  // --- 简历 ---
  async function fetchResumes() {
    loading.value.resumes = true
    error.value = null
    try {
      const res = await api.resumes.list()
      resumes.value = res.data
      const currentResumeId = getItem(STORAGE_KEYS.currentResumeId, '')
      currentResume.value = resumes.value.find(resume => resume.id === currentResumeId) || resumes.value[0] || null
      if (currentResume.value) setItem(STORAGE_KEYS.currentResumeId, currentResume.value.id)
    } catch (e) {
      error.value = (e as ApiError).message
      toast.error('加载简历列表失败')
    } finally {
      loading.value.resumes = false
    }
  }

  async function fetchResumeById(id: string) {
    try {
      const res = await api.resumes.getById(id)
      currentResume.value = res.data
      return res.data
    } catch (e) {
      toast.error('加载简历详情失败')
      throw e
    }
  }

  function setCurrentResume(resume: Resume) {
    currentResume.value = resume
    setItem(STORAGE_KEYS.currentResumeId, resume.id)
  }

  async function uploadResume(file: File) {
    loading.value.submitting = true
    try {
      const res = await api.resumes.upload(file)
      resumes.value.unshift(res.data)
      toast.success('简历上传成功')
      return res.data
    } catch (e) {
      toast.error('简历上传失败')
      throw e
    } finally {
      loading.value.submitting = false
    }
  }

  async function createResume(data: Partial<Resume>) {
    loading.value.submitting = true
    try {
      const res = await api.resumes.create(data)
      resumes.value.unshift(res.data)
      toast.success('简历创建成功')
      return res.data
    } catch (e) {
      toast.error('简历创建失败')
      throw e
    } finally {
      loading.value.submitting = false
    }
  }

  /** Save a reviewed question-and-answer draft as a normal local resume. */
  async function createQuickResume(input: QuickResumeInput) {
    const resume = await createResume({
      title: input.title.trim() || `${input.content.basicInfo.name || '未命名'}-${input.targetPosition || '简历'}`,
      targetIndustry: input.targetIndustry,
      targetPosition: input.targetPosition,
      templateId: 'tpl_modern_01',
      content: input.content,
      source: 'qa_created',
    })
    currentResume.value = resume
    return resume
  }

  async function expandQuickProject(input: {
    topic: string
    targetPosition: string
    skills: string[]
    projectRole: string
    projectBackground: string
    projectContribution: string
    projectTechStack: string
    projectResult: string
  }) {
    const res = await api.ai.expandQuickProject(input)
    return res.data
  }

  function applyFieldEdit(base: Resume, before: ResumeContent, after: ResumeContent, note: string) {
    const { updated, version } = api.versions.applyFieldEdit(base, before, after, note)
    const index = resumes.value.findIndex(item => item.id === updated.id)
    if (index !== -1) resumes.value[index] = updated
    currentResume.value = updated
    resumeVersions.value.unshift(version)
    return updated
  }

  async function updateResume(id: string, data: Partial<Resume>, notify = true) {
    try {
      const res = await api.resumes.update(id, data)
      const idx = resumes.value.findIndex((r) => r.id === id)
      if (idx !== -1) resumes.value[idx] = res.data
      if (notify) toast.success('简历更新成功')
      return res.data
    } catch (e) {
      if (notify) toast.error('简历更新失败')
      throw e
    }
  }

  async function deleteResume(id: string) {
    try {
      await api.resumes.delete(id)
      resumes.value = resumes.value.filter((r) => r.id !== id)
      if (currentResume.value?.id === id) {
        currentResume.value = resumes.value[0] || null
        setItem(STORAGE_KEYS.currentResumeId, currentResume.value?.id || '')
      }
      toast.success('简历已删除')
    } catch (e) {
      toast.error('删除失败')
      throw e
    }
  }

  async function exportResume(id: string) {
    return resumes.value.find((item) => item.id === id) || fetchResumeById(id)
  }

  // --- AI 分析 ---
  async function startAnalysis(resumeId: string) {
    loading.value.analysis = true
    analysis.value = null
    try {
      const res = await api.ai.analyze(resumeId)
      analysis.value = res.data
      return res.data
    } catch (e) {
      toast.error('AI 分析失败，请稍后重试')
      throw e
    } finally {
      loading.value.analysis = false
    }
  }

  async function applySuggestion(suggestionId: string, suggestedText?: string) {
    if (!analysis.value || !currentResume.value) throw new ApiError(1004, '请先选择简历并生成分析建议')
    const sug = analysis.value.suggestions.find((s) => s.id === suggestionId)
    if (!sug || sug.applied) throw new ApiError(1001, '该建议不可重复应用')
    const suggestion = suggestedText === undefined ? sug : { ...sug, suggested: suggestedText }
    if (!suggestion.suggested.trim()) throw new ApiError(1001, '请至少保留一条建议内容')
    try {
      // Keep the exact pre-apply state so a mistaken acceptance is always reversible.
      const snapshot = await api.versions.create(currentResume.value.id, `采纳建议前 ${new Date().toLocaleString('zh-CN')}`, sug.reason || sug.section)
      resumeVersions.value.unshift(snapshot.data)
      const res = await api.ai.applySuggestion(currentResume.value.id, suggestion)
      const updated = res.data
      currentResume.value = updated
      const idx = resumes.value.findIndex((r) => r.id === updated.id)
      if (idx !== -1) resumes.value[idx] = updated
      sug.applied = true
      lastSuggestionUndo.value = { resumeId: updated.id, versionId: snapshot.data.id, suggestionId: sug.id }
      setItem(STORAGE_KEYS.suggestionUndo, lastSuggestionUndo.value)
      toast.success('建议已应用')
      return updated
    } catch (e) {
      toast.error((e as ApiError).message || '应用建议失败')
      throw e
    }
  }

  async function undoLastSuggestion() {
    const undo = lastSuggestionUndo.value
    if (!undo) throw new ApiError(1001, '没有可撤销的最近采纳操作')
    const updated = await rollbackVersion(undo.resumeId, undo.versionId)
    const suggestion = analysis.value?.suggestions.find((item) => item.id === undo.suggestionId)
    if (suggestion) suggestion.applied = false
    lastSuggestionUndo.value = null
    setItem(STORAGE_KEYS.suggestionUndo, null)
    toast.success('已撤销最近采纳，并回滚到应用前版本')
    return updated
  }

  // 辅助函数：将建议应用到简历内容
  function applySuggestionToContent(content: ResumeContent, suggestion: Suggestion) {
    const section = suggestion.section
    const suggested = suggestion.suggested
    if (!section || !suggested) return

    // 根据 section 匹配不同字段
    if (section.includes('简介') || section.toLowerCase().includes('summary')) {
      content.basicInfo.summary = suggested
    } else if (section.includes('技能') || section.toLowerCase().includes('skill')) {
      // 追加到技能列表
      const newSkills = suggested.split(/[,，、\s]+/).filter(Boolean)
      content.skills.technical = [...new Set([...content.skills.technical, ...newSkills])]
    } else if (section.includes('经历') || section.toLowerCase().includes('experience')) {
      // 更新最近一段经历的第一个 bullet
      if (content.experience.length > 0) {
        const exp = content.experience[0]
        if (exp.bullets && exp.bullets.length > 0) {
          exp.bullets[0] = suggested
        } else {
          exp.bullets = [suggested]
        }
      }
    } else if (section.includes('项目') || section.toLowerCase().includes('project')) {
      if (content.projects.length > 0) {
        content.projects[0].description = suggested
      }
    }
  }

  function ignoreSuggestion(suggestionId: string) {
    if (!analysis.value) return
    analysis.value.suggestions = analysis.value.suggestions.filter((s) => s.id !== suggestionId)
  }

  async function applyAllSuggestions() {
    if (!analysis.value) return
    for (const sug of analysis.value.suggestions) {
      if (!sug.applied) {
        await applySuggestion(sug.id)
      }
    }
  }

  // --- AI 文本操作（个人版） ---
  async function rewriteSection(section: string, content: string, instruction?: string) {
    try {
      if (!currentResume.value) throw new ApiError(1004, '请先选择一份简历')
      const res = await api.ai.rewriteSection(currentResume.value.id, section, content, instruction)
      toast.success('重写完成')
      return res.data.rewritten
    } catch (e) {
      toast.error('重写失败')
      throw e
    }
  }

  async function expandSection(section: string, content: string, instruction?: string) {
    try {
      if (!currentResume.value) throw new ApiError(1004, '请先选择一份简历')
      const res = await api.ai.expandSection(currentResume.value.id, section, content, instruction)
      toast.success('扩写完成')
      return res.data.expanded
    } catch (e) {
      toast.error('扩写失败')
      throw e
    }
  }

  // --- 投递追踪 ---
  async function fetchApplications() {
    loading.value.applications = true
    try {
      const res = await api.tracking.list()
      applications.value = res.data
    } catch (e) {
      toast.error('加载投递记录失败')
    } finally {
      loading.value.applications = false
    }
  }

  async function addApplication(data: Partial<Application>) {
    loading.value.submitting = true
    try {
      const res = await api.tracking.create(data)
      applications.value.unshift(res.data)
      toast.success('投递记录已添加')
      return res.data
    } catch (e) {
      toast.error((e as ApiError).message || '添加投递失败')
      throw e
    } finally {
      loading.value.submitting = false
    }
  }

  async function scheduleInterview(app: Application, round: number, date: string, details: NonNullable<Application['interviewDetails']>) {
    const { data } = await api.tracking.schedule(app, round, date, details)
    const index = applications.value.findIndex(item => item.id === data.id)
    if (index !== -1) applications.value[index] = data
    return data
  }

  async function editApplication(id: string, fields: Pick<Application, 'company' | 'position' | 'channel' | 'jobUrl' | 'jobDescription' | 'location' | 'salaryRange'>) {
    loading.value.submitting = true
    try {
      const { data } = await api.tracking.update(id, fields)
      const index = applications.value.findIndex(item => item.id === id)
      if (index !== -1) applications.value[index] = data
      return data
    } finally {
      loading.value.submitting = false
    }
  }

  async function updateApplicationStatus(
    appId: string,
    newStatus: ApplicationStatus,
    source: 'manual' | 'email' | 'poll' = 'manual',
    resumeId?: string,
  ) {
    try {
      const res = await api.tracking.update(appId, { newStatus, changeSource: source, ...(resumeId !== undefined ? { resumeId: resumeId || undefined } : {}) })
      const idx = applications.value.findIndex((a) => a.id === appId)
      if (idx !== -1) applications.value[idx] = res.data
    } catch (e) {
      toast.error((e as Error).message || '状态更新失败')
    }
  }

  async function deleteApplication(id: string) {
    try {
      await api.tracking.delete(id)
      applications.value = applications.value.filter((a) => a.id !== id)
      toast.success('投递记录已删除')
    } catch (e) {
      toast.error('删除失败')
    }
  }

  async function fetchReminders() {
    try {
      const res = await api.reminders.list()
      reminders.value = res.data.map((item: any) => ({
        id: String(item.id), applicationId: String(item.applicationId), title: item.title,
        note: item.note, remindAt: item.remindAt, status: item.status, completedAt: item.completedAt,
      }))
    } catch {
      toast.error('加载提醒失败')
    }
  }

  async function fetchDueReminders() {
    try {
      const res = await api.reminders.due()
      dueReminders.value = res.data.map((item: any) => ({
        id: String(item.id), applicationId: String(item.applicationId), title: item.title,
        note: item.note, remindAt: item.remindAt, status: item.status, completedAt: item.completedAt,
      }))
      return
    } catch {
      toast.error('加载到期提醒失败')
      return
    }
  }

  async function addReminder(applicationId: string, data: { title: string; note?: string; remindAt: string }) {
    const res = await api.reminders.create(applicationId, data)
    reminders.value.push({ id: String(res.data.id), applicationId: String(res.data.applicationId), title: res.data.title, note: res.data.note, remindAt: res.data.remindAt, status: res.data.status })
    await fetchDueReminders()
    toast.success('提醒已创建')
  }

  async function updateReminder(id: string, data: Partial<Pick<ApplicationReminder, 'status' | 'title' | 'note' | 'remindAt'>>) {
    const res = await api.reminders.update(id, data)
    const index = reminders.value.findIndex(item => item.id === id)
    if (index !== -1) reminders.value[index] = { ...reminders.value[index], ...data, completedAt: res.data.completedAt }
    await fetchDueReminders()
  }

  // --- 数据看板 ---
  async function fetchDashboard() {
    loading.value.dashboard = true
    try {
      const res = await api.tracking.dashboard()
      dashboardData.value = res.data
    } catch (e) {
      toast.error('加载数据看板失败')
    } finally {
      loading.value.dashboard = false
    }
  }

  async function analyzeAnalytics() {
    loading.value.analyticsInsight = true
    try {
      const res = await api.analytics.analyze()
      analyticsInsight.value = res.data
      toast.success('AI 数据分析已生成')
      return res.data
    } catch (e) {
      toast.error((e as ApiError).message || 'AI 数据分析失败')
      throw e
    } finally {
      loading.value.analyticsInsight = false
    }
  }

  // --- 职位 ---
  async function fetchJobs() {
    loading.value.jobs = true
    try {
      const res = await api.jobs.recommend()
      jobs.value = res.data
    } catch (e) {
      toast.error('加载职位推荐失败')
    } finally {
      loading.value.jobs = false
    }
  }

  async function applyToJob(jobId: string, resumeId?: string) {
    try {
      const res = await api.jobs.recordApplication(jobId, resumeId)
      applications.value.unshift(res.data)
      toast.success(`已记录投递 ${res.data.company} - ${res.data.position}`)
      return res.data
    } catch (e) {
      toast.error('记录投递失败')
      throw e
    }
  }

  /** 收藏职位（用户主动收藏，非自动操作） */
  async function favoriteJob(jobId: string) {
    try {
      const res = await api.jobs.favorite(jobId)
      if (res.data.favorited) {
        favoriteJobIds.value.add(res.data.jobId)
        toast.success('已收藏职位')
      } else {
        favoriteJobIds.value.delete(res.data.jobId)
        toast.info('已取消收藏')
      }
      favoriteJobIds.value = new Set(favoriteJobIds.value)
    } catch (e) {
      toast.error('收藏失败')
    }
  }

  /** 加载已收藏的职位 ID 列表 */
  async function fetchFavoriteJobs() {
    try {
      const res = await api.jobs.listFavorites()
      favoriteJobIds.value = new Set(res.data)
    } catch (e) {
      // 静默失败
    }
  }

  // --- 求职信 ---
  async function fetchCoverLetters() {
    loading.value.coverLetters = true
    try {
      const res = await api.coverLetters.list()
      coverLetters.value = res.data
    } catch (e) {
      toast.error('加载求职信失败')
    } finally {
      loading.value.coverLetters = false
    }
  }

  /** AI 生成求职信（基于简历与岗位信息） */
  async function generateCoverLetter(params: {
    resumeId: string
    companyName: string
    position: string
    jobDescription?: string
    tone?: CoverLetter['tone']
  }) {
    loading.value.submitting = true
    try {
      const res = await api.coverLetters.generate(params)
      coverLetters.value.unshift(res.data)
      toast.success('求职信已生成')
      return res.data
    } catch (e) {
      toast.error('生成求职信失败')
      throw e
    } finally {
      loading.value.submitting = false
    }
  }

  /** 更新求职信内容 */
  async function updateCoverLetter(id: string, data: Partial<CoverLetter>) {
    try {
      const res = await api.coverLetters.update(id, data)
      const idx = coverLetters.value.findIndex((c) => c.id === id)
      if (idx !== -1) coverLetters.value[idx] = res.data
      toast.success('求职信已保存')
      return res.data
    } catch (e) {
      toast.error('保存失败')
      throw e
    }
  }

  /** 删除求职信 */
  async function deleteCoverLetter(id: string) {
    try {
      await api.coverLetters.delete(id)
      coverLetters.value = coverLetters.value.filter((c) => c.id !== id)
      toast.success('求职信已删除')
    } catch (e) {
      toast.error('删除失败')
    }
  }

  // --- 简历模板 ---
  async function fetchTemplates() {
    loading.value.templates = true
    try {
      const res = await api.templates.list()
      templates.value = res.data
    } catch (e) {
      toast.error('加载模板失败')
    } finally {
      loading.value.templates = false
    }
  }

  async function applyTemplate(resumeId: string, templateId: string) {
    try {
      const res = await api.templates.applyToResume(resumeId, templateId)
      const idx = resumes.value.findIndex((r) => r.id === resumeId)
      if (idx !== -1) resumes.value[idx] = res.data
      toast.success('模板已应用')
      return res.data
    } catch (e) {
      toast.error('应用模板失败')
      throw e
    }
  }

  // --- 简历版本管理 ---
  let versionRequest = 0
  async function fetchVersions(resumeId: string) {
    const request = ++versionRequest
    resumeVersions.value = []
    loading.value.versions = true
    try {
      const res = await api.versions.list(resumeId)
      if (request === versionRequest) resumeVersions.value = res.data
    } catch (e) {
      toast.error('加载版本失败')
    } finally {
      if (request === versionRequest) loading.value.versions = false
    }
  }

  async function createVersion(resumeId: string, label: string, note?: string) {
    try {
      const res = await api.versions.create(resumeId, label, note)
      resumeVersions.value.unshift(res.data)
      toast.success('版本已保存')
      return res.data
    } catch (e) {
      toast.error('保存版本失败')
      throw e
    }
  }

  async function rollbackVersion(resumeId: string, versionId: string) {
    loading.value.submitting = true
    try {
      const base = resumes.value.find(r => r.id === resumeId)
      if (!base) throw new Error('简历不存在')
      const res = await api.versions.rollback(base, versionId)
      const idx = resumes.value.findIndex((r) => r.id === resumeId)
      if (idx !== -1) resumes.value[idx] = res.data
      if (currentResume.value?.id === resumeId) currentResume.value = res.data
      await fetchVersions(resumeId)
      toast.success('已恢复，原内容已保存为新快照')
      return res.data
    } catch (e) {
      toast.error(e instanceof Error && !(e instanceof DOMException) ? e.message : '恢复失败，请检查本地存储空间')
      throw e
    } finally {
      loading.value.submitting = false
    }
  }

  async function deleteVersion(versionId: string) {
    try {
      await api.versions.delete(versionId)
      resumeVersions.value = resumeVersions.value.filter((v) => v.id !== versionId)
      toast.success('版本已删除')
    } catch (e) {
      toast.error('删除失败')
    }
  }

  // --- ATS 兼容性检测 ---
  async function runATSCheck(resumeId: string) {
    loading.value.ats = true
    try {
      const res = await api.ats.check(resumeId)
      atsResult.value = res.data
      toast.success('ATS 检测完成')
      return res.data
    } catch (e) {
      toast.error('ATS 检测失败')
      throw e
    } finally {
      loading.value.ats = false
    }
  }

  async function fetchATSResult(resumeId: string) {
    try {
      const res = await api.ats.getResult(resumeId)
      atsResult.value = res.data
    } catch (e) {
      // 静默失败
    }
  }

  // --- 数据导入导出 ---
  async function exportAllData(includeSecrets = false) {
    try {
      const res = await api.data.exportAll({ includeSecrets })
      const blob = new Blob([JSON.stringify(res.data, null, 2)], { type: 'application/json' })
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = `resumepro-backup-${new Date().toISOString().slice(0, 10)}.json`
      document.body.appendChild(link)
      link.click()
      document.body.removeChild(link)
      URL.revokeObjectURL(url)
      toast.success('数据已导出')
    } catch (e) {
      toast.error('导出失败')
    }
  }

  async function previewImport(file: File) {
    const data = JSON.parse(await file.text())
    const preview = await api.data.previewImport(data)
    return { data, preview: preview.data }
  }

  async function compressSection(section: string, content: string, instruction?: string) {
    try {
      if (!currentResume.value) throw new ApiError(1004, '请先选择一份简历')
      const res = await api.ai.compressSection(currentResume.value.id, section, content, instruction)
      toast.success('精简完成')
      return res.data.compressed
    } catch (e) {
      toast.error('精简失败')
      throw e
    }
  }

  async function importAllData(data: Record<string, unknown>, includeSecrets: boolean, expected: Record<string, string | null>) {
    const res = await api.data.importAll(data, { includeSecrets, expected })
    toast.success(`已导入 ${res.data.imported} 项数据，页面将刷新`)
    window.location.reload()
  }

  async function exportResumeMasked(resumeId: string) {
    try {
      const res = await api.data.exportResumeMasked(resumeId)
      const blob = new Blob([JSON.stringify(res.data, null, 2)], { type: 'application/json' })
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = `resume-masked-${res.data.title}.json`
      document.body.appendChild(link)
      link.click()
      document.body.removeChild(link)
      URL.revokeObjectURL(url)
      toast.success('已导出脱敏简历')
    } catch (e) {
      toast.error('导出失败')
    }
  }

  // --- 简历定制化引擎 ---
  async function fetchCustomizations() {
    loading.value.customization = true
    try {
      const res = await api.customization.list()
      customizations.value = res.data
    } catch (e) {
      toast.error('加载定制化记录失败')
    } finally {
      loading.value.customization = false
    }
  }

  async function generateCustomization(sourceResumeId: string, targetCompany: string, targetPosition: string, jobDescription: string, mode: 'local' | 'ai', jobId?: string) {
    loading.value.submitting = true
    try {
      const res = await api.customization.generate(sourceResumeId, targetCompany, targetPosition, jobDescription, mode, jobId)
      customizations.value.unshift(res.data)
      toast.success('定制化简历已生成')
      return res.data
    } catch (e) {
      toast.error('生成失败')
      throw e
    } finally {
      loading.value.submitting = false
    }
  }

  async function deleteCustomization(id: string) {
    try {
      await api.customization.delete(id)
      customizations.value = customizations.value.filter((c) => c.id !== id)
      toast.success('已删除')
    } catch (e) {
      toast.error('删除失败')
    }
  }

  async function applyCustomizationAsResume(customizationId: string, title: string, summary: string) {
    loading.value.submitting = true
    try {
      const res = await api.customization.applyAsResume(customizationId, title, summary)
      const item = customizations.value.find(row => row.id === customizationId)
      if (item) item.appliedResumeId = res.data.id
      resumes.value.unshift(res.data)
      toast.success('已保存为新简历')
      return res.data
    } catch (e) {
      toast.error('应用失败')
      throw e
    } finally {
      loading.value.submitting = false
    }
  }

  async function createApplicationFromCustomization(customizationId: string, channel = 'manual') {
    try {
      const res = await api.customization.createApplication(customizationId, channel)
      applications.value.unshift(res.data)
      await fetchResumes()
      await fetchCustomizations()
      await fetchDashboard()
      toast.success('已创建待投递记录')
      return res.data
    } catch (e) {
      toast.error((e as ApiError).message || '创建投递记录失败')
      throw e
    }
  }

  // --- 简历 A/B 测试 ---
  async function fetchABTests() {
    loading.value.abTest = true
    try {
      const res = await api.abTest.list()
      abTests.value = res.data
    } catch (e) {
      toast.error('加载 A/B 测试失败')
    } finally {
      loading.value.abTest = false
    }
  }

  async function createABTest(data: Partial<ABTestVariant>) {
    try {
      const res = await api.abTest.create(data)
      abTests.value.unshift(res.data)
      toast.success('A/B 测试已创建')
      return res.data
    } catch (e) {
      toast.error('创建失败')
      throw e
    }
  }

  async function recordABTestResult(id: string, variant: 'A' | 'B', event: 'sent' | 'viewed' | 'interviewed' | 'offered') {
    try {
      const res = await api.abTest.recordResult(id, variant, event)
      const idx = abTests.value.findIndex((t) => t.id === id)
      if (idx !== -1) abTests.value[idx] = res.data
    } catch (e) {
      toast.error('记录失败')
    }
  }

  async function syncABTestFromApplications(id: string) {
    try {
      const res = await api.abTest.syncFromApplications(id)
      const idx = abTests.value.findIndex((test) => test.id === id)
      if (idx !== -1) abTests.value[idx] = res.data
      toast.success('已按投递记录同步 A/B 数据')
      return res.data
    } catch (e) {
      toast.error((e as ApiError).message || '同步 A/B 数据失败')
      throw e
    }
  }

  async function deleteABTest(id: string) {
    try {
      await api.abTest.delete(id)
      abTests.value = abTests.value.filter((t) => t.id !== id)
      toast.success('已删除')
    } catch (e) {
      toast.error('删除失败')
    }
  }

  // --- 面试复盘 ---
  async function fetchInterviewReviews() {
    loading.value.review = true
    try {
      const res = await api.review.list()
      interviewReviews.value = res.data
    } catch (e) {
      toast.error('加载复盘记录失败')
    } finally {
      loading.value.review = false
    }
  }

  async function createInterviewReview(data: Partial<InterviewReview>) {
    loading.value.submitting = true
    try {
      const res = await api.review.create(data)
      interviewReviews.value.unshift(res.data)
      toast.success('复盘记录已保存')
      return res.data
    } catch (e) {
      toast.error('保存失败')
      throw e
    } finally {
      loading.value.submitting = false
    }
  }

  async function updateInterviewReview(id: string, data: Partial<InterviewReview>) {
    try {
      const res = await api.review.update(id, data)
      const idx = interviewReviews.value.findIndex((r) => r.id === id)
      if (idx !== -1) interviewReviews.value[idx] = res.data
      return res.data
    } catch (e) {
      toast.error('更新失败')
    }
  }

  async function updatePractice(id: string, key: string, state: { done: boolean; due: string }) {
    try {
      const updated = await api.review.practice(id, key, state)
      const index = interviewReviews.value.findIndex(item => item.id === id)
      if (index !== -1) interviewReviews.value[index] = updated
      return true
    } catch {
      toast.error('未能保存练习进度，请检查存储空间或刷新复盘')
      return false
    }
  }

  async function deleteInterviewReview(id: string) {
    try {
      await api.review.delete(id)
      interviewReviews.value = interviewReviews.value.filter((r) => r.id !== id)
      toast.success('已删除')
    } catch (e) {
      toast.error('删除失败')
    }
  }

  async function analyzeInterviewReview(reviewId: string) {
    try {
      const res = await api.review.analyze(reviewId)
      return res.data
    } catch (e) {
      toast.error('分析失败')
      return { strengths: [], weaknesses: [], suggestions: [], missedPoints: [] }
    }
  }

  // --- 模型配置（个人版） ---
  async function fetchModelConfig() {
    loading.value.modelConfig = true
    try {
      const res = await api.modelConfig.get()
      modelConfig.value = res.data
    } catch (e) {
      toast.error('加载模型配置失败')
    } finally {
      loading.value.modelConfig = false
    }
  }

  async function updateModelConfig(config: Partial<ModelConfig>) {
    try {
      await api.modelConfig.update(config)
      modelConfig.value = { ...(modelConfig.value || {}), ...config } as ModelConfig
      toast.success('模型配置已保存')
    } catch (e) {
      toast.error((e as Error).message || '保存配置失败')
      throw e
    }
  }

  async function testModelConnection() {
    try {
      const res = await api.modelConfig.test()
      toast.success(`连接成功 · 延迟 ${res.data.latency}ms`)
      return res.data
    } catch (e) {
      toast.error((e as ApiError).message || '连接测试失败')
      throw e
    }
  }

  /** 根据 API Key 和 baseUrl 自动获取可用模型列表 */
  async function fetchModels(baseUrl: string, apiKey: string, provider: string) {
    loading.value.fetchModels = true
    try {
      const res = await api.modelConfig.listModels(baseUrl, apiKey, provider)
      availableModels.value = res.data
      toast.success(`获取成功 · 共 ${res.data.length} 个可用模型`)
      return res.data
    } catch (e) {
      availableModels.value = []
      toast.error((e as ApiError).message || '获取模型列表失败')
      throw e
    } finally {
      loading.value.fetchModels = false
    }
  }

  // --- 对话式 AI ---
  async function sendChatMessage(input: string, resumeId?: string) {
    if (!input.trim()) return
    const userMsg: ChatMessage = { role: 'user', content: input, timestamp: new Date().toISOString() }
    chatMessages.value.push(userMsg)
    chatLoading.value = true
    const assistantMsg: ChatMessage = { role: 'assistant', content: '', timestamp: new Date().toISOString() }
    chatMessages.value.push(assistantMsg)
    chatAbortController = new AbortController()
    try {
      await api.ai.streamChat(input, resumeId, chatConversationId.value, (event, data) => {
        if (event === 'meta' && data.conversationId != null) {
          chatConversationId.value = String(data.conversationId)
        } else if (event === 'delta') {
          assistantMsg.content += String(data.content || '')
        } else if (event === 'error') {
          throw new ApiError(3002, String(data.message || 'AI 对话失败'))
        }
      }, chatAbortController.signal)
      return assistantMsg.content
    } catch (e) {
      chatMessages.value = chatMessages.value.filter((message) => message !== assistantMsg || message.content)
      toast.error((e as ApiError).message || 'AI 回复失败')
      throw e
    } finally {
      chatLoading.value = false
      chatAbortController = null
    }
  }

  function cancelChatResponse() {
    chatAbortController?.abort()
  }

  function loadChatHistory() {
    const history = getItem<Array<{ role: 'user' | 'assistant'; content: string }>>(STORAGE_KEYS.chatHistory, [])
    const baseTime = Date.now() - history.length * 1000
    chatMessages.value = history.map((message, index) => ({
      role: message.role,
      content: message.content,
      timestamp: new Date(baseTime + index * 1000).toISOString(),
    }))
  }

  function clearChatMessages() {
    chatAbortController?.abort()
    chatMessages.value = []
    chatConversationId.value = null
    setItem(STORAGE_KEYS.chatHistory, [])
  }

  // --- 一键生成简历 ---
  async function generateResume(input: {
    name: string
    targetPosition: string
    jd?: string
    existingSkills?: string[]
    existingExperience?: string
    resumeFacts?: ResumeContent
  }) {
    loading.value.submitting = true
    try {
      const res = await api.ai.generateResume(input)
      const created = await api.resumes.create({
        title: `${input.name.trim() || '未命名'}-${input.targetPosition.trim() || '简历'}`,
        content: res.data,
        targetIndustry: '',
        targetPosition: input.targetPosition,
        templateId: 'tpl_modern_01',
        source: 'ai_generated',
      })
      const newResume = created.data
      resumes.value.unshift(newResume)
      currentResume.value = newResume
      toast.success('简历生成成功')
      return newResume
    } catch (e) {
      toast.error((e as ApiError).message || '生成简历失败')
      throw e
    } finally {
      loading.value.submitting = false
    }
  }

  // --- 上传 PDF 简历 ---
  async function uploadPdfResume(file: File) {
    loading.value.submitting = true
    try {
      const res = await api.ai.uploadPdf(file)
      resumes.value.unshift(res.data)
      return res.data
    } catch (e) {
      toast.error((e as ApiError).message || 'PDF 解析失败')
      throw e
    } finally {
      loading.value.submitting = false
    }
  }

  // --- 导出 PDF ---
  async function exportResumePdf(resumeId: string) {
    try {
      return exportResume(resumeId)
    } catch (e) {
      toast.error((e as ApiError).message || '导出失败')
      throw e
    }
  }

  // --- API 密钥（个人版） ---
  async function fetchApiKeys() {
    loading.value.apiKeys = true
    try {
      const res = await api.apiKeys.list()
      apiKeys.value = res.data
    } catch (e) {
      toast.error('加载 API 密钥失败')
    } finally {
      loading.value.apiKeys = false
    }
  }

  async function addApiKey(provider: string, key: string) {
    try {
      const res = await api.apiKeys.add(provider, key)
      apiKeys.value.push(res.data)
      toast.success('密钥添加成功')
      return res.data
    } catch (e) {
      toast.error((e as ApiError).message || '添加密钥失败')
      throw e
    }
  }

  async function deleteApiKey(id: string) {
    try {
      await api.apiKeys.delete(id)
      apiKeys.value = apiKeys.value.filter((k) => k.id !== id)
      toast.success('密钥已删除')
    } catch (e) {
      toast.error('删除失败')
    }
  }

  async function setDefaultKey(id: string) {
    try {
      await api.apiKeys.setDefault(id)
      apiKeys.value.forEach((k) => (k.isDefault = k.id === id))
      toast.success('已设为默认密钥')
    } catch (e) {
      toast.error('设置失败')
    }
  }

  async function testApiKey(id: string) {
    try {
      const res = await api.apiKeys.test(id)
      if (res.data.valid) {
        toast.success('密钥有效，连接正常')
      } else {
        toast.error('密钥测试失败，请检查模型配置中的 API Key')
      }
      return res.data
    } catch (e) {
      toast.error('密钥测试失败')
      throw e
    }
  }

  // --- 初始化 ---
  async function init() {
    initSampleData()
    userInfo.value = { id: 'local', name: '本地用户', edition: 'personal' }
    restoreLastSuggestionUndo()
    loadChatHistory()
    void api.data.createAutoBackup().catch(() => {})

    // 并行加载个人版数据（个别接口失败不影响整体）
    const tasks: Promise<void>[] = [
      fetchResumes().catch(() => {}),
      fetchApplications().catch(() => {}),
      fetchReminders().catch(() => {}),
      fetchDueReminders().catch(() => {}),
      fetchDashboard().catch(() => {}),
      fetchJobs().catch(() => {}),
      fetchFavoriteJobs().catch(() => {}),
      fetchCoverLetters().catch(() => {}),
      fetchTemplates().catch(() => {}),
      fetchModelConfig().catch(() => {}),
      fetchApiKeys().catch(() => {}),
      fetchCustomizations().catch(() => {}),
      fetchABTests().catch(() => {}),
      fetchInterviewReviews().catch(() => {}),
    ]
    await Promise.all(tasks)
  }

  function restoreLastSuggestionUndo() {
    lastSuggestionUndo.value = getItem(STORAGE_KEYS.suggestionUndo, null)
  }

  return {
    // state
    resumes, currentResume, analysis, applications, reminders, dueReminders, jobs, favoriteJobIds,
    coverLetters, templates, resumeVersions, lastSuggestionUndo, atsResult,
    customizations, abTests, interviewReviews,
    modelConfig, apiKeys, dashboardData, analyticsInsight, loading, error,
    userInfo,
    // computed
    resumeCount, applicationCount, interviewingCount, offerCount, isModelConfigured,
    applicationsByStatus,
    // resume actions
    fetchResumes, fetchResumeById, setCurrentResume,
    uploadResume, createResume, createQuickResume, updateResume, deleteResume, exportResume,
    // ai actions
    startAnalysis, applySuggestion, undoLastSuggestion, restoreLastSuggestionUndo, ignoreSuggestion, applyAllSuggestions,
    rewriteSection, expandSection, compressSection, expandQuickProject,
    // tracking actions
    fetchApplications, addApplication, scheduleInterview, editApplication, updateApplicationStatus, deleteApplication,
    fetchReminders, fetchDueReminders, addReminder, updateReminder,
    fetchDashboard, analyzeAnalytics,
    // jobs actions
    fetchJobs, applyToJob, favoriteJob, fetchFavoriteJobs,
    // cover letter actions
    fetchCoverLetters, generateCoverLetter, updateCoverLetter, deleteCoverLetter,
    // template actions
    fetchTemplates, applyTemplate,
    // version actions
    fetchVersions, createVersion, rollbackVersion, deleteVersion, applyFieldEdit,
    // ats actions
    runATSCheck, fetchATSResult,
    // data import/export actions
    exportAllData, previewImport, importAllData, exportResumeMasked,
    // customization actions
    fetchCustomizations, generateCustomization, deleteCustomization, applyCustomizationAsResume, createApplicationFromCustomization,
    // ab test actions
    fetchABTests, createABTest, recordABTestResult, syncABTestFromApplications, deleteABTest,
    // interview review actions
    fetchInterviewReviews, createInterviewReview, updateInterviewReview, updatePractice, deleteInterviewReview, analyzeInterviewReview,
    // model config actions
    fetchModelConfig, updateModelConfig, testModelConnection, fetchModels,
    // 对话式 AI
    chatMessages, chatLoading, chatConversationId, sendChatMessage, cancelChatResponse, loadChatHistory, clearChatMessages,
    // AI 生成 / PDF
    generateResume, uploadPdfResume, exportResumePdf,
    // model config state
    availableModels,
    // api keys actions
    fetchApiKeys, addApiKey, deleteApiKey, setDefaultKey, testApiKey,
    // init
    init,
  }
})
