<template>
  <main class="category-page">
    <!-- Minimalist Header -->
    <header class="page-header">
      <div>
        <h1>Categories</h1>
        <p class="subtitle">Organize income and expense categories used across your transactions and budgets.</p>
      </div>
      <RouterLink to="/transactions" class="btn-secondary">
        &larr; Back to Transactions
      </RouterLink>
    </header>

    <!-- Error Banner -->
    <div v-if="errorMessage" class="alert-banner error" role="alert">
      <span>{{ errorMessage }}</span>
      <button class="btn-close" aria-label="Dismiss error" @click="errorMessage = ''">&times;</button>
    </div>

    <!-- Unified Card: Inline Creation Bar + Filter + Table -->
    <section class="category-card card-surface">
      <div class="top-controls">
        <form class="create-bar" @submit.prevent="handleCreate">
          <input
            v-model="newCategoryName"
            type="text"
            placeholder="New category name (e.g. Subscriptions)"
            class="input-text name-input"
            required
          />
          <select v-model="newCategoryType" class="input-select type-select" required>
            <option value="expense">Expense</option>
            <option value="income">Income</option>
          </select>
          <button type="submit" class="btn-primary" :disabled="isCreating">
            {{ isCreating ? 'Adding...' : '+ Add Category' }}
          </button>
        </form>

        <div class="segmented" role="group" aria-label="Filter categories">
          <button :class="['seg-btn', { active: filterType === 'all' }]" @click="filterType = 'all'">
            All ({{ categories.length }})
          </button>
          <button :class="['seg-btn', { active: filterType === 'expense' }]" @click="filterType = 'expense'">
            Expenses
          </button>
          <button :class="['seg-btn', { active: filterType === 'income' }]" @click="filterType = 'income'">
            Income
          </button>
        </div>
      </div>

      <div v-if="isLoading" class="state-message">
        <div class="spinner"></div>
        <p>Loading categories...</p>
      </div>

      <div v-else-if="filteredCategories.length === 0" class="empty-state">
        <p>No categories match this filter.</p>
      </div>

      <div v-else class="table-responsive">
        <table class="category-table">
          <thead>
            <tr>
              <th>Name</th>
              <th>Type</th>
              <th>Source</th>
              <th class="actions-header">Actions</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="cat in filteredCategories"
              :key="cat.id"
              :class="{ 'row-editing': editingId === cat.id }"
            >
              <td class="name-cell">
                <input
                  v-if="editingId === cat.id"
                  v-model="editNameBuffer"
                  type="text"
                  class="input-text inline-input"
                  autofocus
                  @keyup.enter="saveEdit(cat.id)"
                  @keyup.esc="cancelEdit"
                />
                <span v-else class="category-title">{{ cat.name }}</span>
              </td>

              <td>
                <span :class="['badge', cat.type]">{{ cat.type }}</span>
              </td>

              <td>
                <span class="source-label">{{ cat.isDefault ? 'Default' : 'Custom' }}</span>
              </td>

              <td class="actions-cell">
                <span v-if="cat.isDefault" class="locked-label">System</span>

                <template v-else-if="editingId === cat.id">
                  <button class="btn-link btn-link-strong" :disabled="isSaving" @click="saveEdit(cat.id)">Save</button>
                  <button class="btn-link" :disabled="isSaving" @click="cancelEdit">Cancel</button>
                </template>

                <template v-else>
                  <button type="button" class="btn-link" @click="startEdit(cat)">Rename</button>
                  <button type="button" class="btn-link btn-link-danger" @click="handleDelete(cat.id, cat.name)">Delete</button>
                </template>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </main>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { RouterLink } from 'vue-router'
import {
  getCategories,
  createCategory,
  updateCategory,
  deleteCategory,
  type Category,
} from '../services/categoryService'

const categories = ref<Category[]>([])
const isLoading = ref(false)
const isSaving = ref(false)
const isCreating = ref(false)
const errorMessage = ref('')

const filterType = ref<'all' | 'expense' | 'income'>('all')
const editingId = ref<string | null>(null)
const editNameBuffer = ref('')

const newCategoryName = ref('')
const newCategoryType = ref<'income' | 'expense'>('expense')

const filteredCategories = computed(() => {
  if (filterType.value === 'all') return categories.value
  return categories.value.filter(c => c.type === filterType.value)
})

