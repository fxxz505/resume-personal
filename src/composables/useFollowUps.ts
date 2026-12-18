import { computed, onUnmounted, ref } from 'vue'
import { useAppStore } from '@/stores/app'
import type { ApplicationReminder } from '@/types'

export type Period = 'late' | 'today' | 'later'

export function useFollowUps() {
  const store = useAppStore()
  const now = ref(Date.now())
  function tick() { now.value = Date.now() }
  const timer = window.setInterval(tick, 30000)
  window.addEventListener('focus', tick)
  onUnmounted(() => {
    window.clearInterval(timer)
    window.removeEventListener('focus', tick)
  })
  const tomorrow = computed(() => new Date(now.value).setHours(24, 0, 0, 0))
  function bucket(time: number): Period {
    return time < now.value ? 'late' : time < tomorrow.value ? 'today' : 'later'
  }
  const tasks = computed(() => {
    const groups = new Map<string, ApplicationReminder[]>()
    const ids = new Set(store.applications.map(item => item.id))
    for (const item of store.reminders) {
      if (!ids.has(item.applicationId)) continue
      if (item.status !== 'pending' || !Number.isFinite(Date.parse(item.remindAt))) continue
      if (!groups.has(item.applicationId)) groups.set(item.applicationId, [])
      groups.get(item.applicationId)!.push(item)
    }
    for (const group of groups.values()) group.sort((a, b) => Date.parse(a.remindAt) - Date.parse(b.remindAt))
    return groups
  })
  return { tasks, tick, now, bucket }
}
