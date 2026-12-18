// 简历相关类型
export interface Resume {
  id: string
  title: string
  content: ResumeContent
  targetIndustry: string
  targetPosition: string
  templateId: string
  overallScore: number
  source: 'upload' | 'qa_created' | 'ai_generated'
  updatedAt: string
}

export interface ResumeContent {
  basicInfo: {
    name: string
    phone: string
    email: string
    location: string
    summary: string
    links?: string[]
  }
  education: EducationItem[]
  experience: ExperienceItem[]
  projects: ProjectItem[]
  skills: {
    technical: string[]
    soft: string[]
  }
  certifications?: string[]
  languages?: string[]
  sectionOrder?: ResumeSectionKey[]
}

export type ResumeSectionKey = 'education' | 'experience' | 'projects' | 'skills'

export interface EducationItem {
  school: string
  major: string
  degree: string
  startDate: string
  endDate: string
  gpa?: string
  courses?: string[]
  honors?: string
}

export interface ExperienceItem {
  company: string
  position: string
  startDate: string
  endDate: string
  bullets: string[]
  department?: string
  location?: string
}

export interface ProjectItem {
  name: string
  role: string
  description: string
  result: string
  techStack?: string[]
  link?: string
}

export interface QuickResumeInput {
  title: string
  targetIndustry: string
  targetPosition: string
  content: ResumeContent
}

// AI 分析相关
export interface AnalysisResult {
  overallScore: number
  dimensions: {
    completeness: DimensionScore
    expression: DimensionScore
    keywords: DimensionScore
    format: DimensionScore
  }
  suggestions: Suggestion[]
  keywordMatch: {
    matched: string[]
    missing: string[]
    matchRate: number
  }
}

export interface DimensionScore {
  score: number
  issues: string[]
}

export interface Suggestion {
  id: string
  type: 'grammar' | 'vocabulary' | 'structure' | 'quantify' | 'keyword'
  section: string
  original: string
  suggested: string
  reason: string
  severity: 'high' | 'medium' | 'low'
  applied: boolean
}

export type SuggestionField = 'summary' | 'technicalSkills' | 'experienceBullets' | 'projectDescription' | 'projectResult' | 'email'

export interface SuggestionFieldDraft {
  field: SuggestionField
  label: string
  value: string | string[]
}

// 投递追踪
export type ApplicationStatus =
  | 'pending' | 'applied' | 'viewed' | 'interviewing' | 'offer' | 'rejected' | 'expired'

export interface InterviewRound {
  interviewDate: string
  interviewDetails?: { format: 'onsite' | 'video' | 'phone'; location: string; notes: string }
}

export interface Application {
  id: string
  company: string
  position: string
  category: string
  location: string
  salaryRange: string
  appliedDate: string
  channel: string
  jobUrl?: string
  jobDescription?: string
  resumeId?: string
  submittedResume?: Resume
  submittedAt?: string
  jobId?: string
  customizationId?: string
  currentStatus: ApplicationStatus
  matchScore?: number
  contactName?: string
  contactInfo?: string
  interviewDate?: string
  interviewDetails?: InterviewRound['interviewDetails']
  interviewRounds?: InterviewRound[]
  notes?: string
  statusHistory: StatusHistoryItem[]
}

export interface StatusHistoryItem {
  fromStatus: string | null
  toStatus: ApplicationStatus
  changeSource: 'manual' | 'email' | 'poll' | 'extension'
  note?: string
  changedAt: string
}

export interface ApplicationReminder {
  id: string
  applicationId: string
  title: string
  note?: string
  remindAt: string
  status: 'pending' | 'completed' | 'cancelled'
  completedAt?: string
}

// 职位
export interface JobListing {
  id: string
  platform: string
  company: string
  position: string
  category: string
  location: string
  salaryMin: number
  salaryMax: number
  salaryText?: string
  experienceReq: string
  educationReq: string
  companySize: string
  companyStage: string
  jobDescription: string
  jobUrl: string
  hrActive: boolean
  publishedAt: string
  matchScore: number
  matchedSkills: string[]
  missingSkills: string[]
}

// 模型配置
export interface ModelConfig {
  provider: 'openai' | 'anthropic' | 'qwen' | 'deepseek' | 'zhipu' | 'moonshot' | 'custom'
  modelName: string
  fallbackModel: string
  temperature: number
  maxTokens: number
  topP: number
  frequencyPenalty: number
  streamOutput: boolean
  contextMemory: boolean
  memoryRounds: number
  autoRetry: boolean
  retryCount: number
  systemPrompt: string
  customEndpoint: string | null
  apiKey: string
  baseUrl: string
}

