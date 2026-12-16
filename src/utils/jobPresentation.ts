const KNOWN_SOURCES: Record<string, string> = {
  manual: '手动录入',
  boss: 'BOSS direct hire',
  referral: 'Referral',
  lagou: 'Lagou',
  liepin: 'Liepin',
  zhilian: 'Zhilian',
  extension: '\u6d4f\u89c8\u5668\u63d2\u4ef6',
  extension_confirmed: '\u6d4f\u89c8\u5668\u63d2\u4ef6',
}

const SALARY_PATTERN = /\d+(?:\.\d+)?\s*(?:[-~\u81f3]\s*\d+(?:\.\d+)?)?\s*(?:[kK]|\u5343|\u4e07)(?:\s*[xX*]\s*\d+|\s*[\u00b7.]\s*\d+\s*\u85aa)?/
const NAVIGATION_NOISE = /\s*(?:\u9996\u9875|\u804c\u4f4d|\u6821\u56ed|\u6d77\u5f52|\u7b80\u5386\u4f18\u5316|\u730e\u8058APP|\u6211\u662f\u730e\u5934)[\s\S]*$/

export function isExtensionSource(source?: string): boolean {
  return source === 'extension' || source === 'extension_confirmed' || Boolean(source?.includes('.'))
}

export function displayJobSource(source?: string): string {
  const value = source?.trim() || ''
  if (KNOWN_SOURCES[value]) return KNOWN_SOURCES[value]
  return value.includes('.') ? `\u6d4f\u89c8\u5668\u63d2\u4ef6 · ${value}` : value || '\u624b\u52a8\u5f55\u5165'
}

export function displayJobSalary(salaryText?: string, salaryMin = 0, salaryMax = 0): string {
  const matched = salaryText?.match(SALARY_PATTERN)?.[0]
  if (matched) return matched
  return salaryMin || salaryMax ? `${salaryMin}-${salaryMax}K` : '\u85aa\u8d44\u9762\u8bae'
}

export function cleanLegacyExtensionField(value: unknown, maxLength: number): string {
  const compact = String(value || '').replace(/\s+/g, ' ').trim()
  if (!compact) return ''
  return compact.replace(NAVIGATION_NOISE, '').replace(/[\s\u00b7|/-]+$/, '').slice(0, maxLength)
}

export function cleanLegacyExtensionSalary(value: unknown): string {
  return String(value || '').match(SALARY_PATTERN)?.[0] || ''
}
