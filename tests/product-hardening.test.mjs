import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import {
  buildWordDiff,
  findUnverifiedResumeClaims,
} from '../src/utils/aiReview.ts'
import {
  buildStorageBreakdown,
  migrateLocalData,
} from '../src/utils/localDataMaintenance.ts'

const diff = buildWordDiff('负责 Vue3 页面开发', '负责 Vue3 页面开发并将首屏耗时降低 30%')
assert.ok(diff.some(segment => segment.type === 'added' && segment.text.includes('30%')), 'word diff must expose added content')
assert.ok(diff.some(segment => segment.type === 'unchanged' && segment.text.includes('Vue3')), 'word diff must retain unchanged context')

const claims = findUnverifiedResumeClaims(
  '负责 Vue3 页面开发',
  '负责 Vue3 与 React 页面开发，将首屏耗时降低 30%，获得省级一等奖',
)
assert.ok(claims.some(item => item.category === 'metric' && item.value === '30%'), 'new metrics must require confirmation')
assert.ok(claims.some(item => item.category === 'technology' && item.value === 'React'), 'new technology claims must require confirmation')
assert.ok(claims.some(item => item.category === 'credential' && item.value.includes('一等奖')), 'new awards or credentials must require confirmation')
assert.deepEqual(findUnverifiedResumeClaims('熟练 Vue3', '熟练 Vue3'), [], 'unchanged facts must not be flagged')

const migrated = migrateLocalData({
  resumepro_resumes: JSON.stringify([{ id: 1, content: { basicInfo: { name: '张三' } } }]),
  resumepro_chat_history: JSON.stringify([{ role: 'assistant', content: '旧消息' }]),
}, 0)
assert.equal(migrated.version, 2, 'local data migration must reach the current schema version')
assert.equal(JSON.parse(migrated.values.resumepro_resumes)[0].id, '1', 'resume ids must be normalized without discarding content')
assert.ok(migrated.values.resumepro_workspace_drafts, 'migration must initialize recoverable workspace drafts')

const breakdown = buildStorageBreakdown({
  resumepro_resumes: '1234567890',
  resumepro_resume_versions: '12345',
  resumepro_chat_history: '123',
  unrelated: 'ignored',
})
assert.equal(breakdown.totalBytes, 18)
assert.equal(breakdown.categories.resume, 10)
assert.equal(breakdown.categories.version, 5)
assert.equal(breakdown.categories.ai, 3)

const workspacePage = await readFile(new URL('../src/views/personal/WorkspacePage.vue', import.meta.url), 'utf8')
const chatPage = await readFile(new URL('../src/views/personal/ChatPage.vue', import.meta.url), 'utf8')
const store = await readFile(new URL('../src/stores/app.ts', import.meta.url), 'utf8')
const importDialog = await readFile(new URL('../src/components/ResumeImportReviewDialog.vue', import.meta.url), 'utf8')
const dataPage = await readFile(new URL('../src/views/personal/DataPage.vue', import.meta.url), 'utf8')
const localDb = await readFile(new URL('../src/api/localDb.ts', import.meta.url), 'utf8')
const appShell = await readFile(new URL('../src/App.vue', import.meta.url), 'utf8')
const viteConfig = await readFile(new URL('../vite.config.ts', import.meta.url), 'utf8')
const pwaIcon = await readFile(new URL('../public/resumepro-icon.svg', import.meta.url), 'utf8')
const mainEntry = await readFile(new URL('../src/main.ts', import.meta.url), 'utf8')

assert.match(workspacePage, /buildWordDiff/, 'AI review dialogs must render a word-level difference')
assert.match(workspacePage, /findUnverifiedResumeClaims/, 'AI changes must be checked for newly introduced facts')
assert.match(workspacePage, /已核对新增事实/, 'risky AI changes must require explicit user confirmation')
assert.match(workspacePage, /undoEdit|redoEdit/, 'workspace editing must expose undo and redo actions')
assert.match(workspacePage, /workspaceDrafts/, 'workspace drafts must survive refreshes in localStorage')
assert.match(workspacePage, /beforeunload/, 'unsaved edits must be protected when leaving the page')
assert.match(workspacePage, /type="month"/, 'resume dates must use a month picker instead of free-form text')
assert.match(workspacePage, /const updated = await store\.updateResume\(selectedResumeId\.value, \{ content: editContent\.value \}\)[\s\S]*await store\.startAnalysis/, 'AI analysis must save the current draft before calling the model')
assert.match(chatPage, /取消生成/, 'AI chat must let the user cancel a long request')
assert.match(store, /loadChatHistory/, 'saved local chat history must be restored on startup')
assert.match(store, /cancelChatResponse/, 'the store must expose AI response cancellation')
assert.match(importDialog, /移动到项目|移动到工作/, 'misclassified PDF entries must be movable between sections')
assert.match(importDialog, /合并重复项/, 'duplicate imported entries must be reviewable and removable')
assert.match(importDialog, /识别置信度/, 'import review must expose confidence hints for uncertain parsed fields')
assert.match(importDialog, /重新识别/, 'the same uploaded file must support local, AI, or OCR reparsing')
assert.match(dataPage, /存储分类/, 'data management must explain which categories use local storage')
assert.match(dataPage, /清理 AI 对话|清理旧版本/, 'large optional local data must have explicit cleanup actions')
assert.match(localDb, /schemaVersion/, 'localStorage data must have a schema version even without IndexedDB')
assert.match(localDb, /migrateLocalData/, 'startup must run non-destructive local data migrations')
assert.match(appShell, /PwaUpdatePrompt/, 'the app must notify users when a cached PWA update is ready')
assert.doesNotMatch(viteConfig, /unplugin-vue-dev-locator|Inspector\(/, 'Vite 8 must not load the incompatible Vue inspector virtual module')
assert.match(viteConfig, /resumepro-icon\.svg/, 'the PWA manifest must reference an icon that exists')
assert.match(pwaIcon, /<svg[\s\S]*ResumePro/, 'the PWA icon must be a valid local SVG asset')
assert.match(mainEntry, /getRegistrations\(\)/, 'development startup must remove stale PWA workers after toolchain upgrades')
