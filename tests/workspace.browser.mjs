import assert from 'node:assert/strict'
import { chromium } from 'playwright'
import { preview } from 'vite'

const server = await preview({ preview: { host: '127.0.0.1', port: 0, open: false } })
let browser
try {
  browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH || undefined })
  const context = await browser.newContext({ viewport: { width: 1440, height: 930 }, serviceWorkers: 'block' })
  const page = await context.newPage()
  const errors = []
  page.on('pageerror', error => errors.push(error.message))
  page.on('dialog', dialog => dialog.accept())
  page.setDefaultTimeout(8000)
  const click = name => page.getByRole('button', { name, exact: true }).click()
  const library = () => page.evaluate(() => JSON.parse(localStorage.resumepro_resumes || '[]'))
  await page.goto(`http://127.0.0.1:${server.httpServer.address().port}/workspace`)
  await click('查看示例')
  await click('← 返回')
  assert.deepEqual(await library(), [])
  await click('查看示例')
  const style = page.getByLabel('示例模板')
  await style.locator('option').first().waitFor({ state: 'attached' })
  const ids = await style.locator('option').evaluateAll(options => options.map(o => o.value))
  assert.ok(ids.length > 1)
  await page.setViewportSize({ width: 375, height: 812 })
  for (const id of ids) {
    await style.selectOption(id)
    const overflow = await page.locator('.tpl-resume').evaluate(el => Math.max(el.scrollWidth - el.clientWidth, el.parentElement.scrollWidth - el.parentElement.clientWidth))
    assert.ok(overflow <= 1, `${id} overflows by ${overflow}px`)
  }
  await page.setViewportSize({ width: 1440, height: 930 })
  await click('复制并编辑')
  const name = page.locator('#basic-name')
  assert.equal(await name.inputValue(), '林知夏')
  assert.equal((await library()).length, 1)
  assert.equal((await library())[0].templateId, ids.at(-1))
  for (const [label, prefix, field] of [
    ['工作经历', 'exp', 'company'], ['教育背景', 'edu', 'school'], ['项目经历', 'proj', 'name'],
  ]) {
    const first = page.locator(`#${prefix}-0-${field}`)
    const second = page.locator(`#${prefix}-1-${field}`)
    const priorValue = await first.inputValue()
    const value = `新增${label}`
    await click(`添加${label}`)
    await second.waitFor()
    assert.ok(await second.evaluate(el => document.activeElement === el))
    await second.fill(value)
    await click(`上移${label} 2`)
    assert.equal(await first.inputValue(), value)
    assert.equal(await second.inputValue(), priorValue)
    await click('撤销编辑')
    assert.equal(await second.inputValue(), value)
    await click('重做编辑')
    await click(`删除${label} 1`)
    assert.equal(await first.inputValue(), priorValue)
    await click('撤销删除')
    assert.equal(await first.inputValue(), value)
    await click('预览')
    const previewText = await page.locator('.tpl-resume').innerText()
    assert.ok(previewText.includes(value) && previewText.indexOf(value) < previewText.indexOf(priorValue))
    await click('编辑')
    await click(`下移${label} 1`)
    assert.equal(await second.inputValue(), value)
    await click(`删除${label} 2`)
    assert.equal(await first.inputValue(), priorValue)
  }
  await name.fill('草稿')
  await page.getByText(/草稿已暂存/).waitFor()
  await page.getByLabel('选择简历风格').selectOption(ids[0])
  await page.waitForFunction(id => JSON.parse(localStorage.resumepro_resumes)[0].templateId === id, ids[0])
  assert.equal(await name.inputValue(), '草稿')
  await click('撤销编辑')
  await page.reload()
  assert.equal(await name.inputValue(), '林知夏')
  await name.fill('草稿')
  await page.keyboard.press('Control+k')
  const search = page.getByRole('combobox', { name: '搜索页面或功能' })
  await search.waitFor()
  assert.ok(await search.evaluate(el => el === document.activeElement))
  await search.press('ArrowUp')
  const choice = page.locator('#command-results [aria-selected=true]')
  assert.match(await choice.innerText(), /数据管理/)
  await search.press('ArrowDown')
  assert.match(await choice.innerText(), /工作台/)
  await search.fill('不存在的功能')
  await search.press('Enter')
  assert.ok(await search.isVisible())
  await search.fill('备份')
  assert.match(await choice.innerText(), /数据管理/)
  await search.dispatchEvent('keydown', { key: 'Enter', isComposing: true })
  assert.ok(await search.isVisible())
  await search.press('Control+s')
  assert.equal((await library())[0].content.basicInfo.name, '林知夏')
  await search.press('Escape')
  await search.waitFor({ state: 'hidden' })
  assert.ok(await name.evaluate(el => el === document.activeElement))
  const libraryBeforeDemo = await library()
  await page.keyboard.press('Control+k')
  await search.press('ArrowDown')
  await search.press('ArrowDown')
  assert.match(await choice.innerText(), /模板示例/)
  await search.press('Enter')
  await style.waitFor()
  const drafts = () => page.evaluate(() => localStorage.resumepro_workspace_drafts)
  const beforeDemo = await drafts()
  assert.match(beforeDemo, /草稿/)
  await style.selectOption(ids.at(-1))
  await click('下一个模板')
  await page.waitForURL(`**/demo?template=${ids[0]}`)
  await page.reload()
  assert.equal(await style.inputValue(), ids[0])
  assert.equal(await page.locator('.tpl-name').innerText(), '林知夏')
  assert.equal(await name.count(), 0)
  await click('上一个模板')
  await page.waitForURL(`**/demo?template=${ids.at(-1)}`)
  assert.deepEqual(await library(), libraryBeforeDemo)
  assert.equal(await drafts(), beforeDemo)
  await page.goBack()
  assert.equal(await name.inputValue(), '草稿')
  await page.locator('#basic-links').fill('https://example.org/work')
  await page.getByPlaceholder('https://example.com/project').fill('https://example.org/app')
  await name.fill('测试用户')
  await page.keyboard.press('Control+s')
  await page.getByText('已保存', { exact: true }).first().waitFor()
  await page.reload()
  assert.equal(await name.inputValue(), '测试用户')
  await page.locator('#edu-0-endDate').fill('2016-01')
  await click('打印 / 导出 PDF')
  const review = page.getByRole('region', { name: '投递前检查' })
  await review.getByText('结束月份早于开始月份').click()
  assert.equal(await page.evaluate(() => document.activeElement.id), 'edu-0-endDate')
  await page.locator('#edu-0-endDate').fill('2022-06')
  await click('预览')
  await review.getByRole('button', { name: /投递前检查/ }).click()
  assert.equal(await review.getByText('结束月份早于开始月份').count(), 0)
  await review.getByText('请核实示例中的成果数字').click()
  assert.equal(await page.evaluate(() => document.activeElement.id), 'proj-0-result')
  const { getDocument } = await import('pdfjs-dist/legacy/build/pdf.mjs')
  async function exportPages() {
    const popup = page.waitForEvent('popup')
    await click('打印 / 导出 PDF')
    await click('仍然导出 PDF')
    const sheet = await popup
    await sheet.locator('.tpl-name').waitFor()
    assert.equal(await sheet.locator('.preflight').count(), 0)
    assert.equal(await sheet.locator('.tpl-name').innerText(), '测试用户')
    assert.equal(await sheet.locator('.tpl-photo-slot').isVisible(), false)
    await sheet.waitForLoadState('load')
    const bytes = await sheet.pdf({ preferCSSPageSize: true })
    await sheet.close()
    const pdf = await getDocument({ data: new Uint8Array(bytes), verbosity: 0 }).promise
    const pages = []
    for (let i = 1; i <= pdf.numPages; i++) {
      const item = await pdf.getPage(i)
      assert.ok(Math.abs(item.view[2] - 595) < 2 && Math.abs(item.view[3] - 842) < 2)
      const text = (await item.getTextContent()).items.map(it => it.str).join('').replace(/\s/g, '')
      assert.ok(text.length > 0, `empty page ${i}`)
      pages.push({ text, links: (await item.getAnnotations()).map(a => a.url) })
    }
    await pdf.destroy()
    return pages
  }
  const storedBeforeReview = await library()
  const originalSummary = await page.locator('#basic-summary').inputValue()
  const privateText = 'Alpha[2]+总部，ABABA，测试用户，杭州，云杉协作科技，南溪大学，供应链异常看板，138-0013-8000，private@example.org，https://example.org/secret'
  await page.locator('#basic-summary').fill(privateText)
  await page.getByText(/草稿已暂存/).waitFor()
  const reviewDraft = await drafts()
  await click('预览')
  const privacy = page.getByRole('checkbox', { name: /隐私点评版/ })
  await privacy.check()
  const terms = page.getByLabel('额外隐藏的文字')
  const redactions = 'alpha[2]+\n+总部\nABA\nABA'
  await terms.fill(`${redactions}\n错误代号`)
  await page.getByText(/未找到，请检查拼写：错误代号/).waitFor()
  await page.getByText(/已匹配 3 \/ 4 项/).waitFor()
  await click('清空')
  assert.match(await page.locator('.tpl-summary').innerText(), /Alpha\[2\]\+总部/)
  await terms.fill(redactions)
  await page.getByText(/已匹配 3 \/ 3 项/).waitFor()
  assert.doesNotMatch(await page.locator('.tpl-summary').innerText(), /BA/)
  const sensitive = /Alpha|总部|ABABA|错误代号|测试用户|杭州|云杉协作科技|南溪大学|供应链异常看板|138-0013|example\.(org|com)|zhixia/
  assert.doesNotMatch(await page.locator('.tpl-resume').innerHTML(), sensitive)
  const reviewPopup = page.waitForEvent('popup')
  await click('导出点评版 PDF')
  const reviewSheet = await reviewPopup
  await reviewSheet.locator('.tpl-name').waitFor()
  assert.equal(await reviewSheet.title(), '简历点评版')
  assert.equal(await reviewSheet.locator('a, .tpl-contact-grid, .tpl-photo-slot').count(), 0)
  const reviewBytes = await reviewSheet.pdf({ preferCSSPageSize: true })
  await reviewSheet.close()
  const reviewPdf = await getDocument({ data: new Uint8Array(reviewBytes), verbosity: 0 }).promise
  assert.equal((await reviewPdf.getMetadata()).info.Title, '简历点评版')
  let reviewText = ''
  for (let i = 1; i <= reviewPdf.numPages; i++) {
    const item = await reviewPdf.getPage(i)
    reviewText += (await item.getTextContent()).items.map(it => it.str).join('').replace(/\s/g, '')
    assert.equal((await item.getAnnotations()).length, 0)
  }
  await reviewPdf.destroy()
  assert.doesNotMatch(reviewText, sensitive)
  assert.match(reviewText, /TypeScript/)
  assert.deepEqual(await library(), storedBeforeReview)
  assert.equal(await drafts(), reviewDraft)
  assert.equal(await page.evaluate(() => JSON.stringify(localStorage).includes('alpha[2]+')), false)
  await click('编辑')
  assert.equal(await page.locator('#basic-summary').inputValue(), privateText)
  await page.locator('#basic-summary').fill(originalSummary)
  const pages = await exportPages()
  assert.equal(pages.length, 1)
  assert.match(pages[0].text, /TypeScript/)
  assert.ok(pages[0].links.includes('https://example.org/work'))
  assert.ok(pages[0].links.includes('https://example.org/app'))
  await page.evaluate(() => {
    const list = JSON.parse(localStorage.resumepro_resumes)
    const content = list[0].content
    content.projects = Array.from({ length: 18 }, (_, i) => ({
      ...content.projects[0], name: `Project_${i}_Start`, result: `Project_${i}_End`,
    }))
    localStorage.resumepro_resumes = JSON.stringify(list)
  })
  await page.reload()
  await name.waitFor()
  const long = await exportPages()
  assert.ok(long.length > 1)
  for (let i = 0; i < 18; i++) {
    assert.ok(long.some(({ text }) => text.includes(`Project_${i}_Start`) && text.includes(`Project_${i}_End`)), `split or missing project ${i}`)
  }
  const prior = (await library())[0]
  const target = structuredClone(prior.content)
  target.basicInfo.email = 'previous@example.org'
  target.education[0].school = '另一所学校'
  target.certifications = ['示例证书']
  await page.evaluate(({ prior, target }) => {
    localStorage.resumepro_resume_versions = JSON.stringify([{
      id: 'initial', resumeId: prior.id, versionLabel: '初版', createdAt: prior.updatedAt,
      content: target, overallScore: 0,
    }])
  }, { prior, target })
  await page.goto(new URL('/versions', page.url()).href)
  await click('对比与恢复')
  const comparison = page.getByRole('region', { name: '版本差异' })
  await comparison.getByText('previous@example.org').waitFor()
  await comparison.getByText('另一所学校').waitFor()
  await comparison.getByText('示例证书').waitFor()
  assert.equal(await comparison.locator('article').count(), 3)
  await page.evaluate(resume => {
    localStorage.resumepro_workspace_drafts = JSON.stringify({ [resume.id]: { content: resume.content, savedAt: resume.updatedAt } })
  }, prior)
  await click('保存当前快照并恢复')
  await page.getByText(/工作台还有未保存的草稿/).waitFor()
  assert.deepEqual((await library())[0].content, prior.content)
  await page.evaluate(() => localStorage.removeItem('resumepro_workspace_drafts'))
  await click('保存当前快照并恢复')
  await comparison.waitFor({ state: 'hidden' })
  assert.deepEqual((await library())[0].content, target)
  await page.getByRole('button', { name: '对比与恢复' }).first().click()
  await click('保存当前快照并恢复')
  await comparison.waitFor({ state: 'hidden' })
  assert.deepEqual((await library())[0].content, prior.content)
  await page.goto(new URL('/data', page.url()).href)
  const upload = data => page.locator('input[type=file]').setInputFiles({
    name: 'backup.json', mimeType: 'application/json', buffer: Buffer.from(JSON.stringify(data)),
  })
  const original = await library()
  await upload({ resumes: [], workspaceDrafts: { broken: { content: null } } })
  await page.getByText(/备份文件不完整/).waitFor()
  assert.deepEqual(await library(), original)
  const backup = {
    resumes: [], favoriteJobs: ['sample-job'],
    encryptedModelSecret: { version: 1, salt: 'test', iv: 'test', ciphertext: 'test' },
  }
  await page.getByLabel('包含已加密的模型密钥').check()
  await upload(backup)
  await page.getByRole('cell', { name: '清空' }).waitFor()
  assert.equal(await page.getByLabel('同时覆盖本机的加密模型密钥').isChecked(), false)
  const other = await page.context().newPage()
  await other.goto(page.url())
  await other.evaluate(() => { localStorage.resumepro_favorite_jobs = '["other-tab"]' })
  await other.close()
  await click('确认覆盖导入')
  await page.getByText(/预览后本地数据已变化/).waitFor()
  assert.deepEqual(await library(), original)
  await upload(backup)
  await page.getByRole('cell', { name: '清空' }).waitFor()
  await page.evaluate(() => {
    const write = Storage.prototype.setItem
    Storage.prototype.setItem = function(key, value) {
      if (key === 'resumepro_favorite_jobs') {
        Storage.prototype.setItem = write
        if (localStorage.resumepro_resumes !== '[]') throw Error('Expected a partial write')
        window.partialWrite = true
        throw new DOMException('Full', 'QuotaExceededError')
      }
      write.call(this, key, value)
    }
  })
  await click('确认覆盖导入')
  await page.getByText(/导入失败，请检查/).waitFor()
  assert.equal(await page.evaluate(() => window.partialWrite), true)
  assert.deepEqual(await library(), original)
  const refreshed = page.waitForEvent('load')
  await click('确认覆盖导入')
  await refreshed
  assert.deepEqual(await library(), [])
  assert.equal(await page.evaluate(() => localStorage.resumepro_favorite_jobs), '["sample-job"]')
  assert.equal(await page.evaluate(() => localStorage.getItem('resumepro_encrypted_model_secret')), null)
  // Intercept a same-origin model endpoint; no external service or user key is needed.
  const ai = await browser.newPage({ serviceWorkers: 'block' })
  ai.setDefaultTimeout(8000)
  ai.on('pageerror', error => errors.push(error.message))
  await ai.goto(new URL('/workspace', page.url()).href)
  await ai.getByText('新建空白简历').click()
  const summary = ai.locator('#basic-summary')
  await summary.fill('负责订单系统开发')
  await ai.evaluate(() => {
    localStorage.resumepro_model_config = JSON.stringify({
      modelName: 'test', apiKey: 'local-fixture', baseUrl: location.origin + '/fixture',
    })
  })
  const generated = '负责订单系统开发，将处理效率提升 20%'
  await ai.route('**/fixture/chat/completions', route => route.fulfill({
    json: { choices: [{ message: { content: generated } }] },
  }))
  await ai.locator('.basic-fields').getByText('单独 AI 优化').click()
  const dialog = ai.getByRole('dialog', { name: '确认单项 AI 优化' })
  const apply = dialog.getByRole('button', { name: '创建快照并应用' })
  const confirm = dialog.getByRole('checkbox')
  await confirm.check()
  const revised = generated.replace('20%', '35%')
  await dialog.getByLabel('修改后的内容').fill(revised)
  assert.equal(await confirm.isChecked(), false)
  assert.equal(await apply.isDisabled(), true)
  await confirm.check()
  const snapshot = () => ai.evaluate(() => [localStorage.resumepro_resumes, localStorage.resumepro_resume_versions])
  const before = await snapshot()
  await ai.evaluate(() => {
    const write = Storage.prototype.setItem
    Storage.prototype.setItem = function(key, value) {
      if (key === 'resumepro_resumes') {
        Storage.prototype.setItem = write
        throw new DOMException('Full', 'QuotaExceededError')
      }
      write.call(this, key, value)
    }
  })
  await apply.click()
  await ai.getByText(/存储空间不足，原文和建议已保留/).waitFor()
  assert.deepEqual(await snapshot(), before)
  assert.equal(await summary.inputValue(), '负责订单系统开发')
  assert.equal(await dialog.getByLabel('修改后的内容').inputValue(), revised)
  await apply.click()
  await dialog.waitFor({ state: 'hidden' })
  assert.equal(await summary.inputValue(), revised)
  const [saved, versions] = (await snapshot()).map(value => JSON.parse(value))
  assert.equal(saved[0].content.basicInfo.summary, revised)
  assert.equal(versions.length, 1)
  assert.equal(versions[0].content.basicInfo.summary, '负责订单系统开发')
  const optimize = ai.locator('.basic-fields').getByText('单独 AI 优化')
  const delayed = Promise.withResolvers()
  await ai.route('**/fixture/chat/completions', route => delayed.resolve(route), { times: 1 })
  await optimize.click()
  const pending = await delayed.promise
  await summary.fill('用户在等待期间手动改写了简介')
  await pending.fulfill({ json: { choices: [{ message: { content: generated } }] } })
  await ai.getByText(/简历或原文已变更/).waitFor()
  assert.equal(await dialog.count(), 0)
  assert.equal(await summary.inputValue(), '用户在等待期间手动改写了简介')
  await ai.close()
  const tracking = await browser.newPage({ timezoneId: 'Asia/Shanghai', viewport: { width: 390, height: 844 }, serviceWorkers: 'block' })
  tracking.setDefaultTimeout(6000)
  tracking.on('pageerror', error => errors.push(error.message))
  await tracking.clock.install({ time: new Date('2026-12-19T23:55:00+08:00') })
  await tracking.goto(new URL('/tracking', page.url()).href)
  await tracking.getByText('暂无投递记录').waitFor()
  await tracking.evaluate(() => {
    localStorage.resumepro_applications = JSON.stringify([
      { id: 'a', company: '蓝杉科技', position: '前端工程师', currentStatus: 'applied' },
      { id: 'b', company: '南溪设计', position: '交互设计师', currentStatus: 'interviewing' },
    ])
    localStorage.resumepro_reminders = JSON.stringify([
      ['1', 'a', '询问进度', '2026-12-19T16:00:00+08:00'],
      ['2', 'a', '提交作品', '2026-12-19T23:59:00+08:00'],
      ['3', 'a', '发送附件', '2026-12-19T23:59:50+08:00'],
      ['orphan', 'deleted', '孤立提醒', '2026-12-18T09:00:00+08:00'],
      ['4', 'b', '面试准备', '2026-12-20T09:00:00+08:00'],
    ].map(([id, applicationId, title, remindAt]) => ({ id, applicationId, title, remindAt, status: 'pending' })))
  })
  await tracking.reload()
  const button = name => tracking.getByRole('button', { name, exact: true })
  await button('今天 1').click()
  await tracking.getByText(/提交作品/).waitFor()
  assert.equal(await button('交互设计师').count(), 0)
  await tracking.clock.fastForward(6 * 60 * 1000)
  await button('交互设计师').click()
  await button('改期').click()
  await tracking.getByLabel('提醒时间').fill('2026-12-21T10:00')
  await button('保存提醒').click()
  await button('完成提醒').click()
  await button('撤销完成').click()
  await button('关闭').click()
  await button('后续 1').click()
  await tracking.getByText(/面试准备/).waitFor()
  assert.ok(await tracking.evaluate(() => document.documentElement.scrollWidth <= innerWidth))
  await tracking.reload()
  await button('后续 1').click()
  await tracking.getByText(/面试准备/).waitFor()
  await tracking.goto(new URL('/analytics', page.url()).href)
  await tracking.getByText('蓝杉科技 · 询问进度').waitFor()
  assert.equal(await tracking.getByText(/孤立提醒|面试准备/).count(), 0)
  await tracking.clock.fastForward(24 * 60 * 60 * 1000)
  await tracking.getByText('南溪设计 · 面试准备').waitFor()
  // A submitted resume must remain viewable independently of the mutable library.
  await tracking.evaluate(resume => {
    const current = structuredClone(resume)
    current.content.basicInfo.name = '当前姓名'
    current.templateId = 'tpl-business-classic'
    resume.content.basicInfo.name = '投递姓名'
    resume.templateId = 'tpl-campus-fresh'
    localStorage.resumepro_resumes = JSON.stringify([current])
    localStorage.resumepro_applications = JSON.stringify([{
      id: 'submitted', company: '蓝杉科技', position: '产品开发', currentStatus: 'applied', appliedDate: '2026-12-01',
      resumeId: resume.id, submittedResume: resume, statusHistory: [],
    }])
  }, storedBeforeReview[0])
  await tracking.goto(new URL('/tracking', page.url()).href)
  await button('产品开发').click()
  await tracking.getByRole('link', { name: '查看投递快照' }).click()
  const submittedName = tracking.locator('.tpl-name')
  assert.equal(await submittedName.innerText(), '投递姓名')
  await tracking.getByText(/与当前已保存版本有 2 处差异/).click()
  const diff = tracking.getByRole('region', { name: '投递版本差异' })
  await diff.getByText(/当前姓名/).waitFor()
  assert.ok(await tracking.evaluate(() => document.documentElement.scrollWidth <= innerWidth))
  const printWindow = tracking.waitForEvent('popup')
  await button('打印快照').click()
  const printed = await printWindow
  assert.equal(await printed.locator('.tpl-name').innerText(), '投递姓名')
  assert.equal(await printed.locator('.tpl-layout-campus').count(), 1)
  assert.doesNotMatch(await printed.locator('body').innerText(), /当前姓名|当前已保存/)
  await printed.close()
  assert.deepEqual(await tracking.evaluate(() => JSON.parse(localStorage.resumepro_resumes).map(r => r.content.basicInfo.name)), ['当前姓名'])
  await tracking.evaluate(() => { localStorage.resumepro_resumes = '[]' })
  await tracking.reload()
  await tracking.getByText(/原简历已不在简历库/).waitFor()
  assert.equal(await submittedName.innerText(), '投递姓名')
  await tracking.goto(new URL('/tracking/missing/resume', page.url()).href)
  await tracking.getByText(/未找到投递快照/).waitFor()
  assert.equal(await submittedName.count(), 0)
  assert.equal(await tracking.evaluate(() => localStorage.resumepro_resumes), '[]')
  await tracking.close()
  const offline = await browser.newContext()
  const cached = await offline.newPage()
  cached.setDefaultTimeout(12000)
  await cached.goto(new URL('/workspace', page.url()).href)
  await cached.waitForFunction(() => navigator.serviceWorker.controller?.state === 'activated')
  await cached.getByText('可离线编辑').waitFor()
  await offline.setOffline(true)
  await cached.getByText('正在离线编辑').waitFor()
  await cached.reload()
  await cached.getByText('新建空白简历').click()
  await cached.locator('#basic-name').fill('Offline')
  await cached.keyboard.press('Control+s')
  await cached.getByText('已保存', { exact: true }).first().waitFor()
  await cached.reload()
  assert.equal(await cached.locator('#basic-name').inputValue(), 'Offline')
  await offline.close()
  assert.deepEqual(errors, [])
  console.log(`Passed: ${ids.length} mobile templates, sample isolation, draft undo, save, PDF, backup conflict and rollback, AI review and retry, follow-up scheduling, offline save and reload`)
} finally {
  await browser?.close()
  await server.close()
}
