<script setup lang="ts">
import { ArrowDown, ArrowUp, Trash2 } from 'lucide-vue-next'

defineProps<{ label: string; index: number; count: number }>()
defineEmits<{ move: [direction: -1 | 1]; remove: [] }>()
</script>

<template>
  <div class="entry-actions">
    <span>{{ label }} {{ index + 1 }} / {{ count }}</span>
    <template v-if="count > 1">
      <button type="button" :aria-label="`上移${label} ${index + 1}`" title="上移" :disabled="index === 0" @click="$emit('move', -1)"><ArrowUp :size="16" /></button>
      <button type="button" :aria-label="`下移${label} ${index + 1}`" title="下移" :disabled="index === count - 1" @click="$emit('move', 1)"><ArrowDown :size="16" /></button>
    </template>
    <button type="button" class="remove" :aria-label="`删除${label} ${index + 1}`" title="删除，可撤销" @click="$emit('remove')"><Trash2 :size="15" /></button>
  </div>
</template>

<style scoped>
.entry-actions { display: flex; align-items: center; gap: 4px; margin: -6px -6px 8px 0; color: #536767; font-size: 13px; }
span { margin-right: auto; font-weight: 600; }
button { display: grid; place-items: center; width: 34px; height: 34px; border-radius: 7px; }
button:disabled { opacity: .3; }
button:enabled:hover { background: #e8f5ef; color: #086755; }
.remove:hover { background: #fff1f2 !important; color: #be123c !important; }
@media (max-width: 740px) { button { width: 42px; height: 42px; } }
</style>
