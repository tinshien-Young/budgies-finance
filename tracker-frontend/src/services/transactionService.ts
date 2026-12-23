import { api } from './apiClient'

export interface Transaction {
  id: string
  description: string
  amount: number
  signedAmount: number
  type: 'income' | 'expense'
  date: string
  transactionDate: string
  source?: string
  categoryId: string | null
  categoryName?: string | null
  accountId: string | null
  accountName?: string | null
}

export interface CreateTransactionPayload {
  description: string
  amount: number
  type: 'income' | 'expense'
  transactionDate: string
  accountName: string
  currency?: string
  categoryId?: string | null
}

export interface UpdateTransactionPayload {
  description?: string
  amount?: number
  transactionDate?: string
  categoryId?: string | null
  accountId?: string | null
}

export interface TransactionOptionsResponse {
  accounts: Array<{
    id: string
    name: string
    balance: number
    currency: string
    type: string
  }>
  categories?: Array<{
    id: string
    name: string
    type: string
    isDefault?: boolean
  }>
}

function normalizeTransaction(raw: any): Transaction {
  const signed = Number(raw.amount ?? 0)
  const type: 'income' | 'expense' = signed < 0 ? 'expense' : 'income'
  const rawDate = raw.transactionDate || raw.date || new Date().toISOString().slice(0, 10)
  const dateStr = String(rawDate).slice(0, 10)

  return {
    id: String(raw.id),
    description: raw.description ?? 'Untitled Transaction',
    amount: Math.abs(signed),
    signedAmount: signed,
    type,
    date: dateStr,
    transactionDate: dateStr,
    source: raw.source,
    categoryId: raw.categoryId ?? null,
    categoryName: raw.categoryName ?? null,
    accountId: raw.accountId ?? null,
    accountName: raw.accountName ?? null,
  }
}

export async function getTransactions(): Promise<Transaction[]> {
  const data = await api.get<any[]>('/api/transactions')
  return data.map(normalizeTransaction)
}

export async function getTransactionById(transactionId: string): Promise<Transaction> {
  const data = await api.get<any>(`/api/transactions/${transactionId}`)
  return normalizeTransaction(data)
}

export async function getTransactionOptions(): Promise<TransactionOptionsResponse> {
  return await api.get<TransactionOptionsResponse>('/api/transactions/options')
}

export async function createTransaction(payload: CreateTransactionPayload): Promise<Transaction> {
  const signedAmount =
    payload.type === 'expense'
      ? -Math.abs(payload.amount)
      : Math.abs(payload.amount)

  const body = {
    description: payload.description,
    amount: signedAmount,
    transactionDate: payload.transactionDate,
    accountName: payload.accountName,
    currency: payload.currency || 'AUD',
    categoryId: payload.categoryId || null,
  }

  const data = await api.post<any>('/api/transactions', body)
  return normalizeTransaction(data)
}

export async function updateTransaction(
  transactionId: string,
  payload: UpdateTransactionPayload
): Promise<Transaction> {
  const body: Record<string, any> = {}

  if (payload.amount !== undefined) body.amount = payload.amount
  if (payload.description !== undefined) body.description = payload.description
  if (payload.transactionDate !== undefined) body.transactionDate = payload.transactionDate
  if (payload.accountId !== undefined) body.accountId = payload.accountId
  if ('categoryId' in payload) body.categoryId = payload.categoryId

  const data = await api.patch<any>(`/api/transactions/${transactionId}`, body)
  return normalizeTransaction(data)
}

export async function deleteTransaction(transactionId: string): Promise<void> {
  await api.delete<void>(`/api/transactions/${transactionId}`)
}