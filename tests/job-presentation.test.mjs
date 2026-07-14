import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'

const source = await readFile(new URL('../src/utils/jobPresentation.ts', import.meta.url), 'utf8')
assert.match(source, /extension_confirmed: '\\u6d4f\\u89c8\\u5668\\u63d2\\u4ef6'/)
assert.match(source, /\\u6d4f\\u89c8\\u5668\\u63d2\\u4ef6/)
assert.match(source, /SALARY_PATTERN/)
assert.match(source, /NAVIGATION_NOISE/)
assert.match(source, /\\u85aa\\u8d44\\u9762\\u8bae/)
assert.match(source, /cleanLegacyExtensionSalary/)
assert.match(source, /cleanLegacyExtensionField/)
