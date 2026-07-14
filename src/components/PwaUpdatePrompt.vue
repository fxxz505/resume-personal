<script setup lang="ts">
import { useRegisterSW } from 'virtual:pwa-register/vue'
import { RefreshCw, X } from 'lucide-vue-next'

const { needRefresh, updateServiceWorker } = useRegisterSW()
</script>

<template>
  <aside v-if="needRefresh" class="fixed bottom-4 right-4 z-[70] w-[min(22rem,calc(100vw-2rem))] rounded-lg border border-personal-200 bg-white p-4 shadow-xl" role="status">
    <div class="flex items-start gap-3">
      <RefreshCw class="mt-0.5 h-4 w-4 shrink-0 text-personal-700" />
      <div class="min-w-0 flex-1"><p class="text-sm font-semibold text-gray-900">发现新版本</p><p class="mt-1 text-xs leading-5 text-gray-500">刷新后使用最新功能。工作台未保存内容会先暂存在当前浏览器。</p></div>
      <button class="rounded p-1 text-gray-400 hover:bg-gray-100" aria-label="暂不刷新" @click="needRefresh = false"><X class="h-4 w-4" /></button>
    </div>
    <button class="mt-3 flex w-full items-center justify-center gap-1 rounded-md bg-personal-700 px-3 py-2 text-xs font-semibold text-white hover:bg-personal-800" @click="updateServiceWorker(true)"><RefreshCw class="h-3.5 w-3.5" /> 刷新并更新</button>
  </aside>
</template>

