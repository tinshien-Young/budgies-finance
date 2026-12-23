<template>
  <main class="transactions-page">
    <!-- Consolidated Page Header -->
    <header class="page-header">
      <div class="header-titles">
        <h1>Transactions</h1>
        <p class="subtitle">Search, categorize, and manage your income and expenses in one place.</p>
      </div>

      <div class="header-actions">
        <button type="button" class="btn-secondary" @click="showCategoryDrawer = true">
          Manage Categories ({{ availableCategories.length }})
        </button>
        <button type="button" class="btn-primary" @click="openCreateModal">
          + New Transaction
        </button>
      </div>
    </header>

    <!-- Error Banner -->
    <div v-if="errorMessage" class="alert-banner error" role="alert">
      <span>{{ errorMessage }}</span>
      <button class="btn-close" aria-label="Dismiss error" @click="errorMessage = ''">&times;</button>
    </div>

    <!-- Compact Summary Strip -->
    <section class="summary-strip card-surface" aria-label="Transaction summary">
      <div class="summary-cell">
        <span class="summary-label">Outflow</span>
        <span class="summary-val text-danger">-${{ totalExpense.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }}</span>
        <span class="summary-meta">{{ expenseCount }} expenses</span>
      </div>

      <div class="summary-cell">
        <span class="summary-label">Inflow</span>
        <span class="summary-val text-success">+${{ totalIncome.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }}</span>
        <span class="summary-meta">{{ incomeCount }} deposits</span>
      </div>

      <div class="summary-cell">
        <span class="summary-label">Net Cash Flow</span>
        <span :class="['summary-val', totalIncome - totalExpense >= 0 ? 'text-success' : 'text-danger']">
          {{ totalIncome - totalExpense >= 0 ? '+' : '-' }}${{ Math.abs(totalIncome - totalExpense).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }}
        </span>
        <span class="summary-meta">{{ transactions.length }} total entries</span>
      </div>

      <div class="summary-cell">
        <span class="summary-label">Uncategorized</span>
        <div class="summary-action-row">
          <span class="summary-val">{{ uncategorizedCount }}</span>
          <button
            v-if="uncategorizedCount > 0"
            type="button"
            class="filter-chip"
            @click="categoryFilter = categoryFilter === 'uncategorized' ? 'all' : 'uncategorized'"
          >
            {{ categoryFilter === 'uncategorized' ? 'Show all' : 'Filter to review' }}
          </button>
        </div>
        <span class="summary-meta">{{ uncategorizedCount === 0 ? 'All categorized' : 'Needs category' }}</span>
      </div>
    </section>

    <!-- Unified Ledger Card (Toolbar + Table) -->
    <section class="ledger-card card-surface">
      <!-- Integrated Filter Bar -->
      <div class="toolbar-row">
        <div class="search-box">
          <svg class="search-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="11" cy="11" r="8"></circle>
            <line x1="21" y1="21" x2="16.65" y2="16.65"></line>
          </svg>
          <input
            v-model="searchQuery"
            type="text"
            placeholder="Search description or account..."
            class="search-input"
          />
          <button v-if="searchQuery" class="btn-icon btn-icon-sm clear-search-btn" @click="searchQuery = ''">&times;</button>
        </div>

        <div class="filter-controls">
          <div class="segmented" role="group" aria-label="Filter by type">
            <button
              :class="['seg-btn', { active: typeFilter === 'all' }]"
              @click="typeFilter = 'all'"
            >
              All
            </button>
            <button
              :class="['seg-btn', { active: typeFilter === 'expense' }]"
              @click="typeFilter = 'expense'"
            >
              Expenses
            </button>
            <button
              :class="['seg-btn', { active: typeFilter === 'income' }]"
              @click="typeFilter = 'income'"
            >
              Income
            </button>
          </div>

          <select v-model="categoryFilter" class="input-select filter-select" aria-label="Filter by category">
            <option value="all">All Categories</option>
            <option value="uncategorized">Uncategorized Only</option>
            <option value="categorized">Categorized Only</option>
            <optgroup v-if="expenseCategories.length" label="Expense Categories">
              <option
                v-for="category in expenseCategories"
                :key="category.id"
                :value="`category:${category.id}`"
              >
                {{ category.name }}
              </option>
            </optgroup>
            <optgroup v-if="incomeCategories.length" label="Income Categories">
              <option
                v-for="category in incomeCategories"
                :key="category.id"
                :value="`category:${category.id}`"
              >
                {{ category.name }}
              </option>
            </optgroup>
          </select>
        </div>
      </div>

      <!-- Loading State -->
      <div v-if="loading" class="state-message">
        <div class="spinner"></div>
        <p>Loading transactions...</p>
      </div>

      <!-- Clean Minimalist Table -->
      <div v-else class="table-responsive">
        <table class="tx-table">
          <thead>
            <tr>
              <th>Date</th>
              <th>Description</th>
              <th>Account</th>
              <th>Category</th>
              <th class="amount-header">Amount</th>
              <th class="actions-header"></th>
            </tr>
          </thead>
          <tbody>
            <!-- Empty Database -->
            <tr v-if="transactions.length === 0">
              <td colspan="6" class="empty-state-cell">
                <div class="empty-state-wrap">
                  <h4>No transactions yet</h4>
                  <p>Add a manual transaction to start tracking your spending.</p>
                  <button class="btn-primary" @click="openCreateModal">+ New Transaction</button>
                </div>
              </td>
            </tr>

            <!-- No Filter Matches -->
            <tr v-else-if="filteredTransactions.length === 0">
              <td colspan="6" class="empty-state-cell">
                <div class="empty-state-wrap">
                  <h4>No matching transactions</h4>
                  <p>Try clearing your search or category filter.</p>
                  <button class="btn-secondary" @click="resetFilters">Reset Filters</button>
                </div>
              </td>
            </tr>

            <!-- Transaction Rows -->
            <tr
              v-else
              v-for="tx in filteredTransactions"
              :key="tx.id"
            >
              <td class="date-cell">{{ formatDate(tx.date || tx.transactionDate) }}</td>

              <td class="desc-cell">
                <span class="tx-title">{{ tx.description }}</span>
              </td>

              <td class="account-cell">
                <span class="account-pill">{{ tx.accountName || 'Everyday' }}</span>
              </td>

              <td class="category-cell">
                <div class="category-select-wrapper">
                  <select
                    class="category-select"
                    :class="{ unassigned: !tx.categoryId }"
                    :value="tx.categoryId || ''"
                    :disabled="updatingId === tx.id"
                    @change="handleCategoryChange(tx.id, ($event.target as HTMLSelectElement).value)"
                  >
                    <option value="">Uncategorized</option>
                    <option
                      v-for="cat in isExpense(tx) ? expenseCategories : incomeCategories"
                      :key="cat.id"
                      :value="cat.id"
                    >
                      {{ cat.name }}
                    </option>
                  </select>
                  <span v-if="updatingId === tx.id" class="save-spinner" title="Saving..."></span>
                </div>
              </td>

              <td class="amount-cell">
                <span :class="['amount-figure', isExpense(tx) ? 'expense' : 'income']">
                  {{ isExpense(tx) ? '-' : '+' }}${{ Math.abs(Number(tx.amount) || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }}
                </span>
              </td>

              <td class="actions-cell">
                <button
                  v-if="tx.source === 'manual'"
                  type="button"
                  class="btn-icon btn-icon-sm btn-icon-danger"
                  title="Delete transaction"
                  @click="handleDelete(tx.id, tx.description)"
                >
                  &times;
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- Consolidated Category Manager Modal (Manage Categories without leaving Transactions) -->
    <Teleport to="body">
      <Transition name="modal-fade">
        <div v-if="showCategoryDrawer" class="modal-backdrop" @click.self="showCategoryDrawer = false">
          <div class="modal-card modal-wide card-surface">
            <div class="modal-header">
              <div>
                <h3>Manage Categories</h3>
                <p class="modal-sub">Add or rename custom categories right from your ledger.</p>
              </div>
              <button class="btn-close" @click="showCategoryDrawer = false">&times;</button>
            </div>

            <form class="inline-cat-form" @submit.prevent="handleQuickCreateCategory">
              <input
                v-model="newCategoryName"
                type="text"
                placeholder="New category name (e.g. Subscriptions)"
                class="input-text"
                required
              />
              <select v-model="newCategoryType" class="input-select" required>
                <option value="expense">Expense</option>
                <option value="income">Income</option>
              </select>
              <button type="submit" class="btn-primary" :disabled="isCreatingCategory">
                {{ isCreatingCategory ? 'Adding...' : 'Add' }}
              </button>
            </form>

            <div class="cat-list-scroll">
              <div
                v-for="cat in availableCategories"
                :key="cat.id"
                class="cat-item-row"
              >
                <div class="cat-item-left">
                  <span class="cat-item-name">{{ cat.name }}</span>
                  <span :class="['mini-badge', cat.type]">{{ cat.type }}</span>
                  <span v-if="cat.isDefault" class="mini-badge muted">Default</span>
                </div>
                <button
                  v-if="!cat.isDefault"
                  type="button"
                  class="btn-link btn-link-danger"
                  @click="handleQuickDeleteCategory(cat.id, cat.name)"
                >
                  Delete
                </button>
              </div>
            </div>
          </div>
        </div>
      </Transition>
    </Teleport>

    <!-- Create Transaction Modal -->
    <Teleport to="body">
      <Transition name="modal-fade">
        <div v-if="showCreateModal" class="modal-backdrop" @click.self="showCreateModal = false">
          <div class="modal-card card-surface">
            <div class="modal-header">
              <h3>New Transaction</h3>
              <button class="btn-close" @click="showCreateModal = false">&times;</button>
            </div>

            <form class="create-form" @submit.prevent="handleCreateTransaction">
              <div class="form-group">
                <label for="new-desc">Description</label>
                <input
                  id="new-desc"
                  v-model="newTx.description"
                  type="text"
                  placeholder="e.g. Woolworths Supermarket"
                  class="input-text"
                  required
                />
              </div>

              <div class="form-row">
                <div class="form-group">
                  <label for="new-amount">Amount ($)</label>
                  <input
                    id="new-amount"
                    v-model.number="newTx.amount"
                    type="number"
                    step="0.01"
                    min="0.01"
                    placeholder="0.00"
                    class="input-text"
                    required
                  />
                </div>

                <div class="form-group">
                  <label for="new-type">Type</label>
                  <select id="new-type" v-model="newTx.type" class="input-select" required>
                    <option value="expense">Expense</option>
                    <option value="income">Income</option>
                  </select>
                </div>
              </div>

              <div class="form-row">
                <div class="form-group">
                  <label for="new-date">Date</label>
                  <input
                    id="new-date"
                    v-model="newTx.date"
                    type="date"
                    class="input-text"
                    required
                  />
                </div>

                <div class="form-group">
                  <label for="new-account">Account</label>
                  <select
                    id="new-account"
                    v-model="newTx.accountId"
                    class="input-select"
                    required
                  >
                    <option
                      v-for="acc in availableAccounts"
                      :key="acc.id"
                      :value="acc.id"
                    >
                      {{ acc.name }}
                    </option>
                    <option value="custom">+ New Account...</option>
                  </select>
                </div>
              </div>

              <div v-if="newTx.accountId === 'custom'" class="form-group">
                <label for="custom-acc-name">New Account Name</label>
                <input
                  id="custom-acc-name"
                  v-model="newTx.customAccountName"
                  type="text"
                  placeholder="e.g. Everyday Savings"
                  class="input-text"
                  required
                />
              </div>

              <div class="form-group">
                <label for="new-category">Category (Optional)</label>
                <select id="new-category" v-model="newTx.categoryId" class="input-select">
                  <option value="">Uncategorized</option>
                  <option
                    v-for="cat in newTx.type === 'income' ? incomeCategories : expenseCategories"
                    :key="cat.id"
                    :value="cat.id"
                  >
                    {{ cat.name }}
                  </option>
                </select>
              </div>

              <div class="modal-footer">
                <button type="button" class="btn-secondary" @click="showCreateModal = false">Cancel</button>
                <button type="submit" class="btn-primary" :disabled="isSubmitting">
                  {{ isSubmitting ? 'Saving...' : 'Save Transaction' }}
                </button>
              </div>
            </form>
          </div>
        </div>
      </Transition>
    </Teleport>
  </main>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useAlertsStore } from '../stores/alerts'
