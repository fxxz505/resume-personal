<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { protectKey, unlockKey, lockKey, protectedKeyExists } from '@/api'
import { useAppStore } from '@/stores/app'
import {
  Settings, Save, RotateCcw, Cpu, Thermometer, Hash,
  Activity, Zap, MessageSquare, RefreshCw, Server, Loader2, Wifi, Key, Link, AlertCircle
} from 'lucide-vue-next'

const store = useAppStore()
const config = ref({ ...store.modelConfig } as any)
const protectedKey = ref(protectedKeyExists())
const password = ref('')
const keyMessage = ref('')
async function changeProtection(action: 'protect' | 'lock' | 'unlock') {
  if (saving.value) return
  saving.value = true
  try {
    if (action === 'protect') {
      if (protectedKey.value && !confirm('替换已有的加密密钥？请确认已保存原密钥。')) return
      await protectKey({ ...config.value }, password.value)
    } else if (action === 'unlock') await unlockKey(password.value)
    else lockKey()
    protectedKey.value = protectedKeyExists()
    await store.fetchModelConfig()
    keyMessage.value = action === 'lock' ? '密钥已锁定' : '密钥已在当前标签页解锁'
  } catch (error) {
    keyMessage.value = (error as Error).message
  } finally {
    password.value = ''
    saving.value = false
  }
}
const showAdvanced = ref(false)
const saving = ref(false)
const testing = ref(false)
const fetchingModels = ref(false)

