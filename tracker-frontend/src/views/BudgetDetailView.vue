<template>
  <main class="budget-page">
    <!-- Header Section -->
    <header class="page-header stagger-enter" style="--delay: 0ms">
      <div class="header-titles">
        <h1>{{ budget?.name || 'Budget Planning' }}</h1>
        <p class="subtitle">Enforce per-category expenditure caps to avoid mid-cycle overspending.</p>
      </div>

      <div class="header-actions">
        <RouterLink
          v-if="budget"
          :to="{ path: '/assistant', query: { budgetId: budget.id } }"
          class="btn-secondary btn-lg ask-budget-link"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
            <path d="M12 3 9.5 9.5 3 12l6.5 2.5L12 21l2.5-6.5L21 12l-6.5-2.5L12 3Z"></path>
          </svg>
          <span>Ask Budgies about this budget</span>
        </RouterLink>
        <div v-if="budget" class="budget-period-chip">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <rect x="3" y="4" width="18" height="18" rx="2" ry="2"></rect>
            <line x1="16" y1="2" x2="16" y2="6"></line>
            <line x1="8" y1="2" x2="8" y2="6"></line>
            <line x1="3" y1="10" x2="21" y2="10"></line>
          </svg>
          <span>Cycle: <strong>{{ budget.month }}</strong></span>
        </div>

        <button type="button" class="btn-brand btn-lg" @click="showCreateBudgetModal = true">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" aria-hidden="true">
            <line x1="12" y1="5" x2="12" y2="19"></line>
            <line x1="5" y1="12" x2="19" y2="12"></line>
          </svg>
          <span>New Budget Cycle</span>
        </button>
      </div>
    </header>

    <!-- Error & Alert Banners -->
    <Transition name="banner-slide">
      <div v-if="errorMessage" class="alert-banner error stagger-enter" role="alert">
        <div class="alert-content">
          <svg class="alert-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <circle cx="12" cy="12" r="10"></circle>
            <line x1="12" y1="8" x2="12" y2="12"></line>
            <line x1="12" y1="16" x2="12.01" y2="16"></line>
          </svg>
          <span>{{ errorMessage }}</span>
        </div>
        <button class="btn-close" aria-label="Dismiss error" @click="errorMessage = ''">&times;</button>
      </div>
    </Transition>

    <Transition name="banner-slide">
      <div v-if="isOverAllocated" class="alert-banner warning stagger-enter" role="alert">
        <div class="alert-content">
          <svg class="alert-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"></path>
            <line x1="12" y1="9" x2="12" y2="13"></line>
            <line x1="12" y1="17" x2="12.01" y2="17"></line>
          </svg>
          <span>
            <strong>Allocation Warning:</strong> Total assigned caps exceed the monthly baseline by
            <strong>${{ (totalAllocated - (budget?.totalAmount || 0)).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }}</strong>.
          </span>
        </div>
      </div>
    </Transition>

      <!-- Loading State -->
      <div v-if="isLoading" class="state-message">Loading budget details...</div>

      <template v-else-if="budget">
        <!-- Budget Health / Allocation Overview -->
        <section class="overview-grid">
          <article class="stat-card">
            <div class="stat-card-header">
              <span class="stat-label">Total Monthly Budget</span>
              <button v-if="!isEditingTarget" type="button" class="btn-link btn-link-strong" @click="startEditTarget">
                Edit
              </button>
            </div>
            <div v-if="isEditingTarget" class="target-inline-edit">
              <span class="inline-prefix">$</span>
              <input
                v-model.number="editTargetBuffer"
                type="number"
                step="0.01"
                min="0.01"
                class="input-text inline-target-input"
                autofocus
                @keyup.enter="saveBudgetTargetValue"
                @keyup.esc="isEditingTarget = false"
              />
              <button
                type="button"
                class="btn-primary btn-sm"
                :disabled="isSubmitting"
                @click="saveBudgetTargetValue"
              >
                Save
              </button>
              <button
                type="button"
                class="btn-secondary btn-sm"
                :disabled="isSubmitting"
                @click="isEditingTarget = false"
              >
                Cancel
              </button>
            </div>
            <span v-else class="stat-value">${{ budget.totalAmount.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }}</span>
          </article>

        <article class="stat-card">
          <span class="stat-label">Allocated to Limits</span>
          <div class="stat-row">
            <span :class="['stat-value', { 'text-danger': isOverAllocated }]">
              ${{ totalAllocated.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }}
            </span>
            <span :class="['allocation-pill', isOverAllocated ? 'danger' : 'neutral']">
              {{ allocationPercent.toFixed(1) }}%
            </span>
          </div>
          <span class="stat-sub">{{ limits.length }} category caps established</span>
        </article>

        <article class="stat-card" :class="{ 'card-deficit': isOverAllocated }">
          <span class="stat-label">{{ isOverAllocated ? 'Allocation Deficit' : 'Unallocated Buffer' }}</span>
          <span :class="['stat-value', isOverAllocated ? 'text-danger' : 'text-success']">
            {{ isOverAllocated ? '-' : '' }}${{ Math.abs(remainingBudget).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }}
          </span>
          <span class="stat-sub">{{ isOverAllocated ? 'Adjust limits to balance' : 'Available for discretionary spend' }}</span>
        </article>
      </section>

      <!-- Visual Allocation Track Meter -->
      <section class="allocation-track-panel card-surface stagger-enter" style="--delay: 120ms">
        <div class="meter-meta">
          <div class="meter-info">
            <span class="meter-title">Budget Capacity Distribution</span>
            <span class="meter-desc">Real-time breakdown of assigned category limits against total ceiling</span>
          </div>
          <span class="meter-ratio">{{ allocationPercent.toFixed(1) }}% Claimed</span>
        </div>

        <div class="progress-track" :class="{ 'is-overflow': isOverAllocated }">
          <div
            class="progress-fill"
            :style="{ width: `${Math.min(allocationPercent, 100)}%` }"
            :class="{ 'fill-over': isOverAllocated }"
          ></div>
        </div>
      </section>

      <!-- Form: Set or Update a Category Limit -->
      <section class="limit-form-card card-surface stagger-enter" style="--delay: 180ms">
        <div class="form-header">
          <div class="form-title-group">
            <h3>Assign Category Limit</h3>
            <p>Establish a monthly spending cap on an expense classification.</p>
          </div>
        </div>

        <form class="limit-form" @submit.prevent="handleSaveLimit">
          <div class="form-group category-group">
            <label for="limit-category">Expense Category</label>
            <select id="limit-category" v-model="selectedCategoryId" class="input-select" required>
              <option value="" disabled>Select an expense category...</option>
              <option
                v-for="cat in availableExpenseCategories"
                :key="cat.id"
                :value="cat.id"
              >
                {{ cat.name }} ({{ cat.isDefault ? 'Default' : 'Custom' }})
              </option>
            </select>
          </div>

          <div class="form-group amount-group">
            <label for="limit-amount">Monthly Cap ($)</label>
            <div class="input-prefix-wrapper">
              <span class="prefix">$</span>
              <input
                id="limit-amount"
                v-model.number="limitAmountInput"
                type="number"
                step="0.01"
                min="0.01"
                placeholder="0.00"
                class="input-text prefixed-input"
                required
              />
            </div>
          </div>

          <button type="submit" class="btn-primary btn-lg" :disabled="isSubmitting">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5">
              <polyline points="20 6 9 17 4 12"></polyline>
            </svg>
            <span>{{ isSubmitting ? 'Persisting...' : 'Save Limit' }}</span>
          </button>
        </form>
      </section>

      <!-- Category Limits Table -->
      <section class="table-card card-surface stagger-enter" style="--delay: 240ms">
        <div class="table-header">
          <div>
            <h3>Active Category Spending Caps</h3>
            <p class="table-sub">Caps persist in the backend database across sessions.</p>
          </div>
          <span class="limit-counter-tag">{{ limits.length }} Caps Configured</span>
        </div>

        <div class="table-responsive">
          <table class="limits-table">
            <thead>
              <tr>
                <th>Category Name</th>
                <th>Classification</th>
                <th>Monthly Cap</th>
                <th>Allocation Share</th>
                <th class="actions-header">Actions</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="limits.length === 0">
                <td colspan="5" class="empty-state-cell">
                  <div class="empty-state">
                    <div class="empty-icon-box">
                      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
                        <circle cx="12" cy="12" r="10"></circle>
                        <line x1="8" y1="12" x2="16" y2="12"></line>
                      </svg>
                    </div>
                    <h4>No spending caps established</h4>
                    <p>Select an expense category above to set your first budget allocation limit.</p>
                  </div>
                </td>
              </tr>

              <tr v-for="lim in limits" :key="lim.id" :class="{ 'row-editing': editingLimitId === lim.id }">
                <!-- Category Identifier -->
                <td class="name-cell">
                  <div class="category-meta">
                    <span class="category-avatar">{{ lim.categoryName.charAt(0).toUpperCase() }}</span>
                    <div class="category-text">
                      <span class="category-title">{{ lim.categoryName }}</span>
                      <span class="badge-subtle" :class="{ custom: !isDefaultCategory(lim.categoryId) }">
                        {{ isDefaultCategory(lim.categoryId) ? 'System Default' : 'Custom' }}
                      </span>
                    </div>
                  </div>
                </td>

                <!-- Type -->
                <td>
                  <span class="badge type-badge expense">Expense</span>
                </td>

                <!-- Limit Figure / Inline Editor -->
                <td class="amount-cell">
                  <div v-if="editingLimitId === lim.id" class="edit-inline-wrap">
                    <span class="inline-prefix">$</span>
                    <input
                      v-model.number="editAmountBuffer"
                      type="number"
                      step="0.01"
                      min="0.01"
                      class="input-text inline-input"
                      autofocus
                      @keyup.enter="handleInlineUpdate(lim)"
                      @keyup.esc="editingLimitId = null"
                    />
                  </div>
                  <span v-else class="limit-num">${{ lim.limitAmount.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }}</span>
                </td>
                <td>
                  {{ ((lim.limitAmount / budget.totalAmount) * 100).toFixed(1) }}%
                </td>

                <!-- Actions -->
                <td class="actions-cell">
                  <template v-if="editingLimitId === lim.id">
                    <button class="btn-primary btn-sm" :disabled="isSubmitting" @click="handleInlineUpdate(lim)">
                      Save
                    </button>
                    <button class="btn-secondary btn-sm" @click="editingLimitId = null">
                      Cancel
                    </button>
                  </template>
                  <template v-else>
                    <button class="btn-icon" title="Edit limit amount" @click="startEdit(lim)">
                      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                        <path d="M12 20h9"></path>
                        <path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"></path>
                      </svg>
                    </button>
                  </template>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </template>

    <!-- No active budget -->
    <section v-else class="empty-budget-card card-surface">
      <h3>No active budget cycle</h3>
      <p>Create a budget cycle to set per-category spending caps and track them through the month.</p>
    </section>

    <!-- Create Budget Cycle Modal -->
    <Teleport to="body">
      <Transition name="modal-fade">
        <div v-if="showCreateBudgetModal" class="modal-backdrop" @click.self="showCreateBudgetModal = false">
          <div class="modal-card card-surface">
            <div class="modal-header">
              <h3>Create Budget Cycle</h3>
              <button class="btn-close" @click="showCreateBudgetModal = false">&times;</button>
            </div>

            <form class="create-form" @submit.prevent="handleCreateBudget">
              <div class="form-group">
                <label for="newBudgetName">Budget Name</label>
                <input
                  id="newBudgetName"
                  v-model.trim="newBudgetForm.name"
                  type="text"
                  placeholder="e.g. Monthly Operating Budget"
                  class="input-text"
                  required
                />
              </div>

              <!-- Total Monthly Target Ceiling Input -->
              <div class="form-group">
                <label for="newBudgetTarget">Monthly Target Ceiling ($)</label>
                <div class="input-prefix-wrapper">
                  <span class="prefix">$</span>
                  <input
                    id="newBudgetTarget"
                    v-model.number="newBudgetForm.targetAmount"
                    type="number"
                    step="0.01"
                    min="0"
                    placeholder="2500.00"
                    class="input-text prefixed-input"
                    required
                  />
                </div>
              </div>

              <div class="form-row">
                <div class="form-group">
                  <label for="newBudgetPeriod">Period</label>
                  <select id="newBudgetPeriod" v-model="newBudgetForm.period" class="input-select" required>
                    <option value="MONTHLY">Monthly</option>
                    <option value="WEEKLY">Weekly</option>
                    <option value="YEARLY">Yearly</option>
                  </select>
                </div>

                <div class="form-group">
                  <label for="newBudgetStart">Start Date</label>
                  <input
                    id="newBudgetStart"
                    v-model="newBudgetForm.startDate"
                    type="date"
                    class="input-text"
                    required
                  />
                </div>
              </div>

              <div class="modal-footer">
                <button type="button" class="btn-secondary" @click="showCreateBudgetModal = false">Cancel</button>
                <button type="submit" class="btn-primary" :disabled="isSubmitting">
                  {{ isSubmitting ? 'Creating...' : 'Create Budget' }}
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
import {
  getBudgets,
  createBudget,
  updateBudgetTarget,
  setCategoryLimit,
  type Budget,
  type BudgetLimit
} from '../services/budgetService'
import { getCategories, type Category } from '../services/categoryService'

