import { api } from './apiClient'

export interface BudgetLimit {
  id: string
  categoryId: string
  categoryName: string
  limitAmount: number
  ruleType?: string | null
}

export interface Budget {
  id: string
  name: string
  period: string
  startDate: string
  endDate?: string
  month: string
  totalAmount: number
  categoryLimits: BudgetLimit[]
}

export interface CreateBudgetPayload {
  name: string
  period: 'MONTHLY' | 'WEEKLY' | 'YEARLY' | string
  startDate: string
  targetAmount?: number
}

export interface SetBudgetLimitPayload {
  limitAmount: number
  ruleType?: string | null
}

function normalizeBudget(raw: any): Budget {
  const limits: BudgetLimit[] = (raw.categoryLimits || []).map((l: any) => ({
    id: String(l.id),
    categoryId: String(l.categoryId),
    categoryName: l.categoryName ?? 'Unspecified Category',
    limitAmount: Number(l.limitAmount ?? 0),
    ruleType: l.ruleType ?? null,
  }))

  const rawStartDate = raw.startDate ? String(raw.startDate).slice(0, 10) : new Date().toISOString().slice(0, 10)
  const dateObj = new Date(rawStartDate)
  const monthLabel = isNaN(dateObj.getTime())
    ? 'Current Cycle'
    : dateObj.toLocaleDateString('en-AU', { month: 'long', year: 'numeric' })

  return {
    id: String(raw.id),
    name: raw.name ?? 'Operating Budget',
    period: raw.period ?? 'MONTHLY',
    startDate: rawStartDate,
    endDate: raw.endDate ? String(raw.endDate).slice(0, 10) : undefined,
    month: monthLabel,
    totalAmount: Number(raw.totalAmount ?? 0),
    categoryLimits: limits,
  }
}

export async function getBudgets(): Promise<Budget[]> {
  const data = await api.get<any[]>('/api/budgets')
  return data.map(normalizeBudget)
}

export async function getBudgetById(budgetId: string): Promise<Budget> {
  const data = await api.get<any>(`/api/budgets/${budgetId}`)
  return normalizeBudget(data)
}

export async function createBudget(payload: CreateBudgetPayload): Promise<Budget> {
  const data = await api.post<any>('/api/budgets', {
    name: payload.name.trim(),
    totalAmount: payload.targetAmount && payload.targetAmount > 0 ? payload.targetAmount : 2500,
    period: payload.period,
    startDate: payload.startDate,
  })

  return normalizeBudget(data)
}

export async function updateBudgetTarget(budgetId: string, newTarget: number): Promise<Budget> {
  const data = await api.patch<any>(`/api/budgets/${budgetId}`, { totalAmount: newTarget })
  return normalizeBudget(data)
}

export async function setCategoryLimit(
  budgetId: string,
  categoryId: string,
  payload: SetBudgetLimitPayload
): Promise<BudgetLimit> {
  const body: Record<string, any> = {
    limitAmount: payload.limitAmount,
  }
  if (payload.ruleType) {
    body.ruleType = payload.ruleType
  }

  const data = await api.put<any>(
    `/api/budgets/${budgetId}/categories/${categoryId}`,
    body
  )

  return {
    id: String(data.id),
    categoryId: String(data.categoryId),
    categoryName: data.categoryName,
    limitAmount: Number(data.limitAmount),
    ruleType: data.ruleType ?? null,
  }
}