/**
 * 本地存储数据库层
 * 基于 localStorage 实现的简单数据存储，无需后端服务
 * 包含预置示例数据初始化，用户克隆后即可体验完整功能
 */
import type {
  Resume, Application, JobListing, ModelConfig, ApiKey, ApplicationStatus,
} from '@/types'
import { applicationStats, reached, wasSubmitted } from '@/utils/analyticsContext'
import { CURRENT_LOCAL_SCHEMA_VERSION, migrateLocalData } from '@/utils/localDataMaintenance'

// ========== 存储键名 ==========
export const STORAGE_KEYS = {
  resumes: 'resumepro_resumes',
  currentResumeId: 'resumepro_current_resume_id',
  applications: 'resumepro_applications',
  reminders: 'resumepro_reminders',
  jobs: 'resumepro_jobs',
  favoriteJobs: 'resumepro_favorite_jobs',
  coverLetters: 'resumepro_cover_letters',
  resumeVersions: 'resumepro_resume_versions',
  atsResults: 'resumepro_ats_results',
  customTemplates: 'resumepro_custom_templates',
  modelConfig: 'resumepro_model_config',
  encryptedModelSecret: 'resumepro_encrypted_model_secret',
  suggestionUndo: 'resumepro_suggestion_undo',
  aiAudit: 'resumepro_ai_audit',
  chatHistory: 'resumepro_chat_history',
  workspaceDrafts: 'resumepro_workspace_drafts',
  autoBackups: 'resumepro_auto_backups',
  apiKeys: 'resumepro_api_keys',
  customizations: 'resumepro_customizations',
  abTests: 'resumepro_ab_tests',
  interviewReviews: 'resumepro_interview_reviews',
  schemaVersion: 'resumepro_schema_version',
  initialized: 'resumepro_initialized',
} as const

// ========== 基础工具 ==========

/** 生成唯一 ID */
export function genId(): string {
  return Date.now().toString(36) + Math.random().toString(36).slice(2, 8)
}

/** 读取数据（带默认值） */
export function getItem<T>(key: string, defaultValue: T): T {
  const raw = localStorage.getItem(key)
  if (raw == null) return defaultValue
  try {
    return JSON.parse(raw) as T
  } catch {
    return defaultValue
  }
}

/** 保存数据 */
export function setItem(key: string, value: unknown): void {
  localStorage.setItem(key, JSON.stringify(value))
}

/** Upgrade localStorage values in place while preserving unknown user data. */
export function migrateStoredData(): string[] {
  const fromVersion = Number(localStorage.getItem(STORAGE_KEYS.schemaVersion) || 0)
  if (fromVersion >= CURRENT_LOCAL_SCHEMA_VERSION) return []
  const values: Record<string, string> = {}
  for (let index = 0; index < localStorage.length; index++) {
    const key = localStorage.key(index)
    if (!key?.startsWith('resumepro_')) continue
    const value = localStorage.getItem(key)
    if (value != null) values[key] = value
  }
  const migrated = migrateLocalData(values, fromVersion)
  Object.entries(migrated.values).forEach(([key, value]) => localStorage.setItem(key, value))
  localStorage.setItem(STORAGE_KEYS.schemaVersion, String(migrated.version))
  return migrated.changes
}

/** 删除数据 */
export function removeItem(key: string): void {
  localStorage.removeItem(key)
}

/** 模拟网络延迟，让 UI 有真实的加载感 */
export function delay(ms = 100): Promise<void> {
  return new Promise((r) => setTimeout(r, ms))
}

// ========== 预置示例数据 ==========

/** 生成示例简历数据（已移除硬编码示例，返回空数组，由用户自行创建） */
function buildSampleResumes(): Resume[] {
  return []
}

/** 生成示例投递记录（已移除硬编码示例，返回空数组，由用户自行添加） */
function buildSampleApplications(): Application[] {
  return []
}

/** 生成示例职位列表（已移除硬编码示例，返回空数组，由用户自行搜索/收藏） */
function buildSampleJobs(): JobListing[] {
  return []
}

/** 生成默认模型配置 */
function buildSampleModelConfig(): ModelConfig {
  return {
    provider: 'openai',
    modelName: 'gpt-4o',
    fallbackModel: 'gpt-4o-mini',
    temperature: 0.7,
    maxTokens: 2000,
    topP: 0.9,
    frequencyPenalty: 0,
    streamOutput: true,
    contextMemory: true,
    memoryRounds: 3,
    autoRetry: true,
    retryCount: 2,
    systemPrompt: '你是一位资深简历优化顾问，擅长根据岗位需求优化简历内容，提供具体、可执行的建议。',
    customEndpoint: null,
    apiKey: '',
    baseUrl: 'https://api.openai.com/v1',
  }
}

function buildSampleApiKeys(): ApiKey[] {
  return []
}