const budget = ref<Budget | null>(null)
const categories = ref<Category[]>([])

const isLoading = ref(true)
const isSubmitting = ref(false)
const errorMessage = ref('')
const showCreateBudgetModal = ref(false)

const isEditingTarget = ref(false)
const editTargetBuffer = ref<number>(2500)

const selectedCategoryId = ref('')
const limitAmountInput = ref<number | ''>('')

const editingLimitId = ref<string | null>(null)
const editAmountBuffer = ref<number | ''>('')

const newBudgetForm = ref({
  name: 'Monthly Budget',
  period: 'MONTHLY',
  startDate: new Date().toISOString().slice(0, 8) + '01',
  targetAmount: 2500,
})

const limits = computed<BudgetLimit[]>(() => {
  return budget.value?.categoryLimits || []
})

const availableExpenseCategories = computed(() => {
  return categories.value.filter((c) => c.type?.toLowerCase() === 'expense')
})

const totalAllocated = computed(() => {
  return limits.value.reduce((sum, lim) => sum + lim.limitAmount, 0)
})

const remainingBudget = computed(() => {
  if (!budget.value) return 0
  return budget.value.totalAmount - totalAllocated.value
})

const allocationPercent = computed(() => {
  if (!budget.value || budget.value.totalAmount === 0) return 0
  return (totalAllocated.value / budget.value.totalAmount) * 100
})

