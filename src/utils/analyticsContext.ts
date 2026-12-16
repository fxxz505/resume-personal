import type { Application, InterviewReview } from '@/types'

export interface AnalyticsContext {
  applications: Array<Pick<Application, 'company' | 'position' | 'channel' | 'currentStatus' | 'appliedDate' | 'interviewDate' | 'matchScore'>>
  interviews: Array<Pick<InterviewReview, 'company' | 'position' | 'interviewDate' | 'interviewType' | 'overallRating' | 'outcome' | 'selfReflection' | 'improvementNotes'>>
  summary: {
    totalApplications: number
    interviewingApplications: number
    offers: number
    interviewReviews: number
    passedReviews: number
    averageInterviewRating: number | null
  }
}

export function reached(app: Application, ...statuses: Application['currentStatus'][]) {
  return statuses.includes(app.currentStatus) || !!app.statusHistory?.some(step => statuses.includes(step.toStatus))
}

export function wasSubmitted(app: Application) {
  return !!app.submittedAt || reached(app, 'applied', 'viewed', 'interviewing', 'offer')
    || (app.currentStatus === 'rejected' && !app.statusHistory?.some(step => step.fromStatus === 'pending' || step.toStatus === 'pending'))
}

export function applicationStats(records: Application[]) {
  const sent = records.filter(wasSubmitted)
  return {
    sent: sent.length,
    viewed: sent.filter(a => reached(a, 'viewed', 'interviewing', 'offer')).length,
    interviewed: sent.filter(a => reached(a, 'interviewing', 'offer')).length,
    offered: sent.filter(a => reached(a, 'offer')).length,
  }
}

export function buildAnalyticsContext(applications: Application[], interviews: InterviewReview[]): AnalyticsContext {
  const stats = applicationStats(applications)
  const ratings = interviews.map((item) => item.overallRating).filter((rating) => Number.isFinite(rating))
  return {
    applications: applications.filter(wasSubmitted).map(({ company, position, channel, currentStatus, appliedDate, interviewDate, matchScore }) => ({
      company, position, channel, currentStatus, appliedDate, interviewDate, matchScore,
    })),
    interviews: interviews.map(({ company, position, interviewDate, interviewType, overallRating, outcome, selfReflection, improvementNotes }) => ({
      company, position, interviewDate, interviewType, overallRating, outcome, selfReflection, improvementNotes,
    })),
    summary: {
      totalApplications: stats.sent,
      interviewingApplications: stats.interviewed,
      offers: stats.offered,
      interviewReviews: interviews.length,
      passedReviews: interviews.filter((item) => item.outcome === 'passed').length,
      averageInterviewRating: ratings.length ? Number((ratings.reduce((sum, rating) => sum + rating, 0) / ratings.length).toFixed(1)) : null,
    },
  }
}
