import { api } from './apiClient'

export interface Category {
  id: string
  name: string
  type: 'income' | 'expense'
  isDefault: boolean
  userId?: string | null
}

export interface CreateCategoryPayload {
  name: string
  type: 'income' | 'expense'
}

export interface UpdateCategoryPayload {
  name?: string
  type?: 'income' | 'expense'
}

function normalizeCategory(raw: any): Category {
  return {
    id: String(raw.id),
    name: raw.name,
    type: raw.type?.toLowerCase() === 'income' ? 'income' : 'expense',
    isDefault: Boolean(raw.isDefault ?? raw.is_default),
    userId: raw.userId ?? raw.user_id ?? null,
  }
}

export async function getCategories(): Promise<Category[]> {
  const data = await api.get<any[]>('/api/categories')
  return data.map(normalizeCategory)
}

export async function createCategory(payload: CreateCategoryPayload): Promise<Category> {
  const data = await api.post<any>('/api/categories', payload)
  return normalizeCategory(data)
}

export async function updateCategory(id: string, payload: UpdateCategoryPayload): Promise<Category> {
  const data = await api.patch<any>(`/api/categories/${id}`, payload)
  return normalizeCategory(data)
}

export async function deleteCategory(id: string): Promise<void> {
  await api.delete<void>(`/api/categories/${id}`)
}