const isOverAllocated = computed(() => {
  if (!budget.value) return false
  return totalAllocated.value > budget.value.totalAmount
})

function isDefaultCategory(categoryId: string): boolean {
  const cat = categories.value.find((c) => c.id === categoryId)
  return cat ? Boolean(cat.isDefault) : false
}

function startEditTarget() {
  if (!budget.value) return
  editTargetBuffer.value = budget.value.totalAmount
  isEditingTarget.value = true
}

async function saveBudgetTargetValue() {
  if (!budget.value) return
  const val = Number(editTargetBuffer.value)
  if (isNaN(val) || val <= 0) return

  isSubmitting.value = true
  errorMessage.value = ''
  try {
    budget.value = await updateBudgetTarget(budget.value.id, val)
    isEditingTarget.value = false
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to update the budget total.'
  } finally {
    isSubmitting.value = false
  }
}

async function loadData() {
  isLoading.value = true
  errorMessage.value = ''

  try {
    const [budgetList, catList] = await Promise.all([
      getBudgets().catch((err) => {
        console.error('Failed to load budgets:', err)
        return []
      }),
      getCategories().catch((err) => {
        console.error('Failed to load categories:', err)
        return []
      }),
    ])

    categories.value = catList

    const firstBudget = budgetList[0]
    if (firstBudget) {
      budget.value = firstBudget
      editTargetBuffer.value = firstBudget.totalAmount
    } else {
      budget.value = null
    }
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to load budget details.'
  } finally {
    isLoading.value = false
  }
}

