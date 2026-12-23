import { api } from './apiClient'

export interface BankConnection {
  id: string
  provider: string
  status: 'awaiting-consent' | 'connected' | 'error'
  lastSyncedAt: string | null
  accountCount: number
}

export interface BankAuthLink {
  connectionId: string
  provider: string
  url: string
  expiresAt: string
}

export interface BankSyncResult {
  connectionId: string
  status: BankConnection['status']
  accountCount: number
  createdAccounts: number
  createdTransactions: number
  updatedTransactions: number
  removedPendingTransactions: number
  ignoredRecords: number
  syncedAt: string
}

export function getBankConnections(): Promise<BankConnection[]> {
  return api.get<BankConnection[]>('/api/bank-connections')
}

export function createBankAuthLink(mobile: string): Promise<BankAuthLink> {
  return api.post<BankAuthLink>('/api/bank-connections/link', { mobile })
}

export function syncBankConnection(connectionId: string): Promise<BankSyncResult> {
  return api.post<BankSyncResult>(`/api/bank-connections/${connectionId}/sync`)
}

export function disconnectBank(connectionId: string): Promise<void> {
  return api.delete<void>(`/api/bank-connections/${connectionId}`)
}
