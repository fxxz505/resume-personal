const MAX_DESCRIPTION_LENGTH = 6000

const TITLE_SELECTORS = [
  '[data-job-title]',
  '[data-position-title]',
  '[class*="job-title"]',
  '[class*="position-title"]',
  'h1',
]

const COMPANY_SELECTORS = [
  '[data-company-name]',
  '[data-company]',
  '[class*="company-name"]',
  '[class*="companyName"]',
  '[class*="company-info"] a',
]

const LOCATION_SELECTORS = [
  '[data-job-location]',
  '[data-location]',
  '[class*="job-location"]',
  '[class*="jobLocation"]',
  '[class*="work-location"]',
  '[class*="address"]',
]

const SALARY_SELECTORS = [
  '[data-job-salary]',
  '[data-salary]',
  '[class*="job-salary"]',
  '[class*="salary"]',
]

const DESCRIPTION_SELECTORS = [
  '[data-job-description]',
  '[data-description]',
  '[class*="job-description"]',
  '[class*="jobDescription"]',
  '[class*="job-detail"]',
  '[class*="job-content"]',
  'article',
]

const CITY_PATTERN = /(?:\u5317\u4eac|\u4e0a\u6d77|\u5e7f\u5dde|\u6df1\u5733|\u676d\u5dde|\u6210\u90fd|\u6b66\u6c49|\u5357\u4eac|\u82cf\u5dde|\u91cd\u5e86|\u5929\u6d25|\u897f\u5b89|\u957f\u6c99|\u53a6\u95e8|\u9752\u5c9b|\u5927\u8fde|\u90d1\u5dde|\u5408\u80a5|\u6d4e\u5357|\u798f\u5dde|\u5b81\u6ce2|\u65e0\u9521|\u4f5b\u5c71|\u4e1c\u839e|\u73e0\u6d77|\u8fdc\u7a0b|\u5f02\u5730|\u5168\u56fd)(?:\u5e02|\u533a|\u53bf|\u5f00\u53d1\u533a|[\u00b7\-\s][\u4e00-\u9fa5]{1,8})?/
const SALARY_PATTERN = /\d+(?:\.\d+)?\s*(?:[-~\u81f3]\s*\d+(?:\.\d+)?)?\s*(?:[kK]|\u5343|\u4e07)(?:\s*[xX*]\s*\d+|\s*[\u00b7.]\s*\d+\s*\u85aa)?/
const LOCATION_LABEL_PATTERN = /(?:\u5de5\u4f5c\u5730\u70b9|\u5de5\u4f5c\u5730\u5740|\u529e\u516c\u5730\u70b9|\u5730\u70b9|\u57ce\u5e02)\s*[:\uff1a]?\s*([^\n|]{2,80})/i
const COMPANY_LABEL_PATTERN = /(?:\u516c\u53f8|\u62db\u8058\u4f01\u4e1a|\u6240\u5c5e\u516c\u53f8)\s*[:\uff1a]?\s*([^\n|]{2,80})/i
const DESCRIPTION_LABEL_PATTERN = /(?:\u804c\u4f4d\u63cf\u8ff0|\u5c97\u4f4d\u804c\u8d23|\u5de5\u4f5c\u804c\u8d23|\u804c\u4f4d\u804c\u8d23)\s*[:\uff1a]?\s*([\s\S]{40,6000})/i
const STOP_DESCRIPTION_PATTERN = /(?:\u4efb\u804c\u8981\u6c42|\u5c97\u4f4d\u8981\u6c42|\u804c\u4f4d\u8981\u6c42|\u798f\u5229\u5f85\u9047|\u516c\u53f8\u4ecb\u7ecd)\s*[:\uff1a]?/i

function visibleText(element) {
  return element?.innerText?.replace(/\r/g, '').replace(/[\t ]+/g, ' ').replace(/\n{3,}/g, '\n\n').trim() || ''
}

function firstVisibleText(selectors) {
  for (const selector of selectors) {
    for (const element of document.querySelectorAll(selector)) {
      const value = visibleText(element)
      if (value) return value
    }
  }
  return ''
}

function firstLineMatching(text, pattern) {
  return text.split('\n').find((line) => pattern.test(line))?.trim() || ''
}

function singleLine(value) {
  return value.replace(/\s+/g, ' ').trim()
}

function extractCompany(bodyText) {
  const selected = singleLine(firstVisibleText(COMPANY_SELECTORS))
  if (selected) return selected.slice(0, 120)
  return singleLine(bodyText.match(COMPANY_LABEL_PATTERN)?.[1] || '').slice(0, 120)
}

function extractLocation(bodyText) {
  const selected = singleLine(firstVisibleText(LOCATION_SELECTORS))
  const labelled = singleLine(bodyText.match(LOCATION_LABEL_PATTERN)?.[1] || '')
  const source = selected || labelled || firstLineMatching(bodyText, CITY_PATTERN)
  const match = source.match(CITY_PATTERN)
  return (match?.[0] || source).slice(0, 80)
}

function extractSalary(bodyText) {
  const selected = singleLine(firstVisibleText(SALARY_SELECTORS))
  const fromSelector = selected.match(SALARY_PATTERN)?.[0]
  if (fromSelector) return fromSelector.slice(0, 80)
  const line = firstLineMatching(bodyText, SALARY_PATTERN)
  return (line.match(SALARY_PATTERN)?.[0] || '').slice(0, 80)
}

function extractDescription(bodyText) {
  const selected = firstVisibleText(DESCRIPTION_SELECTORS)
  if (selected.length >= 40) return selected.slice(0, MAX_DESCRIPTION_LENGTH)

  const labelled = bodyText.match(DESCRIPTION_LABEL_PATTERN)?.[1] || ''
  if (labelled) {
    const end = labelled.search(STOP_DESCRIPTION_PATTERN)
    return labelled.slice(0, end >= 0 ? end : MAX_DESCRIPTION_LENGTH).trim()
  }
  return ''
}

function captureVisibleJob() {
  const bodyText = visibleText(document.body).slice(0, 18000)
  const title = singleLine(firstVisibleText(TITLE_SELECTORS) || document.title).slice(0, 120)

  return {
    source: 'extension',
    sourcePlatform: window.location.hostname,
    sourceUrl: location.href,
    company: extractCompany(bodyText),
    position: title,
    location: extractLocation(bodyText),
    salaryText: extractSalary(bodyText),
    experienceText: firstLineMatching(bodyText, /(?:\u7ecf\u9a8c|\u5de5\u4f5c\u5e74\u9650|\u5e94\u5c4a|\u5b9e\u4e60|\d+\s*[-~\u81f3]\s*\d+\s*\u5e74)/).slice(0, 80),
    educationText: firstLineMatching(bodyText, /(?:\u5b66\u5386|\u672c\u79d1|\u7855\u58eb|\u535a\u58eb|\u5927\u4e13)/).slice(0, 80),
    jobDescription: extractDescription(bodyText),
    capturedAt: new Date().toISOString(),
  }
}

chrome.runtime.onMessage.addListener((message, _sender, sendResponse) => {
  if (message?.type !== 'RESUMEPRO_CAPTURE_VISIBLE_JOB') return undefined
  sendResponse({ success: true, draft: captureVisibleJob() })
  return undefined
})