async function handleCreateBudget() {
  if (!newBudgetForm.value.name.trim()) return

  isSubmitting.value = true
  errorMessage.value = ''

  try {
    const created = await createBudget({
      name: newBudgetForm.value.name.trim(),
      period: newBudgetForm.value.period,
      startDate: newBudgetForm.value.startDate,
      targetAmount: Number(newBudgetForm.value.targetAmount) || 2500,
    })

    budget.value = created
    showCreateBudgetModal.value = false
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to initialize budget.'
  } finally {
    isSubmitting.value = false
  }
}

async function handleSaveLimit() {
  if (!budget.value) return
  if (!selectedCategoryId.value) {
    errorMessage.value = 'Please select an expense category.'
    return
  }

  const amount = Number(limitAmountInput.value)
  if (isNaN(amount) || amount <= 0) {
    errorMessage.value = 'Spending cap must be greater than zero.'
    return
  }

  isSubmitting.value = true
  errorMessage.value = ''

  try {
    const updated = await setCategoryLimit(
      budget.value.id,
      selectedCategoryId.value,
      { limitAmount: amount }
    )

    const existingIndex = budget.value.categoryLimits.findIndex(
      (l) => l.categoryId === updated.categoryId
    )

    if (existingIndex !== -1) {
      budget.value.categoryLimits[existingIndex] = updated
    } else {
      budget.value.categoryLimits.push(updated)
    }

    selectedCategoryId.value = ''
    limitAmountInput.value = ''
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to persist category limit.'
  } finally {
    isSubmitting.value = false
  }
}

