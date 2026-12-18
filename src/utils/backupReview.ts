const labels: Record<string, string> = {
  resumes: '简历', currentResumeId: '当前简历选择', applications: '投递记录', reminders: '提醒',
  jobs: '职位', favoriteJobs: '职位收藏', coverLetters: '求职信', resumeVersions: '简历版本',
  atsResults: 'ATS 检查', customTemplates: '自定义模板', encryptedModelSecret: '加密模型密钥',
  suggestionUndo: '建议撤销记录', aiAudit: 'AI 操作记录', chatHistory: '对话记录',
  workspaceDrafts: '未保存草稿', customizations: '定制简历', abTests: '版本对比',
  interviewReviews: '面试复盘', schemaVersion: '数据格式版本',
}

function count(key: string, value: unknown) {
  if (value == null || value === '') return 0
  if (Array.isArray(value)) return value.length
  if (key === 'workspaceDrafts' && typeof value === 'object') return Object.keys(value).length
  return 1
}

export function reviewBackup(keys: string[], data: Record<string, unknown>, storageKeys: Record<string, string>) {
  return keys.map(key => {
    const before = localStorage.getItem(storageKeys[key])
    const current = JSON.parse(before ?? 'null')
    return {
      key, before, label: labels[key] ?? key,
      current: count(key, current), incoming: count(key, data[key]),
      changed: JSON.stringify(current) !== JSON.stringify(data[key]),
    }
  })
}

function record(value: unknown): value is Record<string, unknown> {
  return !!value && typeof value === 'object' && !Array.isArray(value)
}
function strings(value: unknown) {
  return value == null || (Array.isArray(value) && value.every(item => typeof item === 'string'))
}
export function validResumeContent(value: unknown) {
  if (!record(value) || !record(value.basicInfo)) return false
  const { basicInfo, skills, projects, experience, education } = value
  return ['name', 'phone', 'email', 'location', 'summary'].every(k => basicInfo[k] == null || typeof basicInfo[k] === 'string')
    && strings(basicInfo.links) && strings(value.certifications) && strings(value.languages)
    && (skills == null || (record(skills) && Array.isArray(skills.technical) && Array.isArray(skills.soft)
      && strings(skills.technical) && strings(skills.soft)))
    && Array.isArray(projects) && projects.every(row => record(row) && strings(row.techStack))
    && Array.isArray(experience) && experience.every(row => record(row) && strings(row.bullets))
    && (education == null || (Array.isArray(education) && education.every(row => record(row) && strings(row.courses))))
}

export function validBackupDetails(data: Record<string, unknown>) {
  if (data.currentResumeId != null && typeof data.currentResumeId !== 'string') return false
  const undo = data.suggestionUndo
  if (undo != null && (!record(undo) || typeof undo.resumeId !== 'string' || typeof undo.versionId !== 'string')) return false
  const drafts = data.workspaceDrafts
  if (drafts != null && (!record(drafts) || !Object.values(drafts).every(row =>
    record(row) && typeof row.savedAt === 'string' && Number.isFinite(Date.parse(row.savedAt)) && validResumeContent(row.content)))) return false
  if (Array.isArray(data.resumeVersions) && !data.resumeVersions.every(row => record(row) && validResumeContent(row.content))) return false
  if (Array.isArray(data.resumes) && new Set(data.resumes.map(row => String(row.id))).size !== data.resumes.length) return false
  return true
}
