<script setup lang="ts">
import { computed, ref } from 'vue'
import { customizationApi } from '@/api'
import type { KeywordAction, ResumeCustomization } from '@/types'

const props = defineProps<{ draft: ResumeCustomization; editable: boolean; summary: string }>()
const emit = defineEmits<{ saved: [actions: KeywordAction[]]; append: [text: string] }>()
const terms = computed(() => [...new Set(props.draft.missingKeywords)])
const decisions = { add_evidence: '已有依据', not_applicable: '不适用', defer: '稍后处理' }
const editing = ref<string | null>(null)
const evidence = ref('')
const failure = ref('')
const pending = computed(() => terms.value.filter(term => !action(term) || action(term)?.decision === 'defer').length)
function action(term: string) {
  return props.draft.keywordActions?.find(item => item.keyword === term)
}
function edit(term: string) {
  editing.value = term
  evidence.value = action(term)?.evidence || ''
  failure.value = ''
}
function commit(term: string, decision: KeywordAction['decision'] | null) {
  try {
    const actions = customizationApi.recordKeyword(props.draft.id, term, decision, evidence.value, action(term))
    emit('saved', actions)
    editing.value = null
    failure.value = ''
  } catch (error) { failure.value = (error as Error).message }
}
</script>

<template>
  <details v-if="terms.length" class="mt-4 border-y py-3">
    <summary class="cursor-pointer font-semibold">核对缺失关键词 · {{ pending }} 项待处理</summary>
    <p class="my-2 text-xs text-slate-500">依据仅保存在这份定制记录中。只有点“加入简介”才会修改草稿。</p>
    <div v-for="term in terms" :key="term" class="border-t py-2">
      <div class="flex items-center justify-between gap-2">
        <strong>{{ term }}</strong>
        <button v-if="editing !== term" :aria-label="`核对 ${term}`" :disabled="editing !== null" @click="edit(term)">
          {{ action(term) ? decisions[action(term)!.decision] + ' · 修改' : '核对' }}
        </button>
      </div>
      <template v-if="editing === term">
        <label>真实经历依据<textarea v-model="evidence" rows="3" maxlength="500" placeholder="写下用过它的项目、你的职责和实际结果" /></label>
        <p v-if="failure" role="alert" class="text-rose-700">{{ failure }}</p>
        <div class="flex flex-wrap gap-1">
          <button :disabled="!evidence.trim()" @click="commit(term, 'add_evidence')">保存依据</button>
          <button v-if="!action(term)?.evidence" @click="commit(term, 'not_applicable')">不适用</button>
          <button v-if="!action(term)?.evidence" @click="commit(term, 'defer')">稍后处理</button>
          <button v-if="action(term)" @click="commit(term, null)">清除记录</button>
          <button @click="editing = null">取消</button>
        </div>
      </template>
      <template v-else-if="action(term)?.evidence">
        <p class="whitespace-pre-wrap">{{ action(term)?.evidence }}</p>
        <button v-if="editable" :disabled="summary.includes(action(term)!.evidence!)" @click="emit('append', action(term)!.evidence!)">加入简介</button>
      </template>
    </div>
  </details>
</template>

<style scoped>
button { padding: 8px; color: #0f766e; font-weight: 500; }
button:disabled { color: #64748b; opacity: .65; }
textarea { display: block; width: 100%; padding: 10px; margin: 6px 0; border: 1px solid #cbd5e1; border-radius: 8px; }
</style>
