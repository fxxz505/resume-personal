export interface AutoBackupSummary {
  createdAt: string
}

const MAX_AUTO_BACKUPS = 1

/** LocalStorage is small, so automatic backups keep only the newest full snapshot. */
export function retainRecentBackups<T extends AutoBackupSummary>(backups: T[]): T[] {
  return [...backups]
    .sort((left, right) => right.createdAt.localeCompare(left.createdAt))
    .slice(0, MAX_AUTO_BACKUPS)
}

export function isStorageQuotaError(error: unknown): boolean {
  return error instanceof DOMException && (
    error.name === 'QuotaExceededError'
    || error.name === 'NS_ERROR_DOM_QUOTA_REACHED'
  )
}
