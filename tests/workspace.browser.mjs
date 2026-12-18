import assert from 'node:assert/strict'
import { chromium } from 'playwright'
import { preview } from 'vite'

const server = await preview({ preview: { host: '127.0.0.1', port: 0, open: false } })
let browser
try {
  browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH || undefined })
  const page = await browser.newPage({ viewport: { width: 1440, height: 930 }, serviceWorkers: 'block' })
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
  await name.fill('草稿')
  await page.getByText(/草稿已暂存/).waitFor()
  await page.getByLabel('选择简历风格').selectOption(ids[0])
  await page.waitForFunction(id => JSON.parse(localStorage.resumepro_resumes)[0].templateId === id, ids[0])
  assert.equal(await name.inputValue(), '草稿')
  await click('撤销编辑')
  await page.reload()
  assert.equal(await name.inputValue(), '林知夏')
  await page.locator('#basic-links').fill('https://example.org/work')
  await page.getByPlaceholder('https://example.com/project').fill('https://example.org/app')
  await name.fill('测试用户')
  await page.keyboard.press('Control+s')
  await page.getByText('已保存', { exact: true }).first().waitFor()
  await page.reload()
  assert.equal(await name.inputValue(), '测试用户')
  const { getDocument } = await import('pdfjs-dist/legacy/build/pdf.mjs')
  async function exportPages() {
    const popup = page.waitForEvent('popup')
    await click('打印 / 导出 PDF')
    const sheet = await popup
    await sheet.locator('.tpl-name').waitFor()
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
  assert.deepEqual(errors, [])
  console.log(`Passed: ${ids.length} mobile templates, sample isolation, draft undo, save, PDF`)
} finally {
  await browser?.close()
  await server.close()
}
