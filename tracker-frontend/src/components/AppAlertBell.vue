<template>
  <div ref="root" class="alert-bell" :class="`is-${variant}`">
    <button
      type="button"
      class="bell-button"
      :aria-label="buttonLabel"
      :aria-expanded="open"
      :aria-controls="panelId"
      @click="togglePanel"
    >
      <IconBell />
      <span v-if="variant === 'rail'" class="bell-label">Notifications</span>
      <span v-if="alerts.unreadCount" class="bell-badge" aria-hidden="true">
        {{ alerts.unreadCount > 99 ? '99+' : alerts.unreadCount }}
      </span>
    </button>

    <section
      v-if="open"
      :id="panelId"
      class="alert-panel"
      role="dialog"
      aria-modal="false"
      :aria-labelledby="headingId"
    >
      <header class="panel-header">
        <div>
          <h2 :id="headingId">Notifications</h2>
          <p>{{ alertSummary }}</p>
        </div>
        <button
          v-if="alerts.unreadCount"
          type="button"
          class="mark-all"
          :disabled="markingAll"
          @click="markAllRead"
        >
          {{ markingAll ? 'Marking…' : 'Mark all read' }}
        </button>
      </header>

      <div v-if="alerts.loading && !alerts.loaded" class="panel-state" aria-busy="true">
        Loading notifications…
      </div>

      <div v-else-if="alerts.error && alerts.alerts.length === 0" class="panel-state error" role="alert">
        <span>{{ alerts.error }}</span>
        <button type="button" @click="alerts.fetchAlerts()">Try again</button>
      </div>

      <div v-else-if="recentAlerts.length === 0" class="panel-state empty">
        <span class="empty-bell" aria-hidden="true"><IconBell /></span>
        <strong>You're all caught up</strong>
        <span>New budget and goal updates will appear here.</span>
      </div>

      <ul v-else class="recent-alerts">
        <li v-for="alert in recentAlerts" :key="alert.id" :class="{ unread: !alert.read }">
          <span :class="['status-dot', alert.type]" aria-hidden="true"></span>
          <div class="alert-content">
            <p>{{ alert.message }}</p>
            <time :datetime="alert.triggeredAt">{{ relativeTime(alert.triggeredAt) }}</time>
          </div>
          <button
            v-if="!alert.read"
            type="button"
            class="read-button"
            :disabled="alerts.isMarking(alert.id)"
            aria-label="Mark alert as read"
            title="Mark as read"
            @click="alerts.markAsRead(alert.id).catch(() => undefined)"
          >
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 12 4 4L19 6" /></svg>
          </button>
        </li>
      </ul>

      <footer class="panel-footer">
        <RouterLink to="/alerts" @click="open = false">
          View all alerts <span aria-hidden="true">&rarr;</span>
        </RouterLink>
      </footer>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useId } from 'vue'
import { RouterLink } from 'vue-router'
import { useAlertsStore } from '../stores/alerts'
import IconBell from './icons/IconBell.vue'

// 'bar' = icon button in a horizontal bar; 'rail' = full-width row in the left sidebar.
const { variant = 'bar' } = defineProps<{ variant?: 'bar' | 'rail' }>()

const alerts = useAlertsStore()
const open = ref(false)
const markingAll = ref(false)
const root = ref<HTMLElement | null>(null)
const instanceId = useId()
const panelId = `alert-panel-${instanceId}`
const headingId = `alert-heading-${instanceId}`

const recentAlerts = computed(() => alerts.alerts.slice(0, 5))
const buttonLabel = computed(() => alerts.unreadCount
  ? `Notifications, ${alerts.unreadCount} unread`
  : 'Notifications',
)
const alertSummary = computed(() => alerts.unreadCount
  ? `${alerts.unreadCount} unread ${alerts.unreadCount === 1 ? 'alert' : 'alerts'}`
  : 'No unread alerts',
)

const relativeFormatter = new Intl.RelativeTimeFormat(undefined, { numeric: 'auto' })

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

function togglePanel() {
  open.value = !open.value
  if (open.value) alerts.fetchAlerts({ silent: alerts.loaded })
}

async function markAllRead() {
  markingAll.value = true
  try {
    await alerts.markAllAsRead()
  } finally {
    markingAll.value = false
  }
}

function handleDocumentClick(event: MouseEvent) {
  if (open.value && root.value && !root.value.contains(event.target as Node)) open.value = false
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') open.value = false
}

onMounted(() => {
  if (!alerts.loaded) alerts.fetchAlerts({ silent: true })
  document.addEventListener('click', handleDocumentClick)
  document.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', handleDocumentClick)
  document.removeEventListener('keydown', handleKeydown)
})
</script>

<style scoped>
.alert-bell { position: relative; }
.bell-button {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  color: var(--accent);
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-full);
  box-shadow: var(--shadow-card);
  cursor: pointer;
  transition: background var(--transition-fast), transform var(--transition-fast);
}
.bell-button:hover { background: var(--hover-subtle); }
.bell-button :deep(svg) { width: 21px; height: 21px; flex-shrink: 0; }

