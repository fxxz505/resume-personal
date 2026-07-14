<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Sparkles, Loader2 } from 'lucide-vue-next'
import { api, ApiError } from '@/api'

const router = useRouter()
const mode = ref<'login' | 'register'>('login')
const username = ref('')
const email = ref('')
const password = ref('')
const error = ref('')
const loading = ref(false)
const submitLabel = computed(() => mode.value === 'login' ? '登录工作台' : '创建个人账号')

async function submit() {
  error.value = ''
  if (!username.value.trim() || !password.value) {
    error.value = '请填写账号和密码'
    return
  }
  if (mode.value === 'register' && !email.value.trim()) {
    error.value = '请填写邮箱'
    return
  }
  loading.value = true
  try {
    if (mode.value === 'login') await api.auth.login(username.value.trim(), password.value)
    else await api.auth.register(username.value.trim(), email.value.trim(), password.value)
    await router.replace('/')
  } catch (e) {
    error.value = (e as ApiError).message || '操作失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="flex min-h-screen items-center justify-center bg-gray-950 p-6 font-mono">
    <section class="w-full max-w-md border border-gray-800 bg-white p-7 shadow-2xl" aria-labelledby="auth-title">
      <div class="mb-7 flex items-center gap-3">
        <div class="flex h-10 w-10 items-center justify-center bg-personal-700 text-white"><Sparkles class="h-5 w-5" /></div>
        <div><h1 id="auth-title" class="text-lg font-bold text-gray-900">ResumePro</h1><p class="text-xs text-gray-500">个人求职工作台</p></div>
      </div>
      <div class="mb-6 grid grid-cols-2 border border-gray-200 p-1 text-xs">
        <button class="py-2" :class="mode === 'login' ? 'bg-personal-700 text-white' : 'text-gray-500'" @click="mode = 'login'">登录</button>
        <button class="py-2" :class="mode === 'register' ? 'bg-personal-700 text-white' : 'text-gray-500'" @click="mode = 'register'">注册</button>
      </div>
      <form class="space-y-4" @submit.prevent="submit">
        <label class="block text-xs text-gray-700">账号<input v-model="username" autocomplete="username" class="mt-1 w-full border border-gray-300 px-3 py-2 text-sm outline-none focus:border-personal-600" :placeholder="mode === 'login' ? '用户名或邮箱' : '用户名'" /></label>
        <label v-if="mode === 'register'" class="block text-xs text-gray-700">邮箱<input v-model="email" type="email" autocomplete="email" class="mt-1 w-full border border-gray-300 px-3 py-2 text-sm outline-none focus:border-personal-600" placeholder="you@example.com" /></label>
        <label class="block text-xs text-gray-700">密码<input v-model="password" type="password" autocomplete="current-password" class="mt-1 w-full border border-gray-300 px-3 py-2 text-sm outline-none focus:border-personal-600" placeholder="至少 8 位" /></label>
        <p v-if="error" role="alert" class="border border-red-200 bg-red-50 p-2 text-xs text-red-700">{{ error }}</p>
        <button type="submit" :disabled="loading" class="flex w-full items-center justify-center gap-2 bg-personal-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-personal-800 disabled:opacity-60"><Loader2 v-if="loading" class="h-4 w-4 animate-spin" />{{ submitLabel }}</button>
      </form>
    </section>
  </main>
</template>
