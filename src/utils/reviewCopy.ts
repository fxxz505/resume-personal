import type { ResumeContent } from '@/types'

/** Produce a temporary review copy without touching the editor or its undo history. */
export function reviewCopy(content: ResumeContent): ResumeContent {
  const basic = content.basicInfo
  const names = [basic.name, basic.location, basic.email, basic.phone, ...(basic.links ?? []),
    ...content.experience.flatMap(item => [item.company, item.location]),
    ...content.education.map(item => item.school),
    ...content.projects.flatMap(item => [item.name, item.link]),
  ].map(value => value?.trim()).filter((value): value is string => Boolean(value))
  const terms = [...new Set(names)].sort((a, b) => b.length - a.length)
  function scrub(text: string) {
    let result = text.replace(/https?:\/\/[^\s，。；、）]+/gi, '[链接]')
      .replace(/[\w.+-]+@[\w.-]+\.[a-z]{2,}/gi, '[邮箱]')
      .replace(/(?:\+?86[ -]?)?1[3-9]\d[ -]?\d{4}[ -]?\d{4}/g, '[电话]')
    for (const term of terms) result = result.split(term).join('[已隐藏]')
    return result
  }
  // Scrub nested text, including courses, skills, bullet points and certifications.
  const copy: ResumeContent = JSON.parse(JSON.stringify(content), (_key, value) =>
    typeof value === 'string' ? scrub(value) : value)
  copy.basicInfo = { name: '匿名候选人', phone: '', email: '', location: '', links: [], summary: copy.basicInfo.summary }
  copy.experience.forEach((item, i) => { item.company = `公司 ${i + 1}`; delete item.location })
  copy.education.forEach((item, i) => { item.school = `院校 ${i + 1}` })
  copy.projects.forEach((item, i) => { item.name = `项目 ${i + 1}`; delete item.link })
  copy.sectionOrder = content.sectionOrder?.slice()
  return copy
}
