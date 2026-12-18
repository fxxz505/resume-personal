import type { ResumeContent } from '@/types'

const labels: Record<string, string> = {
  basicInfo: '基本信息', name: '姓名', phone: '电话', email: '邮箱', location: '所在地', links: '个人链接', summary: '个人简介',
  skills: '技能', technical: '专业技能', soft: '个人优势', education: '教育背景', school: '学校', major: '专业',
  degree: '学位', gpa: 'GPA', courses: '核心课程', honors: '荣誉', startDate: '开始月份', endDate: '结束月份',
  experience: '工作经历', company: '公司', position: '职位', department: '部门', bullets: '工作内容',
  projects: '项目经历', role: '担任角色', description: '项目描述', result: '项目成果', techStack: '技术栈', link: '项目链接',
  certifications: '证书', languages: '语言能力', sectionOrder: '区块顺序',
}

function fields(content: ResumeContent) {
  const values = new Map<string, string>()
  function visit(value: unknown, path: string) {
    if (Array.isArray(value)) {
      value.forEach((item, index) => visit(item, `${path} ${index + 1}`))
    } else if (value && typeof value === 'object') {
      for (const [key, item] of Object.entries(value)) {
        const label = key === 'name' && path.startsWith('项目经历 ') ? '项目名称' : labels[key]
        if (!path && key === 'sectionOrder') continue
        visit(item, [path, label || key].filter(Boolean).join(' · '))
      }
    } else if (value != null && value !== '') values.set(path, String(value))
  }
  visit(content, '')
  const order = content.sectionOrder ?? ['education', 'experience', 'projects', 'skills']
  values.set('区块顺序', order.map(key => labels[key] || key).join(' → '))
  return values
}

export function compareContent(current: ResumeContent, target: ResumeContent) {
  const left = fields(current)
  const right = fields(target)
  return [...new Set([...left.keys(), ...right.keys()])].filter(key => left.get(key) !== right.get(key))
    .map(label => ({ label, current: left.get(label), target: right.get(label) }))
}
