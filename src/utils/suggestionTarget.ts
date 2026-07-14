const DIRECT_SECTIONS = new Set([
  'basicInfo.summary',
  'basicInfo.email',
  'skills.technical',
  'projects',
])

function oneBasedIndex(value: string): number | null {
  const parsed = Number(value)
  return Number.isInteger(parsed) && parsed > 0 ? parsed - 1 : null
}

/** Convert model-generated labels into the safe resume paths the editor can apply. */
export function normalizeSuggestionSection(section: string | undefined | null): string | null {
  const source = String(section || '').trim()
  if (!source) return null
  if (DIRECT_SECTIONS.has(source) || /^experience\[\d+\]\.bullets$/.test(source) || /^projects\[\d+\]\.description$/.test(source)) return source

  const compact = source.toLowerCase().replace(/[\s_\-:：]/g, '')
  const experienceIndex = source.match(/(?:experience|工作(?:经历|经验)?)[\s_\-:：#第]*(\d+)/i)?.[1]
  if (experienceIndex) return `experience[${oneBasedIndex(experienceIndex) ?? 0}].bullets`
  const projectIndex = source.match(/(?:project(?:experience)?|项目(?:经历)?)[\s_\-:：#第]*(\d+)/i)?.[1]
  if (projectIndex) return `projects[${oneBasedIndex(projectIndex) ?? 0}].description`

  if (/^(?:skills?|technicalskills?|专业技能|技术技能|技能|能力与资格)$/.test(compact)) return 'skills.technical'
  if (/^(?:summary|profile|about|个人简介|自我介绍|职业概述)$/.test(compact)) return 'basicInfo.summary'
  if (/^(?:email|mail|邮箱|联系邮箱)$/.test(compact)) return 'basicInfo.email'
  if (/^(?:experience|workexperience|工作经历|工作经验)$/.test(compact)) return 'experience[0].bullets'
  if (/^(?:projects?|projectexperience|项目经历|项目描述)$/.test(compact)) return 'projects[0].description'
  return null
}

export function getSuggestionTargetLabel(section: string | undefined | null): string {
  const normalized = normalizeSuggestionSection(section)
  if (normalized === 'basicInfo.summary') return '个人简介'
  if (normalized === 'basicInfo.email') return '邮箱'
  if (normalized === 'skills.technical') return '技术技能'
  const experience = normalized?.match(/^experience\[(\d+)\]/)
  if (experience) return `工作经历第 ${Number(experience[1]) + 1} 条`
  const project = normalized?.match(/^projects\[(\d+)\]/)
  if (project) return `项目经历第 ${Number(project[1]) + 1} 条`
  if (normalized === 'projects') return '新增项目经历'
  return '未识别字段'
}
