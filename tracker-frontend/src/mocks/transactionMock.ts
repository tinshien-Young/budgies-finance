import { fetchAllCategories } from './categoryMock'

export interface Transaction {
  id: string
  description: string
  amount: number
  type: 'income' | 'expense'
  date: string
  categoryId: string | null // null = Uncategorized
}

const STORAGE_KEY = 'mock_transactions_store'

const seedTransactions: Transaction[] = [
  {
    id: 'tx-1',
    description: 'Woolworths Supermarket',
    amount: 142.50,
    type: 'expense',
    date: '2026-09-01',
    categoryId: 'cat-def-3', // Groceries & Supermarket
  },
  {
    id: 'tx-2',
    description: 'Opal Card Top Up',
    amount: 30.00,
    type: 'expense',
    date: '2026-09-03',
    categoryId: null, // Uncategorized
  },
  {
    id: 'tx-3',
    description: 'Tech Consulting Client A',
    amount: 1200.00,
    type: 'income',
    date: '2026-09-05',
    categoryId: 'cat-cust-1', // Freelance Design
  },
]

function getStoredTransactions(): Transaction[] {
  const raw = localStorage.getItem(STORAGE_KEY)
  if (!raw) {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(seedTransactions))
    return seedTransactions
  }
  try {
    return JSON.parse(raw)
  } catch {
    return seedTransactions
  }
}

function persistTransactions(txs: Transaction[]): void {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(txs))
}

const delay = (ms = 200) => new Promise((resolve) => setTimeout(resolve, ms))

export async function fetchTransactions(): Promise<Transaction[]> {
  await delay()
  return getStoredTransactions()
}

export async function assignTransactionCategory(
  transactionId: string,
  categoryId: string | null
): Promise<Transaction> {
  await delay()
  const transactions = getStoredTransactions()
  const tx = transactions.find((t) => t.id === transactionId)

  if (!tx) {
    throw new Error('Transaction not found.')
  }

  // Acceptance Criteria: Validate that category is visible to the user
  if (categoryId !== null) {
    const visibleCategories = await fetchAllCategories()
    const exists = visibleCategories.some((c) => c.id === categoryId)
    if (!exists) {
      throw new Error('Invalid category selection: category does not exist or is unauthorized.')
    }
  }

  tx.categoryId = categoryId
  persistTransactions(transactions)
  return { ...tx }
}