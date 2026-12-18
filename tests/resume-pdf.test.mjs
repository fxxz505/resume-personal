import assert from 'node:assert/strict'
import { resumePdfFileName, resumeWebLink } from '../src/utils/resumePdf.ts'
import { groupTechnicalSkills } from '../src/utils/skillGroups.ts'
import { readFile } from 'node:fs/promises'

assert.equal(resumeWebLink(' https://example.org/项目 '), 'https://example.org/%E9%A1%B9%E7%9B%AE')
for (const unsafe of ['javascript:alert(1)', 'data:text/html,test', '//example.org', 'https://fake.test@site.test', 'https://bad link', null]) {
  assert.equal(resumeWebLink(unsafe), undefined)
}

const resume = {
  title: '张三-前端开发',
  content: {
    basicInfo: { name: '张三', phone: '13800138000', email: 'zhang@example.com', location: '上海', summary: '专注于前端工程化与用户体验。' },
    education: [{ school: '示例大学', major: '计算机科学', degree: '本科', startDate: '2022.09', endDate: '2026.06' }],
    experience: [{ company: '示例科技', position: '前端实习生', startDate: '2025.06', endDate: '2025.09', bullets: ['负责后台页面开发和组件封装。'] }],
    projects: [{ name: '校园二手交易平台', role: '前端开发', description: '完成商品发布、搜索和消息页面。', result: '请补充可核实的项目成果。' }],
    skills: { technical: ['Vue', 'TypeScript'], soft: ['沟通协作'] },
  },
}

assert.equal(resumePdfFileName(resume), '张三-前端开发.pdf')

assert.deepEqual(
  groupTechnicalSkills(['Java', 'SpringBoot', 'MySQL', 'Redis', 'Vue3', 'Element Plus', 'Linux', '沟通协作']),
  [
    { label: '后端与框架', skills: ['Java', 'SpringBoot'] },
    { label: '数据与缓存', skills: ['MySQL', 'Redis'] },
    { label: '前端开发', skills: ['Vue3', 'Element Plus'] },
    { label: '工程与其他', skills: ['Linux', '沟通协作'] },
  ],
  'technical skills must be grouped into readable resume rows',
)
const longSkillRows = groupTechnicalSkills(['Java：基础扎实，精通集合、多线程、IO/NIO；熟悉 Sa-Token、WebSocket、MyBatis-Plus | 前端：熟练 Vue3、Element Plus、Pinia、Axios，可独立开发页面 | 数据与缓存：熟悉 MySQL 索引、事务、锁；了解 Redis 缓存策略 | Linux 基础'])
assert.equal(longSkillRows.length, 4, 'one long imported skill description must split into distinct resume rows')
assert.deepEqual(longSkillRows.map((item) => item.label), ['后端与框架', '数据与缓存', '前端开发', '工程与其他'])

