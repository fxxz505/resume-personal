import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'

const reader = await readFile(new URL('../extension/content/job-reader.js', import.meta.url), 'utf8')
let listener
const elements = {
  h1: [{ innerText: '智慧水利需求分析师' }],
  '[data-company-name]': [{ innerText: '领雁科技' }],
  '[data-job-location]': [{ innerText: '深圳·南山区' }],
  '[data-job-description]': [{ innerText: '负责智慧水利产品需求分析、用户调研与跨团队协作。\n任职要求：具备数据分析或水利行业经验。' }],
}
const context = {
  location: { href: 'https://jobs.example.com/detail/42?source=search#description' },
  window: { location: { hostname: 'jobs.example.com' } },
  document: {
    title: '智慧水利需求分析师 - 招聘网站',
    body: { innerText: '首页 职位 校园 海归 简历优化\n智慧水利需求分析师\n领雁科技\n工作地点：深圳·南山区\n20-30K·14薪\n职位描述：负责智慧水利产品需求分析、用户调研与跨团队协作。\n任职要求：具备数据分析或水利行业经验。' },
    querySelectorAll(selector) { return elements[selector] || [] },
  },
  chrome: { runtime: { onMessage: { addListener(handler) { listener = handler } } } },
  Date,
}

vm.runInNewContext(reader, context)
let response
listener({ type: 'RESUMEPRO_CAPTURE_VISIBLE_JOB' }, null, (value) => { response = value })

assert.equal(response.success, true)
assert.equal(response.draft.position, '智慧水利需求分析师')
assert.equal(response.draft.company, '领雁科技')
assert.equal(response.draft.location, '深圳·南山区')
assert.equal(response.draft.salaryText, '20-30K·14薪')
assert.match(response.draft.jobDescription, /智慧水利产品需求分析/)
assert.doesNotMatch(response.draft.jobDescription, /首页 职位 校园/)
assert.equal(response.draft.sourceUrl, 'https://jobs.example.com/detail/42?source=search#description')
