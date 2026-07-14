export interface VariantStats {
  sent: number
  viewed: number
  interviewed: number
  offered: number
}

export interface VariantMetrics {
  viewRate: number
  interviewRate: number
  offerRate: number
}

export function getVariantMetrics(stats: VariantStats): VariantMetrics {
  if (!stats.sent) return { viewRate: 0, interviewRate: 0, offerRate: 0 }
  return {
    viewRate: Math.round((stats.viewed / stats.sent) * 1000) / 10,
    interviewRate: Math.round((stats.interviewed / stats.sent) * 1000) / 10,
    offerRate: Math.round((stats.offered / stats.sent) * 1000) / 10,
  }
}

export function chooseWinner(a: VariantStats, b: VariantStats): 'A' | 'B' | 'inconclusive' | undefined {
  if (a.sent < 10 || b.sent < 10) return undefined
  const aMetrics = getVariantMetrics(a)
  const bMetrics = getVariantMetrics(b)
  if (Math.abs(aMetrics.interviewRate - bMetrics.interviewRate) < 5) return 'inconclusive'
  return aMetrics.interviewRate > bMetrics.interviewRate ? 'A' : 'B'
}
