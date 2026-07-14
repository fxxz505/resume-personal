const MESSAGE_TYPE = 'RESUMEPRO_EXTENSION_SAVE'
const RESULT_TYPE = 'RESUMEPRO_EXTENSION_SAVE_RESULT'
const QUEUE_KEY = 'resumeproOfflineQueue'
const DRAFT_KEY = 'resumeproJobDrafts'
let draft = null

const pairingPanel = document.querySelector('#pairing-panel')
const jobPanel = document.querySelector('#job-panel')
const pairingCode = document.querySelector('#pairing-code')
const jobForm = document.querySelector('#job-form')
const status = document.querySelector('#global-status')
const savePairingButton = document.querySelector('#save-pairing')
const changePairingButton = document.querySelector('#change-pairing')
const captureButton = document.querySelector('#capture')
const submitButton = document.querySelector('#submit')
const retryQueueButton = document.querySelector('#retry-queue')
const clearQueueButton = document.querySelector('#clear-queue')

function normalizeJobUrl(value) {
  try {
    const url = new URL(value)
    url.hash = ''
    for (const key of [...url.searchParams.keys()]) {
      if (/^(utm_[^=]+|spm|from|source|ref|referer|track|tracking)$/i.test(key)) url.searchParams.delete(key)
    }
    url.pathname = url.pathname.replace(/\/+$/, '') || '/'
    return url.toString()
  } catch { return value.trim() }
}

function setStatus(message, type = 'info') {
  status.textContent = message || '等待操作'
  status.className = `status ${type}`
}

function setButtonBusy(button, busy) {
  if (!button) return
  button.disabled = busy
  button.setAttribute('aria-busy', String(busy))
}

function runAction(action, options = {}) {
  const { button } = options
  setButtonBusy(button, true)
  return Promise.resolve()
    .then(action)
    .catch((error) => {
      setStatus(error instanceof Error ? error.message : '操作失败，请重试。', 'error')
    })
    .finally(() => setButtonBusy(button, false))
}