import {
  getCategories,
  createCategory,
  deleteCategory,
  type Category,
} from '../services/categoryService'
import { getAccounts, type Account } from '../services/accountService'
import {
  getTransactions,
  createTransaction,
  updateTransaction,
  deleteTransaction,
  type Transaction,
} from '../services/transactionService'

const defaultFallbackAccounts: Account[] = [
  { id: 'acc-everyday', name: 'Everyday Checking', balance: 0, currency: 'AUD', type: 'bank' },
  { id: 'acc-savings', name: 'Savings Account', balance: 0, currency: 'AUD', type: 'bank' },
  { id: 'acc-cash', name: 'Cash Wallet', balance: 0, currency: 'AUD', type: 'manual' },
]

const transactions = ref<Transaction[]>([])
const availableCategories = ref<Category[]>([])
const availableAccounts = ref<Account[]>([])
const loading = ref(true)
const updatingId = ref<string | null>(null)
const isSubmitting = ref(false)
const errorMessage = ref('')
const showCreateModal = ref(false)
const showCategoryDrawer = ref(false)

const newCategoryName = ref('')
const newCategoryType = ref<'expense' | 'income'>('expense')
const isCreatingCategory = ref(false)

const searchQuery = ref('')
const typeFilter = ref<'all' | 'income' | 'expense'>('all')
const categoryFilter = ref('all')

