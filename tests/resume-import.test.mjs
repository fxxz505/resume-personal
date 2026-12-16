import assert from 'node:assert/strict'
import { extractResumeIdentity } from '../src/utils/resumeIdentity.ts'
import { mergeResumeImportContent, parseResumeSections } from '../src/utils/resumeSections.ts'
import { collectPdfPages, joinPdfTextItems } from '../src/utils/resumePdfText.ts'

assert.equal(joinPdfTextItems([
  { str: '邮', transform: [1, 0, 0, 1, 57, 787] },
  { str: '箱', transform: [1, 0, 0, 1, 84, 787] },
  { str: '：', transform: [1, 0, 0, 1, 101, 787] },
  { str: '605891409', transform: [1, 0, 0, 1, 112, 787] },
  { str: '@qq.com', transform: [1, 0, 0, 1, 170, 787] },
  { str: '专业技能', transform: [1, 0, 0, 1, 46, 759] },
]), '邮箱：605891409@qq.com\n专业技能', 'PDF text fragments on the same visual line must be joined before parsing')

const identity = extractResumeIdentity(`
个人简历
姓名：张三   求职意向：后端开发工程师
手机：138 0013 8000   邮箱：zhang.san @ example.com
所在地：上海市浦东新区

教育背景
2022.09 - 2026.06  某某大学  计算机科学与技术
`)

assert.deepEqual(identity, {
  name: '张三',
  phone: '13800138000',
  email: 'zhang.san@example.com',
  location: '上海市浦东新区',
})

const unlabeledIdentity = extractResumeIdentity(`李四\n电话 139-1234-5678 | li.si@example.cn | 杭州\n项目经历`)
assert.deepEqual(unlabeledIdentity, {
  name: '李四',
  phone: '13912345678',
  email: 'li.si@example.cn',
  location: '杭州',
})

const parsed = parseResumeSections(`基本信息\n教育背景\n2023.09 - 2026.06 广州铁路职业技术学院 计算机应用\n项目与实践\n广州粤安职培学校官网（前端开发）\n⚫ 负责与后端开发协作，对接 RESTful API，实现课程信息与用户报名\n个人博客网站开发（全栈）\n⚫ 采用 SpringBoot3 + Vue3 架构，实现前后端分离开发\n专业技能\n1. Java：精通集合、多线程、IO/NIO；熟悉 Sa-Token、WebSocket\n2. 前端：熟练 Vue3、Element Plus、Pinia、Axios\n竞赛获奖\n2024 挑战杯省级二等奖`, {
  basicInfo: { name: '', phone: '', email: '', location: '', summary: '' },
  education: [], experience: [], projects: [], skills: { technical: [], soft: [] },
})
assert.equal(parsed.education[0].school, '广州铁路职业技术学院')
assert.equal(parsed.projects.length, 2)
assert.match(parsed.projects[0].description, /RESTful API/)
assert.equal(parsed.skills.technical.length, 2)
assert.equal(parsed.certifications?.length, 1)

const mixedOrder = parseResumeSections(`专业技能\n个人博客网站开发（全栈）\n⚫ 技术架构：采用 SpringBoot3 + Vue3 架构\n购物网站系统（全栈）\n⚫ 基于 Java、SpringBoot3、Vue3 技术栈搭建\n1. Java：精通集合、多线程、IO/NIO\n2. 前端：熟练 Vue3、Element Plus`, {
  basicInfo: { name: '', phone: '', email: '', location: '', summary: '' },
  education: [], experience: [], projects: [], skills: { technical: [], soft: [] },
})
assert.deepEqual(mixedOrder.projects.map((item) => item.name), ['个人博客网站开发', '购物网站系统'])
assert.deepEqual(mixedOrder.skills.technical, ['Java：精通集合、多线程、IO/NIO', '前端：熟练 Vue3、Element Plus'])

const actualTemplateOrder = parseResumeSections(`项目与实践
广州粤安职培学校官网（前端开发）
⚫ 负责与后端开发协作，对接 RESTful API
专业技能
个人博客网站开发（全栈）
⚫ 技术架构：采用 SpringBoot3 + Vue3 架构
购物网站系统（全栈）
⚫ 技术架构与核心开发：基于 Java、SpringBoot3、Vue3 技术栈搭建
1. Java：精通集合、多线程、IO/NIO
2. 前端：熟练 Vue3、Element Plus`, {
  basicInfo: { name: '', phone: '', email: '', location: '', summary: '' },
  education: [], experience: [], projects: [], skills: { technical: [], soft: [] },
})
assert.deepEqual(actualTemplateOrder.projects.map((item) => item.name), ['广州粤安职培学校官网', '个人博客网站开发', '购物网站系统'])

const completeSections = parseResumeSections(`工作经历
2024.03 - 2024.09 广州示例科技有限公司 前端开发实习生
负责 Vue3 页面开发与接口联调
优化首屏资源加载与组件复用
项目经历
校园活动管理平台
项目角色：前端开发
使用 Vue3、Pinia 完成活动报名和后台管理页面
教育背景
2022.09 - 2025.06 示例职业技术学院 软件技术 专科
竞赛获奖
2024 金砖国家职业技能大赛三等奖
2023 蓝桥杯省赛二等奖`, {
  basicInfo: { name: '', phone: '', email: '', location: '', summary: '' },
  education: [], experience: [], projects: [], skills: { technical: [], soft: [] },
})
assert.equal(completeSections.experience.length, 1, 'work experience must be parsed as an editable entry')
assert.equal(completeSections.experience[0].company, '广州示例科技有限公司')
assert.deepEqual(completeSections.experience[0].bullets, ['负责 Vue3 页面开发与接口联调', '优化首屏资源加载与组件复用'])
assert.equal(completeSections.projects[0].name, '校园活动管理平台', 'projects without a role in parentheses must still be recognized')
assert.equal(completeSections.projects[0].role, '前端开发')
assert.deepEqual(completeSections.certifications, ['2024 金砖国家职业技能大赛三等奖', '2023 蓝桥杯省赛二等奖'])

const mergedImport = mergeResumeImportContent({
  basicInfo: { name: '林海鹏', phone: '', email: '', location: '', summary: '' },
  education: [], experience: [],
  projects: [
    { name: '项目 A', role: '', description: '本地 A', result: '' },
    { name: '项目 B', role: '', description: '本地 B', result: '' },
  ],
  skills: { technical: ['Vue3'], soft: [] },
}, {
  basicInfo: { name: '', phone: '18800000000', email: '', location: '', summary: 'AI 摘要' },
  education: [], experience: [],
  projects: [{ name: '项目 A', role: '前端开发', description: 'AI A', result: '' }],
  skills: { technical: ['TypeScript'], soft: [] },
})
assert.deepEqual(mergedImport.projects.map(item => item.name), ['项目 A', '项目 B'], 'AI parsing must not discard locally recognized projects')
assert.equal(mergedImport.projects[0].role, '前端开发')
assert.deepEqual(mergedImport.skills.technical, ['Vue3', 'TypeScript'])
assert.equal(mergedImport.basicInfo.name, '林海鹏')
assert.equal(mergedImport.basicInfo.phone, '18800000000')

const scan = collectPdfPages(['张三', '  ', '项目经历'], 5)
assert.match(scan.warning, /第 2 页/)
assert.match(scan.warning, /共 5 页，OCR 仅处理前 3 页/)
assert.equal(scan.text, '张三\n  \n项目经历')
assert.equal(collectPdfPages(['姓名', '经历']).warning, '')
