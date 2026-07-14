export function buildModelEndpoints(baseUrl: string): string[] {
  const base = baseUrl.trim().replace(/\/+$/, '')
  if (!base) return []
  if (base.endsWith('/models')) return [base]

  const endpoints = [`${base}/models`]
  if (!/\/v\d+$/i.test(base)) endpoints.push(`${base}/v1/models`)
  for (const suffix of ['/api/claudecode', '/api/anthropic', '/apps/anthropic', '/api/coding', '/claudecode', '/anthropic', '/step_plan', '/coding', '/claude']) {
    if (base.endsWith(suffix)) {
      const root = base.slice(0, -suffix.length).replace(/\/+$/, '')
      if (root) endpoints.push(`${root}/v1/models`, `${root}/models`)
      break
    }
  }
  return [...new Set(endpoints)]
}

export function extractModelIds(payload: unknown): string[] {
  const data = Array.isArray(payload)
    ? payload
    : Array.isArray((payload as { data?: unknown[] })?.data)
      ? (payload as { data: unknown[] }).data
      : Array.isArray((payload as { models?: unknown[] })?.models)
        ? (payload as { models: unknown[] }).models
        : []

  return [...new Set(data
    .map((item) => typeof item === 'string' ? item : (item as { id?: unknown; name?: unknown })?.id ?? (item as { name?: unknown })?.name)
    .filter((model): model is string => typeof model === 'string' && model.trim().length > 0)
    .map((model) => model.trim()))]
    .sort((a, b) => a.localeCompare(b))
}