export interface ApiKey {
  id: string
  provider: string
  keyFingerprint: string
  isDefault: boolean
  lastUsedAt: string | null
  balanceEstimate: number | null
  status: 'active' | 'revoked'
  createdAt: string
}

export interface AnalyticsInsight {
  overview: string
  insights: string[]
  actions: string[]
  dataQuality: string[]
  generatedAt: string
}

// API 密钥
// 看板列定义
export interface KanbanColumn {
  status: ApplicationStatus
  title: string
  color: string
  applications: Application[]
}

// 求职信
export interface CoverLetter {
  id: string
  title: string
  resumeId?: string
  companyName: string
  position: string
  jobDescription?: string
  content: string
  tone: 'professional' | 'enthusiastic' | 'concise' | 'creative'
  createdAt: string
  updatedAt: string
}

// 简历模板
export interface ResumeTemplate {
  id: string
  name: string
  description: string
  category: 'tech' | 'business' | 'creative' | 'academic' | 'minimal'
  thumbnail?: string
  config: {
    primaryColor: string
    fontFamily: string
    layout: 'single-column'
    headerStyle: 'centered' | 'left' | 'banner'
    showPhoto: boolean
    showSkillsBar: boolean
  }
  isBuiltIn: boolean
  isPremium?: boolean
  price?: number
  author?: string
  downloads?: number
  rating?: number
  createdAt: string
}

// 简历版本快照
export interface ResumeVersion {
  id: string
  resumeId: string
  versionLabel: string
  content: ResumeContent
  overallScore: number
  createdAt: string
  note?: string
}

// ATS 兼容性检测结果
export interface ATSCheckResult {
  resumeId: string
  overallScore: number
  issues: ATSIssue[]
  passedChecks: string[]
  textExtractRate: number
  keywordDensity: { keyword: string; count: number }[]
  checkedAt: string
}

export interface ATSIssue {
  type: 'format' | 'keyword' | 'structure' | 'content' | 'encoding'
  severity: 'high' | 'medium' | 'low'
  message: string
  suggestion: string
  section?: string
}

// ========== 简历定制化引擎 ==========
export interface KeywordAction {
  keyword: string
  decision: 'add_evidence' | 'not_applicable' | 'defer'
  evidence?: string
  updatedAt: string
}

export interface ResumeCustomization {
  keywordActions?: KeywordAction[]
  jobId?: string
  mode?: 'local' | 'ai'
  originalSummary?: string
  id: string
  sourceResumeId: string
  targetCompany: string
  targetPosition: string
  jobDescription: string
  customizedContent: ResumeContent
  customizedSummary: string
  coverLetter?: string
  matchedKeywords: string[]
  missingKeywords: string[]
  matchScore: number
  appliedResumeId?: string
  createdAt: string
}

// ========== 简历 A/B 测试 ==========
export interface ABTestVariant {
  id: string
  testName: string
  baseResumeId: string
  variantA: {
    resumeId: string
    label: string
    changes: string
  }
  variantB: {
    resumeId: string
    label: string
    changes: string
  }
  status: 'running' | 'completed' | 'paused'
  stats: {
    a: { sent: number; viewed: number; interviewed: number; offered: number }
    b: { sent: number; viewed: number; interviewed: number; offered: number }
  }
  winner?: 'A' | 'B' | 'inconclusive'
  lastSyncedAt?: string
  createdAt: string
  endedAt?: string
}

// ========== 面试复盘 ==========
export interface InterviewReview {
  id: string
  applicationId?: string
  company: string
  position: string
  interviewDate: string
  round: number
  roundName: string
  interviewer?: string
  interviewType: 'technical' | 'behavioral' | 'hr' | 'manager' | 'boss'
  questions: InterviewReviewQuestion[]
  overallRating: number
  selfReflection: string
  improvementNotes: string
  practice?: Record<string, { done: boolean; due: string }>
  outcome?: 'passed' | 'failed' | 'pending'
  createdAt: string
}

export interface InterviewReviewQuestion {
  id: string
  question: string
  myAnswer: string
  interviewerReaction?: 'positive' | 'neutral' | 'negative'
  selfScore: number
  tags: string[]
  improvement?: string
}
