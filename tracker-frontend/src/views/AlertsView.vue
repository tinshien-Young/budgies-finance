<template>
  <main class="alerts-page">
    <header class="page-header">
      <div>
        <h1>Alerts</h1>
        <p>Keep track of budget limits, bills, spending updates, and savings goals.</p>
      </div>

      <button
        v-if="alertsStore.unreadCount > 0"
        type="button"
        class="btn-primary mark-all-button"
        :disabled="markingAll"
        @click="markAllRead"
      >
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="m4 12 4 4L20 4M12 16l2 2 6-6" />
        </svg>
        {{ markingAll ? 'Marking as read…' : 'Mark all as read' }}
      </button>
    </header>

    <section class="alerts-card" aria-labelledby="alerts-heading">
      <div class="toolbar">
        <div>
          <h2 id="alerts-heading">Your notifications</h2>
          <p>{{ summary }}</p>
        </div>

        <div class="segmented" role="group" aria-label="Filter alerts">
          <button
            type="button"
            class="seg-btn"
            :class="{ active: filter === 'all' }"
            :aria-pressed="filter === 'all'"
            @click="filter = 'all'"
          >
            All
            <span class="seg-count">{{ alertsStore.alerts.length }}</span>
          </button>
          <button
            type="button"
            class="seg-btn"
            :class="{ active: filter === 'unread' }"
            :aria-pressed="filter === 'unread'"
            @click="filter = 'unread'"
          >
            Unread
            <span class="seg-count">{{ alertsStore.unreadCount }}</span>
          </button>
        </div>
      </div>

      <div v-if="alertsStore.error" class="error-banner" role="alert">
        <span>{{ alertsStore.error }}</span>
        <button type="button" class="btn-link-danger" @click="alertsStore.fetchAlerts()">Try again</button>
      </div>

      <div v-if="alertsStore.loading" class="alert-list" aria-label="Loading alerts" aria-busy="true">
        <div v-for="index in 3" :key="index" class="alert-row skeleton-row">
          <span class="skeleton skeleton-icon" />
          <span class="skeleton-copy">
            <span class="skeleton skeleton-line wide" />
            <span class="skeleton skeleton-line" />
          </span>
        </div>
      </div>

      <div v-else-if="filteredAlerts.length === 0 && !alertsStore.error" class="empty-state">
        <span class="empty-icon" aria-hidden="true">
          <IconBell />
        </span>
        <h3>{{ filter === 'unread' ? "You're all caught up" : 'No alerts yet' }}</h3>
        <p>
          {{ filter === 'unread'
            ? 'You have no unread alerts.'
            : 'Important budget and goal updates will appear here.' }}
        </p>
        <button v-if="filter === 'unread' && alertsStore.alerts.length" type="button" class="btn-secondary btn-sm" @click="filter = 'all'">
          View all alerts
        </button>
      </div>

      <ul v-else-if="filteredAlerts.length > 0" class="alert-list" aria-live="polite">
        <li
          v-for="alert in filteredAlerts"
          :key="alert.id"
          :class="['alert-row', { unread: !alert.read }]"
        >
          <span :class="['type-icon', alert.type]" aria-hidden="true">
            <svg v-if="alert.type === 'goal_completed'" viewBox="0 0 24 24">
              <path d="M12 3v18M5 8h11.5a3.5 3.5 0 0 1 0 7H7.5a3.5 3.5 0 0 1 0-7H19" />
            </svg>
            <svg v-else-if="alert.type === 'bill_due'" viewBox="0 0 24 24">
              <path d="M7 3v3m10-3v3M4 9h16M5 5h14a1 1 0 0 1 1 1v14H4V6a1 1 0 0 1 1-1Z" />
              <path d="M12 12v3m0 2h.01" />
            </svg>
            <svg v-else-if="alert.type === 'underspending'" viewBox="0 0 24 24">
              <path d="m4 7 6 6 4-4 6 6M20 10v5h-5" />
            </svg>
            <svg v-else viewBox="0 0 24 24">
              <path d="M12 3 2.5 20h19L12 3Z" />
              <path d="M12 9v5m0 3h.01" />
            </svg>
          </span>

          <div class="alert-copy">
            <div class="alert-meta">
              <span class="alert-type">{{ typeLabel(alert.type) }}</span>
              <span aria-hidden="true">&middot;</span>
              <time :datetime="alert.triggeredAt" :title="absoluteTime(alert.triggeredAt)">
                {{ relativeTime(alert.triggeredAt) }}
              </time>
            </div>
            <p>{{ alert.message }}</p>
          </div>

          <div class="alert-actions">
            <span v-if="!alert.read" class="unread-dot"><span class="visually-hidden">Unread</span></span>
            <button
              v-if="!alert.read"
              type="button"
              class="btn-ghost btn-sm mark-read-button"
              :disabled="alertsStore.isMarking(alert.id)"
              @click="alertsStore.markAsRead(alert.id).catch(() => undefined)"
            >
              {{ alertsStore.isMarking(alert.id) ? 'Marking…' : 'Mark as read' }}
            </button>
            <span v-else class="read-label">Read</span>
          </div>
        </li>
      </ul>
    </section>
  </main>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import IconBell from '../components/icons/IconBell.vue'
