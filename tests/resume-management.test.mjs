import assert from 'node:assert/strict'
import { access, readFile } from 'node:fs/promises'

const [page, routes, layout, store, workspace, localDb] = await Promise.all([
  readFile(new URL('../src/views/personal/ResumeManagementPage.vue', import.meta.url), 'utf8').catch(() => ''),
  readFile(new URL('../src/router/index.ts', import.meta.url), 'utf8'),
  readFile(new URL('../src/views/personal/PersonalLayout.vue', import.meta.url), 'utf8'),
  readFile(new URL('../src/stores/app.ts', import.meta.url), 'utf8'),
  readFile(new URL('../src/views/personal/WorkspacePage.vue', import.meta.url), 'utf8'),
  readFile(new URL('../src/api/localDb.ts', import.meta.url), 'utf8'),
])

assert.ok(page, 'resume management page must exist')
assert.match(routes, /path: 'resumes'[^\n]*name: 'resumes'/, 'resume management must have a dedicated route')
assert.match(layout, /name: 'resumes'[^\n]*label: '简历管理'/, 'sidebar must expose the resume management page')
assert.match(page, /store\.resumes/, 'management page must use the same local resume collection as creation and import')
assert.match(page, /store\.createResume/, 'management page must create and duplicate resumes through the shared store')
assert.match(page, /store\.updateResume/, 'management page must support renaming resumes')
assert.match(page, /store\.deleteResume/, 'management page must support deleting resumes')
assert.match(page, /ResumeImportReviewDialog/, 'management page imports must remain reviewable before saving')
assert.match(page, /api\.resumes\.prepareImport/, 'management page must reuse PDF and DOCX parsing')
assert.match(page, /source: 'upload'/, 'confirmed imported resumes must retain their import source')
assert.match(page, /query: \{ resumeId: resume\.id \}/, 'open action must target the selected resume in the workspace')
assert.match(page, /设为当前简历/, 'management page must offer an explicit current-resume action')
assert.match(page, /快速创建简历/, 'management page must expose the questionnaire creation entry')
assert.match(page, /type="file"[^>]*accept="\.pdf,\.docx"/, 'management page must accept PDF and DOCX imports')
assert.match(page, /role="dialog"/, 'destructive or naming actions must use accessible dialogs')
assert.match(store, /if \(currentResume\.value\?\.id === id\)/, 'deleting the current resume must clear or replace the stale selection')
assert.match(localDb, /currentResumeId: 'resumepro_current_resume_id'/, 'current resume selection must have a local storage key')
assert.match(store, /setItem\(STORAGE_KEYS\.currentResumeId, resume\.id\)/, 'setting the current resume must survive a page refresh')
assert.match(store, /getItem\(STORAGE_KEYS\.currentResumeId, ''\)/, 'resume loading must restore the persisted current resume')
assert.match(workspace, /watch\(\(\) => route\.query\.resumeId/, 'workspace must react when management opens another resume while already mounted')

await access(new URL('../src/views/personal/ResumeManagementPage.vue', import.meta.url))
