export interface SkillGroup {
  label: string
  skills: string[]
}

const GROUPS: Array<{ label: string; pattern: RegExp }> = [
  { label: '后端与框架', pattern: /(java|spring|mybatis|sa-token|node|express|django|flask|go|golang|.net|c#|websocket|rpc|api)/i },
  { label: '数据与缓存', pattern: /(mysql|postgres|sql|oracle|mongodb|redis|elasticsearch|kafka|rabbitmq|事务|索引|缓存|数据库)/i },
  { label: '前端开发', pattern: /(vue|react|angular|javascript|typescript|element|pinia|axios|html|css|webpack|vite|小程序|ui|前端)/i },
  { label: '工程与其他', pattern: /(linux|docker|kubernetes|git|jenkins|python|算法|数据结构|测试|运维|ci\/cd)/i },
]

/** Group a flat skill list for readable, printer-friendly resume rows. */
export function groupTechnicalSkills(skills: string[]): SkillGroup[] {
  const buckets = new Map(GROUPS.map((group) => [group.label, [] as string[]]))
  const segments = skills.flatMap((item) => item.split(/\s*(?:\||｜|\r?\n)\s*/))
  for (const rawSkill of segments) {
    const skill = rawSkill.trim().replace(/^[-•]\s*/, '')
    if (!skill) continue
    const group = GROUPS.find((item) => item.pattern.test(skill))?.label || '工程与其他'
    const bucket = buckets.get(group)!
    if (!bucket.includes(skill)) bucket.push(skill)
  }
  return GROUPS
    .map(({ label }) => ({ label, skills: buckets.get(label) || [] }))
    .filter((group) => group.skills.length > 0)
}
