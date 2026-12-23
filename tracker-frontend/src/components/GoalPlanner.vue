<script setup lang="ts">
import { onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ApiError } from '../services/apiClient'
import { generateGoalPlan, type Goal, type GoalPlan } from '../services/goalService'
import { useAuthStore } from '../stores/auth'

const props = defineProps<{ goal: Goal }>()
const router = useRouter()
const auth = useAuthStore()
const expanded = ref(false)
const currency = ref('AUD')
const preferences = ref('')
const loading = ref(false)
const error = ref('')
const plan = ref<GoalPlan | null>(null)
let version = 0
const money = (amount: number) => Number(amount).toLocaleString('en-AU', { minimumFractionDigits: 2, maximumFractionDigits: 2 })

// Contributions or input changes invalidate plans and any older response still in flight.
watch(() => [props.goal.currentAmount, props.goal.targetAmount, props.goal.targetDate, currency.value, preferences.value], () => {
  version++
  plan.value = null
  error.value = ''
  loading.value = false
})
onBeforeUnmount(() => { version++ })

async function generate() {
  if (loading.value) return
  const current = ++version
  loading.value = true
  error.value = ''
  plan.value = null
  try {
    const result = await generateGoalPlan(props.goal.id, { currency: currency.value, preferences: preferences.value.trim() })
    if (current === version) plan.value = result
  } catch (caught) {
    if (current !== version) return
    if (caught instanceof ApiError && caught.status === 401) {
      auth.clearUser()
      await router.push({ path: '/login', query: { redirect: '/goals' } })
      return
    }
    error.value = caught instanceof Error ? caught.message : 'Could not generate your plan. Please try again.'
  } finally {
    if (current === version) loading.value = false
  }
}
</script>

<template>
  <section class="planner">
    <button class="btn-ghost btn-sm planner-toggle" type="button" :aria-expanded="expanded" :aria-controls="`planner-${goal.id}`" @click="expanded = !expanded">
      <span aria-hidden="true">✦</span> Help me reach this goal <span class="ai-badge">AI</span>
    </button>
    <div v-if="expanded" :id="`planner-${goal.id}`" class="planner-content">
      <p class="intro">Turn your target into a practical savings plan.</p>
      <form @submit.prevent="generate">
        <fieldset :disabled="loading">
          <label :for="`currency-${goal.id}`">Goal currency
            <input :id="`currency-${goal.id}`" v-model="currency" class="input-text" required pattern="[A-Z]{3}" minlength="3" maxlength="3" placeholder="AUD" title="Enter a three-letter uppercase currency code, such as AUD." />
          </label>
          <p class="hint">Choose the currency your goal uses. Only accounts in this currency are analyzed.</p>
          <label :for="`preferences-${goal.id}`">What should the plan consider? <span class="optional">Optional</span>
            <textarea :id="`preferences-${goal.id}`" v-model="preferences" maxlength="500" rows="3" placeholder="e.g. Keep my grocery spending unchanged." />
          </label>
          <p class="hint">Generating a plan sends your goal figures, category spending totals from the last 90 days, and these preferences to the configured AI provider. Account names and transaction descriptions are excluded.</p>
          <button type="submit" class="btn-primary btn-lg btn-block">{{ loading ? 'Building your plan…' : 'Generate savings plan' }}</button>
        </fieldset>
      </form>
      <p v-if="loading" role="status" class="hint">This may take up to 30 seconds.</p>
      <p v-if="error" class="planner-error" role="alert">{{ error }}</p>
      <div v-if="plan" class="plan-result" aria-live="polite">
        <h4>Your savings pace <span class="calculated">Calculated from your goal</span></h4>
        <div class="plan-numbers">
          <div><strong>{{ plan.facts.currency }} {{ money(plan.facts.remainingAmount) }}</strong><span>remaining</span></div>
          <div v-if="plan.facts.weeklyTarget !== null"><strong>{{ plan.facts.currency }} {{ money(plan.facts.weeklyTarget) }}</strong><span>per week · {{ plan.facts.daysRemaining }} days left</span></div>
          <p v-else class="hint">Your target date is {{ plan.facts.daysRemaining === 0 ? 'today' : 'in the past' }}. Consider a new timeframe.</p>
        </div>
        <h4>AI suggestions</h4>
        <p>{{ plan.advice.summary }}</p>
        <ul><li v-for="(suggestion, index) in plan.advice.suggestions" :key="index">{{ suggestion }}</li></ul>
        <details>
          <summary>Data and assumptions</summary>
          <p>{{ plan.facts.transactionCount }} transactions · {{ plan.facts.periodStart }} to {{ plan.facts.periodEnd }}</p>
          <p>Monthly average recorded income: {{ plan.facts.currency }} {{ money(plan.facts.averageMonthlyIncome) }}<br />Monthly average recorded spending: {{ plan.facts.currency }} {{ money(plan.facts.averageMonthlyExpenses) }}</p>
          <ul><li v-for="(limitation, index) in plan.facts.limitations" :key="`fact-${index}`">{{ limitation }}</li><li v-for="(assumption, index) in plan.advice.assumptions" :key="`ai-${index}`">{{ assumption }}</li></ul>
        </details>
        <p class="hint">AI suggestions may be inaccurate. Review them against your circumstances. This plan does not change your goals or budgets.</p>
      </div>
    </div>
  </section>
