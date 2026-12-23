<template>
  <main class="dashboard-page">
    <!-- Minimalist Header with Timeframe Selector & Quick Action -->
    <header class="dashboard-header">
      <div class="header-titles">
        <h1>Financial Overview</h1>
        <p class="subtitle">Balances, cash flow, and category spending for your selected period.</p>
      </div>

      <div class="header-controls">
        <div class="segmented" role="group" aria-label="Timeframe selector">
          <button
            v-for="tf in timeframes"
            :key="tf.value"
            :class="['seg-btn', { active: activeTimeframe === tf.value }]"
            @click="activeTimeframe = tf.value"
          >
            {{ tf.label }}
          </button>
        </div>

        <button class="btn-brand" @click="openQuickTxModal">
          + Add Transaction
        </button>
      </div>
    </header>

    <!-- Error Banner -->
    <div v-if="errorMessage" class="alert-banner error" role="alert">
      <span>{{ errorMessage }}</span>
      <button class="btn-close" aria-label="Dismiss error" @click="errorMessage = ''">&times;</button>
    </div>

    <!-- Loading State -->
    <div v-if="isLoading" class="state-message">
      <div class="spinner"></div>
      <p>Loading overview...</p>
    </div>

    <template v-else>
      <!-- Consolidated Minimalist KPI Bar -->
      <section class="kpi-strip card-surface" aria-label="Key financial metrics">
        <div class="kpi-item">
          <span class="kpi-label">Total Balance</span>
          <span class="kpi-num">${{ formatCurrency(netWorth) }}</span>
          <span class="kpi-meta">{{ accounts.length }} {{ accounts.length === 1 ? 'account' : 'accounts' }}</span>
        </div>

        <div class="kpi-item">
          <span class="kpi-label">Income ({{ activeTimeframe }})</span>
          <span class="kpi-num text-success">+${{ formatCurrency(periodInflow) }}</span>
          <span class="kpi-meta">{{ incomeCount }} {{ incomeCount === 1 ? 'deposit' : 'deposits' }}</span>
        </div>

        <div class="kpi-item">
          <span class="kpi-label">Expenses ({{ activeTimeframe }})</span>
          <span class="kpi-num text-danger">-${{ formatCurrency(periodOutflow) }}</span>
          <span class="kpi-meta">{{ expenseCount }} {{ expenseCount === 1 ? 'expense' : 'expenses' }}</span>
        </div>

        <div class="kpi-item">
          <div class="kpi-label-row">
            <span class="kpi-label">Savings Rate</span>
            <span :class="['health-pill', healthGrade.status]">{{ healthGrade.label }}</span>
          </div>
          <span class="kpi-num">{{ savingsRate }}%</span>
          <div class="meter-track" aria-hidden="true">
            <div
              class="meter-bar"
              :style="{ width: `${Math.min(Math.max(savingsRate, 0), 100)}%` }"
              :class="{ 'meter-negative': periodOutflow > periodInflow && periodInflow > 0 }"
            ></div>
          </div>
        </div>
      </section>

      <!-- Minimalist Charts Grid -->
      <section class="charts-grid">
        <!-- Category Breakdown -->
        <article class="chart-card card-surface">
          <header class="chart-header">
            <div>
              <h2>Spending by Category</h2>
              <p class="chart-sub">Share of expenses for {{ activeTimeframe }}</p>
            </div>
            <RouterLink to="/transactions" class="panel-link">View all &rarr;</RouterLink>
          </header>
          <div class="chart-viewport">
            <ExpensePieChart
              :transactions="filteredTransactions"
              :categories="categories"
            />
          </div>
        </article>

        <!-- Cash Flow -->
        <article class="chart-card card-surface">
          <header class="chart-header">
            <div>
              <h2>Cash Flow</h2>
              <p class="chart-sub">Income vs. expenses ({{ activeTimeframe }})</p>
            </div>
            <div class="legend-inline">
              <span class="legend-item"><i class="dot income"></i>Income</span>
              <span class="legend-item"><i class="dot expense"></i>Expenses</span>
              <span class="legend-item"><i class="dot saved"></i>Net</span>
            </div>
          </header>
          <div class="chart-viewport">
            <CashFlowChart :transactions="filteredTransactions" />
          </div>
        </article>

        <!-- Full-Width Balance & Budget Trajectory -->
        <article class="chart-card card-surface chart-card-wide">
          <header class="chart-header">
            <div>
              <h2>Balance &amp; Budget Trend</h2>
              <p class="chart-sub">Monthly progression compared against your active budget</p>
            </div>
            <RouterLink to="/budget" class="stat-pill">
              Budget Target: <strong>${{ formatCurrency(activeBudgetTarget) }}</strong>
            </RouterLink>
          </header>
          <div class="chart-viewport wide-viewport">
            <NetWorthChart
              :accounts="accounts"
              :transactions="transactions"
              :budget="activeBudget"
            />
          </div>
        </article>
      </section>

      <!-- Consolidated Recent Activity Preview -->
      <section class="recent-panel card-surface">
        <header class="chart-header">
          <div>
            <h2>Recent Transactions</h2>
            <p class="chart-sub">Latest activity across your accounts</p>
          </div>
          <RouterLink to="/transactions" class="panel-link">Manage transactions &rarr;</RouterLink>
        </header>

        <div v-if="recentTransactions.length === 0" class="empty-inline">
          No transactions recorded yet. Click <strong>+ Add Transaction</strong> to log your first entry.
        </div>

        <ul v-else class="recent-list">
          <li v-for="tx in recentTransactions" :key="tx.id" class="recent-row">
            <div class="recent-main">
              <span class="recent-desc">{{ tx.description }}</span>
              <span class="recent-meta">
                {{ formatShortDate(tx.date || tx.transactionDate) }}
                <template v-if="tx.accountName"> &bull; {{ tx.accountName }}</template>
                <template v-if="tx.categoryName"> &bull; {{ tx.categoryName }}</template>
              </span>
            </div>
            <span :class="['recent-amount', isExpense(tx) ? 'text-danger' : 'text-success']">
              {{ isExpense(tx) ? '-' : '+' }}${{ formatCurrency(Math.abs(Number(tx.amount) || 0)) }}
            </span>
          </li>
        </ul>
      </section>
    </template>

    <!-- Quick Add Transaction Modal -->
    <Teleport to="body">
      <Transition name="modal-fade">
        <div v-if="showExpenseModal" class="modal-backdrop" @click.self="showExpenseModal = false">
          <div class="modal-surface card-surface">
            <div class="modal-header">
              <h3>Add Transaction</h3>
              <button class="btn-close" aria-label="Close modal" @click="showExpenseModal = false">&times;</button>
            </div>

            <form class="quick-form" @submit.prevent="handleQuickSubmit">
              <div class="form-group">
                <label for="q-desc">Description</label>
                <input
                  id="q-desc"
                  v-model="quickTx.description"
                  type="text"
                  placeholder="e.g. Groceries, Salary"
                  class="input-text"
                  required
                />
              </div>

              <div class="form-row">
                <div class="form-group">
                  <label for="q-amount">Amount ($)</label>
                  <input
                    id="q-amount"
                    v-model.number="quickTx.amount"
                    type="number"
                    step="0.01"
                    min="0.01"
                    placeholder="0.00"
                    class="input-text"
                    required
                  />
                </div>

                <div class="form-group">
                  <label for="q-type">Type</label>
                  <select id="q-type" v-model="quickTx.type" class="input-select" required>
                    <option value="expense">Expense</option>
                    <option value="income">Income</option>
                  </select>
                </div>
              </div>

              <div class="form-row">
                <div class="form-group">
                  <label for="q-acc">Account</label>
                  <select id="q-acc" v-model="quickTx.accountId" class="input-select" required>
                    <option v-for="acc in accounts" :key="acc.id" :value="acc.id">
                      {{ acc.name }} ({{ acc.currency }})
                    </option>
                    <option v-if="accounts.length === 0" value="default">Everyday (AUD)</option>
                  </select>
                </div>

                <div class="form-group">
                  <label for="q-cat">Category</label>
                  <select id="q-cat" v-model="quickTx.categoryId" class="input-select">
                    <option value="">Uncategorized</option>
                    <option
                      v-for="cat in categories.filter(c => c.type?.toLowerCase() === quickTx.type)"
                      :key="cat.id"
                      :value="cat.id"
                    >
                      {{ cat.name }}
                    </option>
                  </select>
                </div>
              </div>

              <div class="modal-footer">
                <button type="button" class="btn-secondary" @click="showExpenseModal = false">Cancel</button>
                <button type="submit" class="btn-primary" :disabled="isSubmittingQuick">
                  {{ isSubmittingQuick ? 'Saving...' : 'Save Transaction' }}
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
import { RouterLink } from 'vue-router'
import NetWorthChart from '../components/NetWorthChart.vue'
import CashFlowChart from '../components/CashFlowChart.vue'
import ExpensePieChart from '../components/ExpensePieChart.vue'