function startEdit(lim: BudgetLimit) {
  editingLimitId.value = lim.id
  editAmountBuffer.value = lim.limitAmount
  errorMessage.value = ''
}

async function handleInlineUpdate(lim: BudgetLimit) {
  if (!budget.value) return

  const amount = Number(editAmountBuffer.value)
  if (isNaN(amount) || amount <= 0) {
    errorMessage.value = 'Spending cap must be greater than zero.'
    return
  }

  isSubmitting.value = true
  errorMessage.value = ''

  try {
    const updated = await setCategoryLimit(budget.value.id, lim.categoryId, {
      limitAmount: amount,
    })

    const index = budget.value.categoryLimits.findIndex((l) => l.id === lim.id)
    if (index !== -1) {
      budget.value.categoryLimits[index] = updated
    }

    editingLimitId.value = null
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to update category limit.'
  } finally {
    isSubmitting.value = false
  }
}

onMounted(() => {
  loadData()
})
</script>

<style scoped>
/* Page Layout */
.budget-page {
  padding: var(--space-lg) clamp(var(--space-md), 3vw, var(--space-xl));
  max-width: var(--content-max-width);
  margin: 0 auto;
  width: 100%;
}

.stagger-enter {
  animation: glideUp 0.45s cubic-bezier(0.16, 1, 0.3, 1) both;
  animation-delay: var(--delay, 0ms);
}