const newTx = ref({
  description: '',
  amount: 0,
  type: 'expense' as 'income' | 'expense',
  date: new Date().toISOString().slice(0, 10),
  categoryId: '',
  accountId: 'acc-everyday',
  customAccountName: '',
})

function isExpense(tx: Transaction): boolean {
  if (tx.type) return tx.type.toLowerCase() === 'expense'
  return Number(tx.amount) < 0
}

function openCreateModal() {
  const firstAccount = availableAccounts.value[0]
  if (firstAccount && !newTx.value.accountId) {
    newTx.value.accountId = firstAccount.id
  }
  showCreateModal.value = true
}

async function loadData() {
  loading.value = true
  errorMessage.value = ''

  try {
    const [cats, txList, accList] = await Promise.all([
      getCategories().catch(() => []),
      getTransactions(),
      getAccounts().catch(() => []),
    ])

    availableCategories.value = cats
    transactions.value = txList
    availableAccounts.value = accList && accList.length > 0 ? accList : defaultFallbackAccounts

    const firstAvailableAccount = availableAccounts.value[0]
    if (firstAvailableAccount) {
      newTx.value.accountId = firstAvailableAccount.id
    }
  } catch (err: any) {
    errorMessage.value =
      err.status === 401
        ? 'Session expired or not authenticated. Please log in.'
        : err.message || 'Unable to retrieve transactions.'
  } finally {
    loading.value = false
  }
}