import { useAlertsStore, type AlertType } from '../stores/alerts'

const alertsStore = useAlertsStore()
const filter = ref<'all' | 'unread'>('all')
const markingAll = ref(false)

const filteredAlerts = computed(() => filter.value === 'unread'
  ? alertsStore.alerts.filter((alert) => !alert.read)
  : alertsStore.alerts,
)

const summary = computed(() => {
  if (alertsStore.loading) return 'Checking for updates…'
  if (alertsStore.error && alertsStore.alerts.length === 0) return "We couldn't check for updates."
  if (alertsStore.unreadCount === 0) return 'You are all caught up.'
  return `${alertsStore.unreadCount} unread ${alertsStore.unreadCount === 1 ? 'alert' : 'alerts'}`
})

const typeLabels: Record<AlertType, string> = {
  overlimit: 'Budget limit',
  goal_completed: 'Goal completed',
  underspending: 'Spending update',
  bill_due: 'Bill due',
}

function typeLabel(type: AlertType) {
  return typeLabels[type] ?? 'Update'
}

const relativeFormatter = new Intl.RelativeTimeFormat(undefined, { numeric: 'auto' })
const absoluteFormatter = new Intl.DateTimeFormat(undefined, {
  dateStyle: 'medium',
  timeStyle: 'short',
})

function relativeTime(value: string) {
  const timestamp = new Date(value).getTime()
  if (Number.isNaN(timestamp)) return 'Recently'

  const seconds = Math.round((timestamp - Date.now()) / 1000)
  const intervals: Array<[Intl.RelativeTimeFormatUnit, number]> = [
    ['year', 31_536_000],
    ['month', 2_592_000],
    ['week', 604_800],
    ['day', 86_400],
    ['hour', 3_600],
    ['minute', 60],
  ]

  for (const [unit, size] of intervals) {
    if (Math.abs(seconds) >= size) return relativeFormatter.format(Math.round(seconds / size), unit)
  }
  return relativeFormatter.format(seconds, 'second')
}

function absoluteTime(value: string) {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : absoluteFormatter.format(date)
}

async function markAllRead() {
  markingAll.value = true
  try {
    await alertsStore.markAllAsRead()
  } finally {
    markingAll.value = false
  }
}

onMounted(() => alertsStore.fetchAlerts())
</script>

<style scoped>
.alerts-page {
  min-height: 100vh;
  min-height: 100dvh;
  padding: var(--space-xl) clamp(var(--space-md), 4vw, 48px);
  background: var(--bg-color);
}

.page-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-lg);
  max-width: 1040px;
  margin: 0 auto var(--space-lg);
}

.page-header h1 {
  color: var(--text-main);
  font-size: var(--text-2xl);
  font-weight: var(--weight-bold);
  line-height: 1.2;
}

.page-header p {
  max-width: 620px;
  margin-top: 6px;
  color: var(--text-muted);
}

