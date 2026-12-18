import { genId, getItem, setItem, STORAGE_KEYS } from '@/api/localDb'
import type { JobListing } from '@/types'

const EXTENSION_PAIRING_KEY = 'resumepro_extension_pairing'
const TRACKING_PARAMETERS = /^(utm_[^=]+|spm|from|source|ref|referer|track|tracking)$/i

export interface ExtensionJobDraft {
  source: 'extension'
  sourcePlatform: string
  sourceUrl: string
  normalizedJobUrl: string
  company: string
  position: string
  location?: string
  salaryText?: string
  experienceText?: string
  educationText?: string
  jobDescription?: string
  notes?: string
  capturedAt: string
}

interface ExtensionPairing {
  code: string
  expiresAt: string
}

export interface ExtensionSaveRequest {
  pairingCode: string
  draft: ExtensionJobDraft
  userConfirmedAt: string
  action: 'save_favorite'
  idempotencyKey: string
}

export interface ExtensionSaveResult {
  id: string
  created: boolean
  duplicateOfId?: string
}

export function normalizeExtensionJobUrl(value: string): string {
  try {
    const url = new URL(value)
    url.hash = ''
    for (const key of [...url.searchParams.keys()]) {
      if (TRACKING_PARAMETERS.test(key)) url.searchParams.delete(key)
    }
    url.pathname = url.pathname.replace(/\/+$/, '') || '/'
    return url.toString()
  } catch {
    return value.trim()
  }
}

export function generateExtensionPairingCode(): ExtensionPairing {
  const code = Array.from({ length: 8 }, () => Math.floor(Math.random() * 36).toString(36)).join('').toUpperCase()
  const pairing = { code, expiresAt: new Date(Date.now() + 10 * 60 * 1000).toISOString() }
  setItem(EXTENSION_PAIRING_KEY, pairing)
  return pairing
}

export function validateExtensionPairingCode(code: string): boolean {
  const pairing = getItem<ExtensionPairing | null>(EXTENSION_PAIRING_KEY, null)
  return Boolean(pairing && pairing.code === code && new Date(pairing.expiresAt).getTime() > Date.now())
}

export function revokeExtensionPairing(): void {
  localStorage.removeItem(EXTENSION_PAIRING_KEY)
}

export function saveConfirmedExtensionJob(request: ExtensionSaveRequest): ExtensionSaveResult {
  return saveConfirmedExtensionFavorite(request)
}

export function saveConfirmedExtensionFavorite(request: ExtensionSaveRequest): ExtensionSaveResult {
  if (!validateExtensionPairingCode(request.pairingCode)) throw new Error('插件配对码无效或已过期，请在数据管理页面重新配对')
  if (!request.userConfirmedAt || !request.idempotencyKey) throw new Error('缺少用户确认信息，无法保存职位')
  if (!request.draft.company.trim() || !request.draft.position.trim()) throw new Error('公司名称和职位名称不能为空')

  const sourceUrl = request.draft.sourceUrl.trim()
  let sourceProtocol: string
  try {
    sourceProtocol = new URL(sourceUrl).protocol
  } catch {
    throw new Error('Invalid original job URL')
  }
  if (!/^https?:$/.test(sourceProtocol)) throw new Error('Original job URL must use HTTP or HTTPS')

  const normalizedJobUrl = normalizeExtensionJobUrl(request.draft.normalizedJobUrl || sourceUrl)
  const jobs = getItem<JobListing[]>(STORAGE_KEYS.jobs, [])
  const existing = jobs.find(item => normalizeExtensionJobUrl(item.jobUrl || '') === normalizedJobUrl)
  if (existing) {
    const favorites = getItem<string[]>(STORAGE_KEYS.favoriteJobs, [])
    if (!favorites.includes(existing.id)) setItem(STORAGE_KEYS.favoriteJobs, [...favorites, existing.id])
    return { id: existing.id, created: false, duplicateOfId: existing.id }
  }

  const now = new Date().toISOString()
  const job: JobListing = {
    id: genId(),
    platform: request.draft.sourcePlatform?.trim() || 'extension',
    company: request.draft.company.trim(),
    position: request.draft.position.trim(),
    category: '',
    location: request.draft.location?.trim() || '',
    salaryMin: 0,
    salaryMax: 0,
    salaryText: request.draft.salaryText?.trim() || '',
    experienceReq: request.draft.experienceText?.trim() || '',
    educationReq: request.draft.educationText?.trim() || '',
    companySize: '',
    companyStage: '',
    jobUrl: request.draft.sourceUrl.trim(),
    jobDescription: request.draft.jobDescription?.trim() || '',
    hrActive: false,
    publishedAt: now,
    matchScore: 0,
    matchedSkills: [],
    missingSkills: [],
  }
  jobs.unshift(job)
  setItem(STORAGE_KEYS.jobs, jobs)
  const favorites = getItem<string[]>(STORAGE_KEYS.favoriteJobs, [])
  setItem(STORAGE_KEYS.favoriteJobs, [...favorites, job.id])
  return { id: job.id, created: true }
}