const totalExpense = computed(() => {
  return transactions.value
    .filter(t => isExpense(t))
    .reduce((acc, t) => acc + Math.abs(Number(t.amount) || 0), 0)
})

const totalIncome = computed(() => {
  return transactions.value
    .filter(t => !isExpense(t))
    .reduce((acc, t) => acc + Math.abs(Number(t.amount) || 0), 0)
})

const expenseCount = computed(() => transactions.value.filter(t => isExpense(t)).length)
const incomeCount = computed(() => transactions.value.filter(t => !isExpense(t)).length)
const uncategorizedCount = computed(() => transactions.value.filter(t => !t.categoryId).length)
const expenseCategories = computed(() => sortedCategories('expense'))
const incomeCategories = computed(() => sortedCategories('income'))

function sortedCategories(type: Category['type']) {
  return [...availableCategories.value.filter(category => category.type === type)].sort(
    (first, second) => {
      if (first.isDefault !== second.isDefault) {
        return first.isDefault ? -1 : 1
      }
      return first.name.localeCompare(second.name, undefined, { sensitivity: 'base' })
    }
  )
}

const filteredTransactions = computed(() => {
  const query = searchQuery.value.trim().toLowerCase()

  return transactions.value.filter(tx => {
    const txType = isExpense(tx) ? 'expense' : 'income'
    const matchesSearch =
      !query ||
      (tx.description && tx.description.toLowerCase().includes(query)) ||
      (tx.accountName && tx.accountName.toLowerCase().includes(query))
    const matchesType = typeFilter.value === 'all' || txType === typeFilter.value
    const selectedCategoryId = categoryFilter.value.startsWith('category:')
      ? categoryFilter.value.slice('category:'.length)
      : null
    const matchesCategory =
      categoryFilter.value === 'all' ||
      (categoryFilter.value === 'uncategorized' && !tx.categoryId) ||
      (categoryFilter.value === 'categorized' && !!tx.categoryId) ||
      (selectedCategoryId !== null && tx.categoryId === selectedCategoryId)

    return matchesSearch && matchesType && matchesCategory
  })
})