import { getAccounts, type Account } from '../services/accountService'
import { getTransactions, createTransaction, type Transaction } from '../services/transactionService'
import { getCategories, type Category } from '../services/categoryService'
import { getBudgets, type Budget } from '../services/budgetService'

const timeframes = [
  { label: '30D', value: '30D' },
  { label: '90D', value: '90D' },
  { label: 'YTD', value: 'YTD' },
  { label: 'All', value: 'All' },
]
const activeTimeframe = ref('30D')
const showExpenseModal = ref(false)
const isLoading = ref(true)
const isSubmittingQuick = ref(false)
const errorMessage = ref('')

const accounts = ref<Account[]>([])
const transactions = ref<Transaction[]>([])
const categories = ref<Category[]>([])
const activeBudget = ref<Budget | null>(null)

const quickTx = ref({
  description: '',
  amount: 0,
  type: 'expense' as 'income' | 'expense',
  accountId: '',
  categoryId: '',
})

function isExpense(tx: Transaction): boolean {
  if (tx.type) return tx.type.toLowerCase() === 'expense'
  return Number(tx.amount) < 0
}

function formatCurrency(val: number): string {
  return val.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

function formatShortDate(dateStr?: string | null): string {
  if (!dateStr) return '—'
  const d = new Date(dateStr)
  if (isNaN(d.getTime())) return dateStr
  return d.toLocaleDateString('en-AU', { month: 'short', day: 'numeric' })
}

async function loadDashboardData() {
  isLoading.value = true
  errorMessage.value = ''

  try {
    const [accList, txList, catList, budgetList] = await Promise.all([
      getAccounts().catch(() => []),
      getTransactions().catch(() => []),
      getCategories().catch(() => []),
      getBudgets().catch(() => []),
    ])

    accounts.value = accList
    transactions.value = txList
    categories.value = catList

    if (budgetList[0]) {
      activeBudget.value = budgetList[0]
    }
    if (accList[0] && !quickTx.value.accountId) {
      quickTx.value.accountId = accList[0].id
    }
  } catch (err: any) {
    errorMessage.value = err.message || 'Unable to load dashboard data.'
  } finally {
    isLoading.value = false
  }
}

const netWorth = computed(() => {
  return accounts.value.reduce((acc, a) => acc + (Number(a.balance) || 0), 0)
})

const filteredTransactions = computed(() => {
  const now = new Date()
  const tf = activeTimeframe.value

  return transactions.value.filter(tx => {
    if (tf === 'All') return true
    const txDate = new Date(tx.date || tx.transactionDate)
    if (isNaN(txDate.getTime())) return true

    if (tf === '30D') {
      const past30 = new Date()
      past30.setDate(now.getDate() - 30)
      return txDate >= past30
    }
    if (tf === '90D') {
      const past90 = new Date()
      past90.setDate(now.getDate() - 90)
      return txDate >= past90
    }
    if (tf === 'YTD') {
      const startOfYear = new Date(now.getFullYear(), 0, 1)
      return txDate >= startOfYear
    }
    return true
  })
})

const recentTransactions = computed(() => {
  return transactions.value.slice(0, 5)
})

const periodInflow = computed(() => {
  return filteredTransactions.value
    .filter(t => !isExpense(t))
    .reduce((sum, t) => sum + Math.abs(Number(t.amount) || 0), 0)
})

const periodOutflow = computed(() => {
  return filteredTransactions.value
    .filter(t => isExpense(t))
    .reduce((sum, t) => sum + Math.abs(Number(t.amount) || 0), 0)
})

const incomeCount = computed(() => filteredTransactions.value.filter(t => !isExpense(t)).length)
const expenseCount = computed(() => filteredTransactions.value.filter(t => isExpense(t)).length)

const savingsRate = computed(() => {
  if (periodInflow.value <= 0) return 0
  const net = periodInflow.value - periodOutflow.value
  if (net <= 0) return 0
  return Number(((net / periodInflow.value) * 100).toFixed(1))
})

const activeBudgetTarget = computed(() => {
  return activeBudget.value?.totalAmount || 2500
})

const healthScore = computed(() => {
  let score = 50
  if (netWorth.value > 10000) score += 20
  else if (netWorth.value > 0) score += 10
  else score -= 15

  if (periodInflow.value > periodOutflow.value) score += 15
  else if (periodOutflow.value > periodInflow.value) score -= 15

  if (savingsRate.value >= 25) score += 15
  else if (savingsRate.value >= 10) score += 10

  return Math.max(15, Math.min(100, score))
})

const healthGrade = computed(() => {
  const score = healthScore.value
  if (score >= 80) return { label: 'Healthy', status: 'optimal' }
  if (score >= 60) return { label: 'On Track', status: 'stable' }
  return { label: 'Watch', status: 'warning' }
})

function openQuickTxModal() {
  const firstAccount = accounts.value[0]
  if (firstAccount && !quickTx.value.accountId) {
    quickTx.value.accountId = firstAccount.id
  }
  showExpenseModal.value = true
}

async function handleQuickSubmit() {
  if (!quickTx.value.description.trim() || quickTx.value.amount <= 0) return

  isSubmittingQuick.value = true
  errorMessage.value = ''

  const targetAcc = accounts.value.find(a => a.id === quickTx.value.accountId)
  const accountName = targetAcc?.name || 'Everyday'
  const currency = targetAcc?.currency || 'AUD'

  try {
    const created = await createTransaction({
      description: quickTx.value.description.trim(),
      amount: Number(quickTx.value.amount),
      type: quickTx.value.type,
      transactionDate: new Date().toISOString().slice(0, 10),
      accountName,
      currency,
      categoryId: quickTx.value.categoryId ? quickTx.value.categoryId : null,
    })

    transactions.value.unshift(created)

    quickTx.value.description = ''
    quickTx.value.amount = 0
    quickTx.value.categoryId = ''
    showExpenseModal.value = false

    getAccounts().then(updated => { accounts.value = updated }).catch(() => {})
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to save transaction.'
  } finally {
    isSubmittingQuick.value = false
  }
}

onMounted(() => {
  loadDashboardData()
})
</script>

<style scoped>
.dashboard-page {
  padding: var(--space-lg) clamp(var(--space-md), 3vw, var(--space-xl));
  max-width: var(--content-max-width);
  margin: 0 auto;
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: var(--space-lg);
}

/* Header */
.dashboard-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: var(--space-md);
  flex-wrap: wrap;
}

