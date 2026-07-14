import { onMounted, onUnmounted } from 'vue'
import { useAppStore } from '@/stores/app'
import { saveConfirmedExtensionJob, validateExtensionPairingCode, type ExtensionSaveRequest } from '@/utils/extensionIntegration'

const EXTENSION_MESSAGE_TYPE = 'RESUMEPRO_EXTENSION_SAVE'

export function useExtensionIntegration() {
  const store = useAppStore()
  let messageHandler: ((event: MessageEvent) => void) | null = null

  onMounted(() => {
    messageHandler = (event: MessageEvent) => {
      const message = event.data || {}
      if (message.type === 'RESUMEPRO_EXTENSION_PING') {
        if (event.origin === window.location.origin && event.source === window) {
          event.source.postMessage({ type: 'RESUMEPRO_EXTENSION_PONG', app: 'resumepro-personal' }, event.origin)
        }
        return
      }
      if (message.type !== EXTENSION_MESSAGE_TYPE) return
      // The extension injects this event into the already-open local workbench tab.
      if (event.origin !== window.location.origin || event.source !== window) return

      try {
        if (!validateExtensionPairingCode((message.payload as ExtensionSaveRequest).pairingCode)) {
          throw new Error('插件配对码无效或已过期，请在数据管理页面重新配对')
        }
        const result = saveConfirmedExtensionJob(message.payload as ExtensionSaveRequest)
        void Promise.all([store.fetchJobs(), store.fetchFavoriteJobs()])
        event.source?.postMessage({ type: `${EXTENSION_MESSAGE_TYPE}_RESULT`, success: true, result }, event.origin)
      } catch (error) {
        event.source?.postMessage({ type: `${EXTENSION_MESSAGE_TYPE}_RESULT`, success: false, error: (error as Error).message }, event.origin)
      }
    }
    window.addEventListener('message', messageHandler)
  })

  onUnmounted(() => {
    if (messageHandler) window.removeEventListener('message', messageHandler)
  })
}
