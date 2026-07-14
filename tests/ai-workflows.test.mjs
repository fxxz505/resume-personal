import assert from 'node:assert/strict'
import { buildModelEndpoints, extractModelIds } from '../src/utils/modelDiscovery.ts'
import { buildAnalyticsContext } from '../src/utils/analyticsContext.ts'
import { chooseWinner, getVariantMetrics } from '../src/utils/abTestMetrics.ts'
import { renderMarkdown } from '../src/utils/markdown.ts'
import { normalizeSuggestionSection, getSuggestionTargetLabel } from '../src/utils/suggestionTarget.ts'
import { retainRecentBackups } from '../src/utils/autoBackup.ts'
import { readFile } from 'node:fs/promises'

assert.equal(normalizeSuggestionSection('技能'), 'skills.technical')
assert.equal(normalizeSuggestionSection('专业技能'), 'skills.technical')
assert.equal(normalizeSuggestionSection('项目经历 2'), 'projects[1].description')
assert.equal(normalizeSuggestionSection('工作经历'), 'experience[0].bullets')
assert.equal(normalizeSuggestionSection('基本信息'), null)
assert.equal(getSuggestionTargetLabel('skills.technical'), '技术技能')
assert.deepEqual(
  retainRecentBackups([
    { createdAt: '2026-07-01T00:00:00.000Z' },
    { createdAt: '2026-07-03T00:00:00.000Z' },
    { createdAt: '2026-07-02T00:00:00.000Z' },
    { createdAt: '2026-07-04T00:00:00.000Z' },
  ]).map((item) => item.createdAt),
  ['2026-07-04T00:00:00.000Z'],
  'automatic backups must retain only the newest full checkpoint',
)

assert.deepEqual(buildModelEndpoints('https://proxy.example/v1/'), ['https://proxy.example/v1/models'])
assert.deepEqual(buildModelEndpoints('https://proxy.example/api/anthropic'), [
  'https://proxy.example/api/anthropic/models',
  'https://proxy.example/api/anthropic/v1/models',
  'https://proxy.example/v1/models',
  'https://proxy.example/models',
])
assert.deepEqual(extractModelIds({ data: [{ id: 'gpt-4o' }, { id: 'gpt-4o-mini' }, { id: 'gpt-4o' }] }), ['gpt-4o', 'gpt-4o-mini'])

const context = buildAnalyticsContext([
  { company: 'A', position: 'Frontend', channel: 'manual', currentStatus: 'interviewing', appliedDate: '2026-07-01' },
  { company: 'B', position: 'Engineer', channel: 'referral', currentStatus: 'offer', appliedDate: '2026-07-02' },
], [{ company: 'A', position: 'Frontend', interviewDate: '2026-07-05', interviewType: 'technical', overallRating: 4, outcome: 'passed', selfReflection: '', improvementNotes: '' }])

assert.deepEqual(context.summary, {
  totalApplications: 2,
  interviewingApplications: 2,
  offers: 1,
  interviewReviews: 1,
  passedReviews: 1,
  averageInterviewRating: 4,
})

const analyticsPage = await readFile(new URL('../src/views/personal/AnalyticsPage.vue', import.meta.url), 'utf8')
const appStore = await readFile(new URL('../src/stores/app.ts', import.meta.url), 'utf8')
const customizationApi = await readFile(new URL('../src/api/index.ts', import.meta.url), 'utf8')
assert.match(analyticsPage, /@click="generateAiAnalysis"/, 'AI analysis must require a user click')
assert.match(appStore, /async function analyzeAnalytics\(\)/, 'store must expose the requested AI analysis action')
assert.match(customizationApi, /appliedResumeId/, 'customized applications must keep a dedicated resume version for tracking')
assert.match(customizationApi, /variantA/, 'A/B tests must retain separate variant records')

