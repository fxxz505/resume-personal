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

export function buildAnalyticsContext(applications: Application[], interviews: InterviewReview[]): AnalyticsContext {
  const ratings = interviews.map((item) => item.overallRating).filter((rating) => Number.isFinite(rating))
  return {
    applications: applications.map(({ company, position, channel, currentStatus, appliedDate, interviewDate, matchScore }) => ({
      company, position, channel, currentStatus, appliedDate, interviewDate, matchScore,
    })),
    interviews: interviews.map(({ company, position, interviewDate, interviewType, overallRating, outcome, selfReflection, improvementNotes }) => ({
      company, position, interviewDate, interviewType, overallRating, outcome, selfReflection, improvementNotes,
    })),
    summary: {
      totalApplications: applications.length,
      interviewingApplications: applications.filter((item) => ['interviewing', 'offer'].includes(item.currentStatus)).length,
      offers: applications.filter((item) => item.currentStatus === 'offer').length,
      interviewReviews: interviews.length,
      passedReviews: interviews.filter((item) => item.outcome === 'passed').length,
      averageInterviewRating: ratings.length ? Number((ratings.reduce((sum, rating) => sum + rating, 0) / ratings.length).toFixed(1)) : null,
    },
  }
}
