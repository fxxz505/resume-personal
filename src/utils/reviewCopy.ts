import type { ResumeContent } from '@/types'

/** Produce a temporary review copy without touching the editor or its undo history. */
export function reviewCopy(content: ResumeContent, extra = '') {
  const custom = [...new Set(extra.split(/\r?\n/).map(line => line.trim()).filter(Boolean))]
  const matched = new Set<string>()
  const basic = content.basicInfo
  const names = [basic.name, basic.location, basic.email, basic.phone, ...(basic.links ?? []),
    ...content.experience.flatMap(item => [item.company, item.location]),
    ...content.education.map(item => item.school),
    ...content.projects.flatMap(item => [item.name, item.link]),
  ].map(value => value?.trim()).filter((value): value is string => Boolean(value))
  const patterns = [...new Set([...custom, ...names])].map(term => ({
    term, pattern: new RegExp('(?=' + term.replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + ')', 'giu'),
  }))
  function scrub(text: string) {
    // Resolve all spans against the original text. Replacing one phrase first
    // can expose the suffix of another overlapping phrase.
    const spans: [number, number][] = []
    for (const { term, pattern } of patterns) {
      if (term.length > text.length) continue
      for (const hit of text.matchAll(pattern)) {
        matched.add(term)
        spans.push([hit.index, hit.index + term.length])
      }
    }
    for (const pattern of [/https?:\/\/[^\s，。；、）]+/gi, /[\w.+-]{1,128}@[\w.-]{1,253}\.[a-z]{2,}/gi,
      /(?:\+?86[ -]?)?1[3-9]\d[ -]?\d{4}[ -]?\d{4}/g]) {
      for (const hit of text.matchAll(pattern)) spans.push([hit.index, hit.index + hit[0].length])
    }
    let result = ''
    let end = 0
    for (const [start, stop] of spans.sort((a, b) => a[0] - b[0])) {
      if (start >= end) result += text.slice(end, start) + '[已隐藏]'
      end = Math.max(stop, end)
    }
    return result + text.slice(end)
  }
  // Scrub nested text, including courses, skills, bullet points and certifications.
  const copy: ResumeContent = JSON.parse(JSON.stringify(content), (_key, value) =>
    typeof value === 'string' ? scrub(value) : value)
  copy.basicInfo = { name: '匿名候选人', phone: '', email: '', location: '', links: [], summary: copy.basicInfo.summary }
  copy.experience.forEach((item, i) => { item.company = `公司 ${i + 1}`; delete item.location })
  copy.education.forEach((item, i) => { item.school = `院校 ${i + 1}` })
  copy.projects.forEach((item, i) => { item.name = `项目 ${i + 1}`; delete item.link })
  copy.sectionOrder = content.sectionOrder?.slice()
  return { copy, count: custom.length, missing: custom.filter(term => !matched.has(term)) }
}