@keyframes glideUp {
  from {
    opacity: 0;
    transform: translateY(14px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* Header */
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: var(--space-md);
  margin-bottom: var(--space-lg);
  flex-wrap: wrap;
}

.page-header h1 {
  font-size: var(--text-2xl);
  font-weight: var(--weight-bold);
  color: var(--text-main);
  letter-spacing: -0.01em;
  line-height: 1.15;
}

.subtitle {
  color: var(--text-muted);
  font-size: var(--text-md);
  margin-top: 4px;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.ask-budget-link {
  text-decoration: none;
}


.budget-period-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  padding: 8px 14px;
  border-radius: var(--radius-full);
  font-size: var(--text-base);
  color: var(--text-muted);
  box-shadow: var(--shadow-card);
}

.budget-period-chip svg {
  width: 15px;
  height: 15px;
  color: var(--primary);
}

.budget-period-chip strong {
  color: var(--brand-navy);
}

/* Alerts */
.alert-banner {
  padding: var(--space-sm) var(--space-md);
  border-radius: var(--radius-md);
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: var(--text-md);
  margin-bottom: var(--space-md);
}

.alert-content {
  display: flex;
  align-items: center;
  gap: 10px;
}

.alert-icon {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
}

.alert-banner.error {
  background-color: var(--danger-surface);
  border: 1px solid var(--danger-border);
  color: var(--danger-strong);
}

.alert-banner.warning {
  background-color: var(--warning-surface);
  border: 1px solid var(--warning-border);
  color: var(--warning);
}


.banner-slide-enter-active,
.banner-slide-leave-active {
  transition: opacity 0.25s ease, transform 0.25s ease;
}

.banner-slide-enter-from,
.banner-slide-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

/* Overview Cards */
.overview-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: var(--space-md);
  margin-bottom: var(--space-md);
}

.stat-card {
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  padding: var(--space-md);
  box-shadow: var(--shadow-card);
  display: flex;
  flex-direction: column;
  gap: 4px;
  transition: transform var(--transition-fast), border-color var(--transition-fast);
}

.stat-card:hover {
  transform: translateY(-2px);
  border-color: var(--border-strong);
}

.stat-card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}


.target-inline-edit {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 4px 0;
  position: relative;
}

.target-inline-edit .inline-prefix {
  position: absolute;
  left: 8px;
  font-weight: var(--weight-bold);
  font-size: var(--text-md);
  color: var(--text-muted);
}

.inline-target-input {
  max-width: 120px;
  padding: 4px 6px 4px 20px;
  font-size: var(--text-md);
  font-weight: var(--weight-bold);
}


.stat-card.card-deficit {
  border-color: var(--danger-border);
  background: var(--danger-surface);
}

.stat-label {
  font-size: var(--text-sm);
  font-weight: var(--weight-bold);
  color: var(--text-muted);
}

.stat-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.stat-value {
  font-size: var(--text-2xl);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
  letter-spacing: -0.02em;
  font-variant-numeric: tabular-nums;
}

.stat-sub {
  font-size: var(--text-sm);
  color: var(--text-muted);
}

.allocation-pill {
  font-size: var(--text-sm);
  font-weight: var(--weight-bold);
  padding: 2px 8px;
  border-radius: var(--radius-full);
}

.allocation-pill.neutral {
  background: var(--hover-subtle);
  color: var(--brand-navy);
  border: 1px solid var(--border-color);
}

.allocation-pill.danger {
  background: var(--danger);
  color: var(--brand-white);
}

.text-danger { color: var(--danger-strong) !important; }
.text-success { color: var(--success-strong) !important; }

/* Progress Track */
.allocation-track-panel {
  padding: var(--space-md);
  margin-bottom: var(--space-lg);
}

.meter-meta {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  margin-bottom: var(--space-sm);
}

.meter-title {
  display: block;
  font-size: var(--text-md);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
}

.meter-desc {
  display: block;
  font-size: var(--text-sm);
  color: var(--text-muted);
}

.meter-ratio {
  font-size: var(--text-md);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
  font-variant-numeric: tabular-nums;
}

.progress-track {
  width: 100%;
  height: 10px;
  background: var(--hover-subtle);
  border-radius: var(--radius-full);
  overflow: hidden;
  border: 1px solid var(--border-color);
}

