import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

export type AlertType = 'overlimit' | 'goal_completed' | 'underspending' | 'bill_due'

export interface AlertItem {
  id: string
  budgetId: string | null
  categoryId: string | null
  goalId: string | null
  type: AlertType
  message: string
  read: boolean
  triggeredAt: string
}

interface ApiError {
  message?: string
}

export const useAlertsStore = defineStore('alerts', () => {
  const alerts = ref<AlertItem[]>([])
  const loading = ref(false)
  const error = ref('')
  const loaded = ref(false)
  const markingIds = ref(new Set<string>())
  let fetchPromise: Promise<void> | null = null

  const unreadCount = computed(() => alerts.value.filter((alert) => !alert.read).length)

  function fetchAlerts(options: { silent?: boolean } = {}) {
    if (fetchPromise) {
      if (!options.silent) {
        loading.value = true
        return fetchPromise.finally(() => { loading.value = false })
      }
      return fetchPromise
    }
    if (!options.silent) loading.value = true
    error.value = ''

    fetchPromise = (async () => {
      try {
        const response = await fetch('/api/alerts', { credentials: 'include' })
        const data = (await response.json().catch(() => null)) as AlertItem[] | ApiError | null

        if (!response.ok) {
          throw new Error(
            !Array.isArray(data) && data?.message
              ? data.message
              : 'Could not load your alerts. Please try again.',
          )
        }

        alerts.value = Array.isArray(data) ? data : []
        loaded.value = true
      } catch (caught) {
        error.value = caught instanceof Error
          ? caught.message
          : 'Could not load your alerts. Please try again.'
      } finally {
        if (!options.silent) loading.value = false
        fetchPromise = null
      }
    })()

    return fetchPromise
  }

  async function markAsRead(alertId: string) {
    const existing = alerts.value.find((alert) => alert.id === alertId)
    if (!existing || existing.read || markingIds.value.has(alertId)) return

    markingIds.value = new Set(markingIds.value).add(alertId)
    error.value = ''

    try {
      const response = await fetch(`/api/alerts/${encodeURIComponent(alertId)}/read`, {
        method: 'PATCH',
        credentials: 'include',
      })
      const data = (await response.json().catch(() => null)) as AlertItem | ApiError | null

      if (!response.ok) {
        throw new Error(data?.message || 'Could not mark this alert as read.')
      }

      if (data && 'id' in data) {
        alerts.value = alerts.value.map((alert) => alert.id === alertId ? data as AlertItem : alert)
      }
    } catch (caught) {
      error.value = caught instanceof Error ? caught.message : 'Could not mark this alert as read.'
      throw caught
    } finally {
      const next = new Set(markingIds.value)
      next.delete(alertId)
      markingIds.value = next
    }
  }

  async function markAllAsRead() {
    const unreadIds = alerts.value.filter((alert) => !alert.read).map((alert) => alert.id)
    if (unreadIds.length === 0) return

    const results = await Promise.allSettled(unreadIds.map(markAsRead))
    const failedCount = results.filter((result) => result.status === 'rejected').length

    if (failedCount > 0) {
      error.value = `Could not mark ${failedCount} ${failedCount === 1 ? 'alert' : 'alerts'} as read.`
    }
  }

  function isMarking(alertId: string) {
    return markingIds.value.has(alertId)
  }

  function reset() {
    alerts.value = []
    error.value = ''
    loaded.value = false
    markingIds.value = new Set()
  }

  return {
    alerts,
    loading,
    error,
    loaded,
    unreadCount,
    fetchAlerts,
    markAsRead,
    markAllAsRead,
    isMarking,
    reset,
  }
})