const [pdfUtility, workspace] = await Promise.all([
  readFile(new URL('../src/utils/resumePdf.ts', import.meta.url), 'utf8'),
  readFile(new URL('../src/views/personal/WorkspacePage.vue', import.meta.url), 'utf8'),
])
const [quickCreate, templates, resumeTypes] = await Promise.all([
  readFile(new URL('../src/views/personal/QuickCreateResumePage.vue', import.meta.url), 'utf8'),
  readFile(new URL('../src/api/index.ts', import.meta.url), 'utf8'),
  readFile(new URL('../src/types/index.ts', import.meta.url), 'utf8'),
])
assert.match(pdfUtility, /printWindow\.print\(\)/, 'PDF export must use the browser print engine for reliable Chinese glyphs')
assert.match(pdfUtility, /printPreviewAsPdf/, 'PDF utility must provide a print-based PDF export')
assert.doesNotMatch(pdfUtility, /html2pdf\.js/, 'PDF export must not rasterize Chinese text through html2canvas')
assert.match(workspace, /ref="resumePreview"/, 'workspace preview must be the source of PDF export')
assert.match(workspace, /printResume/, 'workspace must route PDF export through native print')
assert.match(workspace, /changeTemplate\(\(\$event\.target/, 'workspace must expose a template selector')
assert.doesNotMatch(workspace, /showSkillsBar/, 'resume preview must not use subjective skill progress bars')
assert.doesNotMatch(workspace, /tpl-bg-primary-soft px-3 py-1 text-sm/, 'printed skills must not be rendered as color blocks')
assert.match(workspace, /tpl-skill-text/, 'skills must be rendered as printer-friendly text')
assert.match(workspace, /groupedTechnicalSkills/, 'technical skills must be grouped for resume preview')
assert.match(workspace, /tpl-skill-row/, 'skill categories must render as separate printer-friendly rows')
assert.match(workspace, /tpl-layout-business/, 'business template must have dedicated layout rules')
assert.match(workspace, /tpl-layout-creative/, 'creative template must have dedicated layout rules')
assert.match(workspace, /tpl-layout-academic/, 'academic template must have dedicated layout rules')
assert.doesNotMatch(workspace, /tpl-body-grid|tpl-sidebar/, 'resume preview must never render a two-column or sidebar body')
assert.doesNotMatch(workspace, /grid-template-columns:\s*(?:2fr|1fr 2fr|minmax\(10rem)/, 'resume body styles must not define two-column grids')
assert.doesNotMatch(workspace, /color-mix\s*\(/, 'html2canvas cannot export CSS color-mix functions')
assert.doesNotMatch(workspace, /\bcolor\s*\(/, 'html2canvas cannot export CSS color() functions')
assert.match(templates, /tpl-ats-single-column/, 'templates must include an ATS-friendly single-column layout')
assert.match(templates, /tpl-modern-sidebar/, 'templates must include a modern sidebar layout')
assert.match(templates, /tpl-executive-formal/, 'templates must include an executive formal layout')
assert.match(templates, /tpl-consulting-brief/, 'templates must include a consulting brief layout')
assert.match(templates, /tpl-product-editorial/, 'templates must include a product editorial layout')
assert.match(templates, /tpl-campus-fresh/, 'templates must include a campus graduate layout')
const builtInTemplateBlock = templates.slice(templates.indexOf('const BUILTIN_TEMPLATES'), templates.indexOf('export const templateApi'))
assert.doesNotMatch(builtInTemplateBlock, /layout:\s*'(?:two-column|sidebar)'/, 'all built-in resume templates must use a single-column layout')
assert.doesNotMatch(builtInTemplateBlock, /双栏布局|现代双栏|集中在侧栏/, 'template descriptions must not advertise removed two-column layouts')
assert.match(workspace, /tpl-layout-ats/, 'ATS template must have dedicated layout rules')
assert.match(workspace, /tpl-layout-modern-sidebar/, 'modern sidebar template must have dedicated layout rules')
assert.match(workspace, /tpl-layout-executive/, 'executive template must have dedicated layout rules')
assert.match(workspace, /tpl-layout-consulting/, 'consulting template must have dedicated layout rules')
assert.match(workspace, /tpl-layout-product/, 'product template must have dedicated layout rules')
assert.match(workspace, /tpl-layout-campus/, 'campus template must have dedicated layout rules')
assert.match(workspace, /tpl-identity-card/, 'resume preview must use a dedicated identity information layout')
assert.match(workspace, /tpl-photo-slot/, 'resume preview must reserve a professional photo position')
assert.match(workspace, /tpl-contact-grid/, 'resume preview must organize contact details outside the name heading')
assert.match(workspace, /sectionOrder/, 'workspace must persist a per-resume preview section order')
assert.match(workspace, /movePreviewSection/, 'workspace must allow moving resume sections')
assert.match(workspace, /restoreDefaultSectionOrder/, 'workspace must allow restoring the default section order')
assert.match(workspace, /v-for="section in orderedPreviewSections"/, 'preview must render resume sections from the configured order')
assert.doesNotMatch(workspace, /tpl-header-main.*flex items-center gap-4/, 'resume identity layout must not rely on the legacy title-row contact layout')
assert.match(quickCreate, /availability/, 'quick creation must capture availability')
assert.match(quickCreate, /portfolioLink/, 'quick creation must capture a portfolio link')
assert.match(quickCreate, /certifications/, 'quick creation must capture certifications')
assert.match(quickCreate, /projectTechStack/, 'quick creation must capture project technology')
assert.match(quickCreate, /selfIntroduction/, 'quick creation must capture a self introduction')
assert.match(resumeTypes, /certifications\??: string\[\]/, 'resume content must retain certifications')
assert.match(resumeTypes, /languages\??: string\[\]/, 'resume content must retain language abilities')
