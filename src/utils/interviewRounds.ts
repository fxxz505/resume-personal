import type { Application, InterviewRound } from '@/types'

// Old backups stored only one appointment directly on the application.
export function roundsOf(app: Application): InterviewRound[] {
  if (app.interviewRounds?.length) return app.interviewRounds
  return app.interviewDate ? [{ interviewDate: app.interviewDate, interviewDetails: app.interviewDetails }] : []
}