const providers = [
  { id: 'openai', name: 'OpenAI', desc: 'GPT 系列模型', defaultBaseUrl: 'https://api.openai.com/v1' },
  { id: 'anthropic', name: 'Anthropic', desc: 'Claude 系列模型（内置列表）', defaultBaseUrl: 'https://api.anthropic.com/v1' },
  { id: 'qwen', name: '通义千问', desc: '阿里云 DashScope', defaultBaseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1' },
  { id: 'deepseek', name: 'DeepSeek', desc: '深度求索', defaultBaseUrl: 'https://api.deepseek.com/v1' },
  { id: 'zhipu', name: '智谱 GLM', desc: '智谱 AI 大模型', defaultBaseUrl: 'https://open.bigmodel.cn/api/paas/v4' },
  { id: 'moonshot', name: '月之暗面', desc: 'Kimi 大模型', defaultBaseUrl: 'https://api.moonshot.cn/v1' },
  { id: 'custom', name: '自定义', desc: '自定义 API 端点', defaultBaseUrl: '' },
]

const currentProvider = computed(() => providers.find(p => p.id === config.value.provider))

function switchProvider(provider: typeof providers[number]) {
  if (config.value.provider === provider.id) return
  Object.assign(config.value, { provider: provider.id, baseUrl: provider.defaultBaseUrl, customEndpoint: '', apiKey: '', modelName: '' })
  store.availableModels = []
  password.value = ''
  keyMessage.value = ''
}

function allowSave() {
  if (protectedKey.value || !config.value.apiKey?.trim()) return true
  if (store.modelConfig?.apiKey === config.value.apiKey && store.modelConfig?.baseUrl === config.value.baseUrl && store.modelConfig?.customEndpoint === config.value.customEndpoint) return true
  return confirm('此操作会将 API 密钥明文保存到当前浏览器。建议取消并先使用“加密保存”。继续明文保存吗？')
}

// 监听 store.modelConfig 变化，同步到本地 config
watch(() => store.modelConfig, (newVal) => {
  if (newVal) config.value = { ...newVal }
}, { deep: true })

// 可用模型列表：优先使用动态获取的，否则使用内置列表
const modelOptions = computed(() => {
  if (store.availableModels.length > 0) return store.availableModels
  return []
})

const hasFetchedModels = computed(() => store.availableModels.length > 0)


async function save() {
  if (!allowSave()) return
  saving.value = true
  try {
    await store.updateModelConfig(config.value)
  } catch (e) {
    // 错误已由 store 处理
  } finally {
    saving.value = false
  }
}

function reset() {
  if (store.modelConfig) config.value = { ...store.modelConfig }
}

async function testConnection() {
  if (!allowSave()) return
  testing.value = true
  try {
    // 先保存当前配置再测试
    await store.updateModelConfig(config.value)
    await store.testModelConnection()
  } catch (e) {
    // 错误已由 store 处理
  } finally {
    testing.value = false
  }
}

async function fetchModels() {
  if (!allowSave()) return
  if (!config.value.baseUrl?.trim() || !config.value.apiKey?.trim()) return
  fetchingModels.value = true
  try {
    await store.updateModelConfig(config.value)
    const models = await store.fetchModels(config.value.customEndpoint || config.value.baseUrl, config.value.apiKey, config.value.provider)
    if (!config.value.modelName && models.length) config.value.modelName = models[0]
    await store.updateModelConfig(config.value)
  } finally {
    fetchingModels.value = false
  }
}

</script>

<template>
  <div class="mx-auto max-w-4xl p-6 font-mono">
    <!-- 标题 -->
    <div class="mb-6 flex items-center justify-between">
      <div>
        <h1 class="flex items-center gap-2 text-lg font-bold text-gray-800">
          <Settings class="h-5 w-5 text-personal-600" /> AI 设置
        </h1>
        <p class="mt-1 text-xs text-gray-400">在一个页面完成模型、接口和密钥设置</p>
      </div>
      <div class="flex gap-2">
        <button class="flex items-center gap-1 rounded-md border border-gray-200 px-3 py-1.5 text-xs text-gray-600 hover:bg-gray-50" @click="reset">
          <RotateCcw class="h-3 w-3" /> 重置
        </button>
        <button class="flex items-center gap-1 rounded-md border border-personal-300 px-3 py-1.5 text-xs font-medium text-personal-700 hover:bg-personal-50" :disabled="testing" :class="{ 'opacity-50 cursor-not-allowed': testing }" @click="testConnection">
          <Loader2 v-if="testing" class="h-3 w-3 animate-spin" />
          <Wifi v-else class="h-3 w-3" /> {{ testing ? '测试中...' : '测试连接' }}
        </button>
        <button class="flex items-center gap-1 rounded-md bg-personal-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-personal-800" :disabled="saving" :class="{ 'opacity-50 cursor-not-allowed': saving }" @click="save">
          <Loader2 v-if="saving" class="h-3 w-3 animate-spin" />
          <Save v-else class="h-3 w-3" /> {{ saving ? '保存中...' : '保存配置' }}
        </button>
      </div>
    </div>

    <!-- 加载状态 -->
    <div v-if="store.loading.modelConfig" class="flex justify-center py-24">
      <Loader2 class="h-6 w-6 animate-spin text-personal-500" />
    </div>

    <template v-else>

    <!-- 提供商选择 -->
    <div class="mb-6 rounded-lg border border-gray-200 bg-white p-5">
      <div class="mb-3 flex items-center gap-2">
        <Cpu class="h-4 w-4 text-personal-600" />
        <h2 class="text-sm font-bold text-gray-800">模型提供商</h2>
      </div>
      <div class="grid grid-cols-4 gap-3">
        <button
          v-for="p in providers"
          :key="p.id"
          class="rounded-lg border-2 p-3 text-left transition"
          :class="config.provider === p.id ? 'border-personal-500 bg-personal-50' : 'border-gray-200 hover:border-gray-300'"
          :disabled="testing || saving || fetchingModels" @click="switchProvider(p)"
        >
          <p class="text-sm font-medium text-gray-800">{{ p.name }}</p>
          <p class="mt-0.5 text-[10px] text-gray-400">{{ p.desc }}</p>
        </button>
      </div>
    </div>

    <!-- API 连接配置 -->
    <div class="mb-6 rounded-lg border border-gray-200 bg-white p-5">
      <div class="mb-3 flex items-center gap-2">
        <Key class="h-4 w-4 text-personal-600" />
        <h2 class="text-sm font-bold text-gray-800">API 连接配置</h2>
      </div>
      <div class="space-y-3">
        <!-- API 地址 -->
        <div>
          <label class="mb-1 flex items-center gap-1 text-xs text-gray-500">
            <Link class="h-3 w-3" /> API 地址 (Base URL)
          </label>
          <input
            v-model="config.baseUrl"
            placeholder="https://api.openai.com/v1"
            class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none"
          />
          <p v-if="currentProvider && currentProvider.defaultBaseUrl" class="mt-1 text-[10px] text-gray-400">
            默认地址：{{ currentProvider.defaultBaseUrl }}
          </p>
        </div>
        <div>
          <label class="mb-1 flex items-center gap-1 text-xs text-gray-500">
            <Key class="h-3 w-3" /> API 密钥
          </label>
          <input
            v-model="config.apiKey"
            type="password"
            autocomplete="off"
            placeholder="粘贴当前模型提供商的 API Key"
            class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none"
          />
        </div>
        <div class="flex items-start gap-2 rounded-md border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800">
          <AlertCircle class="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />
          <p>个人离线版会将模型配置和 API 密钥保存在当前浏览器本地。普通保存使用明文，保存后刷新页面会自动恢复。若要加密，请在测试连接或获取模型之前先点击“加密保存”。加密后刷新需输入口令，口令丢失无法找回。清除浏览器数据会删除配置。</p>
        </div>
        <div class="flex flex-wrap items-center gap-2 text-xs">
          <input v-model="password" type="password" autocomplete="new-password" aria-label="本地保护口令" placeholder="本地保护口令（至少 8 位）" class="min-w-0 flex-1 rounded border p-2" />
          <button class="rounded bg-personal-700 p-2 text-white disabled:opacity-50" :disabled="saving || !config.apiKey || password.length < 8" @click="changeProtection('protect')">加密保存</button>
          <button v-if="protectedKey" class="rounded border p-2" :disabled="saving" @click="changeProtection(store.modelConfig?.apiKey ? 'lock' : 'unlock')">{{ store.modelConfig?.apiKey ? '锁定密钥' : '解锁密钥' }}</button>
          <p role="status" class="w-full text-gray-600">{{ keyMessage }}</p>
        </div>
      </div>
    </div>

    <!-- 模型选择 -->
    <div class="mb-6 rounded-lg border border-gray-200 bg-white p-5">
      <div class="mb-3 flex items-center justify-between">
        <div class="flex items-center gap-2">
          <Server class="h-4 w-4 text-personal-600" />
          <h2 class="text-sm font-bold text-gray-800">模型选择</h2>
        </div>
        <div class="flex items-center gap-2">
          <span class="text-[10px] text-gray-400">模型名称可手动填写；调用时使用本页保存的密钥。</span>
          <button class="flex items-center gap-1 rounded border border-personal-300 px-2 py-1 text-[10px] text-personal-700 hover:bg-personal-50 disabled:cursor-not-allowed disabled:opacity-50" :disabled="fetchingModels || !config.baseUrl?.trim() || !config.apiKey?.trim()" @click="fetchModels">
            <Loader2 v-if="fetchingModels" class="h-3 w-3 animate-spin" />
            <Download v-else class="h-3 w-3" />
            {{ fetchingModels ? '获取中...' : '获取模型' }}
          </button>
        </div>
      </div>

      <!-- 已获取模型提示 -->
      <div v-if="hasFetchedModels" class="mb-3 rounded-md bg-green-50 px-3 py-2 text-xs text-green-700">
        ✓ 已获取 {{ store.availableModels.length }} 个可用模型（来自 API）
      </div>

      <div class="grid grid-cols-2 gap-4">
        <div>
          <label class="mb-1 block text-xs text-gray-500">主模型</label>
          <select v-if="modelOptions.length > 0" v-model="config.modelName" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none">
            <option v-for="m in modelOptions" :key="m" :value="m">{{ m }}</option>
          </select>
          <input v-else v-model="config.modelName" placeholder="输入模型名称（如 gpt-4o）" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" />
        </div>
        <div>
          <label class="mb-1 block text-xs text-gray-500">备用模型（降级）</label>
          <select v-if="modelOptions.length > 0" v-model="config.fallbackModel" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none">
            <option value="">不使用备用</option>
            <option v-for="m in modelOptions" :key="m" :value="m">{{ m }}</option>
          </select>
          <input v-else v-model="config.fallbackModel" placeholder="如 gpt-4o-mini" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" />
        </div>
      </div>

      <div v-if="config.provider === 'custom'" class="mt-3">
        <label class="mb-1 block text-xs text-gray-500">自定义 API 端点（兼容 OpenAI 格式）</label>
        <input v-model="config.customEndpoint" placeholder="https://api.example.com/v1" class="w-full rounded-md border border-gray-200 px-3 py-2 text-sm focus:border-personal-500 focus:outline-none" />
        <p class="mt-1 text-[10px] text-gray-400">如上方已填写 Base URL，此处可留空</p>
      </div>

      <p v-if="!hasFetchedModels" class="mt-3 text-[10px] text-gray-400">
        填写 Base URL 和 API 密钥后点击“获取模型”；兼容 OpenAI 风格的 /models 接口及 CCSwitch 类代理路径。若浏览器报跨域错误，请在代理端启用 CORS。
      </p>
    </div>

    <!-- 参数配置 -->
    <div class="mb-6 rounded-lg border border-gray-200 bg-white p-5">
      <div class="mb-4 flex items-center justify-between">
        <div class="flex items-center gap-2">
          <Activity class="h-4 w-4 text-personal-600" />
          <h2 class="text-sm font-bold text-gray-800">生成参数</h2>
        </div>
        <button class="text-xs text-personal-600 hover:underline" @click="showAdvanced = !showAdvanced">
          {{ showAdvanced ? '收起高级选项' : '展开高级选项' }}
        </button>
      </div>

      <div class="space-y-5">
        <!-- Temperature -->
        <div>
          <div class="mb-1 flex items-center justify-between">
            <label class="flex items-center gap-1 text-xs text-gray-600">
              <Thermometer class="h-3 w-3" /> Temperature (创造性)
            </label>
            <span class="rounded bg-personal-50 px-2 py-0.5 text-xs font-bold text-personal-700">{{ config.temperature }}</span>
          </div>
          <input v-model.number="config.temperature" type="range" min="0" max="2" step="0.1" class="w-full accent-personal-600" />
          <div class="flex justify-between text-[9px] text-gray-400">
            <span>精确 (0)</span><span>平衡 (1)</span><span>创造 (2)</span>
          </div>
        </div>

        <!-- Max Tokens -->
        <div>
          <div class="mb-1 flex items-center justify-between">
            <label class="flex items-center gap-1 text-xs text-gray-600">
              <Hash class="h-3 w-3" /> Max Tokens (最大长度)
            </label>
            <span class="rounded bg-personal-50 px-2 py-0.5 text-xs font-bold text-personal-700">{{ config.maxTokens }}</span>
          </div>
          <input v-model.number="config.maxTokens" type="range" min="500" max="8000" step="100" class="w-full accent-personal-600" />
        </div>

        <!-- Top P -->
        <div v-if="showAdvanced">
          <div class="mb-1 flex items-center justify-between">
            <label class="flex items-center gap-1 text-xs text-gray-600">
              <Zap class="h-3 w-3" /> Top P (核采样)
            </label>
            <span class="rounded bg-personal-50 px-2 py-0.5 text-xs font-bold text-personal-700">{{ config.topP }}</span>
          </div>
          <input v-model.number="config.topP" type="range" min="0" max="1" step="0.05" class="w-full accent-personal-600" />
        </div>

        <!-- Frequency Penalty -->
        <div v-if="showAdvanced">
          <div class="mb-1 flex items-center justify-between">
            <label class="flex items-center gap-1 text-xs text-gray-600">
              <RefreshCw class="h-3 w-3" /> Frequency Penalty (频率惩罚)
            </label>
            <span class="rounded bg-personal-50 px-2 py-0.5 text-xs font-bold text-personal-700">{{ config.frequencyPenalty }}</span>
          </div>
          <input v-model.number="config.frequencyPenalty" type="range" min="-2" max="2" step="0.1" class="w-full accent-personal-600" />
        </div>
      </div>
    </div>

    <!-- 功能开关 -->
    <div class="mb-6 rounded-lg border border-gray-200 bg-white p-5">
      <div class="mb-3 flex items-center gap-2">
        <Zap class="h-4 w-4 text-personal-600" />
        <h2 class="text-sm font-bold text-gray-800">功能开关</h2>
      </div>
      <div class="space-y-3">
        <label class="flex items-center justify-between cursor-pointer">
          <div>
            <p class="text-sm text-gray-700">流式输出</p>
            <p class="text-[10px] text-gray-400">实时返回生成内容</p>
          </div>
          <div class="relative">
            <input v-model="config.streamOutput" type="checkbox" class="sr-only peer" />
            <div class="h-5 w-9 rounded-full bg-gray-200 peer-checked:bg-personal-600 transition"></div>
            <div class="absolute left-0.5 top-0.5 h-4 w-4 rounded-full bg-white transition peer-checked:translate-x-4"></div>
          </div>
        </label>
        <label class="flex items-center justify-between cursor-pointer">
          <div>
            <p class="text-sm text-gray-700">上下文记忆</p>
            <p class="text-[10px] text-gray-400">记住最近 {{ config.memoryRounds }} 轮对话</p>
          </div>
          <div class="relative">
            <input v-model="config.contextMemory" type="checkbox" class="sr-only peer" />
            <div class="h-5 w-9 rounded-full bg-gray-200 peer-checked:bg-personal-600 transition"></div>
            <div class="absolute left-0.5 top-0.5 h-4 w-4 rounded-full bg-white transition peer-checked:translate-x-4"></div>
          </div>
        </label>
        <label class="flex items-center justify-between cursor-pointer">
          <div>
            <p class="text-sm text-gray-700">自动重试</p>
            <p class="text-[10px] text-gray-400">请求失败时自动重试 {{ config.retryCount }} 次</p>
          </div>
          <div class="relative">
            <input v-model="config.autoRetry" type="checkbox" class="sr-only peer" />
            <div class="h-5 w-9 rounded-full bg-gray-200 peer-checked:bg-personal-600 transition"></div>
            <div class="absolute left-0.5 top-0.5 h-4 w-4 rounded-full bg-white transition peer-checked:translate-x-4"></div>
          </div>
        </label>
      </div>
    </div>

    <!-- System Prompt -->
    <div class="mb-6 rounded-lg border border-gray-200 bg-white p-5">
      <div class="mb-3 flex items-center gap-2">
        <MessageSquare class="h-4 w-4 text-personal-600" />
        <h2 class="text-sm font-bold text-gray-800">System Prompt</h2>
      </div>
      <textarea
        v-model="config.systemPrompt"
        rows="4"
        class="w-full rounded-md border border-gray-200 px-3 py-2 text-xs leading-relaxed focus:border-personal-500 focus:outline-none"
        placeholder="定义 AI 的角色和行为..."
      ></textarea>
      <p class="mt-2 text-[10px] text-gray-400">提示词将作为系统消息发送给模型，影响所有后续生成</p>
    </div>
    </template>
  </div>
</template>
