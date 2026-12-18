<script setup lang="ts">
import { computed, ref } from 'vue'
import { useAppStore } from '@/stores/app'
import { useFollowUps } from '@/composables/useFollowUps'
import type { InterviewReview } from '@/types'

defineEmits<{ open: [review: InterviewReview] }>()
const store = useAppStore()
const { now } = useFollowUps()
const today = computed(() => {
  const date = new Date(now.value)
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 10)
})
const filter = ref<'pending' | 'due' | 'done'>('pending')
const topic = ref('')
const reset = ref(0)
const questions = computed(() => store.interviewReviews.flatMap(review => review.questions.map(q => ({
  review, q, tags: [...new Set((q.tags ?? []).map(tag => tag.trim().toLowerCase()).filter(Boolean))],
  key: `question:${q.id}`,
}))))
const topics = computed(() => {
  const groups = new Map<string, typeof questions.value>()
  for (const item of questions.value) {
    for (const tag of item.tags) {
      if (!groups.has(tag)) groups.set(tag, [])
      groups.get(tag)!.push(item)
    }
  }
  return [...groups].map(([tag, items]) => {
    const weak = items.filter(({ q }) => q.selfScore <= 3)
    const practice = items.filter(({ q }) => q.selfScore <= 3 || q.improvement?.trim())
    const done = practice.filter(({ review, key }) => review.practice?.[key]?.done).length
    const average = items.reduce((sum, { q }) => sum + q.selfScore, 0) / items.length
    const sorted = items.slice().sort((a, b) => b.review.interviewDate.localeCompare(a.review.interviewDate))
    return { tag, weak: weak.length, count: items.length, average: average.toFixed(1),
      last: sorted[0].review.interviewDate, scores: sorted.slice(0, 5).reverse().map(item => item.q.selfScore).join(' → '),
      rate: Math.round(done * 100 / practice.length) }
  }).filter(item => item.weak).sort((a, b) => b.weak - a.weak || b.count - a.count).slice(0, 3)
})
const tasks = computed(() => {
  const rows = questions.value.filter(({ q }) => q.selfScore <= 3 || q.improvement?.trim())
    .map(({ review, q, key, tags }) => ({ review, key, tags, title: q.question, answer: q.myAnswer, hint: q.improvement || '' }))
  for (const review of store.interviewReviews) {
    const lines = new Set(review.improvementNotes?.split(/\r?\n/).map(line => line.trim()).filter(Boolean))
    for (const title of lines) rows.push({ review, key: `note:${title}`, title, tags: [], answer: '', hint: '' })
  }
  return rows.map(row => {
    const state = row.review.practice?.[row.key] ?? { done: false, due: '' }
    return { ...row, ...state, urgent: !state.done && !!state.due && state.due <= today.value }
  }).sort((a, b) => (a.due || '9999').localeCompare(b.due || '9999'))
})
type Task = typeof tasks.value[number]
const visible = computed(() => tasks.value.filter(item => (!topic.value || item.tags.includes(topic.value)) &&
  (filter.value === 'due' ? item.urgent : item.done === (filter.value === 'done'))))
async function update(item: Task, due: string, done: boolean) {
  if (!await store.updatePractice(item.review.id, item.key, { due, done })) reset.value++
}
</script>

<template>
  <section class="practice" aria-label="复习与行动">
    <h2>复习与行动</h2>
    <p>自评不超过 3 分、写了改进建议的题目和每行下一次行动，都会出现在这里。</p>
    <div v-if="topics.length" class="topics">
      <button v-for="item in topics" :key="item.tag" :aria-pressed="topic === item.tag"
        @click="topic = topic === item.tag ? '' : item.tag; filter = 'pending'">
        <strong>{{ item.tag }} · {{ item.weak }} 道低分题</strong>
        <span>共 {{ item.count }} 题 · 均分 {{ item.average }} · 已练 {{ item.rate }}%</span>
        <span>最近 {{ item.last }} · {{ item.scores }}</span>
      </button>
    </div>
    <nav aria-label="练习筛选">
      <button :aria-pressed="filter === 'pending'" @click="filter = 'pending'">待练习</button>
      <button :aria-pressed="filter === 'due'" @click="filter = 'due'">到期 {{ tasks.filter(t => t.urgent && (!topic || t.tags.includes(topic))).length }}</button>
      <button :aria-pressed="filter === 'done'" @click="filter = 'done'">已完成</button>
      <button v-if="topic" @click="topic = ''">清除标签 ×</button>
    </nav>
    <p v-if="!visible.length" class="py-5">当前筛选下没有练习。</p>
    <article v-for="item in visible" :key="JSON.stringify([item.review.id, item.key, reset])">
      <div>
        <p>{{ item.review.company }} · 第 {{ item.review.round }} 轮 · {{ item.review.interviewDate }}</p>
        <h3>{{ item.title }}</h3>
        <details v-if="item.answer || item.hint">
          <summary>查看回答与改进</summary>
          <p v-if="item.answer">原回答：{{ item.answer }}</p>
          <p v-if="item.hint">下一步：{{ item.hint }}</p>
        </details>
        <button class="source" @click="$emit('open', item.review)">查看原复盘</button>
      </div>
      <div class="actions">
        <span v-if="item.urgent" class="text-amber-800">{{ item.due < today ? '已逾期' : '今天到期' }}</span>
        <input type="date" :aria-label="`截止日期：${item.title}`" :value="item.due" @change="update(item, ($event.target as HTMLInputElement).value, item.done)" />
        <button @click="update(item, item.due, !item.done)">{{ item.done ? '恢复练习' : '标记完成' }}</button>
      </div>
    </article>
  </section>
</template>

<style scoped>
.practice { color: #203438; font-size: 14px; overflow-wrap: anywhere; }
h2 { font-size: 19px; font-weight: 650; }
h3 { font-weight: 600; margin: 4px 0; }
p, .topics span { font-size: 13px; color: #526467; line-height: 1.7; white-space: pre-wrap; }
.topics { display: grid; grid-template-columns: repeat(auto-fit,minmax(min(230px,100%),1fr)); gap: 10px; margin: 16px 0; }
.topics button { display: grid; gap: 4px; padding: 14px; background: white; border: 1px solid #dae4e2; border-radius: 10px; text-align: left; }
nav, .actions, article { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
nav { margin-block: 14px; }
button, input { padding: 8px 10px; border-radius: 7px; }
input { border: 1px solid #d4dfdc; max-width: 100%; }
button[aria-pressed=true], .actions button { background: #e0f3ed; color: #075e52; border-color: #639f93; }
article { justify-content: space-between; padding: 16px 0; border-top: 1px solid #dae4e2; }
article > div:first-child { flex: 1 1 300px; min-width: 0; }
summary, .source { cursor: pointer; color: #08675b; padding: 6px 0; }
</style>
