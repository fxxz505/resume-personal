import type { EducationItem, ExperienceItem, ProjectItem, ResumeContent } from '@/types'

const HEADING_ALIASES = {
  education: ['教育背景', '教育经历', '学习经历'],
  experience: ['工作经历', '实习经历', '实践经历'],
  projects: ['项目与实践', '项目经历', '项目经验', '项目实践'],
  skills: ['专业技能', '技能特长', '技能清单'],
  awards: ['竞赛获奖', '获奖经历', '荣誉奖项', '奖项荣誉', '证书与荣誉'],
} as const

const ALL_HEADINGS = Object.values(HEADING_ALIASES).flat()
const DATE_RANGE = /(20\d{2})\s*[.\-/年]\s*(\d{1,2})?\s*(?:月)?\s*[-至~—–]\s*(20\d{2}|至今|现在)\s*(?:[.\-/年]\s*(\d{1,2})?\s*(?:月)?)?/

function clean(value: string): string {
  return value
    .replace(/\s+/g, ' ')
    .replace(/^[⚫•●▪■◆◇►▶·\-]+\s*/, '')
    .trim()
}

function normalizeLines(raw: string): string[] {
  return raw
    .replace(/\r\n?/g, '\n')
    .split('\n')
    .map(clean)
    .filter(Boolean)
}

function isHeading(line: string): boolean {
  const compact = line.replace(/[\s:：]/g, '')
  return ALL_HEADINGS.some(heading => compact === heading)
}

function collectSection(lines: string[], aliases: readonly string[]): string[] {
  const start = lines.findIndex(line => aliases.some(alias => line.replace(/[\s:：]/g, '') === alias))
  if (start < 0) return []
  const result: string[] = []
  for (let index = start + 1; index < lines.length; index++) {
    if (isHeading(lines[index])) break
    result.push(lines[index])
  }
  return result
}

function normalizeDate(year: string, month?: string): string {
  return month ? `${year}.${month.padStart(2, '0')}` : year
}

function parseDateRange(value: string) {
  const match = value.match(DATE_RANGE)
  return match
    ? {
        raw: match[0],
        startDate: normalizeDate(match[1], match[2]),
        endDate: /至今|现在/.test(match[3]) ? '至今' : normalizeDate(match[3], match[4]),
      }
    : null
}

function parseEducation(lines: string[]): EducationItem[] {
  const items: EducationItem[] = []
  for (let index = 0; index < lines.length; index++) {
    const date = parseDateRange(lines[index])
    const context = [lines[index], lines[index + 1] || ''].join(' ')
    const school = context.match(/[^，,；;]{2,40}?(?:大学|学院|职业技术学院|学校)/)?.[0]?.replace(DATE_RANGE, '').trim() || ''
    if (!date || !school) continue
    const remainder = clean(context.replace(date.raw, '').replace(school, ''))
    const degree = remainder.match(/(?:博士|硕士|本科|专科|大专|高中|中专)/)?.[0] || ''
    const major = clean(remainder.replace(degree, '').replace(/主修课程[：:].*$/, ''))
    items.push({ school, major, degree, startDate: date.startDate, endDate: date.endDate })
  }
  return items.filter((item, index) => items.findIndex(candidate => candidate.school === item.school && candidate.startDate === item.startDate) === index)
}

function looksLikeBullet(line: string): boolean {
  return /^(?:负责|参与|完成|实现|开发|设计|搭建|维护|优化|协助|主导|独立|使用|采用|基于|运用|集成|核心|技术|功能|通过|结合|对接|支持)/.test(line)
}

function parseExperience(lines: string[]): ExperienceItem[] {
  const items: ExperienceItem[] = []
  let current: ExperienceItem | null = null
  for (const line of lines) {
    const date = parseDateRange(line)
    if (date) {
      if (current) items.push(current)
      const remainder = clean(line.replace(date.raw, ''))
      const companyMatch = remainder.match(/^(.{2,40}?(?:有限公司|公司|集团|工作室|中心|事务所|医院|学校|学院|政府|委员会))/)
      const company = companyMatch?.[1] || remainder.split(/\s{2,}|[|｜]/)[0] || ''
      current = {
        company: clean(company),
        position: clean(remainder.replace(company, '')),
        startDate: date.startDate,
        endDate: date.endDate,
        bullets: [],
      }
    } else if (current && line.length >= 4) {
      current.bullets.push(line)
    }
  }
  if (current) items.push(current)
  return items
}

function parseRole(line: string): string {
  return line.match(/[（(]([^）)]+)[）)]/)?.[1]
    || line.match(/^(?:项目角色|担任角色|角色|职责)[：:]\s*(.+)$/)?.[1]
    || ''
}

function isProjectTitle(line: string, nextLine = ''): boolean {
  if (isHeading(line) || DATE_RANGE.test(line) || /^\d{1,2}[.、](?!\d)/.test(line)) return false
  if (/^(?:项目角色|担任角色|角色|职责|项目成果|成果|结果)[：:]/.test(line)) return false
  const role = parseRole(line)
  const hasProjectNoun = /(?:网站|系统|平台|官网|小程序|项目|应用|工具|服务|商城|博客|管理|开发)/.test(line)
  const nextIsRole = /^(?:项目角色|担任角色|角色)[：:]/.test(nextLine)
  return Boolean((role && hasProjectNoun) || nextIsRole)
}