.progress-fill {
  height: 100%;
  background: var(--primary);
  border-radius: var(--radius-full);
  transition: width 0.7s cubic-bezier(0.16, 1, 0.3, 1);
}

.progress-fill.fill-over {
  background: var(--danger);
}

/* Form Panel */
.limit-form-card {
  padding: var(--space-md) var(--space-lg);
  margin-bottom: var(--space-lg);
}

.form-title-group h3 {
  font-size: var(--text-xl);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
}

.form-title-group p {
  font-size: var(--text-base);
  color: var(--text-muted);
  margin-bottom: var(--space-sm);
}

.limit-form {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: var(--space-md);
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.category-group {
  flex: 3;
  min-width: 240px;
}

.amount-group {
  flex: 2;
  min-width: 160px;
}

.form-group label {
  font-size: var(--text-base);
  font-weight: var(--weight-bold);
  color: var(--text-muted);
}

.input-prefix-wrapper {
  position: relative;
  display: flex;
  align-items: center;
}

.input-prefix-wrapper .prefix {
  position: absolute;
  left: 12px;
  color: var(--text-muted);
  font-weight: var(--weight-bold);
  font-size: var(--text-md);
  pointer-events: none;
}

.prefixed-input {
  padding-left: 26px !important;
}

.input-select,
.input-text {
  padding: 8px 12px;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius-md);
  font: inherit;
  font-size: var(--text-md);
  background-color: var(--surface-color);
  color: var(--text-main);
  width: 100%;
  transition: all var(--transition-fast);
}

.input-select:focus,
.input-text:focus {
  border-color: var(--accent);
  box-shadow: var(--ring-focus);
  outline: none;
}


/* Limits Table */
.table-card {
  padding: 0;
  overflow: hidden;
}

.table-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--space-md) var(--space-lg);
  border-bottom: 1px solid var(--border-color);
}

.table-header h3 {
  font-size: var(--text-xl);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
}

.table-sub {
  font-size: var(--text-base);
  color: var(--text-muted);
}

.limit-counter-tag {
  font-size: var(--text-sm);
  font-weight: var(--weight-bold);
  background: var(--hover-subtle);
  color: var(--brand-navy);
  padding: 4px 10px;
  border-radius: var(--radius-full);
  border: 1px solid var(--border-color);
}

.table-responsive {
  overflow-x: auto;
}

.limits-table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
}

.limits-table th {
  background-color: var(--hover-subtle);
  color: var(--text-muted);
  font-weight: var(--weight-bold);
  font-size: var(--text-sm);
  padding: var(--space-sm) var(--space-lg);
  border-bottom: 1px solid var(--border-strong);
  white-space: nowrap;
}

.limits-table td {
  padding: var(--space-sm) var(--space-lg);
  border-bottom: 1px solid var(--border-color);
  color: var(--text-main);
  vertical-align: middle;
  font-size: var(--text-md);
}

.limits-table tbody tr:hover {
  background-color: var(--hover-subtle);
}

.limits-table tbody tr.row-editing {
  background-color: var(--selected-surface);
}

.category-meta {
  display: flex;
  align-items: center;
  gap: 12px;
}

.category-avatar {
  width: 32px;
  height: 32px;
  border-radius: var(--radius-md);
  background: var(--hover-subtle);
  color: var(--accent);
  border: 1px solid var(--border-color);
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: var(--weight-bold);
  font-size: var(--text-base);
}

.category-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.category-title {
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
}

.badge-subtle {
  font-size: var(--text-xs);
  font-weight: var(--weight-semibold);
  width: fit-content;
  padding: 1px 6px;
  border-radius: var(--radius-sm);
  background-color: var(--hover-subtle);
  border: 1px solid var(--border-color);
  color: var(--text-muted);
}

.badge-subtle.custom {
  color: var(--primary);
  border-color: rgba(252, 163, 17, 0.4);
}

