import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'

const [api, page, store, localDb] = await Promise.all([
  readFile(new URL('../src/api/index.ts', import.meta.url), 'utf8'),
  readFile(new URL('../src/views/personal/ModelConfigPage.vue', import.meta.url), 'utf8'),
  readFile(new URL('../src/stores/app.ts', import.meta.url), 'utf8'),
  readFile(new URL('../src/api/localDb.ts', import.meta.url), 'utf8'),
])

const modelApi = api.slice(api.indexOf('export const modelConfigApi'), api.indexOf('// ========== API 密钥'))
const updateModelConfig = modelApi.slice(modelApi.indexOf('async update('), modelApi.indexOf('/** 测试模型连接'))

assert.match(updateModelConfig, /const apiKey = typeof config\.apiKey === 'string' \? config\.apiKey\.trim\(\) : current\.apiKey/, 'saving AI settings must retain the entered API key')
assert.match(updateModelConfig, /setItem\(STORAGE_KEYS\.modelConfig, \{ \.\.\.current, \.\.\.config, apiKey \}\)/, 'saving AI settings must persist the complete configuration locally')
assert.doesNotMatch(updateModelConfig, /apiKey:\s*''/, 'the normal save path must not erase the API key')
assert.match(api, /apiKey:\s*raw\.apiKey \|\| ''/, 'loading AI settings must restore the locally saved API key')
assert.doesNotMatch(api, /unlockedApiKey/, 'AI calls must not depend on a tab-only API key cache')
assert.match(api, /export function getActiveModelConfig\(\): ModelConfig/, 'all AI consumers must share one active model configuration reader')
assert.match(api, /export function isModelConfigComplete\(config: ModelConfig \| null \| undefined\): boolean/, 'UI and AI actions must share one configured-state check')
assert.match(api, /export function hasApiKey\(\): boolean \{\s*return isModelConfigComplete\(getActiveModelConfig\(\)\)/, 'legacy AI readiness checks must validate the complete active model configuration')
assert.doesNotMatch(api.slice(api.indexOf('async prepareImport('), api.indexOf('async upload(')), /parseResumeFromText|callLLM/, 'file selection must not invoke a model')
assert.match(api, /const config = getActiveModelConfig\(\)/, 'AI model calls must read the shared active configuration')
assert.doesNotMatch(modelApi, /protectModelSecret|unlockModelSecrets|apiKey:\s*''/, 'legacy secret actions must not clear the persisted API key')
assert.match(store, /modelConfig\.value = \{ \.\.\.\(modelConfig\.value \|\| \{\}\), \.\.\.config \}/, 'store state must retain saved settings even when the initial request was still loading')
assert.match(store, /const isModelConfigured = computed\(\(\) => isModelConfigComplete\(modelConfig\.value\)\)/, 'the shared readiness state must react when persisted model settings load or change')
assert.match(store, /isModelConfigured,/, 'all pages must be able to consume the shared model readiness state')
assert.match(page, /autocomplete="off"/, 'the API key remains a password field and is not exposed as normal text')
assert.match(page, /if \(!config\.value\.modelName && models\.length\) config\.value\.modelName = models\[0\][\s\S]*await store\.updateModelConfig\(config\.value\)/, 'the model selected after discovery must be persisted before refresh')
assert.match(page, /保存后刷新页面会自动恢复/, 'AI settings page must explain that saved settings survive refreshes')
assert.match(page, /清除浏览器数据/, 'AI settings page must disclose when local credentials are removed')
assert.doesNotMatch(page, /刷新页面后需手动解锁/, 'AI settings must not claim that every refresh requires another unlock')
assert.doesNotMatch(api, /console\.(?:log|debug|info)\([^\n]*apiKey/i, 'the persisted API key must never be logged')
assert.match(localDb, /if \(!localStorage\.getItem\(STORAGE_KEYS\.modelConfig\)\) setItem\(STORAGE_KEYS\.modelConfig, buildSampleModelConfig\(\)\)/, 'startup defaults must not overwrite an existing model configuration')
assert.doesNotMatch(localDb, /setItem\(STORAGE_KEYS\.modelConfig, buildSampleModelConfig\(\)\)\s*\n\s*setItem\(STORAGE_KEYS\.apiKeys/, 'initialization must not unconditionally replace model settings')

const chatPage = await readFile(new URL('../src/views/personal/ChatPage.vue', import.meta.url), 'utf8')
assert.match(chatPage, /store\.isModelConfigured/, 'AI chat must use the same configured-state check as the model API')
assert.doesNotMatch(chatPage, /config\?\.apiKey\.trim\(\)/, 'AI chat must not maintain a separate API-key readiness check')

for (const action of ['analyze', 'rewriteSection', 'expandSection', 'streamChat', 'generateResume', 'expandQuickProject']) {
  const actionStart = api.indexOf(`async ${action}(`)
  assert.ok(actionStart >= 0, `${action} AI action must exist`)
  const actionBody = api.slice(actionStart, api.indexOf('\n  },', actionStart) + 5)
  assert.match(actionBody, /callLLM\(/, `${action} must use the configured shared model caller`)
}

const coverLetterApi = api.slice(api.indexOf('export const coverLetterApi'), api.indexOf('// ========== 简历模板 API'))
assert.match(coverLetterApi, /await callLLM\(/, 'AI-labelled cover letter generation must use the configured shared model')
assert.doesNotMatch(coverLetterApi, /content: buildCoverLetter\(/, 'cover letter generation must not silently use a local template while presented as AI')

for (const marker of ['export const analyticsApi', 'export const customizationApi', 'export const reviewApi']) {
  const start = api.indexOf(marker)
  assert.ok(start >= 0, `${marker} must exist`)
  assert.match(api.slice(start, start + 14000), /callLLM\(/, `${marker} AI analysis must use the configured shared model caller`)
}

const aiAnalyze = api.slice(api.indexOf('async analyze(resumeId:'), api.indexOf('async applySuggestion('))
assert.match(aiAnalyze, /await callLLM\(/, 'AI resume analysis must use the configured model')
assert.doesNotMatch(aiAnalyze, /return \{ code: 0, message: 'success', data: fallback/, 'AI resume analysis must not silently return a local simulation')

const customizationGenerate = api.slice(api.indexOf('async generate(sourceResumeId:'), api.indexOf('async delete(id:', api.indexOf('async generate(sourceResumeId:')))
assert.match(customizationGenerate, /await callLLM\(/, 'resume customization must use the configured model')
assert.doesNotMatch(customizationGenerate, /generateCustomizedContent\(/, 'resume customization must not silently use the local keyword template')

const reviewAnalyze = api.slice(api.indexOf('async analyze(reviewId:'), api.indexOf('\n  },', api.indexOf('async analyze(reviewId:')) + 5)
assert.match(reviewAnalyze, /await callLLM\(/, 'interview review analysis must use the configured model')
assert.doesNotMatch(reviewAnalyze, /无 Key|降级到规则|await delay\(600\)/, 'interview AI analysis must not silently fall back to rule output')
