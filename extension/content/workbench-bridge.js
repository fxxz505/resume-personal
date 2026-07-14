if (!globalThis.__resumeProWorkbenchBridgeInstalled) {
  globalThis.__resumeProWorkbenchBridgeInstalled = true

  const PAGE_PING = 'RESUMEPRO_EXTENSION_PING'
  const PAGE_PONG = 'RESUMEPRO_EXTENSION_PONG'
  const PAGE_SAVE = 'RESUMEPRO_EXTENSION_SAVE'
  const PAGE_SAVE_RESULT = 'RESUMEPRO_EXTENSION_SAVE_RESULT'
  const READY_TIMEOUT_MS = 1500

  function waitForPageReady() {
    return new Promise((resolve, reject) => {
      const timeout = setTimeout(() => {
        window.removeEventListener('message', onMessage)
        reject(new Error('ResumePro page did not confirm readiness'))
      }, READY_TIMEOUT_MS)

      function onMessage(event) {
        if (event.origin !== window.location.origin || event.source !== window || event.data?.type !== PAGE_PONG) return
        clearTimeout(timeout)
        window.removeEventListener('message', onMessage)
        resolve(event.data)
      }

      window.addEventListener('message', onMessage)
      window.postMessage({ type: 'RESUMEPRO_EXTENSION_PING' }, window.location.origin)
    })
  }

  chrome.runtime.onMessage.addListener((message, _sender, sendResponse) => {
    if (message?.type === PAGE_PING) {
      void waitForPageReady()
        .then(() => sendResponse({ success: true, app: 'resumepro-personal' }))
        .catch(() => sendResponse({ success: false }))
      return true
    }
    if (message?.type !== 'RESUMEPRO_EXTENSION_FORWARD_SAVE') return undefined

    // Reconfirm the Vue app before forwarding in case the page navigated after discovery.
    void waitForPageReady()
      .then(() => {
        window.postMessage({ type: PAGE_SAVE, payload: message.payload }, window.location.origin)
        sendResponse({ success: true })
      })
      .catch(() => sendResponse({ success: false, error: 'ResumePro page is not ready' }))
    return true
  })

  window.addEventListener('message', (event) => {
    if (event.origin !== window.location.origin || event.source !== window || event.data?.type !== PAGE_SAVE_RESULT) return
    chrome.runtime.sendMessage({ type: PAGE_SAVE_RESULT, payload: event.data })
  })
}