/* Sidebar row: matches .nav-item so it reads as part of the rail */
.is-rail .bell-button {
  width: 100%;
  height: auto;
  justify-content: flex-start;
  gap: 12px;
  padding: 9px 12px;
  color: var(--text-muted);
  background: transparent;
  border-color: transparent;
  border-radius: var(--radius-md);
  font: inherit;
  font-size: var(--text-md);
  font-weight: var(--weight-semibold);
}
.is-rail .bell-button:hover { color: var(--text-main); background: var(--hover-subtle); }
.is-rail .bell-button :deep(svg) { width: 19px; height: 19px; }
.bell-label { white-space: nowrap; }

/* A count belongs on a queue that needs action, so it sits inline with the label */
.is-rail .bell-badge {
  position: static;
  margin-left: auto;
  border: none;
}
.bell-badge {
  position: absolute;
  top: -5px;
  right: -6px;
  min-width: 20px;
  height: 20px;
  padding: 0 5px;
  color: var(--primary-contrast);
  background: var(--primary);
  border: 2px solid var(--surface-color);
  border-radius: var(--radius-full);
  font-size: var(--text-xs);
  font-weight: var(--weight-bold);
  line-height: 16px;
}
.alert-panel {
  position: absolute;
  top: calc(100% + 10px);
  right: 0;
  width: min(390px, calc(100vw - 24px));
  overflow: hidden;
  color: var(--text-main);
  background: var(--surface-color);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-overlay);
}

/* From the left rail the panel opens beside the sidebar, clear of the nav */
.is-rail .alert-panel {
  top: auto;
  right: auto;
  bottom: 0;
  left: calc(100% + 10px);
}
.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
  padding: 16px 18px;
  border-bottom: 1px solid var(--border-color);
}
.panel-header h2 { color: var(--accent); font-size: var(--text-lg); }
.panel-header p { color: var(--text-muted); font-size: var(--text-sm); }
.mark-all,
.panel-state button {
  padding: 6px 8px;
  color: var(--accent);
  background: transparent;
  border: none;
  border-radius: var(--radius-sm);
  cursor: pointer;
  font: inherit;
  font-size: var(--text-sm);
  font-weight: var(--weight-bold);
}
.mark-all:hover:not(:disabled), .panel-state button:hover { background: var(--hover-subtle); }
.mark-all:disabled { cursor: wait; opacity: 0.55; }
.recent-alerts { max-height: min(430px, 60vh); overflow-y: auto; list-style: none; }
.recent-alerts li {
  display: grid;
  grid-template-columns: 9px minmax(0, 1fr) 30px;
  align-items: center;
  gap: 10px;
  min-height: 76px;
  padding: 13px 14px;
  border-bottom: 1px solid var(--border-color);
}
.recent-alerts li.unread { background: var(--selected-surface); }
.status-dot { width: 9px; height: 9px; background: var(--border-strong); border-radius: var(--radius-full); }
.status-dot.overlimit { background: var(--danger); }
.status-dot.goal_completed { background: var(--success); }
.status-dot.underspending { background: var(--brand-navy-light); }
.status-dot.bill_due { background: var(--primary); }
.alert-content { min-width: 0; }
.alert-content p {
  display: -webkit-box;
  overflow: hidden;
  color: var(--text-main);
  font-size: var(--text-base);
  font-weight: var(--weight-semibold);
  line-height: 1.4;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}
.recent-alerts li:not(.unread) .alert-content p { color: var(--text-muted); font-weight: var(--weight-medium); }
.alert-content time { color: var(--text-muted); font-size: var(--text-sm); }
.read-button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  color: var(--success-strong);
  background: transparent;
  border: none;
  border-radius: var(--radius-full);
  cursor: pointer;
}
.read-button:hover:not(:disabled) { background: var(--success-surface); }
.read-button:disabled { cursor: wait; opacity: 0.5; }
.read-button svg { width: 17px; fill: none; stroke: currentColor; stroke-width: 2.2; }
.panel-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 7px;
  padding: 38px 24px;
  color: var(--text-muted);
  font-size: var(--text-base);
  text-align: center;
}
.panel-state.error { color: var(--danger-strong); }
.empty-bell {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  margin-bottom: 2px;
  color: var(--brand-navy-light);
  background: var(--hover-subtle);
  border-radius: var(--radius-full);
}
.empty-bell :deep(svg) { width: 21px; height: 21px; }
.panel-state strong { color: var(--accent); font-size: var(--text-md); }
.panel-footer { padding: 11px 16px; text-align: center; }
.panel-footer a { color: var(--accent); font-size: var(--text-base); font-weight: var(--weight-bold); text-decoration: none; }
.panel-footer a:hover { text-decoration: underline; }
.panel-footer span { margin-left: 5px; }

@media (max-width: 520px) {
  .alert-panel { position: fixed; top: calc(var(--nav-height) - 2px); right: 8px; width: calc(100vw - 16px); }
}
@media (prefers-reduced-motion: reduce) { .bell-button { transition: none; } }
</style>
