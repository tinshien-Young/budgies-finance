import { fetchAllCategories, type Category } from './categoryMock'

export interface BudgetCategoryLimit {
  id: string
  budgetId: string
  categoryId: string
  limitAmount: number
}

export interface Budget {
  id: string
  name: string
  month: string
  totalAmount: number
  owner: string
}

export interface CategoryLimitDetail extends BudgetCategoryLimit {
  categoryName: string
  categoryType: Category['type']
  isDefault: boolean
}

const STORAGE_KEY_BUDGETS = 'mock_budgets_store'
const STORAGE_KEY_LIMITS = 'mock_budget_category_limits_store'
const CURRENT_MOCK_USER_ID = 'user_123'

const seedBudgets: Budget[] = [
  {
    id: 'b-1',
    name: 'September 2026 Monthly Budget',
    month: '2026-09',
    totalAmount: 3500.0,
    owner: CURRENT_MOCK_USER_ID,
  },
]

const seedLimits: BudgetCategoryLimit[] = [
  {
    id: 'lim-1',
    budgetId: 'b-1',
    categoryId: 'cat-def-1', // Housing & Rent
    limitAmount: 1600.0,
  },
  {
    id: 'lim-2',
    budgetId: 'b-1',
    categoryId: 'cat-def-3', // Groceries & Supermarket
    limitAmount: 600.0,
  },
  {
    id: 'lim-3',
    budgetId: 'b-1',
    categoryId: 'cat-def-4', // Public Transit & Fuel
    limitAmount: 250.0,
  },
]

function getStoredBudgets(): Budget[] {
  const raw = localStorage.getItem(STORAGE_KEY_BUDGETS)
  if (!raw) {
    localStorage.setItem(STORAGE_KEY_BUDGETS, JSON.stringify(seedBudgets))
    return seedBudgets
  }
  try {
    return JSON.parse(raw)
  } catch {
    return seedBudgets
  }
}

function getStoredLimits(): BudgetCategoryLimit[] {
  const raw = localStorage.getItem(STORAGE_KEY_LIMITS)
  if (!raw) {
    localStorage.setItem(STORAGE_KEY_LIMITS, JSON.stringify(seedLimits))
    return seedLimits
  }
  try {
    return JSON.parse(raw)
  } catch {
    return seedLimits
  }
}

function persistLimits(limits: BudgetCategoryLimit[]): void {
  localStorage.setItem(STORAGE_KEY_LIMITS, JSON.stringify(limits))
}

const delay = (ms = 180) => new Promise((resolve) => setTimeout(resolve, ms))

export async function fetchActiveBudget(): Promise<Budget> {
  await delay()
  const budgets = getStoredBudgets()
  const userBudget = budgets.find((b) => b.owner === CURRENT_MOCK_USER_ID)
  if (!userBudget) throw new Error('No active budget found.')
  return userBudget
}

export async function fetchBudgetCategoryLimits(budgetId: string): Promise<CategoryLimitDetail[]> {
  await delay()
  const limits = getStoredLimits().filter((l) => l.budgetId === budgetId)
  const categories = await fetchAllCategories()

  return limits.map((lim) => {
    const matchedCategory = categories.find((c) => c.id === lim.categoryId)
    return {
      ...lim,
      categoryName: matchedCategory ? matchedCategory.name : 'Unknown Category',
      categoryType: matchedCategory ? matchedCategory.type : 'expense',
      isDefault: matchedCategory ? matchedCategory.is_default : false,
    }
  })
}

export async function setOrUpdateCategoryLimit(
  budgetId: string,
  categoryId: string,
  amount: number
): Promise<BudgetCategoryLimit> {
  await delay()

  if (typeof amount !== 'number' || isNaN(amount) || amount <= 0) {
    throw new Error('Limit amount must be a positive number greater than 0.')
  }

  const limits = getStoredLimits()
  const existing = limits.find(
    (l) => l.budgetId === budgetId && l.categoryId === categoryId
  )

  let result: BudgetCategoryLimit

  if (existing) {
    existing.limitAmount = Number(amount.toFixed(2))
    result = existing
  } else {
    result = {
      id: `lim-${Date.now()}`,
      budgetId,
      categoryId,
      limitAmount: Number(amount.toFixed(2)),
    }
    limits.push(result)
  }

  persistLimits(limits)
  return { ...result }
}

export async function removeCategoryLimit(limitId: string): Promise<void> {
  await delay()
  const limits = getStoredLimits()
  const filtered = limits.filter((l) => l.id !== limitId)
  persistLimits(filtered)
}