function idempotencyKey() {
  return crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random()}`
}

async function storageGet(key, fallback) {
  const result = await chrome.storage.local.get({ [key]: fallback })
  return result[key]
}

async function getCurrentTab() {
  const [tab] = await chrome.tabs.query({ active: true, currentWindow: true })
  if (!tab?.id || !tab.url?.startsWith('http')) throw new Error('请在普通职位详情网页中使用插件')
  return tab
}

async function currentDraftId() {
  const tab = await getCurrentTab()
  return normalizeJobUrl(tab.url)
}

function collectFormDraft() {
  if (!draft) return null
  const formData = new FormData(jobForm)
  return {
    ...draft,
    company: String(formData.get('company') || '').trim(),
    position: String(formData.get('position') || '').trim(),
    location: String(formData.get('location') || '').trim(),
    salaryText: String(formData.get('salaryText') || '').trim(),
    sourcePlatform: String(formData.get('sourcePlatform') || '').trim(),
    jobDescription: String(formData.get('jobDescription') || '').trim(),
    notes: String(formData.get('notes') || '').trim(),
  }
}

async function saveDraft() {
  const value = collectFormDraft()
  if (!value) return
  const drafts = await storageGet(DRAFT_KEY, {})
  const key = value.normalizedJobUrl || await currentDraftId()
  await chrome.storage.local.set({ [DRAFT_KEY]: { ...drafts, [key]: { ...value, savedAt: new Date().toISOString() } } })
}

async function restoreDraft() {
  let key = ''
  try { key = await currentDraftId() } catch { return false }
  const drafts = await storageGet(DRAFT_KEY, {})
  const saved = drafts[key]
  if (!saved) return false
  draft = saved
  fillDraft(saved)
  jobForm.hidden = false
  setStatus('已恢复本页暂存草稿，可继续编辑或确认收藏。', 'success')
  return true
}

async function clearDraft() {
  if (!draft) return
  const drafts = await storageGet(DRAFT_KEY, {})
  const key = draft.normalizedJobUrl || normalizeJobUrl(draft.sourceUrl)
  if (!(key in drafts)) return
  delete drafts[key]
  await chrome.storage.local.set({ [DRAFT_KEY]: drafts })
}

async function refreshView() {
  const code = await storageGet('resumeproPairingCode', '')
  pairingPanel.hidden = Boolean(code)
  jobPanel.hidden = !code
  if (code) {
    await refreshQueue()
    await restoreDraft()
  }
}

async function refreshQueue() {
  const queue = await storageGet(QUEUE_KEY, [])
  const panel = document.querySelector('#queue-panel')
  panel.hidden = queue.length === 0
  document.querySelector('#queue-count').textContent = `有 ${queue.length} 条已确认记录等待发送。`
}

async function captureCurrentTab() {
  setStatus('正在读取当前页面可见信息…')
  const tab = await getCurrentTab()
  await chrome.scripting.executeScript({ target: { tabId: tab.id }, files: ['content/job-reader.js'] })
  const result = await chrome.tabs.sendMessage(tab.id, { type: 'RESUMEPRO_CAPTURE_VISIBLE_JOB' })
  if (!result?.success) throw new Error('无法读取当前页面')
  // Keep the exact recruiting-page URL for reopening; normalize only for draft storage and deduplication.
  draft = {
    ...result.draft,
    sourceUrl: result.draft.sourceUrl,
    normalizedJobUrl: normalizeJobUrl(result.draft.sourceUrl),
  }
  fillDraft(draft)
  jobForm.hidden = false
  await saveDraft()
  setStatus('请核对并编辑后确认保存。', 'success')
}

function fillDraft(value) {
  for (const [key, fieldValue] of Object.entries(value)) {
    const field = jobForm.elements.namedItem(key)
    if (field && typeof fieldValue === 'string') field.value = fieldValue
  }
  document.querySelector('#source-url').textContent = value.sourceUrl
}

async function findWorkspaceTab() {
  const tabs = await chrome.tabs.query({ url: ['http://localhost:*/*', 'http://127.0.0.1:*/*'] })
  for (const tab of tabs) {
    if (!tab.id || tab.url?.includes('/h2-console')) continue
    if (await verifyWorkspace(tab.id)) return tab
  }
  return undefined
}

async function verifyWorkspace(tabId) {
  try {
    await chrome.scripting.executeScript({ target: { tabId }, files: ['content/workbench-bridge.js'] })
    const response = await chrome.tabs.sendMessage(tabId, { type: 'RESUMEPRO_EXTENSION_PING' })
    return response?.success === true && response.app === 'resumepro-personal'
  } catch {
    return false
  }
}

function waitForWorkspaceResult(workspaceTabId) {
  return new Promise((resolve, reject) => {
    const timeout = setTimeout(() => reject(new Error('未收到工作台响应，请确认 ResumePro 页面已打开且配对码有效')), 4000)
    const listener = (message, sender) => {
      if (message?.type !== RESULT_TYPE || sender?.tab?.id !== workspaceTabId) return
      clearTimeout(timeout)
      chrome.runtime.onMessage.removeListener(listener)
      message.payload?.success ? resolve(message.payload.result) : reject(new Error(message.payload?.error || '保存失败'))
    }
    chrome.runtime.onMessage.addListener(listener)
  })
}

async function submitRequest(request) {
  const workspace = await findWorkspaceTab()
  if (!workspace?.id) throw new Error('未找到已打开的 ResumePro 页面。请先打开本地网站并完成配对后重试')
  const pending = waitForWorkspaceResult(workspace.id)
  await chrome.tabs.sendMessage(workspace.id, { type: 'RESUMEPRO_EXTENSION_FORWARD_SAVE', payload: request })
  return pending
}

async function queueRequest(request) {
  const queue = await storageGet(QUEUE_KEY, [])
  queue.push({ ...request, queuedAt: new Date().toISOString() })
  await chrome.storage.local.set({ [QUEUE_KEY]: queue })
  await refreshQueue()
}

async function submitForm(event) {
  event.preventDefault()
  const formData = new FormData(jobForm)
  const code = await storageGet('resumeproPairingCode', '')
  const request = {
    pairingCode: code,
    action: 'save_favorite',
    userConfirmedAt: new Date().toISOString(),
    idempotencyKey: idempotencyKey(),
    draft: {
      ...draft,
      sourceUrl: draft.sourceUrl,
      company: String(formData.get('company') || '').trim(),
      position: String(formData.get('position') || '').trim(),
      location: String(formData.get('location') || '').trim(),
      salaryText: String(formData.get('salaryText') || '').trim(),
      sourcePlatform: String(formData.get('sourcePlatform') || '').trim(),
      jobDescription: String(formData.get('jobDescription') || '').trim(),
      notes: String(formData.get('notes') || '').trim(),
    },
  }
  try {
    setStatus('正在保存到职位收藏…')
    const result = await submitRequest(request)
    await clearDraft()
    setStatus(result.created ? '已保存到职位收藏。' : '该职位已在收藏中，未创建重复记录。', 'success')
  } catch (error) {
    await queueRequest(request)
    setStatus(`${error.message} 已加入待发送队列。`, 'error')
  }
}

async function retryQueue() {
  const queue = await storageGet(QUEUE_KEY, [])
  const remaining = []
  for (const request of queue) {
    try { await submitRequest(request) } catch { remaining.push(request) }
  }
  await chrome.storage.local.set({ [QUEUE_KEY]: remaining })
  await refreshQueue()
  setStatus(remaining.length ? '仍有记录未发送，请确认工作台已打开。' : '待发送记录已处理。', remaining.length ? 'error' : 'success')
}

savePairingButton.addEventListener('click', () => runAction(async () => {
  const code = pairingCode.value.trim().toUpperCase()
  if (!/^[A-Z0-9]{8}$/.test(code)) {
    setStatus('请输入 8 位字母或数字配对码。', 'error')
    return
  }
  await chrome.storage.local.set({ resumeproPairingCode: code })
  await refreshView()
  setStatus('配对码已保存，可以读取当前职位页面。', 'success')
}, { button: savePairingButton }))

changePairingButton.addEventListener('click', () => runAction(async () => {
  await chrome.storage.local.remove('resumeproPairingCode')
  pairingCode.value = ''
  await refreshView()
  setStatus('已清除原配对码，请输入新的配对码。', 'info')
}, { button: changePairingButton }))

captureButton.addEventListener('click', () => runAction(captureCurrentTab, {
  button: captureButton,
}))

retryQueueButton.addEventListener('click', () => runAction(retryQueue, {
  button: retryQueueButton,
}))

clearQueueButton.addEventListener('click', () => runAction(async () => {
  await chrome.storage.local.set({ [QUEUE_KEY]: [] })
  await refreshQueue()
  setStatus('待发送队列已清空。', 'success')
}, { button: clearQueueButton }))

jobForm.addEventListener('submit', (event) => {
  event.preventDefault()
  return runAction(() => submitForm(event), {
    button: submitButton,
  })
})
jobForm.addEventListener('input', () => { void saveDraft() })
refreshView().catch((error) => setStatus(error instanceof Error ? error.message : '插件初始化失败，请重新打开。', 'error'))