/** 生成示例 API 密钥（已移除硬编码示例与假余额，返回空数组，由用户自行添加） */
/**
 * 初始化示例数据
 * 仅在 localStorage 中没有数据时写入，避免覆盖用户已有数据
 */
export function initSampleData(): void {
  migrateStoredData()
  // Remove records created by the old PDF-as-text importer before exposing them.
  const resumes = getItem<any[]>(STORAGE_KEYS.resumes, [])
  const cleanedResumes = resumes.filter((resume) => !String(resume?.content?.basicInfo?.name || '').trim().startsWith('%PDF-'))
  if (cleanedResumes.length !== resumes.length) setItem(STORAGE_KEYS.resumes, cleanedResumes)
  if (localStorage.getItem(STORAGE_KEYS.initialized) === 'true') {
    return
  }
  if (!localStorage.getItem(STORAGE_KEYS.resumes)) setItem(STORAGE_KEYS.resumes, buildSampleResumes())
  if (!localStorage.getItem(STORAGE_KEYS.applications)) setItem(STORAGE_KEYS.applications, buildSampleApplications())
  if (!localStorage.getItem(STORAGE_KEYS.jobs)) setItem(STORAGE_KEYS.jobs, buildSampleJobs())
  if (!localStorage.getItem(STORAGE_KEYS.modelConfig)) setItem(STORAGE_KEYS.modelConfig, buildSampleModelConfig())
  if (!localStorage.getItem(STORAGE_KEYS.apiKeys)) setItem(STORAGE_KEYS.apiKeys, buildSampleApiKeys())
  localStorage.setItem(STORAGE_KEYS.initialized, 'true')
}

/**
 * 重置为示例数据
 * 清除所有本地数据并重新写入示例数据
 */
export function resetSampleData(): void {
  Object.values(STORAGE_KEYS).forEach((key) => localStorage.removeItem(key))
  initSampleData()
}

// ========== 仪表盘数据动态计算 ==========

/** 根据投递记录动态计算仪表盘数据 */
export function computeDashboard(applications: Application[]): any {
  const submitted = applications.filter(wasSubmitted)
  const { sent: totalApplications, interviewed: totalInterviews, offered: totalOffers } = applicationStats(submitted)

  const interviewRate = totalApplications > 0 ? totalInterviews / totalApplications : 0
  const offerRate = totalApplications > 0 ? totalOffers / totalApplications : 0

  // 状态分布
  const statusMap = new Map<ApplicationStatus, number>()
  applications.forEach((a) => {
    statusMap.set(a.currentStatus, (statusMap.get(a.currentStatus) || 0) + 1)
  })
  const statusDistribution = Array.from(statusMap.entries()).map(([status, count]) => ({
    status,
    count,
  }))

  // 渠道效果
  const channelMap = new Map<string, { count: number; interviews: number; offers: number }>()
  submitted.forEach((a) => {
    const cur = channelMap.get(a.channel) || { count: 0, interviews: 0, offers: 0 }
    cur.count += 1
    if (reached(a, 'interviewing', 'offer')) cur.interviews += 1
    if (reached(a, 'offer')) cur.offers += 1
    channelMap.set(a.channel, cur)
  })
  const channelEffectiveness = Array.from(channelMap.entries()).map(([channel, v]) => ({
    channel,
    count: v.count,
    interviews: v.interviews,
    offers: v.offers,
  }))

  // 周趋势（近 5 周）
  const weeklyTrend = buildWeeklyTrend(submitted)

  return {
    summary: {
      totalApplications,
      totalInterviews,
      totalOffers,
      conversionRate: {
        interviewRate,
        offerRate,
      },
    },
    statusDistribution,
    channelEffectiveness,
    weeklyTrend,
  }
}

/** 计算近 5 周的投递趋势 */
function buildWeeklyTrend(applications: Application[]): { week: string; count: number }[] {
  const now = new Date()
  const weeks: { week: string; count: number; start: Date; end: Date }[] = []
  for (let i = 4; i >= 0; i--) {
    const end = new Date(now)
    end.setDate(end.getDate() - i * 7)
    end.setHours(23, 59, 59, 999)
    const start = new Date(end)
    start.setHours(0, 0, 0, 0)
    start.setDate(start.getDate() - 6)
    const label = `${start.getMonth() + 1}/${start.getDate()}-${end.getMonth() + 1}/${end.getDate()}`
    weeks.push({ week: label, count: 0, start, end })
  }
  applications.forEach((a) => {
    const d = new Date(a.appliedDate.length === 10 ? `${a.appliedDate}T00:00:00` : a.appliedDate)
    for (const w of weeks) {
      if (d >= w.start && d <= w.end) {
        w.count += 1
        break
      }
    }
  })
  return weeks.map(({ week, count }) => ({ week, count }))
}
