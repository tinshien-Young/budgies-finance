<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiError } from '../services/apiClient'
import { askAssistant, type AssistantReply, type AssistantTurn } from '../services/assistantService'
import { useAuthStore } from '../stores/auth'

interface Exchange { question: string; reply: AssistantReply }
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const currency = ref('AUD')
const question = ref('')
const exchanges = ref<Exchange[]>([])
const pending = ref(false)
const error = ref('')
const transcript = ref<HTMLElement | null>(null)
let contextVersion = 0
const goalId = computed(() => typeof route.query.goalId === 'string' ? route.query.goalId : undefined)
const budgetId = computed(() => typeof route.query.budgetId === 'string' ? route.query.budgetId : undefined)
const contextLabel = computed(() => goalId.value ? 'Selected savings goal' : budgetId.value ? 'Selected budget' : 'All recent goals and budgets')
const prompts = computed(() => goalId.value
  ? ['How much do I still need for this goal?', 'What could I review in my budget to support this goal?']
  : budgetId.value
    ? ['Which limits are close to being exceeded?', 'Suggest category limits for review based on my spending.']
    : ['How are my goals progressing?', 'Suggest budget limits for review based on recent spending.'])

watch(() => [goalId.value, budgetId.value, currency.value], () => {
  contextVersion++
  pending.value = false
  exchanges.value = []
  error.value = ''
})

async function send() {
  const text = question.value.trim()
  if (!text || pending.value) return
  const currentVersion = ++contextVersion
  error.value = ''
  pending.value = true
  const history: AssistantTurn[] = exchanges.value.flatMap(item => [
    { role: 'user' as const, content: item.question },
    { role: 'assistant' as const, content: [item.reply.title, item.reply.answer,
      ...item.reply.highlights.map(highlight => `${highlight.label}: ${highlight.detail}`)]
      .join('\n').slice(0, 1000) },
  ]).slice(-6)
  try {
    const reply = await askAssistant({ question: text, currency: currency.value, goalId: goalId.value,
      budgetId: budgetId.value, history })
    if (currentVersion !== contextVersion) return
    exchanges.value.push({ question: text, reply })
    question.value = ''
    await nextTick()
    transcript.value?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  } catch (caught) {
    if (currentVersion !== contextVersion) return
    if (caught instanceof ApiError && caught.status === 401) {
      auth.clearUser()
      await router.push({ path: '/login', query: { redirect: route.fullPath } })
      return
    }
    error.value = caught instanceof Error ? caught.message : 'Could not get an answer. Please try again.'
  } finally { if (currentVersion === contextVersion) pending.value = false }
}
</script>

<template>
  <main class="assistant-page">
    <header class="page-header">
      <h1>Ask Budgies</h1>
      <p>Ask about your goals, budget limits, and recorded spending. Suggestions are for review.</p>
    </header>

    <section class="card-surface assistant-card" aria-label="Ask Budgies conversation">
      <div class="context-bar">
        <span class="context-pill">{{ contextLabel }}</span>
        <label for="chat-currency">Account currency</label>
        <input id="chat-currency" v-model="currency" class="input-text" :disabled="pending" @input="currency = currency.toUpperCase()" required pattern="[A-Z]{3}" minlength="3" maxlength="3" title="Three-letter uppercase currency code" aria-describedby="currency-note" />
      </div>
      <p id="currency-note" class="context-note">Spending comes only from accounts in this currency. Goals and budgets have no saved currency, so check their amounts before comparing them.</p>

      <div v-if="exchanges.length === 0" class="welcome">
        <h2>What would you like to know?</h2>
        <p>Start with a question, or choose one below.</p>
        <div class="prompt-list"><button v-for="prompt in prompts" :key="prompt" type="button" class="btn-secondary prompt-button" @click="question = prompt">{{ prompt }}</button></div>
      </div>

      <div v-else ref="transcript" class="transcript" aria-live="polite">
        <div v-for="(exchange, index) in exchanges" :key="index" class="exchange">
          <div class="user-bubble"><span class="speaker">You</span><p>{{ exchange.question }}</p></div>
          <div class="ai-bubble">
            <span class="speaker">Ask Budgies · AI</span>
            <h3 class="reply-title">{{ exchange.reply.title }}</h3>
            <p class="reply-answer">{{ exchange.reply.answer }}</p>
            <ul v-if="exchange.reply.highlights.length" class="highlight-list">
              <li v-for="(highlight, highlightIndex) in exchange.reply.highlights" :key="highlightIndex" class="highlight-card">
                <strong>{{ highlight.label }}</strong>
                <span>{{ highlight.detail }}</span>
              </li>
            </ul>
            <div v-if="exchange.reply.suggestions.length" class="reply-section"><h4>Ideas to review</h4><ul><li v-for="(idea, ideaIndex) in exchange.reply.suggestions" :key="ideaIndex">{{ idea }}</li></ul></div>
            <details v-if="exchange.reply.assumptions.length"><summary>Assumptions and missing information</summary><ul><li v-for="(assumption, assumptionIndex) in exchange.reply.assumptions" :key="assumptionIndex">{{ assumption }}</li></ul></details>
          </div>
        </div>
      </div>

      <p v-if="pending" class="pending" role="status">Thinking… A provider retry may take up to a minute.</p>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <form class="composer" @submit.prevent="send">
        <label for="assistant-question" class="visually-hidden">Your question</label>
        <textarea id="assistant-question" v-model="question" rows="3" maxlength="500" required :disabled="pending" placeholder="Ask about a goal, budget, or recent spending…" @keydown.meta.enter.prevent="send" @keydown.ctrl.enter.prevent="send" />
        <button class="btn-primary btn-lg" type="submit" :disabled="pending || !question.trim() || !/^[A-Z]{3}$/.test(currency)">{{ pending ? 'Asking…' : 'Ask Budgies' }}</button>
      </form>
      <p class="disclosure">Each question sends your question, up to three recent exchanges, goal and budget summaries, and category totals to the configured AI provider. Transaction descriptions and account names are excluded. The assistant cannot change your data. A 10-second pause applies between questions.</p>
    </section>
  </main>