async function loadCategories() {
  isLoading.value = true
  errorMessage.value = ''
  try {
    categories.value = await getCategories()
  } catch (err: any) {
    errorMessage.value = err.message || 'Unable to load categories.'
  } finally {
    isLoading.value = false
  }
}

async function handleCreate() {
  const trimmed = newCategoryName.value.trim()
  if (!trimmed) {
    errorMessage.value = 'Category name cannot be empty.'
    return
  }

  isCreating.value = true
  errorMessage.value = ''

  try {
    const created = await createCategory({
      name: trimmed,
      type: newCategoryType.value,
    })
    categories.value.push(created)
    newCategoryName.value = ''
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to create category.'
  } finally {
    isCreating.value = false
  }
}

function startEdit(cat: Category) {
  if (cat.isDefault) return
  editingId.value = cat.id
  editNameBuffer.value = cat.name
  errorMessage.value = ''
}

function cancelEdit() {
  editingId.value = null
  editNameBuffer.value = ''
}

async function saveEdit(id: string) {
  const trimmed = editNameBuffer.value.trim()
  if (!trimmed) {
    errorMessage.value = 'Category name cannot be empty.'
    return
  }

  isSaving.value = true
  errorMessage.value = ''

  try {
    const updated = await updateCategory(id, { name: trimmed })
    const index = categories.value.findIndex(c => c.id === id)
    if (index !== -1) {
      categories.value[index] = updated
    }
    editingId.value = null
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to update category.'
  } finally {
    isSaving.value = false
  }
}

async function handleDelete(id: string, name: string) {
  if (!window.confirm(`Delete category "${name}"?`)) return

  errorMessage.value = ''
  try {
    await deleteCategory(id)
    categories.value = categories.value.filter(c => c.id !== id)
  } catch (err: any) {
    errorMessage.value = err.message || 'Failed to delete category.'
  }
}

onMounted(() => {
  loadCategories()
})
</script>

<style scoped>
.category-page {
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

.category-card {
  padding: 0;
  overflow: hidden;
}

.top-controls {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-md);
  padding: var(--space-md);
  border-bottom: 1px solid var(--border-color);
  flex-wrap: wrap;
}

.create-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  min-width: 280px;
}

.name-input {
  flex: 1;
  min-width: 180px;
}

.type-select {
  width: 130px;
}


.table-responsive {
  overflow-x: auto;
}

.category-table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
}

.category-table th {
  background: var(--bg-color);
  color: var(--text-muted);
  font-weight: var(--weight-semibold);
  font-size: var(--text-sm);
  padding: 10px var(--space-md);
  border-bottom: 1px solid var(--border-color);
}

.category-table td {
  padding: 12px var(--space-md);
  border-bottom: 1px solid var(--border-color);
  font-size: var(--text-md);
  vertical-align: middle;
}

.category-table tbody tr:last-child td {
  border-bottom: none;
}

.category-table tbody tr:hover {
  background: var(--bg-color);
}

.category-title {
  font-weight: var(--weight-semibold);
  color: var(--text-main);
}

.inline-input {
  max-width: 240px;
  padding: 5px 8px;
}

.badge {
  display: inline-block;
  padding: 2px 8px;
  font-size: var(--text-sm);
  font-weight: var(--weight-semibold);
  border-radius: var(--radius-sm);
  text-transform: capitalize;
}

.badge.expense {
  background: var(--danger-surface);
  color: var(--danger-strong);
}

.badge.income {
  background: var(--success-surface);
  color: var(--success-strong);
}

.source-label,
.locked-label {
  color: var(--text-muted);
  font-size: var(--text-base);
}

.actions-header,
.actions-cell {
  text-align: right;
  white-space: nowrap;
}

.actions-cell .btn-link + .btn-link {
  margin-left: var(--space-sm);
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


.state-message,
.empty-state {
  padding: 40px 20px;
  text-align: center;
  color: var(--text-muted);
  font-size: var(--text-md);
}

.spinner {
  width: 20px;
  height: 20px;
  border: 2px solid var(--border-color);
  border-top-color: var(--brand-navy);
  border-radius: var(--radius-full);
  margin: 0 auto 8px;
  animation: spin 0.7s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

@media (max-width: 640px) {
  .create-bar {
    flex-direction: column;
    align-items: stretch;
  }

  .type-select {
    width: 100%;
  }
}
</style>