.badge {
  display: inline-block;
  padding: 3px 8px;
  font-size: var(--text-sm);
  font-weight: var(--weight-bold);
  border-radius: var(--radius-md);
}

.type-badge.expense {
  background-color: var(--danger-surface);
  color: var(--danger-strong);
  border: 1px solid var(--danger-border);
}

.amount-cell {
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.limit-num {
  font-weight: var(--weight-bold);
  font-size: var(--text-lg);
  color: var(--brand-navy);
}

.edit-inline-wrap {
  position: relative;
  display: inline-flex;
  align-items: center;
}

.inline-prefix {
  position: absolute;
  left: 8px;
  font-size: var(--text-base);
  color: var(--text-muted);
  pointer-events: none;
}

.inline-input {
  max-width: 120px;
  padding: 4px 8px 4px 20px;
  font-size: var(--text-md);
}

.share-cell {
  min-width: 160px;
}

.share-stack {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.share-labels {
  display: flex;
  align-items: baseline;
  gap: 4px;
}

.share-val {
  font-weight: var(--weight-bold);
  font-size: var(--text-base);
  color: var(--brand-navy);
}

.share-context {
  font-size: var(--text-sm);
  color: var(--text-muted);
}

.mini-track {
  width: 100%;
  height: 5px;
  background: var(--hover-subtle);
  border-radius: var(--radius-full);
  overflow: hidden;
}

.mini-bar {
  height: 100%;
  background: var(--primary);
  border-radius: var(--radius-full);
  transition: width 0.4s ease;
}

.actions-header,
.actions-cell {
  text-align: right;
  white-space: nowrap;
}

.actions-cell .btn-sm + .btn-sm {
  margin-left: var(--space-xs);
}


/* Empty State */
.empty-budget-card {
  padding: 64px 20px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 12px;
}

.empty-budget-card h3 {
  font-size: var(--text-xl);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
}

.empty-budget-card p {
  color: var(--text-muted);
  max-width: 340px;
  font-size: var(--text-md);
}

.empty-state-cell {
  padding: 50px 20px;
  text-align: center;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  max-width: 320px;
  margin: 0 auto;
}

.empty-icon-box {
  width: 44px;
  height: 44px;
  border-radius: var(--radius-full);
  background: var(--hover-subtle);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-muted);
  margin-bottom: 12px;
}

.empty-icon-box svg {
  width: 22px;
  height: 22px;
}

.state-message {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 60px 0;
  gap: var(--space-md);
  color: var(--text-muted);
}

.spinner {
  width: 32px;
  height: 32px;
  border: 3px solid var(--border-color);
  border-top-color: var(--primary);
  border-radius: var(--radius-full);
  animation: spin 0.7s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

/* Modal Dialog */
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
  max-width: 460px;
  box-shadow: var(--shadow-overlay);
  padding: var(--space-lg);
}

.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: var(--space-md);
  padding-bottom: var(--space-sm);
  border-bottom: 1px solid var(--border-color);
}

.modal-header h3 {
  font-size: var(--text-xl);
  font-weight: var(--weight-bold);
  color: var(--brand-navy);
}

.create-form {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--space-md);
}

.modal-footer {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-sm);
  margin-top: var(--space-sm);
}

@media (max-width: 768px) {
  .page-header {
    flex-direction: column;
    align-items: flex-start;
  }

  .header-actions {
    width: 100%;
    justify-content: flex-start;
  }

  .header-actions .btn-lg {
    flex: 1 1 auto;
  }

  .limit-form {
    flex-direction: column;
    align-items: stretch;
  }

  .limit-form .btn-lg {
    width: 100%;
  }

  .form-row {
    grid-template-columns: 1fr;
  }
}

@media (prefers-reduced-motion: reduce) {
  .stagger-enter,
  .spinner,
  .progress-fill,
  .mini-bar {
    animation: none !important;
    transition: none !important;
    transform: none !important;
  }
}
</style>