function parseProjects(lines: string[]): ProjectItem[] {
  const projects: ProjectItem[] = []
  let current: ProjectItem | null = null
  for (let index = 0; index < lines.length; index++) {
    const line = lines[index]
    if (isProjectTitle(line, lines[index + 1] || '')) {
      if (current) projects.push(current)
      const role = parseRole(line)
      current = {
        name: clean(line.replace(/[（(][^）)]+[）)]/, '')),
        role,
        description: '',
        result: '',
      }
      continue
    }
    if (!current) continue
    const explicitRole = parseRole(line)
    if (explicitRole && /^(?:项目角色|担任角色|角色|职责)[：:]/.test(line)) {
      current.role = explicitRole
    } else if (/^(?:项目成果|成果|结果)[：:]/.test(line)) {
      current.result = clean(line.replace(/^(?:项目成果|成果|结果)[：:]\s*/, ''))
    } else if (line.length >= 4) {
      current.description = [current.description, line].filter(Boolean).join('\n')
    }
  }
  if (current) projects.push(current)
  return projects.filter((project, index) => project.name && projects.findIndex(candidate => candidate.name === project.name) === index)
}

function parseSkills(lines: string[]): string[] {
  return lines
    .map(line => clean(line.replace(/^\d{1,2}[.、](?!\d)\s*/, '')))
    .filter(line => line.length >= 2 && !DATE_RANGE.test(line))
}

function parseAwards(lines: string[]): string[] {
  return lines
    .flatMap(line => line.split(/(?=20\d{2}\s)/))
    .map(clean)
    .filter(line => /(?:奖|证书|荣誉|竞赛|大赛)/.test(line))
}

/** Parse common Chinese resume sections while preserving any fields already produced by AI. */
export function parseResumeSections(raw: string, base: ResumeContent): ResumeContent {
  const lines = normalizeLines(raw)
  const content: ResumeContent = JSON.parse(JSON.stringify(base))

  const educationLines = collectSection(lines, HEADING_ALIASES.education)
  const experienceLines = collectSection(lines, HEADING_ALIASES.experience)
  const projectLines = collectSection(lines, HEADING_ALIASES.projects)
  const skillLines = collectSection(lines, HEADING_ALIASES.skills)
  const awardLines = collectSection(lines, HEADING_ALIASES.awards)

  if (!content.education.length) content.education = parseEducation(educationLines.length ? educationLines : lines)
  if (!content.experience.length && experienceLines.length) content.experience = parseExperience(experienceLines)
  // Multi-column PDFs often emit later projects after another visual heading, so scan
  // the full text and use the project section only as a fallback.
  if (!content.projects.length) {
    const globalProjects = parseProjects(lines)
    content.projects = globalProjects.length ? globalProjects : parseProjects(projectLines)
  }
  if (!content.skills.technical.length) {
    const numbered = lines.filter(line => /^\d{1,2}[.、](?!\d)/.test(line))
    content.skills.technical = parseSkills(numbered.length ? numbered : skillLines)
  }
  if (!content.certifications?.length && awardLines.length) content.certifications = parseAwards(awardLines)
  return content
}

function mergeText<T extends Record<string, any>>(local: T, ai: T): T {
  const merged = { ...local } as T
  for (const key of Object.keys(ai)) {
    const aiValue = ai[key]
    const localValue = local[key]
    if ((localValue === '' || localValue == null) && aiValue != null && aiValue !== '') merged[key as keyof T] = aiValue
  }
  return merged
}

function mergeNamedItems<T extends Record<string, any>>(local: T[], ai: T[], key: keyof T): T[] {
  const result = local.map(item => ({ ...item }))
  for (const aiItem of ai) {
    const name = clean(String(aiItem[key] || ''))
    const index = result.findIndex(item => clean(String(item[key] || '')) === name && Boolean(name))
    if (index >= 0) result[index] = mergeText(result[index], aiItem)
    else if (name) result.push(aiItem)
  }
  return result
}

/** Merge optional AI structure into local parsing without losing locally found entries. */
export function mergeResumeImportContent(local: ResumeContent, ai: ResumeContent): ResumeContent {
  return {
    basicInfo: mergeText(local.basicInfo, ai.basicInfo),
    education: mergeNamedItems(local.education, ai.education, 'school'),
    experience: mergeNamedItems(local.experience, ai.experience, 'company'),
    projects: mergeNamedItems(local.projects, ai.projects, 'name'),
    skills: {
      technical: [...new Set([...(local.skills?.technical || []), ...(ai.skills?.technical || [])])],
      soft: [...new Set([...(local.skills?.soft || []), ...(ai.skills?.soft || [])])],
    },
    certifications: [...new Set([...(local.certifications || []), ...(ai.certifications || [])])],
    languages: [...new Set([...(local.languages || []), ...(ai.languages || [])])],
  }
}
