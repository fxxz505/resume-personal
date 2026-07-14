export const CURRENT_LOCAL_SCHEMA_VERSION = 2

export type StorageCategory = 'resume' | 'version' | 'ai' | 'job' | 'document' | 'settings' | 'other'

export type StorageBreakdown = {
  totalBytes: number
  categories: Record<StorageCategory, number>
  keys: Array<{ key: string; bytes: number; category: StorageCategory }>
}

const CATEGORY_RULES: Array<[StorageCategory, RegExp]> = [
  ['version', /version|backup|undo/],
  ['ai', /chat|ai_audit/],
  ['job', /application|reminder|job|interview|ab_test|customization|cover_letter/],
  ['document', /ats|template/],
  ['settings', /model|api_key|secret|initialized|schema/],
  ['resume', /resume/],
]

function categoryFor(key: string): StorageCategory {
  return CATEGORY_RULES.find(([, pattern]) => pattern.test(key))?.[0] || 'other'
}

export function buildStorageBreakdown(values: Record<string, string>): StorageBreakdown {
  const categories: StorageBreakdown['categories'] = {
    resume: 0, version: 0, ai: 0, job: 0, document: 0, settings: 0, other: 0,
  }
  const keys = Object.entries(values)
    .filter(([key]) => key.startsWith('resumepro_'))
    .map(([key, value]) => {
      const bytes = typeof Blob === 'undefined'
        ? new TextEncoder().encode(value).byteLength
        : new Blob([value]).size
      const category = categoryFor(key)
      categories[category] += bytes
      return { key, bytes, category }
    })
    .sort((a, b) => b.bytes - a.bytes)
  return { totalBytes: keys.reduce((total, item) => total + item.bytes, 0), categories, keys }
}

export function migrateLocalData(values: Record<string, string>, fromVersion: number) {
  const next = { ...values }
  const changes: string[] = []

  if (fromVersion < 1) {
    try {
      const resumes = JSON.parse(next.resumepro_resumes || '[]')
      if (Array.isArray(resumes)) {
        next.resumepro_resumes = JSON.stringify(resumes.map(resume => ({ ...resume, id: String(resume?.id ?? '') })))
        changes.push('normalize_resume_ids')
      }
    } catch {
      // Invalid legacy values remain untouched so users can still export them for recovery.
    }
  }

  if (fromVersion < 2 && !next.resumepro_workspace_drafts) {
    next.resumepro_workspace_drafts = '{}'
    changes.push('initialize_workspace_drafts')
  }

  return { version: CURRENT_LOCAL_SCHEMA_VERSION, values: next, changes }
}
