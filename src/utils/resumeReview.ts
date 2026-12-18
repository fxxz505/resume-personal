import type { ResumeContent } from '@/types'
import { resumeWebLink } from './resumePdf'
import { sampleResume } from './sampleResume'

export interface ReviewIssue {
  field: string
  label: string
  message: string
}

/** Local checks only. No rating or inference about the candidate's qualifications. */
export function reviewResume(content: ResumeContent): ReviewIssue[] {
  const issues: ReviewIssue[] = []
  function flag(field: string, label: string, message: string) {
    issues.push({ field, label, message })
  }
  const text = (value: unknown) => String(value ?? '').trim()
  const basic = content.basicInfo
  const email = text(basic.email)
  const phone = text(basic.phone)
  if (!text(basic.name)) flag('basic-name', '姓名', '请先填写姓名')
  else if (text(basic.name) === sampleResume.basicInfo.name && email === sampleResume.basicInfo.email) flag('basic-name', '姓名', '请核对示例姓名')
  if (!email && !phone) flag('basic-email', '联系方式', '建议留下邮箱或电话，方便招聘方联系')
  if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) flag('basic-email', '邮箱', '请核对邮箱格式')
  if (email === sampleResume.basicInfo.email) flag('basic-email', '邮箱', '请替换示例邮箱')
  if (phone && phone.replace(/\D/g, '').length < 6) flag('basic-phone', '联系电话', '电话号码可能不完整')
  if (basic.links?.some(link => text(link) && !resumeWebLink(link))) flag('basic-links', '作品集', '请使用完整的 HTTP 或 HTTPS 链接')
  if (text(basic.summary) === sampleResume.basicInfo.summary) flag('basic-summary', '个人简介', '仍在使用示例简介，请核对')

  function dates(row: {startDate: string; endDate: string}, prefix: string, label: string) {
    const month = /^\d{4}-(0[1-9]|1[0-2])$/
    const start = text(row.startDate)
    const end = text(row.endDate)
    if (!month.test(start)) flag(`${prefix}-startDate`, label, '请补全开始月份')
    if (end !== '至今' && !month.test(end)) flag(`${prefix}-endDate`, label, '请补全结束月份')
    if (month.test(start) && month.test(end) && end < start) flag(`${prefix}-endDate`, label, '结束月份早于开始月份')
  }
  content.experience.forEach((row, i) => {
    const label = `工作经历 ${i + 1}`
    if (!text(row.company)) flag(`exp-${i}-company`, label, '请填写公司名称')
    else if (row.company === sampleResume.experience[0].company) flag(`exp-${i}-company`, label, '请替换示例公司')
    if (!text(row.position)) flag(`exp-${i}-position`, label, '请填写职位')
    row.bullets?.forEach((bullet, j) => {
      if (sampleResume.experience[0].bullets.includes(bullet)) flag(`exp-${i}-bullet-${j}`, `工作 ${i + 1} · 第 ${j + 1} 条`, '请替换示例工作内容')
    })
    dates(row, `exp-${i}`, label)
  })
  content.education.forEach((row, i) => {
    const label = `教育背景 ${i + 1}`
    if (!text(row.school)) flag(`edu-${i}-school`, label, '请填写学校名称')
    else if (row.school === sampleResume.education[0].school) flag(`edu-${i}-school`, label, '请替换示例学校')
    dates(row, `edu-${i}`, label)
  })
  content.projects.forEach((row, i) => {
    const label = `项目经历 ${i + 1}`
    if (!text(row.name)) flag(`proj-${i}-name`, label, '请填写项目名称')
    else if (row.name === sampleResume.projects[0].name) flag(`proj-${i}-name`, label, '请替换示例项目')
    if (row.description === sampleResume.projects[0].description) flag(`proj-${i}-description`, label, '请替换示例项目描述')
    if (row.result === sampleResume.projects[0].result) flag(`proj-${i}-result`, label, '请核实示例中的成果数字')
    if (text(row.link) && !resumeWebLink(row.link)) flag(`proj-${i}-link`, label, '项目链接无法点击，请核对网址')
  })
  return issues
}