.dashboard-header h1 {
  font-size: var(--text-2xl);
  font-weight: var(--weight-bold);
  color: var(--text-main);
}

.subtitle {
  color: var(--text-muted);
  font-size: var(--text-md);
  margin-top: 2px;
}

.header-controls {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
}


/* Consolidated KPI Strip */
.kpi-strip {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  padding: 0;
  overflow: hidden;
}

.kpi-item {
  padding: var(--space-md) var(--space-lg);
  display: flex;
  flex-direction: column;
  gap: 4px;
  border-right: 1px solid var(--border-color);
}

.kpi-item:last-child {
  border-right: none;
}

.kpi-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.kpi-label {
  font-size: var(--text-sm);
  font-weight: var(--weight-semibold);
  color: var(--text-muted);
}

.kpi-num {
  font-size: var(--text-3xl);
  font-weight: var(--weight-bold);
  color: var(--text-main);
  font-variant-numeric: tabular-nums;
}

.kpi-meta {
  font-size: var(--text-sm);
  color: var(--text-muted);
}

.health-pill {
  font-size: var(--text-xs);
  font-weight: var(--weight-semibold);
  padding: 2px 8px;
  border-radius: var(--radius-full);
}

.health-pill.optimal {
  background: var(--success-surface);
  color: var(--success-strong);
}

