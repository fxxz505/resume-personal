<script setup lang="ts">
/**
 * 全局 Toast 通知组件
 * 挂载在 App.vue 根节点，由 useToast composable 驱动
 */
import { useToast } from '@/composables/useToast'
import { CheckCircle2, XCircle, AlertTriangle, Info, X } from 'lucide-vue-next'

const { toasts, remove } = useToast()

const config = {
  success: { icon: CheckCircle2, bg: 'bg-green-600', ring: 'ring-green-600/20' },
  error: { icon: XCircle, bg: 'bg-red-600', ring: 'ring-red-600/20' },
  warning: { icon: AlertTriangle, bg: 'bg-amber-500', ring: 'ring-amber-500/20' },
  info: { icon: Info, bg: 'bg-blue-600', ring: 'ring-blue-600/20' },
}
</script>

<template>
  <teleport to="body">
    <div class="fixed bottom-6 right-6 z-[100] flex flex-col gap-2.5">
      <transition-group
        enter-active-class="transition duration-300 ease-out"
        enter-from-class="translate-x-full opacity-0"
        enter-to-class="translate-x-0 opacity-100"
        leave-active-class="transition duration-200 ease-in"
        leave-from-class="translate-x-0 opacity-100"
        leave-to-class="translate-x-full opacity-0"
      >
        <div
          v-for="toast in toasts"
          :key="toast.id"
          class="flex items-center gap-3 rounded-xl bg-white px-4 py-3 shadow-lg ring-1 ring-gray-200"
          role="alert"
        >
          <div class="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg text-white" :class="config[toast.type].bg">
            <component :is="config[toast.type].icon" class="h-5 w-5" />
          </div>
          <p class="min-w-0 max-w-xs text-sm font-medium text-gray-800">{{ toast.message }}</p>
          <button
            class="shrink-0 rounded-md p-1 text-gray-400 transition hover:bg-gray-100 hover:text-gray-600"
            aria-label="关闭通知"
            @click="remove(toast.id)"
          >
            <X class="h-4 w-4" />
          </button>
        </div>
      </transition-group>
    </div>
  </teleport>
</template>