function formatDate(dateStr?: string | null) {
  if (!dateStr) return '—'
  const date = new Date(dateStr)
  if (isNaN(date.getTime())) return dateStr
  return date.toLocaleDateString('en-AU', { month: 'short', day: 'numeric', year: 'numeric' })
}

function resetFilters() {
  searchQuery.value = ''
  typeFilter.value = 'all'
  categoryFilter.value = 'all'
}

async function handleCategoryChange(txId: string, newCategoryId: string) {
  updatingId.value = txId
  const categoryIdToSave = newCategoryId === '' ? null : newCategoryId

  try {
    const updated = await updateTransaction(txId, {
      categoryId: categoryIdToSave,
    })

    void useAlertsStore().fetchAlerts({ silent: true })

    const index = transactions.value.findIndex(t => t.id === txId)
    if (index !== -1) {
      transactions.value[index] = updated
    }
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to update category.'
  } finally {
    updatingId.value = null
  }
}

async function handleDelete(id: string, description: string) {
  if (!confirm(`Delete transaction "${description}"?`)) return

  try {
    await deleteTransaction(id)
    transactions.value = transactions.value.filter(t => t.id !== id)
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to delete transaction.'
  }
}

async function handleCreateTransaction() {
  if (!newTx.value.description.trim() || newTx.value.amount <= 0) return

  let accountName = 'Everyday Checking'
  let currency = 'AUD'

  if (newTx.value.accountId === 'custom') {
    accountName = newTx.value.customAccountName.trim() || 'Everyday Checking'
  } else {
    const targetAccount = availableAccounts.value.find(acc => acc.id === newTx.value.accountId)
    if (targetAccount) {
      accountName = targetAccount.name
      currency = targetAccount.currency || 'AUD'
    }
  }

  isSubmitting.value = true
  errorMessage.value = ''

  try {
    const created = await createTransaction({
      description: newTx.value.description.trim(),
      amount: Number(newTx.value.amount),
      type: newTx.value.type,
      transactionDate: newTx.value.date,
      accountName,
      currency,
      categoryId: newTx.value.categoryId ? newTx.value.categoryId : null,
    })

    transactions.value.unshift(created)
    void useAlertsStore().fetchAlerts({ silent: true })

    newTx.value.description = ''
    newTx.value.amount = 0
    newTx.value.categoryId = ''
    newTx.value.customAccountName = ''
    showCreateModal.value = false
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to create transaction.'
  } finally {
    isSubmitting.value = false
  }
}

async function handleQuickCreateCategory() {
  const trimmed = newCategoryName.value.trim()
  if (!trimmed) return

  isCreatingCategory.value = true
  try {
    const created = await createCategory({
      name: trimmed,
      type: newCategoryType.value,
    })
    availableCategories.value.push(created)
    newCategoryName.value = ''
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to create category.'
  } finally {
    isCreatingCategory.value = false
  }
}