</template>

<style scoped>
.visually-hidden { position: absolute; width: 1px; height: 1px; padding: 0; margin: -1px; overflow: hidden; clip: rect(0, 0, 0, 0); white-space: nowrap; border: 0; }
.assistant-page { max-width: 920px; margin: 0 auto; padding: var(--space-xl); }
.page-header { margin-bottom: var(--space-lg); }
h1 { margin: var(--space-xs) 0; font-size: var(--text-2xl); font-weight: var(--weight-bold); }
p { line-height: 1.6; }
.page-header p, .context-note, .disclosure, .welcome p { color: var(--text-muted); }
.assistant-card { max-width: 100%; }
.context-bar { display: flex; align-items: center; gap: var(--space-sm); flex-wrap: wrap; }
.context-pill { padding: 4px 10px; border-radius: var(--radius-full); background: var(--bg-color); border: 1px solid var(--border-color); font-size: var(--text-sm); font-weight: var(--weight-semibold); margin-right: auto; }
.context-bar label { font-size: var(--text-sm); font-weight: var(--weight-semibold); color: var(--text-muted); }
.context-bar .input-text { width: 80px; }
.context-note, .disclosure { font-size: var(--text-sm); }
.welcome { padding: var(--space-xl) 0; }
h2 { margin: 0 0 4px; font-size: var(--text-xl); }
.prompt-list { display: flex; flex-wrap: wrap; gap: var(--space-xs); margin-top: var(--space-md); }
.prompt-button { height: auto; min-height: var(--control-h-lg); padding: 10px 14px; white-space: normal; text-align: left; }
.exchange { display: grid; gap: var(--space-sm); margin: var(--space-md) 0; }
.user-bubble, .ai-bubble { padding: var(--space-sm) var(--space-md); border-radius: var(--radius-lg); overflow-wrap: anywhere; }
.user-bubble { justify-self: end; background: var(--bg-color); max-width: 85%; }
.ai-bubble { background: var(--success-surface); border: 1px solid var(--success-border); }
.speaker { font-weight: var(--weight-semibold); font-size: var(--text-sm); color: var(--text-muted); }
.exchange p { margin: 6px 0; }
.reply-title { margin: 10px 0 6px; font-size: var(--text-xl); line-height: 1.3; }
.reply-answer { max-width: 70ch; }
.highlight-list { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: var(--space-xs); margin: var(--space-md) 0 0; padding: 0; list-style: none; }
.highlight-card { display: flex; flex-direction: column; gap: 6px; padding: var(--space-sm); border: 1px solid var(--border-color); border-radius: var(--radius-md); background: var(--surface-color); }
.highlight-card strong { font-size: var(--text-md); }
.highlight-card span { color: var(--text-muted); font-size: var(--text-md); line-height: 1.5; white-space: pre-line; }
.reply-section, details { margin-top: var(--space-sm); }
.reply-section h4 { margin: 0; font-size: var(--text-md); }
ul { margin: var(--space-xs) 0 0; padding-left: 20px; }
li + li { margin-top: 6px; }
summary { cursor: pointer; font-weight: var(--weight-semibold); font-size: var(--text-md); }
.composer { border-top: 1px solid var(--border-color); padding-top: var(--space-md); display: flex; gap: var(--space-sm); align-items: flex-end; }
textarea { resize: vertical; min-height: 80px; width: 100%; min-width: 0; padding: var(--space-sm); border: 1px solid var(--border-strong); border-radius: var(--radius-md); font: inherit; font-size: var(--text-md); background: var(--surface-color); color: var(--text-main); }
.error { background: var(--danger-surface); color: var(--danger-strong); border: 1px solid var(--danger-border); border-radius: var(--radius-md); padding: 10px var(--space-sm); }
.pending { color: var(--text-muted); }
@media (max-width: 650px) { .assistant-page { padding: var(--space-md); } .composer { flex-direction: column; align-items: stretch; } .user-bubble { max-width: 100%; } .highlight-list { grid-template-columns: 1fr; } }
</style>
