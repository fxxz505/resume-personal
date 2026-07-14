import { createApp } from 'vue'
import { createPinia } from 'pinia'
import './style.css'
import App from './App.vue'
import router from './router'

// Development builds must not remain controlled by a stale PWA worker from an older Vite process.
if (import.meta.env.DEV && 'serviceWorker' in navigator) {
  void navigator.serviceWorker.getRegistrations().then(registrations => Promise.all(registrations.map(registration => registration.unregister())))
  if ('caches' in window) {
    void caches.keys().then(keys => Promise.all(keys.filter(key => /workbox|precache|resumepro/i.test(key)).map(key => caches.delete(key))))
  }
}

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.mount('#app')
