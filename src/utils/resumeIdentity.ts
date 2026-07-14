export interface ResumeIdentity {
  name: string
  phone: string
  email: string
  location: string
}

const HEADINGS = /^(?:个人简历|简历|personal resume|resume|curriculum vitae|教育背景|工作经历|项目经历|专业技能|技能|自我评价|求职意向)$/i

function normalizePhone(value: string): string {
  const digits = value.replace(/\D/g, '')
  return digits.match(/1[3-9]\d{9}/)?.[0] || ''
}

function normalizeEmail(value: string): string {
  return value.replace(/\s*@\s*/g, '@').replace(/\s*\.\s*/g, '.')
}

function cleanName(value: string): string {
  return value
    .replace(/^(?:姓名|名字|name)\s*[:：]?\s*/i, '')
    .replace(/(?:求职意向|意向岗位|电话|手机|邮箱|email|所在地|地址)\s*[:：].*$/i, '')
    .replace(/[|｜,，;；]/g, ' ')
    .trim()
    .match(/(?:[\u4e00-\u9fa5]{2,4}|[A-Za-z][A-Za-z .'-]{1,60})/)?.[0]?.trim() || ''
}

/** Extract contact information from common PDF text layouts without inventing data. */
export function extractResumeIdentity(raw: string): ResumeIdentity {
  const text = raw.replace(/\r\n?/g, '\n')
  const normalizedEmailText = normalizeEmail(text)
  const phone = normalizePhone(text)
  const email = normalizedEmailText.match(/[\w.+-]+@[\w-]+(?:\.[\w-]+)+/)?.[0] || ''
  const labeledLocation = text.match(/(?:所在地|现居|居住地|地址|location)\s*[:：]?\s*([^\n|｜,，;；]+)/i)?.[1]?.trim() || ''
  const contactLine = text.split('\n').find((line) => /@|1[3-9][\d\s-]{9,}/.test(line)) || ''
  const city = contactLine.match(/(北京|上海|广州|深圳|杭州|南京|苏州|成都|重庆|武汉|西安|长沙|天津|厦门|青岛|郑州|合肥|宁波|福州|济南|大连|沈阳|昆明|无锡|佛山|东莞)/)?.[1] || ''
  const location = labeledLocation || city
  const labeledName = text.match(/(?:姓名|名字|name)\s*[:：]?\s*([^\n|｜,，;；]+)/i)?.[1]
  const lines = text.split('\n').map((line) => line.trim()).filter(Boolean)
  const fallbackName = lines.find((line) => !HEADINGS.test(line) && !/@/.test(line) && !/1[3-9][\d\s-]{9,}/.test(line) && cleanName(line)) || ''
  return { name: cleanName(labeledName || fallbackName), phone, email, location }
}
