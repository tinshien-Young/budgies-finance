import { api } from './apiClient'

export interface Account {
  id: string
  name: string
  type: string
  balance: number
  currency: string
  institutionName?: string | null
}

export interface CreateAccountPayload {
  name: string
  currency?: string
}

export interface UpdateAccountPayload {
  name?: string
  currency?: string
}

export interface ImportTransactionsResponse {
  importedCount: number
  accountId: string
  accountName: string
}

function normalizeAccount(raw: any): Account {
  return {
    id: String(raw.id),
    name: raw.name ?? 'Unnamed Account',
    type: raw.type ?? 'bank',
    balance: Number(raw.balance ?? 0),
    currency: raw.currency ?? 'AUD',
    institutionName: raw.institutionName ?? null,
  }
}

export async function getAccounts(): Promise<Account[]> {
  const data = await api.get<any[]>('/api/accounts')
  return data.map(normalizeAccount)
}

export async function getAccountById(accountId: string): Promise<Account> {
  const data = await api.get<any>(`/api/accounts/${accountId}`)
  return normalizeAccount(data)
}

export async function createAccount(payload: CreateAccountPayload): Promise<Account> {
  const data = await api.post<any>('/api/accounts', {
    name: payload.name.trim(),
    currency: payload.currency || 'AUD',
  })
  return normalizeAccount(data)
}

export async function updateAccount(
  accountId: string,
  payload: UpdateAccountPayload
): Promise<Account> {
  const body: Record<string, any> = {}
  if (payload.name !== undefined) body.name = payload.name.trim()
  if (payload.currency !== undefined) body.currency = payload.currency

  const data = await api.patch<any>(`/api/accounts/${accountId}`, body)
  return normalizeAccount(data)
}

export async function deleteAccount(accountId: string): Promise<void> {
  await api.delete<void>(`/api/accounts/${accountId}`)
}

export async function importCsvStatement(
  file: File,
  accountName: string,
  currency: string
): Promise<ImportTransactionsResponse> {
  const formData = new FormData()
  formData.append('file', file)

  const query = new URLSearchParams({
    accountName: accountName.trim(),
    currency,
  })

  const response = await fetch(`/api/transactions/import?${query}`, {
    method: 'POST',
    credentials: 'include',
    body: formData,
  })

  if (!response.ok) {
    const errorData = await response.json().catch(() => null)
    throw new Error(errorData?.message || 'Failed to import statement CSV.')
  }

  return (await response.json()) as ImportTransactionsResponse
}

export async function exportCsvTransactions(): Promise<{ blob: Blob; filename: string }> {
  const response = await fetch('/api/transactions/export', {
    credentials: 'include',
  })

  if (!response.ok) {
    const errorData = await response.json().catch(() => null)
    throw new Error(errorData?.message || 'Failed to export transactions.')
  }

  const blob = await response.blob()
  const disposition = response.headers.get('content-disposition') || ''
  const serverFilename = disposition.match(/filename="?([^";]+)"?/i)?.[1]
  const fallbackFilename = `transactions-ledger-${new Date().toISOString().slice(0, 10)}.csv`

  return {
    blob,
    filename: serverFilename || fallbackFilename,
  }
}