assert.deepEqual(getVariantMetrics({ sent: 10, viewed: 6, interviewed: 3, offered: 1 }), { viewRate: 60, interviewRate: 30, offerRate: 10 })
assert.equal(chooseWinner({ sent: 10, viewed: 8, interviewed: 5, offered: 0 }, { sent: 10, viewed: 8, interviewed: 2, offered: 0 }), 'A')
const renderedMarkdown = renderMarkdown('## 建议\n\n- **突出项目**\n- `Vue3`\n\n---\n\n&lt;script&gt;')
assert.match(renderedMarkdown, /<h2>建议<\/h2>/, 'chat Markdown must render headings')
assert.match(renderedMarkdown, /<strong>突出项目<\/strong>/, 'chat Markdown must render emphasis')
assert.match(renderedMarkdown, /<code>Vue3<\/code>/, 'chat Markdown must render inline code')
assert.match(renderedMarkdown, /&amp;lt;script&amp;gt;/, 'chat Markdown must escape source HTML before rendering')
const fencedMarkdown = renderMarkdown('```json\n{\n  "mode": "stream"\n}\n```\n\n#### 方式 C：其他工具\n\n- 使用 `stream` 模块')
assert.match(fencedMarkdown, /<pre><code class="language-json">/, 'chat Markdown must render fenced code blocks')
assert.match(fencedMarkdown, /<h4>方式 C：其他工具<\/h4>/, 'chat Markdown must render level-four headings after a code block')
assert.doesNotMatch(fencedMarkdown, /```|#### 方式 C/, 'chat Markdown must not leak Markdown markers into rendered output')

const layout = await readFile(new URL('../src/views/personal/PersonalLayout.vue', import.meta.url), 'utf8')
const routes = await readFile(new URL('../src/router/index.ts', import.meta.url), 'utf8')
const customizationPage = await readFile(new URL('../src/views/personal/CustomizationPage.vue', import.meta.url), 'utf8')
const abTestPage = await readFile(new URL('../src/views/personal/ABTestPage.vue', import.meta.url), 'utf8')
const reviewPage = await readFile(new URL('../src/views/personal/InterviewReviewPage.vue', import.meta.url), 'utf8')
const chatPage = await readFile(new URL('../src/views/personal/ChatPage.vue', import.meta.url), 'utf8')
const versionsPage = await readFile(new URL('../src/views/personal/VersionsPage.vue', import.meta.url), 'utf8')
const dataPage = await readFile(new URL('../src/views/personal/DataPage.vue', import.meta.url), 'utf8')
const modelPage = await readFile(new URL('../src/views/personal/ModelConfigPage.vue', import.meta.url), 'utf8')
const quickCreatePage = await readFile(new URL('../src/views/personal/QuickCreateResumePage.vue', import.meta.url), 'utf8')
const workspacePage = await readFile(new URL('../src/views/personal/WorkspacePage.vue', import.meta.url), 'utf8')
const importReviewDialog = await readFile(new URL('../src/components/ResumeImportReviewDialog.vue', import.meta.url), 'utf8')
const aiApi = await readFile(new URL('../src/api/index.ts', import.meta.url), 'utf8')
const autoBackupApi = aiApi.slice(aiApi.indexOf('async createAutoBackup()'), aiApi.indexOf('async listAutoBackups()'))
const authApi = aiApi.slice(aiApi.indexOf('export const authApi'), aiApi.indexOf('// ========== '))
const httpApi = await readFile(new URL('../src/api/http.ts', import.meta.url), 'utf8')
for (const path of ['/interview-questions', '/offers']) {
  assert.doesNotMatch(layout, new RegExp(`path: '${path}'`), `${path} navigation must be removed`)
  assert.doesNotMatch(routes, new RegExp(`path: '${path.slice(1)}'`), `${path} route must be removed`)
}

assert.match(routes, /path: 'quick-create'/, 'quick resume creation must have its own route')
assert.match(quickCreatePage, /@click="expandProjectWithAi"/, 'AI project expansion must require an explicit user click')
assert.match(quickCreatePage, /createQuickResume/, 'quick resume page must save its draft through the local store')
assert.doesNotMatch(quickCreatePage, /不会生成技能进度条/, 'quick creation must not show the removed skill-progress copy')
assert.match(quickCreatePage, /academicPerformanceOptions/, 'education performance must use selectable options')
assert.match(quickCreatePage, /form\.honors\.push/, 'awards and honors must support adding multiple entries')
assert.match(quickCreatePage, /customTechnicalSkills/, 'added technical skills must be rendered as selected entries')
assert.match(quickCreatePage, /removeValue\(form\.technicalSkills/, 'added technical skills must be removable')
assert.match(appStore, /async function createQuickResume\(/, 'quick resume drafts must be saved through the store')
assert.match(workspacePage, /printPreviewAsPdf\(resumePreview\.value, resume\)/, 'resume export must print the selected preview directly')
assert.match(workspacePage, /打印\s*\/\s*导出 PDF/, 'workspace must make the print-to-PDF action explicit')
assert.match(workspacePage, /accept="application\/pdf,\.pdf"/, 'workspace must expose a PDF resume upload input')
assert.match(workspacePage, /api\.resumes\.prepareImport\(file\)/, 'workspace upload must create a reviewable local import draft')
assert.match(workspacePage, /store\.createResume\(/, 'confirmed import drafts must persist through the local store')
assert.match(aiApi, /async streamChat\(/, 'AI API must expose the chat action')
assert.match(aiApi, /const resume = await resumeApi\.getById\(resumeId\)/, 'workspace analysis must use the local resume instead of the backend API')
assert.doesNotMatch(aiApi.slice(aiApi.indexOf('async analyze('), aiApi.indexOf('async applySuggestion(')), /request\(/, 'workspace analysis must not require an authenticated backend request')
assert.match(aiApi.slice(aiApi.indexOf('async analyze('), aiApi.indexOf('async applySuggestion(')), /await callLLM\(/, 'configured local models must run AI optimization after the user clicks the button')
const applySuggestionApi = aiApi.slice(aiApi.indexOf('async applySuggestion('), aiApi.indexOf('async rewriteSection('))
assert.match(applySuggestionApi, /await resumeApi\.getById\(resumeId\)/, 'applying a suggestion must load the local resume')
assert.match(applySuggestionApi, /return resumeApi\.update\(resumeId/, 'applying a suggestion must persist the local update')
assert.doesNotMatch(applySuggestionApi, /request\(/, 'applying a suggestion must not require the authenticated backend')
assert.match(applySuggestionApi, /section === 'projects'/, 'project suggestions must be applicable instead of failing')
assert.match(applySuggestionApi, /section === 'basicInfo\.email'/, 'contact suggestions must have a safe local handling path')
assert.match(aiApi, /normalizeSuggestionSection/, 'AI suggestions must normalize model-generated field labels')
assert.doesNotMatch(applySuggestionApi, /该建议需要在编辑区手动确认后应用/, 'a confirmed suggestion must not fail with the obsolete manual-confirmation error')
assert.match(workspacePage, /const updated = await store\.applySuggestion\(suggestionId, editedValue\)/, 'workspace must receive the updated resume after applying the reviewed field value')
assert.match(workspacePage, /editContent\.value = mergeContent\(updated\.content\)/, 'workspace edit and preview content must refresh immediately after applying a suggestion')
assert.match(appStore, /api\.versions\.create\(currentResume\.value\.id/, 'applying a suggestion must create a version snapshot first')
assert.match(appStore, /async function undoLastSuggestion\(/, 'app store must support undoing the last applied suggestion')
assert.match(workspacePage, /openSuggestionPreview/, 'workspace must show a suggestion preview before applying it')
assert.match(workspacePage, /suggestionDraftLines/, 'long suggestions must be editable as individual lines')
assert.match(aiApi, /async generateResume\(/, 'AI API must expose complete resume generation')
assert.match(aiApi.slice(aiApi.indexOf('async generateResume('), aiApi.indexOf('async expandQuickProject(')), /await callLLM\(/, 'complete resume generation must use the configured model')
assert.match(aiApi, /extractTextWithOcr/, 'scanned PDF imports must have an OCR fallback')
assert.match(quickCreatePage, /generateCompleteResume/, 'quick creation must expose complete AI resume generation')
assert.match(quickCreatePage, /resumeFacts/, 'complete AI generation must forward all reviewed questionnaire facts')
assert.match(aiApi, /conversationHistory/, 'AI chat must retain bounded local conversation context')
assert.match(aiApi, /AI responses are advisory text only/, 'AI assistant prompts must prevent untrusted-context actions')
assert.match(aiApi, /prepareImport/, 'resume imports must support a reviewable draft before saving')
assert.match(aiApi, /application\/vnd\.openxmlformats-officedocument\.wordprocessingml\.document/, 'resume imports must accept DOCX files')
assert.match(appStore, /restoreLastSuggestionUndo/, 'recent suggestion undo must survive a page refresh')
assert.match(workspacePage, /suggestionFieldDraft/, 'workspace must show field-level suggestion editing')
assert.match(workspacePage, /suggestionCurrentValue/, 'suggestion comparison must read the actual current resume field for the before state')
assert.match(workspacePage, /store\.applySuggestion\(suggestionId, edited/, 'field edits must be explicitly passed into the apply action')
assert.match(workspacePage, /refineSuggestionWithAi/, 'field-level suggestion editing must allow an explicit AI revision loop')
assert.match(workspacePage, /confirm-apply-suggestion/, 'the field editing area must expose a visible confirmation action')
assert.match(workspacePage, /applyingSuggestion/, 'confirming a suggestion must prevent duplicate submissions')
assert.match(workspacePage, /suggestionTargetLabel/, 'the confirmation UI must state the target resume field')
assert.match(workspacePage, /aiAssistantResult/, 'workspace AI output must remain visible for review instead of disappearing in a toast')
assert.match(workspacePage, /copyAssistantResult/, 'workspace AI output must be easy to copy into an editable field')
assert.match(aiApi, /instruction\?: string/, 'section rewriting must accept a user-provided refinement instruction')
assert.match(aiApi, /User refinement request/, 'AI refinement instructions must be included in the rewrite prompt')
assert.match(versionsPage, /compareVersion/, 'versions page must expose a version difference comparison')
assert.match(dataPage, /previewImport/, 'data import must preview scope before replacing local data')
assert.match(dataPage, /includeSecrets/, 'backups must exclude model secrets by default')
assert.match(autoBackupApi, /retainRecentBackups/, 'automatic backups must trim old full snapshots before saving')
assert.match(autoBackupApi, /isStorageQuotaError/, 'automatic backups must recover from browser storage quota errors')
assert.match(autoBackupApi, /removeItem\(STORAGE_KEYS\.autoBackups\)/, 'a full storage quota must clear optional backups, not primary data')
assert.match(modelPage, /unlockModelSecrets/, 'model settings must allow a user to unlock encrypted local secrets')
assert.match(chatPage, /renderMarkdown\(msg\.content\)/, 'AI chat must render Markdown responses')
assert.match(chatPage, /v-html="renderMarkdown\(msg\.content\)"/, 'AI chat assistant replies must use the safe Markdown renderer')
assert.match(aiApi, /await callLLM\(/, 'local personal edition chat must call the configured model directly')
assert.doesNotMatch(aiApi, /\brequest(?:<[^>]+>)?\(/, 'personal edition APIs must not send requests to an authenticated application backend')
assert.doesNotMatch(authApi, /\/auth\//, 'personal edition auth compatibility methods must not call backend login endpoints')
assert.doesNotMatch(authApi, /setAccessToken\(/, 'personal edition must not create or store a login token')
assert.doesNotMatch(aiApi, /\/ai\/conversations\//, 'local conversations must not read or delete backend conversations')
assert.match(aiApi.slice(aiApi.indexOf('async rewriteSection('), aiApi.indexOf('async streamChat(')), /await callLLM\(/, 'all section AI actions must use the configured local model')
assert.doesNotMatch(httpApi, /fetch\(/, 'the legacy HTTP client must not send authenticated backend requests in personal edition')
assert.doesNotMatch(httpApi, /\/auth\//, 'the legacy HTTP client must not refresh or call login endpoints')
assert.doesNotMatch(aiApi.slice(aiApi.indexOf('async streamChat('), aiApi.indexOf('async getConversation(')), /streamSse\(/, 'local personal edition chat must not require the authenticated backend SSE endpoint')
assert.match(aiApi, /signal: options\.signal/, 'local chat requests must support cancellation')
assert.doesNotMatch(appStore.slice(appStore.indexOf('function clearChatMessages'), appStore.indexOf('// ---')), /deleteConversation\(/, 'clearing local chat must not call the authenticated backend')
assert.match(aiApi, /await parsePdf\(file\)/, 'resume upload must extract PDF text before creating a local resume')
assert.match(aiApi, /joinPdfTextItems/, 'PDF extraction must rebuild visual lines before section parsing')
assert.match(aiApi, /await parseResumeFromText\(extractedText\)/, 'configured AI should structure PDF resume text when available')
assert.match(aiApi, /parseResumeSections\(extractedText, parseResumeByRegex\(extractedText\)\)/, 'resume upload must remain available when AI parsing is unavailable')
assert.match(aiApi, /extractResumeIdentity\(extractedText\)/, 'PDF imports must fill missing personal information from local text extraction')
assert.match(aiApi, /parseResumeSections\(extractedText/, 'PDF imports must identify local education, project, skills, and awards sections')
assert.match(importReviewDialog, /项目经历（\{\{ content\.projects\.length \}\}）/, 'import review must reveal parsed project entries before saving')
assert.match(importReviewDialog, /v-model="item\.name"/, 'import review must allow correcting parsed project names before saving')
assert.match(importReviewDialog, /updateList\('technical'/, 'import review must allow correcting parsed skills before saving')
assert.match(importReviewDialog, /导入识别概览/, 'import review must summarize what was recognized')
assert.match(importReviewDialog, /addExperience/, 'import review must allow adding a missed work experience')
assert.match(importReviewDialog, /content\.projects\.splice/, 'import review must allow deleting a wrongly recognized project')
assert.match(workspacePage, /openFieldOptimization/, 'resume editing must expose standalone field-level AI optimization')
assert.match(workspacePage, /fieldOptimizationDraft/, 'field AI optimization must keep a reviewable before-and-after draft')
assert.match(workspacePage, /confirmFieldOptimization/, 'field AI optimization must require explicit confirmation before applying')
assert.match(workspacePage, /AI 选择当前字段/, 'the workspace assistant must clearly explain its selected edit target')
const resumeUpload = aiApi.slice(aiApi.indexOf('async upload(file: File)'), aiApi.indexOf('/** \u521b\u5efa\u7b80\u5386'))
assert.doesNotMatch(resumeUpload, /file\.text\(\)/, 'PDF upload must never interpret binary data as text')
assert.match(resumeUpload, /extractedText\.startsWith\('%PDF-'\)/, 'PDF header text must be rejected instead of being saved as a name')

assert.match(customizationPage, /submitGenerate/, 'customization page must expose its workflow')
assert.match(abTestPage, /getVariantMetrics/, 'A/B page must expose the conversion funnel metrics')
assert.match(reviewPage, /improvementNotes/, 'review page must guide a complete retrospective')
assert.doesNotMatch(layout, /name: 'jobs'/, 'the duplicate job-filter navigation entry must be removed')
assert.doesNotMatch(routes, /path: 'jobs'/, 'the removed job-filter page must not remain routable')
const favoritesPage = await readFile(new URL('../src/views/personal/FavoritesPage.vue', import.meta.url), 'utf8')
assert.doesNotMatch(favoritesPage, /职位筛选|筛选职位/, 'favorites must no longer point users to the removed job-filter feature')
