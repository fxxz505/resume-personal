/**
 * 表单验证工具
 * 提供常用验证规则和组合验证器
 */

export type ValidationResult = string | null

export const validators = {
  required: (value: any, label = '此字段'): ValidationResult => {
    if (value === null || value === undefined || value === '') return `${label}不能为空`
    if (Array.isArray(value) && value.length === 0) return `${label}不能为空`
    return null
  },

  email: (value: string): ValidationResult => {
    if (!value) return null
    const re = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
    return re.test(value) ? null : '邮箱格式不正确'
  },

  phone: (value: string): ValidationResult => {
    if (!value) return null
    const re = /^1[3-9]\d{9}$/
    return re.test(value.replace(/\s/g, '')) ? null : '手机号格式不正确'
  },

  minLength: (value: string, min: number, label = '内容'): ValidationResult => {
    if (!value) return null
    return value.length >= min ? null : `${label}至少需要${min}个字符`
  },

  maxLength: (value: string, max: number, label = '内容'): ValidationResult => {
    if (!value) return null
    return value.length <= max ? null : `${label}不能超过${max}个字符`
  },

  url: (value: string): ValidationResult => {
    if (!value) return null
    try {
      new URL(value)
      return null
    } catch {
      return 'URL 格式不正确'
    }
  },

  salaryRange: (value: string): ValidationResult => {
    if (!value) return null
    const re = /^\d+-\d+K$/
    return re.test(value) ? null : '薪资格式应为 20-30K'
  },
}

// 组合验证：对一组字段执行多个规则
export function validateField(
  value: any,
  rules: Array<(v: any) => ValidationResult>,
): ValidationResult {
  for (const rule of rules) {
    const result = rule(value)
    if (result) return result
  }
  return null
}

// 表单验证：对整个表单对象执行验证
export function validateForm(
  form: Record<string, any>,
  schema: Record<string, Array<(v: any) => ValidationResult>>,
): { valid: boolean; errors: Record<string, string> } {
  const errors: Record<string, string> = {}
  for (const [field, rules] of Object.entries(schema)) {
    const error = validateField(form[field], rules)
    if (error) errors[field] = error
  }
  return { valid: Object.keys(errors).length === 0, errors }
}
