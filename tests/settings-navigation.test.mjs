import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'

const [modelPage, layout, routes] = await Promise.all([
  readFile(new URL('../src/views/personal/ModelConfigPage.vue', import.meta.url), 'utf8'),
  readFile(new URL('../src/views/personal/PersonalLayout.vue', import.meta.url), 'utf8'),
  readFile(new URL('../src/router/index.ts', import.meta.url), 'utf8'),
])
const store = await readFile(new URL('../src/stores/app.ts', import.meta.url), 'utf8')

assert.match(modelPage, /v-model="config\.apiKey"/, 'AI settings must include the local API key field')
assert.match(modelPage, /个人离线版会将模型配置和 API 密钥保存在当前浏览器本地/, 'AI settings must disclose local key storage')
assert.doesNotMatch(modelPage, /router\.push\('\/api-keys'\)/, 'AI settings must not link to a separate key page')

for (const removedRoute of ['/api-keys', '/skill-gap', '/resume-review', '/translation', '/templates', '/extension-bridge']) {
  assert.doesNotMatch(routes, new RegExp(`path: '${removedRoute}'`), `${removedRoute} route must be removed`)
  assert.doesNotMatch(layout, new RegExp(`path: '${removedRoute}'`), `${removedRoute} navigation must be removed`)
}

for (const removedFeature of ['fetchSkillGaps', 'fetchResumeReviews', 'fetchTranslations']) {
  assert.doesNotMatch(store, new RegExp(`\b${removedFeature}\b`), `${removedFeature} must not load removed tools`)
}