.health-pill.stable {
  background: var(--warning-surface);
  color: var(--warning);
}

.health-pill.warning {
  background: var(--danger-surface);
  color: var(--danger-strong);
}

.meter-track {
  width: 100%;
  height: 4px;
  background: var(--hover-subtle);
  border-radius: var(--radius-full);
  overflow: hidden;
  margin-top: 6px;
}

.meter-bar {
  height: 100%;
  background: var(--brand-navy);
  border-radius: var(--radius-full);
  transition: width 0.4s ease;
}

.meter-bar.meter-negative {
  background: var(--danger);
}

/* Minimalist Charts Grid */
.charts-grid {
  display: grid;
  grid-template-columns: repeat(12, 1fr);
  gap: var(--space-md);
}

.chart-card {
  grid-column: span 6;
  display: flex;
  flex-direction: column;
  padding: var(--space-lg);
}

.chart-card-wide {
  grid-column: span 12;
}

.chart-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--space-md);
  margin-bottom: var(--space-md);
}

.chart-header h2 {
  font-size: var(--text-lg);
  font-weight: var(--weight-semibold);
  color: var(--text-main);
}

.chart-sub {
  color: var(--text-muted);
  font-size: var(--text-sm);
  margin-top: 2px;
}

.panel-link {
  font-size: var(--text-sm);
  font-weight: var(--weight-semibold);
  color: var(--text-main);
  text-decoration: none;
  white-space: nowrap;
}

