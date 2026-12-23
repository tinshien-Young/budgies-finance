export interface Category {
  id: string
  name: string
  type: 'income' | 'expense'
  owner: string | null // null = system default, string = user ID
  is_default: boolean
}

const STORAGE_KEY = 'mock_categories_store'
const CURRENT_MOCK_USER_ID = 'user_123'

const seedCategories: Category[] = [
  // Non custom (default) Categories
  { id: 'cat-def-1', name: 'Housing & Rent', type: 'expense', owner: null, is_default: true },
  { id: 'cat-def-2', name: 'Utilities & Bills', type: 'expense', owner: null, is_default: true },
  { id: 'cat-def-3', name: 'Groceries & Supermarket', type: 'expense', owner: null, is_default: true },
  { id: 'cat-def-4', name: 'Public Transit & Fuel', type: 'expense', owner: null, is_default: true },
  { id: 'cat-def-5', name: 'Dining Out & Takeaway', type: 'expense', owner: null, is_default: true },
  { id: 'cat-def-6', name: 'Healthcare & Medical', type: 'expense', owner: null, is_default: true },
  { id: 'cat-def-7', name: 'Salary & Wages', type: 'income', owner: null, is_default: true },
  { id: 'cat-def-8', name: 'Investment Dividends', type: 'income', owner: null, is_default: true },
  { id: 'cat-def-9', name: 'Government Benefits', type: 'income', owner: null, is_default: true },

  // Custom categories
  { id: 'cat-cust-1', name: 'Freelance Design', type: 'income', owner: 'user_123', is_default: false },
  { id: 'cat-cust-2', name: 'Gym & Climbing Membership', type: 'expense', owner: 'user_123', is_default: false },
  { id: 'cat-cust-3', name: 'Motorcycle Gear & Maintenance', type: 'expense', owner: 'user_123', is_default: false },
]

function getStoredCategories(): Category[] {
  const raw = localStorage.getItem(STORAGE_KEY)
  if (!raw) {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(seedCategories))
    return seedCategories
  }
  try {
    return JSON.parse(raw)
  } catch {
    return seedCategories
  }
}

function persistCategories(categories: Category[]): void {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(categories))
}

const delay = (ms = 200) => new Promise((resolve) => setTimeout(resolve, ms))

// Returns all default categories PLUS categories owned by the current user
export async function fetchAllCategories(): Promise<Category[]> {
  await delay()
  const all = getStoredCategories()
  return all.filter((c) => c.is_default || c.owner === CURRENT_MOCK_USER_ID)
}

export async function updateCategoryName(id: string, name: string): Promise<Category> {
  await delay()
  const all = getStoredCategories()
  const category = all.find((c) => c.id === id)

  if (!category) {
    throw new Error('Category not found.')
  }

  // Acceptance Criteria: Direct API calls to modify default categories are strictly rejected
  if (category.is_default) {
    throw new Error('Forbidden: Default system categories cannot be modified.')
  }

  // Ownership verification
  if (category.owner !== CURRENT_MOCK_USER_ID) {
    throw new Error('Forbidden: You do not have permission to edit this category.')
  }

  category.name = name.trim()
  persistCategories(all)
  return { ...category }
}

export async function removeCategory(id: string): Promise<void> {
  await delay()
  const all = getStoredCategories()
  const category = all.find((c) => c.id === id)

  if (!category) {
    throw new Error('Category not found.')
  }

  // Acceptance Criteria: Direct API calls to delete default categories are strictly rejected
  if (category.is_default) {
    throw new Error('Forbidden: Default system categories cannot be deleted.')
  }

  // Ownership verification
  if (category.owner !== CURRENT_MOCK_USER_ID) {
    throw new Error('Forbidden: You do not have permission to delete this category.')
  }

  const filtered = all.filter((c) => c.id !== id)
  persistCategories(filtered)
}

const VALID_TYPES: Category['type'][] = ['income', 'expense']

export interface CreateCategoryPayload {
  name: string
  type: Category['type']
}

export async function createCategory(payload: CreateCategoryPayload): Promise<Category> {
  await delay()
  const all = getStoredCategories()

  // Required field validation & enum enforcement
  if (!payload.type || !VALID_TYPES.includes(payload.type)) {
    throw new Error('Validation Error: Category type is required and must be either "income" or "expense".')
  }

  const trimmedName = payload.name?.trim()
  if (!trimmedName) {
    throw new Error('Validation Error: Category name is required.')
  }

  const newCategory: Category = {
    id: `cat-cust-${Date.now()}`,
    name: trimmedName,
    type: payload.type,
    owner: CURRENT_MOCK_USER_ID,
    is_default: false,
  }

  all.push(newCategory)
  persistCategories(all)
  return newCategory
}