import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { useAlertsStore } from './alerts'

type AuthUser = {
  id: string
  name: string
  email: string
}

export const useAuthStore = defineStore('auth', () => {
  const user = ref<AuthUser | null>(null)
  const checkedSession = ref(false)
  const loggedIn = computed(() => user.value !== null)

  function setUser(authenticatedUser: AuthUser) {
    user.value = authenticatedUser
  }

  function clearUser() {
    user.value = null
    useAlertsStore().reset()
  }

  async function loadCurrentUser() {
    try {
      const response = await fetch('/api/auth/me', {
        credentials: 'include',
      })

      if (!response.ok) {
        clearUser()
        return
      }

      setUser(await response.json())
    } catch {
      clearUser()
    } finally {
      checkedSession.value = true
    }
  }

  // Persist name/email server-side, then mirror the saved values locally.
  // Throws with the API error message on failure.
  async function updateProfile(changes: { name: string; email: string }) {
    const response = await fetch('/api/auth/me', {
      method: 'PATCH',
      headers: {
        'Content-Type': 'application/json',
      },
      credentials: 'include',
      body: JSON.stringify(changes),
    })

    const data = await response.json()

    if (!response.ok) {
      throw new Error(data.message || 'Could not save your changes.')
    }

    setUser(data)
    return data as AuthUser
  }

  // Change the password via the current session. Throws with the API message
  // on failure; the endpoint returns 204 with no body on success.
  async function changePassword(payload: { currentPassword: string; newPassword: string }) {
    const response = await fetch('/api/auth/password', {
      method: 'PATCH',
      headers: {
        'Content-Type': 'application/json',
      },
      credentials: 'include',
      body: JSON.stringify(payload),
    })

    if (!response.ok) {
      const data = await response.json().catch(() => ({}))
      throw new Error(data.message || 'Could not update your password.')
    }
  }

  async function logout() {
    await fetch('/api/auth/logout', {
      method: 'POST',
      credentials: 'include',
    })
    clearUser()
  }

  return {
    user,
    checkedSession,
    loggedIn,
    setUser,
    clearUser,
    loadCurrentUser,
    updateProfile,
    changePassword,
    logout,
  }
})