.panel-link:hover {
  text-decoration: underline;
}

.legend-inline {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: var(--text-sm);
  font-weight: var(--weight-medium);
  color: var(--text-muted);
}

.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.dot {
  width: 7px;
  height: 7px;
  border-radius: var(--radius-full);
  display: inline-block;
}

.dot.income { background: var(--chart-inflow); }
.dot.expense { background: var(--chart-outflow); }
.dot.saved { background: var(--chart-saved); }

.stat-pill {
  font-size: var(--text-sm);
  color: var(--text-muted);
  background: var(--hover-subtle);
  padding: 4px 10px;
  border-radius: var(--radius-full);
  text-decoration: none;
}

.stat-pill strong {
  color: var(--text-main);
}

.chart-viewport {
  flex: 1;
  min-height: 240px;
  position: relative;
}

.wide-viewport {
  min-height: 270px;
}

/* Recent Transactions List */
.recent-panel {
  padding: var(--space-lg);
}

.recent-list {
  list-style: none;
  display: flex;
  flex-direction: column;
}

.recent-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 0;
  border-bottom: 1px solid var(--border-color);
}

.recent-row:last-child {
  border-bottom: none;
  padding-bottom: 0;
}

.recent-main {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.recent-desc {
  font-size: var(--text-md);
  font-weight: var(--weight-semibold);
  color: var(--text-main);
}

.recent-meta {
  font-size: var(--text-sm);
  color: var(--text-muted);
}

.recent-amount {
  font-size: var(--text-md);
  font-weight: var(--weight-semibold);
  font-variant-numeric: tabular-nums;
}

.empty-inline {
  padding: var(--space-md) 0;
  color: var(--text-muted);
  font-size: var(--text-md);
}

/* Alert & Loading */
.alert-banner {
  padding: 10px 14px;
  border-radius: var(--radius-md);
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: var(--text-md);
  border: 1px solid;
}

.alert-banner.error {
  background-color: var(--danger-surface);
  border-color: var(--danger-border);
  color: var(--danger-strong);
}

.state-message {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 64px 0;
  gap: var(--space-sm);
  color: var(--text-muted);
  font-size: var(--text-md);
}

.spinner {
  width: 24px;
  height: 24px;
  border: 2px solid var(--border-color);
  border-top-color: var(--brand-navy);
  border-radius: var(--radius-full);
  animation: spin 0.7s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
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

.modal-surface {
  width: 100%;
  max-width: 440px;
  padding: var(--space-lg);
  box-shadow: var(--shadow-overlay);
}

.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--space-md);
}

.modal-header h3 {
  font-size: var(--text-lg);
  font-weight: var(--weight-semibold);
}

.quick-form {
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

.text-danger { color: var(--danger-strong) !important; }
.text-success { color: var(--success-strong) !important; }

@media (max-width: 960px) {
  .kpi-strip {
    grid-template-columns: repeat(2, 1fr);
  }

  .kpi-item:nth-child(2) {
    border-right: none;
  }

  .kpi-item:nth-child(1),
  .kpi-item:nth-child(2) {
    border-bottom: 1px solid var(--border-color);
  }

  .chart-card {
    grid-column: span 12;
  }
}

@media (max-width: 600px) {
  .kpi-strip {
    grid-template-columns: 1fr;
  }

  .kpi-item {
    border-right: none;
    border-bottom: 1px solid var(--border-color);
  }

  .kpi-item:last-child {
    border-bottom: none;
  }

  .form-row {
    grid-template-columns: 1fr;
  }
}
</style>