</template>

<style scoped>
.planner { margin-top: var(--space-lg); border-top: 1px solid var(--border-color); padding-top: var(--space-sm); }
.planner-toggle { width: 100%; justify-content: flex-start; padding: 0; }
.ai-badge { margin-left: auto; background: var(--bg-color); border: 1px solid var(--border-color); color: var(--text-muted); padding: 2px 6px; border-radius: var(--radius-sm); font-size: var(--text-xs); }
.planner-content { padding-top: 4px; }
.intro { font-weight: var(--weight-semibold); }
fieldset { margin: 0; padding: 0; border: 0; min-width: 0; }
label { display: block; font-size: var(--text-sm); font-weight: var(--weight-semibold); color: var(--text-muted); margin-top: var(--space-sm); }
input, textarea { display: block; width: 100%; box-sizing: border-box; margin-top: 6px; font: inherit; }
input { max-width: 120px; }
.planner-content p { margin: 10px 0; }
textarea { resize: vertical; padding: 10px 12px; border: 1px solid var(--border-strong); border-radius: var(--radius-md); font-size: var(--text-md); background: var(--surface-color); color: var(--text-main); }
.hint, .optional, .calculated { color: var(--text-muted); font-size: var(--text-sm); line-height: 1.6; font-weight: 400; }
.optional { margin-left: 4px; }
.calculated { display: block; }
.planner-error { background: var(--danger-surface); color: var(--danger-strong); border: 1px solid var(--danger-border); border-radius: var(--radius-md); padding: var(--space-sm); font-size: var(--text-md); }
.plan-result { border: 1px solid var(--border-color); border-radius: var(--radius-lg); padding: var(--space-sm); margin-top: var(--space-md); overflow-wrap: anywhere; }
h4 { font-size: var(--text-lg); margin: var(--space-sm) 0; }
.plan-numbers { display: flex; flex-wrap: wrap; gap: var(--space-md); }
.plan-numbers strong, .plan-numbers span { display: block; }
.plan-numbers strong { font-size: var(--text-xl); font-variant-numeric: tabular-nums; }
.plan-numbers span { font-size: var(--text-sm); color: var(--text-muted); margin-top: 4px; }
.plan-result p, li { font-size: var(--text-md); line-height: 1.6; }
ul { padding-left: 20px; }
li + li { margin-top: var(--space-xs); }
summary { cursor: pointer; font-size: var(--text-md); font-weight: var(--weight-semibold); }
details { padding-top: var(--space-sm); border-top: 1px solid var(--border-color); }
</style>