.mark-all-button {
  flex-shrink: 0;
}

.mark-all-button svg { fill: none; stroke: currentColor; stroke-width: 2; }

.alerts-card {
  max-width: 1040px;
  margin: 0 auto;
  overflow: hidden;
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-md);
  padding: var(--space-md) var(--space-lg);
  border-bottom: 1px solid var(--border-color);
}

.toolbar h2 { color: var(--text-main); font-size: var(--text-lg); }
.toolbar p { color: var(--text-muted); font-size: var(--text-md); }

.alert-list { list-style: none; }

.alert-row {
  position: relative;
  display: grid;
  grid-template-columns: 24px minmax(0, 1fr) auto;
  align-items: center;
  gap: var(--space-sm);
  min-height: 72px;
  padding: var(--space-sm) var(--space-lg);
  border-bottom: 1px solid var(--border-color);
}

.alert-row:last-child { border-bottom: none; }
.alert-row.unread { background: var(--selected-surface); }

.type-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  color: var(--text-muted);
}

.type-icon svg { width: 20px; height: 20px; fill: none; stroke: currentColor; stroke-width: 1.8; stroke-linecap: round; stroke-linejoin: round; }
.type-icon.overlimit { color: var(--danger-strong); }
.type-icon.goal_completed { color: var(--success-strong); }
.type-icon.bill_due { color: var(--warning); }

.empty-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  color: var(--text-muted);
}

.alert-copy { min-width: 0; }
.alert-copy p { color: var(--text-main); font-size: var(--text-md); font-weight: var(--weight-medium); line-height: 1.45; }
.alert-row:not(.unread) .alert-copy p { color: var(--text-muted); }

.alert-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 7px;
  margin-bottom: 3px;
  color: var(--text-muted);
  font-size: var(--text-sm);
}

.alert-type { color: var(--text-main); font-weight: var(--weight-semibold); }

.alert-actions { display: flex; align-items: center; gap: var(--space-sm); }
.unread-dot { width: 8px; height: 8px; flex-shrink: 0; background: var(--primary); border-radius: var(--radius-full); }
.read-label { padding-right: 4px; color: var(--text-muted); font-size: var(--text-sm); }

.error-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
  margin: var(--space-md) var(--space-lg);
  padding: 10px 12px;
  color: var(--danger-strong);
  background: var(--danger-surface);
  border: 1px solid var(--danger-border);
  border-radius: var(--radius-md);
  font-size: var(--text-md);
}

.empty-state { padding: 64px var(--space-lg); text-align: center; }
.empty-icon { margin-bottom: var(--space-sm); }
.empty-icon :deep(svg) { width: 24px; height: 24px; }
.empty-state h3 { color: var(--text-main); font-size: var(--text-lg); }
.empty-state p { margin-top: 4px; color: var(--text-muted); }
.empty-state .btn-secondary { margin-top: var(--space-md); }

.skeleton-row { grid-template-columns: 24px minmax(0, 1fr); }
.skeleton { display: block; background: var(--selected-surface); }
.skeleton-icon { width: 24px; height: 24px; border-radius: var(--radius-sm); }
.skeleton-copy { display: flex; flex-direction: column; gap: 10px; }
.skeleton-line { width: 55%; height: 11px; border-radius: var(--radius-sm); }
.skeleton-line.wide { width: 85%; height: 14px; }

.visually-hidden { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }

@media (max-width: 700px) {
  .alerts-page { min-height: calc(100dvh - var(--nav-height)); padding: var(--space-lg) var(--space-md); }
  .page-header { align-items: flex-start; flex-direction: column; }
  .toolbar { align-items: flex-start; flex-direction: column; padding-inline: var(--space-md); }
  .segmented { width: 100%; }
  .seg-btn { flex: 1; }
  .alert-row { grid-template-columns: 24px minmax(0, 1fr); gap: var(--space-sm); padding: var(--space-md); }
  .alert-actions { grid-column: 2; justify-content: flex-start; }
  .read-label { display: none; }
  .error-banner { margin-inline: var(--space-md); }
}
</style>