async function handleQuickDeleteCategory(id: string, name: string) {
  if (!confirm(`Delete custom category "${name}"?`)) return
  try {
    await deleteCategory(id)
    availableCategories.value = availableCategories.value.filter(c => c.id !== id)
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to delete category.'
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
.transactions-page {
  padding: var(--space-lg) clamp(var(--space-md), 3vw, var(--space-xl));
  max-width: var(--content-max-width);
  margin: 0 auto;
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: var(--space-lg);
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: var(--space-md);
  flex-wrap: wrap;
}

.page-header h1 {
  font-size: var(--text-2xl);
  font-weight: var(--weight-bold);
  color: var(--text-main);
  letter-spacing: -0.02em;
}

.subtitle {
  color: var(--text-muted);
  font-size: var(--text-md);
  margin-top: 2px;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
}

/* Summary Strip */
.summary-strip {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  padding: 0;
  overflow: hidden;
}

.summary-cell {
  padding: var(--space-md) var(--space-lg);
  display: flex;
  flex-direction: column;
  gap: 2px;
  border-right: 1px solid var(--border-color);
}

.summary-cell:last-child {
  border-right: none;
}

.summary-label {
  font-size: var(--text-sm);
  font-weight: var(--weight-semibold);
  color: var(--text-muted);
}

.summary-val {
  font-size: var(--text-xl);
  font-weight: var(--weight-bold);
  color: var(--text-main);
  font-variant-numeric: tabular-nums;
}

.summary-meta {
  font-size: var(--text-sm);
  color: var(--text-muted);
}

.summary-action-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.filter-chip {
  font-size: var(--text-sm);
  font-weight: var(--weight-semibold);
  background: var(--warning-surface);
  color: var(--warning);
  border: 1px solid var(--warning-border);
  padding: 2px 8px;
  border-radius: var(--radius-full);
  cursor: pointer;
}

.text-danger { color: var(--danger-strong) !important; }
.text-success { color: var(--success-strong) !important; }

/* Unified Ledger Card */
.ledger-card {
  padding: 0;
  overflow: hidden;
}

.toolbar-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-md);
  padding: var(--space-md);
  border-bottom: 1px solid var(--border-color);
  flex-wrap: wrap;
}

.search-box {
  position: relative;
  flex: 1;
  min-width: 220px;
}

.search-icon {
  position: absolute;
  left: 11px;
  top: 50%;
  transform: translateY(-50%);
  width: 15px;
  height: 15px;
  color: var(--text-muted);
  pointer-events: none;
}

.search-input {
  width: 100%;
  padding: 7px 30px 7px 34px;
  background: var(--bg-color);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-md);
  font: inherit;
  font-size: var(--text-base);
  color: var(--text-main);
}

.search-input:focus {
  background: var(--surface-color);
  border-color: var(--brand-navy);
  outline: none;
}

.clear-search-btn {
  position: absolute;
  right: 6px;
  top: 50%;
  transform: translateY(-50%);
  font-size: var(--text-lg);
}

.filter-controls {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  flex-wrap: wrap;
}


.filter-select {
  min-width: 165px;
  padding: 6px 10px;
  font-size: var(--text-base);
}

/* Table */
.table-responsive {
  overflow-x: auto;
}

.tx-table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
}

.tx-table th {
  background: var(--bg-color);
  color: var(--text-muted);
  font-weight: var(--weight-semibold);
  font-size: var(--text-sm);
  padding: 10px var(--space-md);
  border-bottom: 1px solid var(--border-color);
  white-space: nowrap;
}

.tx-table td {
  padding: 12px var(--space-md);
  border-bottom: 1px solid var(--border-color);
  vertical-align: middle;
  font-size: var(--text-md);
}

.tx-table tbody tr:last-child td {
  border-bottom: none;
}

.tx-table tbody tr:hover {
  background-color: var(--bg-color);
}

.date-cell {
  white-space: nowrap;
  color: var(--text-muted);
  font-size: var(--text-base);
}

.tx-title {
  font-weight: var(--weight-semibold);
  color: var(--text-main);
}

.account-pill {
  display: inline-block;
  padding: 2px 8px;
  border-radius: var(--radius-sm);
  background: var(--hover-subtle);
  color: var(--text-muted);
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
}

