import { ref } from 'vue'
import { defineStore } from 'pinia'

// Shell UI state (sidebar). Kept in a store because both App.vue (content
// offset) and AppSidebar.vue read/write it.

const STORAGE_KEY = 'budgies:sidebar-collapsed'

function readCollapsed(): boolean {
  try {
    return localStorage.getItem(STORAGE_KEY) === '1'
  } catch {
    return false
  }
}

export const useUiStore = defineStore('ui', () => {
  const sidebarCollapsed = ref(readCollapsed())
  const sidebarMobileOpen = ref(false)

  function toggleSidebarCollapsed() {
    sidebarCollapsed.value = !sidebarCollapsed.value
    try {
      localStorage.setItem(STORAGE_KEY, sidebarCollapsed.value ? '1' : '0')
    } catch {
      // storage unavailable (private mode) — state stays in memory
    }
  }

  function openMobileSidebar() {
    sidebarMobileOpen.value = true
  }

  function closeMobileSidebar() {
    sidebarMobileOpen.value = false
  }

  return {
    sidebarCollapsed,
    sidebarMobileOpen,
    toggleSidebarCollapsed,
    openMobileSidebar,
    closeMobileSidebar,
  }
})
