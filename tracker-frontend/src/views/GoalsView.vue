<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import GoalPlanner from '../components/GoalPlanner.vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { useAlertsStore } from '../stores/alerts'

import { ApiError } from '../services/apiClient'
import { getGoals, createGoal as saveGoal, contributeToGoal, type Goal } from '../services/goalService'

const router = useRouter()
const auth = useAuthStore()
const alerts = useAlertsStore()
const goals = ref<Goal[]>([])
const loading = ref(true)
const loadError = ref('')
const createError = ref('')
const success = ref('')
const creating = ref(false)
const form = reactive({ name: '', targetAmount: '', targetDate: '' })
const amounts = reactive<Record<string, string>>({})
const errors = reactive<Record<string, string>>({})
const pending = reactive(new Set<string>())
const completedCount = computed(() => goals.value.filter(goal => goal.status === 'completed').length)
const today = () => {
  const date = new Date()
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}
const money = (amount: number) => amount.toLocaleString('en-AU', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
const dateLabel = (date: string) => new Date(`${date}T00:00:00`).toLocaleDateString('en-AU', { day: 'numeric', month: 'short', year: 'numeric' })
async function errorMessage(error: unknown): Promise<string> {
  if (error instanceof ApiError && error.status === 401) {
    auth.clearUser()
    await router.push({ path: '/login', query: { redirect: '/goals' } })
    return 'Your session expired. Please sign in again.'
  }
  return error instanceof Error ? error.message : 'Something went wrong. Please try again.'
}

async function loadGoals() {
  loading.value = true
  loadError.value = ''
  try { goals.value = await getGoals() }
  catch (error) { loadError.value = await errorMessage(error) }
  finally { loading.value = false }
}

async function createGoal() {
  if (creating.value) return
  createError.value = ''
  success.value = ''
  if (!form.name.trim()) { createError.value = 'Goal name is required.'; return }
  creating.value = true
  try {
    const goal = await saveGoal({ ...form, name: form.name.trim() })
    goals.value.unshift(goal)
    form.name = ''; form.targetAmount = ''; form.targetDate = ''
    success.value = `Goal “${goal.name}” created.`
  } catch (error) { createError.value = await errorMessage(error) }
  finally { creating.value = false }
}

async function contribute(goal: Goal) {
  if (pending.has(goal.id)) return
  pending.add(goal.id)
  errors[goal.id] = ''
  success.value = ''
  try {
    const updated = await contributeToGoal(goal.id, { amount: amounts[goal.id] ?? '' })
    goals.value = goals.value.map(item => item.id === goal.id ? updated : item)
    amounts[goal.id] = ''
    success.value = updated.status === 'completed'
      ? `Congratulations! You reached your “${updated.name}” goal.`
      : `Contribution added to “${updated.name}”.`
    await alerts.fetchAlerts({ silent: true })
  } catch (error) { errors[goal.id] = await errorMessage(error) }
  finally { pending.delete(goal.id) }
}

onMounted(loadGoals)
</script>

<template>
  <main class="goals-page">
    <header class="page-header">
      <div><h1>Savings goals</h1>
        <p>Set a target and build your savings, one contribution at a time.</p></div>
      <span v-if="!loading && !loadError" class="summary">{{ completedCount }} of {{ goals.length }} completed</span>
    </header>

    <p v-if="success" class="notice success" role="status">{{ success }}</p>

    <section class="card-surface create-panel" aria-labelledby="create-heading">
      <h2 id="create-heading">Add a goal</h2>
      <form class="create-form" @submit.prevent="createGoal">
        <fieldset :disabled="creating">
          <label>Goal name<input v-model="form.name" class="input-text" required maxlength="100" placeholder="e.g. Emergency fund" autocomplete="off" /></label>
          <label>Target amount<input v-model="form.targetAmount" class="input-text" type="number" required min="0.01" max="999999999999.99" step="0.01" placeholder="5,000.00" /></label>
          <label>Target date<input v-model="form.targetDate" class="input-text" type="date" required :min="today()" /></label>
          <button class="btn-primary btn-lg" type="submit">{{ creating ? 'Creating…' : 'Create goal' }}</button>
        </fieldset>
        <p v-if="createError" class="notice error" role="alert">{{ createError }}</p>
      </form>
    </section>

    <section aria-labelledby="goals-heading" :aria-busy="loading">
      <h2 id="goals-heading">Your goals</h2>
      <p v-if="loading" class="card-surface">Loading your goals…</p>
      <div v-else-if="loadError" class="notice error" role="alert">{{ loadError }} <button class="btn-secondary btn-sm" @click="loadGoals">Try again</button></div>
      <div v-else-if="goals.length === 0" class="card-surface empty-state"><h3>What are you saving for?</h3><p>Create your first goal above to start tracking your progress.</p></div>
      <div v-else class="goal-grid">
        <article v-for="goal in goals" :key="goal.id" class="card-surface goal-card">
          <div class="goal-heading"><h3>{{ goal.name }}</h3><span class="badge" :class="{ complete: goal.status === 'completed' }">{{ goal.status === 'completed' ? 'Completed' : goal.status === 'failed' ? 'Failed' : 'In progress' }}</span></div>
          <p class="amount"><strong>{{ money(goal.currentAmount) }}</strong><span> of {{ money(goal.targetAmount) }}</span></p>
          <progress :value="Math.min(Number(goal.progressPercent), 100)" max="100" :aria-label="`${goal.name} progress`"></progress>
          <div class="progress-meta"><span>{{ goal.progressPercent }}% saved</span><span>Target: {{ dateLabel(goal.targetDate) }}</span></div>
          <p v-if="goal.status === 'in_progress' && goal.targetDate < today()" class="overdue">Target date passed — you can keep saving.</p>
          <p v-if="goal.status === 'completed'" class="completion">Goal reached. Well done!</p>
          <form v-else-if="goal.status === 'in_progress'" class="contribution-form" @submit.prevent="contribute(goal)">
            <label :for="`amount-${goal.id}`">Add a contribution</label>
            <div class="contribution-row"><input :id="`amount-${goal.id}`" v-model="amounts[goal.id]" class="input-text" type="number" required min="0.01" max="999999999999.99" step="0.01" placeholder="0.00" :disabled="pending.has(goal.id)" /><button class="btn-primary btn-lg" type="submit" :disabled="pending.has(goal.id)">{{ pending.has(goal.id) ? 'Adding…' : 'Add savings' }}</button></div>
            <p v-if="errors[goal.id]" class="notice error" role="alert">{{ errors[goal.id] }}</p>
          </form>
          <RouterLink :to="{ path: '/assistant', query: { goalId: goal.id } }" class="ask-link">Ask Budgies about this goal →</RouterLink>
          <GoalPlanner v-if="goal.status === 'in_progress'" :goal="goal" />
        </article>
      </div>
    </section>
  </main>
</template>

<style scoped>
.goals-page { max-width: 1280px; margin: 0 auto; padding: var(--space-xl); }
.page-header, .goal-heading, .progress-meta { display: flex; align-items: center; justify-content: space-between; gap: var(--space-sm); }
h1 { font-size: var(--text-2xl); font-weight: var(--weight-bold); margin: var(--space-xs) 0; }
h2 { font-size: var(--text-xl); margin: 0 0 var(--space-md); }
h3 { font-size: var(--text-lg); margin: 0; overflow-wrap: anywhere; }
p { line-height: 1.6; }
.page-header p, .progress-meta, .amount span, .empty-state p { color: var(--text-muted); }
.summary, .badge { background: var(--bg-color); border: 1px solid var(--border-color); border-radius: var(--radius-full); padding: 4px 10px; font-size: var(--text-sm); white-space: nowrap; }
.create-panel { margin: var(--space-lg) 0 var(--space-xl); }
fieldset { border: 0; padding: 0; margin: 0; display: grid; grid-template-columns: 1.4fr 1fr 1fr auto; gap: var(--space-sm); align-items: end; min-width: 0; }
label { display: flex; flex-direction: column; gap: 6px; font-size: var(--text-sm); font-weight: var(--weight-semibold); color: var(--text-muted); min-width: 0; }
.goal-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--space-md); }
.goal-heading { align-items: flex-start; }
.amount { margin: var(--space-lg) 0 var(--space-sm); }
.amount strong { font-size: var(--text-3xl); font-weight: var(--weight-bold); font-variant-numeric: tabular-nums; }
progress { width: 100%; height: 8px; appearance: none; border: 0; border-radius: var(--radius-full); overflow: hidden; background: var(--bg-color); }
progress::-webkit-progress-bar { background: var(--bg-color); }
progress::-webkit-progress-value { background: var(--primary); border-radius: var(--radius-full); }
progress::-moz-progress-bar { background: var(--primary); }
.progress-meta { margin-top: var(--space-xs); font-size: var(--text-sm); flex-wrap: wrap; }
.contribution-form { margin-top: var(--space-lg); }
.contribution-row { display: flex; gap: var(--space-xs); margin-top: var(--space-xs); }
.contribution-row .input-text { flex: 1; min-width: 0; }
.notice { padding: var(--space-sm); border-radius: var(--radius-md); font-size: var(--text-md); }
.success, .complete, .completion { color: var(--success-strong); background: var(--success-surface); }
.error { color: var(--danger-strong); background: var(--danger-surface); border: 1px solid var(--danger-border); }
.overdue { color: var(--text-muted); font-size: var(--text-sm); }
.completion { margin-bottom: 0; }
.empty-state { text-align: center; padding: var(--space-xl) var(--space-lg); }
.ask-link { display: inline-block; margin-top: var(--space-md); color: var(--text-main); font-size: var(--text-md); font-weight: var(--weight-semibold); }
@media (max-width: 1000px) { fieldset { grid-template-columns: 1fr 1fr; } }
@media (max-width: 700px) { .goals-page { padding: var(--space-md); } .page-header { align-items: flex-start; flex-direction: column; } .goal-grid, fieldset { grid-template-columns: 1fr; } .goal-heading { flex-wrap: wrap; } }
</style>