.category-select-wrapper {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  max-width: 200px;
  width: 100%;
}

.category-select {
  width: 100%;
  padding: 5px 8px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--border-color);
  background: var(--surface-color);
  color: var(--text-main);
  font: inherit;
  font-size: var(--text-base);
  cursor: pointer;
}

.category-select.unassigned {
  border-color: var(--warning-border);
  background: var(--warning-surface);
  color: var(--warning);
}

.amount-header,
.amount-cell {
  text-align: right;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.amount-figure {
  font-weight: var(--weight-semibold);
}

.amount-figure.expense { color: var(--text-main); }
.amount-figure.income { color: var(--success-strong); }

.actions-header,
.actions-cell {
  text-align: right;
  width: 40px;
}


/* Category Drawer Modal */
.modal-wide {
  max-width: 520px;
}

.modal-sub {
  font-size: var(--text-base);
  color: var(--text-muted);
  margin-top: 2px;
}

.inline-cat-form {
  display: grid;
  grid-template-columns: 1fr 120px auto;
  gap: 8px;
  margin-bottom: var(--space-md);
}

.cat-list-scroll {
  max-height: 280px;
  overflow-y: auto;
  border-top: 1px solid var(--border-color);
}

.cat-item-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 4px;
  border-bottom: 1px solid var(--border-color);
  font-size: var(--text-base);
}

.cat-item-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.cat-item-name {
  font-weight: var(--weight-semibold);
}

.mini-badge {
  font-size: var(--text-xs);
  font-weight: var(--weight-semibold);
  padding: 1px 6px;
  border-radius: var(--radius-sm);
}

.mini-badge.expense {
  background: var(--danger-surface);
  color: var(--danger-strong);
}

.mini-badge.income {
  background: var(--success-surface);
  color: var(--success-strong);
}

.mini-badge.muted {
  background: var(--hover-subtle);
  color: var(--text-muted);
}


/* Empty & Loading */
.empty-state-cell {
  padding: 48px 20px;
  text-align: center;
}

.empty-state-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  max-width: 320px;
  margin: 0 auto;
}

.empty-state-wrap h4 {
  font-size: var(--text-lg);
  font-weight: var(--weight-bold);
}

.empty-state-wrap p {
  font-size: var(--text-base);
  color: var(--text-muted);
  margin-bottom: 8px;
}

.state-message {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 48px 0;
  gap: 8px;
  color: var(--text-muted);
}

.spinner,
.save-spinner {
  width: 18px;
  height: 18px;
  border: 2px solid var(--border-color);
  border-top-color: var(--brand-navy);
  border-radius: var(--radius-full);
  animation: spin 0.6s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

.alert-banner {
  padding: 10px 14px;
  border-radius: var(--radius-md);
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: var(--text-base);
  border: 1px solid;
}

.alert-banner.error {
  background: var(--danger-surface);
  border-color: var(--danger-border);
  color: var(--danger-strong);
}

/* Modal */
.modal-backdrop {
  position: fixed;
  inset: 0;
  background: var(--scrim);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  padding: var(--space-md);
}

.modal-card {
  width: 100%;
  max-width: 440px;
  padding: var(--space-lg);
}

.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: var(--space-md);
}

.modal-header h3 {
  font-size: var(--text-lg);
  font-weight: var(--weight-bold);
}

.create-form {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--space-sm);
}

.modal-footer {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-sm);
  margin-top: var(--space-sm);
}

@media (max-width: 860px) {
  .summary-strip {
    grid-template-columns: repeat(2, 1fr);
  }

  .summary-cell:nth-child(2) {
    border-right: none;
  }

  .summary-cell:nth-child(1),
  .summary-cell:nth-child(2) {
    border-bottom: 1px solid var(--border-color);
  }
}

@media (max-width: 600px) {
  .summary-strip {
    grid-template-columns: 1fr;
  }

  .summary-cell {
    border-right: none;
    border-bottom: 1px solid var(--border-color);
  }

  .inline-cat-form,
  .form-row {
    grid-template-columns: 1fr;
  }
}
</style>
