import { api } from './apiClient'

export interface Goal {
  id: string
  name: string
  targetAmount: number
  currentAmount: number
  progressPercent: number
  targetDate: string
  status: 'in_progress' | 'completed' | 'failed'
}

export interface CreateGoalPayload {
  name: string
  targetAmount: string | number
  targetDate: string
}

export interface GoalContributionPayload {
  amount: string | number
}

export function getGoals(): Promise<Goal[]> {
  return api.get<Goal[]>('/api/goals')
}

export function createGoal(payload: CreateGoalPayload): Promise<Goal> {
  return api.post<Goal>('/api/goals', payload)
}

export function contributeToGoal(goalId: string, payload: GoalContributionPayload): Promise<Goal> {
  return api.post<Goal>(`/api/goals/${encodeURIComponent(goalId)}/contributions`, payload)
}

export interface GoalPlan {
  facts: {
    currency: string
    remainingAmount: number
    targetDate: string
    daysRemaining: number
    weeklyTarget: number | null
    periodStart: string
    periodEnd: string
    transactionCount: number
    averageMonthlyIncome: number
    averageMonthlyExpenses: number
    categories: { category: string; averageMonthlyAmount: number }[]
    limitations: string[]
  }
  advice: { summary: string; suggestions: string[]; assumptions: string[] }
  generatedAt: string
}

export interface GoalPlanPayload {
  currency: string
  preferences: string
}

export function generateGoalPlan(goalId: string, payload: GoalPlanPayload): Promise<GoalPlan> {
  return api.post<GoalPlan>(`/api/goals/${encodeURIComponent(goalId)}/plan`, payload)
}
