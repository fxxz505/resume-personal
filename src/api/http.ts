export interface ApiResponse<T = unknown> {
  code: number
  message: string
  data: T
  timestamp: number
}

export const ErrorCodes = {
  SUCCESS: 0,
  PARAM_INVALID: 1001,
  UNAUTHORIZED: 1002,
  FORBIDDEN: 1003,
  NOT_FOUND: 1004,
  FILE_PARSE_FAILED: 2001,
  AI_TIMEOUT: 3001,
  AI_UNAVAILABLE: 3002,
  AI_QUOTA_EXCEEDED: 3003,
  API_KEY_INVALID: 3004,
  MODEL_CONFIG_ERROR: 4001,
  INTERNAL_ERROR: 5001,
} as const

export class ApiError extends Error {
  constructor(public code: number, message: string, public httpStatus = 400) {
    super(message)
    this.name = 'ApiError'
  }
}

/**
 * The personal edition has no application backend or login state. Keep these
 * exports as defensive compatibility shims so an accidental legacy call fails
 * locally instead of silently sending a credentialed request to `/api`.
 */
export function setAccessToken(_token: string | null): void {}

export function clearAuth(): void {}

export function isAuthenticated(): boolean {
  return false
}

export async function request<T>(_path: string, _init: RequestInit = {}, _retry = true): Promise<ApiResponse<T>> {
  throw new ApiError(ErrorCodes.AI_UNAVAILABLE, '个人版不连接需要登录的应用后端。', 503)
}

export type SseEventName = 'meta' | 'delta' | 'done' | 'error'

/** Consume the authenticated backend SSE protocol without exposing provider keys to the browser. */
export async function streamSse(
  _path: string,
  _payload: unknown,
  _onEvent: (event: SseEventName, data: Record<string, unknown>) => void,
  _signal?: AbortSignal,
): Promise<void> {
  throw new ApiError(ErrorCodes.AI_UNAVAILABLE, '个人版不使用需要登录的 AI 对话后端。', 503)
}

export async function refreshAccessToken(): Promise<void> {
  throw new ApiError(ErrorCodes.UNAUTHORIZED, '个人版不使用登录令牌。', 401)
}

export function getStoredUserInfo(): null {
  return null
}

export function setAutoLogin(_enabled: boolean): void {}
export function isAutoLoginEnabled(): boolean { return false }
export function generateId(prefix: string): string {
  return `${prefix}_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`
}
