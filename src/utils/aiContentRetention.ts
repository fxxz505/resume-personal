function compact(value: string): string {
  return value.replace(/[\s\-•·，。；;、:：]/g, '')
}

/** Reject polishing drafts that discard a substantial portion of the source facts. */
export function hasExcessiveContentLoss(before: string, after: string): boolean {
  const source = compact(before)
  const draft = compact(after)
  if (source.length < 30) return false
  return draft.length < source.length * 0.72
}
